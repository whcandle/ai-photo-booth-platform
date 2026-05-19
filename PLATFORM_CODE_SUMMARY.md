# AI Photo Booth Platform 平台代码总结

本文是 **ai-photo-booth-platform** 的技术总览（架构、模块、数据与安全），便于 onboarding 与排障。细节规格见文末 **文档索引**；具体接口以 Swagger 与源码为准。

## 项目概述

**项目名称**: ai-photo-booth-platform  
**项目类型**: Spring Boot 后端平台服务  
**主要功能**: 为 AI 照片亭提供 **管理端（Admin）**、**商家端（Merchant）**、**设备端（Device）** 与 **AI 解析（Resolve）** 等 API；涵盖模板与版本（含类型字典、设计器草稿/发布、包上传与 OSS）、活动与设备绑定、JWT 与设备 Token、模型提供商与路由策略、系统 RBAC、会员/计价/订单/账单/提现等扩展能力。

**典型上下游**: 管理后台 **ai-photo-booth-web-console**；现场设备 / Booth 经 Device API 拉活动与模板包；**image-pipeline** 参与设计器预览等（见设计器专文）。

---

## 文档索引

| 文档 | 说明 |
|------|------|
| [TEMPLATE_DESIGNER_SPEC_CN.md](./TEMPLATE_DESIGNER_SPEC_CN.md) | 模板设计器：Draft / Preview / Publish、`designerStrategyKey`、`TemplateDraftAdminController`、与 image-pipeline 集成 |
| [README.md](./README.md) | 仓库简介与启动要点 |
| [STARTUP.md](./STARTUP.md) | 数据库、密码哈希、前后端联调启动顺序 |
| [docs/](./docs/) | 财务迁移、灰度、运维 runbook 等专题 |
| [ADMIN_CRUD_API_DOC.md](./ADMIN_CRUD_API_DOC.md) | 管理端 CRUD 与测试说明（若与当前代码有出入以代码为准） |

---

## 技术栈

### 核心技术
- **框架**: Spring Boot 3.3.2
- **语言**: Java 17
- **数据库**: MySQL 8.0
- **ORM**: JPA/Hibernate
- **数据库迁移**: Flyway
- **安全认证**: Spring Security + JWT
- **API 文档**: Swagger/OpenAPI 3 (SpringDoc)

### 主要依赖
- Spring Boot Web
- Spring Boot Data JPA
- Spring Boot Security
- Spring Boot Validation
- MySQL Connector
- Flyway Core & MySQL
- JWT (jjwt 0.12.3)
- Lombok
- Jackson
- SpringDoc OpenAPI
- 大文件上传：`spring.servlet.multipart`（模板 ZIP、设计器资产等，上限见 `application.yml`）
- 设计器调 pipeline：`RestTemplate`（如 `RestTemplateConfig`）

---

## 项目架构

### 目录结构（按职责，非全量文件）

```
src/main/java/com/mg/platform/
├── common/                 # BaseEntity、统一 ApiResponse、DTO、异常、工具
├── config/                 # Security、JWT 过滤器、JPA、OpenAPI、RestTemplate、OSS 等
├── domain/                 # JPA 实体（模板/版本/草稿/类型、活动/设备、提供商、系统 RBAC、财务域等）
├── repo/                   # Spring Data Repository
├── service/                # 业务服务
│   ├── designer/           # 模板类型注册、设计器导出策略等
│   ├── TemplateDesignerService.java / TemplateDesignerExportService.java …
│   └── …                   # AdminService、MerchantService、DeviceService、ResolveService、财务相关 Service 等
├── web/
│   ├── auth/               # AuthController
│   ├── admin/              # 模板、设计器、模板类型、设备、商家、提供商/路由、财务、系统管理 …
│   ├── admin/system/       # 系统用户、角色、菜单、权限、会员包、计价规则
│   ├── merchant/           # MerchantController（活动、设备等）
│   ├── device/             # DeviceController（握手、心跳、活动与模板列表）
│   ├── ai/                 # ResolveController
│   └── finance/            # 如 TieredPriceController（财务/计价相关 API）
└── util/                   # 密码生成、API Key 加解密工具等
```

