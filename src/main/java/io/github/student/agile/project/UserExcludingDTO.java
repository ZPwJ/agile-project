package io.github.student.agile.project;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
class UserExcludingDTO {

    private String userUUID;
    private Integer projectID;
}
