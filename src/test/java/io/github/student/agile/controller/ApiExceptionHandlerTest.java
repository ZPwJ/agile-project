package io.github.student.agile.controller;

import io.github.student.agile.exception.definition.BusinessRuleException;
import io.github.student.agile.exception.definition.ForbiddenOperationException;
import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.controller.ApiExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACCESS_DENIED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTION_NOT_ALLOWED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTIVE_SPRINT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.INVALID_DATE_PARAMETER;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NULL_IDENTIFIER;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_ID_EMPTY;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.UNEXPECTED_ERROR;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the status code and the uniform error body for every exception type handled by {@link ApiExceptionHandler}.
 * Uses a standalone MockMvc with a test controller that throws the exceptions, so no Spring context is needed.
 */
class ApiExceptionHandlerTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void resourceNotFound_returns404() throws Exception {
        expectError(mvc.perform(get("/test/not-found")), 404, "Not Found", "/test/not-found")
                .andExpect(jsonPath("$.message", is(SPRINT_DOES_NOT_EXISTS)));
    }

    @Test
    void businessRuleViolation_returns409() throws Exception {
        expectError(mvc.perform(get("/test/business-rule")), 409, "Conflict", "/test/business-rule")
                .andExpect(jsonPath("$.message", is(ACTIVE_SPRINT_EXISTS)));
    }

    @Test
    void forbiddenOperation_returns403() throws Exception {
        expectError(mvc.perform(get("/test/forbidden")), 403, "Forbidden", "/test/forbidden")
                .andExpect(jsonPath("$.message", is(ACTION_NOT_ALLOWED)));
    }

    @Test
    void accessDenied_returns403WithGenericMessage() throws Exception {
        expectError(mvc.perform(get("/test/access-denied")), 403, "Forbidden", "/test/access-denied")
                .andExpect(jsonPath("$.message", is(ACCESS_DENIED)));
    }

    @Test
    void invalidRequest_returns400() throws Exception {
        expectError(mvc.perform(get("/test/invalid-request")), 400, "Bad Request", "/test/invalid-request")
                .andExpect(jsonPath("$.message", is(PROJECT_ID_EMPTY)));
    }

    @Test
    void nullIdentifier_returns400() throws Exception {
        expectError(mvc.perform(get("/test/null-identifier")), 400, "Bad Request", "/test/null-identifier")
                .andExpect(jsonPath("$.message", is(NULL_IDENTIFIER)));
    }

    @Test
    void invalidPathVariableType_returns400() throws Exception {
        expectError(mvc.perform(get("/test/number/abc")), 400, "Bad Request", "/test/number/abc")
                .andExpect(jsonPath("$.message", not(containsString("YYYY-MM-DD"))));
    }

    @Test
    void invalidDateParameter_returns400WithParameterNameAndExpectedFormat() throws Exception {
        expectError(mvc.perform(get("/test/date").param("day", "01.11.2026")), 400, "Bad Request", "/test/date")
                .andExpect(jsonPath("$.message", is(INVALID_DATE_PARAMETER.formatted("day"))))
                .andExpect(jsonPath("$.message", is("Parameter 'day' must be a date in format YYYY-MM-DD")));
    }

    @Test
    void missingRequestParameter_returns400() throws Exception {
        expectError(mvc.perform(get("/test/param")), 400, "Bad Request", "/test/param")
                .andExpect(jsonPath("$.message", containsString("value")));
    }

    @Test
    void malformedJsonBody_returns400() throws Exception {
        expectError(mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{")),
                400, "Bad Request", "/test/body");
    }

    @Test
    void failedValidation_returns400WithFieldErrors() throws Exception {
        expectError(mvc.perform(post("/test/validation")), 400, "Bad Request", "/test/validation")
                .andExpect(jsonPath("$.message", is("estimation: must be greater than or equal to 0")));
    }

    @Test
    void unsupportedHttpMethod_returns405() throws Exception {
        expectError(mvc.perform(post("/test/not-found")), 405, "Method Not Allowed", "/test/not-found");
    }

    @Test
    void unsupportedHttpMethod_keepsAllowHeader() throws Exception {
        mvc.perform(post("/test/not-found"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")));
    }

    // --- the body is JSON whatever the Accept header is (e.g. text/csv for the CSV export) ---

    @Test
    void ownException_withAcceptTextCsv_isReturnedAsJson() throws Exception {
        expectError(mvc.perform(get("/test/not-found").accept("text/csv")), 404, "Not Found", "/test/not-found")
                .andExpect(jsonPath("$.message", is(SPRINT_DOES_NOT_EXISTS)));
    }

    @Test
    void springException_withAcceptTextCsv_isReturnedAsJson() throws Exception {
        expectError(mvc.perform(get("/test/param").accept("text/csv")), 400, "Bad Request", "/test/param");
    }

    @Test
    void unexpectedException_returns500WithoutInternalDetails() throws Exception {
        expectError(mvc.perform(get("/test/unexpected")), 500, "Internal Server Error", "/test/unexpected")
                .andExpect(jsonPath("$.message", is(UNEXPECTED_ERROR)))
                .andExpect(content().string(not(containsString("internal details"))))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void illegalArgumentFromLibrary_returns500WithoutInternalDetails() throws Exception {
        expectError(mvc.perform(get("/test/library-illegal-argument")), 500, "Internal Server Error",
                "/test/library-illegal-argument")
                .andExpect(jsonPath("$.message", is(UNEXPECTED_ERROR)));
    }

    private static ResultActions expectError(ResultActions result, int status, String error, String path)
            throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status", is(status)))
                .andExpect(jsonPath("$.error", is(error)))
                .andExpect(jsonPath("$.message", notNullValue()))
                .andExpect(jsonPath("$.path", is(path)));
    }

    /** Parameters are unused on purpose: they only make Spring bind (and fail to bind) request data. */
    @SuppressWarnings("unused")
    @RestController
    @RequestMapping("/test")
    public static class ThrowingController {

        @GetMapping("/not-found")
        public void notFound() {
            throw new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS);
        }

        @GetMapping("/business-rule")
        public void businessRule() {
            throw new BusinessRuleException(ACTIVE_SPRINT_EXISTS);
        }

        @GetMapping("/forbidden")
        public void forbidden() {
            throw new ForbiddenOperationException(ACTION_NOT_ALLOWED);
        }

        @GetMapping("/access-denied")
        public void accessDenied() {
            throw new AccessDeniedException("Access is denied");
        }

        @GetMapping("/invalid-request")
        public void invalidRequest() {
            throw new InvalidRequestException(PROJECT_ID_EMPTY);
        }

        @GetMapping("/null-identifier")
        public void nullIdentifier() {
            throw new NullIdentifierException();
        }

        @GetMapping("/number/{id}")
        public void number(@PathVariable Integer id) {
        }

        @GetMapping("/param")
        public void param(@RequestParam Integer value) {
        }

        @GetMapping("/date")
        public void date(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
        }

        @PostMapping("/body")
        public void body(@RequestBody Map<String, Object> body) {
        }

        @PostMapping("/validation")
        public void validation() throws Exception {
            BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "issue");
            bindingResult.addError(new FieldError("issue", "estimation", "must be greater than or equal to 0"));
            MethodParameter parameter = new MethodParameter(ThrowingController.class.getMethod("validation"), -1);
            throw new MethodArgumentNotValidException(parameter, bindingResult);
        }

        @GetMapping("/unexpected")
        public void unexpected() {
            throw new IllegalStateException("internal details: database connection failed");
        }

        @GetMapping("/library-illegal-argument")
        public void libraryIllegalArgument() {
            throw new IllegalArgumentException("internal library message");
        }
    }
}
