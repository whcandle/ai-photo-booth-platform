# Template Version CRUD 功能实现总结

## 概述

在 Admin Console 的 Template Editor 页面中，为 Template Versions 添加了编辑、删除和设为 ACTIVE 的功能。

## 业务规则

1. **版本字段不可编辑**：`version` 字段不可编辑（避免影响引用与历史追踪）
2. **可编辑字段**：`packageUrl`、`checksum`、`manifestJson`
3. **删除规则**：ACTIVE 版本不允许删除，必须先切换其他版本为 ACTIVE
4. **激活规则**：同一 template 只能有一个 ACTIVE 版本，激活某版本时自动将其他版本置为 INACTIVE

## 后端改动

### 1. AdminService.java
**文件路径**: `src/main/java/com/mg/platform/service/AdminService.java`

**新增方法**:
- `updateTemplateVersion(Long templateId, Long versionId, UpdateVersionRequest request)` - 更新版本信息
- `deleteTemplateVersion(Long templateId, Long versionId)` - 删除版本（包含 ACTIVE 状态校验）
- `activateTemplateVersion(Long templateId, Long versionId)` - 激活版本（事务处理）

**新增 DTO**:
- `UpdateVersionRequest` - 包含 `packageUrl`、`checksum`、`manifestJson`

### 2. AdminController.java
**文件路径**: `src/main/java/com/mg/platform/web/admin/AdminController.java`

**新增接口**:
- `PUT /api/v1/admin/templates/{templateId}/versions/{versionId}` - 更新版本
- `DELETE /api/v1/admin/templates/{templateId}/versions/{versionId}` - 删除版本（ACTIVE 版本返回 409）
- `POST /api/v1/admin/templates/{templateId}/versions/{versionId}/activate` - 激活版本

## 前端改动

### 1. admin.js
**文件路径**: `src/api/admin.js`

**新增 API 方法**:
- `updateTemplateVersion(templateId, versionId, data)` - 更新版本
- `deleteTemplateVersion(templateId, versionId)` - 删除版本
- `activateTemplateVersion(templateId, versionId)` - 激活版本

### 2. TemplateEditor.vue
**文件路径**: `src/pages/admin/TemplateEditor.vue`

**新增功能**:
- 表格新增 Actions 列，包含 Edit、Delete、Set Active 按钮
- Edit 模态框：支持编辑 `packageUrl`、`checksum`、`manifestJson`（version 只读）
- Delete 功能：二次确认，ACTIVE 版本按钮禁用并提示
- Set Active 功能：仅对非 ACTIVE 版本显示，激活时自动将其他版本置为 INACTIVE
- JSON 格式验证：编辑 manifestJson 时进行格式校验

**新增状态管理**:
- `showEditModal` - 控制编辑模态框显示
- `editingVersion` - 当前编辑的版本数据
- `jsonError` - JSON 格式错误提示
- `updating`、`deleting`、`activating` - 操作状态

## API 接口说明

### 1. 更新版本
```
PUT /api/v1/admin/templates/{templateId}/versions/{versionId}
Content-Type: application/json

Request Body:
{
  "packageUrl": "http://example.com/template.zip",
  "checksum": "abc123...",
  "manifestJson": "{\"version\": 1, ...}"
}

Response:
{
  "success": true,
  "message": "Success",
  "data": { ...TemplateVersion... }
}
```

### 2. 删除版本
```
DELETE /api/v1/admin/templates/{templateId}/versions/{versionId}

Response (成功):
{
  "success": true,
  "message": "Version deleted successfully",
  "data": "Version deleted successfully"
}

Response (ACTIVE 版本，409 Conflict):
{
  "success": false,
  "message": "Cannot delete ACTIVE version. Please set another version as ACTIVE first.",
  "data": null
}
```

### 3. 激活版本
```
POST /api/v1/admin/templates/{templateId}/versions/{versionId}/activate

Response:
{
  "success": true,
  "message": "Success",
  "data": { ...TemplateVersion... }
}
```

## 状态值说明

- **ACTIVE**: 当前激活的版本
- **INACTIVE**: 非激活状态（激活其他版本时自动设置）
- **ROLLBACK**: 回滚状态（数据库 schema 中定义，当前未使用）

## 测试建议

1. **编辑功能测试**:
   - 编辑 packageUrl、checksum、manifestJson
   - 验证 version 字段不可编辑
   - 验证 manifestJson 格式校验

2. **删除功能测试**:
   - 删除 INACTIVE 版本（应成功）
   - 尝试删除 ACTIVE 版本（应失败并提示）

3. **激活功能测试**:
   - 激活非 ACTIVE 版本
   - 验证其他版本自动变为 INACTIVE
   - 验证同一时间只有一个 ACTIVE 版本

## 注意事项

1. 删除操作是物理删除（非软删除），如需软删除可后续添加 `deletedAt` 字段
2. 激活操作使用事务处理，确保数据一致性
3. 前端对 manifestJson 进行 JSON 格式校验，避免无效数据提交
4. ACTIVE 版本的删除按钮在 UI 上已禁用，并显示提示信息
