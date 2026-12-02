package io.github.student.agile.exception;

import io.github.student.agile.exception.definition.BusinessRuleViolationException;
import io.github.student.agile.exception.definition.ForbiddenOperationException;
import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.exception.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Mapping of each exception type to a status, checked on a controller made only for this test. */
class GlobalExceptionHandlerTest {

    private static final String INTERNAL_DETAIL = "SQL [select * from secret_table] failed at com.example.Dao";

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void domainExceptionsMapToTheirStatusAndKeepTheMessage() throws Exception {
        expect("not-found", 404, "Not Found", "missing");
        expect("invalid", 400, "Bad Request", "invalid");
        expect("null-id", 400, "Bad Request", "Identifier cannot be null value");
        expect("forbidden", 403, "Forbidden", "forbidden");
        expect("conflict", 409, "Conflict", "conflict");
    }

    @Test
    void responseStatusExceptionKeepsItsStatusAndReason() throws Exception {
        expect("status", 409, "Conflict", "The sprint has not started yet");
    }

    @Test
    void unexpectedExceptionReturns500WithoutInternalDetails() throws Exception {
        mvc.perform(get("/throw/{kind}", "unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(jsonPath("$.path").value("/throw/unexpected"))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(content().string(not(containsString("secret_table"))))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void errorIsJsonEvenWhenOnlyCsvIsAccepted() throws Exception {
        mvc.perform(get("/throw/{kind}", "not-found").accept("text/csv"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").value("missing"));
    }

    private void expect(String kind, int status, String error, String message) throws Exception {
        mvc.perform(get("/throw/{kind}", kind))
                .andExpect(status().is(status))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(error))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.path").value("/throw/" + kind));
    }

    @RestController
    static class ThrowingController {

        @GetMapping("/throw/{kind}")
        String fail(@PathVariable String kind) {
            throw switch (kind) {
                case "not-found" -> new ResourceNotFoundException("missing");
                case "invalid" -> new InvalidRequestException("invalid");
                case "null-id" -> new NullIdentifierException();
                case "forbidden" -> new ForbiddenOperationException("forbidden");
                case "conflict" -> new BusinessRuleViolationException("conflict");
                case "status" -> new ResponseStatusException(HttpStatus.CONFLICT, "The sprint has not started yet");
                default -> new IllegalStateException(INTERNAL_DETAIL);
            };
        }
    }
}
