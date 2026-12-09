package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

@Entity
@Table(name = "ACT_GE_BYTEARRAY")
public class ActBytes {
    @Id
    @Column(name = "ID_")
    private String id;
    @Column(name = "REV_")
    private Integer version;
    @Lob
    @Column(name = "BYTES_")
    private byte[] bytes;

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

    public byte[] getBytes() {
        return bytes;
    }

    public void setBytes(byte[] bytes) {
        this.bytes = bytes;
    }
}
