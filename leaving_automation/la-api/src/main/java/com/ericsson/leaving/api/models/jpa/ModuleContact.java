package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_MODULE_CONTACTS")
public class ModuleContact {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    @Column
    private Integer employeeId;

    @ManyToOne
    @JoinColumn(name = "userId")
    private TeamUser user;

    @ManyToOne
    @JoinColumn(name = "moduleId")
    private ModuleInfo module;

    @ManyToOne
    @JoinColumn(name = "authId")
    private AuthEntity authEntity;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Integer employeeId) {
        this.employeeId = employeeId;
    }

    public TeamUser getUser() {
        return user;
    }

    public void setUser(TeamUser user) {
        this.user = user;
    }

    public ModuleInfo getModule() {
        return module;
    }

    public void setModule(ModuleInfo module) {
        this.module = module;
    }

    public AuthEntity getAuthEntity() {
        return authEntity;
    }

    public void setAuthEntity(AuthEntity authEntity) {
        this.authEntity = authEntity;
    }
}
