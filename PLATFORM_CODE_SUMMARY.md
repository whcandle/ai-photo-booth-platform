# AI Photo Booth Platform 平台代码总结

## 项目概述

**项目名称**: ai-photo-booth-platform  
**项目类型**: Spring Boot 后端平台服务  
**主要功能**: 为 AI 照片亭系统提供商家端、管理端和设备端的统一后端服务，包括模板管理、活动管理、设备管理、AI 提供商路由等核心功能。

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

---

## 项目架构

### 目录结构
```
src/main/java/com/mg/platform/
├── common/              # 公共组件
│   ├── BaseEntity.java          # 基础实体类（id, createdAt, updatedAt）
│   ├── dto/                     # 数据传输对象
│   ├── exception/               # 自定义异常
│   └── util/                    # 工具类
├── config/              # 配置类
│   ├── SecurityConfig.java      # Spring Security 配置
│   ├── JwtAuthenticationFilter.java  # JWT 认证过滤器
│   ├── JpaConfig.java           # JPA 配置
│   └── OpenApiConfig.java       # Swagger 配置
├── domain/              # 实体类（JPA Entity）
│   ├── User.java                # 用户
│   ├── Merchant.java            # 商家
│   ├── Device.java              # 设备
│   ├── Activity.java            # 活动
│   ├── Template.java            # 模板
│   ├── TemplateVersion.java     # 模板版本
│   ├── ActivityTemplate.java    # 活动-模板关联
│   ├── DeviceActivityAssignment.java  # 设备-活动关联
│   ├── AiJob.java               # AI 任务
│   ├── ModelProvider.java       # AI 模型提供商
│   ├── ProviderCapability.java # 提供商能力
│   ├── ProviderApiKey.java     # 提供商 API Key
│   └── CapabilityRoutingPolicy.java  # 路由策略
├── repo/                # 数据访问层（Repository）
│   └── [13个Repository接口]
├── service/             # 业务逻辑层
│   ├── AuthService.java         # 认证服务
│   ├── AdminService.java        # 管理端服务（模板管理）
│   ├── MerchantService.java    # 商家端服务（活动/设备管理）
│   ├── DeviceService.java       # 设备端服务
│   ├── ResolveService.java      # AI 提供商解析服务
│   ├── ProviderAdminService.java     # 提供商管理服务
│   └── RoutingPolicyAdminService.java # 路由策略管理服务
├── web/                 # 控制器层（REST API）
│   ├── auth/
│   │   └── AuthController.java        # 认证 API
│   ├── admin/
│   │   ├── AdminController.java       # 管理端 API（模板）
│   │   ├── ProviderAdminController.java    # 提供商管理 API
│   │   └── RoutingPolicyAdminController.java # 路由策略管理 API
│   ├── merchant/
│   │   └── MerchantController.java     # 商家端 API
│   ├── device/
│   │   └── DeviceController.java      # 设备端 API
│   └── ai/
│       └── ResolveController.java      # AI 解析 API
└── util/                # 工具类
    ├── EncryptApiKeyTool.java   # API Key 加密工具
    ├── PasswordGenerator.java   # 密码生成工具
    └── SimpleEncryptTool.java   # 简单加密工具
```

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

#### 安全配置
- 公开接口：`/api/v1/auth/**`, `/api/v1/device/**`, `/api/v1/ai/**`
- 管理端：需要 `ADMIN` 角色
- 商家端：需要 `ADMIN` 或 `MERCHANT_OWNER` 角色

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
  - modelProvider, modelName
  - paramsSchemaJson, contentJson
  - coverUrl
  - deletedAt (软删除)

- **TemplateVersion**: 模板版本
  - templateId (FK)
  - versionSemver (语义化版本号)
  - packageUrl (模板包下载地址)
  - status (ACTIVE/INACTIVE)
  - 每个模板只能有一个 ACTIVE 版本

#### API
- `GET /api/v1/admin/templates` - 获取模板列表（支持 includeDeleted）
- `GET /api/v1/admin/templates/{id}` - 获取模板详情
- `POST /api/v1/admin/templates` - 创建模板
- `POST /api/v1/admin/templates/{id}/delete` - 软删除模板
- `POST /api/v1/admin/templates/{id}/restore` - 恢复模板
- `GET /api/v1/admin/templates/{templateId}/versions` - 获取版本列表
- `POST /api/v1/admin/templates/{templateId}/versions` - 创建版本
- `PUT /api/v1/admin/templates/{templateId}/versions/{versionId}` - 更新版本
- `DELETE /api/v1/admin/templates/{templateId}/versions/{versionId}` - 删除版本
- `POST /api/v1/admin/templates/{templateId}/versions/{versionId}/activate` - 激活版本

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

## 数据模型

### 核心表结构

#### 用户和商家
- `users` - 用户表（支持平台管理员和商家用户）
- `merchants` - 商家表

#### 模板系统
- `templates` - 模板主表（支持软删除）
- `template_versions` - 模板版本表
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

#### 其他
- `ai_jobs` - AI 任务表
- `membership_plans` - 会员计划表
- `merchant_subscriptions` - 商家订阅表
- `payments` - 支付表
- `points_ledger` - 积分账本表

### 关系图
```
merchants (1) ──< (N) users
merchants (1) ──< (N) activities
merchants (1) ──< (N) devices
activities (1) ──< (N) activity_templates ──> (N) template_versions ──> (1) templates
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
- `V1__core.sql` - 核心表结构
- `V2__seed.sql` - 初始种子数据
- `V3__indexes.sql` - 索引和约束
- `V4__activity_templates_bind_template_version.sql` - 活动模板绑定模板版本
- `V5__add_device_secret.sql` - 添加设备密钥字段
- `V6__provider_capabilities_and_routing_policies.sql` - AI 提供商能力表
- `V7__templates_soft_delete.sql` - 模板软删除
- `V8__provider_capabilities_input_constraints.sql` - 提供商能力输入约束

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

### application.yml 主要配置

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/ai_photo_booth
    username: root
    password: 1
  jpa:
    hibernate:
      ddl-auto: validate
  flyway:
    enabled: true
    locations: classpath:db/migration

server:
  port: 8089

jwt:
  secret: your-secret-key-change-this-in-production-min-256-bits
  expiration: 86400000  # 24 hours

crypto:
  api-key:
    secret: default-secret-key-16  # 生产环境必须修改
```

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

### 5. 分页和搜索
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

根据 README.md，以下功能待实现：
1. ✅ JWT 过滤器（已实现）
2. ✅ 设备 token 认证（已实现）
3. ⏳ AI Job 创建和查询
4. ⏳ 支付和点数系统
5. ⏳ 文件上传和存储

---

## 总结

AI Photo Booth Platform 是一个功能完整的 Spring Boot 后端平台，提供了：

1. **完整的用户认证和授权系统**（JWT + RBAC）
2. **模板管理系统**（支持版本管理和软删除）
3. **活动管理系统**（支持模板绑定和设备绑定）
4. **设备管理系统**（支持握手认证和心跳）
5. **AI 提供商管理系统**（支持能力配置、API Key 管理、路由策略）
6. **智能 AI 解析服务**（支持多级优先级和成本过滤）

系统采用分层架构，代码结构清晰，易于维护和扩展。所有 API 使用统一的响应格式，便于前端集成。
