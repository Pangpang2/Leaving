package com.ericsson.leaving.api.models.jpa;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_TEAM_USER")
public class TeamUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    // Back-reference of EmployeePI.users: serializing it would recurse
    // employee -> users -> employee ... (StackOverflowError on the source list)
    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "employeeId")
    private EmployeePI employee;

    // Back-reference of TeamInfo.users: serializing it would recurse
    // team -> users -> team ... (StackOverflowError on the source list)
    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "teamId")
    private TeamInfo team;

    @Column
    private Boolean active;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public EmployeePI getEmployee() {
        return employee;
    }

    public void setEmployee(EmployeePI employee) {
        this.employee = employee;
    }

    public TeamInfo getTeam() {
        return team;
    }

    public void setTeam(TeamInfo team) {
        this.team = team;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
