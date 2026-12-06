package io.github.student.agile.integration.support;

import org.hamcrest.Matcher;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the uniform error response of {@code ApiExceptionHandler}: {@code {timestamp, status, error, message, path}}
 * (docs/sprint-analytics.md, section 6).
 */
public final class ApiErrorExpectations {

    private ApiErrorExpectations() {
    }

    public static ResultActions expectApiError(ResultActions result, HttpStatus status, String message, String path)
            throws Exception {
        return expectApiError(result, status, is(message), path);
    }

    /** For Spring MVC errors, whose exact message comes from Spring and is matched only partially. */
    public static ResultActions expectApiError(ResultActions result, HttpStatus status, Matcher<? super String> message,
                                               String path) throws Exception {
        return result.andExpect(status().is(status.value()))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status", is(status.value())))
                .andExpect(jsonPath("$.error", is(status.getReasonPhrase())))
                .andExpect(jsonPath("$.message", message))
                .andExpect(jsonPath("$.path", is(path)));
    }
}
