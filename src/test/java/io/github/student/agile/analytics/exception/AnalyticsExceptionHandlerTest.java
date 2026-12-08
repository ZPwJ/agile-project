package io.github.student.agile.analytics.exception;

import io.github.student.agile.analytics.exception.AnalyticsExceptionHandler.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link AnalyticsExceptionHandler}: every handled exception becomes
 * a JSON error with the HTTP status and a message.
 */
class AnalyticsExceptionHandlerTest {

    private final AnalyticsExceptionHandler handler = new AnalyticsExceptionHandler();

    @Test
    void notFoundBecomes404() {
        ResponseEntity<ErrorResponse> response =
                handler.notFound(new AnalyticsNotFoundException("Sprint not found: 999999"));

        assertError(response, HttpStatus.NOT_FOUND, "Sprint not found: 999999");
    }

    @Test
    void invalidArgumentBecomes400() {
        ResponseEntity<ErrorResponse> response =
                handler.invalidArgument(new IllegalArgumentException("Parameter 'from' must not be after 'to'"));

        assertError(response, HttpStatus.BAD_REQUEST, "Parameter 'from' must not be after 'to'");
    }

    @Test
    void wrongParameterTypeBecomes400WithParameterName() {
        MethodArgumentTypeMismatchException exception = mock(MethodArgumentTypeMismatchException.class);
        when(exception.getName()).thenReturn("sprintId");

        assertError(handler.invalidType(exception), HttpStatus.BAD_REQUEST, "Invalid value for parameter: sprintId");
    }

    @Test
    void invalidBodyBecomes400() {
        MethodArgumentNotValidException exception = mock(MethodArgumentNotValidException.class);

        assertError(handler.invalidBody(exception), HttpStatus.BAD_REQUEST, "Invalid request body");
    }

    private static void assertError(ResponseEntity<ErrorResponse> response, HttpStatus status, String message) {
        assertEquals(status, response.getStatusCode());
        assertEquals(status.value(), response.getBody().status());
        assertEquals(message, response.getBody().message());
    }
}
