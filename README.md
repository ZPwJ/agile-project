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
- [Running Without Docker](#running-without-docker)
- [Running Tests](#running-tests)
- [Code Coverage](#code-coverage)
- [Sprint analytics demo](#sprint-analytics-demo)
- [Authentication](#authentication)
- [API Documentation](#api-documentation)
- [Useful URLs](#useful-urls)
- [Project Structure](#project-structure)
- [Security Notes](#security-notes)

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
- **Sprint Analytics** — Sprint report, velocity, burndown and burnup data, sprint comparison with a date filter and CSV export, all calculated from a sprint event log.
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
| JUnit 5, H2 | Unit and integration tests |
| JaCoCo | Code coverage report and threshold |
| GitHub Actions | CI: `mvn verify` on the main and team branches |

*The stack above reflects the technologies identified in the project configuration. Additional frameworks and libraries may be present in the individual modules.*

## Prerequisites

Before starting, ensure you have:

- [Docker](https://docs.docker.com/get-docker/) with [Docker Compose](https://docs.docker.com/compose/) v2 (`docker compose`)
- free local ports `8080` (Keycloak), `8081` (API) and `5432` (application database)

**Java 21 and Maven 3.9 are only required to run the application or the tests directly on your machine.** Both can also be run inside Docker (see [Running Tests](#running-tests)).

## Getting Started

### 1. Clone the repository

```bash
git clone <repository-url>
cd agile-project
```

Replace `<repository-url>` with the URL of your Git repository.

### 2. Configure the environment

Passwords and secrets are not stored in the repository. `compose.yaml` reads them from a `.env` file in the repository root, which is ignored by Git. Create it from the template:

```bash
cp .env.example .env
```

The template contains demo values that work out of the box for local development. You can change them, but keep the pairs marked in the file equal.

| Variable | Used by | Purpose |
|---|---|---|
| `POSTGRES_PASSWORD` | `app-db` | Password of the application database. Must equal `SPRING_DATASOURCE_PASSWORD`. |
| `SPRING_DATASOURCE_PASSWORD` | `agile-server` | Password the API uses to connect to the application database. |
| `AUTH_DB_POSTGRES_PASSWORD` | `auth-db` | Password of the Keycloak database. Must equal `KC_DB_PASSWORD`. |
| `KC_DB_PASSWORD` | `auth-server` | Password Keycloak uses to connect to its database. |
| `KEYCLOAK_ADMIN_PASSWORD` | `auth-server` | Password of the Keycloak console user `admin`. |
| `AUTH_SERVER_CLIENT_SECRET` | `auth-server`, `agile-server` | Secret of the `agile-project-server` client, set in the realm on import. |
| `AGILE_ADMIN_PASSWORD` | `auth-server` | Password of the sample account `admin@agile.local`, set on import. |
| `AGILE_DEVELOPER_PASSWORD` | `auth-server` | Password of the sample account `developer@agile.local`, set on import. |
| `SONAR_DB_PASSWORD` | `sonarqube`, `sonarqube-db` | Only needed when you start SonarQube. |

### 3. Start the application

Run the following command from the repository root:

```bash
docker compose up --build app-db auth-db auth-server agile-server
```

This builds the API image and starts the API, Keycloak and their databases. Add `-d` to run the stack in the background. Running `docker compose up --build` without service names additionally starts SonarQube (`http://localhost:9000`), which is not needed to use the application.

On startup the API fills the dictionary tables (`issue_status`, `issue_type`, `issue_priority`) from `src/main/resources/data-postgres.sql`. To check them:

```bash
docker compose exec app-db psql -U appuser -d agiledb \
  -c "select count(*) from issue_status" \
  -c "select count(*) from issue_type" \
  -c "select count(*) from issue_priority"
```

Expected counts: 5, 4 and 5.

### 4. Verify the services

Once the services have started, the main endpoints are:

| Service | URL |
|---|---|
| Resource server (API) | [http://localhost:8081](http://localhost:8081) |
| Authentication server (Keycloak) | [http://localhost:8080](http://localhost:8080) |
| Swagger UI | [http://localhost:8081/swagger-ui](http://localhost:8081/swagger-ui) |
| OpenAPI specification | [http://localhost:8081/api-docs](http://localhost:8081/api-docs) |

All endpoints except the API documentation require a bearer token (see [Authentication](#authentication)).

### 5. Stop the application

```bash
docker compose down
```

To also remove the Compose-managed volumes, use:

```bash
docker compose down -v
```

**Warning:** The `-v` option removes associated volumes and permanently deletes locally stored database data.

## Running Without Docker

To run the API on your machine (for example from an IDE), start only its dependencies in Docker:

```bash
docker compose up app-db auth-db auth-server
```

Then start the API with Java 21 and Maven, passing the database password from `.env`:

```bash
export SPRING_DATASOURCE_PASSWORD=$(grep '^SPRING_DATASOURCE_PASSWORD=' .env | cut -d= -f2-)
mvn spring-boot:run
```

`SPRING_DATASOURCE_PASSWORD` has no default value, so the API does not start without it. In an IDE, set it in the run configuration. The remaining settings in `src/main/resources/application.yml` default to the local Docker services.

## Running Tests

Tests use an in-memory H2 database (`src/test/resources/application.yml`), so they need neither the Docker stack nor a `.env` file.

With Java 21 and Maven installed:

```bash
mvn test
```

Without a local Java installation, run them in a Maven container:

```bash
mkdir -p ~/.m2
docker run --rm -u "$(id -u):$(id -g)" \
  -v "$PWD":/app -w /app \
  -v "$HOME/.m2":/var/maven/.m2 -e MAVEN_CONFIG=/var/maven/.m2 \
  maven:3.9.9-eclipse-temurin-21 mvn -B -Duser.home=/var/maven test
```

The `-u` option keeps the generated `target/` directory owned by your user. Test reports are written to `target/surefire-reports/`.

## Code Coverage

Coverage is measured with JaCoCo. Run the full build, which runs the tests, generates the report and checks the coverage threshold:

```bash
mvn verify
```

In Docker, use the command from [Running Tests](#running-tests) with `verify` instead of `test`.

- The build fails (`Coverage checks have not been met`) when instruction coverage of the production code drops below **75%**.
- HTML report: `target/site/jacoco/index.html`; XML and CSV: `target/site/jacoco/jacoco.xml`, `target/site/jacoco/jacoco.csv`.
- `mvn test` alone does not generate the report; use `mvn test jacoco:report` for a report without the threshold check.
- CI (`.github/workflows/maven.yml`) runs `mvn -B verify` on pushes and pull requests to `main` and `feature/i1s-7_7-g3`, shows the coverage in the run summary and uploads the report as the `jacoco-report` artifact.

The measurement scope and the latest results are described in [docs/coverage.md](docs/coverage.md).

## Sprint analytics demo

See the [demo setup and API walkthrough](docs/sprint-analytics-demo.md).

## Authentication

Agile Project uses a separate authentication and authorization server (Keycloak) to issue access tokens for protected API requests.

### Realm configuration

The authentication server imports its initial realm configuration from:

```text
infrastructure/auth-server/realm-export.json
```

The file contains no secrets. Keycloak replaces the `${...}` placeholders with the environment variables from `.env` while importing.

The imported configuration defines the following realm and client:

| Setting | Value |
|---|---|
| Realm | `agile-project` |
| Client ID | `agile-project-server` |
| Client secret | value of `AUTH_SERVER_CLIENT_SECRET` |
| Token endpoint | `http://localhost:8080/realms/agile-project/protocol/openid-connect/token` |

The realm is imported only into an empty Keycloak database. After changing `realm-export.json` or the related variables in `.env`, recreate Keycloak and its database:

```bash
docker compose rm -sf auth-server auth-db
docker compose up -d auth-db auth-server
```

### Sample accounts

The realm contains two demo accounts. Their passwords come from `.env`; the values below are the defaults from `.env.example`.

| Username | Password variable | Default password | Client roles |
|---|---|---|---|
| `admin@agile.local` | `AGILE_ADMIN_PASSWORD` | `admin123` | `sm`, `client_user` |
| `developer@agile.local` | `AGILE_DEVELOPER_PASSWORD` | `dev123` | `dev`, `client_user` |

The Keycloak administration console is available at [http://localhost:8080](http://localhost:8080) with the user `admin` and the password `KEYCLOAK_ADMIN_PASSWORD`.

### Obtaining an access token

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/realms/agile-project/protocol/openid-connect/token \
  -d grant_type=password \
  -d client_id=agile-project-server \
  -d client_secret="$(grep '^AUTH_SERVER_CLIENT_SECRET=' .env | cut -d= -f2-)" \
  -d username=admin@agile.local \
  -d password="$(grep '^AGILE_ADMIN_PASSWORD=' .env | cut -d= -f2-)" \
  | sed -E 's/.*"access_token":"([^"]+)".*/\1/')

curl -H "Authorization: Bearer $TOKEN" http://localhost:8081/api/scrum-project
```

### HTTP client requests

`client/http/client.http` contains requests for the JetBrains HTTP Client (IntelliJ IDEA). Public settings are in `client/http/http-client.env.json`. The secrets are read from `client/http/http-client.private.env.json`, which is ignored by Git. Create it from the template and fill it with the values from `.env`:

```bash
cp client/http/http-client.private.env.json.example client/http/http-client.private.env.json
```

Then select the `dev` environment when running a request.

## API Documentation

The REST API is described with OpenAPI. Open [Swagger UI](http://localhost:8081/swagger-ui), click **Authorize** and paste an access token to call protected endpoints from the browser. The raw specification is available at [http://localhost:8081/api-docs](http://localhost:8081/api-docs).

### Sprint analytics endpoints

The sprint analytics endpoints are grouped under the **Sprint analytics** tag in Swagger UI. They are available to project members; other users get 403.

| Method and path | Response | Errors |
|---|---|---|
| `GET /api/report/sprint/{sprintID}` | sprint report (`SprintReportDTO`) | 400, 403, 404, 409 |
| `GET /api/report/sprint/{sprintID}/burndown` | burndown points (`BurndownDTO`) | 400, 403, 404, 409 |
| `GET /api/report/sprint/{sprintID}/burnup` | burnup points (`BurnupDTO`) | 400, 403, 404, 409 |
| `GET /api/report/project/{projectID}/sprints?from=&to=` | sprint comparison (`SprintComparisonDTO`) | 400, 403, 404 |
| `GET /api/report/project/{projectID}/sprints/export?from=&to=` | CSV file | 400, 403, 404 |

409 means that the sprint has not started yet. `from` and `to` are optional, inclusive UTC days in the `YYYY-MM-DD` format. Errors use a common JSON format (`timestamp`, `status`, `error`, `message`, `path`).

Further documentation:

- [docs/analytics-assumptions.md](docs/analytics-assumptions.md): calculation rules for velocity, burndown and burnup, issues without estimates, sprints without history, filters and CSV format
- [docs/sprint-analytics-demo.md](docs/sprint-analytics-demo.md): demo data and expected results
- [docs/error-handling.md](docs/error-handling.md): error format and status codes
- [docs/schema-changes.md](docs/schema-changes.md): database schema changes
- [docs/coverage.md](docs/coverage.md): coverage threshold and results

## Useful URLs

| Purpose | URL |
|---|---|
| API | http://localhost:8081 |
| Swagger UI | http://localhost:8081/swagger-ui |
| OpenAPI specification | http://localhost:8081/api-docs |
| Keycloak administration console | http://localhost:8080 |
| Token endpoint | http://localhost:8080/realms/agile-project/protocol/openid-connect/token |
| SonarQube (optional) | http://localhost:9000 |

## Project Structure

```text
.
├── .github/workflows/           # CI: mvn verify with the JaCoCo threshold
├── client/http/                 # JetBrains HTTP Client requests and environments
├── docs/                        # analytics rules, demo, error handling, schema changes, coverage
├── infrastructure/auth-server/  # Keycloak realm imported on startup
├── src/main/java/io/github/student/agile/
│   ├── config/                  # OpenAPI and auditing configuration
│   ├── exception/               # domain exceptions, global error handler, messages
│   ├── resource/
│   │   ├── controller/          # REST controllers
│   │   ├── domain/              # JPA entities
│   │   ├── dto/                 # request and response objects
│   │   ├── mapper/              # entity-to-DTO mappers
│   │   ├── repository/          # Spring Data repositories
│   │   └── service/             # business logic and reports
│   ├── security/                # JWT resource server configuration
│   └── utils/
├── src/main/resources/          # application.yml, data-postgres.sql (dictionaries), demo seed
├── src/test/                    # unit and integration tests (H2)
├── .env.example                 # template of the local .env file
├── compose.yaml                 # local Docker Compose stack
└── Dockerfile                   # API image
```

## Security Notes

- Passwords and secrets are provided through environment variables. The repository contains only `.env.example` and `http-client.private.env.json.example` with demo values for local development.
- Never commit `.env` or `client/http/http-client.private.env.json`; both are listed in `.gitignore`.
- Change all values from `.env.example` before running the stack anywhere other than your own machine. Keycloak runs in development mode (`start-dev`), which is not meant for production.
