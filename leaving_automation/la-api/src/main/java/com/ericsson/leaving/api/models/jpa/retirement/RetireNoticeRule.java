package com.ericsson.leaving.api.models.jpa.retirement;

import jakarta.persistence.*;

/**
 * Per-audience mail configuration of a workflow stage. One row means: when this def is reached,
 * send the LA_CONTENT_LONG template named by templateKey, with the given subject, to the roles
 * listed in roles. This table is the single source of truth; a def without rules sends no mail.
 */
@Entity
@Table(name = "LA_RETIRE_NOTICE_RULES")
public class RetireNoticeRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "defId")
    private RetireWorkflowDef workflowDef;
    @Column
    private String templateKey;
    @Column
    private String subject;
    @Column
    private String roles;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public RetireWorkflowDef getWorkflowDef() {
        return workflowDef;
    }

    public void setWorkflowDef(RetireWorkflowDef workflowDef) {
        this.workflowDef = workflowDef;
    }

    public String getTemplateKey() {
        return templateKey;
    }

    public void setTemplateKey(String templateKey) {
        this.templateKey = templateKey;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getRoles() {
        return roles;
    }

    public void setRoles(String roles) {
        this.roles = roles;
    }
}
