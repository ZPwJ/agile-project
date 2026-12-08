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
- [Tests and Coverage](#tests-and-coverage)
- [Authentication](#authentication)
- [API Documentation](#api-documentation)
- [Useful URLs](#useful-urls)
- [Troubleshooting](#troubleshooting)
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
| Application PostgreSQL | Stores application data | `localhost:5432` (`APP_DB_PORT` in `.env`) |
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

**Java 21 is only required if you want to run the Spring Boot module directly on your machine rather than inside Docker.**

## Getting Started

### 1. Clone the repository

```bash
git clone <repository-url>
cd agile-project
```

Replace `<repository-url>` with the URL of your Git repository.

### 2. Create the environment file

Docker Compose reads passwords and secrets from a `.env` file in the repository root. Create it from the template:

```bash
cp .env.example .env
```

On Windows (cmd or PowerShell):

```bat
copy .env.example .env
```

Replace the `change-me-*` passwords with your own local values. `.env` is ignored by Git.
Keep `AUTH_SERVER_CLIENT_SECRET` unchanged: it must match the client secret in `realm-export.json`.
`SPRING_PROFILES_ACTIVE` selects the profile (`prod` or `demo`, see below) and `APP_DB_PORT` the port of the
application database on your machine (see [Troubleshooting](#troubleshooting) when 5432 is busy).

### 3. Start the application

Run the following command from the repository root:

```bash
docker compose -f compose.yaml up --build
```

Docker Compose builds and starts the application services and their database containers.

To run the stack in the background:

```bash
docker compose -f compose.yaml up --build -d
```

The first start takes a few minutes: the application is built with Maven inside Docker and Keycloak imports the realm.
The application is ready when its log shows `Started AgileServerApplication`.

The full stack also starts SonarQube (port `9000`), which needs about 2 GB of RAM and is not needed to use the API.
To start only the application and the services it depends on (both databases and Keycloak):

```bash
docker compose -f compose.yaml up --build agile-server
```

#### Profiles: `prod` and `demo`

| Profile | Data loaded on start |
|---|---|
| `prod` (default) | dictionaries only: issue statuses, types and priorities (`data-prod.sql`) |
| `demo` | the dictionaries and a demo project `9001` with two finished sprints and their history (`data-demo.sql`) |

Demo ids: project `9001`, sprints `9001` (Demo sprint 1) and `9002` (Demo sprint 2).

To start with demo data, set the profile in `.env` and start (or restart) the stack:

```properties
SPRING_PROFILES_ACTIVE=demo
```

```bash
docker compose -f compose.yaml up --build -d
```

Both scripts skip rows that already exist, so restarts add nothing. The database schema is created and updated by
Hibernate on start (`ddl-auto: update`); data is kept in the `app-db-data` volume. Switching back to `prod` does not
remove the demo rows; to start from an empty database use `docker compose down -v` (see step 5).
The demo data and the values to expect are described in [docs/sprint-analytics.md, section 9](docs/sprint-analytics.md#9-demo-data).

### 4. Verify the services

Once the services have started, the main endpoints are:

| Service | URL |
|---|---|
| Resource server (REST API) | [http://localhost:8081](http://localhost:8081) |
| Authentication server (Keycloak) | [http://localhost:8080](http://localhost:8080) |
| Swagger UI | [http://localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html) |
| OpenAPI specification | [http://localhost:8081/api-docs](http://localhost:8081/api-docs) |

Swagger UI and the OpenAPI specification are public; every API endpoint requires a JWT token
(see [Authentication](#authentication)). Without a token the API returns `401` with a JSON body.
Keycloak is ready when [http://localhost:8080/realms/agile-project](http://localhost:8080/realms/agile-project)
returns the realm description (JSON).

### 5. Stop the application

```bash
docker compose -f compose.yaml down
```

To remove the containers and associated Compose-managed volumes, use:

```bash
docker compose -f compose.yaml down -v
```

**Warning:** The `-v` option removes associated volumes and can permanently delete locally stored database data.

## Tests and Coverage

Running the tests requires Java 21. The project includes the Maven Wrapper, so Maven does not need to be installed.
Docker is not needed: the tests use an in-memory H2 database and mocked tokens.

```bash
./mvnw verify        # Linux / macOS / Git Bash
.\mvnw.cmd verify    # Windows (cmd, PowerShell)
```

`verify` runs all tests and fails the build when instruction coverage of production code is below 75%.
The HTML coverage report is generated in `target/site/jacoco/index.html`.
To run the tests and generate the report without the coverage check, use `./mvnw test jacoco:report`
(`.\mvnw.cmd test jacoco:report` on Windows).

The threshold, the scope of the measurement and the CI setup are described in
[docs/sprint-analytics.md, section 8](docs/sprint-analytics.md#8-test-coverage-wnf-3).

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

The realm contains two test accounts. They are development accounts with public passwords: never use them outside
local development.

| Username | Password | Client roles | Can use |
|---|---|---|---|
| `admin@agile.local` | `admin123` | `sm`, `client_user` | the analytics endpoints and the project management endpoints that require `sm` (create, update and delete a project, manage its members) |
| `developer@agile.local` | `dev123` | `dev`, `client_user` | the analytics endpoints and all endpoints that do not require `sm`; project management returns `403` |

The analytics endpoints (`/api/analytics/**`) require one of the Scrum team roles `sm`, `po` or `dev`; `client_user`
alone gives `403` (see [docs/sprint-analytics.md, section 1.9](docs/sprint-analytics.md#19-access-wnf-6)).
No account has the `po` role; to test it, add the role to a user in the Keycloak admin console
([http://localhost:8080/admin](http://localhost:8080/admin), user `admin`, password `KEYCLOAK_ADMIN_PASSWORD` from `.env`):
realm `agile-project` → *Users* → user → *Role mapping* → *Assign role* → client `agile-project-server`.

The Keycloak administrator `admin` belongs to the `master` realm and cannot call the API.

### Obtaining a JWT token

The client `agile-project-server` allows the password grant. Request the token from `localhost:8080`: the API accepts
only tokens issued by `http://localhost:8080/realms/agile-project` (a token requested through `127.0.0.1` or another
host name is rejected with `401`).

Linux / macOS / Git Bash:

```bash
TOKEN=$(curl -s -X POST "http://localhost:8080/realms/agile-project/protocol/openid-connect/token" \
  -d grant_type=password \
  -d client_id=agile-project-server \
  -d client_secret=agile-project-secret \
  -d username=admin@agile.local \
  -d password=admin123 | sed -E 's/.*"access_token":"([^"]+)".*/\1/')

curl -H "Authorization: Bearer $TOKEN" http://localhost:8081/api/scrum-project
```

Windows PowerShell:

```powershell
$body = @{
    grant_type    = "password"
    client_id     = "agile-project-server"
    client_secret = "agile-project-secret"
    username      = "admin@agile.local"
    password      = "admin123"
}
$token = (Invoke-RestMethod -Method Post -Body $body `
    -Uri "http://localhost:8080/realms/agile-project/protocol/openid-connect/token").access_token

Invoke-RestMethod -Uri "http://localhost:8081/api/scrum-project" -Headers @{ Authorization = "Bearer $token" }
```

The response of the token endpoint is JSON; the token is the `access_token` field. It is valid for **5 minutes**
(Keycloak default); after that the API returns `401` and a new token is needed.

With the `demo` profile, try the analytics endpoints, e.g.
`GET http://localhost:8081/api/analytics/sprints/9001/report` or
`GET http://localhost:8081/api/analytics/projects/9001/sprints/export.csv`.

## API Documentation

The API is described with OpenAPI (springdoc):

- **Swagger UI:** [http://localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html)
- **OpenAPI specification (JSON):** [http://localhost:8081/api-docs](http://localhost:8081/api-docs)

To call endpoints from Swagger UI, obtain a token (see above), click **Authorize**, paste the token itself
(without the `Bearer ` prefix) and confirm. Get a new token when the API starts returning `401`.

The sprint analytics module (sprint report, burndown and burnup charts, sprint comparison with the date filter and
CSV export) is described in [docs/sprint-analytics.md](docs/sprint-analytics.md): endpoints with parameters, sample
responses and error codes in [section 4](docs/sprint-analytics.md#4-endpoints), the common error format in
[section 6](docs/sprint-analytics.md#6-errors).

## Useful URLs

| What | URL | Notes |
|---|---|---|
| REST API | `http://localhost:8081/api/...` | JWT required |
| Swagger UI | [http://localhost:8081/swagger-ui/index.html](http://localhost:8081/swagger-ui/index.html) | public |
| OpenAPI specification | [http://localhost:8081/api-docs](http://localhost:8081/api-docs) | public |
| Token endpoint | `http://localhost:8080/realms/agile-project/protocol/openid-connect/token` | `POST`, see [Obtaining a JWT token](#obtaining-a-jwt-token) |
| Keycloak admin console | [http://localhost:8080/admin](http://localhost:8080/admin) | user `admin`, password `KEYCLOAK_ADMIN_PASSWORD` |
| Application database | `localhost:5432`, database `agiledb`, user `appuser` | password `POSTGRES_PASSWORD`; port `APP_DB_PORT` |
| SonarQube | [http://localhost:9000](http://localhost:9000) | only when the full stack is started |

## Troubleshooting

### Port 5432 is already in use

`docker compose up` fails with `Bind for 0.0.0.0:5432 failed: port is already allocated` or, on Windows,
`ports are not available: exposing port TCP 0.0.0.0:5432`. Usually a local PostgreSQL is running.

Check what uses the port:

```bash
lsof -i :5432                    # macOS / Linux
netstat -ano | findstr :5432     # Windows (the last column is the process id)
```

Then either:

- **use another port** (recommended): set `APP_DB_PORT=5433` in `.env` and start again. The containers still
  connect to each other on 5432; only database tools on your machine use `localhost:5433`;
- or **stop the local PostgreSQL**: `sudo systemctl stop postgresql` (Linux), `brew services stop postgresql` (macOS),
  or stop the `postgresql-x64-<version>` service in *Services* (`services.msc`) on Windows.

Ports `8080` (Keycloak) and `8081` (API) must be free as well. They cannot be changed in `.env`: the token issuer
`http://localhost:8080/realms/agile-project` is part of the configuration.

### `401` with a valid-looking token

- The token has expired (5 minutes): get a new one.
- The token was requested from another host than `localhost:8080` (e.g. `127.0.0.1`), so its issuer does not match.
- Keycloak was not ready when the token was requested: wait until the realm URL from step 4 returns JSON.

### `403` on `/api/analytics/**`

The user has no Scrum team role (`sm`, `po`, `dev`). Use one of the test accounts or assign a role
(see [Sample accounts](#sample-accounts)).

### `password authentication failed for user "appuser"`

The `agile-server` fails on start with `FATAL: password authentication failed for user "appuser"`. PostgreSQL sets
the password only when the `app-db-data` volume is created, so after `POSTGRES_PASSWORD` is changed in `.env` the
existing volume still has the old password.

Remove the volumes and start again:

```bash
docker compose -f compose.yaml down -v
docker compose -f compose.yaml up --build
```

**Warning:** `down -v` removes the volumes and deletes the local database data.

## Project Structure

```text
agile-project/
├── src/main/java/io/github/student/agile/
│   ├── config/          # Spring configuration (OpenAPI, auditing, clock)
│   ├── exception/       # exception types and error messages
│   ├── resource/
│   │   ├── analytics/   # sprint analytics: reports, charts, comparison, CSV export
│   │   ├── controller/  # REST controllers and the error handler
│   │   ├── domain/      # JPA entities
│   │   ├── dto/         # request and response objects
│   │   ├── mapper/      # entity <-> DTO mappers
│   │   ├── repository/  # Spring Data repositories
│   │   └── service/     # business logic
│   ├── security/        # JWT, Keycloak roles and Spring Security configuration
│   └── utils/
├── src/main/resources/
│   ├── application.yml        # configuration (port 8081, database, Keycloak, OpenAPI)
│   ├── application-demo.yml   # "demo" profile
│   ├── data-prod.sql          # dictionaries, loaded on every start
│   └── data-demo.sql          # demo data, "demo" profile only
├── src/test/                  # unit and integration tests (H2)
├── infrastructure/auth-server/realm-export.json   # Keycloak realm, client, roles and test accounts
├── docs/sprint-analytics.md   # sprint analytics module: endpoints, rules, errors, coverage, demo data
├── compose.yaml               # Docker Compose stack
├── .env.example               # template of .env
└── Dockerfile                 # application image
```

## Security Notes

- The configuration is meant for **local development** only: Keycloak runs in development mode (`start-dev`, HTTP),
  CORS allows any origin, and the client secret and test account passwords are public in `realm-export.json`.
- Keep `.env` out of Git (it is in `.gitignore`); put only your local passwords there.
- Before any deployment outside a developer machine: use HTTPS, a production Keycloak setup, new client secrets and
  accounts, and restrict CORS to the frontend origin.
