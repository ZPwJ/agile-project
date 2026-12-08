# Sprint analytics

Module that summarises sprint results: sprint report, velocity, burndown/burnup data,
sprint comparison with filtering and CSV export.

## 1. Assumptions

### 1.1. Completed issue
- An issue is **completed** only when its status is `DONE`.
- All other statuses (`TO_DO`, `IN_PROGRESS`, `CODE_REVIEW`, `IN_TESTS`) mean the issue is **not completed**.
- `DONE` is final: the application does not allow changing the status of a `DONE` issue
  (existing rule in `IssueServiceImpl`), so a completed issue never becomes uncompleted.

### 1.2. Estimation
- Unit: **story points** (`Issue.estimation`), returned in responses as `STORY_POINTS`.
- An issue **without an estimation** is counted in issue counts but adds **0 points** to every sum
  (velocity, remaining work, scope). It never causes an error.
- An estimation is never negative, so all chart values stay non-negative (WF-3). `POST /api/issue` and
  `PUT /api/issue` accept an `estimation` of `0` or more, or `null` (no estimation); a negative value is rejected
  with HTTP 400 and the message `estimation: Estimation must be greater than or equal to 0` (see 6), and nothing
  is saved or changed.
- For a sprint with history (see 1.3), reports use the estimation stored in the sprint history
  (`SprintIssueEvent.estimation`), not the current value of `Issue.estimation`.
  A sprint without history uses the current estimations.
- A completed issue counts with its estimation at the moment of completion (`COMPLETED` event);
  later estimation changes of that issue are ignored.

### 1.3. Sprint history
- Changes of an active sprint are stored as `SprintIssueEvent` records:
  `SCOPE_AT_START`, `ADDED`, `REMOVED`, `ESTIMATION_CHANGED`, `COMPLETED`.
- Scope changes during a sprint are taken from `ADDED` / `REMOVED` events.
- If a sprint has **no recorded history**, chart endpoints return an empty `points` list
  with `historyAvailable = false`. No data is guessed.
- A sprint **has history** only when the start of the sprint was recorded, i.e. it has at least one
  `SCOPE_AT_START` event (a sprint cannot be started without issues, so a recorded start always has one).
- A sprint **has no history** when it has not been started yet or was started before events were recorded,
  even if it has later events (`ADDED`, `COMPLETED`, ...). Such partial history is not used, because the scope
  at start is unknown. For such a sprint the sprint report returns `historyAvailable = false` and
  `initialIssueCount = null`; the other metrics are calculated from the issues currently assigned to the sprint
  and their current estimations.

### 1.4. Dates
- Format: **ISO-8601** (`YYYY-MM-DD` for days, full timestamp with offset for date-times).
- Sprint days are calculated in **UTC**.
- Burndown and burnup points are snapshots (`timestamp`, UTC) at the sprint start (`startedAt`),
  every UTC midnight during the sprint and the sprint end (`endDate`, or now for an ongoing sprint).

### 1.5. Date filter (WF-6)
Query parameters `from` and `to` of the sprint comparison (4.4) and its CSV export (4.5): both optional,
format `YYYY-MM-DD` (ISO-8601 date, e.g. `2026-11-10`), both bounds **inclusive**.

- The sprint dates used are the **actual** ones, `startedAt` and `endDate`, converted to days **in UTC**
  (see 1.4). The planned start (`startDate`) is not used. E.g. `2026-03-11T00:30+01:00` is the UTC day `2026-03-10`.
- A sprint without `endDate` is **ongoing**: its end is open.
- A sprint is included when it **overlaps** the range:
  `(to == null || startDay <= to) && (from == null || endDate == null || endDay >= from)`,
  where `startDay`/`endDay` are the UTC days of `startedAt`/`endDate`. So a sprint that starts on `to` or ends on
  `from` is included; one that ended the day before `from` or starts the day after `to` is not.
- Without `from` and `to` all started sprints of the project (active and finished) are included.
- A sprint that has **not been started** (`startedAt == null`) is **never** included, with or without the filter:
  it has no results to compare (see 4.4).
- `from == to` (a one-day range) is valid: it returns the sprints that overlap that day.
- Validation, in this order:
  1. an invalid date (wrong format, e.g. `01.11.2026`, `2026-11-01T00:00:00Z`, or a non-existing day, e.g. `2026-02-30`)
     → `400`, message `Parameter '<name>' must be a date in format YYYY-MM-DD` (e.g. `Parameter 'from' must ...`);
  2. `from` after `to` → `400`, message `Parameter 'from' must not be after 'to'`;
  3. a non-existing project → `404`. The range is validated first, so an invalid range of a non-existing project
     gives `400`.
- The rule is implemented once, in `SprintDateRange` (validation in its factory `SprintDateRange.of`, the rule in
  `includes`). `SprintComparisonService.getProjectSprints` applies it **before** loading the events and calculating
  the metrics, so excluded sprints cost no work. The CSV export (4.5) takes its rows from the same method, so both
  endpoints always have the same filter, validation and error messages.
- Filtering does not change the order of the rows (4.4) and never returns sprints of another project.

### 1.6. API
- All new endpoints use the prefix `/api/analytics`.

### 1.7. Sprint lifecycle
- **Start** (`startSprint`): sets `startedAt` (actual start). The planned `startDate` is kept; if it was empty,
  it is set to the same moment.
- **Stop** (`stopSprint`): sets `active = false`, `isDone = true` and `endDate` (actual end).
  The sprint is **kept in the database** so it can be reported (previously it was deleted).
- Issues are still **unassigned** when the sprint stops, and uncompleted ones go back to the backlog as `TO_DO`,
  so they can be planned in the next sprint as before. The results of a finished sprint therefore come from its
  event history (see 1.3 and 5.1), not from the issues currently assigned to it.
- `DONE` issues stay `DONE` and unassigned after the sprint stops. Adding a `DONE` issue to a sprint is rejected
  with `409` (`DONE_ISSUE_CANNOT_BE_ADDED_TO_SPRINT`), because it would enter the scope without a `COMPLETED` event:
  the burndown would never reach 0 and velocity would miss the issue.
- Adding an issue of another project to a sprint is rejected with `409` (`ISSUE_OF_ANOTHER_PROJECT`), so sprint
  reports never mix projects.
