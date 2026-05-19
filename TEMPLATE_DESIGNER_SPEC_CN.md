---
alwaysApply: false
---

## 模板设计器（Template Designer）技术说明（中文）

### 1. 概览（Overview）

本文档总结了在 **AI Photo Booth Platform** 中围绕模板设计器（Template Designer）所做的设计与实现工作，核心围绕：

- 在 `templates` 表中增加 `designer_type` 字段，以及与 **`template_types.strategy_key`** 对齐的 API 字段 **`designerStrategyKey`**（导出与 Console UI 的策略键）；
- 完整的 **Draft → Preview → Publish** 草稿/设计/发布流程，以及 **`TemplateDraftAdminController`** 提供的草稿查询与恢复；
- 针对两种典型导出策略（与 `exportZip` 分支一致）：
  - `ID_PHOTO_V1`
  - `STYLE_PORTRAIT_V1`

内容主要包括：

- 业务逻辑（Business Logic）：两种 Designer 分别要支持什么功能；
- 数据模型（Data Model）：数据库结构变更与对应实体；
- 后端架构（Backend Architecture）：Service / Controller / 导出流水线 / 与 image-pipeline 的集成；
- 前端架构与交互（Frontend Architecture & UX）：Admin Console 页面、Fabric 画布、Adapter；
- 与 image-pipeline 的集成：预览与最终发布的整体流程；
- 技术栈与后续扩展点。

---

### 2. 业务逻辑（Business Logic）

#### 2.1 目标

允许平台管理员（Platform Admin）在 Web 管理后台中，以更直观的方式针对不同类型的模板进行设计与迭代：

- **ID_PHOTO_V1**：证件照风格模板
  - 需要支持布局（layout）与抠图（segmentation）相关配置；
  - 在画布中可视化编辑合成区域（例如人像区域）；
  - 控制 Segmentation 的 provider 选择、timeout、feather 等参数。

- **STYLE_PORTRAIT_V1**：风格化肖像（Style Portrait）模板
  - 基于 B_IMG2IMG 流水线；
  - 支持多个 AI Variants（变体），每个变体有独立的 Prompt、Style Image 集合、参数（size、watermark、n 等）；
  - Style Images 通过上传并绑定到 rules.ai.variants[*].styleImages。

整体开发流程需要支持：

1. 从已有的 `template_versions`（基准版本）创建一个 **草稿（Draft）**；
2. 在草稿上上传所需资产（背景图 / 风格图等）；
3. 编辑设计器特有的配置（布局 / segmentation / variants 等），并以 JSON 形式保存到 `editor_state_json` 中；
4. 通过 image-pipeline 生成 **预览图片（Preview）**；
5. 将最终产物导出为 ZIP 并写入新的 `template_versions` 记录（可选自动激活该版本）。

---

### 3. 数据模型（Data Model）变更

#### 3.1 `templates` 表增加 `designer_type`

**Flyway 迁移**：`V9__templates_designer_type.sql`

```sql
ALTER TABLE templates
  ADD COLUMN designer_type VARCHAR(32) NOT NULL DEFAULT 'GENERIC_V1' AFTER type;
```

**JPA 实体**：`Template.java`

```java
@Column(name = "designer_type", nullable = false, length = 32)
private String designerType = "GENERIC_V1"; // ID_PHOTO_V1 / STYLE_PORTRAIT_V1 / GENERIC_V1
```

**创建模板 API DTO**：`AdminService.CreateTemplateRequest`

```java
@Data
public static class CreateTemplateRequest {
    private String code;
    private String name;
    private String description;
    private String type;
    private String designerType;
    private String contentJson;
    private String coverUrl;
}
```

**创建逻辑**：`AdminService.createTemplate(...)`

```java
template.setDesignerType(
    request.getDesignerType() != null ? request.getDesignerType() : "GENERIC_V1"
);
```

所有返回 `Template` 的模板列表/详情 API 会自动携带 `designerType` 字段。

单条模板详情（如 `GET /api/v1/admin/templates/{id}`）在序列化时还会填充 **`designerStrategyKey`**（`Template` 实体上为 `@Transient`，不落库）：由当前 `designerType` 对应的 **`template_types.strategy_key`** 经 **`TemplateTypeRegistry`** 解析得到，与 **`TemplateDesignerExportService#exportZip`** 的分支键一致。Admin Console 的 **`DesignerEditor.vue`** 应以 **`designerStrategyKey`** 驱动区块显隐与 `formState` 规范化；路由参数 **`designerType`** 主要用于展示与创建草稿时的 **`editorType`** 入参。若二者语义不一致，以接口返回的 **`designerStrategyKey`** 为准。模板类型管理页（`TemplateTypes.vue`）可维护 **`designerSchemaKey`** 等元数据，与具体导出逻辑解耦程度以代码为准。

