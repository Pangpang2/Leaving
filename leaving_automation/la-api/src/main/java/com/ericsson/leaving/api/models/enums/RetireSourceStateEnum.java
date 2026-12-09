package com.ericsson.leaving.api.models.enums;

import java.util.Objects;

public enum RetireSourceStateEnum {
    QUEUED(0),
    TRIGGERED(1),
    CANCELLED(2);

    private final Integer status;

    RetireSourceStateEnum(Integer status) {
        this.status = status;
    }

    public static RetireSourceStateEnum parse(Integer status) {
        for (RetireSourceStateEnum esEnum : RetireSourceStateEnum.values()) {
            if (Objects.equals(status, esEnum.status)) {
                return esEnum;
            }
        }
        return null; // or throw an exception if not found
    }

    public Integer getStatus() {
        return status;
    }
}