**控制器清单（`web` 包）**：`AuthController`、`AdminController`、`AdminTemplateTypeController`、`TemplateDesignerController`、`TemplateDraftAdminController`、`ProviderAdminController`、`RoutingPolicyAdminController`、`AdminDeviceController`、`AdminMerchantController`、财务与订单/提现/积分/支付相关 Admin*Controller、`AdminCustomRequirementController`、`MerchantController`、`DeviceController`、`ResolveController`，以及 `admin/system/*Controller`、`finance/TieredPriceController` 等（以 `web` 目录为准）。

---

## 核心功能模块

### 1. 认证授权模块

#### 功能
- 用户登录（邮箱/密码）
- JWT Token 生成和验证
- 基于角色的访问控制（RBAC）

#### 角色定义
- `ADMIN`: 平台管理员（可访问所有管理端 API）
- `MERCHANT_OWNER`: 商家所有者（可访问商家端 API）
- `MERCHANT_STAFF`: 商家员工（权限受限）

#### API
- `POST /api/v1/auth/login` - 用户登录

#### 安全配置（节选）
- 公开接口：`/api/v1/auth/**`、`/swagger-ui/**`、`/v3/api-docs/**`、静态模板包 **`/packages/**`**
- **设备端**：`/api/v1/device/**` 当前整体 `permitAll`；具体接口在 Service 层校验 `deviceCode+secret` 或 **Bearer 设备 JWT**（详见 `SecurityConfig` 内注释与演进建议）
- **AI Resolve**：`/api/v1/ai/**` 当前开放（按需收口）
- **本地/静态设计器与构建产物**：`/storage/**` 公开读取（生产需结合网关鉴权或签名 URL 策略）
- 管理端：`/api/v1/admin/**` → `ADMIN`
- 商家端：`/api/v1/merchant/**` → `ADMIN` / `MERCHANT_OWNER` / `MERCHANT_STAFF`

---

### 2. 模板管理模块（管理端）

#### 功能
- 模板的 CRUD 操作
- 模板版本管理（支持语义化版本号）
- 模板软删除和恢复
- 模板版本激活

#### 核心实体
- **Template**: 模板主表
  - code, name, description
  - type (IMAGE/VIDEO)
  - **designer_type**：对应 `template_types.code`；详情 API 额外返回瞬态 **designerStrategyKey**（与导出/设计器策略一致）
  - modelProvider, modelName
  - paramsSchemaJson, contentJson
  - coverUrl
  - deletedAt (软删除)

- **TemplateVersion**: 模板版本
  - templateId (FK)
  - versionSemver (语义化版本号)
  - packageUrl（模板包下载地址，可与 OSS 签名配合）
  - **package_object_key**（对象存储上的包键，与直链 URL 二选一或并存，见实现）
  - manifestJson 等
  - status (ACTIVE/INACTIVE)
  - 每个模板只能有一个 ACTIVE 版本

#### API（管理端，节选）
- `GET /api/v1/admin/templates` - 模板列表；**不传 page/size** 时全量；传入则分页并返回轻量 DTO（含 ACTIVE 版本摘要）。支持 `search`、`type`、`designerType`、`status`、`sortBy`、`sortDir` 等
- `GET /api/v1/admin/templates/{id}` - 模板详情（含 **designerStrategyKey**）
- `POST /api/v1/admin/templates` - 创建模板（含 **designerType**）
- `POST /api/v1/admin/templates/{id}/delete` - 软删除
- `POST /api/v1/admin/templates/{id}/restore` - 恢复
- `GET /api/v1/admin/templates/{templateId}/versions` - 版本列表
- `POST /api/v1/admin/templates/{templateId}/versions` - 创建版本
- `PUT /api/v1/admin/templates/{templateId}/versions/{versionId}` - 更新版本
- `DELETE /api/v1/admin/templates/{templateId}/versions/{versionId}` - 删除版本
- `POST /api/v1/admin/templates/{templateId}/versions/{versionId}/activate` - 激活版本
- `POST /api/v1/admin/templates/{templateId}/package-upload` - **multipart** 上传 ZIP 至对象存储/暂存，返回 `packageObjectKey` / checksum 等，再与创建版本配合
- `POST /api/v1/admin/templates/{templateId}/versions/{versionId}/package-zip` - 为已有版本绑定/上传包（视实现）
- `GET /api/v1/admin/templates/{templateId}/default-baseline-manifest` - 按模板类型读取默认基线 manifest（设计器/Console 使用）
- `POST /api/v1/admin/maintenance/backfill-template-version-package-object-keys` - 维护用回填（可选）

