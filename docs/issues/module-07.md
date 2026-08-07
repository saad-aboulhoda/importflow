# Module 7 — Monitoring, reports, and retries

## Problem and intended outcome

Deliver monitoring, reports, and retries as a runnable, verified part of ImportFlow, a small backend portfolio project with reliable asynchronous CSV imports.

## User stories

- [x] As a user, I can view my import history and individual import details.
- [x] As a user, I can inspect validation errors.
- [x] As a user, I can download a CSV error report.
- [x] As a user, I can retry an eligible failed import.
- [x] As a user, I receive a clear explanation when retrying is not allowed.

## Technical implementation tasks

- [x] Implement owner-scoped paginated import history, details and error APIs with bounded pages.
- [x] Stream CSV reports in keyset chunks, use a real CSV writer and escape spreadsheet formulas.
- [x] Allow explicit FAILED to PENDING retry only below total-attempt limit; return 409 for invalid transitions.
- [x] Provide consistent bounded JSON errors without stack traces or storage paths.

## Observable acceptance criteria

- [x] All specified import/error/retry endpoints are usable and owner-filtered.
- [x] Reports contain logical record numbers, SKU excerpts and validation messages.
- [x] Details show counts, attempts, timestamps and bounded failure summaries, never invented percentages.

## Required tests

- [x] Pagination, report escaping, cross-user report/retry/error access and invalid retry transitions.

## Dependencies

#4 (https://github.com/saad-aboulhoda/impotflow/issues/4), #6 (https://github.com/saad-aboulhoda/impotflow/issues/6)

## Proposed branch

`feat/7-reports`

## Suggested commit boundaries and planned period

**August 5–7, 2026** (historical planning metadata).

- August 5: monitoring APIs
- August 6: reports and retry
- August 7: security/transition tests

Allow the indicated debugging/integration buffers; a daily commit is not required. GitHub issue/PR creation dates remain actual. Git timestamps use this window only at the user’s explicit request, documented in PROJECT_TRACKING.md.
