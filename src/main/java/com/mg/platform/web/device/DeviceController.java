package com.mg.platform.web.device;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.common.util.JwtUtil;
import com.mg.platform.domain.Activity;
import com.mg.platform.service.DeviceService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/device")
@RequiredArgsConstructor
@Slf4j
public class DeviceController {
    private final DeviceService deviceService;
    private final JwtUtil jwtUtil;
    private static final long HEARTBEAT_MIN_INTERVAL_MS = 3000L;
    private static final ConcurrentHashMap<Long, Long> LAST_HEARTBEAT_MS = new ConcurrentHashMap<>();

    // Handshake anti-abuse: fixed window rate limiting.
    // Keyed primarily by deviceCode; also includes source IP (if present) for better mitigation.
    private static final long HANDSHAKE_WINDOW_MS = TimeUnit.SECONDS.toMillis(30);
    private static final int HANDSHAKE_MAX_ATTEMPTS_PER_WINDOW = 10;
    private static final int HANDSHAKE_FAILURE_AUDIT_THRESHOLD = 5;
    private static final ConcurrentHashMap<String, HandshakeBucket> HANDSHAKE_BUCKETS = new ConcurrentHashMap<>();

    private static class HandshakeBucket {
        volatile long windowStartMs = 0L;
        volatile int attempts = 0;
        volatile int failures = 0;
    }

    @PostMapping("/handshake")
    public ApiResponse<DeviceService.HandshakeResponse> handshake(
            @RequestBody HandshakeRequest request,
            HttpServletRequest httpServletRequest
    ) {
        String deviceCode = request != null ? request.getDeviceCode() : null;
        String sourceIp = httpServletRequest != null ? httpServletRequest.getRemoteAddr() : null;
        String handshakeKey = buildHandshakeKey(deviceCode, sourceIp);

        // Lightweight fixed-window rate limit before we touch secrets/device lookup.
        if (handshakeKey == null) {
            log.warn("Handshake rejected: deviceCode is null");
            return ApiResponse.error("deviceCode is required");
        }
        HandshakeBucket bucket = HANDSHAKE_BUCKETS.compute(handshakeKey, (k, v) -> {
            long now = System.currentTimeMillis();
            if (v == null) v = new HandshakeBucket();
            if (now - v.windowStartMs >= HANDSHAKE_WINDOW_MS) {
                v.windowStartMs = now;
                v.attempts = 0;
                v.failures = 0;
            }
            v.attempts += 1;
            return v;
        });
        long now = System.currentTimeMillis();
        if (bucket != null && now - bucket.windowStartMs < HANDSHAKE_WINDOW_MS
                && bucket.attempts > HANDSHAKE_MAX_ATTEMPTS_PER_WINDOW) {
            log.warn("Handshake rate-limited: deviceCode={}, ip={}, attemptsInWindow={}",
                    deviceCode, sourceIp, bucket.attempts);
            return ApiResponse.error("Too many handshake requests, please retry later");
        }

        try {
            DeviceService.HandshakeResponse response = deviceService.handshake(deviceCode, request.getSecret());
            // reset failure counter on success (optional but reduces noise)
            HandshakeBucket b = HANDSHAKE_BUCKETS.get(handshakeKey);
            if (b != null) b.failures = 0;
            log.info("Handshake accepted: deviceCode={}, deviceId={}, ip={}",
                    deviceCode, response != null ? response.getDeviceId() : null, sourceIp);
            return ApiResponse.success(response);
        } catch (RuntimeException e) {
            HandshakeBucket b = HANDSHAKE_BUCKETS.get(handshakeKey);
            if (b != null) b.failures += 1;
            int failures = b != null ? b.failures : 1;
            if (failures >= HANDSHAKE_FAILURE_AUDIT_THRESHOLD) {
                log.warn("Handshake failed repeatedly: deviceCode={}, ip={}, failures={}, reason={}",
                        deviceCode, sourceIp, failures, e.getMessage());
            } else {
                log.warn("Handshake failed: deviceCode={}, ip={}, failures={}, reason={}",
                        deviceCode, sourceIp, failures, e.getMessage());
            }
            return ApiResponse.error(e.getMessage());
        } catch (Exception e) {
            HandshakeBucket b = HANDSHAKE_BUCKETS.get(handshakeKey);
            if (b != null) b.failures += 1;
            return ApiResponse.error("Internal server error: " + e.getMessage());
        }
    }