#### 3.2 草稿相关三张表

**Flyway 迁移**：`V10__template_drafts_tables.sql`

##### 3.2.1 `template_drafts`

- 作用：记录按模板及基础版本（base_version）维度的设计草稿。

字段：

- `id`：主键；
- `template_id`：外键 → `templates.id`；
- `base_version_id`：外键 → `template_versions.id`，可空；
- `editor_type`：`VARCHAR(32)`，例如 `ID_PHOTO_V1` / `STYLE_PORTRAIT_V1`；
- `schema_version`：`VARCHAR(32)`，用于未来兼容多版本 editor schema；
- `editor_state_json`：`LONGTEXT`，存储核心草稿数据（见 4.1）；
- `status`：`VARCHAR(32)`，默认 `DRAFT`；
- `created_at` / `updated_at`；
- 索引：`template_id` / `updated_at` / `status`。

**实体**：`TemplateDraft.java`（继承 `BaseEntity`）。

##### 3.2.2 `template_draft_assets`

- 作用：存储与 draft 绑定的上传资产（背景图、风格图等）。

字段：

- `id`：主键；
- `draft_id`：外键 → `template_drafts.id`；
- `storage_url`：`VARCHAR(512)`，如 `/storage/designer/assets/{draftId}/{fileName}`；
- `sha256`：`VARCHAR(64)`；
- `meta_json`：`JSON`，可空；
- `created_at` / `updated_at`；
- 索引：`draft_id` / `updated_at`。

**实体**：`TemplateDraftAsset.java`。

##### 3.2.3 `template_builds`

- 作用：记录模板通过 Designer 导出的构建（Build）历史。

字段：

- `id`：主键；
- `draft_id`：外键 → `template_drafts.id`；
- `version_semver`：`VARCHAR(32)`；
- `output_zip_url`：`VARCHAR(512)`；
- `checksum_sha256`：`VARCHAR(64)`；
- `build_log_json`：`LONGTEXT`，可空；
- `status`：`VARCHAR(32)`，默认 `PENDING`，当前用作 `SUCCESS`；
- `created_at` / `updated_at`；
- 索引：`draft_id` / `updated_at` / `status`。

**实体**：`TemplateBuild.java`。

**对应 Repository：**

- `TemplateDraftRepository`
- `TemplateDraftAssetRepository`
- `TemplateBuildRepository`

---

### 4. 后端架构（Backend Architecture）

#### 4.1 技术栈

- 语言：Java 17  
- 框架：Spring Boot 3.3.x，Spring Web，Spring Data JPA  
- 数据库：MySQL 8 + Flyway  
- 安全：Spring Security + JWT（`SecurityConfig`）  
- HTTP 客户端：`RestTemplate`（通过 `RestTemplateConfig` 注入 Bean）  
- JSON：Jackson `ObjectMapper`  

#### 4.2 主要组件

##### 4.2.1 `TemplateDesignerController`

路径前缀：`/api/v1/admin/designer` （经 `SecurityConfig` 限定，仅 `ADMIN` 角色访问）。

**草稿相关：**

- `POST /drafts`
  - 使用 `TemplateDesignerService.CreateDraftRequest` 创建草稿；
- `GET /drafts/{id}`
  - 返回 `TemplateDraft`；
- `PUT /drafts/{id}`
  - 更新 `editor_state_json` / `status` 等。

**资产上传：**

- `POST /drafts/{id}/assets`
  - multipart 上传文件；
- `GET /drafts/{id}/assets`
  - 返回草稿下所有资产。

**预览：**

- `POST /drafts/{id}/preview`
  - 调用 `TemplateDesignerService.previewDraft`；
  - 根据 draft + baseVersion.packageUrl 走导出流水线和 image-pipeline；
  - 返回 `previewUrl`。

**发布：**

- `POST /drafts/{id}/publish`
  - 请求体：`{ versionSemver, activate }`；
  - 调用 `TemplateDesignerService.publishDraft` 完成导出 / 写 `template_builds` / 写 `template_versions` / 可选激活。

