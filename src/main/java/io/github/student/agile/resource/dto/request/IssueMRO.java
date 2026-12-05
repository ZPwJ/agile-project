package io.github.student.agile.resource.dto.request;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_ESTIMATION_NEGATIVE;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class IssueMRO {

    private Integer issueID;
    private String name;
    private String description;
    /** Story points; {@code null} means no estimation. */
    @Min(value = 0, message = ISSUE_ESTIMATION_NEGATIVE)
    private Integer estimation;
    private Integer projectID;
    private Integer issueTypeID;
    private Integer issuePriorityID;
}
