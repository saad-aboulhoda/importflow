# Repeatable batch-size comparison

No batch-size comparison results have been measured or claimed yet. The crash experiment is correctness evidence and must not be presented as a throughput benchmark.

## Dataset and controls

Generate the input once and use the same file for every run:

```sh
python3 scripts/generate_csv.py .local/benchmark.csv --rows 100000 --invalid-every 100 --bom
```

This yields 100,000 logical records: 99,000 valid and 1,000 invalid. It deliberately includes quoted commas/newlines. Keep worker count at **1**, use a dedicated test instance with no competing imports, and keep Java version, heap settings, PostgreSQL configuration, CPU, RAM and storage unchanged. Use an identical database state for each run: inserts into an empty synthetic product set and updates to an existing set are different workloads.

Before **each** run, clear only the generated benchmark owner's `SYN-*` products on the dedicated benchmark database. This deliberately deletes generated data; use a separate test instance, with no valuable products. For example, while the application is idle:

```sh
docker compose exec -T db psql -U importflow -d importflow -c "DELETE FROM products WHERE user_id=(SELECT id FROM users WHERE username='alice') AND sku LIKE 'SYN-%';"
```

Keep the generated dataset unchanged. Do not run this cleanup on a database containing synthetic products you want to preserve. Retaining earlier jobs/reports keeps evidence available; their files remain on the upload volume.

## Run each batch size

Test 100, 500 and 1,000 records per batch. For each value, export it before recreating the application container (or change `.env`), then wait for health:

```sh
export IMPORT_WORKERS=1
export IMPORT_BATCH_SIZE=100
docker compose up -d --force-recreate --wait app
export IMPORTFLOW_PASSWORD=alice-local-only
python3 scripts/import_client.py upload .local/benchmark.csv --wait --timeout 900
```

PowerShell uses `$env:IMPORT_WORKERS = '1'`, `$env:IMPORT_BATCH_SIZE = '100'`, and `$env:IMPORTFLOW_PASSWORD = 'alice-local-only'`. Replace 100 with the next batch size and repeat the same cleanup/start/import steps. Existing environment variables override `.env`, so check `docker compose config` for the selected values.

Do one warm-up and three recorded runs per batch size. Clean the same synthetic products before the warm-up and each recorded run. Discard only the warm-up. The client prints the job ID, final counters, `clientElapsedSeconds` and `serverProcessingSeconds` calculated from the job's actual database timestamps. Client time includes upload, queue wait and polling latency (up to about 250 ms per observation); server time spans first worker start to completion. Use uninterrupted first-attempt jobs so recovery downtime is not mixed into timing.

For every run verify COMPLETED, attempt count 1, 100,000 processed, 99,000 valid, 1,000 invalid, 99,000 synthetic products and 1,000 distinct error record numbers using `scripts/verify_job.sql`. Calculate processed records/second as `100000 / serverProcessingSeconds`; report median and range for the three recorded runs.

Record the commit SHA, actual run date, OS/architecture, Java and PostgreSQL versions, Docker resource limits, CPU, RAM, storage type, file bytes, worker count, batch size, and empty-product vs update workload with each result. Use `docker stats --no-stream` as a coarse memory/CPU sample if useful; it is not peak-memory instrumentation. Do not compare results across different environments as if batch size were the only variable.

Larger batches reduce transaction overhead but keep locks longer and increase the maximum amount of work replayed after a crash. The default of 500 is an initial engineering choice, not a measured optimum.
