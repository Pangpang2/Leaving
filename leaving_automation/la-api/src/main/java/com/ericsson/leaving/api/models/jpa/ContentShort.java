package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_CONTENT_SHORT")
public class ContentShort {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    /*
    0 - Legal Entity
    1 - Contract Type
    2 - Leaving Reason
    3 - City
    4 - Due Hours
     */
    @Column
    private Integer contentType;
    @Column
    private String content;
    @Column
    private Boolean available;
    @ManyToOne
    @JoinColumn(name = "groupId")
    private RegionGroup group;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getContentType() {
        return contentType;
    }

    public void setContentType(Integer contentType) {
        this.contentType = contentType;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Boolean getAvailable() {
        return available;
    }

    public void setAvailable(Boolean available) {
        this.available = available;
    }

    public RegionGroup getGroup() {
        return group;
    }

    public void setGroup(RegionGroup group) {
        this.group = group;
    }
}
