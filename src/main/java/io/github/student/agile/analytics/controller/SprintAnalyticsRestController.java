
package io.github.student.agile.analytics.controller;

import io.github.student.agile.analytics.dto.BurndownDTO;
import io.github.student.agile.analytics.dto.BurnupDTO;
import io.github.student.agile.analytics.dto.SprintReportDTO;
import io.github.student.agile.analytics.service.SprintChartService;
import io.github.student.agile.analytics.service.SprintReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sprint/{sprintId}")
@RequiredArgsConstructor
@Tag(name = "Sprint Analytics", description = "Raporty i wykresy analityczne sprintów")
public class SprintAnalyticsRestController {

    private final SprintReportService sprintReportService;
    private final SprintChartService sprintChartService;

    @Operation(
            summary = "Pobierz raport sprintu",
            description = "Zwraca raport sprintu zawierający jego stan, "
                    + "liczbę zadań, velocity oraz estymacje."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Raport sprintu został zwrócony",
                    content = @Content(schema = @Schema(implementation = SprintReportDTO.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Brak lub nieprawidłowy token JWT"
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Użytkownik nie ma dostępu do projektu",
                    content = @Content(schema = @Schema(
                            implementation = io.github.student.agile.analytics.dto.ApiErrorDTO.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Sprint nie istnieje",
                    content = @Content(schema = @Schema(
                            implementation = io.github.student.agile.analytics.dto.ApiErrorDTO.class))
            )
    })
    @GetMapping("/report")
    public ResponseEntity<SprintReportDTO> getReport(
            @Parameter(description = "Identyfikator sprintu", example = "12")
            @PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintReportService.getReport(sprintId));
    }

    @Operation(
            summary = "Pobierz wykres burndown",
            description = "Zwraca chronologiczne punkty przedstawiające "
                    + "pozostałą pracę w sprincie w story points. "
                    + "Jeżeli historia jest niedostępna, zwracana jest pusta lista punktów."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Dane wykresu burndown",
                    content = @Content(schema = @Schema(implementation = BurndownDTO.class))
            ),
            @ApiResponse(responseCode = "401", description = "Brak lub nieprawidłowy token JWT"),
            @ApiResponse(
                    responseCode = "403",
                    description = "Użytkownik nie ma dostępu do projektu",
                    content = @Content(schema = @Schema(
                            implementation = io.github.student.agile.analytics.dto.ApiErrorDTO.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Sprint nie istnieje",
                    content = @Content(schema = @Schema(
                            implementation = io.github.student.agile.analytics.dto.ApiErrorDTO.class))
            )
    })
    @GetMapping("/burndown")
    public ResponseEntity<BurndownDTO> getBurndown(
            @Parameter(description = "Identyfikator sprintu", example = "12")
            @PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintChartService.getBurndown(sprintId));
    }

    @Operation(
            summary = "Pobierz wykres burnup",
            description = "Zwraca chronologiczne punkty przedstawiające "
                    + "ukończone story points oraz całkowity zakres sprintu."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Dane wykresu burnup",
                    content = @Content(schema = @Schema(implementation = BurnupDTO.class))
            ),
            @ApiResponse(responseCode = "401", description = "Brak lub nieprawidłowy token JWT"),
            @ApiResponse(
                    responseCode = "403",
                    description = "Użytkownik nie ma dostępu do projektu",
                    content = @Content(schema = @Schema(
                            implementation = io.github.student.agile.analytics.dto.ApiErrorDTO.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Sprint nie istnieje",
                    content = @Content(schema = @Schema(
                            implementation = io.github.student.agile.analytics.dto.ApiErrorDTO.class))
            )
    })
    @GetMapping("/burnup")
    public ResponseEntity<BurnupDTO> getBurnup(
            @Parameter(description = "Identyfikator sprintu", example = "12")
            @PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintChartService.getBurnup(sprintId));
    }
}
