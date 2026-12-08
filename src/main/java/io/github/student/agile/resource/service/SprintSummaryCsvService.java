package io.github.student.agile.resource.service;

import java.time.ZonedDateTime;

public interface SprintSummaryCsvService {

    String exportProjectSprintsSummary(Integer projectID, ZonedDateTime from, ZonedDateTime to);
}
