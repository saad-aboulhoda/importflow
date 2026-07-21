# Module 3 — Product management

## Problem and intended outcome

Deliver product management as a runnable, verified part of ImportFlow, a small backend portfolio project with reliable asynchronous CSV imports.

## User stories

- [x] As a user, I can browse my imported products.
- [x] As a user, I can search products by SKU or name.
- [x] As a user, I can navigate paginated product results.
- [x] As a user, importing an existing SKU updates my product according to the defined rules.

## Technical implementation tasks

- [x] Implement JdbcClient owner-scoped queries and bounded pages with optional SKU/name search.
- [x] Use NUMERIC(12,2), BigDecimal, nonnegative INTEGER stock, 100-character SKU and 255-character name.
- [x] Implement INSERT ON CONFLICT (user_id, sku) DO UPDATE for worker use; preserve created_at.

## Observable acceptance criteria

- [x] Product API excludes other owners and exposes stable ordered pages.
- [x] Repeated SKUs update an existing owner product; another user can have the same SKU.
- [x] Valid-record counters are documented separately from distinct product counts.

## Required tests

- [x] PostgreSQL upsert, ownership, search and pagination/size validation tests.

## Dependencies

#1 (https://github.com/saad-aboulhoda/impotflow/issues/1), #2 (https://github.com/saad-aboulhoda/impotflow/issues/2)

## Proposed branch

`feat/3-products`

## Suggested commit boundaries and planned period

**July 20–21, 2026** (historical planning metadata).

- July 20: product queries and upserts
- July 21: API tests and integration buffer

Allow the indicated debugging/integration buffers; a daily commit is not required. GitHub issue/PR creation dates remain actual. Git timestamps use this window only at the user’s explicit request, documented in PROJECT_TRACKING.md.