---

### 3. 活动管理模块（商家端）

#### 功能
- 活动的 CRUD 操作
- 活动与模板版本的绑定
- 活动与设备的绑定
- 活动状态管理（ACTIVE/INACTIVE）
- 分页查询和搜索

#### 核心实体
- **Activity**: 活动主表
  - merchantId (FK)
  - name, description
  - status
  - startAt, endAt
  - settingsJson

- **ActivityTemplate**: 活动-模板版本关联
  - activityId, templateVersionId
  - sortOrder (排序)

- **DeviceActivityAssignment**: 设备-活动关联
  - deviceId, activityId

#### API
- `GET /api/v1/merchant/activities` - 分页查询活动列表
  - 参数：merchantId, q (搜索), status, page, size, sort, direction
- `GET /api/v1/merchant/activities/{activityId}` - 获取活动详情
- `POST /api/v1/merchant/activities` - 创建活动
- `POST /api/v1/merchant/activities/{activityId}/template-versions` - 绑定模板版本
- `GET /api/v1/merchant/activities/{activityId}/template-versions` - 获取已绑定模板版本
- `POST /api/v1/merchant/activities/{activityId}/template-versions/reset` - 重置绑定
- `POST /api/v1/merchant/activities/{activityId}/devices` - 绑定设备
- `GET /api/v1/merchant/activities/{activityId}/devices` - 获取已绑定设备

---

### 4. 设备管理模块

#### 功能
- 设备的 CRUD 操作
- 设备握手（Handshake）认证
- 设备心跳（Heartbeat）
- 设备获取可用活动
- 设备获取活动模板

#### 核心实体
- **Device**: 设备表
  - merchantId (FK)
  - deviceCode (设备代码，唯一)
  - secret (设备密钥)
  - name, status
  - lastSeenAt (最后心跳时间)
  - clientVersion (客户端版本)

#### API
- `POST /api/v1/device/handshake` - 设备握手（获取 JWT Token）
  - 请求：deviceCode, secret
  - 响应：deviceId, token
- `POST /api/v1/device/heartbeat` - 设备心跳
- `GET /api/v1/device/{deviceId}/activities` - 获取设备可用活动（需设备 Token）
- `GET /api/v1/device/{deviceId}/activities/{activityId}/templates` - 获取活动模板（需设备 Token）

#### 安全机制
- 设备通过 deviceCode + secret 进行握手认证
- 握手成功后返回 JWT Token
- 后续请求需要在 Header 中携带 `Authorization: Bearer {token}`
- Token 验证时会检查 deviceId 是否匹配

---

### 5. AI 提供商管理模块（管理端）

#### 功能
- AI 模型提供商的 CRUD
- 提供商能力（Capability）管理
- 提供商 API Key 管理（加密存储）
- 能力路由策略管理（全局/商户级别）

#### 核心实体
- **ModelProvider**: AI 模型提供商
  - code (唯一标识，如 "aliyun", "volc")
  - name, status

