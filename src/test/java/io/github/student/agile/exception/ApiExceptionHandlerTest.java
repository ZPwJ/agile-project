package io.github.student.agile.exception;

import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.exception.handler.ApiExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpStatus.NOT_FOUND;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler apiExceptionHandler = new ApiExceptionHandler();

    @Test
    @DisplayName("given sprint not found exception, when handling it, then problem detail with 404 status is returned")
    void shouldReturnNotFoundStatusWhenSprintNotFoundExceptionIsHandled() {
        SprintNotFoundException exception = new SprintNotFoundException();

        ProblemDetail problemDetail = apiExceptionHandler.handleNotFound(exception);

        assertEquals(NOT_FOUND.value(), problemDetail.getStatus());
    }

    @Test
    @DisplayName("given sprint not found exception, when handling it, then problem detail contains sprint missing message")
    void shouldReturnSprintMissingMessageWhenSprintNotFoundExceptionIsHandled() {
        SprintNotFoundException exception = new SprintNotFoundException();

        ProblemDetail problemDetail = apiExceptionHandler.handleNotFound(exception);

        assertEquals(SPRINT_DOES_NOT_EXISTS, problemDetail.getDetail());
    }

    @Test
    @DisplayName("given project not found exception, when handling it, then problem detail with 404 status is returned")
    void shouldReturnNotFoundStatusWhenProjectNotFoundExceptionIsHandled() {
        ProjectNotFoundException exception = new ProjectNotFoundException();

        ProblemDetail problemDetail = apiExceptionHandler.handleNotFound(exception);

        assertEquals(NOT_FOUND.value(), problemDetail.getStatus());
    }
}
