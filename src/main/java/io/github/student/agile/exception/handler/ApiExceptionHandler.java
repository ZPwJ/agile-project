package io.github.student.agile.exception.handler;

import io.github.student.agile.exception.definition.FinishedSprintModificationException;
import io.github.student.agile.exception.definition.InvalidDateRangeException;
import io.github.student.agile.exception.definition.IssueNotFoundException;
import io.github.student.agile.exception.definition.IssueNotInSprintException;
import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(SprintNotFoundException.class)
    public ProblemDetail handleNotFound(SprintNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(ProjectNotFoundException.class)
    public ProblemDetail handleNotFound(ProjectNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(IssueNotFoundException.class)
    public ProblemDetail handleNotFound(IssueNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(InvalidDateRangeException.class)
    public ProblemDetail handleBadRequest(InvalidDateRangeException exception) {
        return ProblemDetail.forStatusAndDetail(BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(FinishedSprintModificationException.class)
    public ProblemDetail handleConflict(FinishedSprintModificationException exception) {
        return ProblemDetail.forStatusAndDetail(CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(IssueNotInSprintException.class)
    public ProblemDetail handleConflict(IssueNotInSprintException exception) {
        return ProblemDetail.forStatusAndDetail(CONFLICT, exception.getMessage());
    }
}
