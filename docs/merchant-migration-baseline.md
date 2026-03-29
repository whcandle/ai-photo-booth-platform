# 商户域迁移差异基线（ai-photo-booth-platform + ai-photo-booth-web-console）

> 基于仓库内 **真实代码与 Flyway** 整理，用于「商家管理/维护」收口到平台侧的迁移对照。  
> 原则：**先复用、再扩展、最后新建**；命名与表结构以 **现有 migration / Entity** 为准。

---

## 全局约束（必须遵守）

| 约束 | 说明 |
|------|------|
| **不要**平行 `merchant-users` CRUD | 商户管理员、员工账号统一走 **`/api/v1/admin/system/users`**（`UserCreateRequest` / `UserUpdateRequest` 已含 `merchantId`、`role`：`MERCHANT_OWNER` / `MERCHANT_STAFF` / `ADMIN`）。**禁止**再新增一套与 system users 重复的 REST 资源。 |
| **套餐定义** | 优先复用 **`/api/v1/admin/system/membership-plans`**。 |
| **价格规则** | 优先复用 **`/api/v1/admin/system/pricing-rules`**（表 `pricing_rules` 支持 `scope`=`GLOBAL`/`MERCHANT` 与可选 `merchant_id`）。 |
| 认证 | **不**引入第二套商户登录、双 Token、双用户表；统一 **`POST /api/v1/auth/login`** + JWT。 |
| API 分层 | 平台维护能力 → **`/api/v1/admin/**`**；商户自助运营 → **`/api/v1/merchant/**`**（后续由 `fe-merchant` 承接，本次基线以平台收口为主）。 |

---

## 1. 商户主档

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| `src/pages/admin/Merchants.vue` | **占位页**（「Merchant management coming soon…」），菜单 `AdminLayout` 已挂 `/admin/merchants`。 |
| 商家工作台 | `/merchant/*`（Dashboard、Activities 等）为 **运营视角**，非商户主档维护。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | `V1__core.sql`：`merchants` 表（`name`, `code`, `status`, 联系人、国家、时区等）。 |
| **Entity** | `com.mg.platform.domain.Merchant`（映射 `merchants`）。 |
| **Repository** | `MerchantRepository`（被 `AdminSystemUserService`、`ResolveService`、`RoutingPolicyAdminService` 等引用）。 |
| **Controller** | **无** 面向 admin 的商户 CRUD Controller；`AdminController` 仅模板相关。 |

### 已有可复用路径

- 数据模型与 `MerchantRepository` 已存在；创建用户时通过 `merchantId` 绑定商户（`AdminSystemUserService`）。

### 缺失项

- Admin API：`GET/POST/PUT` 商户列表与编辑、启停等。
- 前端：真实列表/表单/详情对接上述 API。

### 建议归属

**扩展**：在 `AdminController` 中增加商户段落 **或** 新增窄职责 `MerchantAdminController`（仍挂在 `/api/v1/admin/...`），**不**新建用户体系。

---

## 2. 商户账号（管理员）

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| `src/pages/admin/system/UserManagement.vue` | **已可用**：列表筛选（email/role/status）、创建/编辑、重置密码、启停；表格含 **Merchant ID** 列。 |
| `src/api/adminSystemUsers.js` | 对接 **`/admin/system/users`**（相对 `baseURL` `/api/v1`）。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | `users.merchant_id`、`role`（`ADMIN` / `MERCHANT_OWNER` / `MERCHANT_STAFF`）。 |
| **Entity** | `User` + `Merchant` 关联。 |
| **Service** | `AdminSystemUserService`（创建/更新时校验 `Merchant` 存在）。 |
| **Controller** | `AdminSystemUserController` → **`/api/v1/admin/system/users`**。 |

### 已有可复用路径

- `GET/POST/PUT/DELETE /api/v1/admin/system/users`
- `PUT /api/v1/admin/system/users/resetPwd`、`/changeStatus`

### 缺失项

- 前端体验：按 **商户维度** 快捷筛选/「在某商户下新建 OWNER」等（属 UX **扩展**，非新 API）。
- 与 **商户主档** 联动：商户详情页内嵌用户列表（页面级组合，仍调同一 users API）。

