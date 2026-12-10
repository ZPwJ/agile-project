package io.github.student.agile.comment;

import io.github.student.agile.common.exception.ResourceNotFoundException;
import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.common.exception.ExceptionMessages.COMMENT_DOES_NOT_EXISTS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = CommentRestController.class, properties = "jwt.auth.converter.resource-id=agile-project-server")
@Import({SecurityConfig.class, JwtAuthConverter.class})
class CommentRestControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private CommentService commentService;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void addCommentToIssueTest() throws Exception {
        CommentMRO request = CommentMRO.builder().issueID(1).body("Looks good").build();
        when(commentService.addCommentToIssue(request)).thenReturn(new CommentDTO(5, "Looks good", createCurrentLoggedInUser()));

        mockMvc.perform(post("/api/comment").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"issueID\":1,\"body\":\"Looks good\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commentID").value(5))
                .andExpect(jsonPath("$.author.uuid").value(createCurrentLoggedInUser().getUuid()));
    }

    @Test
    void updateCommentTest() throws Exception {
        CommentMRO request = CommentMRO.builder().commentID(5).body("Edited").build();
        when(commentService.updateComment(request)).thenReturn(new CommentDTO(5, "Edited", createCurrentLoggedInUser()));

        mockMvc.perform(put("/api/comment").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"commentID\":5,\"body\":\"Edited\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("Edited"));
    }

    @Test
    void updateComment_malformedBodyIsBadRequestTest() throws Exception {
        mockMvc.perform(put("/api/comment").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteCommentTest() throws Exception {
        mockMvc.perform(delete("/api/comment/5").with(jwt())).andExpect(status().isOk());

        verify(commentService).deleteComment(5);
    }

    @Test
    void deleteComment_notFoundTest() throws Exception {
        doThrow(new ResourceNotFoundException(COMMENT_DOES_NOT_EXISTS)).when(commentService).deleteComment(5);

        mockMvc.perform(delete("/api/comment/5").with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(COMMENT_DOES_NOT_EXISTS));
    }

    @Test
    void deleteComment_invalidIdIsBadRequestTest() throws Exception {
        mockMvc.perform(delete("/api/comment/abc").with(jwt())).andExpect(status().isBadRequest());
    }
}
