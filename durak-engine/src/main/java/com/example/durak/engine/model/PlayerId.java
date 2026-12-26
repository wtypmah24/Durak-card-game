package com.example.durak.engine.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Objects;

public final class PlayerId {

    private final String value;

    @JsonCreator
    public PlayerId(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("PlayerId must not be blank");
        }
        this.value = value;
    }

    public static PlayerId of(String value) {
        return new PlayerId(value);
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    // Legacy record-style accessor preserved for compatibility
    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlayerId other)) return false;
        return value.equals(other.value);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
