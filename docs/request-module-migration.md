# Request Module Migration Scope and Compatibility

## Scope (Current Iteration)

- Migrate admin-side custom request management from legacy `fe-admin` to platform.
- Include minimum closed-loop APIs and UI:
  - list
  - add
  - edit
  - logical delete
  - change status
- Keep legacy business semantics for:
  - `status`: `pending/processing/completed/rejected`
  - `del_flag`: `0` active, `2` deleted
  - `req_type`, `req_desc`

## Out of Scope (Non-goals)

- No merchant-side ticket portal in this iteration.
- No workflow engine, assignment flow, SLA timer, comments, or notifications.
- No migration of legacy dynamic router model (`/getRouters`) into platform.
- No changes to existing finance modules:
  - bill list
  - points ledger
  - order data
  - withdrawal review

## Compatibility Constraints

- Follow platform permission naming:
  - `admin:request:list`
  - `admin:request:add`
  - `admin:request:edit`
  - `admin:request:remove`
  - `admin:request:status`
- Do not import legacy permission keys into platform.
- Do not delete or replace existing menus; request module is additive only.
- Database migration must be idempotent and additive only.

## Data Model Baseline

- Main table: `sys_custom_requirement`
- Key columns:
  - `req_id`, `merchant_id`, `req_type`, `req_desc`, `status`, `del_flag`
  - `create_time`, `update_time`, `remark`
- Recommended indexes:
  - `(merchant_id, status)`
  - `create_time`
  - `del_flag`
