# Finance Cutover and Rollback Runbook

## 1) Preconditions

- Branches are merged and reviewed.
- DB backup completed for target environment.
- Release window approved.
- Required permissions seeded for:
  - `admin:finance:points:list`
  - `admin:finance:points:adjust`
  - `admin:finance:orders:list`
  - `admin:finance:orders:detail`
  - `admin:finance:withdrawals:list`
  - `admin:finance:withdrawals:detail`
  - `admin:finance:withdrawals:approve`
  - `admin:finance:withdrawals:reject`

## 2) Deployment Order

1. Deploy `ai-photo-booth-platform`
2. Run Flyway migrations (`V24`, `V25`, `V26`)
3. Verify health and finance APIs
4. Deploy `ai-photo-booth-web-console`
5. Verify menu visibility and page routes

## 3) Smoke Checklist

### Backend

- `GET /api/v1/admin/finance/orders` returns success for authorized admin.
- `GET /api/v1/admin/finance/withdrawals` returns success for authorized admin.
- `GET /api/v1/admin/merchants/{merchantId}/points` returns success.
- `POST /api/v1/admin/merchants/{merchantId}/points/adjust` works for admin.
- `POST /api/v1/admin/finance/withdrawals/{id}/approve` only works for pending records.
- `POST /api/v1/admin/finance/withdrawals/{id}/reject` only works for pending records.
- Payments endpoints return disabled message as expected.

### Frontend

- Finance menu shows only points/orders/withdrawals.
- Points page loads and supports adjust action when permission granted.
- Orders page loads list and detail.
- Withdraw page loads list and supports approve/reject by permission.

## 4) Data Validation

Run after `V26`:

```sql
SELECT * FROM migration_job_logs
WHERE job_name = 'legacy_finance_migration'
ORDER BY id DESC;

SELECT issue_type, COUNT(*) cnt
FROM finance_migration_issues
GROUP BY issue_type
ORDER BY cnt DESC;
```

Expected:
- each step has SUCCESS log row
- issue count is either 0 or within acceptable business review range

## 5) Rollback Plan

### Application rollback

1. Rollback web console to previous image/version.
2. Rollback platform service to previous image/version.

### Data rollback

- Do **not** drop new tables directly in production.
- If rollback required:
  - disable new routes by reverting app version first
  - keep migrated data as inert
  - investigate and apply forward-fix migration in next window

## 6) Post-Cutover Monitoring

- Monitor API error rates for `/api/v1/admin/finance/*`
- Monitor authorization failures (401/403 spikes)
- Spot-check admin operations on points adjust and withdraw review

