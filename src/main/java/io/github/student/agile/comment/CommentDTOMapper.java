package io.github.student.agile.comment;

import io.github.student.agile.user.UserDTO;
import io.github.student.agile.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class CommentDTOMapper {

    private final UserService userService;

    public CommentDTO map(Comment from, UserDTO userDTO) {
        return CommentDTO.builder()
                .commentID(from.getId())
                .body(from.getBody())
                .author(userDTO)
                .build();
    }

    public CommentDTO mapV2(Comment from) {
        return CommentDTO.builder()
                .commentID(from.getId())
                .body(from.getBody())
                .author(userService.getUserByUUID(from.getCreatedBy()))
                .build();
    }
}
