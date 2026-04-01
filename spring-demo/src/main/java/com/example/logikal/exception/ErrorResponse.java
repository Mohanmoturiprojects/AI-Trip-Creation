package com.example.logikal.exception;

import java.time.LocalDateTime;

public class ErrorResponse {

    private String message;
    private String errorCode;
    private LocalDateTime time;

    public ErrorResponse(String message, String errorCode) {
        this.message = message;
        this.errorCode = errorCode;
        this.time = LocalDateTime.now();
    }

    public String getMessage() {
        return message;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public LocalDateTime getTime() {
        return time;
    }
}