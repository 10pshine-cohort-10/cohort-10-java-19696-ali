# Contact Management System

Keep every contact, email address and phone number in one place. People register with an email address or a phone number, sign in, and manage their own address book: add, edit, search, view and delete contacts, each with labelled email addresses and phone numbers.

> **Stage 1 of 8: Project setup, SQL Server and logging.** This repository is delivered in reviewable increments. Every stage is a complete, working snapshot that builds on the previous one; the checklist below shows what is already implemented and what comes next.

## Requirements checklist

| # | Requirement | Status |
|---|---|---|
| 1 | Project setup: Java, Spring Boot, SQL Server, Git | Done (stage 1) |
| 2 | Application logging with SLF4J / Logback (requests, errors, user activity) | Done (stage 1); audit entries for user activity arrive in stage 3 |
| 3 | JPA and SQL database schema for users, contacts and related data | Planned (stage 2) |
| 4 | Global exception handling, logged with SLF4J | Planned (stage 2) |
| 5 | Authentication and authorization: self-registration with email or phone, login, change password | Planned (stage 3) |
| 6 | Contacts API: paginated list, search / filter, create, update, delete, detail view | Planned (stage 4) |
| 7 | Unit tests with JUnit and Mockito for controllers, services and data access (every stage ships with its tests) | In progress: every stage ships with its tests |
| 8 | React.js UI: login and registration screens, profile screen with change password and logout | Planned (stage 5) |
| 9 | React.js UI: contact management screen (paginated list, search, create / update / delete modals, details) | Planned (stage 6) |
| 10 | Optional: export contacts to a file and import them from a file | Planned (stage 7) |
| 11 | SonarQube integration with rules for Java and JavaScript | Planned (stage 8) |
| 12 | Git version control with a branching and merging strategy | Done (stage 1) |

## Tech stack

| Area | Technology |
|---|---|
| Backend | Java 17, Spring Boot 3.5, Spring MVC (REST), Bean Validation |
| Persistence | Spring Data JPA, Hibernate, SQL Server 2022 (H2 in memory for tests) |
| Logging | SLF4J with Logback: console, rolling files and an audit log |
| Testing | JUnit 5, Mockito, Spring Boot Test / MockMvc, AssertJ |
| Tooling | Maven, npm, Docker Compose, Git |

## Getting started

### Prerequisites

- JDK 17 or 21 and Maven 3.9+ (newer JDKs may not yet be supported by the test tooling)
- Docker Desktop, for SQL Server (or your own SQL Server instance)

### 1. Database

Set a strong `DB_PASSWORD` in your terminal before starting Compose and Spring Boot. In PowerShell, use `$env:DB_PASSWORD = [System.Net.NetworkCredential]::new("", (Read-Host "Local SQL Server password" -AsSecureString)).Password`. Run both commands from that terminal, or set the same variable in each terminal.

```bash
docker compose up -d sqlserver
docker compose run --rm db-init
```

The second command waits for SQL Server and creates the empty `contactsdb` database. Start the backend after it prints `Database contactsdb is ready` and exits successfully. If it exits with an error, check `docker compose logs sqlserver` and rerun the second command. Stage 2 adds the contact tables.

Without Docker: install SQL Server, run `database/init-database.sql` (SSMS / Azure Data Studio) and point the API at it with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` (see [Configuration](#configuration)). On Apple Silicon the SQL Server image needs Docker Desktop's x86/amd64 emulation (Rosetta).

### 2. Backend

```bash
cd backend
mvn spring-boot:run
```

The API listens on <http://localhost:8080>.

Check that it is up:

```bash
curl http://localhost:8080/actuator/health
# {"status":"UP"}
```

## Configuration

Backend settings live in `backend/src/main/resources/application.yml`; each one can be overridden with an environment variable.

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:sqlserver://localhost:1433;databaseName=contactsdb;encrypt=true;trustServerCertificate=true` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `sa` / required environment variable | database login (docker-compose reads `DB_PASSWORD` from `.env`) |
| `JPA_DDL_AUTO` | `update` | Hibernate updates tables for mapped entities on startup |
| `LOG_DIR` / `APP_LOG_LEVEL` | `logs` / `INFO` | folder of the log files / level of `com.contactmanager` |
| `SERVER_PORT` | `8080` | HTTP port of the API |

## Logging

SLF4J API with Logback (`backend/src/main/resources/logback-spring.xml`).

| Output | Content |
|---|---|
| console | everything at INFO and above |
| `logs/contact-management-system.log` | everything; rolled daily and at 10 MB, 14 days kept |
| `logs/error.log` | ERROR level only |
| `logs/audit.log` | user activity (`event=...` lines appear from stage 3 on) |

Application requests carry a request ID in the logs and in the `X-Request-Id` response header. The filter skips paths starting with `/actuator`, so those responses omit the header. Startup logs use `req=none`, and logs without an authenticated user use `user=anonymous`.
Passwords and tokens must never be logged.
Change the folder with `LOG_DIR` and the level with `APP_LOG_LEVEL`.

## Tests

```bash
cd backend && mvn test            # uses an in-memory H2 database: no SQL Server needed
```

- **Context**: the whole Spring context starts (smoke test)

## Git workflow

| Branch | Purpose |
|---|---|
| `main` | always releasable; only updated by merging `develop` (release) or a hotfix |
| `develop` | integration branch; every feature is merged here first |
| `feature/<short-name>` | one branch per feature or fix, created from `develop` |
| `hotfix/<short-name>` | urgent fix created from `main`, merged back into `main` and `develop` |

1. `git checkout develop && git pull`, then `git checkout -b feature/<short-name>`.
2. Commit small, working steps with [Conventional Commits](https://www.conventionalcommits.org/) messages (`feat:`, `fix:`, `test:`, `docs:`, `refactor:`, `chore:`).
3. Push the branch and open a pull request into `develop`; the pull-request template is the review checklist.
4. After review, merge (squash or `--no-ff`) and delete the branch.
5. To release, merge `develop` into `main` and tag it (`git tag v1.0.0`).

## Project structure

```text
contact-management-system/
  backend/                              Spring Boot REST API (Maven)
    src/main/java/com/contactmanager/
      config/                           request logging filter
    src/main/resources/                 application.yml, logback-spring.xml
    src/test/java/com/contactmanager/   unit, slice and end-to-end tests (H2 in memory)
  database/                             SQL Server scripts
  docker-compose.yml                    SQL Server
  .github/pull_request_template.md      pull-request checklist
```

## Troubleshooting

- **`Login failed for user 'sa'`**: SQL Server enforces a strong password and keeps the one it was first started with. Make sure `DB_PASSWORD` matches; to start over, run `docker compose down -v`.
- **`Cannot open database "contactsdb"`**: run `docker compose up -d` (the `db-init` container creates it) or `database/init-database.sql`.
- **A port is already in use** (1433, 8080): stop the other process or change the port (`SERVER_PORT` for the API).
- **Mockito / Byte Buddy errors on very new JDKs**: build with JDK 17 or 21.
