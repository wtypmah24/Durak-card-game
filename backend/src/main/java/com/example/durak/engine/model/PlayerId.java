package com.example.durak.engine.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public record PlayerId(String value) {

    @JsonCreator
    public PlayerId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("PlayerId must not be blank");
        }
    }

    public static PlayerId of(String value) {
        return new PlayerId(value);
    }

    @Override
    @JsonValue
    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlayerId(String value1))) return false;
        return value.equals(value1);
    }

    @Override
    public String toString() {
        return value;
    }
}
