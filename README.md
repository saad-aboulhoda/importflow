<img src="assets/icon.svg" width="64" height="64" alt="">

# ImportFlow: Reliable CSV Import Service

A Java 21 backend portfolio project for asynchronous, restartable product CSV imports. Created in [T3 Code](https://t3.codes).

## Run locally

Install Java 21 and Docker with Compose. Copy `.env.example` to `.env`, choose a local database password, then run:

```sh
docker compose up --build -d
curl http://localhost:8080/actuator/health
```

The application listens at http://localhost:8080. Database and upload files use named persistent volumes. `docker compose down` preserves both; `down -v` deletes data.

To use a local Java process, start only PostgreSQL with `docker compose up -d db`, export `DB_PASSWORD` to match `.env`, then run `./mvnw spring-boot:run`. In PowerShell use `./mvnw.cmd` and `$env:DB_PASSWORD = 'your-local-password'`. Environment files are read by Compose, not automatically by Spring Boot.

## Verify

```sh
./mvnw verify
```

Integration tests start real PostgreSQL through Testcontainers and require Docker. They fail if PostgreSQL cannot start; tests are never silently skipped. On a host with an existing dedicated test database, set `TEST_DATABASE_URL=jdbc:postgresql://localhost:5432/importflow_test`, `TEST_DATABASE_USER`, and `TEST_DATABASE_PASSWORD`. Tests clear this dedicated database. `./mvnw test` runs unit tests only.

## Structure

Start with `SPRING_PROFILES_ACTIVE=dev` to seed local accounts: `alice / alice-local-only` and `bob / bob-local-only`. Override passwords with `DEV_ALICE_PASSWORD` and `DEV_BOB_PASSWORD` before first start. Existing hashes are never overwritten. Other profiles do not seed users. Browser authentication uses sessions and CSRF-protected forms; no registration endpoint is provided.

One Spring Boot application, feature packages `auth`, `products`, `imports`, and `shared`. JDBC/explicit SQL handles persistence; Flyway owns the schema. PostgreSQL is also the durable queue. Uploaded input belongs outside static assets, on a shared persistent volume.

## Progress

- [ ] Foundation: Wrapper, PostgreSQL schema, health and packaging.
- [ ] Session authentication and owner isolation.
- [ ] Product upserts, filtering and pagination.
- [ ] Streaming upload and durable job creation.
- [ ] CSV validation, background batches and checkpoints.
- [ ] Claims, leases, bounded retries and recovery.
- [ ] Monitoring, reports and retry APIs.
- [ ] Thymeleaf interface and status polling.
- [ ] Integration suite, CI, generator and recovery documentation.

See [PROJECT_TRACKING.md](PROJECT_TRACKING.md) and [module issues](docs/issues/) for the historical July 15–August 14, 2026 plan and actual verification evidence. Git dates use that historical window at the user's explicit request; they do not represent actual test execution dates.