- Because finished sprints are kept, **their names stay reserved** within the project:
  creating or renaming a sprint to the name of a finished one is rejected with `409` (`SPRINT_NAME_NOT_UNIQUE`).
- Deleting a project (`DELETE /api/scrum-project/{id}`) also deletes the event history of its sprints.
- A finished sprint is **read-only**, so its reports stay stable. Starting, editing (`PUT /api/sprint`),
  deleting (`DELETE /api/sprint/{id}`) it and adding or removing its issues are rejected with `409`
  (`SPRINT_ALREADY_FINISHED`). Deleting would otherwise fail on the `SprintIssueEvent` foreign key or remove the history.

### 1.8. Recording the sprint history
Events are recorded by `SprintEventRecorder`, called from `SprintServiceImpl` and `IssueServiceImpl`.

| Event | Recorded when | Source |
|---|---|---|
| `SCOPE_AT_START` | the sprint starts, one event per issue in the sprint, with the same time as `startedAt` | `startSprint` |
| `ADDED` | an issue is added to the sprint | `addIssueToSprint` |
| `REMOVED` | an issue is removed from the sprint, or an issue in the sprint is deleted | `deleteIssueFromSprint`, `deleteIssue` |
| `ESTIMATION_CHANGED` | the estimation of an issue in the sprint **actually changes** (also to or from no estimation); saving an issue with the same estimation records nothing | `updateIssue` |
| `COMPLETED` | the status of an issue in the sprint changes to `DONE` | `changeIssueStatus` |

Rules:
- Events are recorded **only for an active sprint** (`active = true`). Nothing is recorded for a sprint that
  has not been started or has already finished.
- Every event stores the issue **estimation at the moment of the event** (`null` when the issue has no estimation);
  `ESTIMATION_CHANGED` stores the new value.
- Event times, `startedAt` and `endDate` all come from the application `Clock` (UTC), the same one the chart calculator uses,
  so `SCOPE_AT_START` events are never later than the events recorded during the sprint.
- **Stopping a sprint records no `REMOVED` events.** Unassigning issues on stop ends the sprint and is not a scope change;
  otherwise every finished sprint would end with an empty scope.
- Removing an issue that does not belong to the sprint (an issue of another sprint or of the backlog) is rejected
  with `404` (`ISSUE_NOT_IN_SPRINT`) and changes nothing, so `REMOVED` is always recorded for the issue's real sprint.
- Events store the issue id without a foreign key, so the history of a deleted issue is kept.
- Deleting a sprint (`DELETE /api/sprint/{id}`) also deletes its events; otherwise the delete would fail
  on the foreign key from `sprint_issue_event`.

### 1.9. Access (WNF-6)
- Every endpoint under `/api/analytics/**` requires a valid JWT **and** one of the Scrum team roles
  of the `agile-project-server` client in Keycloak: `sm`, `po` or `dev`.
- `client_user` alone is not enough: every account has it (see `realm-export.json`), so it only means
  "can log in", not "member of a Scrum team". `client_admin` is an administrative role of the client and
  is not a team role either.
- The rule is defined by path in `SecurityConfig` (`ANALYTICS_PATH`, `ANALYTICS_ROLES`), so new analytics
  endpoints are protected automatically. The rest of the API is unchanged and only requires authentication
  (some project operations additionally require `sm` through `@PreAuthorize`).
- The JWT roles from `resource_access.agile-project-server.roles` become `ROLE_<role>` authorities
  (`JwtAuthConverter`).

| Request | Response |
|---|---|
| no token, invalid or expired token | `401`, message `Authentication is required` |
| valid token without `sm`, `po` or `dev` | `403`, message `Access denied` |
| valid token with `sm`, `po` or `dev` | handled by the endpoint (`200`, `400`, `404`, ...) |

A `403` is returned before routing, so an analytics path that does not exist also gives `403`
(not `404`) to a user without a team role.

## 2. Module skeleton

| Element | Class |
|---|---|
| Sprint metrics (counts, velocity) | `SprintMetricsCalculator` → `SprintMetrics` (internal) |
| Burndown / burnup points | `SprintChartCalculator` → `SprintChartPoint` (internal); `SprintChartService` → `SprintChartDTO<P>`, `SprintChartRestController` |
| Sprint comparison, CSV source | `SprintComparisonService` (`SprintComparisonServiceImpl`) → `SprintComparisonRowDTO`, `SprintComparisonRestController`; order: `SprintComparisonOrder`; date filter: `SprintDateRange` |
| CSV export of the sprint comparison | `SprintComparisonExportService` (`SprintComparisonExportServiceImpl`) → `SprintComparisonCsvFile`, `SprintComparisonRestController`; CSV text: `SprintComparisonCsvWriter` |
| Sprint report | `SprintReportService` → `SprintReportDTO`, `SprintAnalyticsRestController` |
| Sprint history | `SprintIssueEvent`, `SprintEventType`, `SprintIssueEventRepository` |

## 3. Team workflow
- Shared branch: `feature/sprint-analytics-io74-g2`.
- Working branches: `task/<short-name>-io74-g2`.
- Commit messages: `type(scope): description (WF-x)`, e.g. `feat(analytics): add velocity calculation (WF-2)`.
- Everyone sets `git config user.name` and `git config user.email` matching their GitHub account.

## 4. Endpoints

All endpoints are `GET`, return JSON (except the CSV export) and require a JWT with the role `sm`, `po` or `dev` (1.9).
Errors use the common format and codes from 6. The base URL in Docker Compose is `http://localhost:8081`;
how to get a token is described in the README (*Obtaining a JWT token*).

| Endpoint | Parameters | Response `200` | Errors | Details |
|---|---|---|---|---|
| `/api/analytics/sprints/{sprintId}/report` | `sprintId` (path) | sprint report (JSON object) | `400` non-numeric id, `404` sprint | 4.1 |
| `/api/analytics/sprints/{sprintId}/burndown` | `sprintId` (path) | burndown points (JSON object) | `400` non-numeric id, `404` sprint | 4.2 |
| `/api/analytics/sprints/{sprintId}/burnup` | `sprintId` (path) | burnup points (JSON object) | `400` non-numeric id, `404` sprint | 4.3 |
| `/api/analytics/projects/{projectId}/sprints` | `projectId` (path); `from`, `to` (query, optional, `YYYY-MM-DD`) | started sprints, oldest first (JSON array, may be empty) | `400` non-numeric id, invalid date, `from` after `to`; `404` project | 4.4 |
| `/api/analytics/projects/{projectId}/sprints/export.csv` | as above | the same rows as a CSV file (`text/csv`, attachment) | as above, returned as JSON | 4.5 |

