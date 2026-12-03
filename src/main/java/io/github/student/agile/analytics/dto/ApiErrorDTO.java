package io.github.student.agile.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ApiErrorDTO {

    private Instant timestamp;
    private int status;
    private String code;
    private String message;
    private String path;
}
