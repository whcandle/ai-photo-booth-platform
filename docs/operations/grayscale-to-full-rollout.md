# 灰度验证通过 → 全量上线（路由 + 模板版本）

本文描述在 **MERCHANT 路由策略灰度** 与 **新模板/新版本** 验证通过后，如何切到全量生产。按顺序执行，避免只改配置却未切换活动绑定或 ACTIVE 版本。

## 前置条件（灰度验收）

- 监控与日志：`ResolveService` 无异常尖峰；`[resolve] merchant policy layer skipped` 比例符合预期。
- 业务：小流量商户/设备上模板包校验、pipeline 成功率、耗时达标。
- 回退演练：验证 `rollback-capabilities` / `rollback-merchant-codes` / `rollback-all` 曾可按预期生效。

## 1. 路由全量（platform）

在 `application.yml`（或配置中心 / 环境变量覆盖）将 **MERCHANT 策略层** 对全量流量开放：

| 灰度阶段配置 | 全量上线后 |
|--------------|------------|
| `grayscale.mode: allowlist` 且白名单商户/设备 | `grayscale.mode: off`，并清空 `merchant-codes` / `device-codes` |
| `grayscale.mode: percentage` | `mode: off`，或将 `percentage` 设为 `100`（等价全量；建议改为 `off` 语义更清晰） |
| 临时 `rollback-*` | 确认已移除或置空，避免误关商户策略 |

Docker 可配合环境变量：`PLATFORM_ROUTING_GRAYSCALE_MODE=off`、`PLATFORM_ROUTING_GRAYSCALE_PERCENTAGE=0`、`PLATFORM_ROUTING_ROLLBACK_ALL=false`（见 `application-docker.yml`）。

**部署**：修改配置后 **重启 platform** 使 `RoutingMerchantPolicyProperties` 生效。

## 2. 模板与版本全量（platform）

对每个要上线的模板：

1. 确认目标 **TemplateVersion** 已创建且包校验通过（manifest / rules / checksum 等已在发布链路校验）。
2. 将该版本设为 **ACTIVE**（同模板下仅一个 ACTIVE；原 ACTIVE 会变为 `ROLLBACK`，便于应急回切）：
   - **HTTP**：`POST /api/v1/admin/templates/{templateId}/versions/{versionId}/activate`
   - 或通过管理端 Web Console 的「激活版本」操作。

3. 若灰度期活动仍绑定旧 **versionId**，全量前需把各活动改绑到新版本（见下节）。

## 3. 活动绑定全量（merchant / 运营）

设备拉取模板列表来自 **活动 ↔ 模板版本** 绑定，仅改 ACTIVE 不等于所有活动立刻指向新包。

- **按版本绑定（推荐）**：`POST /api/v1/merchant/activities/{activityId}/template-versions`  
  Body：`{ "templateVersionIds": [ <新版本的 id> ] }`  
  对需要全量的每个活动执行（或批量脚本调用该 API）。

- **兼容接口**：`POST /api/v1/merchant/activities/{activityId}/templates` 传入 `templateIds` 时会解析为各模板当前逻辑版本；全量若已明确版本，优先用 **template-versions** 接口绑定固定 versionId。

## 4. 端侧与 pipeline

- ** Booth / Kiosk**：触发同步或等待定时拉取，使本地模板索引指向新 `downloadUrl` / `packageObjectKey` / `checksum`（以设备侧实现为准）。
- **image-pipeline**：生产环境请求持续携带 **`merchantCode`**（及按需 **`deviceCode`** / Header），以便全量后 MERCHANT 策略与监控维度一致。

## 5. 上线后验收（建议）

- 抽样多商户、多设备：`/api/v1/ai/resolve` 与 pipeline 端到端成功；日志中 `source=merchant` 占比符合策略配置。
- 控制台核对：模板版本列表中目标版本为 **ACTIVE**，活动绑定记录为新 versionId。
- 保留 `ROLLBACK` 版本一段时间，必要时可再次 `activate` 旧版本快速回退。

---

**摘要**：全量 = **platform 灰度关闭** + **目标版本 ACTIVE** + **各活动绑定新版本** + **端侧拉取更新**；四步缺一不可。
