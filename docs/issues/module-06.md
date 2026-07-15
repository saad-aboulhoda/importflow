# Module 6 — Reliable execution and crash recovery

## Problem and intended outcome

Deliver reliable execution and crash recovery as a runnable, verified part of ImportFlow, a small backend portfolio project with reliable asynchronous CSV imports.

## User stories

- [ ] As a user, my interrupted import can resume after a restart.
- [ ] As a user, retries do not create duplicate products or validation errors.
- [ ] As an operator, multiple workers can safely claim different jobs.
- [ ] As an operator, an expired worker cannot commit after another worker takes over.
- [ ] As an operator, batch writes and checkpoints commit atomically.

## Technical implementation tasks

- [ ] Claim PENDING jobs with FOR UPDATE SKIP LOCKED in short transactions and generate a fresh claim token.
- [ ] Lock job row and verify token, RUNNING state and database-time lease before batch writes/renewals/completion.
- [ ] Requeue expired claims within a configurable three-attempt total; fail exhausted jobs.
- [ ] Rescan and skip logical committed records; heartbeat during long rescans without holding a parsing transaction.
- [ ] Guarantee at-least-once execution with idempotent committed effects; preserve earlier batches on later failure.

## Observable acceptance criteria

- [ ] Two workers cannot acquire the same current claim.
- [ ] Stale, expired and wrong-checkpoint commits are rejected before product/error writes.
- [ ] Rolled back batches leave the previous checkpoint and counters intact.
- [ ] Expired jobs recover or become FAILED at the attempt limit without infinite retries.

## Required tests

- [ ] Competing claims with deterministic synchronization, lease expiry/takeover, stale claim, rollback, checkpoint replay and retry uniqueness tests.

## Dependencies

#5 (https://github.com/saad-aboulhoda/impotflow/issues/5)

## Proposed branch

`feat/6-recovery`

## Suggested commit boundaries and planned period

**July 29–August 4, 2026** (historical planning metadata).

- July 29–30: claims and fenced commits
- July 31: leases and rescan heartbeat
- August 1–2: recovery/rollback tests
- August 3–4: concurrent integration debugging

Allow the indicated debugging/integration buffers; a daily commit is not required. GitHub issue/PR creation dates remain actual. Git timestamps use this window only at the user’s explicit request, documented in PROJECT_TRACKING.md.