Every endpoint also returns `401` without a valid token and `403` without a team role (1.9).

Common rules:
- **Dates** (1.4): ISO-8601. Date-times in responses are in UTC with `Z` (e.g. `2026-11-02T09:00:00Z`);
  the `from` and `to` parameters are days `YYYY-MM-DD`. Sprint days are UTC days.
- **Filtering** (1.5): `from` and `to` are inclusive and select the sprints that overlap the range; only started
  sprints are returned, never sprints of another project.
- **Sorting** (4.4): the comparison and the CSV export are sorted from the oldest sprint (actual start, then
  planned start, then id); chart points are in chronological order (1.4).
- `null` is returned for unknown values (e.g. `endDate` of an active sprint, `initialIssueCount` of a sprint
  without history); in the CSV export it is an empty field.

### 4.1. Sprint report (WF-1)
`GET /api/analytics/sprints/{sprintId}/report`

Summary of a single sprint. Metrics follow the rules in 5.1.

| Field | Description |
|---|---|
| `sprintId`, `sprintName`, `projectId` | sprint identification |
| `startDate` | actual start (`startedAt`), `null` when the sprint has not been started |
| `endDate` | actual end, `null` for an active or not started sprint |
| `historyAvailable` | `false` when the sprint has no recorded history (see 1.3) |
| `initialIssueCount` | issues in scope at the start; `null` when `historyAvailable = false` |
| `completedIssueCount`, `uncompletedIssueCount` | issue counts |
| `velocity` | sum of estimations of completed issues |
| `uncompletedEstimation` | sum of estimations of uncompleted issues |
| `unit` | always `STORY_POINTS` |

Sample response (`200`), sprint with history (the example from 5.1):

```json
{
  "sprintId": 7,
  "sprintName": "Sprint 7",
  "projectId": 3,
  "startDate": "2026-11-02T09:00:00Z",
  "endDate": "2026-11-16T17:00:00Z",
  "historyAvailable": true,
  "initialIssueCount": 3,
  "completedIssueCount": 2,
  "uncompletedIssueCount": 2,
  "velocity": 5,
  "uncompletedEstimation": 5,
  "unit": "STORY_POINTS"
}
```

Sprint without history: `"historyAvailable": false`, `"initialIssueCount": null`, the other metrics are calculated
from the issues currently assigned to the sprint.

Errors (format in 6): `404` when the sprint does not exist, `400` for a non-numeric id (e.g. `/sprints/abc/report`).

Queries: the number of queries does not depend on the number of issues. The report loads the sprint and its events
(one query; events store only the issue id). Only for a sprint without history, the status and estimation of the
current issues are loaded with one projection query (`IssueRepository.findStatesBySprintId`), without loading `Issue`
entities, whose eager `comments` would cause a query per issue.

### 4.2. Burndown chart (WF-3)
`GET /api/analytics/sprints/{sprintId}/burndown`

Burndown chart data of a single sprint. Values follow the rules in 5.2.

| Field | Description |
|---|---|
| `sprintId` | sprint identifier |
| `unit` | always `STORY_POINTS` |
| `historyAvailable` | `false` when the sprint start was not recorded (see 1.3); `points` is then empty |
| `points` | chart points in chronological order: sprint start, every UTC midnight, sprint end (see 1.4) |
| `points[].timestamp` | moment of the point, ISO-8601 in UTC |
| `points[].remainingWork` | remaining work at that moment (`totalScope − completedWork`), never negative |

The remaining work may rise when the scope grows; the relation to the WF-3 rules and how to read such a chart
are described in 5.2. A sprint without estimated issues returns points with `remainingWork` 0 (see 1.2).

Sample response (`200`) for the sample sprint from 5.2:

```json
{
  "sprintId": 7,
  "unit": "STORY_POINTS",
  "historyAvailable": true,
  "points": [
    { "timestamp": "2026-11-02T09:00:00Z", "remainingWork": 8 },
    { "timestamp": "2026-11-03T00:00:00Z", "remainingWork": 10 },
    { "timestamp": "2026-11-04T00:00:00Z", "remainingWork": 5 },
    { "timestamp": "2026-11-04T12:00:00Z", "remainingWork": 5 }
  ]
}
```

The remaining work rises from 8 to 10 because D (2 SP) is added after the start, and ends at 5 because B (5 SP)
is not completed.

Sprint without history, errors and queries: as in 4.3 (e.g. `/sprints/abc/burndown` returns `400`).

### 4.3. Burnup chart (WF-4)
`GET /api/analytics/sprints/{sprintId}/burnup`

Burnup chart data of a single sprint. Values follow the rules in 5.2.

| Field | Description |
|---|---|
| `sprintId` | sprint identifier |
| `unit` | always `STORY_POINTS` |
| `historyAvailable` | `false` when the sprint start was not recorded (see 1.3); `points` is then empty |
| `points` | chart points in chronological order: sprint start, every UTC midnight, sprint end (see 1.4) |
| `points[].timestamp` | moment of the point, ISO-8601 in UTC |
| `points[].completedWork` | completed work of issues in scope at that moment |
| `points[].totalScope` | total sprint scope at that moment (scope line) |

Scope changes: `totalScope` includes only the changes recorded in the sprint history (issues added or removed,
estimation changes). A sprint without history has no points, so the chart never suggests scope changes
that the application did not record.

Sample response (`200`) for the sample sprint from 5.2:

```json
{
  "sprintId": 7,
  "unit": "STORY_POINTS",
  "historyAvailable": true,
  "points": [
    { "timestamp": "2026-11-02T09:00:00Z", "completedWork": 0, "totalScope": 8 },
    { "timestamp": "2026-11-03T00:00:00Z", "completedWork": 0, "totalScope": 10 },
    { "timestamp": "2026-11-04T00:00:00Z", "completedWork": 5, "totalScope": 10 },
    { "timestamp": "2026-11-04T12:00:00Z", "completedWork": 5, "totalScope": 10 }
  ]
}
```

The last `completedWork` (5) equals the sprint velocity (5.1).

Sprint without history: `"historyAvailable": false`, `"points": []`.

