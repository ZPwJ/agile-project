# agile Project

**A Scrum project management web application** for organizing product backlogs, planning sprints, tracking work on a Kanban board, and managing project collaboration with secure, role-based access control.

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring%20Boot-Backend-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot" />
  <img src="https://img.shields.io/badge/PostgreSQL-Database-4169E1?logo=postgresql&logoColor=white" alt="PostgreSQL" />
  <img src="https://img.shields.io/badge/Docker-Containerized-2496ED?logo=docker&logoColor=white" alt="Docker" />
  <img src="https://img.shields.io/badge/OpenAPI-API%20Documentation-6BA539?logo=openapiinitiative&logoColor=white" alt="OpenAPI" />
</p>

---

## Table of Contents

- [Overview](#overview)
- [Features](#features)
- [Architecture](#architecture)
- [Technology Stack](#technology-stack)
- [Prerequisites](#prerequisites)
- [Getting Started](#getting-started)
- [Authentication](#authentication)
- [Database Migrations](#database-migrations)
- [Demo Data](#demo-data)
- [Analytics Module](#analytics-module)
  - [Sprint Report](#sprint-report)
  - [Sprint Charts (Burndown / Burnup)](#sprint-charts-burndown--burnup)
  - [Project Sprints Summary](#project-sprints-summary)
  - [Project Sprints Summary CSV Export](#project-sprints-summary-csv-export)
- [Running Tests and Coverage Report](#running-tests-and-coverage-report)
  - [Test Coverage](#test-coverage)
- [Changes to the Existing Application](#changes-to-the-existing-application)

## Overview

Agile Project provides a centralized workspace for managing Scrum projects, from maintaining the product backlog to tracking sprint execution.

The application separates business API responsibilities from authentication and authorization, using dedicated services and PostgreSQL databases for application and identity data.

## Features

- **Product Backlog Management** — Organize and maintain the work planned for a project.
- **Sprint Planning** — Manage sprints and their associated backlog items.
- **Kanban Board** — Visualize sprint work and track progress through a board-style interface.
- **Project Management** — Organize projects and their related resources.
- **Issue Management** — Create and manage issues throughout the development workflow.
- **Comments** — Support collaboration through issue-related discussions.
- **Role-Based Access Control** — Protect resources using a separate authentication and authorization server.
- **REST API** — Expose application functionality through a documented HTTP API.
- **OpenAPI Documentation** — Explore endpoints and authorize API requests using JWT bearer tokens.

## Architecture

The application consists of a resource server, a dedicated authentication server, and separate PostgreSQL databases.

```mermaid
flowchart TB
    User["User / API Client"]
    Docs["OpenAPI UI"]
    Auth["Keycloak :8080"]
    API["Agile Resource Server<br/>REST API :8081"]
    AppDB[("Application PostgreSQL")]
    AuthDB[("Authentication PostgreSQL")]

    User --> API
    User --> Auth
    Docs --> API
    Docs -. "Obtain JWT" .-> Auth
    API -. "Validate access token" .-> Auth
    API --> AppDB
    Auth --> AuthDB
```

### Components

| Component | Responsibility | Local endpoint |
|---|---|---|
| `agile-server` | Spring Boot resource server and REST API | `http://localhost:8081` |
| `auth-server` | Authentication and authorization infrastructure | `http://localhost:8080` |
| Application PostgreSQL | Stores application data | Internal Docker network |
| Authentication PostgreSQL | Stores authentication-related data | Internal Docker network |

The services and databases are orchestrated through Docker Compose.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Backend runtime |
| Spring Boot | Backend application framework |
| PostgreSQL | Relational database |
| Docker | Containerization |
| Docker Compose | Local multi-service orchestration |
| JWT / Bearer Authentication | API request authentication |
| OpenAPI | REST API documentation |

*The stack above reflects the technologies identified in the project configuration. Additional frameworks and libraries may be present in the individual modules.*

## Prerequisites

Before starting, ensure you have:

- [Docker](https://docs.docker.com/get-docker/)
- [Docker Compose](https://docs.docker.com/compose/)

**Java 21 is only required if you want to run the Spring Boot module directly on your machine rather than inside Docker.** It is also required to run the tests (see [Running Tests and Coverage Report](#running-tests-and-coverage-report)); Maven itself is not needed, because the repository contains the Maven Wrapper (`mvnw`, `mvnw.cmd`).

## Getting Started

### 1. Clone the repository

```bash
git clone <repository-url>
cd agile-project
```

Replace `<repository-url>` with the URL of your Git repository.

### 2. Start the application

Run the following command from the repository root:

```bash
docker compose -f compose.yaml up --build
```

Docker Compose builds and starts the application services and their database containers.

To run the stack in the background:

```bash
docker compose -f compose.yaml up --build -d
```

### 3. Verify the services

Once the services have started, the main endpoints are:

| Service | URL |
|---|---|
| Resource server | [http://localhost:8081](http://localhost:8081) |
| Authentication server | [http://localhost:8080](http://localhost:8080) |
| OpenAPI UI | [http://localhost:8081/docs.html](http://localhost:8081/docs.html) |
| OpenAPI specification | [http://localhost:8081/api-docs](http://localhost:8081/api-docs) |

The API may require authentication for protected endpoints.

### 4. Stop the application

```bash
docker compose -f compose.yaml down
```

To remove the containers and associated Compose-managed volumes, use:

```bash
docker compose -f compose.yaml down -v
```

**Warning:** The `-v` option removes associated volumes and can permanently delete locally stored database data.

## Authentication

Agile Project uses a separate authentication and authorization server to issue access tokens for protected API requests.

### Realm configuration

The authentication server imports its initial realm configuration from:

```text
infrastructure/auth-server/realm-export.json
```

The imported configuration defines the following realm and client:

| Setting | Value |
|---|---|
| Realm | `agile-project` |
| Client ID | `agile-project-server` |
| Token endpoint | `http://localhost:8080/realms/agile-project/protocol/openid-connect/token` |

### Sample accounts

The realm

## Database Migrations

The database schema is managed by [Flyway](https://documentation.red-gate.com/fd). Migrations live in `src/main/resources/db/migration` and run automatically when the application starts.

| Migration | Content |
|---|---|
| `V1__baseline.sql` | Schema of the existing domain model and the dictionary data (`issue_status`, `issue_type`, `issue_priority`) |
| `V2__sprint_actual_start_and_end.sql` | Columns `sprint.started_at` and `sprint.ended_at` with the actual start and end of a sprint. `sprint.start_date` remains the **planned** start date. No backfill: sprints started before V2 keep `started_at = NULL`. |
| `V3__sprint_issue_event.sql` | Table `sprint_issue_event` (sequence `sprint_issue_event_seq`, index `sprint_issue_event_sprint_idx` on `sprint_id, occurred_at, id`): the event log of sprint scope changes and completed issues, used by the finished sprint report, the charts and the sprints summary. No backfill: sprints started before V3 have no events. |

Rules:

- Hibernate runs with `spring.jpa.hibernate.ddl-auto: validate`. It never changes the schema; it only checks that the entities match it.
- Every schema change is a new file `V<next-number>__<description>.sql`. Never edit a migration that has already been merged.
- Databases created before Flyway was introduced are marked as version 1 on the first start (`spring.flyway.baseline-on-migrate: true`), so `V1` is skipped there and only later migrations are applied.
- Unit and integration tests use an in-memory H2 database with `create-drop` and Flyway disabled. `FlywayBaselineMigrationTest` runs the migrations on H2 in PostgreSQL mode to check that they apply cleanly and match the entity model.

To start from a clean database:

```bash
docker compose -f compose.yaml down -v
docker compose -f compose.yaml up --build
```

## Demo Data

Demo data lets you try the sprint report, burndown, burnup, sprint summary and CSV export without creating anything by hand. It is loaded **only with the `demo` profile**. It is never loaded by default or in tests.

### Run with demo data

Locally (PostgreSQL from `compose.yaml` on `localhost:5432`, JDK 21):

```bash
docker compose -f compose.yaml up -d app-db auth-server
SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

In Docker (the `agile-server` service uses `prod` unless `SPRING_PROFILES_ACTIVE` is set):

```bash
SPRING_PROFILES_ACTIVE=prod,demo docker compose -f compose.yaml up --build
```

Sign in as `admin@agile.local` or `developer@agile.local` (passwords in `infrastructure/auth-server/realm-export.json`).

### How it is loaded

- The profile adds `classpath:db/demo` to `spring.flyway.locations` (`application-demo.yml`). `db/demo/R__demo_data.sql` is a repeatable migration, so it has no version number and never blocks the next `V<n>__` migration.
- It runs on **every start** with the `demo` profile: the script contains `${flyway:timestamp}`, so its checksum changes each time. Dates are relative to the current date, so the active sprints always end today.
- Each run first deletes everything that belongs to the demo projects (ids `900001`, `900002`), then inserts the data again. Changes made in the demo projects are lost on restart. Other projects are not touched.
- Demo rows use ids from `900000` up, far from ids generated by the sequences.

### What it contains

| Project | Members | Sprint (id) | State | Report |
|---|---|---|---|---|
| Demo: Online Shop (`900001`) | admin, developer | Sprint 1 (`900011`) | finished, scope added and removed during the sprint | 5 of 6 issues done, velocity 19 of 21 |
| | | Sprint 2 (`900012`) | finished | 4 of 5 issues done, velocity 10 of 18 |
| | | Sprint 3 (`900013`) | active, started 6 days ago, scope added and removed | 2 of 6 issues done, 7 of 23 points |
| | | Sprint 4 (`900014`) | planned, **empty** | all zeros, `historyAvailable: false` |
| Demo: Mobile App (`900002`) | admin only | Sprint 1 (`900021`) | finished, issue added during the sprint | 3 of 4 issues done, velocity 8 of 16 |
| | | Sprint 2 (`900022`) | active, started 3 days ago | 1 of 3 issues done, 2 of 10 points |

Both projects have issues without estimation (counted as 0 points). Issue statuses, sprint dates and the `sprint_issue_event` log are consistent: the report of an active sprint, computed from the current issues, matches its burnup computed from the events. `developer@agile.local` is not a member of the Mobile App, which shows the project membership check. `DemoDataIntegrationTest` checks all of the numbers above.

## Analytics Module

Sprint analytics (WF-1 – WF-7) is part of the existing resource server; it is not a separate application. Every endpoint is read-only (`GET`) and, like the rest of the API, requires a valid JWT bearer token (see [Authentication](#authentication)).

| Endpoint | Returns | Requirement |
|---|---|---|
| `GET /api/sprints/{id}/report` | Summary report of one sprint, including velocity | WF-1, WF-2 |
| `GET /api/sprints/{id}/burndown` | Burndown chart data points | WF-3 |
| `GET /api/sprints/{id}/burnup` | Burnup chart data points | WF-4 |
| `GET /api/projects/{id}/sprints/summary` | Sprints of a project with their metrics, optional `from` / `to` filter | WF-5, WF-6 |
| `GET /api/projects/{id}/sprints/summary.csv` | The same summary as a CSV file | WF-7 |

### Common rules

- **Unit:** all story point values (`velocity`, `totalStoryPoints`, `remaining`, `completed`, `totalScope`, …) are sums of `Issue.estimation`. An issue without an estimation counts as **0 points**: it is still counted in the number of issues, it only does not increase the sums, and it never causes an error.
- **Final status:** an issue is completed when its status is `DONE`. `DONE` is the only final status; an issue in `DONE` cannot change its status any more.
- **Dates and times:** request parameters and response fields are ISO-8601 date-times with an offset, e.g. `2026-02-10T09:00:00Z`; the CSV export truncates them to seconds. Chart points are calendar days (`yyyy-MM-dd`) in UTC. A date that is not known yet (a sprint not started or not finished) is `null` in JSON and an empty cell in CSV.
- **History:** sprint scope changes and completed issues are stored in the event log `sprint_issue_event` (migration V3): `SCOPE_AT_START` when a sprint starts, `ADDED` and `REMOVED` when an issue enters or leaves an active sprint (`REMOVED` also when such an issue is deleted), `COMPLETED` when an issue of an active sprint reaches `DONE`. Each event stores the issue's estimation at the moment the issue entered the sprint, so changing an estimation later does not rewrite history. Data from before the event log was introduced is not reconstructed; see the *Missing data* rules of each endpoint.
- **Sorting:** lists of sprints are sorted by the planned `startDate` ascending, sprints without a `startDate` last, ties broken by `id`. Chart points are in chronological order.
- **Errors:** errors are returned as `application/problem+json` (`ProblemDetail` with `status` and `detail`), without stack traces:

| Status | When | `detail` |
|---|---|---|
| `404 Not Found` | Sprint does not exist (`/api/sprints/{id}/…`) | `Sprint with given ID does not exists` |
| `404 Not Found` | Project does not exist (`/api/projects/{id}/sprints/…`) | `Project with given ID does not exists` |
| `400 Bad Request` | `from` is later than `to` | `The 'from' date must not be later than the 'to' date` |
| `400 Bad Request` | `from` or `to` is not a valid ISO-8601 date-time | Spring's default message |

## Sprint Report

```text
GET /api/sprints/{id}/report
```

Example response:

```json
{
  "sprintId": 7,
  "sprintName": "Sprint 3",
  "projectId": 2,
  "startedAt": "2026-01-05T09:00:00Z",
  "endedAt": "2026-01-19T17:00:00Z",
  "initialIssues": 4,
  "completedIssues": 3,
  "uncompletedIssues": 2,
  "totalStoryPoints": 21,
  "velocity": 13,
  "uncompletedStoryPoints": 8
}
```

| Field | Description |
|---|---|
| `sprintId`, `sprintName` | Sprint ID and name |
| `projectId` | ID of the sprint's project |
| `startedAt` | Actual start; `null` if the sprint has not started or was started before migration V2 |
| `endedAt` | Actual end; `null` until the sprint is finished |
| `initialIssues` | Number of issues in the sprint when it was started (`SCOPE_AT_START` events); `null` when it is not known: the sprint has not started or was started before the event log was introduced |
| `completedIssues` | Number of completed issues |
| `uncompletedIssues` | Number of issues that are not completed |
| `totalStoryPoints` | `velocity` + `uncompletedStoryPoints` |
| `velocity` | Sum of story points of completed issues (WF-2) |
| `uncompletedStoryPoints` | Sum of story points of uncompleted issues |

Calculation rules:

- **Active and planned sprint:** calculated from the issues currently assigned to the sprint and their **current** estimations.
- **Finished sprint:** `stopSprint` detaches all issues from the sprint, so the report is calculated from the event log instead: the last event of each issue counts, issues whose last event is `REMOVED` are skipped, issues whose last event is `COMPLETED` are completed and the story points come from the estimation stored in the event (the estimation when the issue entered the sprint).
- Only issues of the requested sprint are counted.
- A finished sprint without events (finished before the event log was introduced) is reported with zeros and `initialIssues = null`.
- A non-existent sprint returns `404`.

## Sprint Charts (Burndown / Burnup)

Data for drawing burndown and burnup charts of a sprint (WF-3, WF-4). The backend returns data points only; it does not render charts.

| Endpoint | Returns |
|---|---|
| `GET /api/sprints/{id}/burndown` | Remaining work per sprint day |
| `GET /api/sprints/{id}/burnup` | Cumulative completed work and total scope per sprint day |

Example burndown response:

```json
{
  "sprintId": 7,
  "unit": "STORY_POINTS",
  "historyAvailable": true,
  "points": [
    { "date": "2026-01-01", "remaining": 8 },
    { "date": "2026-01-02", "remaining": 6 },
    { "date": "2026-01-03", "remaining": 3 }
  ]
}
```

Example burnup response (same sprint):

```json
{
  "sprintId": 7,
  "unit": "STORY_POINTS",
  "historyAvailable": true,
  "points": [
    { "date": "2026-01-01", "completed": 0, "totalScope": 8 },
    { "date": "2026-01-02", "completed": 5, "totalScope": 11 },
    { "date": "2026-01-03", "completed": 8, "totalScope": 11 }
  ]
}
```

### Calculation rules

The charts are calculated from the sprint issue event log (`sprint_issue_event`), not from the current state of issues, so they show what really happened during the sprint.

| Event | Effect from the day it occurred |
|---|---|
| `SCOPE_AT_START` | The issue is part of the initial scope |
| `ADDED` | The issue joins the scope (scope grows) |
| `REMOVED` | The issue leaves the scope; if it was completed, its points also leave the completed work |
| `COMPLETED` | The issue's points count as completed work |

- **Days:** one point per day, from the day of the actual start (`started_at`) to the day of the actual end (`ended_at`), or to today for an active sprint. Days are calendar days in **UTC**. Each point describes the state at the **end** of that day. Points are always in chronological order.
- **Unit:** story points (`Issue.estimation`). An issue without estimation counts as **0 points**; it never causes an error.
- **Points of an issue** are its estimation at the moment it entered the sprint (`SCOPE_AT_START` / `ADDED`), so changing the estimation later does not rewrite the chart.
- **Completed** = sum of points of issues in the scope that reached `DONE`. `DONE` is the only final status and an issue cannot leave it.
- **Total scope** = sum of points of all issues in the scope on that day.
- **Remaining** = total scope − completed, never negative.
- **Issues of other sprints** are never included: events are always read by sprint id.

### Missing data

| Situation | Response |
|---|---|
| Sprint does not exist | `404` with a readable error body (`ProblemDetail`: `status`, `detail`) from the global error handler |
| Sprint not started yet | `200` with an empty `points` list |
| Sprint started before the event log existed (no `SCOPE_AT_START` events) | `200` with `"historyAvailable": false`. The initial scope of such a sprint is unknown, so the points contain only events recorded later (or zeros when there are none) and are **not** a reconstruction of the real history. This also covers a sprint that was already active when the event log was introduced: it has `ADDED` / `COMPLETED` events, but no initial scope |
| Sprint without estimated issues | `200` with all values equal to `0` |

`historyAvailable` is `true` only when the sprint has at least one `SCOPE_AT_START` event. Every sprint started after the event log was introduced has one, because an empty sprint cannot be started.

All events of a sprint are loaded with a single query (`findAllBySprintIdOrderByOccurredAtAscIdAsc`), regardless of the number of issues.

## Project Sprints Summary

```text
GET /api/projects/{id}/sprints/summary
GET /api/projects/{id}/sprints/summary?from=2026-02-01T00:00:00Z&to=2026-02-28T23:59:59Z
```

Returns the project's sprints from the oldest: sorted by `startDate` ascending, sprints without a `startDate` last, ties broken by `id`.

Optional query parameters (WF-6):

| Parameter | Description |
|---|---|
| `from` | Start of the date range, ISO-8601 date-time with offset, e.g. `2026-02-01T00:00:00Z` or `2026-02-01T00:00:00%2B01:00` |
| `to` | End of the date range, same format as `from` |

Date range filtering:

- The period of a sprint lasts from `startedAt` (or the planned `startDate` if the sprint has not started yet) to `endedAt`; a `null` `endedAt` means the sprint has not ended and its period is open.
- A sprint is returned when its period overlaps `[from, to]`. Both bounds are inclusive: a sprint ending exactly at `from` or starting exactly at `to` is returned.
- Each parameter can be given alone; a missing parameter means no limit on that side. Without both parameters all sprints of the project are returned, as before.
- A sprint without any date (`startedAt` and `startDate` are `null`) is returned only when neither `from` nor `to` is given.
- The `+` sign of an offset must be URL-encoded as `%2B` (e.g. `2026-02-01T00:00:00%2B01:00`); an unencoded `+` is decoded as a space and the date is rejected.
- `from` later than `to` returns `400 Bad Request` with a `ProblemDetail` whose `detail` is `The 'from' date must not be later than the 'to' date` (`INVALID_DATE_RANGE`). The range is validated before the project is looked up, so this error is returned even for a non-existent project.
- A date that is not a valid ISO-8601 date-time returns Spring's default `400 Bad Request`.
- The sort order is the same with and without the range.

| Field | Description |
|---|---|
| `id` | Sprint ID |
| `name` | Sprint name |
| `startDate` | **Planned** start of the sprint |
| `startedAt` | Actual start; `null` if the sprint has not started yet |
| `endedAt` | Actual end; `null` if the sprint has not ended |
| `completedIssues` | Active and planned sprints: number of issues currently with status `DONE`. Finished sprints: number of issues completed when the sprint was finished |
| `uncompletedIssues` | Number of remaining issues; for finished sprints, issues still unfinished when the sprint was finished |
| `velocity` | Sum of story points of completed issues; an issue without an estimation counts as 0 points |

Rules:

- A sprint without issues is still listed, with zeros in `completedIssues`, `uncompletedIssues` and `velocity`.
- A finished sprint (`isDone = true`, set by `stopSprint` together with `endedAt`) is calculated from the sprint event log (`sprint_issue_event`), the same way as `GET /api/sprints/{id}/report`: the last event of each issue counts, `REMOVED` issues are skipped, `COMPLETED` issues are completed and story points come from the event's `estimation`. This is needed because `stopSprint` detaches the issues from the sprint.
- Sprints finished before the event log was introduced have no events and are listed with zeros.
- A non-existent project returns `404 Not Found` with a `ProblemDetail` whose `detail` is `Project with given ID does not exists` (`PROJECT_DOES_NOT_EXISTS`).
- Performance (WNF-5.4): the sprints are loaded by a single query with `fetch join` (sprint, issues, issue statuses, comments); the date range is applied in the same query, in the database. It multiplies the result rows (sprint × issue × comment), but there is no N+1 problem. The events of all finished sprints that passed the range are loaded by one more query (`sprint_id in (...)`, index `sprint_issue_event_sprint_idx`), skipped when no sprint is finished. The number of queries does not depend on the number of sprints.

## Project Sprints Summary CSV Export

```text
GET /api/projects/{id}/sprints/summary.csv
GET /api/projects/{id}/sprints/summary.csv?from=2026-02-01T00:00:00Z&to=2026-02-28T23:59:59Z
```

Exports the same sprints, metrics and order as `GET /api/projects/{id}/sprints/summary` (WF-7). The optional `from` and `to` parameters, the date range rule and the validation are the same as in [Project Sprints Summary](#project-sprints-summary).

Response:

- `Content-Type: text/csv;charset=UTF-8`
- `Content-Disposition: attachment; filename="sprint-summary-project-{id}.csv"`

Columns, in this order:

| Column | Source |
|---|---|
| `projectId` | Project ID from the path |
| `sprintId` | `id` |
| `name` | `name` |
| `startDate` | `startDate` |
| `startedAt` | `startedAt` |
| `endedAt` | `endedAt` |
| `completedIssues` | `completedIssues` |
| `uncompletedIssues` | `uncompletedIssues` |
| `velocity` | `velocity` |

Format rules:

- The first line is the header; without matching sprints the file contains only the header line.
- Lines end with CRLF; a cell containing a comma, a quote or a line break is quoted and inner quotes are doubled (RFC 4180).
- Dates are ISO-8601 with offset, truncated to seconds (e.g. `2026-02-10T09:00:00Z`); a missing date is an empty cell.
- A text cell starting with `=`, `+`, `-`, `@`, a tab or a carriage return is prefixed with `'`, so spreadsheets do not run it as a formula (CSV injection). Numbers are written as they are.
- Errors are returned as JSON `ProblemDetail`, also when the client sends `Accept: text/csv`: `400` for `from` later than `to`, `404` for a non-existent project.

## Running Tests and Coverage Report

The tests use JDK 21, the Maven Wrapper and an in-memory H2 database, so they need neither Docker nor PostgreSQL:

```bash
./mvnw -B verify
```

On Windows use `.\mvnw.cmd -B verify`; `make verify` runs the same command. `verify` builds the application and runs the whole test suite: unit tests (JUnit 5, Mockito) and integration tests of the endpoints (Spring Boot, MockMvc).

### Test Coverage

Coverage is measured with JaCoCo during `make verify` (`./mvnw verify`).

Result (2026-12-09, 257 tests, all passing): **80.71% instructions**, 78.49% branches, 79.78% lines, 74.91% methods.

- Report: `target/site/jacoco/index.html` (also `jacoco.xml` and `jacoco.csv` in the same directory), generated by `make verify` or `./mvnw verify`.
- Threshold: at least **75% instruction coverage** for the whole bundle. Below it the `jacoco:check` goal fails the build, so `make verify`, the `pre-push` hook and CI fail too.
- Excluded from the measurement (Spring Security/Keycloak infrastructure and Spring configuration, covered by integration tests rather than unit tests):
  - `io.github.student.agile.AgileServerApplication` (startup class),
  - `io.github.student.agile.config` package,
  - `io.github.student.agile.security` package.

The report and the check use the same exclusions. Code generated by Lombok is marked `@Generated` through `lombok.config`, so JaCoCo skips it. Nothing else is excluded.

## Changes to the Existing Application

Modified existing code (DOC-1):

| Element | Change | Reason |
|---|---|---|
| `SprintServiceImpl.stopSprint` | The sprint is no longer deleted; it is marked as finished (`isDone = true`, `active = false`, `endedAt`) | Reports of finished sprints need the sprint to exist |
| `SprintServiceImpl.startSprint` | Sets `startedAt` and records `SCOPE_AT_START` events | Actual start date and initial scope of the sprint |
| `SprintServiceImpl` (update, delete, add / remove issue, start) | A finished sprint is read-only (`FinishedSprintModificationException`, `FINISHED_SPRINT_IS_READ_ONLY`); the API answers `409 Conflict` | A finished sprint's history must not change |
| `SprintServiceImpl.addIssueToSprint`, `deleteIssueFromSprint` | Record `ADDED` / `REMOVED` events | Scope changes during a sprint |
| `SprintServiceImpl.deleteIssueFromSprint` | Rejects an issue that does not belong to the given sprint (`IssueNotInSprintException`, `ISSUE_NOT_IN_SPRINT`); the API answers `409 Conflict` | Removing an issue through another sprint's id detached it from its real sprint |
| `IssueServiceImpl` | Records `COMPLETED` when an issue of an active sprint reaches `DONE` and `REMOVED` when such an issue is deleted | Completed work over time |
| `Sprint`, `SprintDTO` | Fields `startedAt`, `endedAt`; `Sprint.isFinished()` | Actual start and end of a sprint |
| `Issue` | `isDone()`, `storyPoints()` (missing estimation = 0) | One definition of a completed issue and of story points |
| `SprintRepository` | Query of a project's sprints with issues by `fetch join`, with the optional date range | Sprints summary without N+1 |
| `ExceptionMessages` | `FINISHED_SPRINT_IS_READ_ONLY`, `CSV_ROW_SIZE_MISMATCH`, `INVALID_DATE_RANGE`, `ISSUE_NOT_IN_SPRINT` | Messages of new exceptions |
| `application.yml` | Flyway enabled, Hibernate `ddl-auto: validate` instead of `update`, SQL init scripts removed | Schema managed by migrations |

New elements (DOC-2):

| Kind | Elements |
|---|---|
| Endpoints (controllers) | `SprintReportRestController`, `SprintChartRestController`, `ProjectSprintSummaryRestController`, `ProjectSprintSummaryCsvRestController` |
| Services | `SprintMetricsService`, `SprintChartService`, `SprintChartCalculator`, `SprintSummaryService`, `SprintSummaryCsvService`, `SprintEventRecorder`; `CsvWriter` (package `export`) |
| Model | `SprintIssueEvent`, `SprintIssueEventType`, `SprintMetrics`, `SprintChart`, `SprintChartPoint`, `ChartUnit` |
| DTOs and mappers | `SprintReportDTO`, `BurndownChartDTO`, `BurndownPointDTO`, `BurnupChartDTO`, `BurnupPointDTO`, `SprintSummaryDTO`; `SprintReportDTOMapper`, `SprintChartDTOMapper`, `SprintSummaryDTOMapper` |
| Repositories | `SprintIssueEventRepository` |
| Errors | `ApiExceptionHandler` (`ProblemDetail`), `SprintNotFoundException`, `ProjectNotFoundException`, `InvalidDateRangeException`, `FinishedSprintModificationException`, `IssueNotInSprintException` |
| Configuration | `ClockConfiguration` (`Clock` bean, testable time) |
| Migrations | `V1__baseline.sql`, `V2__sprint_actual_start_and_end.sql`, `V3__sprint_issue_event.sql` (see [Database Migrations](#database-migrations)) |

Requirements, tasks and their state are tracked in the coverage matrix in [`docs/requirements.md`](docs/requirements.md#macierz-pokrycia).
