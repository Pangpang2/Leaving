package com.ericsson.leaving.api.services.impl;

import com.ericsson.leaving.api.config.BotAccounts;
import com.ericsson.leaving.api.models.UserPI;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.TeamInfo;
import com.ericsson.leaving.api.models.jpa.TeamUser;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeam;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeamUser;
import com.ericsson.leaving.api.models.ldap.Person;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.repo.EmployeeRepository;
import com.ericsson.leaving.api.services.repo.RetireTeamRepository;
import com.ericsson.leaving.api.services.repo.RetireUserRepository;
import com.ericsson.leaving.api.services.repo.TeamRepository;
import com.ericsson.leaving.api.services.repo.UserRepository;
import com.ericsson.leaving.api.services.utils.AESUtil;
import com.ericsson.leaving.api.services.utils.FileReader;
import com.ericsson.leaving.api.services.utils.GraphUtil;
import com.ericsson.leaving.api.services.utils.RoleUtil;
import jakarta.annotation.PostConstruct;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class MemberServiceImpl implements MemberService {

    private final Logger logger = LoggerFactory.getLogger(MemberServiceImpl.class);

    private final EmployeeRepository employeeRepo;
    private final TeamRepository teamRepo;
    private final UserRepository userRepo;
    private final RetireTeamRepository retireTeamRepo;
    private final RetireUserRepository retireUserRepo;
    private final GraphUtil graphUtil;
    private final AESUtil aesUtil;

    @Value("${ldap.search.user}")
    private String userBase;

    private String memberObjectId;
    private Boolean useTestRoles = false;
    private String managerRoleId = System.getenv("CPLA_MGR_GROUP");
    private final Map<String, Person> roleMap = new HashMap<>();
    private final Map<String, String> groupMap = new HashMap<>();

    public MemberServiceImpl(EmployeeRepository employeeRepo, TeamRepository teamRepo, UserRepository userRepo,
                             RetireTeamRepository retireTeamRepo, RetireUserRepository retireUserRepo,
                             GraphUtil graphUtil, AESUtil aesUtil) {
        this.employeeRepo = employeeRepo;
        this.teamRepo = teamRepo;
        this.userRepo = userRepo;
        this.retireTeamRepo = retireTeamRepo;
        this.retireUserRepo = retireUserRepo;
        this.graphUtil = graphUtil;
        this.aesUtil = aesUtil;
    }

    @PostConstruct
    public void init() {
        // group mapping
        for (TeamInfo team : teamRepo.findAll()) {
            if (StringUtils.isEmpty(team.getRoleId())) {
                continue;
            }
            this.groupMap.put(team.getRoleId(), teamRole(team.getTeamName(), team.getGroup()));
        }
        for (RetireTeam team : retireTeamRepo.findAll()) {
            if (StringUtils.isEmpty(team.getRoleId())) {
                continue;
            }
            this.groupMap.put(team.getRoleId(), "retire_" + teamRole(team.getTeamName(), team.getGroup()));
        }
        this.groupMap.put(managerRoleId, "manager");
        // test roles
        String roleMapPath = System.getenv("CPLA_TEST_ROLES");
        if (!StringUtils.isEmpty(roleMapPath)) {
            List<String> rowMapList = FileReader.ReadFileAsList(roleMapPath);
            rowMapList.forEach(t -> {
                String[] roleMapArr = t.split(",");
                if (roleMapArr.length >= 5) {
                    this.useTestRoles = true;
                    // use fully customized data
                    String cropId = roleMapArr[0];
                    Person person = new Person();
                    person.setName(roleMapArr[1]);
                    person.setMail(roleMapArr[2]);
                    person.setManager(roleMapArr[3]);
                    person.setRegion("China");
                    person.setCity(roleMapArr[4]);
                    roleMap.put(cropId, person);
                } else if (roleMapArr.length >= 2) {
                    // use partial customized data (line manager)
                    String cropId = roleMapArr[0];
                    String manager = roleMapArr[1];
                    Person person = getEgadPerson(cropId, manager);
                    roleMap.put(cropId, person);
                }
            });
        }
    }

    @Override
    public void setMemberObjectId(String objectId) {
        this.memberObjectId = objectId;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        if (username == null || username.equalsIgnoreCase("null")) {
            return null;
        }
        username = username.toUpperCase();
        // initialize user profile with Activiti authority
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (this.memberObjectId != null) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ACTIVITI_USER"));
            // check for manager role if there are people reported to him
            boolean managerAdded = false;
            if (!employeeRepo.findByLineManagerCropId(username).isEmpty()) {
                authorities.add(new SimpleGrantedAuthority("ROLE_MANAGER"));
                managerAdded = true;
            }
            if (BotAccounts.isBot(username)) {
                return new User(username, "", authorities);
            } else {
                // read from Azure Group roles
                parseMemberRoles(authorities, managerAdded);
            }
        }

        return new User(username, "", authorities);
    }

    @Override
    public EmployeePI getEmployeeInfo(String cropId) {
        return getEmployeeInfo(cropId, false);
    }

    @Override
    public EmployeePI getEmployeeInfo(String cropId, Boolean forceEgad) {
        return getEmployeeInfo(cropId, null, true, forceEgad);
    }

    private EmployeePI getEmployeeInfo(String cropId, TeamInfo team, Boolean fetchManager, Boolean forceEgad) {
        cropId = cropId.toUpperCase();
        Optional<EmployeePI> record = employeeRepo.findByCropId(cropId);
        if (record.isEmpty() || forceEgad) {
            EmployeePI employee = new EmployeePI();
            employee.setCropId(cropId);
            if (record.isPresent()) {
                employee.setId(record.get().getId());
                employee.setSalt(record.get().getSalt());
                employee.setIdNum(record.get().getIdNum());
                employee.setPhone(record.get().getPhone());
                employee.setEmail(record.get().getEmail());
            } else {
                employee.setSalt(aesUtil.randomSalt());
            }
            parsePersonInfo(employee, cropId, fetchManager);
            employee.setLastFetched(new Timestamp(System.currentTimeMillis()));
            try {
                employee = employeeRepo.save(employee);
                employeeRepo.flush();
            } catch (Exception e) {
                logger.warn("Exception occurred during employee save: {}", e.getMessage());
                employee = employeeRepo.findByCropId(cropId).orElse(getEmployeeInfo(cropId));
            }
            // add team user if needed
            if (team != null) {
                TeamUser user = new TeamUser();
                user.setEmployee(employee);
                user.setTeam(team);
                user.setActive(true);
                userRepo.saveAndFlush(user);
            }
            // return now
            return employee;
        } else {
            if (team != null) {
                // add team user if not existed
                Optional<TeamUser> curUser = userRepo.findByCropIdAndTeam(record.get().getCropId(), team.getId());
                if (curUser.isEmpty()) {
                    TeamUser user = new TeamUser();
                    user.setEmployee(record.get());
                    user.setTeam(team);
                    user.setActive(true);
                    userRepo.saveAndFlush(user);
                } else if (!curUser.get().getActive()) {
                    curUser.get().setActive(true);
                    userRepo.saveAndFlush(curUser.get());
                }
            }
            return record.get();
        }
    }

    private void parsePersonInfo(EmployeePI employee, String cropId, Boolean fetchManager) {
        // parse person info
        Person person = null;
        if (useTestRoles && roleMap.containsKey(cropId)) {
            person = roleMap.get(cropId);
        } else {
            for (int i=0; i<3; i++) {
                try {
                    person = getEgadPerson(cropId, null);
                    break;
                } catch (Exception e) {
                    logger.error("Failed to read person from EGAD!", e);
                }
            }
        }
        if (person != null) {
            employee.setCropName(person.getName());
            employee.setCropEmail(person.getMail());
            employee.setEmployeeNumber(person.getEmpNumber() == null ? "" : person.getEmpNumber());
            employee.setCompany(person.getCompany());
            employee.setLineManagerCropId(person.getManager());
            employee.setRegion(person.getRegion());
            employee.setOrganization(person.getDepartment());
            employee.setCity(person.getCity());
            // also fetch for manager data since we will need this for later approval
            if (fetchManager && StringUtils.isNotEmpty(person.getManager()) &&
                    !person.getManager().equalsIgnoreCase(cropId)) {
                getEmployeeInfo(person.getManager(), null, false, true);
            }
        }
    }

    @Override
    public Map<String, String> getEmployeeEgad(String cropId) {
        com.microsoft.graph.models.User user = graphUtil.findUserByCropId(cropId);
        if (user == null) {
            return null;
        }
        // keep the legacy attribute keys so the /user/{cropId}/egad response shape stays stable
        Map<String, String> attrMap = new LinkedHashMap<>();
        attrMap.put("employeeID", StringUtils.defaultString(user.employeeId));
        attrMap.put("displayName", StringUtils.defaultString(user.displayName));
        attrMap.put("co", StringUtils.defaultString(user.country).toLowerCase());
        attrMap.put("l", StringUtils.defaultString(user.city));
        attrMap.put("mail", StringUtils.defaultString(user.mail));
        attrMap.put("company", StringUtils.defaultString(user.companyName).toUpperCase());
        attrMap.put("department", StringUtils.defaultString(user.department));
        attrMap.put("manager", StringUtils.defaultString(graphUtil.findManagerCropId(user)));
        return attrMap;
    }

    @Override
    public void fetchEmployeesByRole(TeamInfo team) {
        logger.info("Fetching users of team " + team.getTeamName());
        List<String> groupUsers = getUsersFromRole(team);
        for (String cropId : groupUsers) {
            getEmployeeInfo(cropId, team, false, false);
        }
        team.getUsers().stream()
                .filter(tu -> groupUsers.stream().noneMatch(gu -> gu.equalsIgnoreCase(tu.getEmployee().getCropId())))
                .forEach(tu -> tu.setActive(false));
        teamRepo.saveAndFlush(team);
    }

    @Override
    public void fetchEmployeesForRetirement(RetireTeam team) {
        logger.info("Fetching users of retirement team " + team.getTeamName());
        List<String> groupUsers = graphUtil.getGroupUsers(team.getRoleId());
        for (String cropId : groupUsers) {
            cropId = cropId.toUpperCase();
            Optional<EmployeePI> record = employeeRepo.findByCropId(cropId);
            if (record.isEmpty()) {
                EmployeePI employee = new EmployeePI();
                employee.setCropId(cropId);
                if (record.isPresent()) {
                    employee.setId(record.get().getId());
                    employee.setSalt(record.get().getSalt());
                    employee.setIdNum(record.get().getIdNum());
                    employee.setPhone(record.get().getPhone());
                    employee.setEmail(record.get().getEmail());
                } else {
                    employee.setSalt(aesUtil.randomSalt());
                }
                parsePersonInfo(employee, cropId, false);
                employee.setLastFetched(new Timestamp(System.currentTimeMillis()));
                try {
                    employee = employeeRepo.save(employee);
                    employeeRepo.flush();
                } catch (Exception e) {
                    logger.warn("Exception occurred during employee save: {}", e.getMessage());
                    employee = employeeRepo.findByCropId(cropId).orElse(getEmployeeInfo(cropId));
                }
                // add team user if needed
                if (team != null) {
                    RetireTeamUser user = new RetireTeamUser();
                    user.setEmployee(employee);
                    user.setTeam(team);
                    user.setActive(true);
                    retireUserRepo.saveAndFlush(user);
                }
            } else {
                if (team != null) {
                    // add team user if not existed
                    Optional<RetireTeamUser> curUser = retireUserRepo.findByCropIdAndTeam(record.get().getCropId(), team.getId());
                    if (curUser.isEmpty()) {
                        RetireTeamUser user = new RetireTeamUser();
                        user.setEmployee(record.get());
                        user.setTeam(team);
                        user.setActive(true);
                        retireUserRepo.saveAndFlush(user);
                    } else if (!curUser.get().getActive()) {
                        curUser.get().setActive(true);
                        retireUserRepo.saveAndFlush(curUser.get());
                    }
                }
            }
        }
    }

    @Override
    public void updateEmployeePI(String cropId, UserPI userInfo) throws Exception {
        Optional<EmployeePI> employeePI = employeeRepo.findByCropId(cropId);
        if (employeePI.isEmpty()) {
            throw new IllegalArgumentException("Employee cannot be found with the specified cropId!");
        }

        String salt = employeePI.get().getSalt();
        employeePI.get().setName(userInfo.getName());
        employeePI.get().setIdNum(aesUtil.encode(userInfo.getIdNum(), salt));
        employeePI.get().setPhone(aesUtil.encode(userInfo.getPhone(), salt));
        employeePI.get().setEmail(aesUtil.encode(userInfo.getEmail(), salt));
        employeeRepo.saveAndFlush(employeePI.get());
    }

    @Override
    public EmployeePI updateEmployeePI(EmployeePI employee, String identity) throws Exception {
        if (StringUtils.isNotBlank(identity)) {
            employee.setIdNum(aesUtil.encode(identity, employee.getSalt()));
        }
        return employeeRepo.saveAndFlush(employee);
    }

    @Override
    public void updateLineManager(EmployeePI employee, String lineManager) {
        employee.setLineManagerCropId(lineManager);
        employeeRepo.saveAndFlush(employee);
    }

    @Override
    public void encryptPersonalInfo() {
        try {
            List<EmployeePI> toUpdate = employeeRepo.findAll().stream()
                    .filter(pi -> StringUtils.isEmpty(pi.getSalt()))
                    .toList();
            for (EmployeePI employee : toUpdate) {
                String salt = aesUtil.randomSalt();
                employee.setSalt(salt);
                if (StringUtils.isNotEmpty(employee.getIdNum())) {
                    employee.setIdNum(aesUtil.encode(employee.getIdNum(), salt));
                }
                if (StringUtils.isNotEmpty(employee.getPhone())) {
                    employee.setPhone(aesUtil.encode(employee.getPhone(), salt));
                }
                if (StringUtils.isNotEmpty(employee.getEmail())) {
                    employee.setEmail(aesUtil.encode(employee.getEmail(), salt));
                }
            }
            employeeRepo.saveAllAndFlush(toUpdate);
        } catch (Exception e) {
            logger.error("Failed to upgrade employee personal info!", e);
        }
    }

    private Person getEgadPerson(String cropId, String managerOverride) {
        logger.info("GRAPH: fetch user by employeeId: " + cropId);
        com.microsoft.graph.models.User user = graphUtil.findUserByCropId(cropId);
        if (user == null) {
            return null;
        }
        Person person = new Person();
        person.setEmpNumber(StringUtils.defaultString(user.employeeId));
        person.setName(user.displayName);
        person.setRegion(StringUtils.lowerCase(user.country));
        person.setCity(user.city);
        person.setMail(user.mail);
        person.setCompany(StringUtils.upperCase(user.companyName));
        person.setDepartment(user.department);
        // line manager is identified by its employeeId (signum), same role the old EGAD DN played
        if (StringUtils.isNotEmpty(managerOverride)) {
            person.setManager(managerOverride);
        } else {
            String managerCropId = graphUtil.findManagerCropId(user);
            if (StringUtils.isNotEmpty(managerCropId)) {
                person.setManager(managerCropId.toUpperCase());
            }
        }
        return person;
    }

    private List<String> getUsersFromRole(TeamInfo role) {
        logger.info("AZURE: fetch users by group id: " + role.getTeamName());
        return graphUtil.getGroupUsers(role.getRoleId());
    }

    private void parseMemberRoles(List<GrantedAuthority> authorities, boolean managerAdded) {
        List<String> roles = getMemberRoles();
        roles = roles.stream().filter(this.groupMap::containsKey).toList();
        if (!roles.isEmpty()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ACTIVITI_ADMIN"));
            for (String role : roles) {
                String roleName = this.groupMap.get(role);
                if (roleName.equalsIgnoreCase("manager") && managerAdded) {
                    continue;
                }
                authorities.add(new SimpleGrantedAuthority(roleName.toUpperCase()));
            }
        }
    }

    private String teamRole(String teamName, RegionGroup group) {
        String name = teamName.replace("-", "_");
        if (RoleUtil.isAdminFamily(name)) {
            return RoleUtil.adminRoleName(group);
        }
        return RoleUtil.baseName(name, group);
    }

    private List<String> getMemberRoles() {
        logger.info("Azure: fetch groups for member: " + this.memberObjectId);
        List<String> memberships = this.graphUtil.getMemberships(this.memberObjectId);
        if (this.graphUtil.hasDirectReports(this.memberObjectId)) {
            if (!memberships.contains(managerRoleId)) {
                memberships.add(managerRoleId);
            }
        }
        return memberships;
    }

}
