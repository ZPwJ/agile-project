package io.github.student.agile.exception;

import io.github.student.agile.exception.definition.InvalidDateRangeException;
import io.github.student.agile.exception.definition.IssueProjectMismatchException;
import io.github.student.agile.exception.definition.IssueSprintMismatchException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.exception.definition.SprintAlreadyFinishedException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.exception.definition.SprintNotStartedException;
import io.github.student.agile.exception.definition.SprintSnapshotNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(SprintNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleSprintNotFound(SprintNotFoundException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "SPRINT_NOT_FOUND",
                exception.getMessage(),
                HttpStatus.NOT_FOUND.value()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @ExceptionHandler(ProjectNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleProjectNotFound(ProjectNotFoundException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "PROJECT_NOT_FOUND",
                exception.getMessage(),
                HttpStatus.NOT_FOUND.value()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @ExceptionHandler(NullIdentifierException.class)
    public ResponseEntity<ApiErrorResponse> handleNullIdentifier(NullIdentifierException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "VALIDATION_ERROR",
                exception.getMessage(),
                HttpStatus.BAD_REQUEST.value()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @ExceptionHandler(InvalidDateRangeException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidDateRange(InvalidDateRangeException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "INVALID_DATE_RANGE",
                exception.getMessage(),
                HttpStatus.BAD_REQUEST.value()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "VALIDATION_ERROR",
                "Invalid value for parameter '" + exception.getName() + "'",
                HttpStatus.BAD_REQUEST.value()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @ExceptionHandler(IssueProjectMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleIssueProjectMismatch(IssueProjectMismatchException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "ISSUE_PROJECT_MISMATCH",
                exception.getMessage(),
                HttpStatus.CONFLICT.value()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @ExceptionHandler(IssueSprintMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleIssueSprintMismatch(IssueSprintMismatchException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "ISSUE_SPRINT_MISMATCH",
                exception.getMessage(),
                HttpStatus.CONFLICT.value()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @ExceptionHandler(SprintAlreadyFinishedException.class)
    public ResponseEntity<ApiErrorResponse> handleSprintAlreadyFinished(SprintAlreadyFinishedException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "SPRINT_ALREADY_FINISHED",
                exception.getMessage(),
                HttpStatus.CONFLICT.value()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @ExceptionHandler(SprintSnapshotNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleSprintSnapshotNotFound(SprintSnapshotNotFoundException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "SPRINT_SNAPSHOT_NOT_FOUND",
                exception.getMessage(),
                HttpStatus.CONFLICT.value()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @ExceptionHandler(SprintNotStartedException.class)
    public ResponseEntity<ApiErrorResponse> handleSprintNotStarted(SprintNotStartedException exception) {
        ApiErrorResponse response = new ApiErrorResponse(
                "SPRINT_NOT_STARTED",
                exception.getMessage(),
                HttpStatus.CONFLICT.value()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON).body(response);
    }
}