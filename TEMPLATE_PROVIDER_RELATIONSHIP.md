# 模板（Template）与 AI 提供商（Providers）的关系说明

## 概述

模板（Template）和 AI 提供商（ModelProvider）在系统中是**松耦合**的关系，它们之间没有强制的外键关联。

---

## 关系分析

### 1. 数据库层面的关系

#### Template 表中的字段
```sql
CREATE TABLE templates (
  ...
  model_provider   VARCHAR(64) NULL,    -- 字符串字段，不是外键
  model_name       VARCHAR(128) NULL,  -- 字符串字段，不是外键
  ...
)
```

**关键点**：
- `model_provider` 和 `model_name` 是**字符串字段**，不是外键（FK）
- 这些字段是**可选的**（允许 NULL）
- 它们只是**元数据**，用于记录模板设计时使用的 AI 提供商信息

#### ModelProvider 表
```sql
CREATE TABLE model_providers (
  id    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code  VARCHAR(64) NOT NULL UNIQUE,  -- 如 "aliyun", "volc"
  name  VARCHAR(128) NOT NULL,
  status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
  ...
)
```

**关键点**：
- `model_providers` 是独立的表
- 通过 `code` 字段标识提供商（如 "aliyun", "volc"）
- 与 `templates` 表**没有外键关联**

---

### 2. 代码层面的关系

#### Template 实体类
```java
@Entity
@Table(name = "templates")
public class Template extends BaseEntity {
    @Column(length = 64)
    private String modelProvider;  // 字符串字段，不是关联
    
    @Column(length = 128)
    private String modelName;      // 字符串字段，不是关联
    ...
}
```

#### 实际的路由逻辑（ResolveService）

**重要**：实际运行时，AI 提供商的选择**不依赖** Template 中的 `modelProvider` 字段！

```java
public AiResolveResponse resolve(AiResolveRequest request) {
    // 1. 根据 capability（能力名称）查询提供商能力
    List<ProviderCapability> capabilities = capabilityRepository
            .findByCapabilityAndStatusOrderByPriorityAsc(
                request.getCapability(),  // 使用 capability，不是 templateCode
                "ACTIVE"
            );
    
    // 2. 根据优先级策略排序（request prefer > merchant policy > global policy > priority）
    // 3. 选择第一个可用的提供商
    // ...
}
```

**关键点**：
- ResolveService 使用 `capability`（能力名称，如 "segmentation", "img2img"）来选择提供商
- **不使用** `templateCode` 或 Template 中的 `modelProvider` 字段
- 提供商选择是**动态的**，基于能力名称和路由策略

---

## 关系图

```
┌─────────────────┐
│   Template      │
│                 │
│ modelProvider   │  (字符串字段，元数据)
│ modelName       │  (字符串字段，元数据)
│                 │
│  ❌ 无外键关联   │
└─────────────────┘
         │
         │ (松耦合)
         │
         ▼
┌─────────────────┐
│ ModelProvider   │
│                 │
│ code: "aliyun"  │
│ code: "volc"    │
│                 │
└─────────────────┘
         │
         │ (一对多)
         ▼
┌─────────────────┐
│ProviderCapability│
│                 │
│ capability      │  ← 实际路由使用这个
│ priority        │
│ endpoint        │
└─────────────────┘
```

---

## 设计意图

### Template.modelProvider 的作用

1. **元数据记录**
   - 记录模板设计时使用的 AI 提供商信息
   - 用于文档、展示、统计等目的
   - **不影响实际运行时的提供商选择**

2. **历史记录**
   - 记录模板最初设计时使用的提供商
   - 即使后续路由策略改变，也能追溯历史

3. **可选字段**
   - 允许为 NULL，因为不是必需的
   - 某些模板可能不需要特定的 AI 提供商

### 实际运行时的提供商选择

实际运行时，提供商选择流程：

```
1. 客户端调用 Resolve API，传入：
   - capability: "segmentation"  (必需)
   - templateCode: "template_001"  (可选，但未使用)
   - merchantCode: "merchant_001"  (可选)
   - prefer: ["aliyun", "volc"]  (可选)

2. ResolveService 根据 capability 查询 ProviderCapability

3. 根据优先级策略排序：
   - 请求中的 prefer（最高优先级）
   - 商户级别的路由策略
   - 全局路由策略
   - ProviderCapability.priority（数值越小优先级越高）

4. 选择第一个可用的提供商

5. 返回提供商信息（providerCode, endpoint, auth, params）
```

**关键**：整个流程中，**不使用** Template 中的 `modelProvider` 字段！

---

