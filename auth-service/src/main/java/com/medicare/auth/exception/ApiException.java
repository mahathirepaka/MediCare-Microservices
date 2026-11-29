package com.medicare.auth.exception;

import org.springframework.http.HttpStatus;

/** An error we raise on purpose, carrying the HTTP status the client should see. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
