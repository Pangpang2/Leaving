package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_CONTENT_LONG")
public class ContentLong {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column
    private String contentKey;
    @Column
    private String content;
    @ManyToOne
    @JoinColumn(name = "groupId")
    private RegionGroup group;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getContentKey() {
        return contentKey;
    }

    public void setContentKey(String contentKey) {
        this.contentKey = contentKey;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public RegionGroup getGroup() {
        return group;
    }

    public void setGroup(RegionGroup group) {
        this.group = group;
    }
}
