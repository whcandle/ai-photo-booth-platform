# Legacy Finance Data Migration Runbook

## Scope

This runbook covers one-way migration from legacy finance tables into platform tables:

- `sys_order` -> `orders`
- `sys_withdrawal_request` -> `withdraw_requests`
- `sys_merchant_point_log` -> `points_ledger`

Implemented by Flyway migration:
- `V26__migrate_legacy_finance_data.sql`

## Mapping Dictionary

### Orders

- `sys_order.status = 0` -> `orders.status_code = '0'` (`PENDING`)
- `sys_order.status = 1` -> `orders.status_code = '1'` (`PAID`)
- `sys_order.status = 4` -> `orders.status_code = '4'` (`CLOSED`)
- Unknown -> fallback `'0'`, issue logged

### Withdraw Requests

- `sys_withdrawal_request.status = 0` -> `withdraw_requests.status_code = '0'` (`PENDING`)
- `sys_withdrawal_request.status = 1` -> `withdraw_requests.status_code = '1'` (`APPROVED`)
- `sys_withdrawal_request.status = 2` -> `withdraw_requests.status_code = '2'` (`REJECTED`)
- Unknown -> fallback `'0'`, issue logged

### Points Ledger

- `change_type = recharge` -> `CREDIT_PURCHASE`
- `change_type = refund` -> `CREDIT_GRANT`
- `change_type = consume` and `action like %video%` -> `CONSUME_VIDEO`
- `change_type = consume` and other action -> `CONSUME_IMAGE`
- Unknown -> `ADJUST`, issue logged

## Re-runnable Guarantees

- Orders/withdraws use unique business keys:
  - `orders.order_no`
  - `withdraw_requests.request_no`
- Points migration uses `NOT EXISTS` guard on legacy marker:
  - `ref_type='LEGACY_POINT_LOG'`
  - merchant/ref_id/delta/created_at tuple
- Issue logging table has unique key to avoid duplicate issue rows.

## Observability Tables

- `migration_job_logs`: per-step affected rows and status
- `finance_migration_issues`: unknown enum/status/value records

## Validation SQL

```sql
SELECT * FROM migration_job_logs
WHERE job_name = 'legacy_finance_migration'
ORDER BY id DESC;

SELECT issue_type, COUNT(*) cnt
FROM finance_migration_issues
GROUP BY issue_type
ORDER BY cnt DESC;

SELECT COUNT(*) FROM orders;
SELECT COUNT(*) FROM withdraw_requests;
SELECT COUNT(*) FROM points_ledger WHERE ref_type = 'LEGACY_POINT_LOG';
```

## Notes

- DB values remain legacy-compatible (`status_code` etc.).
- API/domain layer translates to semantic enums (`status`, `type`) for platform code clarity.
- Migration is designed for dev/staging rollout first, then production with backup and approval window.

