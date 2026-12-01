package io.github.student.agile.resource.dto;

public record SprintReportDTO(
        Integer sprintId,
        String sprintName,
        int completedIssues,
        int uncompletedIssues,
        int totalStoryPoints,
        int velocity) {
}
