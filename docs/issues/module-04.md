# Module 4 — CSV uploads and import creation

## Problem and intended outcome

Deliver csv uploads and import creation as a runnable, verified part of ImportFlow, a small backend portfolio project with reliable asynchronous CSV imports.

## User stories

- [x] As a user, I can upload a product CSV file.
- [x] As a user, I receive a job ID and status URL after a successful upload.
- [ ] As a user, I receive clear feedback for an oversized or invalid upload.
- [ ] As an operator, uploaded files persist across application restarts.

## Technical implementation tasks

- [x] Stream to a generated internal filename outside static content; enforce configured 100 MB cap.
- [x] Finish and flush immutable storage before inserting a PENDING job; delete file on insert failure.
- [x] Return 202 with ID, status URL and Location; reject empty files and document orphan-file window.
- [x] Do not expose storage keys or absolute paths; HTTP upload retries may create new jobs.

## Observable acceptance criteria

- [x] Upload uses bounded memory and returns 202 only after file storage and database insertion.
- [ ] Over-limit upload returns 413; empty upload returns 400.
- [x] Missing job/foreign job returns 404 and uploaded files persist on the named volume.

## Required tests

- [x] Multipart API, storage size/empty/traversal handling, failed insert cleanup and ownership tests.

## Dependencies

#1 (https://github.com/saad-aboulhoda/impotflow/issues/1), #2 (https://github.com/saad-aboulhoda/impotflow/issues/2)

## Proposed branch

`feat/4-csv-upload`

## Suggested commit boundaries and planned period

**July 22–24, 2026** (historical planning metadata).

- July 22: immutable storage
- July 23: job creation API and tests
- July 24: failure cleanup and debugging

Allow the indicated debugging/integration buffers; a daily commit is not required. GitHub issue/PR creation dates remain actual. Git timestamps use this window only at the user’s explicit request, documented in PROJECT_TRACKING.md.
