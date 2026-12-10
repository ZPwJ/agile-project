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
- [Sprint Analytics](#sprint-analytics)
- [Authentication](#authentication)
- [Testing](#testing)
- [Code Coverage](#code-coverage)

---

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

To run the application:

- [Docker](https://docs.docker.com/get-docker/) with [Docker Compose](https://docs.docker.com/compose/)

To build and test it on your machine:

- JDK 21
- Maven 3.9 or newer (the repository does not ship the `mvnw` wrapper scripts)

## Getting Started

### 1. Clone the repository

```bash
git clone https://github.com/ZPwJ/agile-project.git
cd agile-project
```

### 2. Create the `.env` file

Docker Compose reads the passwords from a local `.env` file, which is ignored by Git. Copy the template:

```bash
cp .env.example .env
```

and replace the placeholder values. Two pairs must be equal: `SPRING_DATASOURCE_PASSWORD` with `POSTGRES_PASSWORD`, and `KC_DB_PASSWORD` with `AUTH_DB_POSTGRES_PASSWORD`.

### 3. Start the application

Run the following command from the repository root:

```bash
docker compose up --build agile-server
```

This builds the application and starts it together with the services it depends on (application database, Keycloak and its database). Add `-d` to run in the background.

`compose.yaml` also defines SonarQube. The application does not need it; it starts only with `docker compose up` without a service name.

The database schema is created and updated by Hibernate (`ddl-auto: update`) on startup, and the dictionary tables are filled from `data-postgres.sql`. No manual migration steps are needed.

To start with demonstration data for sprint analytics, see [DEMO.md](DEMO.md).

### 4. Verify the services

| Service | URL |
|---|---|
| Resource server | [http://localhost:8081](http://localhost:8081) |
| Authentication server | [http://localhost:8080](http://localhost:8080) |
| Swagger UI | [http://localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html) |
| OpenAPI specification | [http://localhost:8081/api-docs](http://localhost:8081/api-docs) |

The API endpoints require a JWT access token (see [Authentication](#authentication)).

### 5. Stop the application

```bash
docker compose down
```

To remove the containers and associated Compose-managed volumes, use:

```bash
docker compose down -v
```

**Warning:** The `-v` option removes associated volumes and can permanently delete locally stored database data.

## Sprint Analytics

| Method | Endpoint | Returns |
|---|---|---|
| GET | `/api/sprint/{sprintId}/report` | Sprint summary and velocity |
| GET | `/api/sprint/{sprintId}/burndown` | Burndown chart points |
| GET | `/api/sprint/{sprintId}/burnup` | Burnup chart points |
| GET | `/api/scrum-project/{projectId}/sprint-comparison` | Comparison of the project's sprints |
| GET | `/api/scrum-project/{projectId}/sprint-comparison/csv` | The same comparison as a CSV file |

- Only the project owner and project members have access.
- Both comparison endpoints accept the optional `from` and `to` parameters (`yyyy-MM-dd`, UTC, inclusive). A sprint matches when its period overlaps the range; planned sprints are skipped when a date filter is used.
- Velocity is the sum of estimations of the sprint's `DONE` issues. An issue without an estimation counts as an issue and adds 0 story points.
- Closing a sprint keeps it (with `endDate`) so that it can be reported; a closed sprint can no longer be changed.

Documentation:

- [docs/analytics.md](docs/analytics.md) (in Polish): domain rules, calculation rules and the API contract,
- [docs/error-handling.md](docs/error-handling.md) (in Polish): error responses,
- [DEMO.md](DEMO.md): demonstration data,
- [client/http/client.http](client/http/client.http): example requests.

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

The imported realm contains two accounts for local use only:

| Username | Roles |
|---|---|
| `admin@agile.local` | `sm`, `client_user` |
| `developer@agile.local` | `dev`, `client_user` |

Their passwords and the client secret are defined in `infrastructure/auth-server/realm-export.json`. The request that obtains a token is the first one in [client/http/client.http](client/http/client.http).

---

## Testing

```bash
mvn clean verify
```

Tests use an in-memory H2 database, so they need neither Docker nor a `.env` file.

---

## Code Coverage

The project uses **JaCoCo 0.8.15** to measure instruction coverage.

### Coverage requirements

- Minimum instruction coverage: **75%**.
- Coverage counter: `INSTRUCTION`.
- Coverage value: `COVEREDRATIO`.
- Coverage verification is executed during Maven's `verify` phase.

### Measurement scope

The following classes and packages are excluded from coverage measurement:

- `AgileServerApplication`
- `io.github.student.agile.config`
- `io.github.student.agile.security`

These exclusions cover application bootstrap, configuration and security infrastructure. Business logic remains included in the coverage measurement.

### Current coverage results

The local verification performed on December 10, 2026 reported:

| Metric | Result |
|---|---:|
| Instruction coverage | **94.75%** |
| Covered instructions | 4,764 |
| Missed instructions | 264 |
| Total instructions | 5,028 |
| Required minimum | 75% |

### Running coverage verification

Run the following command from the project root:

```bash
mvn clean verify
```

The build fails if instruction coverage falls below 75%.

The HTML coverage report is generated at:

`target/site/jacoco/index.html`

### Continuous Integration

GitHub Actions executes `mvn -B clean verify` on pushes and pull requests targeting the configured branches.

The CI pipeline verifies tests and enforces the minimum instruction coverage requirement.
