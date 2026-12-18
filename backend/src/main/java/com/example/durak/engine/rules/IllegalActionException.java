package com.example.durak.engine.rules;

public class IllegalActionException extends RuntimeException {

    private final String code;

    public IllegalActionException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
