# Module 1 — Project foundation

## Problem and intended outcome

Deliver project foundation as a runnable, verified part of ImportFlow, a small backend portfolio project with reliable asynchronous CSV imports.

## User stories

- [x] As a developer, I can build the application using the Maven Wrapper.
- [ ] As a developer, I can start PostgreSQL and the application using Docker Compose.
- [x] As a developer, database migrations initialize the required schema.
- [x] As an operator, I can check application health.

## Technical implementation tasks

- [x] Configure Java 21, stable Spring Boot, Maven Wrapper, JDBC, Flyway, validation, security, Thymeleaf and Actuator.
- [x] Create users, products, import_jobs and import_errors with constraints and query indexes.
- [ ] Provide Dockerfile, Compose health checks, persistent PostgreSQL/upload volumes and .env.example.

## Observable acceptance criteria

- [x] Maven verify runs with Java 21.
- [x] A real PostgreSQL database applies V1 and enforces price, counter and unique SKU constraints.
- [x] /actuator/health returns UP when PostgreSQL is available; Compose configuration is documented.

## Required tests

- [x] Foundation PostgreSQL migration/constraint integration tests; health smoke check.

## Dependencies

None.

## Proposed branch

`feat/1-foundation`

## Suggested commit boundaries and planned period

**July 15–17, 2026** (historical planning metadata).

- July 15: build and wrapper
- July 16: schema and migration tests
- July 17: packaging/configuration and debugging

Allow the indicated debugging/integration buffers; a daily commit is not required. GitHub issue/PR creation dates remain actual. Git timestamps use this window only at the user’s explicit request, documented in PROJECT_TRACKING.md.
