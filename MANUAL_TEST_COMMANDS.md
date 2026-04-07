# 模板版本管理接口手动测试命令

## 前置条件

1. **启动应用**
   ```powershell
   mvn spring-boot:run
   ```

2. **设置变量**（根据实际情况修改）
   ```powershell
   $baseUrl = "http://localhost:8080"
   $token = "your-admin-token-here"  # 如果有认证，替换为实际 token
   $templateId = 1  # 替换为实际的模板 ID
   ```

## 测试命令

### 测试 1: 创建模板版本（包含 packageObjectKey）

```powershell
curl.exe -X POST "$baseUrl/api/v1/admin/templates/$templateId/versions" `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer $token" `
  -d '{
    "version": "1.0.0",
    "packageUrl": "https://example.com/package.zip",
    "packageObjectKey": "templates/template-001/1.0.0/package.zip",
    "checksum": "a1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0",
    "manifestJson": "{\"name\":\"test\"}"
  }'
```

**或者使用 Invoke-RestMethod（PowerShell 原生）：**

```powershell
$body = @{
    version = "1.0.0"
    packageUrl = "https://example.com/package.zip"
    packageObjectKey = "templates/template-001/1.0.0/package.zip"
    checksum = "a1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0"
    manifestJson = '{"name":"test"}'
} | ConvertTo-Json

Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/$templateId/versions" `
  -Method POST `
  -Headers @{"Authorization"="Bearer $token"; "Content-Type"="application/json"} `
  -Body $body
```

### 测试 2: 创建模板版本（packageObjectKey 为 null）

```powershell
curl.exe -X POST "$baseUrl/api/v1/admin/templates/$templateId/versions" `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer $token" `
  -d '{
    "version": "1.1.0",
    "packageUrl": "https://example.com/package.zip",
    "packageObjectKey": null,
    "checksum": "a1b2c3d4e5f6"
  }'
```

### 测试 3: 查询模板版本列表

```powershell
curl.exe -X GET "$baseUrl/api/v1/admin/templates/$templateId/versions" `
  -H "Authorization: Bearer $token"
```

**或者使用 Invoke-RestMethod：**

```powershell
$response = Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/$templateId/versions" `
  -Method GET `
  -Headers @{"Authorization"="Bearer $token"}

# 查看结果
$response.data | Format-Table id, version, packageUrl, packageObjectKey
```

### 测试 4: 更新模板版本（更新 packageObjectKey）

```powershell
$versionId = 1  # 替换为实际的版本 ID

curl.exe -X PUT "$baseUrl/api/v1/admin/templates/$templateId/versions/$versionId" `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer $token" `
  -d '{
    "packageUrl": "https://example.com/updated.zip",
    "packageObjectKey": "templates/template-001/1.0.0/updated.zip",
    "checksum": "updated-checksum"
  }'
```

**或者使用 Invoke-RestMethod：**

```powershell
$versionId = 1
$body = @{
    packageUrl = "https://example.com/updated.zip"
    packageObjectKey = "templates/template-001/1.0.0/updated.zip"
    checksum = "updated-checksum"
} | ConvertTo-Json

Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/$templateId/versions/$versionId" `
  -Method PUT `
  -Headers @{"Authorization"="Bearer $token"; "Content-Type"="application/json"} `
  -Body $body
```

### 测试 5: 只更新 packageObjectKey（不更新其他字段）

```powershell
$versionId = 1

curl.exe -X PUT "$baseUrl/api/v1/admin/templates/$templateId/versions/$versionId" `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer $token" `
  -d '{
    "packageObjectKey": "templates/template-001/1.0.0/new-key.zip"
  }'
```

## 完整测试脚本（一键执行）

```powershell
# 设置变量
$baseUrl = "http://localhost:8080"
$token = "your-token-here"  # 如果有认证
$templateId = 1

Write-Host "=== 测试 1: 创建模板版本（包含 packageObjectKey）===" -ForegroundColor Green

$createBody = @{
    version = "1.0.0"
    packageUrl = "https://example.com/package.zip"
    packageObjectKey = "templates/template-001/1.0.0/package.zip"
    checksum = "a1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0"
    manifestJson = "{}"
} | ConvertTo-Json

try {
    $createResponse = Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/$templateId/versions" `
        -Method POST `
        -Headers @{"Authorization"="Bearer $token"; "Content-Type"="application/json"} `
        -Body $createBody
    
    Write-Host "✅ 创建成功" -ForegroundColor Cyan
    Write-Host "   ID: $($createResponse.data.id)" -ForegroundColor Yellow
    Write-Host "   packageObjectKey: $($createResponse.data.packageObjectKey)" -ForegroundColor Yellow
    Write-Host "   packageUrl: $($createResponse.data.packageUrl)" -ForegroundColor Yellow
    
    $versionId = $createResponse.data.id
} catch {
    Write-Host "❌ 创建失败: $($_.Exception.Message)" -ForegroundColor Red
    exit
}

Write-Host "`n=== 测试 2: 查询模板版本列表 ===" -ForegroundColor Green

try {
    $listResponse = Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/$templateId/versions" `
        -Method GET `
        -Headers @{"Authorization"="Bearer $token"}
    
    Write-Host "✅ 查询成功，共 $($listResponse.data.Count) 个版本" -ForegroundColor Cyan
    $listResponse.data | ForEach-Object {
        Write-Host "   - Version: $($_.version), packageObjectKey: $($_.packageObjectKey), packageUrl: $($_.packageUrl)" -ForegroundColor Yellow
    }
} catch {
    Write-Host "❌ 查询失败: $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host "`n=== 测试 3: 更新模板版本 ===" -ForegroundColor Green

$updateBody = @{
    packageObjectKey = "templates/template-001/1.0.0/updated.zip"
    packageUrl = "https://example.com/updated.zip"
} | ConvertTo-Json

try {
    $updateResponse = Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/$templateId/versions/$versionId" `
        -Method PUT `
        -Headers @{"Authorization"="Bearer $token"; "Content-Type"="application/json"} `
        -Body $updateBody
    
    Write-Host "✅ 更新成功" -ForegroundColor Cyan
    Write-Host "   packageObjectKey: $($updateResponse.data.packageObjectKey)" -ForegroundColor Yellow
    Write-Host "   packageUrl: $($updateResponse.data.packageUrl)" -ForegroundColor Yellow
} catch {
    Write-Host "❌ 更新失败: $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host "`n=== 测试完成 ===" -ForegroundColor Green
```

## 验证要点

执行测试后，检查：

1. **创建接口**：
   - ✅ 响应中包含 `packageObjectKey` 字段
   - ✅ 响应中包含 `packageUrl` 字段
   - ✅ 两个字段的值都正确

2. **查询接口**：
   - ✅ 返回列表中每个版本都包含 `packageObjectKey`
   - ✅ 返回列表中每个版本都包含 `packageUrl`

3. **更新接口**：
   - ✅ `packageObjectKey` 已更新为新值
   - ✅ `packageUrl` 已更新为新值（如果提供了）

## 注意事项

1. **如果没有认证**：删除 `-H "Authorization: Bearer $token"` 部分
2. **替换实际值**：
   - `$templateId` - 替换为实际的模板 ID
   - `$versionId` - 替换为实际的版本 ID（从创建接口返回）
   - `$token` - 如果有认证，替换为实际的 token
3. **端口号**：如果应用运行在其他端口，修改 `$baseUrl`
