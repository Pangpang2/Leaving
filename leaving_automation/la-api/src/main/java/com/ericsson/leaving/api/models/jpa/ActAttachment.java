package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

import java.sql.Timestamp;

@Entity
@Table(name = "ACT_HI_ATTACHMENT")
public class ActAttachment {
    @Id
    @Column(name = "ID_")
    private String id;
    @Column(name = "REV_")
    private Integer version;
    @Column(name = "USER_ID_")
    private String user;
    @Column(name = "NAME_")
    private String name;
    @Column(name = "DESCRIPTION_")
    private String description;
    @Column(name = "TYPE_")
    private String type;
    @Column(name = "PROC_INST_ID_")
    private String processInstanceId;
    @ManyToOne
    @JoinColumn(name = "CONTENT_ID_")
    private ActBytes content;
    @Column(name = "TIME_")
    private Timestamp time;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public String getUser() {
        return user;
    }

    public void setUser(String user) {
        this.user = user;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getProcessInstanceId() {
        return processInstanceId;
    }

    public void setProcessInstanceId(String processInstanceId) {
        this.processInstanceId = processInstanceId;
    }

    public ActBytes getContent() {
        return content;
    }

    public void setContent(ActBytes content) {
        this.content = content;
    }

    public Timestamp getTime() {
        return time;
    }

    public void setTime(Timestamp time) {
        this.time = time;
    }
}