- **ProviderCapability**: 提供商能力配置
  - providerId (FK)
  - capability (能力名称，如 "segmentation", "img2img")
  - endpoint (API 端点)
  - status, priority (优先级，数值越小优先级越高)
  - defaultTimeoutMs
  - defaultParamsJson (默认参数 JSON)
  - inputMaxBytes, inputMaxSide, inputMaxPixels (输入约束)
  - acceptFormats (JSON 数组)
  - defaultQuality

- **ProviderApiKey**: 提供商 API Key
  - providerId (FK)
  - name, status
  - apiKeyCipher (加密后的 API Key，AES-128)
  - 创建时接收明文，立即加密存储
  - 响应中不返回密文

- **CapabilityRoutingPolicy**: 路由策略
  - scope (GLOBAL/MERCHANT)
  - merchantId (scope=MERCHANT 时必需)
  - capability
  - preferProvidersJson (偏好提供商列表，JSON 数组)
  - retryCount, failoverOnHttpCodesJson
  - maxCostTier
  - status

#### API

**提供商管理**:
- `GET /api/v1/admin/providers` - 获取提供商列表
- `POST /api/v1/admin/providers` - 创建提供商
- `PUT /api/v1/admin/providers/{providerId}` - 更新提供商

**能力管理**:
- `GET /api/v1/admin/providers/{providerId}/capabilities` - 获取能力列表
- `POST /api/v1/admin/providers/{providerId}/capabilities` - 创建能力
- `PUT /api/v1/admin/providers/{providerId}/capabilities/{capabilityId}` - 更新能力

**API Key 管理**:
- `GET /api/v1/admin/providers/{providerId}/keys` - 获取 API Key 列表（不返回明文）
- `POST /api/v1/admin/providers/{providerId}/keys` - 创建 API Key（接收明文，加密存储）
- `PUT /api/v1/admin/providers/{providerId}/keys/{keyId}/disable` - 禁用 API Key

**路由策略管理**:
- `GET /api/v1/admin/routing-policies` - 获取策略列表
- `POST /api/v1/admin/routing-policies` - 创建策略
- `PUT /api/v1/admin/routing-policies/{policyId}` - 更新策略

---

### 6. AI 解析服务模块

#### 功能
- 根据能力需求智能选择最合适的 AI 提供商
- 支持多级优先级策略
- 支持成本过滤
- 自动解密并返回 API Key

#### 核心逻辑

**优先级排序规则**（从高到低）:
1. 请求中的 `prefer` 列表（最高优先级）
2. 商户级别的路由策略 `preferProvidersJson`
3. 全局路由策略 `preferProvidersJson`
4. 数据库中的 `priority` 字段（数值越小优先级越高）

**选择流程**:
1. 根据 `capability` 查询所有活跃的 `ProviderCapability`（按 priority ASC）
2. 根据优先级规则获取 `prefer` 列表
3. 按 `prefer` 顺序筛选和排序 capabilities
4. 如果指定了 `maxCostTier`，过滤超出成本的 provider
5. 选择第一个可用的 provider
6. 查询并解密该 provider 的活跃 API Key
7. 合并默认参数和请求参数（hintParams 覆盖同名键）
8. 构建并返回响应

#### API
- `POST /api/v1/ai/resolve` - AI 提供商解析（公开接口，无需认证）

**请求体** (`AiResolveRequest`):
```json
{
  "capability": "segmentation",
  "templateCode": "template_001",
  "versionSemver": "1.0.0",
  "merchantCode": "merchant_001",
  "prefer": ["aliyun", "volc"],
  "constraints": {
    "timeoutMs": 5000,
    "maxCostTier": 2
  },
  "hintParams": {
    "model": "gpt-4",
    "temperature": 0.7
  }
}
```

**响应体** (`AiResolveResponse`):
```json
{
  "success": true,
  "data": {
    "mode": "direct",
    "capability": "segmentation",
    "direct": {
      "providerCode": "aliyun",
      "endpoint": "https://api.aliyun.com/v1/segmentation",
      "timeoutMs": 8000,
      "params": {
        "model": "gpt-4",
        "temperature": 0.7
      },
      "auth": {
        "type": "api_key",
        "apiKey": "sk-xxxxx"
      },
      "constraints": {
        "maxBytes": 10485760,
        "maxSide": 4096,
        "maxPixels": 16777216,
        "acceptFormats": ["jpg", "png"],
        "defaultQuality": 90
      }
    }
  }
}
```

