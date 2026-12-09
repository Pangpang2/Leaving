package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_AUTH_ENTITIES")
public class AuthEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column
    private String region;
    @ManyToOne
    @JoinColumn(name = "legalEntityId")
    private ContentShort legalEntity;
    @ManyToOne
    @JoinColumn(name = "cityId")
    private ContentShort city;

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

    public ContentShort getLegalEntity() {
        return legalEntity;
    }

    public void setLegalEntity(ContentShort legalEntity) {
        this.legalEntity = legalEntity;
    }

    public ContentShort getCity() {
        return city;
    }

    public void setCity(ContentShort city) {
        this.city = city;
    }

    @Override
    public String toString() {
        return String.format("%s_%s", this.legalEntity.getContent(), this.city.getContent());
    }
}
