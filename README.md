# Contact Management System

Keep every contact, email address and phone number in one place. People register with an email address or a phone number, sign in, and manage their own address book: add, edit, search, view and delete contacts, each with labelled email addresses and phone numbers.

> **Stage 2 of 8: Domain model, SQL schema and global exception handling.** This repository is delivered in reviewable increments. Every stage is a complete, working snapshot that builds on the previous one; the checklist below shows what is already implemented and what comes next.

## Requirements checklist

| # | Requirement | Status |
|---|---|---|
| 1 | Project setup: Java, Spring Boot, SQL Server, Git | Done (stage 1) |
| 2 | Application logging with SLF4J / Logback (requests, errors, user activity) | Done (stage 1); audit entries for user activity arrive in stage 3 |
| 3 | JPA and SQL database schema for users, contacts and related data | Done (stage 2) |
| 4 | Global exception handling, logged with SLF4J | Done (stage 2) |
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

The second command waits for SQL Server and creates the empty `contactsdb` database. Start the backend after it prints `Database contactsdb is ready` and exits successfully. If it exits with an error, check `docker compose logs sqlserver` and rerun the second command. Hibernate creates the mapped tables when the backend starts.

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
| `JPA_DDL_AUTO` | `update` | Hibernate updates the mapped tables on startup. Use `none` for a manually managed schema |
| `LOG_DIR` / `APP_LOG_LEVEL` | `logs` / `INFO` | folder of the log files / level of `com.contactmanager` |
| `SERVER_PORT` | `8080` | HTTP port of the API |

## Error format

Every failing request returns the same JSON body, and every error is logged:

```json
{
  "timestamp": "2026-03-14T09:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/contacts",
  "fieldErrors": { "firstName": "First name is required", "emails[0].address": "Email address is not valid" }
}
```

`fieldErrors` only appears for validation errors. Status codes:

| Status | Meaning |
|---|---|
| 400 | validation errors, malformed JSON, bad parameters, business rule violations |
| 404 | not found (a contact of another user is reported as not found, too) |
| 405 / 415 | wrong HTTP method / content type |
| 409 | duplicate email or phone number, or another database constraint |
| 413 | upload larger than 2 MB |
| 500 | unexpected error: generic message for the client, full stack trace in the log |

## Database

Tables (created by Hibernate with `JPA_DDL_AUTO=update`, or by hand with `database/schema.sql`):

| Table | Columns |
|---|---|
| `users` | `id`, `first_name`, `last_name`, `email` (optional, unique), `phone` (optional, unique), `password_hash` (BCrypt), `created_at` |
| `contacts` | `id`, `owner_id` (to `users`), `first_name`, `last_name`, `title`, `created_at`, `updated_at`; index on `(owner_id, last_name, first_name)` |
| `contact_emails` | `id`, `contact_id` (to `contacts`), `label`, `address` |
| `contact_phones` | `id`, `contact_id` (to `contacts`), `label`, `phone_number` |

Design notes:

- A user registers with an email **or** a phone number, so both columns are nullable. SQL Server treats NULLs as equal in a plain `UNIQUE` constraint (only one row could have no email), so uniqueness uses *filtered* unique indexes (`WHERE email IS NOT NULL`). Hibernate's SQL Server dialect generates the same.
- Names and titles are `NVARCHAR`, so Urdu, Arabic, Chinese and other scripts are stored correctly.
- Every contact belongs to one user (`owner_id`) and every query is scoped by it. Deleting a user cascades to their contacts and contact details; deleting a contact cascades to its emails and phone numbers. Both Hibernate-generated and manual schemas enforce these foreign-key cascades.
- Collections are lazy and batch-fetched (`default_batch_fetch_size`) so listing a page of contacts does not trigger one query per contact; `open-in-view` is off.
- To own the schema, run `database/schema.sql` and start the API with `JPA_DDL_AUTO=none`.

## Logging

SLF4J API with Logback (`backend/src/main/resources/logback-spring.xml`).

| Output | Content |
|---|---|
| console | everything at INFO and above |
| `logs/contact-management-system.log` | everything; rolled daily and at 10 MB, 14 days kept |
| `logs/error.log` | ERROR level only |
| `logs/audit.log` | user activity (`event=...` lines appear from stage 3 on) |

Application requests carry a request ID in the logs and in the `X-Request-Id` response header. The filter skips paths starting with `/actuator`, so those responses omit the header. Startup logs use `req=none`, and logs without an authenticated user use `user=anonymous`.
The exception handler logs client errors as warnings and unexpected errors with a stack trace.
Passwords and tokens must never be logged.
Change the folder with `LOG_DIR` and the level with `APP_LOG_LEVEL`.

## Tests

```bash
cd backend && mvn test            # uses an in-memory H2 database: no SQL Server needed
```

- **Context**: the whole Spring context starts (smoke test)

- **Persistence**: H2 repository tests cover owner isolation, search, pagination, cascading deletes and unique email addresses.
- **Errors**: handler tests verify HTTP status codes and error responses.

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
      dto/                              request / response records
      entity/                           JPA entities
      exception/                        domain exceptions, global exception handler
      repository/                       Spring Data JPA repositories
    src/main/resources/                 application.yml, logback-spring.xml
    src/test/java/com/contactmanager/   unit, slice and end-to-end tests (H2 in memory)
  database/                             SQL Server scripts
  docker-compose.yml                    SQL Server
  .github/pull_request_template.md      pull-request checklist
```

## Troubleshooting

- **`Login failed for user 'sa'`**: SQL Server keeps the password it was first started with, so make sure `DB_PASSWORD` matches that original password. `docker compose down` stops the containers without deleting the database volume. Do not use `docker compose down -v` to reset credentials unless you have a verified backup and intentionally accept deleting all data in that volume.
- **`Cannot open database "contactsdb"`**: run `docker compose up -d` (the `db-init` container creates it) or `database/init-database.sql`.
- **A port is already in use** (1433, 8080): stop the other process or change the port (`SERVER_PORT` for the API).
- **Mockito / Byte Buddy errors on very new JDKs**: build with JDK 17 or 21.