### 建议归属

**复用**（核心 CRUD **禁止** duplicate 为 `merchant-users`）。

---

## 3. 商户员工

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| 无独立「员工管理」菜单 | 与 **系统用户** 同一页面；通过 `role = MERCHANT_STAFF` + `merchantId` 表达。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **数据** | 同 `users` 表，`MERCHANT_STAFF`。 |
| **API** | 同 **`/api/v1/admin/system/users`**。 |
| **安全** | `SecurityConfig` 中 **`/api/v1/merchant/**` 当前为 `ADMIN` + `MERCHANT_OWNER`**，**未**包含 `MERCHANT_STAFF`；若员工需调商户 API，需后续 **扩展** Security 与业务校验，而非新建员工表。 |

### 已有可复用路径

- 同上 system users。

### 缺失项

- 文档/产品上是否区分「OWNER」与「STAFF」菜单（纯前端路由与权限码 **扩展**）。
- `MERCHANT_STAFF` 调用 `/api/v1/merchant/**` 的授权策略（**扩展**）。

### 建议归属

**复用** users API；授权与菜单为 **扩展**。

---

## 4. 套餐定义（Membership plans）

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| `src/pages/admin/system/MembershipPlans.vue` | **已对接** 列表/创建/编辑/停用（`ACTIVE`/`INACTIVE`）。 |
| `src/api/adminMembershipPlans.js` | `GET/POST/PUT /admin/system/membership-plans` 等。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | `V1` 建表 `membership_plans`；`V14` 增加 `duration_months`、`description`。 |
| **Entity** | `MembershipPlan`（继承 `BaseEntity`）。 |
| **Service** | `AdminMembershipPlanService`。 |
| **Controller** | `AdminMembershipPlanController` → **`/api/v1/admin/system/membership-plans`**。 |
| **菜单** | `V15__membership_plans_admin_menu.sql` 等种子数据。 |

### 已有可复用路径

- `GET/POST/PUT /api/v1/admin/system/membership-plans`、`PUT .../changeStatus`

### 缺失项

- **商户订阅**与套餐定义的 **业务联动**（见第 6 节）；定义本身已较完整。

### 建议归属

**复用**（勿另造 `/admin/packages` 平行资源，除非产品强制且与现表割裂）。

---

## 5. 价格规则（Pricing rules）

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| `src/pages/admin/system/PricingRules.vue` | **已对接** GLOBAL 规则（注释标明当前 UI 无商户维度筛选）。 |
| `src/api/adminPricingRules.js` | `GET/POST/PUT /admin/system/pricing-rules`、`deactivate`。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | `pricing_rules`（`scope` GLOBAL/MERCHANT，`merchant_id` 可空）。 |
| **Entity** | `PricingRule`（**不**继承 `BaseEntity`，与表无 `updated_at` 一致）。 |
| **Service** | `AdminPricingRuleService`、`findApplicableRule`（消费侧预留）。 |
| **Controller** | `AdminPricingRuleController` → **`/api/v1/admin/system/pricing-rules`**。 |

### 已有可复用路径

- 同上；表已支持 per-merchant，admin API 可按需 **扩展** 查询参数，无需新表。

### 缺失项

- 平台 UI：**MERCHANT scope** 规则的维护与列表筛选（**扩展**）。
- 生成消费与 **`points_ledger`** 的闭环（业务 **扩展**，见第 7 节）。

### 建议归属

**复用** 现有 controller 路径；功能缺口用 **扩展** 字段/参数完成。

---

## 6. 商户订阅

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| **无** 专门「订阅/合约」页面。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | `V1`：`merchant_subscriptions`（`merchant_id`, `plan_id`, `status`, `start_at`, `end_at`, `auto_renew`, `trial_end_at`）。 |
| **Entity / Repository / Service / Controller** | **未发现** Java 映射与 admin API（Grep 无 `MerchantSubscription` 等）。 |

### 已有可复用路径

- 仅数据库表；与 `membership_plans`、`merchants` 的 FK 已存在。

### 缺失项

