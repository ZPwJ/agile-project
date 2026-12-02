package io.github.student.agile.exception;

import org.springframework.http.HttpStatus;

import java.time.Instant;

public record ApiError(int status, String message, Instant timestamp) {
    public static ApiError of(HttpStatus status, String message){
        return new ApiError(status.value(), message, Instant.now());
    }
}