所有接口返回统一封装 `ApiResponse<T>`。

##### 4.2.1.1 `TemplateDraftAdminController`

与 `TemplateDesignerController` **同前缀** `/api/v1/admin/designer`，通过 **Query 与路径** 与 `GET /drafts/{id}` 区分。

**草稿查询（用于恢复编辑、只读页「克隆」前取 `PUBLISHED` 快照等）：**

- `GET /drafts?templateId={}&baseVersionId={}&status=`
  - 查询指定模板 + 基线版本下、指定 **`status`** 的 **最新一条** 草稿摘要（`DesignerDraftResumeDto`，无匹配时 `data` 为 `null`）。默认 `status=DRAFT`。`status=PUBLISHED` 时可取该基线下最近一次发布快照中的 `editorStateJson`。
- `GET /drafts/latest-by-template?templateId={}&status=`
  - 同模板下指定 **`status`** 的 **最新一条**（**不按** `baseVersionId` 过滤）。当「模板 + 基线 + PUBLISHED」查不到快照时，前端可 **回退** 调用此接口（例如发布后草稿仍关联旧 `base_version_id` 的场景）。默认 `status=PUBLISHED`。

##### 4.2.2 `TemplateDesignerService`

职责：

- Draft CRUD；
- Draft Asset 上传与查询；
- **预览流程**（Step D）；
- **发布流程**（Step E）；
- 辅助生成运行时文件（在早期实现中，用于 manifest/rules/flow 生成）。

关键方法：

- `createDraft(CreateDraftRequest)`  
- `updateDraft(Long id, UpdateDraftRequest)`  
- `uploadAsset(Long draftId, MultipartFile file)`  
- `listAssets(Long draftId)`  
- `previewDraft(Long draftId)`  
- `publishDraft(Long draftId, PublishRequest)`  

##### 4.2.3 Draft Editor State（`editor_state_json`）

约定结构：

```json
{
  "fabricJson": { ... },
  "formState": { ... },   // ID_PHOTO_V1 / STYLE_PORTRAIT_V1 各自使用
  "schemaVersion": "1.0.0"
}
```

- **ID_PHOTO_V1** 使用的字段：
  - `formState.output`
  - `formState.compose`
  - `formState.background`
  - `formState.layout`：`{ x, y, w, h }`，0–1 归一化坐标；
  - `formState.segmentation`：`{ enabled, prefer[], timeoutMs, featherPx }`。

- **STYLE_PORTRAIT_V1** 使用的字段：
  - `formState.ai.variants[]`：
    - `name`, `prompt`
    - `styleImage` 或 `styleImages[]`：风格图引用（可以是 `draftAsset://id`、`/storage/...` 或 http(s) URL）
    - `parameters`：`{ size, watermark, enable_interleave, n }`。

##### 4.2.4 `DraftAssetsResolver`

`DraftAssetsResolver.resolve(String ref)`：

- 若 `ref` 形如 `draftAsset://{id}`：
  - 通过 `TemplateDraftAssetRepository` 查询 `TemplateDraftAsset`；
  - 使用其 `storageUrl` 继续处理。

- 若 `ref` 为直接 URL：
  - 如果以 `/storage/designer/` 开头：
    - 映射到 `${designer.storage.base-path}/...`；
  - 否则视作文件路径；
  - 如果以 `http://` 或 `https://` 开头：
    - 使用 `RestTemplate` 下载；

- 安全限制：
  - 本地与 HTTP 的大小限制为 **20MB**；
  - 超过大小或 IO/HTTP 出错时抛出 `IOException`。

##### 4.2.5 `ZipUtil`

`ZipUtil.mergeZip(byte[] baseZipBytes, Map<String, byte[]> overrides, List<String> deletePrefixes)`：