Errors (format in 6): `404` when the sprint does not exist, `400` for a non-numeric id (e.g. `/sprints/abc/burnup`).

Queries: two, independent of the number of issues: the sprint and its events (events store only the issue id,
so no `Issue` entity is loaded).

### 4.4. Sprint comparison (WF-5, WF-6)
`GET /api/analytics/projects/{projectId}/sprints?from=&to=`

| Parameter | Description |
|---|---|
| `projectId` | project id (path) |
| `from`, `to` | optional dates `YYYY-MM-DD` (ISO-8601), both inclusive; only sprints overlapping the range are returned, rules in 1.5 |

One row per **started** sprint of the project (active and finished). Only sprints of the given project are returned.
A sprint that has not been started is never included (see 1.5): it has no results, and its zeros would look like
a sprint that completed nothing. A project without started sprints returns `200` with an empty list.
The same rows (`SprintComparisonService.getProjectSprints`) are the source of the CSV export (5.3).

| Field | Description |
|---|---|
| `projectId`, `sprintId`, `sprintName` | sprint identification |
| `startDate` | actual start (`startedAt`); the planned start is not returned |
| `endDate` | actual end, `null` for an active sprint |
| `completedIssueCount`, `uncompletedIssueCount` | issue counts, rules in 5.1 |
| `velocity` | sum of estimations of completed issues in story points, rules in 5.1 |

Metrics are calculated by `SprintMetricsCalculator`, the same way as in the sprint report (4.1). A sprint without
completed issues is included with `completedIssueCount = 0` and `velocity = 0`.

Date filter (WF-6): with `from` and/or `to` only the started sprints overlapping the range are returned, in the
same order; rules and validation in 1.5.

**Order** (`SprintComparisonOrder.OLDEST_FIRST`), oldest sprint first:
1. actual start (`startedAt`) ascending,
2. then planned start (`startDate`) ascending,
3. then `id` ascending.

A missing value sorts after all present ones on its level (e.g. a sprint without a planned start comes after
the sprints started at the same moment that have one). Dates are compared as moments in time, so the same moment
written in different time zones is equal and `id` decides.

Sample response (`200`): a finished sprint and an active one; a planned sprint of the same project that has not
been started is not returned.

```json
[
  {
    "projectId": 3,
    "sprintId": 7,
    "sprintName": "Sprint 1",
    "startDate": "2026-11-02T09:00:00Z",
    "endDate": "2026-11-16T17:30:00Z",
    "completedIssueCount": 2,
    "uncompletedIssueCount": 1,
    "velocity": 5
  },
  {
    "projectId": 3,
    "sprintId": 8,
    "sprintName": "Sprint 2",
    "startDate": "2026-11-16T17:30:00Z",
    "endDate": null,
    "completedIssueCount": 1,
    "uncompletedIssueCount": 1,
    "velocity": 8
  }
]
```

Errors (format in 6): `404` when the project does not exist (`Project with given ID does not exists`),
`400` for a non-numeric id (e.g. `/projects/abc/sprints`), an invalid date
(`Parameter 'from' must be a date in format YYYY-MM-DD`) or `from` after `to`
(`Parameter 'from' must not be after 'to'`), see 1.5.

Examples (`curl`), for the sample sprints above (Sprint 1: 2026-11-02 – 2026-11-16, Sprint 2: since 2026-11-16):

```bash
# all started sprints: Sprint 1 and Sprint 2
curl -H "Authorization: Bearer <token>" \
  "http://localhost:8081/api/analytics/projects/3/sprints"

# sprints overlapping 1–10 November: Sprint 1 only
curl -H "Authorization: Bearer <token>" \
  "http://localhost:8081/api/analytics/projects/3/sprints?from=2026-11-01&to=2026-11-10"

# only a lower bound: sprints ending on or after 17 November, or still ongoing: Sprint 2 only
curl -H "Authorization: Bearer <token>" \
  "http://localhost:8081/api/analytics/projects/3/sprints?from=2026-11-17"

# only an upper bound: sprints started on or before 15 November: Sprint 1 only
curl -H "Authorization: Bearer <token>" \
  "http://localhost:8081/api/analytics/projects/3/sprints?to=2026-11-15"

# one day: sprints overlapping 16 November (UTC): Sprint 1 (ends that day) and Sprint 2 (starts that day)
curl -H "Authorization: Bearer <token>" \
  "http://localhost:8081/api/analytics/projects/3/sprints?from=2026-11-16&to=2026-11-16"

# from after to: 400 "Parameter 'from' must not be after 'to'"
curl -H "Authorization: Bearer <token>" \
  "http://localhost:8081/api/analytics/projects/3/sprints?from=2026-11-30&to=2026-11-01"
```

Queries: a constant number, independent of the number of sprints and issues: the project existence, the started
sprints of the project (`SprintRepository.findAllByProjectIdAndStartedAtIsNotNull`, filtered by the date range
in memory), the events of **all** included sprints in one query (grouped by sprint in memory) and, only when some
included sprints have no history (see 1.3), the status and estimation of their current issues in one projection query
(`IssueRepository.findStatesBySprintIdIn`). No `Issue` entity is loaded. When no sprint is started or none is
in the range, only the first two queries run.

### 4.5. Sprint comparison CSV export (WF-7)
`GET /api/analytics/projects/{projectId}/sprints/export.csv?from=&to=`

The sprint comparison (4.4) as a file to download. The rows, their order, the filter and the validation are the same,
because the export (`SprintComparisonExportService`) takes the rows from `SprintComparisonService.getProjectSprints`;
the CSV text is written by `SprintComparisonCsvWriter` (format in 5.3).

| Parameter | Description |
|---|---|
| `projectId` | project id (path) |
| `from`, `to` | optional dates `YYYY-MM-DD` (ISO-8601), both inclusive, rules in 1.5 |

Response `200`:
- `Content-Type: text/csv;charset=UTF-8`
- `Content-Disposition: attachment; filename="sprint-comparison-project-<projectId>[-from-<from>][-to-<to>].csv"`,
  e.g. `sprint-comparison-project-3.csv` or `sprint-comparison-project-3-from-2026-11-01-to-2026-11-30.csv`
- body: UTF-8 **with a byte order mark** (`EF BB BF`), then the CSV text. A project without started sprints gives
  a file with the header row only.

