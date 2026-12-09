package com.ericsson.leaving.api.models.jpa.retirement;

import java.sql.Timestamp;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_RETIRE_NOTICE_LOGS")
public class RetireNoticeLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "execId")
    private RetireExecution execution;
    @Column
    private String templateKey;
    @Column
    private String subject;
    @Column(name = "`to`")
    private String to;
    @Column
    private String cc;
    @Column
    private Boolean error;
    @Column
    private Integer retryCount;
    @Column
    private Timestamp sentTime;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public RetireExecution getExecution() {
        return execution;
    }

    public void setExecution(RetireExecution execution) {
        this.execution = execution;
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

    public String getTo() {
        return to;
    }

    public void setTo(String to) {
        this.to = to;
    }

    public String getCc() {
        return cc;
    }

    public void setCc(String cc) {
        this.cc = cc;
    }

    public Boolean getError() {
        return error;
    }

    public void setError(Boolean error) {
        this.error = error;
    }

    public Integer getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(Integer retryCount) {
        this.retryCount = retryCount;
    }

    public Timestamp getSentTime() {
        return sentTime;
    }

    public void setSentTime(Timestamp sentTime) {
        this.sentTime = sentTime;
    }
}