- 用 `ZipInputStream` 遍历 `baseZipBytes` 中的 Entry：
  - 使用 `isSafeEntryName` 做 ZipSlip 防护：
    - 不允许绝对路径（以 `/` 或 `\` 开头）；
    - 不允许包含 `".."` 段；
  - 若 entry.name 在 `overrides.keySet()` 中 → 跳过；
  - 若 entry.name 以任一 `deletePrefixes` 前缀开头 → 跳过；
  - 否则将原 entry 内容拷贝到输出 `ZipOutputStream`。

- 遍历 `overrides`：
  - 对每个安全的路径写入一个新的 `ZipEntry` 和对应 `byte[]`。

- 最终返回合并后的 `outZipBytes`。

##### 4.2.6 `TemplateDesignerExportService`（Adapter 核心）

入口：

```java
public byte[] exportZip(
    String editorType,
    String templateCode,
    String versionSemver,
    byte[] baseZipBytes,
    String editorStateJson
)
```

- 根据 `editorType` 分发（通常与草稿表 **`editor_type`** 及 **`template_types.strategy_key`** 一致）：
  - `"ID_PHOTO_V1"` → `exportIdPhotoV1(...)`
  - `"STYLE_PORTRAIT_V1"` → `exportStylePortraitV1(...)`
  - 其他类型：直接返回 `baseZipBytes`。

**说明**：新增策略时，应同时扩展 **`TemplateTypeRegistry` / `TemplateTypeRoutingService`**（或等价路由）与上述 `exportZip` 分支，并在 Console **`DesignerEditor`** 的策略配置中增加 UI 与 `formState` 形状。

###### 4.2.6.1 公共 Manifest 基础结构

`buildBaseManifest(templateCode, versionSemver)`：

- `manifestVersion = 1`；
- `templateCode` / `versionSemver`；
- `assets`：
  - `basePath = "assets"`；
  - `rules = "rules.json"`；
  - `flow = "flow.json"`；
- `output`：常量默认 `1024x1024 png`；
- `compose`：默认 `background = "bg.png"`，空 `photos` / `stickers`。

###### 4.2.6.2 ID_PHOTO_V1 Adapter

`exportIdPhotoV1`：

1. 生成 `manifest.json`：使用 `buildBaseManifest`。
2. 生成 `rules.json`：
   - `pipelineMode = "C_CUTOUT_COMPOSE"`；
   - `segmentation`：
     - `enabled`、`prefer[]`、`timeoutMs`、`featherPx`；
     - 若 `formState.segmentation` 不存在，则使用默认值。
3. 背景图：
   - 从 `formState.background.ref` / `assetRef` + `ext` 解析；
   - `bgBytes = draftAssetsResolver.resolve(ref)`；
   - 写入 `assets/bg.{ext}`；
   - `deletePrefixes.add("assets/bg")` 用于删除 base ZIP 中的 `assets/bg.*`。
4. 最终调用 `ZipUtil.mergeZip`。

###### 4.2.6.3 STYLE_PORTRAIT_V1 Adapter

`exportStylePortraitV1`：

1. 同样使用 `buildBaseManifest` 覆盖 `manifest.json`。
2. 构建 `rules.json`：
   - `pipelineMode = "B_IMG2IMG"`；
   - `ai.timeoutMs = 30000`；
   - 遍历 `formState.ai.variants[]`，生成：
     - `name`, `prompt`；
     - `styleImages[]`：
       - 支持 `styleImages` 数组或单个 `styleImage`；
       - 每个 ref 经 `draftAssetsResolver.resolve` 读出 bytes；
       - 写入 `assets/styles/variant{idx}_{imgIdx}.png`，并将该路径写入 `rules.ai.variants[].styleImages`；
     - `parameters`：`size / watermark / enable_interleave / n`，带默认值。
3. 将 `rules.json` 写入 `overrides`；
4. `deletePrefixes.add("assets/styles/")` 以删除 base ZIP 中旧的 `styles` 目录；
5. 使用 `ZipUtil.mergeZip` 得到最终 `outZipBytes`。

---

### 5. 预览与发布流程

#### 5.1 预览（Preview，Step D）

**接口**：`POST /api/v1/admin/designer/drafts/{id}/preview`  
**Service**：`TemplateDesignerService.previewDraft(Long draftId)`

流程：

1. 根据 `draftId` 查询 `TemplateDraft`，确保存在且 `baseVersion.packageUrl` 不为空；
2. 使用 `downloadBaseZip(packageUrl)` 下载 base ZIP 字节；
3. 调用 `exportService.exportZip(editorType, templateCode, "preview-{draftId}", baseZipBytes, editorStateJson)` 生成 `outZipBytes`；
4. 使用 `saveZipBytesToStorage` 将 `outZipBytes` 写入 `${designer.storage.base-path}/builds/tpl_{code}_preview-{draftId}.zip`；
5. 使用 `uploadZipToStorage` 暴露该 ZIP 为 `packageUrl`，例如 `/storage/designer/builds/tpl_xxx_preview-{draftId}.zip`；
6. 通过 `calculateSHA256` 计算 `checksumSha256`；
7. 使用 `callPipelinePreview(...)` 调用 image-pipeline `/pipeline/v2/process`：
   - 传入 `templateCode / versionSemver / downloadUrl / checksumSha256 / rawPath`；
   - 从响应中读取 `outputs.previewUrl`，若为相对路径则补上 `pipelineBaseUrl` 前缀；
8. 返回 `PreviewResponse(previewUrl)` 给前端。

#### 5.2 发布（Publish，Step E）

**接口**：`POST /api/v1/admin/designer/drafts/{id}/publish`  
**请求体**：`{ "versionSemver": "x.y.z", "activate": true/false }`  
**Service**：`TemplateDesignerService.publishDraft(Long draftId, PublishRequest request)`

流程：

1. 校验 `draft` 存在且具有 `baseVersion.packageUrl`；
2. 调用 `downloadBaseZip` 下载 base ZIP；
3. 使用 `exportService.exportZip(editorType, templateCode, versionSemver, baseZipBytes, editorStateJson)` 生成 `outZipBytes`；
4. 使用 `saveZipBytesToStorage` 将 ZIP 写入本地 `${designer.storage.base-path}/builds/tpl_{code}_{versionSemver}.zip`；
5. 使用 `uploadZipToStorage` 暴露为 `zipUrl = /storage/designer/builds/...`；
6. 用 `calculateSHA256` 计算 `sha256`；
7. 写入 `template_builds`：
   - `draft` / `versionSemver` / `outputZipUrl` / `checksumSha256` / `status=SUCCESS`；
8. 写入 `template_versions`：
   - `template` = `draft.getTemplate()`；
   - `version` = `versionSemver`；
   - `packageUrl` = `zipUrl`；
   - `checksum` = `sha256`；
   - `manifestJson` = `generateManifestJsonForVersion(draft, versionSemver)`；
   - `status` = `"INACTIVE"`；
9. 若 `activate == true`，调用已有的 `adminService.activateTemplateVersion(templateId, versionId)`：
   - 该逻辑会将所有版本设为 `INACTIVE`，仅目标版本 `ACTIVE`；
10. 更新 `draft.status = "PUBLISHED"` 并保存；
11. 返回 `PublishResponse(buildId, versionId, zipUrl, sha256)` 给前端。

---

### 6. 前端架构（Admin Console）

#### 6.1 技术栈

- Vue 3 + Vite
- Element Plus
- Vue Router 4
- Pinia
- Fabric.js v6

#### 6.2 路由与菜单

路由文件：`src/router/index.js`

新增路由：

```js
{
  path: '/admin',
  component: () => import('../layouts/AdminLayout.vue'),
  children: [
    { path: 'designer', name: 'AdminDesigner', component: () => import('../pages/admin/Designer.vue') },
    { path: 'designer/:designerType/:templateId/:versionId', name: 'AdminDesignerEditor', component: () => import('../pages/admin/DesignerEditor.vue') }
  ]
}
```

菜单（`AdminLayout.vue`）：

- 增加 `Template Designer` 菜单项指向 `/admin/designer`；
- `activeMenu` 逻辑增加对 `/admin/designer` 前缀的处理。

#### 6.3 页面结构

##### 6.3.1 `Templates.vue`

- 创建模板弹窗中 **`Designer Type`** 下拉选项来自后端 **`template_types`** 列表（仅 **`enabled=true`** 的类型），选项值为类型的 **`code`**；若列表为空则提示无法创建。
- `newTemplate.designerType` 默认取列表首项的 `code`（无固定写死为 `GENERIC_V1` 的要求，以接口返回为准）。
- 模板列表可从封面/操作进入设计器：使用模板当前 **`designerType`** 与目标版本 id（通常优先 **ACTIVE**，否则取最新一条版本）。

##### 6.3.2 `Designer.vue`

路径：`/admin/designer`。

- 左侧：模板列表（`code / name / designerType`）；
- 右侧：选中模板的版本列表（调用 `getTemplateVersions`）；
- 点击某个版本：跳转至 `/admin/designer/{designerType}/{templateId}/{versionId}`。

##### 6.3.3 `DesignerEditor.vue`

路径：`/admin/designer/:designerType/:templateId/:versionId`。

职责：

- 初始化时加载模板与版本信息；从 **`getTemplate`** 读取 **`designerStrategyKey`**，用于 **`formState` 规范化、画布与 Info Panel 区块显隐**（路由上的 **`designerType`** 仅作展示与草稿 **`editorType`** 的默认来源）。
- 草稿恢复：优先调用 **`listDesignerDrafts`**（`GET .../designer/drafts?templateId&baseVersionId&status=DRAFT`）复用未发布草稿；必要时 **`listLatestDesignerDraftByTemplate`** 回退；已发布 ACTIVE 版本可 **只读** 浏览，通过 **「克隆到草稿」** 再写入新草稿。
- 调用 **`createDraft`** 创建新草稿时传入 `templateId / baseVersionId / editorType / schemaVersion / editorStateJson`。
- 维护 `draftId`；
- 渲染：
  - 信息面板（Template Code / Designer Type / **`designerStrategyKey`** / Version / Status / Draft ID）；
  - 顶部操作按钮：`Save / Preview / Publish`（只读模式下禁用，仅 **克隆** 可用）；
  - 中部 Fabric 画布（**`ID_PHOTO_V1`** 策略下支持拖拽缩放矩形表示 layout 区域）；
  - 左侧 Info Panel 中根据 **`designerStrategyKey`** 渲染不同配置面板：
    - **`ID_PHOTO_V1`**：Segmentation、背景等；
    - **`STYLE_PORTRAIT_V1`**：Variants 列表及其参数；Style Image 上传。

关键行为：

- **Save**：

```js
const state = {
  fabricJson: canvas.toJSON(),
  formState: formState.value,
  schemaVersion: schemaVersion.value
}
await updateDraft(draftId, { editorStateJson: JSON.stringify(state), status: 'DRAFT' })
```

- **Preview**：
  - 先保存 Draft；
  - 调用 `previewDraft(draftId)`；
  - 从响应中读取 `previewUrl` 并展示在模态框中，支持刷新按钮触发再次预览。

- **Publish**：
  - 先保存 Draft；
  - 调用 `publishDraft(draftId, { versionSemver, activate: true })`；
  - 成功后跳转到 `/admin/templates/{templateId}` 并提示用户。

Adapter 行为：

- **ID_PHOTO_V1**：
  - 若 `currentVersion.manifestJson` 存在：
    - 解析后将 `output / compose / background / layout / segmentation` 写入 `formState`；
  - 画布：
    - 根据 `layout` 初始化矩形位置与尺寸；
    - 在拖拽/缩放完成事件中更新 `formState.layout`。

- **STYLE_PORTRAIT_V1**：
  - 若 `manifest.rules.ai.variants` 存在：
    - 映射为 `formState.ai.variants`；
  - Info Panel 提供：
    - Variants 列表的增删改排；
    - 每个 Variant 的 Prompt / StyleImage / Params 编辑；
    - StyleImage 文件上传后，通过 `uploadDraftAsset` 上传到后端，并将 `assets/styles/{filename}` 写入 `variant.styleImage`，与后端导出逻辑一致。

##### 6.3.4 前端 API 封装与契约（`ai-photo-booth-web-console`）

- **`src/api/admin.js`**：`createDraft`、`updateDraft`、`uploadDraftAsset`、`previewDraft`（建议超时 **120s**）、`publishDraft`（建议超时 **180s**）、`listDesignerDrafts`、`listLatestDesignerDraftByTemplate`、`getTemplate`、`getTemplateDefaultBaselineManifest` 等。
- **资产引用**：上传后应使用平台可解析的 **`/storage/designer/...`** 或 **`draftAsset://{id}`**，与 **`DraftAssetsResolver`** 一致。
- **ZIP 内相对路径**：`rules.json` 中的 `assets/styles/...` 等为包内路径，**不能**当作相对浏览器当前路由（如 `/admin/designer/...`）拼成 URL；展示风格图等时需使用存储 URL 或专门解析逻辑（见 `DesignerEditor.vue` 内注释与辅助函数）。
- **无包不可预览/发布**：基线版本无 **`packageUrl`** 时，前端可用 **`hasPackageSource`**（`src/utils/designerGuards.js`）等守卫禁用 Preview/Publish。