**错误处理**:
- `400 Bad Request`: 无活跃 API Key (`NO_ACTIVE_API_KEY`)
- `400 Bad Request`: 其他业务错误
- `500 Internal Server Error`: 服务器内部错误

---

### 7. 模板类型（Template Types）

#### 功能
- 维护 **`template_types`** 业务字典：`code`、`name`、`strategy_key`（与 **`TemplateDesignerExportService`** / **`TemplateTypeRegistry`** 对齐）、`designer_schema_key`、启用状态、排序、默认基线包（OSS key / checksum）等。
- 创建模板时的 **designerType** 下拉数据来源于此（Console 仅展示 `enabled=true` 的类型）。

#### API（管理端）
- `AdminTemplateTypeController`：`/api/v1/admin/template-types` 下的列表与 CRUD（具体动词与路径以源码/Swagger 为准）。

---

### 8. 模板设计器（Template Designer）

#### 功能
- 草稿 **`template_drafts`**、资产 **`template_draft_assets`**、构建记录 **`template_builds`**。
- **Save / Preview / Publish**；预览通过 **`TemplateDesignerService`** 合并 ZIP 并调用 **image-pipeline**。
- 草稿查询：`TemplateDraftAdminController` 提供按「模板 + 基线版本」与「仅模板」的 **GET** 接口，支撑 Console 恢复与只读克隆。

#### API 前缀
- `/api/v1/admin/designer/**`（`TemplateDesignerController` + `TemplateDraftAdminController`）

#### 详细说明
- 见专文 **[TEMPLATE_DESIGNER_SPEC_CN.md](./TEMPLATE_DESIGNER_SPEC_CN.md)**。

---

### 9. 对象存储与静态资源

#### 功能
- **`object-storage.type`**：`none`（本地/默认）或 **`oss`**（阿里云 OSS 等，见 `ObjectStorageService` 实现与配置）。
- 管理端模板包上传、设计器构建 ZIP、预览包等可写入对象存储；设备端下载 URL 常由 **签名 GET** 暴露短 TTL 链接（与设计器预览配置相关）。
- **`/storage/**`**：Security 中 `permitAll`，用于本地存储目录映射的设计器资产与构建产物（生产建议收口）。
- **`/packages/**`**：静态模板包目录映射，便于开发或内网分发。

---

### 10. 系统管理（System RBAC）

#### 功能
- 系统用户、角色、菜单、权限；会员包（`sys_member_package`）、计价规则等（Flyway **V12+**）。
- 控制器位于 **`web/admin/system/`** 下，如 `AdminSystemUserController`、`AdminSystemRoleController`、`AdminSystemMenuController`、`AdminSystemPermissionController`、`AdminMembershipPlanController`、`AdminPricingRuleController`。

---

### 11. 财务与商业化（摘要）

#### 功能
- 订单、账单、积分流水、支付、提现、商家订阅、阶梯价、自定义需求等（多份 Flyway 与 `docs/` 下迁移/切流文档）。
- 管理端控制器示例：`AdminOrderController`、`AdminPaymentsController`、`AdminPointsLedgerController`、`AdminWithdrawController`、`AdminMerchantSubscriptionController`、`AdminCustomRequirementController`；计价相关含 **`web/finance/TieredPriceController`**。

#### 运维与迁移
- 详见 **`docs/finance-*.md`**、**`docs/request-*.md`**、**`docs/operations/`** 等。

---

## 数据模型

### 核心表结构

#### 用户和商家
- `users` - 用户表（支持平台管理员和商家用户）
- `merchants` - 商家表