- JPA 实体、Repository、分配/续期/查询的 **admin**（及必要时 merchant 只读）接口。
- 前端：商户详情或独立页的订阅展示与操作。

### 建议归属

**新建（代码）** 在现有表之上补 Entity + Service + `/api/v1/admin/...`（路径命名与现有一致，例如挂在 `admin` 下 `merchant-subscriptions` 或嵌在商户资源下）；**禁止**重复建「第二套套餐表」。

---

## 7. 商户点数流水

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| **无** 点数流水/余额监管页。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | `V1`：`points_ledger`（`merchant_id`, `type`, `delta`, `ref_type`/`ref_id`, `note`, `created_by_user_id`）。 |
| **Entity / API** | **未发现** 映射与 admin/merchant 查询接口。 |
| **消费逻辑** | `AdminPricingRuleService.findApplicableRule` 等可为后续扣费依据，与 ledger 写入尚未在基线代码中打通。 |

### 已有可复用路径

- 表结构；`User` / 当前登录可用于 `created_by_user_id`（审计）。

### 缺失项

- Entity、按商户分页查询、手工调账（`ADJUST`）等 admin API（需权限约束）。
- 与 AI 任务/账单的关联写入（业务 **扩展**）。

### 建议归属

**扩展**：在现有 `points_ledger` 上补 **读 + 受控写**，不新造平行流水表。

---

## 8. 商户设备归属

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| `src/pages/merchant/Devices.vue` | 商户侧设备列表/创建（`src/api/merchant.js` → **`/merchant/devices`**）。 |
| **平台侧** | **无** 全局设备列表或「按商户解绑/迁移」专用页。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | `devices`（`merchant_id`），`device_activity_assignments`。 |
| **Entity** | `Device`、`DeviceActivityAssignment`。 |
| **商户 API** | `MerchantController` + `MerchantService`：`GET/POST /api/v1/merchant/devices`，活动绑定设备等；**已实现** JWT `merchantId` 与请求商户一致校验及设备归属活动商户一致性（以当前仓库为准）。 |
| **设备端 API** | `DeviceController` → **`/api/v1/device/**`**：`handshake`、`heartbeat`、带 **device token** 的活动/模板查询；`SecurityConfig` 中整段 **permitAll**，存在演进空间（见平台内注释）。 |
| **Admin** | **无** 独立 `admin/devices` CRUD。 |

### 已有可复用路径

- `/api/v1/merchant/devices`、`/api/v1/merchant/activities/.../devices`
- `/api/v1/device/handshake`、`heartbeat`、鉴权读活动接口

### 缺失项

- 平台运营：**跨商户**设备列表、改绑 `merchant_id`、禁用设备（**扩展** admin API + 页面）。
- `permitAll` 设备入口的 **分级收紧**（**扩展** 安全配置，非改表）。

### 建议归属

**扩展** admin 与 Security；数据层 **复用** `devices`。

---

## 9. 商户活动监管

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| `src/pages/merchant/Activities.vue`、`ActivityDetail.vue` 等 | **商户自助**：列表/详情/模板与设备绑定（`src/api/merchant.js`）。 |
| **平台** | **无**「按商户查看全部活动」的监管列表（Admin Dashboard 仅有图表占位，非真实监管 API）。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | `activities`（`merchant_id`）。 |
| **Entity** | `Activity`。 |
| **Service** | `MerchantService`：分页列表、CRUD、绑定模板版本与设备（**带** 商户范围校验）。 |
| **Controller** | `MerchantController` → `/api/v1/merchant/activities` 等。 |

### 已有可复用路径

- 商户视角接口已较全；**ADMIN** 可传任意 `merchantId` 调用（在同一路径下实现代运营）。

### 缺失项

- 平台专用只读或管控接口（例如只读列表 + 强制下线活动）：可选 **扩展** `GET /api/v1/admin/merchants/{id}/activities` 或在现有 admin 下增加查询，**避免** 与 merchant 路径重复两套写操作逻辑。

### 建议归属

**复用** `MerchantService` 能力；**扩展** admin 只读/管控端点与 web-console 监管页。

---

