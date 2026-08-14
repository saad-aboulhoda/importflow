# Project tracking

Proposed historical plan: **July 15–August 14, 2026**. Implementation and verification were performed during the actual session, beginning October 27, 2026. At the user’s explicit request, Git author and committer timestamps use the proposed historical window; these dates do not claim when tests or development actually occurred. GitHub issues and PRs retain their actual creation dates.

| Module | Issue | Branch | Status | PR | Verification |
|---|---|---|---|---|---|
| 1 — Project foundation | [#1](https://github.com/saad-aboulhoda/impotflow/issues/1) | `feat/1-foundation` | Implemented and verified; PR open | [PR](https://github.com/saad-aboulhoda/impotflow/pull/10) | Flyway/health tests; Testcontainers PG17.6 and Compose build/start passed in CI |
| 2 — Authentication and ownership | [#2](https://github.com/saad-aboulhoda/impotflow/issues/2) | `feat/2-auth` | Implemented and verified; PR open | [PR](https://github.com/saad-aboulhoda/impotflow/pull/11) | BCrypt/session/CSRF/seed-idempotency and owner-denial tests; live Alice/Bob logins |
| 3 — Product management | [#3](https://github.com/saad-aboulhoda/impotflow/issues/3) | `feat/3-products` | Implemented and verified; PR open | [PR](https://github.com/saad-aboulhoda/impotflow/pull/12) | Owner-scoped upsert/search/page tests and packaged HTTP assertions passed |
| 4 — CSV uploads and import creation | [#4](https://github.com/saad-aboulhoda/impotflow/issues/4) | `feat/4-csv-upload` | Implemented and verified; PR open | [PR](https://github.com/saad-aboulhoda/impotflow/pull/13) | Upload/413/cleanup/ownership tests and persisted input re-read after container restart passed |
| 5 — Background CSV processing | [#5](https://github.com/saad-aboulhoda/impotflow/issues/5) | `feat/5-csv-worker` | Implemented and verified; PR open | [PR](https://github.com/saad-aboulhoda/impotflow/pull/14) | 14 validation unit tests, 8 CSV ITs and packaged background HTTP imports passed |
| 6 — Reliable execution and crash recovery | [#6](https://github.com/saad-aboulhoda/impotflow/issues/6) | `feat/6-recovery` | Implemented and verified; PR open | [PR](https://github.com/saad-aboulhoda/impotflow/pull/15) | 7 deterministic recovery ITs; actual 50,000-record crash proof passed |
| 7 — Monitoring, reports, and retries | [#7](https://github.com/saad-aboulhoda/impotflow/issues/7) | `feat/7-reports` | Implemented and verified; PR open | [PR](https://github.com/saad-aboulhoda/impotflow/pull/16) | 5 report/retry ITs, 1,001-error export and packaged report checks passed |
| 8 — Web interface | [#8](https://github.com/saad-aboulhoda/impotflow/issues/8) | `feat/8-web-ui` | Implemented and verified; PR open | [PR](https://github.com/saad-aboulhoda/impotflow/pull/17) | 2 Thymeleaf ITs and live Edge workflow passed |
| 9 — Verification and delivery | [#9](https://github.com/saad-aboulhoda/impotflow/issues/9) | `feat/9-delivery` | Implemented and verified; PR open | [PR](https://github.com/saad-aboulhoda/impotflow/pull/18) | 14 unit + 34 PostgreSQL ITs + 2 generator tests; expanded Docker/restart CI passed |

The individual issue descriptions in `docs/issues/` contain separate user-story and technical checklists, dependencies, observable acceptance criteria, tests and proposed commit-sized tasks.

## Planned development periods

- July 15–21: foundation, authentication and products.
- July 22–28: uploads, CSV parsing and bounded background batches.
- July 29–August 4: transactions, concurrency, leases and recovery; August 3–4 reserved for integration debugging.
- August 5–11: monitoring, reports, retries and the web interface; August 11 is an integration buffer.
- August 12–14: full verification, CI, reproducible crash/benchmark procedures and documentation.

## Working agreement

Each module branch is based on the previous verified module branch. Pull requests form a dependency stack so implementation can continue without merging unreviewed work. `main` remains the stable integration branch. No force pushes or rewritten commits.

Completed and remaining work is tracked with verified checkboxes in each issue. Items requiring unavailable tools (for example Docker on this host) remain unchecked even when their configuration is implemented.

## Completed and remaining work

All nine modules are implemented, with their user-story, technical, acceptance and test checklists checked only after verification. The full suite passes 14 Java unit tests, 34 real PostgreSQL integration tests and two Python generator tests. The live browser flow and actual 50,000-record forced-termination/restart experiment passed. [Expanded GitHub CI](https://github.com/saad-aboulhoda/impotflow/actions/runs/40510324721) passed Docker build/start/health, PostgreSQL 17.6 Testcontainers, HTTP ownership/report/counter checks and application-container restart with persisted input re-read.

Remaining integration work: review and merge PRs #10 → #18 in module order. Each PR targets its preceding module branch; retarget the next PR to main as its dependency is integrated. The complete runnable implementation is on `feat/9-delivery`; `main` has not been merged without review.

Comparative batch-size benchmarks have not been run. The delivered generator and benchmark procedure are repeatable; no throughput results are claimed. See `docs/VERIFICATION.md` for actual environments/results and `docs/evidence/crash-recovery.json` for the recovery record.
