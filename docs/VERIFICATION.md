# Verification evidence

All dates in this document are actual verification dates. The historical Git dates requested for the project plan do not imply that these checks occurred in July/August.

## Local checks — October 27, 2026

Environment: Windows x64, Eclipse Temurin Java 21.0.12.1, Maven Wrapper 3.3.4 downloading Maven 3.9.11, PostgreSQL 16.14 in a dedicated local cluster. Docker was not installed on the implementation host. Integration tests used the explicit `TEST_DATABASE_URL` escape hatch; there is no H2 substitute and no silently skipped database suite.

- `mvnw.cmd -B -ntp verify`: **passed**, 14 unit tests and 34 PostgreSQL integration tests, zero failures/errors/skips. The packaged executable JAR was also built.
- `python -m unittest discover -s scripts -p 'test_*.py'`: **passed**, two deterministic synthetic-generator tests.
- Packaged application `/actuator/health`: **UP** against the persistent application database.
- Actual Edge browser flow: **passed** login, CSRF multipart upload, automatic polling to COMPLETED, 3/2/1 processed/valid/rejected counters, CSV report download, product search, retry exhaustion at three attempts, cross-user denial, and logout. Template rendering tests also check escaped user-controlled content.
- Actual forced application termination/restart: **passed** the [50,000-record crash recovery demonstration](CRASH_RECOVERY.md#actual-verification-evidence), with counters/products/error uniqueness verified directly in PostgreSQL.

Expected failure fixtures were exercised: invalid UTF-8, missing/duplicate headers, malformed quotes/column counts and missing files. These produce FAILED jobs with bounded explanations; their presence in logs does not indicate a failed test suite.

## Automated coverage

`FoundationIT` checks Flyway, PostgreSQL constraints and public database-backed health. `AuthIT` checks session/password behavior, CSRF, default-profile isolation and seed idempotency. `ProductsIT` checks upsert identity, per-user SKUs, ownership, search and bounded pages. `UploadsIT` checks storage ordering/content, cleanup, 413/empty uploads, ownership, CSRF and separate jobs for repeated HTTP uploads.

`CsvImportIT` checks quoted commas/newlines, UTF-8 BOM, strict decoding, valid/invalid rows, malformed structure, header-only files, missing input, duplicate SKUs within/across batches, final partial batches, earlier committed progress and full rollback of a failed batch. `RowValidatorTest` covers text/numeric boundaries, precision, trimming and NUL rejection.

`RecoveryIT` uses synchronized workers and direct database lease state changes: competing claims, SKIP LOCKED, locked in-flight rows, renewal with database time, recovery from committed records, replay rejection, stale/expired writes/renewals/terminal transitions and attempt exhaustion. No arbitrary sleeps are used in integration tests.

`ReportsAndRetriesIT` checks explicit retry checkpoint preservation, invalid transitions, owner denial, CSRF, report quoting/formula neutralization, error pagination and a 1,001-error report spanning three keyset chunks. `WebIT` renders the real Thymeleaf pages and verifies ownership, CSRF and HTML escaping.

## GitHub CI

The [first actual CI run](https://github.com/saad-aboulhoda/impotflow/actions/runs/40509058235) **passed on October 27, 2026**, at commit `72703f1`. It ran Maven verification against **PostgreSQL 17.6 through Testcontainers**, generator tests, Compose validation, a Docker build/start/health check, and session/CSRF uploads through the packaged container. Test reports were uploaded as CI artifacts.

The [expanded PR CI run](https://github.com/saad-aboulhoda/impotflow/actions/runs/40510324721) **passed on October 27, 2026**, at commit `51b2ab3`. In addition to the 14 unit tests, 34 PostgreSQL integration tests and two generator tests, it passed HTTP assertions for committed counters, product upserts, rejection report contents and ownership. It restarted the app container, rechecked persisted jobs/products/reports, and retried a failed job from its original stored input, receiving the original header-validation failure on attempt 2. This verifies that both database state and readable uploaded input survive the container restart.

## Benchmarks

No comparative batch-size measurements have been recorded. [BENCHMARK.md](BENCHMARK.md) provides the fixed dataset, controlled cleanup, batch settings, repetitions and metrics to record.
