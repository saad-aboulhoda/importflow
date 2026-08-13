# Reproduce a real crash and restart

This demonstrates application-process crash recovery. PostgreSQL and the upload volume stay running and keep their data. It is not a disk-loss or power-failure experiment.

## Prerequisites

Start the application using the README. Use the development user `bob` with no existing `SYN-*` products. The generated file uses unique synthetic SKUs, a UTF-8 BOM, quoted commas/newlines and one invalid price every 100 logical records. Python 3 is only needed for these helper scripts.

```sh
python3 scripts/generate_csv.py .local/crash.csv --rows 500000 --invalid-every 100 --bom
export IMPORTFLOW_PASSWORD=bob-local-only
python3 scripts/import_client.py --user bob upload .local/crash.csv
```

In PowerShell, use `python` and `$env:IMPORTFLOW_PASSWORD = 'bob-local-only'`. Create no separate frontend or Python application environment: the generator and HTTP client use the standard library.

Copy the returned job UUID into `JOB_ID` (`$jobId` in PowerShell). The upload returns only after persistent storage and job creation. Starting the client again signs in with a fresh session, including after a server restart.

## Interrupt committed work

```sh
python3 scripts/import_client.py --user bob wait-progress JOB_ID --records 1000
docker compose kill -s SIGKILL app
```

Run the kill immediately after a nonzero committed checkpoint is reported while RUNNING. The file must be large enough for the job to still be running when killed; the helper rejects an already finished job. If the dataset finishes too quickly, increase the row count while keeping the generated file below 100 MB, or choose a smaller batch size. No artificial worker delays are needed.

Inspect the surviving database while the application is stopped:

```sh
docker compose exec -T db psql -U importflow -d importflow -v job_id=JOB_ID < scripts/verify_job.sql
```

PowerShell equivalent:

```powershell
Get-Content scripts/verify_job.sql -Raw | docker compose exec -T db psql -U importflow -d importflow -v "job_id=$jobId"
```

Expect RUNNING with a nonzero checkpoint smaller than 500,000. Counters must add up, and the database can show a slightly later checkpoint than the last HTTP response: another batch may have committed before the kill. Uncommitted work is rolled back by PostgreSQL when the terminated connection closes.

## Resume the same job

```sh
docker compose up -d --wait app
python3 scripts/import_client.py --user bob wait JOB_ID --timeout 900
docker compose exec -T db psql -U importflow -d importflow -v job_id=JOB_ID < scripts/verify_job.sql
```

Keep the database and upload volumes. Do not upload the file again: another HTTP upload creates another job. The existing RUNNING job becomes claimable when its database lease expires (30 seconds by default). No explicit retry is required for this interrupted claim.

For this unique-SKU 500,000-record dataset on a fresh synthetic owner, expect:

- COMPLETED, 500,000 processed, 495,000 valid, 5,000 invalid, last committed logical record 500,000.
- Attempt count 2 after one takeover.
- 495,000 synthetic products and 5,000 error rows with 5,000 distinct record numbers.
- No duplicate rows from the final duplicate-error query.

A COMPLETED job can have rejected records; the UI shows those counts prominently. If a job fails after earlier batches committed, an eligible explicit retry resumes from that checkpoint too. A structurally broken immutable file still fails when parsing reaches the same broken position again.

## Actual verification evidence

On **October 27, 2026**, a 50,000-record, 2,482,229-byte version of this dataset was run against the packaged JAR on Windows with Temurin Java 21.0.12.1, PostgreSQL 16.14, one worker, batches of 500 and a 5-second lease. The application was forcibly terminated with `taskkill /F` after observing committed progress; the same database and upload directory were retained.

After termination, the database showed RUNNING at record 1,000: 990 valid, 10 invalid, 990 products and 10 distinct error records. After restarting, the **same job** completed on attempt 2 with 50,000 processed, 49,500 valid, 500 invalid, 49,500 products and 500 distinct error records. Both quoted newlines and a BOM were present in the input.

The recorded JSON is in [evidence/crash-recovery.json](evidence/crash-recovery.json). This is correctness evidence, not a batch-size benchmark. Docker execution was not available on that Windows host; the Compose procedure above uses the equivalent container process termination and persistent-volume behavior.
