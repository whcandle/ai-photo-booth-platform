# Merchant Management Migration Report

## 1) 本轮已完成模块

### A. 商户管理阶段 A（平台管理基础能力）
- 商户管理（平台侧）：列表/搜索、创建、编辑、启停、详情。
- 商户用户管理（平台侧）：商户管理员（`MERCHANT_OWNER`）与商户员工（`MERCHANT_STAFF`）双页面，统一复用系统用户接口实现。
- 套餐与价格规则管理（平台侧）：基于既有系统管理模块继续沿用。

### B. 商户管理阶段 B（设备归属、安全、活动监管）
- 商户设备归属管理（平台侧）：
  - 设备列表、按商户筛选、绑定商户、解绑商户、改绑场景支持。
- 设备安全边界最小收口（`/api/v1/device/**`）：
  - `handshake` 增加轻量限流（按 `deviceCode` + IP）、失败审计日志。
  - `heartbeat` 增加 `deviceId` 维度限频与设备状态 `ACTIVE` 校验。
- 平台视角活动监管：
  - 按商户活动列表、活动详情、绑定模板查看、绑定设备查看。

### C. 商户经营要素扩展（平台侧）
- 商户订阅能力：
  - `merchant_subscriptions` Java 侧实体/仓库/服务/控制器补齐。
  - 提供按商户列表、详情、创建、更新、删除接口。
- 商户点数流水能力：
  - `points_ledger` Java 侧实体/仓库/服务/控制器补齐。
  - 提供按商户分页查询与 `ADJUST` 调账（ADMIN 限制）接口。
- 商户账单/购买记录能力：
  - `payments` Java 侧实体/仓库/服务/控制器补齐。
  - 提供平台查询、详情、商户只读查询接口。

### D. 管理端前端（`ai-photo-booth-web-console`）页面拆分
- 新增按商户 ID 的独立页面：
  - `/admin/merchants/{id}/activities`
  - `/admin/merchants/{id}/subscriptions`
  - `/admin/merchants/{id}/points`
  - `/admin/merchants/{id}/payments`
- 新增 API 封装：
  - `src/api/adminActivities.js`
  - `src/api/adminSubscriptions.js`
  - `src/api/adminPoints.js`
  - `src/api/adminPayments.js`

---

## 2) 已复用的既有能力

- 数据模型与表结构复用：
  - `devices.merchant_id`（设备归属直接复用，无新归属表）
  - `activities` / `activity_templates` / `device_activity_assignments`
  - `merchant_subscriptions`、`points_ledger`、`payments`（表已存在于 `V1__core.sql`，本轮补 Java 层）
- 业务逻辑复用：
  - `MerchantService`（活动分页/详情/绑定模板/绑定设备/商户设备读取）
  - `MerchantApiAuthorizationHelper`（商户范围校验）
  - `MembershipPlan` 与 `MembershipPlanRepository`（订阅绑定套餐校验）
- 认证鉴权复用：
  - 单 JWT 体系，`JwtAuthenticationFilter` + `PlatformUserDetails`（包含 `merchantId`）
  - `/api/v1/admin/**` 与 `/api/v1/merchant/**` 继续沿用现有 RBAC 架构
- 前端基础设施复用：
  - `src/api/http.js`（统一请求封装）
  - Element Plus 管理页风格与既有页面布局

---

## 3) 刻意避免重复造轮子的点

- 未新增 `merchant-users` / `merchant-staff` 平行后端 CRUD，商户人员管理统一复用 `/api/v1/admin/system/users`。
- 未新增重复设备表或设备归属中间表，继续使用 `devices.merchant_id`。
- 未复制两套活动 service；平台活动监管以 admin 读接口包装既有 `MerchantService`。
- 未引入第二套认证体系（无双 token、无双用户表）。
- 未对历史主链路做破坏式改造（设备握手/心跳协议保持不变，仅做低风险增强）。

---

## 4) 仍未完成模块与原因

1. 完整支付闭环（支付网关对接、异步回调、退款对账）
- 当前状态：`payments` 提供了管理与查询能力，但缺少支付渠道联调闭环。
- 原因：需外部支付供应商、回调安全校验与财务对账流程支持，不适合在迁移阶段用“最小改动”一次性完成。

2. 点数余额聚合与强一致扣减策略
- 当前状态：点数流水与手工调账已上线，余额聚合口径与并发扣减策略仍需明确。
- 原因：涉及消费链路并发一致性与账务口径，需要跨服务策略设计与压测验证。

3. 设备安全进一步收口
- 当前状态：`handshake/heartbeat` 已有最小防滥用增强。
- 原因：`/api/v1/device/**` 仍需后续按接口级更细粒度收口（在不破坏现网设备兼容前提下渐进推进）。

4. 管理端页面整合与导航精简
- 当前状态：新旧页面并存（为兼容与低风险发布）。
- 原因：本轮目标优先“可用 + 低风险”，未做大规模 UI/路由重构。

---

## 5) 后续接入 `fe-merchant` 的关键前置条件

1. 认证与身份载荷
- Merchant 端 JWT 必须稳定携带 `merchantId`，并确保 `MERCHANT_OWNER` / `MERCHANT_STAFF` 角色准确下发。

2. 商户范围校验约定
- 所有 merchant 侧读写接口必须继续遵循“非 ADMIN 仅可访问 JWT 绑定商户”的规则；前端不得依赖可被篡改的 `merchantId` 作为唯一安全边界。

3. 契约稳定性与字段冻结
- 在 `subscriptions` / `points` / `payments` 的核心字段（状态枚举、时间字段、分页结构）冻结前，避免前后端并行频繁改动造成反复适配。

4. 业务口径统一
- 先明确“点数余额计算口径”“账单状态流转口径”“订阅状态切换规则”，再推进 merchant 端可视化页面，避免前端展示与后台账务口径不一致。

5. 最小联调清单
- 至少具备：
  - 订阅列表可读；
  - 点数流水可读；
  - 账单记录可读；
  - 活动/设备关联数据可读；
  - 异常返回格式统一（`ApiResponse`）。

6. 发布与回滚策略
- 建议先灰度开放 merchant 只读页面，再逐步开放写操作（如后续充值/订阅变更），并准备按路由或功能开关回滚。

---

## 6) 建议结论

- 本轮“商户管理迁移”核心路径已从平台管理、设备归属、活动监管扩展到订阅/点数/账单基础能力，且总体遵循“先复用、再扩展、最后新建”原则。
- 可进入下一阶段：`fe-merchant` 侧分模块接入与端到端联调（建议顺序：订阅只读 -> 点数只读 -> 账单只读 -> 写操作）。

