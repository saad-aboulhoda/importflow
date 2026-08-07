# Module 2 — Authentication and ownership

## Problem and intended outcome

Deliver authentication and ownership as a runnable, verified part of ImportFlow, a small backend portfolio project with reliable asynchronous CSV imports.

## User stories

- [x] As a user, I can sign in and sign out.
- [x] As a user, my password is stored using secure password hashing.
- [x] As a user, I can access only my own products, imports, and reports.
- [ ] As a developer, I can use development-only seeded accounts for local testing.

## Technical implementation tasks

- [x] Implement session authentication, BCrypt passwords and database-backed UserDetailsService.
- [x] Keep CSRF enabled, return JSON 401/403 for API calls, and use a custom login page.
- [ ] Seed alice/bob only under the explicit dev profile, without resetting existing passwords.
- [x] Resolve the current user from a trusted principal; filter all resources by owner as later modules add them.

## Observable acceptance criteria

- [x] Correct credentials establish a session; logout requires CSRF.
- [x] Default profile creates no demo users.
- [x] Unauthenticated APIs return 401 and missing CSRF returns 403; foreign resources return 404.

## Required tests

- [x] Login success/failure, password hashing, CSRF and isolated owner queries; extend import/report checks with modules 4/7.

## Dependencies

#1 (https://github.com/saad-aboulhoda/impotflow/issues/1)

## Proposed branch

`feat/2-auth`

## Suggested commit boundaries and planned period

**July 17–19, 2026** (historical planning metadata).

- July 17–18: security and development accounts
- July 19: authentication and CSRF tests

Allow the indicated debugging/integration buffers; a daily commit is not required. GitHub issue/PR creation dates remain actual. Git timestamps use this window only at the user’s explicit request, documented in PROJECT_TRACKING.md.
