# 设备模板列表接口 packageObjectKey 字段测试文档

## 修改总结

✅ **已完成**：设备模板列表接口 `/api/v1/device/{deviceId}/activities/{activityId}/templates` 已增加 `packageObjectKey` 字段。

### 修改文件

1. **`src/main/java/com/mg/platform/service/DeviceService.java`**
   - `TemplateInfo` 类新增 `packageObjectKey` 字段
   - 构造函数添加 `packageObjectKey` 参数
   - `getActivityTemplates` 方法从 `TemplateVersion.packageObjectKey` 读取并赋值
   - 添加 `getPackageObjectKey()` getter 方法

### 保留的字段

✅ 所有现有字段均已保留：
- `templateId` (deprecated, 向后兼容)
- `templateCode` (新字段)
- `version` (deprecated, 向后兼容)
- `versionSemver` (新字段)
- `downloadUrl`
- `checksumSha256` (通过 @JsonProperty 映射)
- `name`
- `coverUrl`
- `enabled`
- `updatedAt`

## API 返回 JSON 示例

### 请求

```http
GET /api/v1/device/1/activities/1/templates
Authorization: Bearer {device_token}
```

### 成功响应

```json
{
  "code": 200,
  "message": "success",
  "data": [
    {
      "templateId": 1,
      "templateCode": "template-001",
      "name": "测试模板",
      "coverUrl": "https://example.com/cover.jpg",
      "version": "1.0.0",
      "versionSemver": "1.0.0",
      "downloadUrl": "https://example.com/package.zip",
      "checksumSha256": "a1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0",
      "packageObjectKey": "templates/template-001/1.0.0/package.zip",
      "enabled": true,
      "updatedAt": "2024-01-15T10:30:00Z"
    },
    {
      "templateId": 2,
      "templateCode": "template-002",
      "name": "另一个模板",
      "coverUrl": "https://example.com/cover2.jpg",
      "version": "2.0.0",
      "versionSemver": "2.0.0",
      "downloadUrl": "https://example.com/package2.zip",
      "checksumSha256": "b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0u1",
      "packageObjectKey": "templates/template-002/2.0.0/package.zip",
      "enabled": true,
      "updatedAt": "2024-01-16T14:20:00Z"
    }
  ]
}
```

### packageObjectKey 为 null 的情况

```json
{
  "code": 200,
  "message": "success",
  "data": [
    {
      "templateId": 3,
      "templateCode": "template-003",
      "name": "旧模板",
      "coverUrl": "https://example.com/cover3.jpg",
      "version": "0.9.0",
      "versionSemver": "0.9.0",
      "downloadUrl": "https://example.com/package3.zip",
      "checksumSha256": "c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0u1v2",
      "packageObjectKey": null,
      "enabled": true,
      "updatedAt": "2024-01-10T08:00:00Z"
    }
  ]
}
```

## 测试方法

### 1. 单元测试（已实现）

运行单元测试验证功能：

```bash
cd d:\workspace\ai-photo-booth-platform
mvn test -Dtest=DeviceServiceTest
```

**测试用例覆盖：**
- ✅ `testGetActivityTemplates_WithPackageObjectKey_Success` - 验证 packageObjectKey 正确返回
- ✅ `testGetActivityTemplates_WithNullPackageObjectKey_Success` - 验证 null 值处理
- ✅ `testGetActivityTemplates_MultipleTemplates_AllHavePackageObjectKey` - 验证多个模板场景
- ✅ 其他边界情况测试

### 2. 手动 API 测试

#### 前置条件

1. 确保数据库中有以下数据：
   - 设备记录（device）
   - 活动记录（activity）
   - 设备活动绑定（device_activity_assignment）
   - 模板记录（template）
   - 模板版本记录（template_version），**确保有 `package_object_key` 字段值**
   - 活动模板绑定（activity_template）

2. 获取设备 token：
   ```http
   POST /api/v1/device/handshake
   Content-Type: application/json
   
   {
     "deviceCode": "DEVICE001",
     "secret": "device_secret"
   }
   ```

#### 测试步骤

**步骤 1：调用设备模板列表接口**

```bash
curl -X GET "http://localhost:8080/api/v1/device/1/activities/1/templates" \
  -H "Authorization: Bearer {device_token}" \
  -H "Content-Type: application/json"
```

**步骤 2：验证返回结果**

检查返回 JSON 中是否包含以下字段：

✅ **必须存在的字段：**
- `packageObjectKey` - **新增字段，必须存在**
- `templateId` - 保留字段
- `versionSemver` - 保留字段（或 `version`）
- `downloadUrl` - 保留字段
- `checksumSha256` - 保留字段

