package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_REGION_GROUP")
public class RegionGroup {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column
    private String region;
    @Column
    private String groupName;
    @Column
    private String roleSuffix;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public String getRoleSuffix() {
        return roleSuffix;
    }

    public void setRoleSuffix(String roleSuffix) {
        this.roleSuffix = roleSuffix;
    }
}
