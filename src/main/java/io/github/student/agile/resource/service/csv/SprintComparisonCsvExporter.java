package io.github.student.agile.resource.service.csv;

import io.github.student.agile.resource.dto.ProjectSprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintComparisonItemDTO;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

@Component
public class SprintComparisonCsvExporter {

    static final String UTF8_BOM = "\uFEFF";

    static final List<String> HEADER = List.of(
            "projectId",
            "sprintId",
            "sprintName",
            "startDate",
            "endDate",
            "completedIssues",
            "uncompletedIssues",
            "velocity"
    );

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    public String export(ProjectSprintComparisonDTO comparison) {
        CsvWriter writer = new CsvWriter().writeRow(HEADER);
        sprintsOf(comparison).forEach(sprint -> writer.writeRow(toCsvValues(sprint)));
        return writer.build();
    }

    public byte[] exportAsUtf8Bytes(ProjectSprintComparisonDTO comparison) {
        return (UTF8_BOM + export(comparison)).getBytes(StandardCharsets.UTF_8);
    }

    public String buildFileName(ProjectSprintComparisonDTO comparison) {
        StringBuilder name = new StringBuilder("sprint-comparison-project-").append(comparison.getProjectId());
        if (comparison.getFrom() != null) {
            name.append("_from-").append(comparison.getFrom());
        }
        if (comparison.getTo() != null) {
            name.append("_to-").append(comparison.getTo());
        }
        return name.append(".csv").toString();
    }

    private static List<SprintComparisonItemDTO> sprintsOf(ProjectSprintComparisonDTO comparison) {
        return comparison.getSprints() == null ? List.of() : comparison.getSprints();
    }

    private static List<String> toCsvValues(SprintComparisonItemDTO sprint) {
        return Arrays.asList(
                toText(sprint.getProjectId()),
                toText(sprint.getSprintId()),
                sprint.getSprintName(),
                formatDate(sprint.getStartDate()),
                formatDate(sprint.getEndDate()),
                toText(sprint.getCompletedIssues()),
                toText(sprint.getUncompletedIssues()),
                toText(sprint.getVelocity())
        );
    }

    private static String toText(Integer value) {
        return value == null ? null : value.toString();
    }

    private static String formatDate(ZonedDateTime date) {
        return date == null ? null : DATE_FORMAT.format(date.withZoneSameInstant(ZoneOffset.UTC));
    }
}