#### 模板系统
- `templates` - 模板主表（支持软删除、`designer_type`）
- `template_types` - 模板业务类型字典（`strategy_key`、`designer_schema_key`、默认基线包等）
- `template_versions` - 模板版本表（`package_url`、`package_object_key`、`manifest_json` 等）
- `template_drafts` / `template_draft_assets` / `template_builds` - 设计器草稿与发布构建
- `activity_templates` - 活动-模板版本关联表

#### 活动和设备
- `activities` - 活动表
- `devices` - 设备表
- `device_activity_assignments` - 设备-活动关联表

#### AI 提供商系统
- `model_providers` - AI 模型提供商表
- `provider_capabilities` - 提供商能力表
- `provider_api_keys` - 提供商 API Key 表（加密存储）
- `capability_routing_policies` - 路由策略表

#### 系统与商业化（摘要，以 Flyway 为准）
- 系统用户/角色/菜单/权限（约 **V12** 起）
- 会员包、计价规则（**V13–V23** 等迭代）
- 订单、账单、积分、支付、提现、商家订阅、阶梯价、自定义需求等（**V24–V32+**）
- 历史表名如 `membership_plans` 可能已被 `sys_member_package` 等替换，部署时以当前迁移版本为准

#### 其他
- `ai_jobs` - AI 任务表

### 关系图
```
merchants (1) ──< (N) users
merchants (1) ──< (N) activities
merchants (1) ──< (N) devices
activities (1) ──< (N) activity_templates ──> (N) template_versions ──> (1) templates
templates (N) ──> (1) template_types   # designer_type 对应 template_types.code
devices (1) ──< (N) device_activity_assignments ──> (N) activities
model_providers (1) ──< (N) provider_capabilities
model_providers (1) ──< (N) provider_api_keys
merchants (1) ──< (N) capability_routing_policies
```

---

## 安全特性

### 1. 认证授权
- JWT Token 认证
- 基于角色的访问控制（RBAC）
- 设备专用 Token（通过握手获取）
- 静态与本地文件：**`/packages/**`**、**`/storage/**`** 在 `SecurityConfig` 中为匿名可读（生产环境应评估是否改为鉴权或签名 URL）

### 2. API Key 安全
- API Key 使用 AES-128 加密存储
- 创建时接收明文，立即加密
- 响应中不返回密文字段
- 使用 DTO 隐藏敏感信息
- 解密后的明文不写入日志

### 3. 密码安全
- 使用 BCrypt 加密存储
- 密码哈希不返回给客户端

### 4. CORS 配置
- 支持跨域请求（开发环境允许所有来源）
- 生产环境需要配置具体允许的域名

---

## 数据库迁移

### Flyway 迁移文件

迁移脚本位于 **`src/main/resources/db/migration/`**，版本号持续演进（当前仓库已含 **V32+** 等）。主题概览：

| 阶段 | 主题示例 |
|------|----------|
| V1–V3 | 核心表、种子、索引 |
| V4–V5 | 活动绑定模板版本、设备 secret |
| V6–V8 | 提供商能力、路由策略、模板软删除、能力输入约束 |
| V9–V11 | `designer_type`、设计器草稿三张表、版本 `package_object_key` |
| V12–V15 | 系统 RBAC、会员/计价菜单与字段 |
| V17–V20 | `template_types`、默认基线包与 checksum 调整 |
| V21–V23 | 会员包/计价规则表演进 |
| V24–V32+ | 订单、账单、提现、财务兼容与索引加固、阶梯价、自定义需求等 |

完整列表与 DDL 以目录内 SQL 为准，勿依赖本文档中的旧版「仅列 V1–V8」清单。

### 数据库配置
- 数据库名：`ai_photo_booth`
- 字符集：`utf8mb4`
- 时区：`Asia/Shanghai`

---

## API 响应格式

### 统一响应格式
所有 API 使用统一的响应格式：

**成功响应**:
```json
{
  "success": true,
  "data": { ... },
  "message": "操作成功"
}
```

**错误响应**:
```json
{
  "success": false,
  "data": null,
  "message": "错误信息"
}
```

