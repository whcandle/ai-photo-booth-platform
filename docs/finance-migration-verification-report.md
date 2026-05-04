# Finance Migration Verification Report

## Scope

Repositories:
- `ai-photo-booth-platform`
- `ai-photo-booth-web-console`

Modules in this report:
- tiered price settings (sales-side)
- points ledger / consumption management
- finance orders
- withdraw review
- bill list

## Verification Summary

### Build/Test

- Platform tests passed:
  - `AdminOrderServiceTest`
  - `AdminWithdrawServiceTest`
  - `LegacyEnumMapperTest`
  - `LegacyConvertersTest`
- Platform compile passed:
  - `mvn -q -DskipTests compile`
- Web console build passed:
  - `npm run -s build`

### Functional Checks

- TieredPrice API available and backed by `sys_tiered_price`:
  - `GET /api/v1/finance/tieredPrice/list`
  - `POST /api/v1/finance/tieredPrice`
  - `PUT /api/v1/finance/tieredPrice`
  - `DELETE /api/v1/finance/tieredPrice/{priceId}`
  - `PUT /api/v1/finance/tieredPrice/changeStatus`
- Bill API available and backed by `sys_bill`:
  - `GET /api/v1/admin/merchants/{merchantId}/payments`
  - `GET /api/v1/admin/payments/{id}`
- Points API available and backed by `sys_merchant_point_log`:
  - `GET /api/v1/admin/merchants/{merchantId}/points`
  - `POST /api/v1/admin/merchants/{merchantId}/points/adjust`
- Orders API available:
  - `GET /api/v1/admin/finance/orders`
  - `GET /api/v1/admin/finance/orders/{id}`
  - data source: `sys_order`
- Withdraw API available:
  - `GET /api/v1/admin/finance/withdrawals`
  - `GET /api/v1/admin/finance/withdrawals/{id}`
  - `POST /api/v1/admin/finance/withdrawals/{id}/approve`
  - `POST /api/v1/admin/finance/withdrawals/{id}/reject`
  - data source: `sys_withdrawal_request`
- Enum compatibility strategy active:
  - DB stores legacy codes
  - API returns both `statusCode/typeCode` and semantic `status/type`
- Permissions unified to `admin:finance:*` with method-level `@PreAuthorize`.

## Acceptance Criteria Mapping

- bill/points/orders/withdraw chains available on legacy tables: **PASS**
- tieredPrice config chain available on `sys_tiered_price`: **PASS**
- third-party-compatible code fields (`statusCode`, `typeCode`) readable: **PASS**

## Known Non-Blocking Notes

- Frontend bundle size warning still exists (historical, unrelated to this migration scope).
- DB migration scripts are designed as one-way + re-runnable; production rollout should execute under maintenance window with backup.

