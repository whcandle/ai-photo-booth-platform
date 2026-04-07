# 解决 403 Forbidden 错误

## 问题原因

**403 Forbidden** 错误表示：
- `/api/v1/admin/**` 接口需要 `ADMIN` 角色（SecurityConfig.java 第51行）
- 你使用的 token `abc123def456` 可能：
  1. 无效或已过期
  2. 用户没有 `ADMIN` 角色
  3. token 格式不正确

## 解决方案

### 步骤 1: 先登录获取有效 token

```powershell
# 登录获取 token
$loginBody = @{
    email = "admin@example.com"  # 替换为实际的 admin 邮箱
    password = "your-password"     # 替换为实际的密码
} | ConvertTo-Json

$loginResponse = Invoke-RestMethod -Uri "http://localhost:8089/api/v1/auth/login" `
  -Method POST `
  -Headers @{"Content-Type"="application/json"} `
  -Body $loginBody

# 提取 token
$token = $loginResponse.data.token
Write-Host "Token: $token" -ForegroundColor Green
```

### 步骤 2: 使用获取的 token 调用接口

```powershell
# 使用获取的 token 创建模板版本
$body = @{
    version = "1.0.0"
    packageUrl = "https://example.com/package.zip"
    packageObjectKey = "templates/template-001/1.0.0/package.zip"
    checksum = "a1b2c3d4e5f6"
    manifestJson = "{}"
} | ConvertTo-Json

Invoke-RestMethod -Uri "http://localhost:8089/api/v1/admin/templates/1/versions" `
  -Method POST `
  -Headers @{"Content-Type"="application/json"; "Authorization"="Bearer $token"} `
  -Body $body
```

## 完整测试脚本

```powershell
# 设置变量
$baseUrl = "http://localhost:8089"
$adminEmail = "admin@example.com"  # 替换为实际的 admin 邮箱
$adminPassword = "your-password"    # 替换为实际的密码

Write-Host "=== 步骤 1: 登录获取 Token ===" -ForegroundColor Green

$loginBody = @{
    email = $adminEmail
    password = $adminPassword
} | ConvertTo-Json

try {
    $loginResponse = Invoke-RestMethod -Uri "$baseUrl/api/v1/auth/login" `
        -Method POST `
        -Headers @{"Content-Type"="application/json"} `
        -Body $loginBody
    
    $token = $loginResponse.data.token
    Write-Host "✅ 登录成功" -ForegroundColor Cyan
    Write-Host "Token: $token" -ForegroundColor Yellow
    
} catch {
    Write-Host "❌ 登录失败: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "响应: $($_.ErrorDetails.Message)" -ForegroundColor Red
    exit
}

Write-Host "`n=== 步骤 2: 创建模板版本 ===" -ForegroundColor Green

$createBody = @{
    version = "1.0.0"
    packageUrl = "https://example.com/package.zip"
    packageObjectKey = "templates/template-001/1.0.0/package.zip"
    checksum = "a1b2c3d4e5f6"
    manifestJson = "{}"
} | ConvertTo-Json

try {
    $createResponse = Invoke-RestMethod -Uri "$baseUrl/api/v1/admin/templates/1/versions" `
        -Method POST `
        -Headers @{"Content-Type"="application/json"; "Authorization"="Bearer $token"} `
        -Body $createBody
    
    Write-Host "✅ 创建成功" -ForegroundColor Cyan
    Write-Host "版本 ID: $($createResponse.data.id)" -ForegroundColor Yellow
    Write-Host "packageObjectKey: $($createResponse.data.packageObjectKey)" -ForegroundColor Yellow
    
} catch {
    Write-Host "❌ 创建失败: $($_.Exception.Message)" -ForegroundColor Red
    if ($_.ErrorDetails) {
        Write-Host "响应: $($_.ErrorDetails.Message)" -ForegroundColor Red
    }
}
```

## 使用 curl 命令

### 步骤 1: 登录

```cmd
curl -X POST "http://localhost:8089/api/v1/auth/login" ^
  -H "Content-Type: application/json" ^
  -d "{\"email\":\"admin@example.com\",\"password\":\"your-password\"}"
```

### 步骤 2: 使用返回的 token

```cmd
curl -X POST "http://localhost:8089/api/v1/admin/templates/1/versions" ^
  -H "Content-Type: application/json" ^
  -H "Authorization: Bearer {从登录接口获取的token}" ^
  -d "{\"version\":\"1.0.0\",\"packageUrl\":\"https://example.com/package.zip\",\"packageObjectKey\":\"templates/template-001/1.0.0/package.zip\",\"checksum\":\"a1b2c3d4e5f6\",\"manifestJson\":\"{}\"}"
```

## 检查用户角色

确保登录的用户具有 `ADMIN` 角色。可以通过以下方式检查：

1. **查看数据库**：
   ```sql
   SELECT id, email, role FROM users WHERE email = 'admin@example.com';
   ```
   确保 `role` 字段为 `ADMIN`

2. **查看登录响应**：
   ```powershell
   $loginResponse.data | Format-List
   ```
   检查返回的用户信息中是否包含 `ADMIN` 角色

## 常见错误

### 错误 1: 401 Unauthorized（登录失败）
- **原因**: 邮箱或密码错误
- **解决**: 检查邮箱和密码是否正确

### 错误 2: 403 Forbidden（使用 token 后）
- **原因**: 用户没有 `ADMIN` 角色
- **解决**: 确保用户角色为 `ADMIN`

### 错误 3: Token 格式错误
- **原因**: Authorization header 格式不正确
- **解决**: 确保格式为 `Bearer {token}`，注意 `Bearer` 后面有空格

## 临时解决方案（仅用于开发测试）

如果是在开发环境，可以临时修改 `SecurityConfig.java`：

```java
// 临时允许所有请求（仅用于开发）
.requestMatchers("/api/v1/admin/**").permitAll()
```

**注意**: 生产环境不要这样做！