### HTTP 状态码
- `200 OK`: 成功
- `400 Bad Request`: 请求参数错误或业务逻辑错误
- `401 Unauthorized`: 未认证
- `403 Forbidden`: 无权限
- `404 Not Found`: 资源不存在
- `409 Conflict`: 资源冲突（如删除 ACTIVE 版本）
- `500 Internal Server Error`: 服务器内部错误

---

## 配置说明

### application.yml 主要配置（示例，生产用环境变量覆盖）

```yaml
spring:
  servlet:
    multipart:
      max-file-size: 128MB
      max-request-size: 128MB
  datasource:
    url: jdbc:mysql://localhost:3306/ai_photo_booth
    username: root
    password: <secret>
  jpa:
    hibernate:
      ddl-auto: validate
  flyway:
    enabled: true
    locations: classpath:db/migration

server:
  port: 8089   # 默认端口以仓库 application.yml 为准；README 中 8080 可能为旧说明

jwt:
  secret: <min-256-bits>
  expiration: 86400000

crypto:
  api-key:
    secret: <16-bytes-for-AES-128>

designer:
  storage:
    base_path: ./storage/designer
  pipeline:
    url: ${PIPELINE_URL:http://localhost:9002}

object-storage:
  type: ${OBJECT_STORAGE_TYPE:none}   # none | oss

oss:
  endpoint: ${OSS_ENDPOINT:}
  bucket-name: ${OSS_BUCKET_NAME:}
  access-key-id: ${OSS_ACCESS_KEY_ID:}
  access-key-secret: ${OSS_ACCESS_KEY_SECRET:}
  # 另有 template-package、designer-preview 等 key 前缀与签名 TTL 配置，见完整 yml
```

连接池可调：`HIKARI_MAX_LIFETIME_MS`、`HIKARI_IDLE_TIMEOUT_MS`、`HIKARI_KEEPALIVE_TIME_MS`（见 `application.yml` 注释）。

---

## 默认账号

- **管理员**: `admin@platform.com` / `admin123`
- **商家**: `owner@test.com` / `merchant123`

**注意**: 密码哈希在 seed 数据中，实际使用时应该用 BCrypt 加密。

---

## 主要特性

### 1. 模板版本管理
- 支持语义化版本号（SemVer）
- 每个模板只能有一个 ACTIVE 版本
- 支持版本激活、删除
- 模板支持软删除和恢复

### 2. 活动模板绑定
- 活动可以绑定多个模板版本
- 支持按模板版本精确绑定（不再使用模板 ID）
- 支持排序（sortOrder）
- 支持重置绑定

### 3. 设备认证
- 设备通过 deviceCode + secret 握手
- 握手成功后获取 JWT Token
- Token 验证时会检查 deviceId 匹配

### 4. AI 提供商路由
- 智能选择最合适的 AI 提供商
- 支持多级优先级策略
- 支持成本过滤
- 支持全局和商户级别的路由策略
- 自动解密并返回 API Key

### 5. 模板设计器与类型路由
- 草稿/资产/构建表与 **Save / Preview / Publish** 流水线
- **`designerStrategyKey`** 与 `template_types.strategy_key`、导出服务对齐（见专文）

### 6. 对象存储与分发
- 模板包 **multipart 上传**、**`package_object_key`** 与 OSS 可选实现
- 设计器产物与 **`/storage/**`**、`/packages/**` 静态分发策略

### 7. 系统与财务能力（持续演进）
- 系统 RBAC、会员与计价、订单/账单/积分/支付/提现等（详见 `docs/`）

### 8. 分页和搜索
- 活动列表支持分页查询
- 支持关键词搜索（name/description）
- 支持状态过滤
- 支持排序

---

## 开发规范

### 1. 代码规范
- 使用 Lombok 简化代码
- 使用 `@RequiredArgsConstructor` 进行依赖注入
- 实体类继承 `BaseEntity`（包含 id, createdAt, updatedAt）
- 使用 `@JsonIgnoreProperties` 避免序列化问题

