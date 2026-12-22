package com.trishank.assettracker.common;

/** Thrown when a request is valid but breaks a business rule. Mapped to HTTP 409 Conflict. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
