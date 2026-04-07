package com.mg.platform.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.mg.platform.common.util.JwtUtil;
import com.mg.platform.common.util.TemplatePackageKeyUtil;
import com.mg.platform.domain.Activity;
import com.mg.platform.domain.ActivityTemplate;
import com.mg.platform.domain.Device;
import com.mg.platform.domain.DeviceActivityAssignment;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.repo.*;
import com.mg.platform.storage.ObjectStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeviceService {
    private final DeviceRepository deviceRepository;
    private final DeviceActivityAssignmentRepository assignmentRepository;
    private final ActivityRepository activityRepository;
    private final ActivityTemplateRepository activityTemplateRepository;
    private final TemplateRepository templateRepository;
    private final TemplateVersionRepository templateVersionRepository;
    private final JwtUtil jwtUtil;
    private final ObjectStorageService objectStorageService;

    @Value("${jwt.expiration}")
    private Long jwtExpiration;

    /** 设备列表模板包：对 package_object_key 做 GET 预签名的有效分钟数（downloadUrl 优先走短期签名） */
    @Value("${oss.sign-expire-minutes.template:10}")
    private int templateSignExpireMinutes;

    public List<Activity> getDeviceActivities(Long deviceId) {
        List<DeviceActivityAssignment> assignments = assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE");
        List<Long> activityIds = assignments.stream()
                .map(a -> a.getActivity().getId())
                .collect(Collectors.toList());

        List<Activity> activities = activityRepository.findAllById(activityIds);
        LocalDateTime now = LocalDateTime.now();
        return activities.stream()
                .filter(a -> "ACTIVE".equals(a.getStatus()))
                .filter(a -> a.getStartAt() == null || a.getStartAt().isBefore(now) || a.getStartAt().isEqual(now))
                .filter(a -> a.getEndAt() == null || a.getEndAt().isAfter(now) || a.getEndAt().isEqual(now))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TemplateInfo> getActivityTemplates(Long deviceId, Long activityId) {
        // 验证设备是否有权限访问该活动
        if (!deviceRepository.existsById(deviceId)) {
            throw new RuntimeException("Device not found");
        }

        List<DeviceActivityAssignment> assignments = assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE");
        boolean hasAccess = assignments.stream()
                .anyMatch(a -> a.getActivity().getId().equals(activityId));

        if (!hasAccess) {
            throw new RuntimeException("Device does not have access to this activity");
        }

        // 获取活动的模板（已绑定到具体 TemplateVersion）
        // 查询所有 activity_templates，返回 enabled 字段
        List<ActivityTemplate> activityTemplates =
                activityTemplateRepository.findByActivityId(activityId);

        return activityTemplates.stream()
                .filter(at -> "ACTIVE".equals(at.getTemplate().getStatus()))
                .map(at -> {
                    // 直接从 ActivityTemplate 获取绑定的 TemplateVersion
                    TemplateVersion tv = at.getTemplateVersion();
                    Template t = tv.getTemplate();

                    // 验证 Template.code 非空（设备端输出必需）
                    String templateCode = t.getCode();
                    if (templateCode == null || templateCode.isBlank()) {
                        throw new RuntimeException(
                                String.format("Template.code is required for device output. Template ID: %d", t.getId()));
                    }

                    // 获取 updatedAt：优先级 tv.updatedAt > tv.createdAt > at.updatedAt > at.createdAt > t.updatedAt > t.createdAt
                    LocalDateTime updatedAt = null;
                    if (tv.getUpdatedAt() != null) {
                        updatedAt = tv.getUpdatedAt();
                    } else if (tv.getCreatedAt() != null) {
                        updatedAt = tv.getCreatedAt();
                    } else if (at.getUpdatedAt() != null) {
                        updatedAt = at.getUpdatedAt();
                    } else if (at.getCreatedAt() != null) {
                        updatedAt = at.getCreatedAt();
                    } else if (t.getUpdatedAt() != null) {
                        updatedAt = t.getUpdatedAt();
                    } else if (t.getCreatedAt() != null) {
                        updatedAt = t.getCreatedAt();
                    }

                    // 转换为 ISO8601 格式（UTC）
                    String updatedAtStr = null;
                    if (updatedAt != null) {
                        ZonedDateTime zonedDateTime = updatedAt.atZone(ZoneOffset.UTC);
                        updatedAtStr = zonedDateTime.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                    }

                    // Normalize packageObjectKey semantics:
                    // - packageObjectKey should always be an OSS object key (e.g. templates/xxx/yyy.zip)
                    // - Never return a full URL in packageObjectKey
                    // - For legacy data:
                    //   - If packageObjectKey is a full URL, extract the path part as key
                    //   - If packageObjectKey is null but downloadUrl is an OSS URL, derive key from downloadUrl
                    String normalizedPackageObjectKey =
                            normalizePackageObjectKey(tv.getPackageObjectKey(), tv.getPackageUrl());

                    String downloadUrl = resolveDeviceDownloadUrl(tv.getPackageUrl(), normalizedPackageObjectKey);

                    return new TemplateInfo(
                            t.getId(),                          // templateId (deprecated, kept for compatibility)
                            templateCode,                        // templateCode (new: from Template.code)
                            t.getName(),                         // name
                            t.getCoverUrl(),                     // coverUrl
                            tv.getVersion(),                     // version (deprecated, kept for compatibility)
                            tv.getVersion(),                     // versionSemver (new: from TemplateVersion.version)
                            downloadUrl,                         // downloadUrl: 有 package_url 优先（老 URL 可继续访问）；否则预签名 key
                            tv.getChecksum(),                    // checksumSha256 (renamed from checksum)
                            normalizedPackageObjectKey,          // packageObjectKey (normalized OSS object key)
                            at.getIsEnabled(),                   // enabled (from activity_templates.is_enabled)
                            updatedAtStr                         // updatedAt (ISO8601 UTC)
                    );
                })
                .collect(Collectors.toList());
    }

    /**
     * Normalize packageObjectKey semantics for device-facing APIs.
     *
     * Rules:
     * 1. packageObjectKey should always be an OSS object key, e.g. "templates/tpl_001/1.0.0/package.zip"
     * 2. If packageObjectKey is a full URL, convert it to the URL path without leading slash
     * 3. If packageObjectKey is null/blank but downloadUrl is an OSS URL, derive key from downloadUrl
     * 4. Never return a raw http(s) URL as packageObjectKey (if path extraction fails, try downloadUrl then null)
     */
    private String normalizePackageObjectKey(String packageObjectKey, String downloadUrl) {
        // Preferred: explicit packageObjectKey value
        String candidate = (packageObjectKey != null ? packageObjectKey.trim() : null);

        if (candidate != null && !candidate.isBlank()) {
            // If candidate looks like a URL, extract its path part as key — do not return the URL string
            if (candidate.startsWith("http://") || candidate.startsWith("https://")) {
                String keyFromUrl = TemplatePackageKeyUtil.extractPathFromHttpUrl(candidate);
                if (keyFromUrl != null && !keyFromUrl.isBlank()) {
                    return keyFromUrl;
                }
                log.warn(
                    "[device-templates] package_object_key is URL but no usable path; will try package_url. raw={}",
                    candidate);
            } else {
                // Already looks like an object key
                return candidate;
            }
        }

        // Fallback: derive key from downloadUrl when packageObjectKey is not provided
        if (downloadUrl != null) {
            String trimmedDownloadUrl = downloadUrl.trim();
            if (trimmedDownloadUrl.startsWith("http://") || trimmedDownloadUrl.startsWith("https://")) {
                String keyFromUrl = TemplatePackageKeyUtil.extractPathFromHttpUrl(trimmedDownloadUrl);
                if (keyFromUrl != null && !keyFromUrl.isBlank()) {
                    return keyFromUrl;
                }
            }
        }

        // No valid key available
        return null;
    }

    /**
     * 设备侧模板包 {@code downloadUrl}（HTTP GET 即可拉 ZIP）。
     * <ul>
     *   <li>非空 {@code package_url} 时<strong>优先</strong>返回该持久化地址，保证老版本已发布 URL 继续可访问、与历史集成一致。</li>
     *   <li>{@code package_url} 为空时，对规范化后的 {@code package_object_key} 生成短期 GET 预签名 URL。</li>
     * </ul>
     */
    private String resolveDeviceDownloadUrl(String packageUrl, String normalizedObjectKey) {
        String trimmedUrl = packageUrl != null ? packageUrl.trim() : "";
        if (StringUtils.hasText(trimmedUrl)) {
            return trimmedUrl;
        }

        if (!StringUtils.hasText(normalizedObjectKey)) {
            log.warn(
                "[device-templates] No downloadUrl: package_url blank and no usable package_object_key (normalized empty)");
            return null;
        }
        try {
            int minutes = Math.max(1, templateSignExpireMinutes);
            return objectStorageService.signGetUrl(normalizedObjectKey, Duration.ofMinutes(minutes));
        } catch (Exception e) {
            log.error(
                "[device-templates] signGetUrl failed for objectKey={}, err={}",
                normalizedObjectKey,
                e.getMessage());
            return null;
        }
    }

    @Transactional
    public HandshakeResponse handshake(String deviceCode, String secret) {
        // Find device by deviceCode
        Device device = deviceRepository.findByDeviceCode(deviceCode)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        // Verify device status
        if (!"ACTIVE".equals(device.getStatus())) {
            throw new RuntimeException("Device is not active");
        }

        // Verify secret
        if (device.getSecret() == null || !device.getSecret().equals(secret)) {
            throw new RuntimeException("Invalid secret");
        }

        if (device.getMerchant() == null) {
            throw new RuntimeException("Device is not bound to any merchant");
        }

        // Update last seen time
        device.setLastSeenAt(LocalDateTime.now());
        deviceRepository.save(device);

        // Generate device token
        String deviceToken = jwtUtil.generateDeviceToken(device.getId(), device.getMerchant().getId());

        // Calculate expiration in seconds
        long expiresIn = jwtExpiration / 1000; // Convert milliseconds to seconds

        // Get server time in ISO 8601 format with timezone
        ZonedDateTime serverTime = ZonedDateTime.now(ZoneId.of("Asia/Shanghai"));
        String serverTimeStr = serverTime.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        return new HandshakeResponse(
                device.getId(),
                deviceToken,
                expiresIn,
                serverTimeStr
        );
    }

    public void updateDeviceHeartbeat(Long deviceId, String version) {
        if (deviceId == null) {
            log.warn("Device heartbeat rejected: deviceId is null");
            throw new RuntimeException("deviceId is required");
        }
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new RuntimeException("Device not found"));
        if (!"ACTIVE".equals(device.getStatus())) {
            log.warn("Device heartbeat rejected: deviceId={}, status={}", deviceId, device.getStatus());
            throw new RuntimeException("Device is not active");
        }
        device.setLastSeenAt(LocalDateTime.now());
        if (version != null) {
            device.setClientVersion(version);
        }
        deviceRepository.save(device);
        log.info("Device heartbeat updated: deviceId={}, success=true", deviceId);
    }

    /**
     * 设备客户端应使用 {@link #downloadUrl} 拉取 ZIP（与平台 Device API 一致）；值来自库列 {@code package_url}（列保留，供老客户端与运维）或按 {@link #packageObjectKey} 预签名。
     * {@link #packageObjectKey} 为 OSS 键元数据，客户端勿自行拼公开访问 URL。
     */
    public static class TemplateInfo {
        // New fields (stable API)
        private String templateCode;      // From Template.code
        private String versionSemver;      // From TemplateVersion.version (semver format)
        @JsonProperty("checksumSha256")
        private String checksumSha256;     // From TemplateVersion.checksum (renamed for clarity)
        /** OSS 对象键；仅供元数据/ Booth 侧索引，不是设备下载入口 */
        private String packageObjectKey;  // From TemplateVersion.packageObjectKey (OSS object key)
        
        // Deprecated fields (kept for backward compatibility, will be removed in future)
        @Deprecated
        private Long templateId;           // Deprecated: use templateCode instead
        @Deprecated
        private String version;            // Deprecated: use versionSemver instead
        
        // Other fields
        private String name;
        private String coverUrl;
        /** 模板包 HTTP(S) 下载地址；与 {@code template_versions.package_url} 同源（列长期保留），非空时优先于临时预签名 */
        private String downloadUrl;
        private Boolean enabled;
        private String updatedAt;          // ISO8601 format (UTC)

        public TemplateInfo(Long templateId, String templateCode, String name, String coverUrl,
                           String version, String versionSemver, String downloadUrl, String checksumSha256,
                           String packageObjectKey, Boolean enabled, String updatedAt) {
            // Deprecated fields
            this.templateId = templateId;
            this.version = version;
            
            // New fields
            this.templateCode = templateCode;
            this.versionSemver = versionSemver;
            this.checksumSha256 = checksumSha256;
            this.packageObjectKey = packageObjectKey;
            
            // Other fields
            this.name = name;
            this.coverUrl = coverUrl;
            this.downloadUrl = downloadUrl;
            this.enabled = enabled;
            this.updatedAt = updatedAt;
        }

        // Getters for new fields
        public String getTemplateCode() { return templateCode; }
        public String getVersionSemver() { return versionSemver; }
        @JsonProperty("checksumSha256")
        public String getChecksumSha256() { return checksumSha256; }
        public String getPackageObjectKey() { return packageObjectKey; }
        
        // Getters for deprecated fields
        @Deprecated
        public Long getTemplateId() { return templateId; }
        @Deprecated
        public String getVersion() { return version; }
        
        // Getters for other fields
        public String getName() { return name; }
        public String getCoverUrl() { return coverUrl; }
        public String getDownloadUrl() { return downloadUrl; }
        public Boolean getEnabled() { return enabled; }
        public String getUpdatedAt() { return updatedAt; }
    }

    public static class HandshakeResponse {
        private Long deviceId;
        private String deviceToken;
        private Long expiresIn;
        private String serverTime;

        public HandshakeResponse(Long deviceId, String deviceToken, Long expiresIn, String serverTime) {
            this.deviceId = deviceId;
            this.deviceToken = deviceToken;
            this.expiresIn = expiresIn;
            this.serverTime = serverTime;
        }

        public Long getDeviceId() { return deviceId; }
        public String getDeviceToken() { return deviceToken; }
        public Long getExpiresIn() { return expiresIn; }
        public String getServerTime() { return serverTime; }
    }
}
