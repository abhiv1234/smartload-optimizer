package com.smartload.api;

import java.util.List;

public record ErrorResponse(int status, String error, String message, List<String> details) {

    public static ErrorResponse of(int status, String error, String message) {
        return new ErrorResponse(status, error, message, List.of());
    }
}
