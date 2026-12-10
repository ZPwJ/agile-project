package io.github.student.agile.project;

import io.github.student.agile.user.UserDTO;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
class ProjectDetailsDTO extends ProjectDTO {

    private UserDTO owner;
    private List<UserDTO> members;
}
