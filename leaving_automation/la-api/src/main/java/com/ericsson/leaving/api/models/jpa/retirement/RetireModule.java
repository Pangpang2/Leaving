package com.ericsson.leaving.api.models.jpa.retirement;

import com.ericsson.leaving.api.models.jpa.RegionGroup;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_RETIRE_MODULES")
public class RetireModule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "groupId")
    private RegionGroup group;
    @Column
    private String processId;
    @Column
    private String name;
    @Column
    private String supportRoles;
    @Column
    private String remindTime;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public RegionGroup getGroup() {
        return group;
    }

    public void setGroup(RegionGroup group) {
        this.group = group;
    }

    public String getProcessId() {
        return processId;
    }

    public void setProcessId(String processId) {
        this.processId = processId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSupportRoles() {
        return supportRoles;
    }

    public void setSupportRoles(String supportRoles) {
        this.supportRoles = supportRoles;
    }

    public String getRemindTime() {
        return remindTime;
    }

    public void setRemindTime(String remindTime) {
        this.remindTime = remindTime;
    }
}
