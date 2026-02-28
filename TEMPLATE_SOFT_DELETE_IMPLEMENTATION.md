# Template 软删除功能实现总结

## 概述

在 Admin Console 的 Templates 列表页实现了软删除功能，支持删除和恢复模板，默认不显示已删除的模板。

## 业务规则

1. **软删除**：删除操作不物理删除数据库记录，而是设置 `deletedAt` 字段
2. **默认过滤**：列表和详情接口默认不返回已删除的模板
3. **可选显示**：通过 `includeDeleted=true` 参数可以查看已删除的模板
4. **幂等删除**：对已删除的模板再次执行删除操作，幂等返回成功
5. **恢复功能**：已删除的模板可以通过 Restore 按钮恢复

## 后端改动

### 1. 数据库迁移文件
**文件路径**: `src/main/resources/db/migration/V7__templates_soft_delete.sql`

**新增内容**:
- 添加 `deleted_at` 字段（TIMESTAMP NULL）
- 添加 `idx_templates_deleted_at` 索引
- 添加 `idx_templates_code_deleted_at` 组合索引

### 2. Template.java (实体类)
**文件路径**: `src/main/java/com/mg/platform/domain/Template.java`

**新增字段**:
- `deletedAt` (LocalDateTime) - 软删除时间戳

### 3. TemplateRepository.java
**文件路径**: `src/main/java/com/mg/platform/repo/TemplateRepository.java`

**新增方法**:
- `findByCodeAndDeletedAtIsNull(String code)` - 根据 code 查找未删除的模板
- `findAllNotDeleted()` - 查找所有未删除的模板
- `findByIdNotDeleted(Long id)` - 根据 ID 查找未删除的模板

### 4. AdminService.java
**文件路径**: `src/main/java/com/mg/platform/service/AdminService.java`

**修改方法**:
- `getAllTemplates(boolean includeDeleted)` - 支持包含已删除的模板
- `getTemplateById(Long id)` - 获取模板详情（不包括已删除的）

**新增方法**:
- `deleteTemplate(Long id)` - 软删除模板（幂等）
- `restoreTemplate(Long id)` - 恢复已删除的模板

**影响的方法**（已更新为过滤已删除）:
- `createTemplateVersion()` - 创建版本时验证模板未删除
- `listTemplateVersions()` - 列出版本时验证模板未删除
- `updateTemplateVersion()` - 更新版本时验证模板未删除
- `deleteTemplateVersion()` - 删除版本时验证模板未删除
- `activateTemplateVersion()` - 激活版本时验证模板未删除

### 5. AdminController.java
**文件路径**: `src/main/java/com/mg/platform/web/admin/AdminController.java`

**修改接口**:
- `GET /api/v1/admin/templates` - 新增 `includeDeleted` 查询参数

**新增接口**:
- `GET /api/v1/admin/templates/{id}` - 获取模板详情（不包括已删除的，404 如果已删除）
- `POST /api/v1/admin/templates/{id}/delete` - 软删除模板
- `POST /api/v1/admin/templates/{id}/restore` - 恢复已删除的模板

## 前端改动

### 1. admin.js
**文件路径**: `src/api/admin.js`

**修改方法**:
- `getTemplates(includeDeleted = false)` - 支持 `includeDeleted` 参数

**新增方法**:
- `getTemplate(id)` - 获取单个模板详情
- `deleteTemplate(id)` - 删除模板
- `restoreTemplate(id)` - 恢复模板

### 2. Templates.vue
**文件路径**: `src/pages/admin/Templates.vue`

**新增功能**:
- "Show deleted" 开关：控制是否显示已删除的模板
- Delete 按钮：每条未删除的模板显示删除按钮（危险样式）
- Restore 按钮：已删除的模板显示恢复按钮
- DELETED 徽章：已删除的模板显示红色 DELETED 标识
- 已删除模板样式：置灰显示，隐藏 Edit 按钮

