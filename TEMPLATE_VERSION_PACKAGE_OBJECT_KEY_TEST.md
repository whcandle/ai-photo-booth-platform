# 模板版本管理接口 packageObjectKey 字段测试文档

## 测试概述

测试模板版本管理接口（管理端）对 `packageObjectKey` 字段的支持，包括：
- 创建模板版本（Create）
- 更新模板版本（Update）
- 查询模板版本列表（Query）
- 验证 `packageUrl` 字段的兼容性保留

## 自动测试

### 运行单元测试

```bash
cd d:\workspace\ai-photo-booth-platform
mvn test -Dtest=AdminServiceTest
```

### 测试用例覆盖

1. ✅ `testCreateTemplateVersion_WithPackageObjectKey_Success` - 创建时包含 packageObjectKey
2. ✅ `testCreateTemplateVersion_WithNullPackageObjectKey_Success` - 创建时 packageObjectKey 为 null
3. ✅ `testCreateTemplateVersion_PackageUrlPreserved` - 验证 packageUrl 保留
4. ✅ `testUpdateTemplateVersion_WithPackageObjectKey_Success` - 更新时包含 packageObjectKey
5. ✅ `testUpdateTemplateVersion_OnlyPackageObjectKey_Success` - 只更新 packageObjectKey
6. ✅ `testUpdateTemplateVersion_WithNullPackageObjectKey_PreservesOldValue` - null 值不更新
7. ✅ `testListTemplateVersions_ReturnsPackageObjectKey` - 查询返回包含 packageObjectKey
8. ✅ `testListTemplateVersions_WithNullPackageObjectKey` - 查询返回 null 值处理

## 手动测试方法

### 前置条件

1. **启动应用**
   ```bash
   cd d:\workspace\ai-photo-booth-platform
   mvn spring-boot:run
   ```

2. **准备测试数据**
   - 确保数据库中有模板记录（templates 表）
   - 准备认证 token（如果需要）

3. **获取认证 Token**（如果接口需要认证）
   ```bash
   # 假设有登录接口
   curl -X POST "http://localhost:8080/api/v1/auth/login" \
     -H "Content-Type: application/json" \
     -d '{"username":"admin","password":"password"}'
   ```

### 测试 1: 创建模板版本（包含 packageObjectKey）

**请求：**
```bash
curl -X POST "http://localhost:8080/api/v1/admin/templates/1/versions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer {token}" \
  -d '{
    "version": "1.0.0",
    "packageUrl": "https://example.com/package.zip",
    "packageObjectKey": "templates/template-001/1.0.0/package.zip",
    "checksum": "a1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0",
    "manifestJson": "{\"name\":\"test\"}"
  }'
```

**预期响应：**
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "template": {...},
    "version": "1.0.0",
    "packageUrl": "https://example.com/package.zip",
    "packageObjectKey": "templates/template-001/1.0.0/package.zip",
    "checksum": "a1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0",
    "manifestJson": "{\"name\":\"test\"}",
    "status": "ACTIVE",
    "createdAt": "2024-01-15T10:30:00",
    "updatedAt": "2024-01-15T10:30:00"
  }
}
```

**验证点：**
- ✅ `packageObjectKey` 字段存在且值正确
- ✅ `packageUrl` 字段存在且值正确（兼容性保留）

### 测试 2: 创建模板版本（packageObjectKey 为 null）

**请求：**
```bash
curl -X POST "http://localhost:8080/api/v1/admin/templates/1/versions" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer {token}" \
  -d '{
    "version": "1.1.0",
    "packageUrl": "https://example.com/package.zip",
    "packageObjectKey": null,
    "checksum": "a1b2c3d4e5f6"
  }'
```

**预期响应：**
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "packageObjectKey": null,
    "packageUrl": "https://example.com/package.zip",
    ...
  }
}
```

**验证点：**
- ✅ `packageObjectKey` 为 `null` 时也能正常创建
- ✅ `packageUrl` 仍然存在

### 测试 3: 更新模板版本（更新 packageObjectKey）

**请求：**
```bash
curl -X PUT "http://localhost:8080/api/v1/admin/templates/1/versions/1" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer {token}" \
  -d '{
    "packageUrl": "https://example.com/updated.zip",
    "packageObjectKey": "templates/template-001/1.0.0/updated.zip",
    "checksum": "updated-checksum"
  }'
```

**预期响应：**
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "packageUrl": "https://example.com/updated.zip",
    "packageObjectKey": "templates/template-001/1.0.0/updated.zip",
    "checksum": "updated-checksum",
    ...
  }
}
```

**验证点：**
- ✅ `packageObjectKey` 已更新为新值
- ✅ `packageUrl` 已更新为新值
- ✅ 其他字段保持不变

### 测试 4: 更新模板版本（只更新 packageObjectKey）

**请求：**
```bash
curl -X PUT "http://localhost:8080/api/v1/admin/templates/1/versions/1" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer {token}" \
  -d '{
    "packageObjectKey": "templates/template-001/1.0.0/new-key.zip"
  }'
