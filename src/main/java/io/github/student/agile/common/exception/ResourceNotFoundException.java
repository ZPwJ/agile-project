package io.github.student.agile.common.exception;

// ResourceNotFoundException.java → odpowiedź 404
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) { super(message); }
}
