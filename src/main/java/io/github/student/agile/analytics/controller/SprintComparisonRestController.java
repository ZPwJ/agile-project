
package io.github.student.agile.analytics.controller;

import io.github.student.agile.analytics.dto.ApiErrorDTO;
import io.github.student.agile.analytics.dto.SprintComparisonDTO;
import io.github.student.agile.analytics.service.SprintComparisonCsvService;
import io.github.student.agile.analytics.service.SprintComparisonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/scrum-project/{projectId}/sprint-comparison")
@RequiredArgsConstructor
@Tag(name = "Sprint Comparison", description = "Porównywanie sprintów oraz eksport zestawień")
public class SprintComparisonRestController {

    private static final MediaType TEXT_CSV =
            new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final SprintComparisonService sprintComparisonService;
    private final SprintComparisonCsvService sprintComparisonCsvService;

    @Operation(
            summary = "Porównaj sprinty projektu",
            description = "Zwraca zestawienie sprintów wskazanego projektu. "
                    + "Opcjonalne parametry from i to filtrują sprinty "
                    + "na podstawie nakładania się ich okresów. "
                    + "Daty podawane są w formacie yyyy-MM-dd."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Zestawienie sprintów zostało zwrócone",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = SprintComparisonDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Nieprawidłowy format daty lub from późniejsze niż to",
                    content = @Content(
                            schema = @Schema(implementation = ApiErrorDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Brak lub nieprawidłowy token JWT"
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Użytkownik nie ma dostępu do projektu",
                    content = @Content(
                            schema = @Schema(implementation = ApiErrorDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Projekt nie istnieje",
                    content = @Content(
                            schema = @Schema(implementation = ApiErrorDTO.class)
                    )
            )
    })
    @GetMapping
    public ResponseEntity<SprintComparisonDTO> getComparison(
            @Parameter(
                    description = "Identyfikator projektu",
                    example = "3",
                    required = true
            )
            @PathVariable Integer projectId,

            @Parameter(
                    description = "Data początkowa filtra (yyyy-MM-dd)",
                    example = "2026-03-01"
            )
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @Parameter(
                    description = "Data końcowa filtra (yyyy-MM-dd)",
                    example = "2026-03-31"
            )
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) {

        return ResponseEntity.ok(
                sprintComparisonService.compare(projectId, from, to)
        );
    }

    @Operation(
            summary = "Eksportuj porównanie sprintów do CSV",
            description = "Generuje plik CSV zawierający zestawienie sprintów "
                    + "wskazanego projektu. Obsługuje te same opcjonalne "
                    + "filtry dat co endpoint porównania. "
                    + "Format eksportu jest zgodny z RFC 4180."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Plik CSV został wygenerowany",
                    content = @Content(
                            mediaType = "text/csv",
                            schema = @Schema(type = "string", format = "binary")
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Nieprawidłowy format daty lub from późniejsze niż to",
                    content = @Content(
                            schema = @Schema(implementation = ApiErrorDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Brak lub nieprawidłowy token JWT"
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Użytkownik nie ma dostępu do projektu",
                    content = @Content(
                            schema = @Schema(implementation = ApiErrorDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Projekt nie istnieje",
                    content = @Content(
                            schema = @Schema(implementation = ApiErrorDTO.class)
                    )
            )
    })
    @GetMapping(value = "/csv", produces = "text/csv")
    public ResponseEntity<String> exportComparison(
            @Parameter(
                    description = "Identyfikator projektu",
                    example = "3",
                    required = true
            )
            @PathVariable Integer projectId,

            @Parameter(
                    description = "Data początkowa filtra (yyyy-MM-dd)",
                    example = "2026-03-01"
            )
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @Parameter(
                    description = "Data końcowa filtra (yyyy-MM-dd)",
                    example = "2026-03-31"
            )
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) {

        String csv = sprintComparisonCsvService.export(projectId, from, to);

        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("sprint-comparison-project-" + projectId + ".csv")
                .build();

        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(csv);
    }
}