Why the byte order mark: without it Excel on Windows reads the file in the local code page, so names with
non-ASCII letters (e.g. `ż`, `ó`) are broken. LibreOffice, Google Sheets and most CSV libraries skip it;
Python's `csv` module needs `encoding="utf-8-sig"`. Excel with a Polish locale expects `;` as the separator,
so a double-click may put everything in one column: use *Data → From Text/CSV*, which detects `,`.

Sample file (the CSV export of the sample response in 4.4, shown after the byte order mark):

```text
projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,uncompletedIssueCount,velocity
3,7,Sprint 1,2026-11-02T09:00:00Z,2026-11-16T17:30:00Z,2,1,5
3,8,Sprint 2,2026-11-16T17:30:00Z,,1,1,8
```

Errors are returned as JSON (format in 6), never as a CSV file, and without `Content-Disposition`,
also when the request has `Accept: text/csv`:
`404` when the project does not exist, `400` for a non-numeric id, an invalid date (e.g. `from=2026-02-30`,
`from=01.11.2026`) or `from` after `to`, with the same messages as in 1.5. Access as in 1.9 (`sm`, `po`, `dev`).

Examples (`curl`):

```bash
# all started sprints, file sprint-comparison-project-3.csv
curl -H "Authorization: Bearer <token>" -OJ \
  http://localhost:8081/api/analytics/projects/3/sprints/export.csv

# sprints overlapping November, file sprint-comparison-project-3-from-2026-11-01-to-2026-11-30.csv
curl -H "Authorization: Bearer <token>" -OJ \
  "http://localhost:8081/api/analytics/projects/3/sprints/export.csv?from=2026-11-01&to=2026-11-30"
```

## 5. Calculation rules

### 5.1. Sprint metrics and velocity
Calculated by `SprintMetricsCalculatorImpl`.

For a sprint **with history**, the events are replayed in chronological order. The issues currently assigned
to the sprint are not used, because they are unassigned when the sprint stops.

| Metric | Rule |
|---|---|
| `initialIssueCount` | number of issues with a `SCOPE_AT_START` event |
| scope | `SCOPE_AT_START` + `ADDED` − `REMOVED` (an issue removed during the sprint is not counted, even if it was completed) |
| `completedIssueCount` | issues in scope with a `COMPLETED` event |
| `uncompletedIssueCount` | issues in scope without a `COMPLETED` event |
| `velocity` | sum of estimations of completed issues, taken from the `COMPLETED` event (estimation at the moment of completion) |
| `uncompletedEstimation` | sum of the last known estimations of uncompleted issues |

For a sprint **without history** (no `SCOPE_AT_START` event, see 1.3): completed issues are the current issues with status `DONE`,
velocity and `uncompletedEstimation` use the current estimations, and `initialIssueCount` is `null`.

Example: a sprint starts with issues A (3 SP), B (5 SP) and C (no estimation); D (2 SP) is added during the sprint;
A and D are completed; A's estimation is later changed to 8 SP. Result: `initialIssueCount = 3`,
`completedIssueCount = 2`, `uncompletedIssueCount = 2`, `velocity = 5` (3 + 2), `uncompletedEstimation = 5` (5 + 0).

### 5.2. Burndown and burnup
Calculated by `SprintChartCalculatorImpl` only for a sprint with history (see 1.3); otherwise there are no points.
Each point is the state of the sprint at its `timestamp` (see 1.4), after replaying the events up to that moment.

| Value | Rule |
|---|---|
| `totalScope` | sum of estimations of issues in scope (`SCOPE_AT_START` + `ADDED` − `REMOVED`) |
| `completedWork` | sum of estimations of completed issues in scope, taken from the `COMPLETED` event; drops when a completed issue is removed from the sprint; the last point equals `velocity` (5.1) |
| `remainingWork` | `totalScope − completedWork`; rises when the scope grows |

An event that happened exactly at the `timestamp` of a point is included in that point; events after the sprint end
are ignored. `SCOPE_AT_START` events have the same time as `startedAt` (1.8), so the first point contains the
whole initial scope.

Events are replayed in the order of `occurredAt`, then `id` (loaded in this order with one query), so the same
history always gives the same points. Events of another sprint are rejected with `IllegalArgumentException`
(`SprintHistory.requireEventsOfSprint`, also used for the metrics in 5.1): they would mean a bug in the caller,
so the request ends with `500` instead of mixing sprints. The endpoints load only the events of the requested sprint.

**Relation to the WF-3 rules.**

| Rule | How it is applied |
|---|---|
| 1. initial remaining work = scope at the start | first point: `totalScope` of the `SCOPE_AT_START` events, nothing completed yet |
| 2. initial work − work completed so far | `remainingWork = initialWork + scope changes − completedWork`, computed as `totalScope − completedWork`; without scope changes it gives the same values as rule 2 |
| 3. chronological points | points are generated in time order (1.4) |
| 4. no made-up data | a sprint without history has no points (1.3) |

The literal rule 2 is not used, because with scope changes it gives wrong values:
- an issue added and then completed is subtracted from an initial work that never contained it, so the burndown
  ends below the real remaining work (e.g. 5 SP at the start, a 3 SP issue added, both completed: 5 − 8 = −3);
- an estimation raised before completion gives the same error; an estimation lowered, or an uncompleted issue
  removed, means a fully completed sprint never reaches 0.

With `totalScope − completedWork` the values are never negative and a fully completed sprint always ends at 0.

**Reading a rising burndown.** `remainingWork` rises when the scope grows faster than work is completed
(an issue added, an estimation raised). The burnup endpoint returns `totalScope` for the same points, so a rise
of `remainingWork` between two points is explained by a rise of `totalScope` there (the scope line of the burnup chart).
The burndown is not clamped or smoothed: it shows the recorded history.

**Issues and estimations.** Scope changes come only from the recorded history (1.8).

| Case | Effect from the moment of the event |
|---|---|
| issue without estimation at the start | in scope with 0 SP |
| issue estimated during the sprint (`ESTIMATION_CHANGED` from no estimation) | `totalScope` and `remainingWork` grow by the new estimation |
| issue completed without estimation | `completedWork` grows by 0, `remainingWork` does not change; still counted in `completedIssueCount` (5.1) |
| estimation changed before completion | `totalScope` and `remainingWork` change by the difference; the issue is completed with the new estimation |
| estimation changed after completion | ignored (1.2) |
| issue added | `totalScope` and `remainingWork` grow by its estimation |
| uncompleted issue removed | `totalScope` and `remainingWork` drop by its estimation |
| completed issue removed | `totalScope` and `completedWork` drop by its estimation, `remainingWork` does not change; not counted in `velocity` (5.1) |