### 2. 异常处理
- 使用统一的 `ApiResponse` 响应格式
- 自定义异常（如 `NoActiveApiKeyException`）
- Controller 层统一捕获异常并返回错误响应

### 3. 事务管理
- Service 层使用 `@Transactional` 注解
- 查询操作使用 `@Transactional(readOnly = true)`

### 4. 数据验证
- 使用 `@Valid` 注解进行请求参数验证
- 使用 Bean Validation 注解（如 `@NotNull`, `@NotBlank`）

---

## 测试

### 测试脚本
项目包含多个 PowerShell 测试脚本：
- `quick_test_admin_api.ps1` - 快速测试管理端 API
- `test_api_key_full.ps1` - API Key 完整测试
- `test_resolve_api.ps1` - Resolve API 测试
- `auto_test_complete.ps1` - 完整自动化测试

### 测试文档
- `ADMIN_CRUD_API_DOC.md` - 管理端 CRUD API 文档
- `API_KEY_TEST_GUIDE.md` - API Key 测试指南
- `RESOLVE_API_TEST_GUIDE.md` - Resolve API 测试指南
- `DEVICE_HANDSHAKE_TEST.md` - 设备握手测试
- **[TEMPLATE_DESIGNER_SPEC_CN.md](./TEMPLATE_DESIGNER_SPEC_CN.md)** - 模板设计器端到端说明

---

## 部署说明

### 启动步骤
1. 确保 MySQL 已启动并创建数据库：
   ```sql
   CREATE DATABASE IF NOT EXISTS ai_photo_booth CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

2. 修改 `application.yml` 中的数据库连接信息（如需要）

3. 启动应用：
   ```bash
   mvn spring-boot:run
   ```
   或使用 IDE 运行 `PlatformApplication.java`

4. 应用将在 `http://localhost:8089` 启动

### Swagger 文档
- Swagger UI: `http://localhost:8089/swagger-ui.html`
- API Docs: `http://localhost:8089/v3/api-docs`

---

## 待实现功能

README 中部分条目已过时；以下以 **当前代码倾向** 为准，仍可能演进：

1. ✅ JWT 过滤器（已实现）
2. ✅ 设备 token 认证（握手 + Bearer；入口 `permitAll` 策略见 `SecurityConfig` 注释）
3. ✅ 模板包上传与对象存储可选接入（multipart + OSS）
4. ✅ 模板设计器与模板类型字典（见专文）
5. ⏳ **AI Job** 全生命周期产品化（表存在，领域规则视业务而定）
6. ⏳ 支付/点数/订单等与第三方网关的完整生产闭环（表与 Admin API 已有大量实现，以 `docs/` 迁移文档为准）
7. ⏳ **`/storage/**` 匿名访问** 在生产环境的收口（鉴权、签名 URL、专用下载域）

---

## 总结

AI Photo Booth Platform 是面向照片亭业务的 **Spring Boot 单体后端**，在统一 **`ApiResponse`** 契约下提供：

1. **认证与授权**（JWT + RBAC + 设备握手 Token；商家含 `MERCHANT_STAFF`）
2. **模板全链路**（类型字典、版本与包上传、`package_object_key`、软删除、**设计器** 与 image-pipeline 预览）
3. **活动与设备**（活动-模板版本绑定、设备-活动分配、心跳与拉取模板列表）
4. **AI 提供商与 Resolve**（能力、加密 Key、全局/商户路由策略）
5. **系统管理**（用户/角色/菜单/权限、会员包、计价规则等）
6. **财务与商业化相关 API**（订单、账单、积分、支付、提现、订阅、阶梯价等，细节见 `docs/`）

建议新成员先读 **本文档** → **[TEMPLATE_DESIGNER_SPEC_CN.md](./TEMPLATE_DESIGNER_SPEC_CN.md)**（若做模板）→ 本地起服务对照 **Swagger**（`/swagger-ui.html`）与 **`db/migration`**。
