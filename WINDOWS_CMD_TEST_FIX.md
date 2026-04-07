# Windows CMD 中 curl 命令问题分析

## 问题分析

### 你执行的命令：
```cmd
curl -X POST "http://localhost:8089/api/v1/admin/templates/1/versions" -H "Content-Type: application/json" -H "Authorization: Bearer abc123def456" -d "{^""version^"^:^""1.0.0^"^,^""packageUrl^"^:^""https://example.com/package.zip^"^,^""packageObjectKey^"^:^""templates/template-001/1.0.0/package.zip^"^,^""checksum^"^:^""a1b2c3d4e5f6^"^,^""manifestJson^"^:^""{}^""}"
```

### 实际发生了什么：

1. **JSON 格式错误**：
   - Windows CMD 中 `^"` 会被解释为字面的 `"` 字符
   - 但服务器收到的 JSON 可能是格式错误的
   - 可能导致 `400 Bad Request` 错误

2. **实际发送的数据**：
   - 服务器可能收到类似这样的数据：
   ```
   {"version":"1.0.0","packageUrl":"https://example.com/package.zip",...}
   ```
   - 或者格式完全错误，取决于转义处理

3. **可能的响应**：
   - `400 Bad Request` - JSON 格式错误
   - `401 Unauthorized` - Token 无效（如果 `abc123def456` 不是有效 token）
   - `404 Not Found` - 模板 ID 1 不存在
   - `500 Internal Server Error` - 服务器处理错误

## 正确的 Windows CMD 命令

### 方法 1: 使用单引号（推荐）

```cmd
curl -X POST "http://localhost:8089/api/v1/admin/templates/1/versions" -H "Content-Type: application/json" -H "Authorization: Bearer abc123def456" -d "{\"version\":\"1.0.0\",\"packageUrl\":\"https://example.com/package.zip\",\"packageObjectKey\":\"templates/template-001/1.0.0/package.zip\",\"checksum\":\"a1b2c3d4e5f6\",\"manifestJson\":\"{}\"}"
```

### 方法 2: 使用文件（最可靠）

**步骤 1: 创建 JSON 文件 `test.json`**
```json
{
  "version": "1.0.0",
  "packageUrl": "https://example.com/package.zip",
  "packageObjectKey": "templates/template-001/1.0.0/package.zip",
  "checksum": "a1b2c3d4e5f6",
  "manifestJson": "{}"
}
```

**步骤 2: 使用文件执行**
```cmd
curl -X POST "http://localhost:8089/api/v1/admin/templates/1/versions" -H "Content-Type: application/json" -H "Authorization: Bearer abc123def456" -d @test.json
```

### 方法 3: 使用 PowerShell（推荐）

```powershell
$body = @{
    version = "1.0.0"
    packageUrl = "https://example.com/package.zip"
    packageObjectKey = "templates/template-001/1.0.0/package.zip"
    checksum = "a1b2c3d4e5f6"
    manifestJson = "{}"
} | ConvertTo-Json

Invoke-RestMethod -Uri "http://localhost:8089/api/v1/admin/templates/1/versions" `
  -Method POST `
  -Headers @{"Content-Type"="application/json"; "Authorization"="Bearer abc123def456"} `
  -Body $body
```

## 如何查看实际响应

### 在 CMD 中查看完整响应：

```cmd
curl -X POST "http://localhost:8089/api/v1/admin/templates/1/versions" -H "Content-Type: application/json" -H "Authorization: Bearer abc123def456" -d "{\"version\":\"1.0.0\",\"packageUrl\":\"https://example.com/package.zip\",\"packageObjectKey\":\"templates/template-001/1.0.0/package.zip\",\"checksum\":\"a1b2c3d4e5f6\",\"manifestJson\":\"{}\"}" -v
```

`-v` 参数会显示详细的请求和响应信息。

### 保存响应到文件：

```cmd
curl -X POST "http://localhost:8089/api/v1/admin/templates/1/versions" -H "Content-Type: application/json" -H "Authorization: Bearer abc123def456" -d "{\"version\":\"1.0.0\",\"packageUrl\":\"https://example.com/package.zip\",\"packageObjectKey\":\"templates/template-001/1.0.0/package.zip\",\"checksum\":\"a1b2c3d4e5f6\",\"manifestJson\":\"{}\"}" -o response.json
```

## 常见错误及解决方案

### 错误 1: 400 Bad Request
- **原因**: JSON 格式错误
- **解决**: 使用文件方式或 PowerShell

### 错误 2: 401 Unauthorized
- **原因**: Token 无效或过期
- **解决**: 检查 token 是否正确，或先登录获取新 token

### 错误 3: 404 Not Found
- **原因**: 模板 ID 1 不存在
- **解决**: 先查询模板列表，使用存在的模板 ID

### 错误 4: 500 Internal Server Error
- **原因**: 服务器内部错误
- **解决**: 查看服务器日志，检查数据库连接等

## 调试步骤

1. **检查服务器是否运行**：
   ```cmd
   curl http://localhost:8089/api/v1/admin/templates
   ```

2. **检查 JSON 格式**：
   使用在线 JSON 验证工具或保存到文件检查

3. **查看详细响应**：
   使用 `-v` 参数查看完整 HTTP 请求和响应

4. **检查日志**：
   查看应用服务器日志，了解具体错误信息
