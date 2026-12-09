package com.ericsson.leaving.api.models.jpa.retirement;

import java.util.List;

import com.ericsson.leaving.api.models.jpa.RegionGroup;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_RETIRE_TEAM")
public class RetireTeam {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @Column
    private String teamName;
    @Column
    private String contactType;
    @Column
    private String roleId;
    @Column
    private String teamMail;
    @OneToMany(mappedBy = "team", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<RetireTeamUser> users;
    @ManyToOne
    @JoinColumn(name = "groupId")
    private RegionGroup group;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getTeamName() {
        return teamName;
    }

    public void setTeamName(String teamName) {
        this.teamName = teamName;
    }

    public String getContactType() {
        return contactType;
    }

    public void setContactType(String contactType) {
        this.contactType = contactType;
    }

    public String getRoleId() {
        return roleId;
    }

    public void setRoleId(String roleId) {
        this.roleId = roleId;
    }

    public String getTeamMail() {
        return teamMail;
    }

    public void setTeamMail(String teamMail) {
        this.teamMail = teamMail;
    }

    public List<RetireTeamUser> getUsers() {
        return users;
    }

    public void setUsers(List<RetireTeamUser> users) {
        this.users = users;
    }

    public RegionGroup getGroup() {
        return group;
    }

    public void setGroup(RegionGroup group) {
        this.group = group;
    }
}
