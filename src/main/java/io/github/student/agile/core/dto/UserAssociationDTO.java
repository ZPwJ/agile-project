package io.github.student.agile.core.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class UserAssociationDTO {

    private String email;
    private Integer projectID;
}
