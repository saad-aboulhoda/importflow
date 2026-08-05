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

Failed jobs can be explicitly retried while below the total attempt limit. `POST /api/imports/{id}/retry` returns 202 and preserves committed counters/checkpoints. Retrying PENDING, RUNNING, COMPLETED or attempt-exhausted jobs returns 409. `GET /api/imports/{id}/errors` returns bounded pages; `/errors.csv` streams a real CSV report in 500-error keyset chunks. Spreadsheet-sensitive cells are prefixed with an apostrophe. Reports downloaded during processing contain the errors visible as chunks are read, so download after completion for the final report.

Workers claim jobs with short `FOR UPDATE SKIP LOCKED` transactions and fresh UUID tokens. Each batch locks the job, verifies RUNNING/token/owner and the lease using PostgreSQL `clock_timestamp()` after acquiring the lock, then writes and renews the lease before committing. Renewal, completion, failure and takeover use the same row lock. A lease alone is not a fence: the token plus locked transaction rejects stale workers after takeover. Expired jobs return to PENDING below three total attempts; exhausted jobs become FAILED. Deterministic tests expire leases by updating database state, without arbitrary sleeps.

Recovery reopens the immutable file and skips committed logical records. Rescanning costs O(committed records) for each recovery and does not use unsafe byte offsets; heartbeat renewals also run during this scan. Configure `IMPORT_LEASE` above the worst expected single-record parse time and database-batch duration. No transaction remains open while parsing a file. Multiple application instances must share PostgreSQL **and the same upload volume**. Browser sessions are process-local, so a multi-instance HTTP deployment needs sticky sessions; background workers do not depend on an HTTP session.

CSV input uses strict UTF-8 (an optional UTF-8 BOM is accepted), a real RFC 4180 parser, unique headers including `sku,name,price,stock`, and quoted commas/newlines. Logical data record numbers begin at 1, excluding the header. Empty physical records are parsed and fail structural validation. Structurally valid rows with invalid values are rejected individually; structural errors fail the job. Input with just the required header completes with zero processed records. Price/stock text has a 32-character cap in addition to its numeric limits.

Batch-level atomicity: a batch commits product upserts, unique `(job_id, record_number)` validation errors, counters and its checkpoint together. A later failure leaves earlier batches committed. Processing uses at-least-once execution with idempotent committed effects, not general exactly-once execution. Defaults are 500 records per batch and two workers, with a synchronous executor handoff and no queued tasks. Memory holds one parser record and one bounded batch of validated values/excerpts; an individual raw CSV record can be as large as the configured upload limit.

Uploads stream to generated names on persistent storage, are flushed and renamed before a PENDING database row is inserted, and are deleted if that insert fails. A process crash between the filesystem operation and database insert can leave an orphan file; filesystem and PostgreSQL operations are not one transaction. Storage must provide durable local-volume semantics. This protects application-process crash recovery, not arbitrary disk loss or unflushed filesystem directory metadata after power failure. HTTP upload retries create new jobs; request idempotency keys are outside v1.

Product semantics: products belong to a user, and `(user_id, sku)` is unique. Valid CSV records insert or update products; the last valid occurrence of a SKU in a file wins. Concurrent imports touching one SKU use the last committed update. Valid records processed are not the number of distinct products created. SKU/name limits are 100/255 Unicode characters; prices use `BigDecimal` and `NUMERIC(12,2)` (0–9999999999.99); stock is 0–2147483647. `GET /api/products?q=keyboard&page=0&size=20` searches SKU/name; pages start at zero and size is 1–100.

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