---

### 7. 与 image-pipeline 的集成

- 外部服务：`image-pipeline`（FastAPI 应用），已经实现 `/pipeline/v2/process` 接口；
- 平台在 Preview / Publish 过程中：
  - 将 Designer 导出的 ZIP 作为新的模板包；
  - 把模板包地址（`downloadUrl`）和 `checksumSha256` 传给 image-pipeline；
  - image-pipeline 使用 `TemplateResolver` / `ManifestLoader` / `RulesLoader` / `RenderEngine` 等组件完成图片生成；
  - 平台接收 `previewUrl / finalUrl` 等结果。

预览 API 中，`previewUrl` 可能为相对路径 `/files/...`，平台会自动补齐 `pipelineBaseUrl` 并返回给前端使用。

---

### 8. 关键源码索引与文档维护

| 说明 | 路径（仓库内相对 `ai-photo-booth-platform` 或并列 `ai-photo-booth-web-console`） |
|------|------|
| 本文档 | `TEMPLATE_DESIGNER_SPEC_CN.md` |
| 设计器写操作 REST | `src/main/java/com/mg/platform/web/admin/TemplateDesignerController.java` |
| 设计器草稿查询 REST | `src/main/java/com/mg/platform/web/admin/TemplateDraftAdminController.java` |
| 草稿/预览/发布服务 | `src/main/java/com/mg/platform/service/TemplateDesignerService.java` |
| ZIP 导出适配 | `src/main/java/com/mg/platform/service/TemplateDesignerExportService.java` |
| 模板实体（`designerType` + 瞬态 `designerStrategyKey`） | `src/main/java/com/mg/platform/domain/Template.java` |
| Admin 模板 API 注释（`designerStrategyKey`） | `src/main/java/com/mg/platform/web/admin/AdminController.java`、`AdminService.java` |
| Console 设计器 API | `ai-photo-booth-web-console/src/api/admin.js` |
| 设计器编辑器页面 | `ai-photo-booth-web-console/src/pages/admin/DesignerEditor.vue` |
| 设计器入口列表 | `ai-photo-booth-web-console/src/pages/admin/Designer.vue` |
| 模板列表与进设计器 | `ai-photo-booth-web-console/src/pages/admin/Templates.vue` |
| 模板类型管理 | `ai-photo-booth-web-console/src/pages/admin/TemplateTypes.vue` |
| 无包守卫单测 | `ai-photo-booth-web-console/src/utils/designerGuards.test.js` |

