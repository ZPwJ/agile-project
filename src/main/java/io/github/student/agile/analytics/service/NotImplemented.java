package io.github.student.agile.analytics.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Response of the placeholder services. Remove together with the last of them.
 */
final class NotImplemented {

    private NotImplemented() {
    }

    static ResponseStatusException forIssue(String issue) {
        return new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED, "Not implemented yet, see issue " + issue);
    }
}
