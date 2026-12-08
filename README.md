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

- [agile Project](#agile-project)
  - [Table of Contents](#table-of-contents)
  - [Overview](#overview)
  - [Features](#features)
  - [Architecture](#architecture)
    - [Components](#components)
    - [Code structure](#code-structure)
  - [Technology Stack](#technology-stack)
  - [Prerequisites](#prerequisites)
  - [Getting Started](#getting-started)
    - [1. Clone the repository](#1-clone-the-repository)
    - [2. Create the `.env` file](#2-create-the-env-file)
    - [3. Start the application](#3-start-the-application)
    - [4. Verify the services](#4-verify-the-services)
    - [5. Stop the application](#5-stop-the-application)
  - [Code coverage (JaCoCo)](#code-coverage-jacoco)
  - [Sprint Analytics](#sprint-analytics)
    - [Metric rules (WF-2)](#metric-rules-wf-2)
    - [Sprint lifecycle and report](#sprint-lifecycle-and-report)
    - [Sprint burndown chart (WF-3)](#sprint-burndown-chart-wf-3)
      - [Point DTO structure](#point-dto-structure)
      - [Calculation rules](#calculation-rules)
    - [Sprint burnup chart (WF-4)](#sprint-burnup-chart-wf-4)
    - [Sprint comparison, date filter and CSV export (WF-5, WF-6, WF-7)](#sprint-comparison-date-filter-and-csv-export-wf-5-wf-6-wf-7)
    - [Shared analytics conventions](#shared-analytics-conventions)
    - [Analytics endpoints](#analytics-endpoints)
    - [Demo data and manual tests](#demo-data-and-manual-tests)
  - [Authentication](#authentication)
    - [Realm configuration](#realm-configuration)
    - [Sample accounts](#sample-accounts)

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

### Code structure

The server code (`src/main/java/io/github/student/agile`) is split into modules. Each module keeps
the same layers, so a class is easy to find by what it does:

```
io.github.student.agile
├── AgileServerApplication
├── common              shared infrastructure used by every module
│   ├── config          auditing and OpenAPI configuration
│   ├── security        OAuth2/JWT resource server setup
│   ├── exception       shared exceptions and error messages
│   └── util            date and collection helpers
├── core                project management: projects, backlog, issues, sprints, comments
│   ├── controller      REST controllers
│   ├── domain          JPA entities (+ dictionary: status, type and priority ids)
│   ├── dto             API objects (+ request: create/update payloads)
│   ├── mapper          entity -> DTO mappers
│   ├── repository      Spring Data repositories
│   └── service         business logic (interfaces + implementations)
└── analytics           sprint analytics (WF-1 ... WF-7)
    ├── controller      SprintAnalyticsController (/api/analytics)
    ├── service         SprintAnalyticsService, SprintMetricsCalculator, SprintCsvWriter
    ├── dto             report, burndown, burnup and comparison responses
    ├── domain          SprintMetrics (internal metric values)
    └── exception       AnalyticsNotFoundException and the JSON error handler
```

Tests in `src/test/java` mirror the same packages (for example `analytics/service/SprintAnalyticsServiceTest`).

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

- **Java 21** and **Maven 3.9+** to compile, run tests, and enforce JaCoCo coverage (`mvn verify`).
- [Docker](https://docs.docker.com/get-docker/) and [Docker Compose](https://docs.docker.com/compose/) to run the full stack locally.

Java 21 and Maven are sufficient for the backend module and the test suite without Docker; running the application against PostgreSQL still requires Docker Compose unless you provide external database instances.

## Getting Started

### 1. Clone the repository

```bash
git clone <repository-url>
cd agile-project
```

Replace `<repository-url>` with the URL of your Git repository.

### 2. Create the `.env` file

Docker Compose reads the database passwords and the Keycloak client secret from `.env`, which is not
committed. Copy the template with local development values:

```bash
cp .env.example .env
```

`AUTH_SERVER_CLIENT_SECRET` must stay equal to the client secret in `infrastructure/auth-server/realm-export.json`.

### 3. Start the application

Run the following command from the repository root:

```bash
docker compose -f compose.yaml up --build
```

Docker Compose builds and starts the application services and their database containers.
On start the application loads the issue dictionaries (`data-prod.sql`) and, with the default
`demo` profile, the demo project described in [Demo data](#demo-data-and-manual-tests).

To start only the API with its dependencies (without SonarQube):

```bash
docker compose -f compose.yaml up --build agile-server
```

To run the stack in the background:

```bash
docker compose -f compose.yaml up --build -d
```

### 4. Verify the services

Once the services have started, the main endpoints are:

| Service | URL |
|---|---|
| Resource server | [http://localhost:8081](http://localhost:8081) |
| Authentication server | [http://localhost:8080](http://localhost:8080) |
| OpenAPI UI | [http://localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html) |
| OpenAPI specification | [http://localhost:8081/api-docs](http://localhost:8081/api-docs) |

The API may require authentication for protected endpoints.

### 5. Stop the application

```bash
docker compose -f compose.yaml down
```

To remove the containers and associated Compose-managed volumes, use:

```bash
docker compose -f compose.yaml down -v
```

**Warning:** The `-v` option removes associated volumes and can permanently delete locally stored database data.

## Code coverage (JaCoCo)

The build enforces **instruction coverage ≥ 75%** on the application bundle (WNF-3) via `jacoco-maven-plugin` 0.8.15 in the `verify` phase.

### For reviewers (JDK and Maven)

From the repository root, with **JDK 21** and **Maven 3.9+** on the `PATH` (no project-local toolchain required):

```bash
mvn clean verify
```

GitHub Actions uses the same command (`mvn -B verify`) after `setup-java` with Java 21 (Temurin).

### Report

After a successful `verify`, open the HTML report at:

```text
target/site/jacoco/index.html
```

The JaCoCo **check** rule uses counter `INSTRUCTION`, metric `COVEREDRATIO`, element `BUNDLE`, minimum `0.75`.

### Excluded bytecode

These patterns are excluded from the report and the coverage gate because they contain little testable business logic for the sprint-analytics assignment:

| Pattern | Reason |
|---|---|
| `io/github/student/agile/AgileServerApplication*.class` | Spring Boot bootstrap (`main`) only |
| `io/github/student/agile/**/config/**` | Framework wiring and test configuration |
| `io/github/student/agile/**/security/**` | OAuth2/JWT infrastructure, not analytics domain rules |

Packages such as `io.github.student.agile.analytics` and the `core` controllers and services that implement WF-1…WF-7 **are not** excluded.

### Latest measured instruction coverage

On the build that produced this documentation (`mvn clean verify`, December 2026):

| Metric | Value |
|---|---|
| Instruction coverage (bundle, after excludes) | **78.7%** (3272 covered / 4155 total instructions) |
| JaCoCo check | passed (≥ 75%) |

Re-run `mvn clean verify` locally to refresh the percentage after code changes.

## Sprint Analytics

The analytics module (package `io.github.student.agile.analytics`, see [Code structure](#code-structure)) provides sprint reports and chart data.
All endpoints use the same metric rules from `SprintMetricsCalculator`, so a value such as velocity
is computed in one place only.

### Metric rules (WF-2)

| Rule | Definition |
|---|---|
| Completed issue | An issue whose status is `DONE` (`IssueStatusID.DONE`, id `5`). `TO_DO`, `IN_PROGRESS`, `CODE_REVIEW`, `IN_TESTS` and an issue without status are not completed. |
| Estimation unit | `Issue.estimation`, an integer number of story points (`STORY_POINTS`). |
| Issue without estimation | Counted in the number of issues (completed or not completed), adds 0 story points. A negative estimation is also treated as 0, so point sums are never negative. |
| Sprint scope | Only issues assigned to the given sprint (`Issue.sprint`) are counted. Issues of other sprints or of the backlog are ignored. |
| Velocity | Sum of estimations of completed issues assigned to the sprint. Not completed issues do not increase velocity. A sprint without issues or without completed issues has velocity `0`. |

**Limitation:** the application does not keep a history of estimation changes. Reports use the current
estimation of every issue, so changing an estimation after the sprint has ended also changes the
reported velocity of that sprint.

### Sprint lifecycle and report

Starting a sprint records the initial issue count and estimated story points. Stopping it records
`endDate`, the count and estimated points of incomplete issues, sets `active=false` and `isDone=true`,
and keeps the sprint and its DONE issues. Incomplete issues return to the backlog with status TO_DO.
DONE issues are not modified, preserving their `lastModifiedDate` for chart completion dates.

`GET /api/analytics/sprints/{sprintId}/report` returns `sprintId`, `sprintName`, `projectId`,
`startDate`, `endDate`, `totalIssues`, `completedIssues`, `incompleteIssues`, `velocity`, and
`incompleteEstimation`. Before completion these metrics use the currently assigned issues. After
completion, incomplete counts and points include the snapshot taken at stopping; completed counts and
velocity still use currently assigned issues. Issues added later to a completed sprint are also counted.
Missing sprints return 404 and invalid IDs return 400, with a JSON `status` and `message`.

The `sprint` table gains nullable columns `end_date`, `initial_issue_count`, `initial_estimation`,
`incomplete_issue_count`, and `incomplete_estimation`; the application uses Hibernate `ddl-auto: update`
to add them. Existing data cannot supply historical snapshots: a completed sprint without an incomplete
snapshot cannot produce a reliable report and fails explicitly instead of reporting invented zeros.

### Sprint burndown chart (WF-3)

`GET /api/analytics/sprints/{sprintId}/burndown` returns the daily burndown timeline points for a sprint.

#### Point DTO structure

Each element in the returned list contains:
- `date` (`LocalDate`, ISO-8601 string `yyyy-MM-dd`): calendar day of the sprint point.
- `remainingWork` (`int`): estimated story points remaining at the end of that day (never negative, `>= 0`).
- `unit` (`String`): estimation unit, always `STORY_POINTS`.

#### Calculation rules

- **Timeline range:** Points cover every day from `Sprint.startDate` to `Sprint.endDate` in chronological order for completed sprints (`isDone=true`). For active or unstarted sprints, points are capped at today (`LocalDate.now()`); sprints that have not started yet (`startDate > today`) return an empty list.
- **Completion date:** An issue is considered completed when its status is `DONE` (`IssueStatusID.DONE`, id `5`), based on `Issue.lastModifiedDate`. For completed sprints (`isDone=true`), completion dates after `endDate` are clamped to `endDate`. The estimation of the issue is subtracted from remaining work starting from that day onwards.
- **Sprint scope:** Scope is the current sum of estimations of issues in the sprint (and incomplete snapshot for stopped sprints). Tasks added during the sprint form part of the current scope; historical scope changes are not reconstructed.
- **Non-negative remaining work:** Remaining work is bounded by `Math.max(0, totalScope - completedPointsUpToDay)` and never drops below 0 (`>= 0`).
- **Unestimated sprint:** A sprint without estimations produces `0` remaining work for all days.

### Sprint burnup chart (WF-4)

`GET /api/analytics/sprints/{sprintId}/burnup` returns daily burnup chart data for the selected sprint.

Example response:

```json
{
  "sprintId": 1,
  "estimationUnit": "STORY_POINTS",
  "startDate": "2026-11-01",
  "endDate": "2026-11-02",
  "scopeHistoryAvailable": false,
  "points": [
    {
      "day": 0,
      "date": "2026-11-01",
      "completedWork": 0,
      "totalScope": 10
    },
    {
      "day": 1,
      "date": "2026-11-01",
      "completedWork": 4,
      "totalScope": 10
    },
    {
      "day": 2,
      "date": "2026-11-02",
      "completedWork": 7,
      "totalScope": 10
    }
  ]
}
```

Rules:

- Estimations are expressed in story points.
- Only DONE issues assigned to the selected sprint contribute to completed work.
- Missing and negative estimations count as zero.
- Completed work is cumulative and never decreases.
- Day 0 represents the initial state before completed work.
- Subsequent points represent the state at the end of each day.
- Total scope remains constant because historical scope changes are not stored.
- scopeHistoryAvailable is therefore always false.
- Finished sprints include the incomplete estimation snapshot.
- Completion dates are approximated using lastModifiedDate, then createdDate, and finally the sprint start date.
- Completion dates outside the chart period are clamped to its boundaries.
- Sprints without a start date return an empty points list.
- Active sprints generate points up to the current date.
- A nonexistent sprint returns HTTP 404.

Unit tests:

    mvn -Dtest=SprintBurnupTest test

### Sprint comparison, date filter and CSV export (WF-5, WF-6, WF-7)

- `GET /api/analytics/projects/{projectId}/sprints` lists all sprints of the project with `sprintId`,
  `sprintName`, `startDate`, `endDate`, `completedIssueCount`, `incompleteIssueCount`, `velocity`,
  lifecycle `status` (`PLANNED`, `ACTIVE`, `DONE`) and `estimationUnit` `STORY_POINTS`. Sprints without
  completed issues are listed too. A nonexistent project returns HTTP 404.
- Optional query parameters `from` and `to` (`yyyy-MM-dd`) filter by `Sprint.startDate` inclusively:
  a sprint is included when its `startDate` falls within `[from, to]`. If either parameter is present,
  sprints without `startDate` are excluded. When both are omitted, all project sprints are returned.
  `from` after `to` or a malformed date returns HTTP 400. Results are ordered by ascending `startDate`,
  then `sprintId`.
- `GET /api/analytics/projects/{projectId}/sprints/export.csv` uses the same filters and writes RFC 4180 CSV
  (`Content-Type: text/csv`, `Content-Disposition: attachment; filename="project-{id}-sprints.csv"`) with
  columns `projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,incompleteIssueCount,velocity`.
  Values containing a comma, quote or line break are quoted. An empty filter result still contains the
  header row.

### Shared analytics conventions

- Burndown and burnup use `Issue.lastModifiedDate` for completion of DONE issues and the current sum of
  sprint issue estimations as scope; historical scope changes are not reconstructed.
- All metrics (report, charts, comparison, CSV) use the helpers in `SprintMetricsCalculator`.

### Analytics endpoints

| Endpoint | WF | Description |
|---|---|---|
| `GET /api/analytics/sprints/{sprintId}/report` | WF-1, WF-2 | Sprint summary with velocity |
| `GET /api/analytics/sprints/{sprintId}/burndown` | WF-3 | Daily remaining work |
| `GET /api/analytics/sprints/{sprintId}/burnup` | WF-4 | Daily completed work and scope |
| `GET /api/analytics/projects/{projectId}/sprints?from=&to=` | WF-5, WF-6 | Sprint comparison (JSON) |
| `GET /api/analytics/projects/{projectId}/sprints/export.csv?from=&to=` | WF-7 | Sprint comparison (CSV) |

Tests: the analytics module is covered by unit tests without a Spring context:
`SprintAnalyticsServiceTest` (service layer with mocked repositories: report, burndown, burnup, CSV,
400/404 cases), `SprintAnalyticsControllerTest`, `AnalyticsExceptionHandlerTest` and the calculator tests
(`SprintMetricsCalculatorTest`, `SprintVelocityTest`, `SprintBurndownTest`, `SprintBurnupTest`).
`mvn test` runs them; `mvn clean verify` additionally enforces JaCoCo coverage.

### Demo data and manual tests

The `demo` Spring profile (on by default in `compose.yaml`) loads `src/main/resources/data-demo.sql`
after the dictionaries. It creates project **1001 "Demo Shop"** owned by `admin@agile.local`, with
`developer@agile.local` as a member, 21 issues and four sprints. Dates are relative to the day the
data is first loaded, so the active sprint always covers today.

| Sprint | Status | Issues | Expected report |
|---|---|---|---|
| 1001 Sprint 1 - Catalog | DONE (14 days) | 4 DONE, 1 moved back to the backlog | velocity 21, incomplete 1 issue / 3 SP |
| 1002 Sprint 2 - Cart | DONE (14 days) | 5 DONE, 2 moved to Sprint 3 | velocity 23, incomplete 2 issues / 8 SP |
| 1003 Sprint 3 - Checkout | ACTIVE | 3 DONE, 4 in TO_DO / IN_PROGRESS / CODE_REVIEW / IN_TESTS | velocity 16 of 31 SP |
| 1004 Sprint 4 - Accounts | PLANNED, no start date | 2 TO_DO | velocity 0, empty charts |

Three more issues stay in the product backlog; one of them has no estimation and counts as 0 SP.
The data uses fixed IDs from 1001 and `ON CONFLICT DO NOTHING`, so a restart keeps it unchanged, and the
sequences are moved to 1100 so entities created through the API get new IDs. To load fresh dates, run
`docker compose down -v`. To start without demo data, set `SPRING_PROFILES_ACTIVE=prod` in `.env`.

Manual test with `curl` (the same works in the OpenAPI UI with the **Authorize** button):

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/realms/agile-project/protocol/openid-connect/token \
  -d grant_type=password -d client_id=agile-project-server -d client_secret=agile-project-secret \
  -d username=admin@agile.local -d password=admin123 | sed -E 's/.*"access_token":"([^"]+)".*/\1/')
AUTH="Authorization: Bearer $TOKEN"

curl -s -H "$AUTH" http://localhost:8081/api/analytics/sprints/1001/report     # velocity 21
curl -s -H "$AUTH" http://localhost:8081/api/analytics/sprints/1001/burndown   # 24 SP down to 3 SP
curl -s -H "$AUTH" http://localhost:8081/api/analytics/sprints/1002/burnup     # 0 up to 23 SP
curl -s -H "$AUTH" "http://localhost:8081/api/analytics/projects/1001/sprints?from=$(date -v-30d +%F 2>/dev/null || date -d '-30 days' +%F)"
curl -s -H "$AUTH" http://localhost:8081/api/analytics/projects/1001/sprints/export.csv
curl -s -H "$AUTH" http://localhost:8081/api/analytics/sprints/9999/report     # 404
```

Sprint lifecycle on the demo data: `PATCH /api/sprint/project/1001/stop` finishes Sprint 3 (DONE issues stay,
the rest goes back to the backlog as TO_DO and is kept in the sprint snapshot), then
`PATCH /api/sprint/start/1004` starts Sprint 4. An issue status changes one step at a time
(`PATCH /api/issue/{id}/status/{statusID}`, 1 TO_DO -> 2 -> 3 -> 4 -> 5 DONE); skipping a step is rejected.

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

The realm defines two users. The application identifies users by `preferred_username` (the email).

| User | Password | Client roles | Can do |
|---|---|---|---|
| `admin@agile.local` | `admin123` | `sm`, `client_user` | everything, including creating and editing projects |
| `developer@agile.local` | `dev123` | `dev`, `client_user` | everything except project management (`403` on `POST /api/scrum-project`) |