```

**预期响应：**
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "packageObjectKey": "templates/template-001/1.0.0/new-key.zip",
    "packageUrl": "https://example.com/package.zip",
    "checksum": "a1b2c3d4e5f6",
    ...
  }
}
```

**验证点：**
- ✅ `packageObjectKey` 已更新
- ✅ `packageUrl` 保持不变（未在请求中提供）
- ✅ `checksum` 保持不变

### 测试 5: 查询模板版本列表

**请求：**
```bash
curl -X GET "http://localhost:8080/api/v1/admin/templates/1/versions" \
  -H "Authorization: Bearer {token}"
```

**预期响应：**
```json
{
  "code": 200,
  "message": "success",
  "data": [
    {
      "id": 2,
      "version": "2.0.0",
      "packageUrl": "https://example.com/package2.zip",
      "packageObjectKey": "templates/template-001/2.0.0/package.zip",
      "checksum": "b2c3d4e5f6g7",
      "status": "ACTIVE",
      ...
    },
    {
      "id": 1,
      "version": "1.0.0",
      "packageUrl": "https://example.com/package.zip",
      "packageObjectKey": "templates/template-001/1.0.0/package.zip",
      "checksum": "a1b2c3d4e5f6",
      "status": "ACTIVE",
      ...
    }
  ]
}
```

**验证点：**
- ✅ 返回列表中每个版本都包含 `packageObjectKey` 字段
- ✅ 每个版本都包含 `packageUrl` 字段
- ✅ 列表按 id 降序排列（最新的在前）

### 测试 6: 验证数据库一致性

**步骤：**
1. 创建/更新模板版本后，记录返回的 `id`
2. 查询数据库验证：

```sql
SELECT id, version, package_url, package_object_key, checksum
FROM template_versions
WHERE id = {version_id};
```

3. 对比 API 返回值和数据库值：
   - `packageUrl` 应该等于 `package_url`
   - `packageObjectKey` 应该等于 `package_object_key`
   - `checksum` 应该一致

## Postman 测试集合

### Collection JSON

```json
{
  "info": {
    "name": "模板版本管理接口测试",
    "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
  },
  "item": [
    {
      "name": "创建模板版本（包含 packageObjectKey）",
      "request": {
        "method": "POST",
        "header": [
          {
            "key": "Content-Type",
            "value": "application/json"
          },
          {
            "key": "Authorization",
            "value": "Bearer {{token}}"
          }
        ],
        "body": {
          "mode": "raw",
          "raw": "{\n  \"version\": \"1.0.0\",\n  \"packageUrl\": \"https://example.com/package.zip\",\n  \"packageObjectKey\": \"templates/template-001/1.0.0/package.zip\",\n  \"checksum\": \"a1b2c3d4e5f6\",\n  \"manifestJson\": \"{}\"\n}"
        },
        "url": {
          "raw": "{{base_url}}/api/v1/admin/templates/{{template_id}}/versions",
          "host": ["{{base_url}}"],
          "path": ["api", "v1", "admin", "templates", "{{template_id}}", "versions"]
        }
      },
      "event": [
        {
          "listen": "test",
          "script": {
            "exec": [
              "pm.test('Status code is 200', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "",
              "pm.test('Response has packageObjectKey', function () {",
              "    var jsonData = pm.response.json();",
              "    pm.expect(jsonData.data).to.have.property('packageObjectKey');",
              "    pm.expect(jsonData.data.packageObjectKey).to.eql('templates/template-001/1.0.0/package.zip');",
              "});",
              "",
              "pm.test('Response has packageUrl', function () {",
              "    var jsonData = pm.response.json();",
              "    pm.expect(jsonData.data).to.have.property('packageUrl');",
              "});"
            ]
          }
        }
      ]
    },
    {
      "name": "更新模板版本",
      "request": {
        "method": "PUT",
        "header": [
          {
            "key": "Content-Type",
            "value": "application/json"
          },
          {
            "key": "Authorization",
            "value": "Bearer {{token}}"
          }
        ],
        "body": {
          "mode": "raw",
          "raw": "{\n  \"packageObjectKey\": \"templates/template-001/1.0.0/updated.zip\",\n  \"packageUrl\": \"https://example.com/updated.zip\"\n}"
        },
        "url": {
          "raw": "{{base_url}}/api/v1/admin/templates/{{template_id}}/versions/{{version_id}}",
          "host": ["{{base_url}}"],
          "path": ["api", "v1", "admin", "templates", "{{template_id}}", "versions", "{{version_id}}"]
        }
      },
      "event": [
        {
          "listen": "test",
          "script": {
            "exec": [
              "pm.test('Status code is 200', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "",
              "pm.test('packageObjectKey updated', function () {",
              "    var jsonData = pm.response.json();",
              "    pm.expect(jsonData.data.packageObjectKey).to.eql('templates/template-001/1.0.0/updated.zip');",
              "});"
            ]
          }
        }
      ]
    },
    {
      "name": "查询模板版本列表",
      "request": {
        "method": "GET",
        "header": [
          {
            "key": "Authorization",
            "value": "Bearer {{token}}"
          }
        ],
        "url": {
          "raw": "{{base_url}}/api/v1/admin/templates/{{template_id}}/versions",
          "host": ["{{base_url}}"],
          "path": ["api", "v1", "admin", "templates", "{{template_id}}", "versions"]
        }
      },
      "event": [
        {
          "listen": "test",
          "script": {
            "exec": [
              "pm.test('Status code is 200', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "",
              "pm.test('All versions have packageObjectKey', function () {",
              "    var jsonData = pm.response.json();",
              "    jsonData.data.forEach(function(version) {",
              "        pm.expect(version).to.have.property('packageObjectKey');",
              "        pm.expect(version).to.have.property('packageUrl');",
              "    });",
              "});"
            ]
          }
        }
      ]
    }
  ]
}
```

