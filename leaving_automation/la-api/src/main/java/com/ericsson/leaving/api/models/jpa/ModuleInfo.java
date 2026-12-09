package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

import java.util.List;

@Entity
@Table(name = "LA_MODULE_INFO")
public class ModuleInfo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column
    private String processId;
    @Column
    private String category;
    @Column
    private String name;
    @Column(name = "`order`")
    private Integer order;
    @Column
    private String supportRoles;
    @Column
    private Boolean attachment;
    @Column
    private Boolean configurable;
    @Column
    private String remindTime;
    @Column
    private Boolean allowPending;
    @OneToMany(mappedBy = "module", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<ModuleProperty> propertyList;
    @OneToMany(mappedBy = "module", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<ModuleContact> contacts;
    @ManyToOne
    @JoinColumn(name = "groupId")
    private RegionGroup group;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getProcessId() {
        return processId;
    }

    public void setProcessId(String processId) {
        this.processId = processId;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getOrder() {
        return order;
    }

    public void setOrder(Integer order) {
        this.order = order;
    }

    public String getSupportRoles() {
        return supportRoles;
    }

    public void setSupportRoles(String supportRoles) {
        this.supportRoles = supportRoles;
    }

    public Boolean getAttachment() {
        return attachment;
    }

    public void setAttachment(Boolean attachment) {
        this.attachment = attachment;
    }

    public Boolean getConfigurable() {
        return configurable;
    }

    public void setConfigurable(Boolean configurable) {
        this.configurable = configurable;
    }

    public List<ModuleProperty> getPropertyList() {
        return propertyList;
    }

    public void setPropertyList(List<ModuleProperty> propertyList) {
        this.propertyList = propertyList;
    }

    public String getRemindTime() {
        return remindTime;
    }

    public void setRemindTime(String remindTime) {
        this.remindTime = remindTime;
    }

    public Boolean getAllowPending() {
        return allowPending;
    }

    public void setAllowPending(Boolean allowPending) {
        this.allowPending = allowPending;
    }

    public List<ModuleContact> getContacts() {
        return contacts;
    }

    public void setContacts(List<ModuleContact> contacts) {
        this.contacts = contacts;
    }

    public RegionGroup getGroup() {
        return group;
    }

    public void setGroup(RegionGroup group) {
        this.group = group;
    }
}
