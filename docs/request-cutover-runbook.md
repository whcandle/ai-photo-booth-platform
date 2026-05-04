# Request Module Cutover Runbook

## Deployment Order

1. Apply DB migration (`V32__add_sys_custom_requirement_table.sql`).
2. Deploy backend (`ai-photo-booth-platform`).
3. Deploy frontend (`ai-photo-booth-web-console`).
4. Grant request permissions to target admin roles.

## Pre-check

- Confirm migration state is clean (`flyway_schema_history` has no failed rows).
- Confirm admin role can load permissions endpoint.
- Confirm `merchants` table contains valid merchant records for dropdown rendering.

## Smoke Checklist

- Open menu `需求管理 -> 定制需求管理`.
- Query list with each filter (`merchantId`, `reqType`, `status`).
- Create one request and verify:
  - status defaults to `pending`
  - row appears in list
- Edit request type/description.
- Change status via inline selector.
- Delete request and verify it no longer appears in list (logical delete).
- Verify unauthorized account cannot operate buttons/API.

## Fast Troubleshooting

- `403` on API:
  - Check admin role permission contains `admin:request:*`.
  - Check method-level `@PreAuthorize` expression.
- Menu not visible:
  - Check `admin:request:list` is in permission list payload.
  - Check frontend route `/admin/request/custom` exists.
- Empty merchant options:
  - Check `GET /api/v1/admin/merchants` response.

## Rollback

- Keep DB table and existing rows.
- Hide frontend menu/route entry.
- Disable backend request controller exposure if needed.
- Revoke `admin:request:*` permissions from roles if feature must be fully hidden.
