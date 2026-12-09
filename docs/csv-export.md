# CSV Export Notes (WF-7)

## Purpose
This document captures the key implementation decisions and assumptions introduced for exporting the project sprint comparison to a CSV file.

## Implemented Changes

### 1) New CSV writer
- Added `CsvWriter` (`src/main/java/io/github/student/agile/resource/service/csv/CsvWriter.java`)
- Writes rows in CSV format compliant with RFC 4180.

### 2) New CSV exporter
- Added `SprintComparisonCsvExporter` (`src/main/java/io/github/student/agile/resource/service/csv/SprintComparisonCsvExporter.java`)

Exporter input:
- `ProjectSprintComparisonDTO` (result of `SprintComparisonService.compareProjectSprints(...)`)

Exporter output:
- CSV file content (UTF-8 bytes) and file name

### 3) New export endpoint
- Added `SprintComparisonExportRestController` (`src/main/java/io/github/student/agile/resource/controller/SprintComparisonExportRestController.java`)
- Endpoint: `GET /api/analytics/projects/{projectId}/sprints/comparison/export`
- Optional query parameters: `from`, `to` (ISO-8601 date, `yyyy-MM-dd`)

### 4) Error handler update
- `ApiExceptionHandler` now sets `Content-Type: application/json` explicitly on all error responses.
- Error codes, messages and HTTP statuses are unchanged.

## Business Rules and Assumptions

### Same data as the comparison endpoint
- The export calls the same `SprintComparisonService.compareProjectSprints(projectId, from, to)` as `GET /api/analytics/projects/{projectId}/sprints/comparison`.
- Validation, project scoping, date filtering (overlap rule) and ordering (`startDate ASC`, `sprintId ASC`) are therefore identical.
- The CSV contains the same sprints in the same order as the JSON `sprints` array.
- The export performs no database queries of its own.

### CSV columns
- `projectId`
- `sprintId`
- `sprintName`
- `startDate`
- `endDate`
- `completedIssues`
- `uncompletedIssues`
- `velocity` (story points)

### File format
- Comma separator, CRLF line endings (also after the last row).
- Header row is always present.
- UTF-8 with byte order mark, so that Excel displays non-ASCII sprint names correctly.
- Dates are ISO-8601 in UTC, e.g. `2026-11-02T08:00:00Z`.

### Escaping rule
- A value containing a comma, a double quote or a line break is enclosed in double quotes.
- A double quote inside a value is doubled, e.g. `Release "2.0", hotfix` is written as `"Release ""2.0"", hotfix"`.

### Missing values
- Missing values (e.g. no sprint name or no end date) are written as empty fields.
- The number of columns never changes.

### Empty export
- A project without sprints, or without sprints in the given date range, produces a file with the header row only.

### HTTP response
- `Content-Type: text/csv;charset=UTF-8`
- `Content-Disposition: attachment; filename="sprint-comparison-project-{projectId}[_from-{from}][_to-{to}].csv"`

### Excel limitation
- Excel with Polish regional settings expects `;` as the separator by default.
- If columns are not split after opening the file, use Data -> From Text/CSV and choose the comma separator.
- The file stays comma-separated as required by RFC 4180.

## API Error Handling
- Errors are returned by `ApiExceptionHandler` in the common JSON format, also when the client sent `Accept: text/csv`.
- `from` after `to` -> HTTP 400 with error code `INVALID_DATE_RANGE`.
- Invalid parameter format (e.g. `from=31-12-2026`) -> HTTP 400 with error code `VALIDATION_ERROR`.
- Project not found -> HTTP 404 with error code `PROJECT_NOT_FOUND`.
- Completed sprint without snapshot -> HTTP 409 with error code `SPRINT_SNAPSHOT_NOT_FOUND`.

## Tests
- `CsvWriterTest` (unit): escaping of commas, quotes and line breaks, empty and null values, CRLF, non-ASCII characters.
- `SprintComparisonCsvExporterTest` (unit): header and column order, field mapping, UTC dates, empty export, byte order mark, file name.
- `SprintComparisonExportRestControllerIntegrationTest` (integration, real service and H2): HTTP headers, exact file content, date filter, CSV equal to JSON comparison, other projects excluded, empty export, errors 400/404/409.