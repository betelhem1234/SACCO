package com.example.ngrxcrud.api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum DividendClaimType {
    PURCHASE(0),
    TRANSFERTO(1),
    TRANSFERFROM(-1);

    private final int code;

    DividendClaimType(int code) {
        this.code = code;
    }

    @JsonValue
    public int getCode() {
        return code;
    }

    @JsonCreator
    public static DividendClaimType fromCode(int code) {
        for (DividendClaimType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        return PURCHASE;
    }
}