**Sample sprint** (used in 4.2 and 4.3): the sprint starts on 2026-11-02 at 09:00 UTC with A (3 SP), B (5 SP)
and C (no estimation); D (2 SP) is added at 14:00; A is completed on 2026-11-03 at 10:00 and D at 15:00;
A's estimation is changed to 8 SP later that day; the sprint ends on 2026-11-04 at 12:00.

| `timestamp` | Events since the previous point | `totalScope` | `completedWork` | `remainingWork` |
|---|---|---|---|---|
| 2026-11-02T09:00:00Z | start: A 3, B 5, C 0 | 8 | 0 | 8 |
| 2026-11-03T00:00:00Z | D added (2) | 10 | 0 | 10 |
| 2026-11-04T00:00:00Z | A completed (3), D completed (2), A re-estimated to 8 (ignored) | 10 | 5 | 5 |
| 2026-11-04T12:00:00Z | – (sprint end) | 10 | 5 | 5 |

The burndown rises from 8 to 10 because D is added. The last `completedWork` (5) equals `velocity` and the last
`remainingWork` (5) equals `uncompletedEstimation` (B 5 + C 0) from the example in 5.1.

### 5.3. CSV export format
The sprint comparison (rows of `SprintComparisonRowDTO`) is exported by `SprintComparisonCsvWriter`
according to RFC 4180:

- separator `,`, line ending CRLF (`\r\n`) after every row, including the last one;
- the first row is the header, with the same names as the JSON fields:
  `projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,uncompletedIssueCount,velocity`;
- one row per sprint, in the order returned by `SprintComparisonService` (oldest sprint first);
- an empty comparison gives a file with the header row only;
- encoding: the writer returns text; the export endpoint (4.5) sends it as UTF-8 with a byte order mark;
- dates are ISO-8601 date-times in UTC, e.g. `2026-11-02T09:00:00Z` (the same as in JSON responses);
  a missing date (e.g. `endDate` of an active sprint) is an empty field;
- a value containing `,`, `"`, CR or LF is enclosed in double quotes and every `"` inside it is doubled,
  e.g. `Sprint "Alpha", part 1` → `"Sprint ""Alpha"", part 1"`. A line break inside a quoted value is kept.
- protection against CSV injection: a sprint name starting with `=`, `+`, `-`, `@`, a tab or CR gets
  a `'` prefix (e.g. `=1+1` → `'=1+1`), so Excel and LibreOffice show it as text instead of running a formula.
  The prefix is visible in the file; other columns are numbers and dates and are never changed.

Example:

```text
projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,uncompletedIssueCount,velocity
7,10,"Sprint 1, login",2026-11-02T09:00:00Z,2026-11-16T17:30:00Z,4,1,13
7,11,Sprint 2,2026-11-16T17:30:00Z,,0,6,0
```

## 6. Errors

Every error is returned as JSON in the same format, including `401`:

```json
{
  "timestamp": "2026-11-28T19:10:05.123Z",
  "status": 404,
  "error": "Not Found",
  "message": "Sprint with given ID does not exists",
  "path": "/api/analytics/sprints/999/report"
}
```

| Field | Description |
|---|---|
| `timestamp` | moment of the error, ISO-8601 in UTC |
| `status` | HTTP status code |
| `error` | HTTP reason phrase |
| `message` | human-readable description; never contains a stack trace or internal details |
| `path` | request path |

