package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SprintDTO {

    private Integer id;
    private String name;

    @Schema(description = "Planned sprint start date. If empty when the sprint is started, it is set to the start moment. The actual start is in startedAt.")
    private ZonedDateTime startTime;

    @Schema(description = "Actual moment the sprint was started. Empty for sprints not started yet and for sprints started before this field was introduced.", accessMode = READ_ONLY)
    private ZonedDateTime startedAt;

    @Schema(description = "Actual moment the sprint was finished. Empty until the sprint is stopped.", accessMode = READ_ONLY)
    private ZonedDateTime endedAt;

    private Boolean active;
    private String sprintGoal;
    private Integer projectID;
}
