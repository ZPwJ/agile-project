package io.github.student.agile.core.mapper;

import io.github.student.agile.core.domain.Comment;
import io.github.student.agile.core.dto.CommentDTO;
import io.github.student.agile.core.dto.UserDTO;
import io.github.student.agile.core.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CommentDTOMapper {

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
