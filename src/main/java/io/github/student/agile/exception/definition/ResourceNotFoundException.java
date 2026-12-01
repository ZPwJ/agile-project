package io.github.student.agile.exception.definition;

// ResourceNotFoundException.java → odpowiedź 404
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) { super(message); }
}
