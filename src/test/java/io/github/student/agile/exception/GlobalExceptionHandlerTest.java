package io.github.student.agile.exception;

import io.github.student.agile.exception.definition.BusinessRuleViolationException;
import io.github.student.agile.exception.definition.ConflictException;
import io.github.student.agile.exception.definition.ForbiddenOperationException;
import io.github.student.agile.exception.definition.InvalidDateRangeException;
import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.exception.handler.GlobalExceptionHandler;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies the mapping exception -> HTTP status and the unified JSON error body.
 * Uses a standalone MockMvc with a stub controller, so no database or security context is needed.
 */
class GlobalExceptionHandlerTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void resourceNotFound_returns404() throws Exception {
        assertError(mvc.perform(get("/test/not-found")), 404, "Not Found", "RESOURCE_NOT_FOUND", "Sprint with given ID does not exists");
    }

    @Test
    void invalidDateRange_returns400() throws Exception {
        assertError(mvc.perform(get("/test/date-range")), 400, "Bad Request", "INVALID_DATE_RANGE", "Start date must not be after end date");
    }

    @Test
    void invalidRequest_returns400() throws Exception {
        assertError(mvc.perform(get("/test/invalid-request")), 400, "Bad Request", "INVALID_REQUEST", "ProjectID field is empty");
    }

    @Test
    void nullIdentifier_returns400() throws Exception {
        assertError(mvc.perform(get("/test/null-id")), 400, "Bad Request", "INVALID_REQUEST", "Identifier cannot be null value");
    }

    @Test
    void conflict_returns409() throws Exception {
        assertError(mvc.perform(get("/test/conflict")), 409, "Conflict", "CONFLICT", "name is not unique");
    }

    @Test
    void businessRuleViolation_returns422() throws Exception {
        assertError(mvc.perform(get("/test/business-rule")), 422, "Unprocessable Entity", "BUSINESS_RULE_VIOLATION", "sprint is empty");
    }

    @Test
    void forbiddenOperation_returns403() throws Exception {
        assertError(mvc.perform(get("/test/forbidden")), 403, "Forbidden", "FORBIDDEN", "not allowed");
    }

    @Test
    void springAccessDenied_returns403WithoutInternalMessage() throws Exception {
        assertError(mvc.perform(get("/test/access-denied")), 403, "Forbidden", "FORBIDDEN", "Access denied")
                .andExpect(content().string(not(containsString("secret-role"))));
    }

    @Test
    void constraintViolation_returns400() throws Exception {
        mvc.perform(get("/test/constraint"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void invalidBody_returns400WithFieldDetails() throws Exception {
        mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("name"))
                .andExpect(jsonPath("$.details[0].message", notNullValue()))
                .andExpect(jsonPath("$.path").value("/test/body"));
    }

    @Test
    void malformedJson_returns400WithoutParserDetails() throws Exception {
        mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(content().string(not(containsString("JsonParseException"))))
                .andExpect(content().string(not(containsString("com.fasterxml"))));
    }

    @Test
    void wrongParameterType_returns400() throws Exception {
        mvc.perform(get("/test/param").param("id", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void missingParameter_returns400() throws Exception {
        mvc.perform(get("/test/param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void unsupportedMethod_returns405() throws Exception {
        mvc.perform(post("/test/not-found"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void unexpectedException_returns500WithoutInternals() throws Exception {
        mvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Unexpected error occurred"))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(not(containsString("jdbc:postgresql"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))))
                .andExpect(content().string(not(containsString("at io.github"))));
    }

    private ResultActions assertError(ResultActions result, int status, String error, String code, String message) throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(error))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.path", notNullValue()))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    @RestController
    static class ThrowingController {

        record Body(@NotBlank String name) {
        }

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Sprint with given ID does not exists");
        }

        @GetMapping("/test/date-range")
        void dateRange() {
            throw new InvalidDateRangeException();
        }

        @GetMapping("/test/invalid-request")
        void invalidRequest() {
            throw new InvalidRequestException("ProjectID field is empty");
        }

        @GetMapping("/test/null-id")
        void nullId() {
            throw new NullIdentifierException();
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new ConflictException("name is not unique");
        }

        @GetMapping("/test/business-rule")
        void businessRule() {
            throw new BusinessRuleViolationException("sprint is empty");
        }

        @GetMapping("/test/forbidden")
        void forbidden() {
            throw new ForbiddenOperationException("not allowed");
        }

        @GetMapping("/test/access-denied")
        void accessDenied() {
            throw new AccessDeniedException("requires secret-role");
        }

        @GetMapping("/test/constraint")
        void constraint() {
            throw new ConstraintViolationException("internal detail", Set.of());
        }

        @PostMapping("/test/body")
        void body(@Valid @RequestBody Body body) {
        }

        @GetMapping("/test/param")
        void param(@RequestParam Integer id) {
        }

        @GetMapping("/test/boom")
        void boom() {
            throw new IllegalStateException("could not connect to jdbc:postgresql://db:5432/agile");
        }
    }
}
