package com.novara.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Objects;

public record ApiError(Code code) {
    public ApiError {
        Objects.requireNonNull(code);
    }

    @JsonProperty("message")
    public String message() {
        return switch (code) {
            case INVALID_REQUEST -> "Check the submitted information.";
            case UNAUTHENTICATED -> "Sign in to continue.";
            case FORBIDDEN -> "Access denied.";
            case NOT_FOUND -> "Resource unavailable.";
            case CONFLICT -> "The request conflicts with the current state.";
            case INTERNAL_ERROR -> "The request could not be completed.";
        };
    }

    public enum Code {
        INVALID_REQUEST, UNAUTHENTICATED, FORBIDDEN, NOT_FOUND, CONFLICT, INTERNAL_ERROR
    }
}