| Status | When | Source |
|---|---|---|
| 400 | invalid input: missing identifier, empty required field, wrong parameter type (e.g. `/sprints/abc`), invalid date parameter (message names the parameter and the format `YYYY-MM-DD`), invalid date range (`from` after `to`), malformed JSON, missing required parameter, failed validation (message lists the invalid fields) | `InvalidRequestException`, `NullIdentifierException`, Spring MVC |
| 401 | missing, invalid or expired JWT token | `JsonAuthenticationEntryPoint` (Spring Security) |
| 403 | the user lacks the required role (see 1.9) or is not allowed to perform the operation (e.g. editing another user's comment) | `ForbiddenOperationException`, `AccessDeniedException`, `JsonAccessDeniedHandler` (Spring Security) |
| 404 | the resource identified in the request does not exist (project, sprint, issue, comment, status, rule, ...) | `ResourceNotFoundException` |
| 405 | HTTP method not supported by the endpoint | Spring MVC |
| 409 | a business rule is violated (e.g. non-unique name, another active sprint, invalid status change) | `BusinessRuleException` |
| 500 | any other error; the response has the generic message `Unexpected server error`, details are written only to the server log | any other exception |

Rules:
- Exceptions are defined in `exception.definition`, error messages in `ExceptionMessages`.
- Services throw the exception matching the situation; controllers do not catch exceptions.
- A generic `IllegalArgumentException` (e.g. from a library) is treated as a server error (500), not as invalid input.
- Every error response has `Content-Type: application/json`, whatever the request's `Accept` header is
  (e.g. `Accept: text/csv` for the CSV export), so clients can always read the error body.
- Errors are translated in `resource.controller.ApiExceptionHandler`; `401` is produced by Spring Security before
  the request reaches the controllers, so it is handled by `security.JsonAuthenticationEntryPoint`.
  The same applies to `403` from path rules in `SecurityConfig` (e.g. `/api/analytics/**`), handled by
  `security.JsonAccessDeniedHandler`; `403` from `@PreAuthorize` still goes through `ApiExceptionHandler`.

## 7. Limitations
- Estimation changes of an issue after its completion are not reflected in reports or charts (see 1.2).
- **No history for sprints started before the event recording was deployed** (also sprints that were already
  active then): their start was not recorded and cannot be reconstructed, so they have no chart points and
  the report uses the current issues (see 1.3).
- For a sprint without history (see 1.3) the initial issue count is unknown (`null`) and the metrics are calculated
  from the current estimations, not from the estimations at the time of the sprint.
- **Sprint days are calculated in UTC** (1.4): chart points are at UTC midnight, i.e. 01:00 Polish time in winter
  and 02:00 in summer. An issue completed at 00:30 Polish winter time (23:30 UTC) therefore belongs to the previous
  UTC day of the chart.
- A **finished** sprint without history has no assigned issues, because `stopSprint` unassigns them.
  All its metrics are therefore 0 with `historyAvailable = false`: this means "unknown", not real results.
- The sprint comparison (4.4) has no `historyAvailable` field, so for such a sprint its zeros cannot be told apart
  from a sprint that really completed nothing; the sprint report (4.1) shows the difference.
- Access to analytics is checked by role only (see 1.9), not by project membership: a user with `sm`, `po`
  or `dev` can read the analytics of any project, like other existing endpoints that read project data.

Performance (the number of queries of each endpoint is described in 4.1 – 4.4):
- The number of database queries does not depend on the number of issues or sprints, but the data is processed
  in memory: the sprint comparison loads **all started sprints of the project** and the events of all included
  sprints, then filters and calculates in the application. There is **no pagination**; the response and the CSV file
  contain all matching sprints. This is fine for the expected size (tens of sprints, hundreds of issues per project);
  for much larger projects the date filter (1.5) limits the result.
- The CSV file is built in memory before it is sent (no streaming).
- Chart points grow with the sprint length (one point per UTC day), so even a long sprint gives a small response.
- Events are read by sprint and time through the index `idx_sprint_issue_event_sprint_time` (`SprintID`, `occurredAt`).
- Results are not cached: every request calculates them from the current data.

## 8. Test coverage (WNF-3)

### 8.1. Threshold
- `mvn verify` runs the `check` goal of `jacoco-maven-plugin` and fails the build
  (`Coverage checks have not been met`) when **instruction coverage** of production code
  (`src/main/java`) is below **75%**.
- The rule applies to the whole module (`BUNDLE`), not to single packages or classes.
- The threshold is the `jacoco.minimum.coverage` property in `pom.xml` (`0.75`).
- Tests themselves (`src/test/java`) are never measured.

### 8.2. Scope of the measurement
All classes from `src/main/java` are measured, except:

| Excluded | Reason |
|---|---|
| `AgileServerApplication` | Application entry point: only calls `SpringApplication.run`. |
| `config/**` (`AuditingConfiguration`, `AuditAwareImpl`, `OpenApiConfig`) | Spring configuration and bean wiring, no business logic. |
| `security/SecurityConfig` | Declarative configuration of the Spring Security filter chain and CORS. |

`AuditAwareImpl` reads the auditor from `UserService`, but it only passes on the UUID of the logged-in
user (the logic lives in `UserService`, covered by `UserServiceImplTest`) and the test context does not load it.

Exclusions are defined by class, never by a whole business package, in the plugin-level
`<configuration>` of `jacoco-maven-plugin` (`pom.xml`). All goals share them, so the `report`
and `check` executions and a manual `mvn test jacoco:report` measure the same scope.
New exclusions require the same justification here.

Code generated by **Lombok** (getters, setters, builders, constructors, `equals`, `hashCode`,
`toString`) is not counted. `lombok.config` sets `lombok.addLombokGeneratedAnnotation = true`,
so Lombok marks this code with `@lombok.Generated` and JaCoCo skips it. Classes using Lombok
(DTOs, entities, services) stay in scope, so any hand-written method in them is measured.

Interfaces without default methods (repositories, `SprintMetricsCalculator`, `SprintChartCalculator`,
`SprintComparisonService`, `ExceptionMessages`) contain no instructions, so they do not affect the result.

`security/JwtAuthConverter` stays in scope, because it contains the logic of mapping token claims to roles.

### 8.3. Checking coverage locally
The project includes the Maven Wrapper, so a local Maven installation is not needed (JDK 21 is).

```bash
./mvnw verify        # Linux / macOS / Git Bash
mvnw.cmd verify      # Windows (cmd, PowerShell: .\mvnw.cmd verify)
```

- Report: `target/site/jacoco/index.html` (also `jacoco.xml` and `jacoco.csv` in the same folder).
- The report is generated in the `prepare-package` phase, before the check, so it is available
  even when the check fails. `mvn test` alone does not generate it (`mvn test jacoco:report` does).
- Quick build without the check (local use only): `./mvnw verify -Djacoco.skip=true`.

### 8.4. CI
`.github/workflows/maven.yml` runs `./mvnw -B verify` on pushes to `main`,
`feature/sprint-analytics-io74-g2` and `task/*-io74-g2`, and on pull requests to `main`
and `feature/sprint-analytics-io74-g2`.

- A run fails when tests fail or coverage is below the threshold.
- The run summary (**Summary** tab) shows instruction coverage and the threshold.
- The HTML report is uploaded as the `jacoco-report` artifact (kept for 14 days),
  also when the check fails.

### 8.5. Controller integration tests
The controllers of the original application (`ProjectRestController`, `IssueRestController`, `SprintRestController`,
`CommentRestController`, `CommitmentRuleRestController`, `IssueDictionaryRestController`) have integration tests in
`src/test/java/.../integration` (`<Controller>IntegrationTest`): the request goes through MockMvc, the service and
the repositories to H2, and the test checks the status, the key JSON fields and the stored state. Every endpoint has
a success path and, when it takes input, at least one error path, checked against the error format in 6
(`ApiErrorExpectations.expectApiError`); for the dictionaries, which take no input, the error path is an unsupported
HTTP method (`405`). The analytics controllers are tested separately: `SprintAnalyticsRestController` and
`SprintChartRestController` with standalone MockMvc and a mocked service (`controller/*Test`),
`SprintComparisonRestController` in both ways.

- Test data is stored through the repositories by `integration/support/IntegrationTestData`, imported by the test
  classes with `@Import`, so `TestConfiguration` is not changed. It leaves the data as the application would
  (e.g. an issue in the project backlog, both sides of the sprint–issue relation set). Dates are fixed past moments
  or relative to the current time, so the tests do not depend on the clock or on their order.
- **Security is not tested here.** The test context excludes `SecurityAutoConfiguration` and does not load
  `SecurityConfig`, so `@PreAuthorize` is not active: a `401` or a `403` caused by a missing role cannot be checked
  in these tests, and the roles in `@WithMockUser` (`sm`, `po`, `dev`) are informative only. A `403` thrown by
  a service (`ForbiddenOperationException`, e.g. editing another user's comment or managing members of a project
  one does not own) goes through `ApiExceptionHandler` and is tested. Path rules for `/api/analytics/**` are covered
  by `security/AnalyticsEndpointsSecurityTest`.
- `UserService` is mocked (`@MockBean`): it reads the current user from the JWT and other users from Keycloak.
  `createdBy` of a comment is set by the test, because the auditor (`config/AuditAwareImpl`) is not loaded.
- Each test runs in a transaction that is rolled back, so it is never committed. Errors raised only when a row is
  written (a `@NotNull` column, a foreign key) do not appear in the response; tests that check them call
  `IntegrationTestData.flush()`. Assertions of the stored state read it after `flushAndClear()`.
- A test whose name contains `currently` and whose comment starts with `BUG (candidate issue)` checks the **current,
  wrong** behaviour of an endpoint found by these tests (e.g. `500` instead of `400`). Production code is not changed
  in the test issue; when the bug is fixed, the test is changed to the expected behaviour described in its comment.

## 9. Demo data

Profile `demo` loads a demo project for the analytics endpoints: one project with two finished sprints,
issues without estimation and a scope change during a sprint, including the event history (1.8).
The data is in `src/main/resources/data-demo.sql`; the profile is configured in `application-demo.yml`.

### 9.1. Starting the demo
1. In `.env` set `SPRING_PROFILES_ACTIVE=demo` (default: `prod`, without demo data).
2. Start the stack: `docker compose up --build`.
3. Get a token of a user with a team role (see 1.9) and call the endpoints with the ids below,
   e.g. `GET /api/analytics/sprints/9001/report` or `GET /api/analytics/projects/9001/sprints`.

Notes:
- The profile loads `data-prod.sql` (statuses, types, priorities) and then `data-demo.sql`. Both are listed in
  `spring.sql.init.data-locations` of `application-demo.yml`, because a profile replaces the whole list from
  `application.yml` (which loads only `data-prod.sql`, see 10).
- The script runs on every start; every insert is skipped when its row already exists, so a restart adds nothing.
- Demo rows use fixed ids from `9001`, far from the ids generated by the application (sequences start at 1).
- The demo project has no members: Keycloak users get random ids when the realm is imported, so the script cannot
  add them. The project is therefore not in a user's project list in the UI; the analytics endpoints check only
  the role (1.9), so all demo data is available through the API and Swagger.

### 9.2. Data
Project `9001` "Demo project". Both sprints are stored as `stopSprint` leaves them (1.7): issues are unassigned,
completed ones stay `DONE`, uncompleted ones are back in the backlog as `TO_DO`, and the results come from the history.

| Sprint | Dates (UTC) | History |
|---|---|---|
| `9001` "Demo sprint 1" | 2026-11-02 09:00 – 2026-11-13 17:00 | start: A (3 SP), B (5 SP), C (no estimation), D (2 SP); 11-04 E (3 SP) added; 11-05 B re-estimated to 8 SP; 11-06 D removed; A completed 11-07, E 11-10, B 11-12 |
| `9002` "Demo sprint 2" | 2026-11-16 09:00 – 2026-11-27 17:00 | start: C (no estimation, carried over), F (5 SP), G (8 SP); F completed 11-20 |

Issues: A `9001`, B `9002`, C `9003`, D `9004`, E `9005`, F `9006`, G `9007`.

### 9.3. Expected values

| Value | Sprint `9001` | Sprint `9002` |
|---|---|---|
| `historyAvailable` | `true` | `true` |
| `initialIssueCount` | 4 (A, B, C, D) | 3 (C, F, G) |
| `completedIssueCount` | 3 (A, E, B) | 1 (F) |
| `uncompletedIssueCount` | 1 (C; D was removed) | 2 (C, G) |
| `velocity` | 14 (3 + 3 + 8) | 5 |
| `uncompletedEstimation` | 0 (C has no estimation) | 8 (G; C counts as 0) |
| burnup `totalScope`, first → last point | 10 → 14 (+3 E, +3 B re-estimated, −2 D) | 13 → 13 |
| burnup `completedWork`, last point | 14 (= velocity) | 5 (= velocity) |
| burndown `remainingWork`, last point | 0 (= uncompleted estimation) | 8 (= uncompleted estimation) |

The sprint comparison (`GET /api/analytics/projects/9001/sprints`) returns sprint `9001` first, then `9002`,
with the same counts and velocity as the reports; the CSV export contains the same rows.

These values and the consistency between the report, burndown, burnup, comparison and CSV are checked by
`DemoDataConsistencyIntegrationTest`, which runs the same `data-demo.sql` on H2. The CSV is downloaded from the export
endpoint (`GET /api/analytics/projects/9001/sprints/export.csv`, 4.5), like a client would do it.

## 10. Database schema (WNF-7)

- There is no migration tool (Flyway, Liquibase). The schema is managed by Hibernate: `spring.jpa.hibernate.ddl-auto: update`
  in `application.yml`. On every start Hibernate compares the entities with the database and **adds** missing tables,
  columns, indexes and foreign keys.
- `update` never **removes or renames** a table or column and does not change a column type. Such a change needs a manual
  SQL script on existing databases, or a new database (`docker compose down -v` removes the volume `app-db-data` with
  all data).
- The sprint analytics module only adds to the schema, so existing databases are updated automatically:
  - columns `started_at` and `end_date` in `sprint` (nullable; sprints that existed before are left with `NULL`, so they
    have no history, see 7);
  - table `sprint_issue_event` with the index `idx_sprint_issue_event_sprint_time` and a foreign key to `sprint`.
- Data scripts run after Hibernate has updated the schema (`spring.jpa.defer-datasource-initialization: true`),
  on every start (`spring.sql.init.mode: always`):

| Profile | Scripts (`spring.sql.init.data-locations`) |
|---|---|
| `prod` and no profile (`application.yml`) | `data-prod.sql`: issue statuses, types and priorities |
| `demo` (`application-demo.yml`) | `data-prod.sql`, then `data-demo.sql` (section 9) |

- Both scripts are idempotent (`data-prod.sql` uses `ON CONFLICT DO NOTHING`, `data-demo.sql` inserts only missing rows),
  so a restart adds nothing.
- Tests do not use this configuration: `src/test/resources/application.yml` uses H2 with `ddl-auto: create-drop` and
  loads `src/test/resources/data.sql`.
