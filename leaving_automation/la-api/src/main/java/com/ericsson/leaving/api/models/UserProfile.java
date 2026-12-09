package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class UserProfile {
    @JsonProperty
    private String cropId;
    @JsonProperty
    private String empNum;
    @JsonProperty
    private String cropName;
    @JsonProperty
    private String group;
    @JsonProperty
    private String company;
    @JsonProperty
    private String lineManager;
    @JsonProperty
    private String org;
    @JsonProperty
    private String city;
    @JsonProperty
    private String name;
    @JsonProperty
    private String idNum;
    @JsonProperty
    private String phone;
    @JsonProperty
    private String email;
    @JsonProperty
    private Boolean hasRequest;
    @JsonProperty
    private Boolean hasRetirement;
    @JsonProperty
    private List<String> roles;

    public UserProfile(String username, Collection<? extends GrantedAuthority> authorities) {
        this.cropId = username;
        Set<String> roleSet = new LinkedHashSet<>();
        for (GrantedAuthority authority : authorities) {
            if (authority.getAuthority().startsWith("ROLE_ACTIVITI_")) {
                continue;
            }
            String auth = authority.getAuthority();
            if (auth.startsWith("ROLE_") || auth.startsWith("GROUP_")) {
                auth = auth.substring(auth.indexOf("_") + 1);
            }
            roleSet.add(auth.toLowerCase());
        }
        this.roles = new ArrayList<>(roleSet);
    }

    public String getCropId() {
        return cropId;
    }

    public void setCropId(String cropId) {
        this.cropId = cropId;
    }

    public String getEmpNum() {
        return empNum;
    }

    public void setEmpNum(String empNum) {
        this.empNum = empNum;
    }

    public String getCropName() {
        return cropName;
    }

    public void setCropName(String cropName) {
        this.cropName = cropName;
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getLineManager() {
        return lineManager;
    }

    public void setLineManager(String lineManager) {
        this.lineManager = lineManager;
    }

    public String getOrg() {
        return org;
    }

    public void setOrg(String org) {
        this.org = org;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIdNum() {
        return idNum;
    }

    public void setIdNum(String idNum) {
        this.idNum = idNum;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Boolean getHasRequest() {
        return hasRequest;
    }

    public void setHasRequest(Boolean hasRequest) {
        this.hasRequest = hasRequest;
    }

    public Boolean getHasRetirement() {
        return hasRetirement;
    }

    public void setHasRetirement(Boolean hasRetirement) {
        this.hasRetirement = hasRetirement;
    }

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles;
    }
}
