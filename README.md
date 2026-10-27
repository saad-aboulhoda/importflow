<img src="assets/icon.svg" width="64" height="64" alt="">

# ImportFlow: Reliable CSV Import Service

A Java 21 backend portfolio project: upload a product CSV, process it asynchronously, and resume committed progress after an application crash. Built as one Spring Boot application with explicit SQL transactions and a PostgreSQL-backed queue. Created in [T3 Code](https://t3.codes).

**Delivered:** authentication, uploads, background processing, checkpoints, fenced claims/leases, bounded retries, monitoring APIs, rejection reports and a small Thymeleaf interface. The complete implementation is on `feat/9-delivery` while the nine module PRs await review. See [project tracking](PROJECT_TRACKING.md) for the issue/branch/PR stack and historical July 15–August 14, 2026 plan.

## Quick start

Docker Engine/Desktop with Compose v2 is enough for the container path. Host Java 21 is required for local Maven commands; Python 3 is optional for data generation and the API helper.

```sh
cp .env.example .env
# Edit .env: choose your own DB_PASSWORD.
docker compose up --build -d --wait
curl http://localhost:8080/actuator/health
```

PowerShell: use `Copy-Item .env.example .env` for the first command. Open http://localhost:8080 and sign in:

- `alice / alice-local-only`
- `bob / bob-local-only`

These documented credentials exist **only with the explicit `dev` profile**, selected by the development Compose example. Override `DEV_ALICE_PASSWORD` and `DEV_BOB_PASSWORD` before first start. Seeding hashes passwords with BCrypt and never resets existing hashes. Other profiles seed no accounts; there is no registration/password-reset endpoint in v1.

Upload [samples/valid.csv](samples/valid.csv) or [samples/invalid-values.csv](samples/invalid-values.csv). Follow the details page, inspect the rejection count, download the report, and browse/search products. A header-only file completes with zero records; an empty upload is rejected.

```sh
docker compose logs -f app
docker compose down
```

Named volumes `postgres-data` and `uploads` preserve database/input across stops and restarts. `docker compose down -v` deletes them. Uploaded files are outside public static content.

## Run with local Java

Start just PostgreSQL with `docker compose up -d db`, then export the database password matching `.env` and opt into seeded accounts:

```sh
export DB_PASSWORD='your-local-database-password'
export SPRING_PROFILES_ACTIVE=dev
./mvnw spring-boot:run
```

PowerShell uses `$env:DB_PASSWORD = 'your-local-database-password'`, `$env:SPRING_PROFILES_ACTIVE = 'dev'`, and `.mvnw.cmd spring-boot:run`. Compose reads `.env`; a local Spring Boot process does not load that file automatically. Default local JDBC settings are `jdbc:postgresql://localhost:5432/importflow` and user `importflow`.

## Build and test

```sh
./mvnw -B -ntp verify
python3 -m unittest discover -s scripts -p 'test_*.py'
```

Use `.mvnw.cmd` and `python` on Windows. `verify` runs JUnit 5 unit tests and integration tests against real PostgreSQL 17.6 via Testcontainers, and packages the executable JAR. Docker must be available; database tests fail instead of silently skipping. `./mvnw test` runs only unit tests.

A constrained host can explicitly set `TEST_DATABASE_URL=jdbc:postgresql://localhost:5432/importflow_test`, `TEST_DATABASE_USER`, and `TEST_DATABASE_PASSWORD` to use a dedicated existing PostgreSQL database. **Tests clear its data.** The database must be named `importflow_test`; do not point tests at application data.

[Verification evidence](docs/VERIFICATION.md) records actual environments and results, including the live browser workflow and a real 50,000-record forced-termination/restart proof. The GitHub workflow runs tests, builds/starts Compose, checks health and performs session/CSRF uploads over HTTP. [Crash recovery](docs/CRASH_RECOVERY.md) and [batch-size comparisons](docs/BENCHMARK.md) are reproducible procedures. No comparative benchmark numbers are invented.

## Product and CSV rules

Required headers: `sku,name,price,stock`. Additional uniquely named columns are allowed. Header names are case-sensitive and trimmed. Input must be strict UTF-8; an optional UTF-8 BOM is accepted. Apache Commons CSV handles quoted commas and quoted newlines. Logical record numbers start at 1 after the header; they are not physical line numbers.

- SKU/name are trimmed and nonempty, with maxima of 100/255 Unicode characters. NUL characters are rejected.
- Price is a nonnegative plain decimal with at most two fractional digits, up to 9999999999.99. Java uses `BigDecimal`; PostgreSQL uses `NUMERIC(12,2)`. Exponent notation is rejected.
- Stock is a nonnegative integer up to 2147483647. Price/stock source fields have a 32-character cap.
- Invalid values in a structurally valid record produce one validation-error row and processing continues. Missing/duplicate headers, inconsistent column counts, malformed quotes, invalid UTF-8 or unreadable files fail the job with a bounded reason.
- Reaching EOF means COMPLETED, including imports with rejected rows. Counts are displayed without an invented percentage.

Products belong to a user; `(user_id, sku)` is unique. Each valid record inserts or updates that owner's product. The **last valid** occurrence of a SKU in a file wins; a later invalid record does not erase a valid one. Concurrent imports touching one SKU use the last committed update. **Valid records processed are not distinct products created.**

## Architecture and reliability

Feature packages live under `src/main/java/dev/importflow`: `auth`, `products`, `imports`, and `shared`. Spring JDBC/JdbcClient executes SQL; Flyway owns the schema. There is no external broker or separate frontend build.

1. The authenticated upload streams to a generated private filename, forces file contents to storage and renames the finished input before inserting PENDING. A failed insert removes the file.
2. A fixed worker pool with synchronous handoff has no queued tasks. Workers claim PENDING rows in short `FOR UPDATE SKIP LOCKED` transactions, setting a new UUID token, database-time lease and attempt count.
3. CSV parsing occurs outside database transactions. Each bounded batch locks its job row, verifies RUNNING, token, owner, expected checkpoint and a live lease, then commits product upserts, validation errors, counters, checkpoint and lease extension together.
4. Renewals and terminal transitions acquire the same job lock. Lease decisions use PostgreSQL `clock_timestamp()` after any wait for that lock. Expired-job takeover also locks/skips rows. **A lease alone is not a fence; the current token and locked transaction prevent stale writes after takeover.**
5. Recovery reopens the immutable input and skips committed logical records. It renews the claim during long scans. A rolled-back batch leaves the previous checkpoint intact; unique `(job_id, record_number)` errors and per-user SKU upserts prevent duplicate committed records.

This is **at-least-once execution with idempotent committed effects**, with **batch-level atomicity**. Earlier batches remain committed after a later failure. It is not an all-or-nothing file transaction or a claim of general exactly-once execution.

```text
PENDING -> RUNNING -> COMPLETED
              |
              +----> FAILED -> PENDING  (explicit eligible retry)
              |
              +----> PENDING           (expired lease, attempts remain)
              +----> FAILED            (expired lease, attempts exhausted)
```

The default maximum is **three total claims**, including automatic recoveries and explicit retries. Retrying active, completed or exhausted jobs returns 409. An HTTP upload retry can create a **new job**; request-level idempotency keys are outside v1.

## API

All `/api/**` endpoints require a signed-in session. POSTs also require the CSRF token from a rendered form, supplied as `_csrf` or `X-CSRF-TOKEN`. Ownership checks return 404 for missing/foreign resources.

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/imports` | Multipart `file`; 202 with `id`, `statusUrl` and Location after safe storage/job creation |
| GET | `/api/imports?page=0&size=20` | Current owner's paginated import history |
| GET | `/api/imports/{id}` | Status, logical checkpoint, counters, attempts, timestamps, failure summary and retry eligibility |
| GET | `/api/imports/{id}/errors?page=0&size=20` | Paginated row validation errors |
| GET | `/api/imports/{id}/errors.csv` | UTF-8 downloadable rejection report |
| POST | `/api/imports/{id}/retry` | 202 from the last checkpoint, or 409 for an ineligible transition |
| GET | `/api/products?page=0&size=20&q=keyboard` | Owner-scoped case-insensitive SKU/name substring search |
| GET | `/actuator/health` | Public health; includes database availability |

Pages are zero-based, size is 1–100, and page is bounded to 0–1000000. JSON page responses contain `items`, `page`, `size` and `totalElements`. Concurrent writes can change totals between reads.

Errors use `timestamp`, `status`, `code`, and a bounded `message`, without stack traces. Typical statuses are 400 invalid input, 401 unauthenticated, 403 CSRF/access denial, 404 missing/foreign resource, 409 retry conflict, and 413 oversized upload. Security uses session login, not HTTP Basic or bearer tokens.

The standard-library helper handles session cookies, login and rotated CSRF tokens, and streams the multipart body:

```sh
export IMPORTFLOW_PASSWORD=alice-local-only
python3 scripts/import_client.py upload samples/invalid-values.csv --wait
python3 scripts/import_client.py status JOB_ID
python3 scripts/import_client.py retry FAILED_JOB_ID
```

From a Python shell at the repository root, direct API examples use the same small client:

```python
import os
from scripts.import_client import Session
api = Session("http://localhost:8080")
api.login("alice", os.environ["IMPORTFLOW_PASSWORD"])
print(api.get_json("/api/imports?page=0&size=10"))
print(api.get_json("/api/products?q=keyboard&page=0&size=10"))
# Use an actual job UUID returned by upload:
# api.get_json("/api/imports/JOB_ID/errors?page=0&size=10")
```

Reports stream in 500-error keyset chunks using a real CSV writer. Spreadsheet-sensitive cells are prefixed with an apostrophe. A report downloaded during processing reflects errors visible as each chunk is read; download after completion for a final report.

## Configuration and limits

| Setting | Default |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Local JDBC URL above, `importflow`, no application password default; Compose requires an explicit value |
| `IMPORT_STORAGE` | `./uploads` locally, fixed mounted `/data/uploads` in Compose |
| `IMPORT_MAX_UPLOAD` / `IMPORT_MAX_REQUEST` | Servlet limits: 100MB / 101MB |
| `IMPORT_MAX_UPLOAD_BYTES` | Streamed-storage cap: 104857600; keep both limit layers aligned |
| `IMPORT_BATCH_SIZE` | 500, allowed 1–5000 |
| `IMPORT_WORKERS` | 2, allowed 1–16 |
| `IMPORT_LEASE` | 30s, at least 2s and less than 1h |
| `IMPORT_MAX_ATTEMPTS` | 3 total claims |
| `IMPORT_POLL_DELAY_MS` | 1000 |
| `IMPORT_WORKER_ENABLED` | true; false allows API-only operation |
| `DB_POOL_SIZE` | 10; allow capacity for workers plus HTTP/recovery queries |

Transactions do not remain open while parsing an entire file. Memory holds one parser record plus one bounded batch of validated data/excerpts; a single raw CSV record can be as large as the configured upload cap.

## Known limitations

- Reopening/skipping costs O(committed records) on each recovery; no unsafe byte offsets are used.
- Multiple worker instances must share PostgreSQL **and the same persistent upload directory**. Browser sessions are process-local, so multi-instance HTTP traffic needs sticky sessions.
- Set the lease above the worst expected individual record parse time. A pause or slow parser can lose a claim; fencing prevents its writes and bounded recovery handles the job.
- Filesystem and database changes are not one transaction. A crash during upload or between completed storage and job insertion can leave an orphan `.part`/CSV. No automated orphan cleanup or retention policy is included. Remove unreferenced files only after checking the database and allowing active uploads to finish.
- File forcing and persistent volumes target application-process crashes. Storage loss, filesystem power-failure semantics and database/storage backups are separate concerns.
- Concurrent SKU updates use last committed update; progress counts records, not products. Earlier committed batches remain after failures.
- Substring search is deliberately simple and owner-scoped, without a separate search engine.

## Progress checklist

- [x] Foundation: Wrapper, migrations, health and Docker/Compose verified in CI.
- [x] Authentication, development-only hashing/seed, CSRF and owner isolation.
- [x] Product upserts, filtering and bounded pagination.
- [x] Streamed upload and durable job creation with cleanup.
- [x] CSV validation, bounded workers, atomic batches and checkpoints.
- [x] Fenced claims, leases, attempt limits and actual crash/restart recovery.
- [x] Monitoring, rejection reports and safe retry APIs.
- [x] Thymeleaf pages and live browser workflow.
- [x] Integration suite, sample files, generator and reproducible recovery/benchmark procedures.
- [x] Nine module issues/PRs published; Docker/Testcontainers and container-restart CI passed.

Next: review the nine dependent PRs in module order, beginning with [#10](https://github.com/saad-aboulhoda/impotflow/pull/10) and ending with [#18](https://github.com/saad-aboulhoda/impotflow/pull/18), then integrate into `main`.

[PROJECT_TRACKING.md](PROJECT_TRACKING.md) contains each module's completed/remaining checklist links, branch, PR and verification. Git author/committer dates use the user's requested historical planning window; implementation, test execution and GitHub creation dates remain documented as actual.

Version-specific references checked during implementation: [Spring Boot 3.5 requirements](https://docs.spring.io/spring-boot/3.5/system-requirements.html), [Commons CSV builder API](https://commons.apache.org/proper/commons-csv/apidocs/org/apache/commons/csv/CSVFormat.Builder.html), and [PostgreSQL SELECT/locking](https://www.postgresql.org/docs/17/sql-select.html).