**文档维护**：当增加 `GET` 草稿查询、只读/克隆流程、**`designerStrategyKey`** 与 **`template_types`** 字段或调整超时策略时，请同步更新 **§3.1**、**§4.2.1.1**、**§6.3** 与上表。

---

### 9. 总结与扩展点

本次工作在现有平台之上，构建了一条完整的 **模板设计流水线**：

- **数据层**：
  - `templates.designer_type`；
  - `template_drafts / template_draft_assets / template_builds`；
- **后端逻辑**：
  - Draft 生命周期管理；
  - Asset 上传与解析（`DraftAssetsResolver`）；
  - 导出适配器（`TemplateDesignerExportService`：`ID_PHOTO_V1` / `STYLE_PORTRAIT_V1`）；
  - Preview / Publish API 与 image-pipeline 集成；
- **前端**：
  - Admin Designer 菜单与路由；
  - Templates 列表中显式 Designer Type（选项来自 **`template_types`**）；
  - Designer 主列表 + Editor 页面；
  - 基于 Fabric.js 的交互式画布 + 按 **`designerStrategyKey`** 的配置面板；
  - 草稿恢复、只读已发布版本与克隆、Preview / Publish 长超时与守卫。

后续可扩展方向：

1. 支持更多设计器策略（在 **`template_types.strategy_key`** 与 **`exportZip`** 中注册，并在 `DesignerEditor.vue` 中增加策略配置与 UI）：
   - 在 `TemplateDesignerExportService` 中增加分支；
   - 在 `DesignerEditor.vue` 中增加新的 Adapter UI 与 `formState` 解析逻辑；
2. 利用 `schemaVersion` 做 Editor Schema 的版本化；
3. 增强 Editor 与 Export 之间的校验：
   - 对 layout / rules / variants 的合法性进行更严格检查；
   - 提前拦截可能导致 image-pipeline 出错的配置；
4. 引入更完善的错误反馈和日志追踪（结合 `template_builds.build_log_json`）；
5. 如有需要，将本地存储与静态 `/packages` 改为 S3/OSS 等对象存储，并在 `uploadZipToStorage` / `downloadBaseZip` 中接入。

