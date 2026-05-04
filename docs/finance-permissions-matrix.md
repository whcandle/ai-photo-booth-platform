# Finance Permissions Matrix (`admin:finance:*`)

This document defines the unified permission keys for finance modules.

## API -> Permission

- `GET /api/v1/admin/merchants/{merchantId}/payments`
  - `admin:finance:bill:list`
- `GET /api/v1/admin/payments/{id}`
  - `admin:finance:bill:detail`
  - Data source: `sys_bill` (legacy-compatible bill table)

- `GET /api/v1/admin/merchants/{merchantId}/points`
  - `admin:finance:points:list`
  - Data source: `sys_merchant_point_log`
- `POST /api/v1/admin/merchants/{merchantId}/points/adjust`
  - `admin:finance:points:adjust`
  - Write target: `sys_merchant_point_log`

- `GET /api/v1/admin/finance/orders`
  - `admin:finance:orders:list`
  - Data source: `sys_order`
- `GET /api/v1/admin/finance/orders/{id}`
  - `admin:finance:orders:detail`
  - Data source: `sys_order`

- `GET /api/v1/admin/finance/withdrawals`
  - `admin:finance:withdrawals:list`
  - Data source: `sys_withdrawal_request`
- `GET /api/v1/admin/finance/withdrawals/{id}`
  - `admin:finance:withdrawals:detail`
  - Data source: `sys_withdrawal_request`
- `POST /api/v1/admin/finance/withdrawals/{id}/approve`
  - `admin:finance:withdrawals:approve`
  - Write target: `sys_withdrawal_request`
- `POST /api/v1/admin/finance/withdrawals/{id}/reject`
  - `admin:finance:withdrawals:reject`
  - Write target: `sys_withdrawal_request`

- `GET /api/v1/finance/tieredPrice/list`
  - `admin:finance:tieredPrice:list`
  - Data source: `sys_tiered_price`
- `POST /api/v1/finance/tieredPrice`
  - `admin:finance:tieredPrice:add`
  - Write target: `sys_tiered_price`
- `PUT /api/v1/finance/tieredPrice`
  - `admin:finance:tieredPrice:edit`
  - Write target: `sys_tiered_price`
- `DELETE /api/v1/finance/tieredPrice/{priceId}`
  - `admin:finance:tieredPrice:delete`
  - Write target: `sys_tiered_price`
- `PUT /api/v1/finance/tieredPrice/changeStatus`
  - `admin:finance:tieredPrice:changeStatus`
  - Write target: `sys_tiered_price`

## Frontend Usage

- Finance menu visibility should map to list permissions:
  - Bill list menu: `admin:finance:bill:list`
  - Tiered price menu: `admin:finance:tieredPrice:list`
  - Points menu: `admin:finance:points:list`
  - Orders menu: `admin:finance:orders:list`
  - Withdrawals menu: `admin:finance:withdrawals:list`

- Button-level controls:
  - Bill detail button: `admin:finance:bill:detail`
  - Tiered price CRUD/status buttons: `admin:finance:tieredPrice:*`
  - Points adjust button: `admin:finance:points:adjust`
  - Order detail button: `admin:finance:orders:detail`
  - Withdrawal approve button: `admin:finance:withdrawals:approve`
  - Withdrawal reject button: `admin:finance:withdrawals:reject`

## Note

- `*:*:*` remains super-admin wildcard.
- This matrix intentionally avoids legacy `finance:*` naming.

## Request Module (`admin:request:*`)

- `GET /api/v1/admin/request/customReq/list`
  - `admin:request:list`
  - Data source: `sys_custom_requirement`
- `POST /api/v1/admin/request/customReq`
  - `admin:request:add`
  - Write target: `sys_custom_requirement`
- `PUT /api/v1/admin/request/customReq`
  - `admin:request:edit`
  - Write target: `sys_custom_requirement`
- `DELETE /api/v1/admin/request/customReq/{reqId}`
  - `admin:request:remove`
  - Write target: `sys_custom_requirement` (`del_flag=2`)
- `PUT /api/v1/admin/request/customReq/changeStatus`
  - `admin:request:status`
  - Write target: `sys_custom_requirement`

