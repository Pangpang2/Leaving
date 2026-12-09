package com.ericsson.leaving.api.models.jpa.retirement;

import com.ericsson.leaving.api.models.jpa.AuthEntity;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_RETIRE_MODULE_CONTACT")
public class RetireModuleContact {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "userId")
    private RetireTeamUser user;
    @ManyToOne
    @JoinColumn(name = "moduleId")
    private RetireModule module;
    @ManyToOne
    @JoinColumn(name = "authId")
    private AuthEntity authEntity;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public RetireTeamUser getUser() {
        return user;
    }

    public void setUser(RetireTeamUser user) {
        this.user = user;
    }

    public RetireModule getModule() {
        return module;
    }

    public void setModule(RetireModule module) {
        this.module = module;
    }

    public AuthEntity getAuthEntity() {
        return authEntity;
    }

    public void setAuthEntity(AuthEntity authEntity) {
        this.authEntity = authEntity;
    }
}