    private String buildHandshakeKey(String deviceCode, String sourceIp) {
        if (deviceCode == null || deviceCode.isBlank()) return null;
        String normalized = deviceCode.trim();
        // IP optional: helps reduce cross-device amplification. If missing, fall back to deviceCode only.
        if (sourceIp == null || sourceIp.isBlank()) {
            return "deviceCode:" + normalized;
        }
        return "deviceCode:" + normalized + "|ip:" + sourceIp;
    }

    @PostMapping("/heartbeat")
    public ApiResponse<Map<String, String>> heartbeat(@RequestBody HeartbeatRequest request) {
        Long deviceId = request != null ? request.getDeviceId() : null;
        try {
            if (deviceId == null) {
                log.warn("Device heartbeat rejected: deviceId=null, reason=missing_device_id");
                return ApiResponse.error("deviceId is required");
            }

            long now = System.currentTimeMillis();
            Long previous = LAST_HEARTBEAT_MS.put(deviceId, now);
            if (previous != null && (now - previous) < HEARTBEAT_MIN_INTERVAL_MS) {
                LAST_HEARTBEAT_MS.put(deviceId, previous);
                log.warn(
                        "Device heartbeat rejected: deviceId={}, success=false, reason=rate_limited, intervalMs={}",
                        deviceId,
                        (now - previous));
                return ApiResponse.error("Heartbeat too frequent");
            }

            deviceService.updateDeviceHeartbeat(deviceId, request.getVersion());
            Map<String, String> result = new HashMap<>();
            result.put("status", "OK");
            log.info("Device heartbeat accepted: deviceId={}, success=true", deviceId);
            return ApiResponse.success(result);
        } catch (Exception e) {
            log.warn(
                    "Device heartbeat failed: deviceId={}, success=false, reason={}",
                    deviceId,
                    e.getMessage());
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{deviceId}/activities")
    public ApiResponse<List<ActivityDto>> getDeviceActivities(
            @PathVariable Long deviceId,
            HttpServletRequest request
    ) {
        try {
            // Extract and validate device token
            String token = extractBearerToken(request);
            if (token == null) {
                return ApiResponse.error("Missing or invalid Authorization header");
            }

            // Validate device token and check deviceId matches
            if (!jwtUtil.validateDeviceToken(token, deviceId)) {
                return ApiResponse.error("Invalid or unauthorized device token");
            }

            // Get activities for the device
            List<Activity> activities = deviceService.getDeviceActivities(deviceId);
            List<ActivityDto> dtos = activities.stream()
                    .map(a -> new ActivityDto(
                            a.getId(),
                            a.getName(),
                            a.getStatus(),
                            a.getStartAt(),
                            a.getEndAt()
                    ))
                    .toList();
            return ApiResponse.success(dtos);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{deviceId}/activities/{activityId}/templates")
    public ResponseEntity<ApiResponse<List<DeviceService.TemplateInfo>>> getActivityTemplates(
            @PathVariable Long deviceId,
            @PathVariable Long activityId,
            HttpServletRequest request
    ) {
        try {
            // Extract and validate device token
            String token = extractBearerToken(request);
            if (token == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error("Missing or invalid Authorization header"));
            }

            // Validate device token and check deviceId matches
            if (!jwtUtil.validateDeviceToken(token, deviceId)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error("Invalid or unauthorized device token"));
            }

            // Get templates for the activity
            // This will throw RuntimeException if device is not bound to activity
            List<DeviceService.TemplateInfo> templates = deviceService.getActivityTemplates(deviceId, activityId);
            return ResponseEntity.ok(ApiResponse.success(templates));
        } catch (RuntimeException e) {
            // Check if it's a permission error (device not bound to activity)
            if (e.getMessage() != null && e.getMessage().contains("does not have access")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error("Device does not have access to this activity"));
            }
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @Data
    static class HandshakeRequest {
        private String deviceCode;
        private String secret;
    }

    @Data
    static class HeartbeatRequest {
        private Long deviceId;
        private String version;
        private String status;
    }

    /**
     * Extract Bearer token from Authorization header
     */
    private String extractBearerToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    @Data
    static class ActivityDto {
        private Long activityId;
        private String name;
        private String status;
        private java.time.LocalDateTime startAt;
        private java.time.LocalDateTime endAt;

        public ActivityDto(Long activityId, String name, String status,
                          java.time.LocalDateTime startAt, java.time.LocalDateTime endAt) {
            this.activityId = activityId;
            this.name = name;
            this.status = status;
            this.startAt = startAt;
            this.endAt = endAt;
        }
    }
}
