# Project tracking

Proposed historical plan: **July 15–August 14, 2026**. Implementation and verification were performed during the actual session, beginning October 27, 2026. At the user’s explicit request, Git author and committer timestamps use the proposed historical window; these dates do not claim when tests or development actually occurred. GitHub issues and PRs retain their actual creation dates.

| Module | Issue | Branch | Status | PR | Verification |
|---|---|---|---|---|---|
| 1 — Project foundation | [#1](https://github.com/saad-aboulhoda/impotflow/issues/1) | `feat/1-foundation` | Implemented; container check pending | [PR](https://github.com/saad-aboulhoda/impotflow/pull/10) | 2 PostgreSQL ITs passed; Docker pending |
| 2 — Authentication and ownership | [#2](https://github.com/saad-aboulhoda/impotflow/issues/2) | `feat/2-auth` | Session auth verified | [PR](https://github.com/saad-aboulhoda/impotflow/pull/11) | 5 ITs passed; ownership checks follow |
| 3 — Product management | [#3](https://github.com/saad-aboulhoda/impotflow/issues/3) | `feat/3-products` | Verified | [PR](https://github.com/saad-aboulhoda/impotflow/pull/12) | 7 PostgreSQL ITs passed |
| 4 — CSV uploads and import creation | [#4](https://github.com/saad-aboulhoda/impotflow/issues/4) | `feat/4-csv-upload` | Verified locally | [PR](https://github.com/saad-aboulhoda/impotflow/pull/13) | 10 PostgreSQL ITs passed; volume restart pending |
| 5 — Background CSV processing | [#5](https://github.com/saad-aboulhoda/impotflow/issues/5) | `feat/5-csv-worker` | Verified | [PR](https://github.com/saad-aboulhoda/impotflow/pull/14) | 14 unit + 16 PostgreSQL ITs passed across milestone runs |
| 6 — Reliable execution and crash recovery | [#6](https://github.com/saad-aboulhoda/impotflow/issues/6) | `feat/6-recovery` | Verified | [PR](https://github.com/saad-aboulhoda/impotflow/pull/15) | 14 unit + 23 PostgreSQL ITs passed |
| 7 — Monitoring, reports, and retries | [#7](https://github.com/saad-aboulhoda/impotflow/issues/7) | `feat/7-reports` | Verified | [PR](https://github.com/saad-aboulhoda/impotflow/pull/16) | 14 unit + 27 PostgreSQL ITs passed |
| 8 — Web interface | [#8](https://github.com/saad-aboulhoda/impotflow/issues/8) | `feat/8-web-ui` | Verified | [PR](https://github.com/saad-aboulhoda/impotflow/pull/17) | Web ITs and live Edge workflow passed |
| 9 — Verification and delivery | [#9](https://github.com/saad-aboulhoda/impotflow/issues/9) | `feat/9-delivery` | Planned | — | Pending |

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