## 10. 模板授权

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| `src/pages/admin/Templates.vue`、`TemplateEditor.vue` 等 | 平台 **模板与版本** 管理。 |
| **无** | 「向某商户授予可见模板白名单」类页面。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | **无** 独立 `merchant_template_grants` 表；模板为平台资源，`activity_templates` 将 **模板版本绑定到活动**（商户在活动中选用模板）。 |
| **Entity** | `ActivityTemplate`（`activity_id`, `template_id`, `template_version_id`）。 |
| **商户可选目录** | `GET /api/v1/merchant/template-versions`（当前为平台 ACTIVE 版本目录，**非** per-merchant 授权表驱动）。 |

### 已有可复用路径

- 活动维度绑定：`/api/v1/merchant/activities/{id}/template-versions` 等。
- 平台模板管理：`/api/v1/admin/templates`（`AdminController`）。

### 缺失项

- 若产品需要 **商户级模板白名单**，需在 **确认是否新表** 后决策：  
  - **优先** 评估是否可用 **`pricing_rules`/活动约束/版本状态** 组合满足；  
  - 否则 **新建** 迁移脚本与 Entity（**禁止** 随意命名，须与 Flyway 一致）。

### 建议归属

当前实现以 **活动绑定** 为授权载体 → **复用 + 文档化**；若要做商户级白名单 → **新建表 + API**（最后手段）。

---

## 11. 账单 / 购买记录

### 当前前端（web-console）

| 路径/文件 | 现状 |
|-----------|------|
| **无** `payments` / 订单列表页面。 |

### 当前后端（platform）

| 层级 | 现状 |
|------|------|
| **Flyway** | `V1`：`payments`（`merchant_id`, `type` MEMBERSHIP/CREDIT_TOPUP, `provider`, `amount`, `status`, `meta_json` 等）。 |
| **Entity / API** | **未发现** JPA 与 admin/merchant 暴露。 |

### 已有可复用路径

- 仅数据库表。

### 缺失项

- Entity、索引查询、与订阅/点数流水的一致性（事务边界）。
- 平台对账列表、商户只读「我的订单」（后续 `fe-merchant`）。

### 建议归属

在 **`payments` 表** 上 **新建** 代码层（Entity + Repository + Service + Controller），路径置于 **`/api/v1/admin/**`**（与 **`/api/v1/merchant/**`** 只读分流）。

---

## 附：建议实施顺序表

| 顺序 | 模块 | 动作类型 | 说明 |
|------|------|----------|------|
| 1 | 商户主档 | **扩展** | 补 admin CRUD + 替换 `Merchants.vue` 占位，为后续所有「按商户」功能提供入口。 |
| 2 | 商户账号 + 员工 | **复用** | 继续 **`/api/v1/admin/system/users`**；增强按 `merchantId` / `role` 的筛选与创建流程（前端为主）。 |
| 3 | 套餐定义 + 价格规则 | **复用** | 已具备；按需 **扩展** MERCHANT scope 规则 UI、字段校验。 |
| 4 | 商户设备归属（平台侧） | **扩展** | admin 设备监管/改绑 + 逐步收紧 **`/api/v1/device/**` permitAll 策略。 |
| 5 | 商户活动监管 | **扩展** | admin 只读/管控列表，底层 **复用** `MerchantService`。 |
| 6 | 商户订阅 | **新建代码** | 使用现有 `merchant_subscriptions` 表，补 Entity 与 admin API。 |
| 7 | 商户点数流水 | **新建代码** | 使用现有 `points_ledger` 表，补查询与受控调账。 |
| 8 | 账单 / 购买记录 | **新建代码** | 使用现有 `payments` 表，补对账与商户只读接口。 |
| 9 | 模板授权（商户级） | **最后评估** | 优先 **复用** 活动绑定；确需白名单再 **新建** 表与 API。 |

---

## 文档元信息

- **平台仓库路径**：`ai-photo-booth-platform`（本文档：`docs/merchant-migration-baseline.md`）。
- **前端仓库路径**：`ai-photo-booth-web-console`。
- 若 Flyway 或 Controller 有变更，请以迁移执行后的 **`src/main/resources/db/migration`** 与 **`web/**` Controller 为准更新本文档。
