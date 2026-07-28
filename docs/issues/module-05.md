# Module 5 — Background CSV processing

## Problem and intended outcome

Deliver background csv processing as a runnable, verified part of ImportFlow, a small backend portfolio project with reliable asynchronous CSV imports.

## User stories

- [x] As a user, my import runs in the background.
- [x] As a user, valid records are imported while invalid values are recorded.
- [x] As a user, I can see processed, valid, and invalid record counts.
- [x] As an operator, large files are processed in bounded batches without loading the entire file into memory.

## Technical implementation tasks

- [x] Parse strict UTF-8/BOM with Apache Commons CSV, quoted commas/newlines and required unique headers.
- [x] Validate nonempty trimmed fields, lengths, decimal price precision/range and INTEGER stock range.
- [x] Commit product writes, unique job/record errors, counters and logical checkpoints in one batch transaction.
- [x] Use configurable 500-record batches and a bounded worker pool; no transaction while scanning/parsing a file.

## Observable acceptance criteria

- [x] Invalid values reject one logical record and processing continues; missing headers/malformed CSV fail clearly.
- [x] End of input produces COMPLETED including files with rejected rows and a final partial batch.
- [x] Last valid duplicate SKU wins; counters describe records rather than distinct products.

## Required tests

- [x] Valid/invalid CSV, header/malformed structure, BOM, quoted commas/newlines, duplicate SKU, final partial batch and rollback tests.

## Dependencies

#3 (https://github.com/saad-aboulhoda/impotflow/issues/3), #4 (https://github.com/saad-aboulhoda/impotflow/issues/4)

## Proposed branch

`feat/5-csv-worker`

## Suggested commit boundaries and planned period

**July 25–28, 2026** (historical planning metadata).

- July 25–26: parser and validation
- July 27: atomic batch persistence
- July 28: worker integration and debugging

Allow the indicated debugging/integration buffers; a daily commit is not required. GitHub issue/PR creation dates remain actual. Git timestamps use this window only at the user’s explicit request, documented in PROJECT_TRACKING.md.