**步骤 3：验证数据一致性**

从数据库查询模板版本记录：

```sql
SELECT id, package_url, package_object_key, checksum, version
FROM template_versions
WHERE id = {template_version_id};
```

对比 API 返回的字段值：
- `downloadUrl` 应该等于 `package_url`
- `packageObjectKey` 应该等于 `package_object_key`
- `checksumSha256` 应该等于 `checksum`
- `versionSemver` 应该等于 `version`

### 3. 自动化集成测试（推荐）

创建集成测试类 `DeviceControllerIntegrationTest.java`：

```java
package com.mg.platform.web.device;

import com.fasterxml.jackson.databind.JsonNode;
import com.mg.platform.domain.*;
import com.mg.platform.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DeviceControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private MerchantRepository merchantRepository;

    @Autowired
    private ActivityRepository activityRepository;

    @Autowired
    private DeviceActivityAssignmentRepository assignmentRepository;

    @Autowired
    private TemplateRepository templateRepository;

    @Autowired
    private TemplateVersionRepository templateVersionRepository;

    @Autowired
    private ActivityTemplateRepository activityTemplateRepository;

    private Device testDevice;
    private String deviceToken;

    @BeforeEach
    void setUp() {
        // 创建测试数据...
        // 获取设备 token...
    }

    @Test
    void testGetActivityTemplates_ReturnsPackageObjectKey() throws Exception {
        // Given: 创建测试数据，包含 packageObjectKey
        TemplateVersion version = new TemplateVersion();
        version.setPackageObjectKey("templates/test/1.0.0/package.zip");
        // ... 其他设置

        // When & Then
        mockMvc.perform(get("/api/v1/device/{deviceId}/activities/{activityId}/templates", 
                            testDevice.getId(), activityId)
                .header("Authorization", "Bearer " + deviceToken)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].packageObjectKey").exists())
                .andExpect(jsonPath("$.data[0].packageObjectKey").value("templates/test/1.0.0/package.zip"))
                .andExpect(jsonPath("$.data[0].downloadUrl").exists())
                .andExpect(jsonPath("$.data[0].checksumSha256").exists())
                .andExpect(jsonPath("$.data[0].versionSemver").exists());
    }
}
```

### 4. Postman/API 测试工具测试

**Postman Collection 示例：**

```json
{
  "name": "设备模板列表接口测试",
  "request": {
    "method": "GET",
    "header": [
      {
        "key": "Authorization",
        "value": "Bearer {{device_token}}"
      }
    ],
    "url": {
      "raw": "http://localhost:8080/api/v1/device/{{deviceId}}/activities/{{activityId}}/templates",
      "host": ["localhost"],
      "port": "8080",
      "path": ["api", "v1", "device", "{{deviceId}}", "activities", "{{activityId}}", "templates"]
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
          "pm.test('Response has packageObjectKey field', function () {",
          "    var jsonData = pm.response.json();",
          "    pm.expect(jsonData.data[0]).to.have.property('packageObjectKey');",
          "});",
          "",
          "pm.test('All required fields are present', function () {",
          "    var jsonData = pm.response.json();",
          "    var template = jsonData.data[0];",
          "    pm.expect(template).to.have.property('templateId');",
          "    pm.expect(template).to.have.property('versionSemver');",
          "    pm.expect(template).to.have.property('downloadUrl');",
          "    pm.expect(template).to.have.property('checksumSha256');",
          "    pm.expect(template).to.have.property('packageObjectKey');",
          "});"
        ]
      }
    }
  ]
}
```

## 验证清单

测试时请确认：

- [ ] API 返回 JSON 中包含 `packageObjectKey` 字段
- [ ] `packageObjectKey` 的值与数据库 `template_versions.package_object_key` 一致
- [ ] 当 `package_object_key` 为 `NULL` 时，API 返回 `packageObjectKey: null`
- [ ] 所有原有字段仍然存在且值正确：
  - [ ] `templateId`
  - [ ] `versionSemver`（或 `version`）
  - [ ] `downloadUrl`
  - [ ] `checksumSha256`
- [ ] 单元测试全部通过
- [ ] 多个模板场景下，所有模板都包含 `packageObjectKey` 字段

## 注意事项

1. **向后兼容性**：新增字段不影响现有客户端，旧客户端可以忽略此字段
2. **NULL 值处理**：`packageObjectKey` 可以为 `null`（数据库字段允许 NULL）
3. **字段顺序**：JSON 序列化时字段顺序可能不同，不影响功能