## 使用场景示例

### 场景 1：模板设计时记录提供商

```java
// 创建模板时，可以记录设计时使用的提供商（可选）
Template template = new Template();
template.setCode("template_001");
template.setName("背景替换模板");
template.setModelProvider("aliyun");  // 元数据：设计时使用阿里云
template.setModelName("segmentation-v1");
// ...
```

### 场景 2：运行时动态选择提供商

```json
// 客户端调用 Resolve API
POST /api/v1/ai/resolve
{
  "capability": "segmentation",  // 使用能力名称
  "templateCode": "template_001",  // 可选，但未使用
  "merchantCode": "merchant_001",
  "prefer": ["volc"]  // 实际运行时可能选择火山引擎
}

// 响应
{
  "direct": {
    "providerCode": "volc",  // 可能和 Template.modelProvider 不同！
    "endpoint": "https://api.volc.com/v1/segmentation",
    ...
  }
}
```

**注意**：即使 Template.modelProvider 是 "aliyun"，实际运行时可能选择 "volc"！

---

## 总结

### 关系特点

1. **松耦合**
   - Template 和 ModelProvider 没有外键关联
   - Template.modelProvider 只是字符串字段（元数据）

2. **动态路由**
   - 实际运行时，提供商选择基于 `capability` 和路由策略
   - 不依赖 Template 中的 `modelProvider` 字段

3. **设计意图**
   - Template.modelProvider：记录设计时的元数据
   - ResolveService：运行时动态选择提供商

### 为什么这样设计？

1. **灵活性**
   - 允许同一个模板在不同场景下使用不同的提供商
   - 支持 A/B 测试、成本优化、故障转移等场景

2. **解耦**
   - 模板设计和提供商选择分离
   - 可以独立管理模板和提供商

3. **可扩展性**
   - 新增提供商不需要修改模板
   - 路由策略可以动态调整

---

## 相关代码位置

### Template 实体
- `src/main/java/com/mg/platform/domain/Template.java`
- 字段：`modelProvider`, `modelName`（字符串字段）

### ModelProvider 实体
- `src/main/java/com/mg/platform/domain/ModelProvider.java`
- 字段：`code`, `name`, `status`

### ProviderCapability 实体
- `src/main/java/com/mg/platform/domain/ProviderCapability.java`
- 字段：`capability`, `priority`, `endpoint`（实际路由使用）

### ResolveService
- `src/main/java/com/mg/platform/service/ResolveService.java`
- 方法：`resolve(AiResolveRequest request)`
- 使用 `capability` 选择提供商，不使用 `templateCode`

### Resolve API
- `src/main/java/com/mg/platform/web/ai/ResolveController.java`
- 端点：`POST /api/v1/ai/resolve`

---

## 常见问题

### Q1: Template.modelProvider 和实际使用的提供商不一致怎么办？

**A**: 这是**正常现象**！
- Template.modelProvider 只是元数据，记录设计时的信息
- 实际运行时，ResolveService 会根据 capability 和路由策略动态选择提供商
- 两者可以不一致，这是设计的灵活性

### Q2: 如何让模板固定使用某个提供商？

**A**: 可以通过以下方式：
1. 在 Resolve API 请求中指定 `prefer: ["provider_code"]`
2. 为商户创建路由策略，指定 `preferProvidersJson: ["provider_code"]`
3. 调整 ProviderCapability 的 `priority`，让目标提供商优先级最高

### Q3: templateCode 在 Resolve API 中有什么用？

**A**: 目前 `templateCode` 在 ResolveService 中**未被使用**！
- 它只是作为可选参数传递
- 可能是为了未来扩展（如根据模板配置选择提供商）
- 当前实际路由只使用 `capability` 字段

---

## 建议

### 如果需要在模板层面关联提供商

如果需要让模板和提供商有更强的关联，可以考虑：

1. **方案 1：在 TemplateVersion 中添加 capability 字段**
   ```sql
   ALTER TABLE template_versions 
   ADD COLUMN required_capability VARCHAR(64) NULL;
   ```
   - 记录模板版本需要的能力
   - 但提供商选择仍然由 ResolveService 动态决定

2. **方案 2：在 ResolveService 中使用 templateCode**
   - 根据 templateCode 查询 Template
   - 如果 Template.modelProvider 有值，可以作为 prefer 的参考
   - 但优先级仍然遵循：request prefer > merchant policy > global policy > priority

3. **方案 3：保持现状（推荐）**
   - Template.modelProvider 作为元数据
   - 实际路由由 ResolveService 根据 capability 动态决定
   - 保持灵活性和解耦