**新增状态管理**:
- `showDeleted` - 控制是否显示已删除的模板
- `deleting` - 删除操作状态
- `restoring` - 恢复操作状态

## API 接口说明

### 1. 获取模板列表
```
GET /api/v1/admin/templates?includeDeleted=false
Query Parameters:
  - includeDeleted (boolean, optional, default: false): 是否包含已删除的模板

Response:
{
  "success": true,
  "message": "Success",
  "data": [
    {
      "id": 1,
      "code": "tpl_001",
      "name": "Template 1",
      "description": "Description",
      "status": "ACTIVE",
      "deletedAt": null,
      ...
    }
  ]
}
```

### 2. 获取模板详情
```
GET /api/v1/admin/templates/{id}

Response (成功):
{
  "success": true,
  "message": "Success",
  "data": { ...Template... }
}

Response (已删除或不存在, 404):
{
  "success": false,
  "message": "Template not found",
  "data": null
}
```

### 3. 软删除模板
```
POST /api/v1/admin/templates/{id}/delete

Response (成功):
{
  "success": true,
  "message": "Template deleted successfully",
  "data": "Template deleted successfully"
}

Response (不存在, 404):
{
  "success": false,
  "message": "Template not found",
  "data": null
}
```

### 4. 恢复模板
```
POST /api/v1/admin/templates/{id}/restore

Response (成功):
{
  "success": true,
  "message": "Template restored successfully",
  "data": "Template restored successfully"
}

Response (不存在, 404):
{
  "success": false,
  "message": "Template not found",
  "data": null
}
```

## 示例请求（curl）

### 获取模板列表（不包括已删除）
```bash
curl -X GET "http://localhost:8080/api/v1/admin/templates" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

### 获取模板列表（包括已删除）
```bash
curl -X GET "http://localhost:8080/api/v1/admin/templates?includeDeleted=true" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

### 获取模板详情
```bash
curl -X GET "http://localhost:8080/api/v1/admin/templates/1" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

### 软删除模板
```bash
curl -X POST "http://localhost:8080/api/v1/admin/templates/1/delete" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json"
```

### 恢复模板
```bash
curl -X POST "http://localhost:8080/api/v1/admin/templates/1/restore" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json"
```

## 测试建议

1. **删除功能测试**:
   - 删除一个模板，验证从默认列表中消失
   - 打开 "Show deleted" 开关，验证已删除的模板显示
   - 再次删除已删除的模板，验证幂等性

2. **恢复功能测试**:
   - 恢复一个已删除的模板
   - 验证模板重新出现在默认列表中
   - 验证模板可以正常编辑

3. **列表过滤测试**:
   - 默认列表不显示已删除的模板
   - `includeDeleted=true` 时显示所有模板
   - 已删除的模板显示 DELETED 徽章

4. **详情接口测试**:
   - 访问已删除模板的详情，应返回 404
   - 访问未删除模板的详情，应正常返回

5. **关联功能测试**:
   - 已删除模板不能创建版本
   - 已删除模板的版本列表应返回 404

## 注意事项

1. 软删除是逻辑删除，数据库记录仍然存在
2. 已删除的模板在默认查询中会被过滤，但可以通过 `includeDeleted=true` 查看
3. 所有与模板相关的操作（创建版本、列出版本等）都会验证模板未删除
4. 删除操作是幂等的，多次删除已删除的模板不会报错
5. 恢复操作会清除 `deletedAt` 字段，模板重新可用

## 改动文件列表

### 后端
1. `src/main/resources/db/migration/V7__templates_soft_delete.sql` - 数据库迁移
2. `src/main/java/com/mg/platform/domain/Template.java` - 实体类
3. `src/main/java/com/mg/platform/repo/TemplateRepository.java` - Repository
4. `src/main/java/com/mg/platform/service/AdminService.java` - Service 层
5. `src/main/java/com/mg/platform/web/admin/AdminController.java` - Controller 层

### 前端
1. `src/api/admin.js` - API 调用方法
2. `src/pages/admin/Templates.vue` - Templates 列表页
