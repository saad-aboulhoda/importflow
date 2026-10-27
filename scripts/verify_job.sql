-- Run on the ImportFlow database with: psql -v job_id=UUID -f scripts/verify_job.sql
-- Read-only verification. SYN-* counts assume a fresh synthetic dataset for this owner.
\set ON_ERROR_STOP on
SELECT id, status, last_record, processed_count, valid_count, invalid_count, attempt_count,
       processed_count = valid_count + invalid_count AS counters_consistent,
       last_record = processed_count AS checkpoint_consistent
FROM import_jobs WHERE id = :'job_id'::uuid;

SELECT count(*) AS errors, count(DISTINCT record_number) AS distinct_error_records
FROM import_errors WHERE job_id = :'job_id'::uuid;

SELECT count(*) AS synthetic_products
FROM products
WHERE user_id = (SELECT user_id FROM import_jobs WHERE id = :'job_id'::uuid)
  AND sku LIKE 'SYN-%';

SELECT record_number, count(*) AS copies
FROM import_errors WHERE job_id = :'job_id'::uuid
GROUP BY record_number HAVING count(*) > 1;
