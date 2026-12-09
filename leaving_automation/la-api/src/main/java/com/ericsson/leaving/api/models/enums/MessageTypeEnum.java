package com.ericsson.leaving.api.models.enums;

import java.util.Objects;

public enum MessageTypeEnum {
    PROCESS_MAIL(0),
    RETIRE_NOTICE(1);

    private final Integer msgType;

    MessageTypeEnum(Integer msgType) {
        this.msgType = msgType;
    }

    public static MessageTypeEnum parse(Integer msgType) {
        for (MessageTypeEnum esEnum : MessageTypeEnum.values()) {
            if (Objects.equals(msgType, esEnum.msgType)) {
                return esEnum;
            }
        }
        return null; // or throw an exception if not found
    }

    public Integer getMessageType() {
        return msgType;
    }
}
