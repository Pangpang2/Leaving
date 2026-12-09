package com.ericsson.leaving.api.models.jpa.retirement;

import com.ericsson.leaving.api.models.jpa.RegionGroup;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_RETIRE_WORKFLOWS")
public class RetireWorkflow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "groupId")
    private RegionGroup group;
    @Column
    private Integer itemLeadDays;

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

    public Integer getItemLeadDays() {
        return itemLeadDays;
    }

    public void setItemLeadDays(Integer days) {
        this.itemLeadDays = days;
    }
}
