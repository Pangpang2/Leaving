package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

import java.sql.Timestamp;
import java.util.List;

import com.ericsson.leaving.api.models.jpa.retirement.RetireTeamUser;

@Entity
@Table(name = "LA_EMPLOYEE_PI")
public class EmployeePI {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column
    private String cropId;
    @Column(name = "empNum", nullable = false)
    private String employeeNumber;
    @Column
    private String cropName;
    @Column
    private String cropEmail;
    @Column
    private String company;
    @Column
    private String lineManagerCropId;
    @Column
    private String region;
    @Column
    private String organization;
    @Column
    private String city;
    @Column
    private String name;
    @Column
    private String idNum;
    @Column
    private String phone;
    @Column
    private String email;
    @Column
    private Timestamp lastFetched;
    @Column
    private String salt;
    @Column
    private String gender;

    @OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<TeamUser> users;

    @OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<RetireTeamUser> retireUsers;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getCropId() {
        return cropId;
    }

    public void setCropId(String cropId) {
        this.cropId = cropId;
    }

    public String getEmployeeNumber() {
        return (employeeNumber == null) ? "" : employeeNumber;
    }

    public void setEmployeeNumber(String employeeNumber) {
        this.employeeNumber = employeeNumber;
    }

    public String getCropName() {
        return cropName;
    }

    public void setCropName(String cropName) {
        this.cropName = cropName;
    }

    public String getCropEmail() {
        return cropEmail;
    }

    public void setCropEmail(String cropEmail) {
        this.cropEmail = cropEmail;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getLineManagerCropId() {
        return lineManagerCropId;
    }

    public void setLineManagerCropId(String lineManagerCropId) {
        this.lineManagerCropId = lineManagerCropId;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getOrganization() {
        return organization;
    }

    public void setOrganization(String organization) {
        this.organization = organization;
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

    public Timestamp getLastFetched() {
        return lastFetched;
    }

    public void setLastFetched(Timestamp lastFetched) {
        this.lastFetched = lastFetched;
    }

    public String getSalt() {
        return salt;
    }

    public void setSalt(String salt) {
        this.salt = salt;
    }

    public List<TeamUser> getUsers() {
        return users;
    }

    public void setUsers(List<TeamUser> users) {
        this.users = users;
    }

    public List<RetireTeamUser> getRetireUsers() {
        return retireUsers;
    }

    public void setRetireUsers(List<RetireTeamUser> users) {
        this.retireUsers = users;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }
}