## 验证清单

### Create 接口验证
- [ ] 创建时包含 `packageObjectKey` 字段，值正确保存
- [ ] 创建时 `packageObjectKey` 为 `null`，能正常创建
- [ ] 创建时 `packageUrl` 字段保留且值正确
- [ ] 数据库 `package_object_key` 字段值与 API 返回一致

### Update 接口验证
- [ ] 更新时包含 `packageObjectKey` 字段，值正确更新
- [ ] 更新时只提供 `packageObjectKey`，其他字段保持不变
- [ ] 更新时 `packageObjectKey` 为 `null`，保留原值（不更新）
- [ ] 更新时 `packageUrl` 字段保留且可正常更新

### Query 接口验证
- [ ] 查询返回的每个版本都包含 `packageObjectKey` 字段
- [ ] 查询返回的每个版本都包含 `packageUrl` 字段
- [ ] `packageObjectKey` 为 `null` 的版本也能正常返回

### 兼容性验证
- [ ] 旧客户端只提供 `packageUrl` 时，接口正常工作
- [ ] 新客户端同时提供 `packageUrl` 和 `packageObjectKey` 时，两个字段都保存
- [ ] 查询接口返回同时包含 `packageUrl` 和 `packageObjectKey`

## 快速测试脚本

### Windows PowerShell 脚本

```powershell
# 设置变量
$baseUrl = "http://localhost:8080"
$token = "your-token-here"
$templateId = 1

# 测试 1: 创建模板版本
Write-Host "测试 1: 创建模板版本" -ForegroundColor Green
$createBody = @{
    version = "1.0.0"
    packageUrl = "https://example.com/package.zip"
    packageObjectKey = "templates/template-001/1.0.0/package.zip"
    checksum = "a1b2c3d4e5f6"
} | ConvertTo-Json

$createResponse = Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/$templateId/versions" `
    -Method POST `
    -Headers @{"Authorization"="Bearer $token"; "Content-Type"="application/json"} `
    -Body $createBody

Write-Host "创建结果: $($createResponse.data.packageObjectKey)" -ForegroundColor Cyan

# 测试 2: 查询模板版本列表
Write-Host "`n测试 2: 查询模板版本列表" -ForegroundColor Green
$listResponse = Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/$templateId/versions" `
    -Method GET `
    -Headers @{"Authorization"="Bearer $token"}

Write-Host "版本数量: $($listResponse.data.Count)" -ForegroundColor Cyan
$listResponse.data | ForEach-Object {
    Write-Host "  - Version: $($_.version), packageObjectKey: $($_.packageObjectKey)"
}

# 测试 3: 更新模板版本
Write-Host "`n测试 3: 更新模板版本" -ForegroundColor Green
$versionId = $createResponse.data.id
$updateBody = @{
    packageObjectKey = "templates/template-001/1.0.0/updated.zip"
} | ConvertTo-Json

$updateResponse = Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/$templateId/versions/$versionId" `
    -Method PUT `
    -Headers @{"Authorization"="Bearer $token"; "Content-Type"="application/json"} `
    -Body $updateBody

Write-Host "更新结果: $($updateResponse.data.packageObjectKey)" -ForegroundColor Cyan
```

## 注意事项

1. **NULL 值处理**：`packageObjectKey` 可以为 `null`，这是正常的（数据库字段允许 NULL）
2. **向后兼容**：`packageUrl` 字段始终保留，确保旧客户端兼容
3. **字段独立性**：`packageUrl` 和 `packageObjectKey` 是独立的，可以只更新其中一个
4. **更新逻辑**：Update 接口中，只有非 `null` 的字段才会被更新
