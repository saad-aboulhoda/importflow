# Module 8 — Web interface

## Problem and intended outcome

Deliver web interface as a runnable, verified part of ImportFlow, a small backend portfolio project with reliable asynchronous CSV imports.

## User stories

- [x] As a user, I can upload files through a simple web page.
- [x] As a user, I can monitor import progress without manually refreshing.
- [x] As a user, I can browse products and download error reports.
- [x] As a user, I can retry eligible failed imports from their details page.

## Technical implementation tasks

- [x] Use Thymeleaf and simple responsive CSS, with no separate frontend build.
- [x] Build login, history/upload, import details, rejected rows and searchable product pages.
- [x] Include CSRF in upload/retry/logout; poll only active jobs and stop on terminal state.
- [x] Display rejection counts prominently and show processed counts without estimated percentages.

## Observable acceptance criteria

- [x] A signed-in user can upload, observe completion, browse products and download errors.
- [x] Retry appears only when eligible; API conflicts still enforce server-side transitions.
- [x] Browser routes respect ownership and escape uploaded/user-generated text.

## Required tests

- [x] MockMvc template rendering, CSRF upload/retry, owner checks and browser smoke flow.

## Dependencies

#2 (https://github.com/saad-aboulhoda/impotflow/issues/2), #3 (https://github.com/saad-aboulhoda/impotflow/issues/3), #7 (https://github.com/saad-aboulhoda/impotflow/issues/7)

## Proposed branch

`feat/8-web-ui`

## Suggested commit boundaries and planned period

**August 8–11, 2026** (historical planning metadata).

- August 8–9: pages and forms
- August 10: polling and feedback
- August 11: usability, security and integration buffer

Allow the indicated debugging/integration buffers; a daily commit is not required. GitHub issue/PR creation dates remain actual. Git timestamps use this window only at the user’s explicit request, documented in PROJECT_TRACKING.md.
