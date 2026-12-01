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
  - [Technology Stack](#technology-stack)
  - [Prerequisites](#prerequisites)
  - [Getting Started](#getting-started)
    - [1. Clone the repository](#1-clone-the-repository)
    - [2. Start the application](#2-start-the-application)
    - [3. Verify the services](#3-verify-the-services)
    - [4. Stop the application](#4-stop-the-application)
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

Packages such as `io.github.student.agile.analytics` and REST/resource layers that implement WF-1…WF-7 **are not** excluded.

### Latest measured instruction coverage

On the build that produced this documentation (`mvn clean verify`, December 2026):

| Metric | Value |
|---|---|
| Instruction coverage (bundle, after excludes) | **78.4%** (3256 covered / 4155 total instructions) |
| JaCoCo check | passed (≥ 75%) |

Re-run `mvn clean verify` locally to refresh the percentage after code changes.

## Sprint Analytics

The analytics module (package `io.github.student.agile.analytics`) provides sprint reports and chart data.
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

Tests: `mvn test` runs the unit tests and `SprintAnalyticsIntegrationTest` (MockMvc, all endpoints
above including 400/404 cases); `mvn clean verify` additionally enforces JaCoCo coverage.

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
