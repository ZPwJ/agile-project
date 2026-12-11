package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class IssueDTO {

    private Integer issueID;
    private String name;
    private String description;
    @Schema(
            description = "Estymacja zadania wyrażona w story points (SP). Jest to względna miara pracy, a nie liczba godzin ani dni.",
            example = "5",
            nullable = true
    )
    private Integer estimation;
    private UserDTO reporter;
    private UserDTO assignee;
    private Integer issueTypeID;
    private Integer issuePriorityID;
    private Integer issueStatusID;
    private Integer projectID;
    private Integer sprintID;
    private List<CommentDTO> comments;
    private ZonedDateTime doneDate;
}
