package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.common.config.SystemConfigHolder;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kkumz -> SyncCMS / SyncShop 서비스 간 표준 REST API 클라이언트
 * X-Sync-Access-Key / X-Sync-Secret-Key 인증 헤더를 동적 주입하며,
 * kkumz_api_access_key 테이블 및 sys_config 설정을 실시간 연동한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SyncServiceApiClient {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Value("${kkumz.integration.cms-base-url:}")
    private String defaultCmsBaseUrl;

    @Value("${kkumz.integration.cms-access-key:}")
    private String defaultCmsAccessKey;

    @Value("${kkumz.integration.cms-secret-key:}")
    private String defaultCmsSecretKey;

    @Value("${kkumz.integration.shop-base-url:}")
    private String defaultShopBaseUrl;

    @Value("${kkumz.integration.shop-access-key:}")
    private String defaultShopAccessKey;

    @Value("${kkumz.integration.shop-secret-key:}")
    private String defaultShopSecretKey;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(500))
            .build();

    private final Map<String, Long> unreachableUntilEpochMs = new ConcurrentHashMap<>();

    private String resolveCmsBaseUrl() {
        return resolveEffectiveBaseUrl(
                SystemConfigHolder.getValue("kkumz.integration.cms.base-url", defaultCmsBaseUrl),
                defaultCmsBaseUrl
        );
    }

    private String resolveCmsAccessKey() {
        return SystemConfigHolder.getValue("kkumz.integration.cms.access-key", defaultCmsAccessKey);
    }

    private String resolveCmsSecretKey() {
        return SystemConfigHolder.getValue("kkumz.integration.cms.secret-key", defaultCmsSecretKey);
    }

    private String resolveShopBaseUrl() {
        return resolveEffectiveBaseUrl(
                SystemConfigHolder.getValue("kkumz.integration.shop.base-url", defaultShopBaseUrl),
                defaultShopBaseUrl
        );
    }

    /**
     * 컨테이너/운영 환경(비-루프백 기본 엔드포인트 구성)에서 DB 초기 시드의 loopback 주소가
     * 서비스 간 통신을 가로채지 않도록 유효 엔드포인트를 정규화합니다.
     */
    String resolveEffectiveBaseUrl(String configuredUrl, String envDefaultUrl) {
        String configured = trimTrailingSlash(configuredUrl);
        String envDefault = trimTrailingSlash(envDefaultUrl);
        if (!StringUtils.hasText(configured)) {
            return envDefault;
        }
        if (isLoopbackEndpoint(configured) && StringUtils.hasText(envDefault) && !isLoopbackEndpoint(envDefault)) {
            return envDefault;
        }
        return configured;
    }

    private boolean isLoopbackEndpoint(String url) {
        if (!StringUtils.hasText(url)) {
            return false;
        }
        try {
            String host = URI.create(url).getHost();
            return host != null && ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "::1".equals(host));
        } catch (Exception e) {
            return false;
        }
    }

    private String formatExceptionReason(Throwable e) {
        if (e == null) {
            return "UnknownError";
        }
        Throwable current = e;
        while (current != null) {
            if (StringUtils.hasText(current.getMessage())) {
                return current.getClass().getSimpleName() + ": " + current.getMessage();
            }
            if (current.getCause() == null || current.getCause() == current) {
                return current.getClass().getSimpleName();
            }
            current = current.getCause();
        }
        return e.getClass().getSimpleName();
    }

    private String resolveShopAccessKey() {
        return SystemConfigHolder.getValue("kkumz.integration.shop.access-key", defaultShopAccessKey);
    }

    private String resolveShopSecretKey() {
        return SystemConfigHolder.getValue("kkumz.integration.shop.secret-key", defaultShopSecretKey);
    }

    private long resolveCircuitCooldownMs() {
        return SystemConfigHolder.getLong("kkumz.integration.circuit-cooldown-ms", 300_000L);
    }

    public boolean isServiceCircuitOpen(String serviceCode) {
        return isCircuitOpen(serviceCode);
    }

    private boolean isCircuitOpen(String serviceCode) {
        if (!StringUtils.hasText(serviceCode)) {
            return false;
        }
        Long until = unreachableUntilEpochMs.get(serviceCode.toUpperCase());
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() < until) {
            return true;
        }
        unreachableUntilEpochMs.remove(serviceCode.toUpperCase());
        return false;
    }

    private void markCircuitOpen(String serviceCode) {
        if (StringUtils.hasText(serviceCode)) {
            unreachableUntilEpochMs.put(serviceCode.toUpperCase(), System.currentTimeMillis() + resolveCircuitCooldownMs());
        }
    }

    private void markCircuitClosed(String serviceCode) {
        if (StringUtils.hasText(serviceCode)) {
            unreachableUntilEpochMs.remove(serviceCode.toUpperCase());
        }
    }

    @Getter
    @Builder
    public static class ServiceEndpointCredentials {
        private final String keyId;
        private final String serviceCode;
        private final String baseUrl;
        private final String accessKey;
        private final String secretKey;
    }

    @Getter
    @Builder
    public static class ServiceRegistryEntry {
        private final String serviceCode;
        private final String verifyPath;
        private final String baseUrlConfigKey;
        private final String accessKeyConfigKey;
        private final String secretKeyConfigKey;
        private final String keyPrefix;
        private final String secretPrefix;
        private final List<String> defaultOutboundScopes;
    }

    public ServiceRegistryEntry resolveServiceRegistryEntry(String serviceCode) {
        if (!StringUtils.hasText(serviceCode)) {
            throw new IllegalArgumentException("외부 서비스 코드(serviceCode)는 필수입니다.");
        }
        String normalized = serviceCode.trim().toUpperCase(Locale.ROOT);
        Map<String, ServiceRegistryEntry> registry = loadServiceRegistry();
        ServiceRegistryEntry entry = registry.get(normalized);
        if (entry == null) {
            throw new IllegalArgumentException("등록되지 않은 외부 서비스 코드입니다: " + normalized);
        }
        return entry;
    }

    private Map<String, ServiceRegistryEntry> loadServiceRegistry() {
        String registryJson = SystemConfigHolder.getValue("kkumz.integration.service-registry-json", "");
        if (!StringUtils.hasText(registryJson) && jdbcTemplate != null) {
            try {
                List<Map<String, Object>> cfgRows = jdbcTemplate.queryForList(
                        "SELECT config_value FROM sys_config WHERE config_key = 'kkumz.integration.service-registry-json' AND status = 1 LIMIT 1"
                );
                if (!cfgRows.isEmpty() && cfgRows.get(0).get("config_value") != null) {
                    registryJson = String.valueOf(cfgRows.get(0).get("config_value"));
                }
            } catch (Exception e) {
                log.debug("sys_config 서비스 레지스트리 DB 조회 생략: {}", e.getMessage());
            }
        }

        Map<String, ServiceRegistryEntry> parsed = new LinkedHashMap<>();
        if (StringUtils.hasText(registryJson)) {
            try {
                Map<String, Map<String, Object>> raw = objectMapper.readValue(
                        registryJson, new TypeReference<Map<String, Map<String, Object>>>() {});
                for (Map.Entry<String, Map<String, Object>> e : raw.entrySet()) {
                    String code = e.getKey().trim().toUpperCase(Locale.ROOT);
                    Map<String, Object> v = e.getValue() != null ? e.getValue() : Map.of();
                    List<String> scopes = v.get("defaultOutboundScopes") instanceof List<?> sl
                            ? sl.stream().map(String::valueOf).toList()
                            : List.of();
                    parsed.put(code, ServiceRegistryEntry.builder()
                            .serviceCode(code)
                            .verifyPath(String.valueOf(v.getOrDefault("verifyPath", "")))
                            .baseUrlConfigKey(String.valueOf(v.getOrDefault("baseUrlConfigKey", "")))
                            .accessKeyConfigKey(String.valueOf(v.getOrDefault("accessKeyConfigKey", "")))
                            .secretKeyConfigKey(String.valueOf(v.getOrDefault("secretKeyConfigKey", "")))
                            .keyPrefix(String.valueOf(v.getOrDefault("keyPrefix", "ak_")))
                            .secretPrefix(String.valueOf(v.getOrDefault("secretPrefix", "sk_")))
                            .defaultOutboundScopes(scopes)
                            .build());
                }
            } catch (Exception e) {
                throw new IllegalStateException("kkumz.integration.service-registry-json 설정 파싱에 실패했습니다.", e);
            }
        }
        return parsed;
    }

    public String resolveConfiguredBaseUrl(String serviceCode) {
        ServiceRegistryEntry entry = resolveServiceRegistryEntry(serviceCode);
        String envDefault = resolveEnvFallback(entry.getBaseUrlConfigKey());
        return resolveEffectiveBaseUrl(SystemConfigHolder.getValue(entry.getBaseUrlConfigKey(), envDefault), envDefault);
    }

    private String resolveEnvFallback(String configKey) {
        if (!StringUtils.hasText(configKey)) {
            return "";
        }
        Map<String, String> envDefaults = new LinkedHashMap<>();
        envDefaults.put("kkumz.integration.cms.base-url", defaultCmsBaseUrl != null ? defaultCmsBaseUrl : "");
        envDefaults.put("kkumz.integration.cms.access-key", defaultCmsAccessKey != null ? defaultCmsAccessKey : "");
        envDefaults.put("kkumz.integration.cms.secret-key", defaultCmsSecretKey != null ? defaultCmsSecretKey : "");
        envDefaults.put("kkumz.integration.shop.base-url", defaultShopBaseUrl != null ? defaultShopBaseUrl : "");
        envDefaults.put("kkumz.integration.shop.access-key", defaultShopAccessKey != null ? defaultShopAccessKey : "");
        envDefaults.put("kkumz.integration.shop.secret-key", defaultShopSecretKey != null ? defaultShopSecretKey : "");
        return envDefaults.getOrDefault(configKey.trim(), "");
    }

    public ServiceEndpointCredentials resolveCredentials(String serviceCode) {
        ServiceRegistryEntry entry = resolveServiceRegistryEntry(serviceCode);
        String normalizedCode = entry.getServiceCode();
        String fallbackBaseUrl = resolveConfiguredBaseUrl(normalizedCode);
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    """
                    SELECT id, service_code, base_url, access_key, secret_key
                    FROM kkumz_api_access_key
                    WHERE direction = 'OUTBOUND'
                      AND service_code = ?
                      AND status = 'ACTIVE'
                    ORDER BY updated_at DESC
                    LIMIT 1
                    """,
                    normalizedCode
            );
            if (!rows.isEmpty()) {
                Map<String, Object> row = rows.get(0);
                String dbBaseUrl = row.get("base_url") != null ? String.valueOf(row.get("base_url")).trim() : "";
                String effectiveBaseUrl = resolveEffectiveBaseUrl(dbBaseUrl, fallbackBaseUrl);
                return ServiceEndpointCredentials.builder()
                        .keyId(String.valueOf(row.get("id")))
                        .serviceCode(normalizedCode)
                        .baseUrl(effectiveBaseUrl)
                        .accessKey(String.valueOf(row.get("access_key")))
                        .secretKey(String.valueOf(row.get("secret_key")))
                        .build();
            }
        } catch (Exception e) {
            log.debug("kkumz_api_access_key 조회 생략 또는 설정값 사용 ({}): {}", normalizedCode, e.getMessage());
        }

        String fallbackAccessKey = SystemConfigHolder.getValue(
                entry.getAccessKeyConfigKey(), resolveEnvFallback(entry.getAccessKeyConfigKey()));
        String fallbackSecretKey = SystemConfigHolder.getValue(
                entry.getSecretKeyConfigKey(), resolveEnvFallback(entry.getSecretKeyConfigKey()));

        return ServiceEndpointCredentials.builder()
                .keyId(null)
                .serviceCode(normalizedCode)
                .baseUrl(trimTrailingSlash(fallbackBaseUrl))
                .accessKey(fallbackAccessKey)
                .secretKey(fallbackSecretKey)
                .build();
    }

    private void recordKeyUsage(String keyId) {
        if (!StringUtils.hasText(keyId)) {
            return;
        }
        try {
            jdbcTemplate.update(
                    "UPDATE kkumz_api_access_key SET last_used_at = NOW(), call_count = COALESCE(call_count, 0) + 1 WHERE id = ?",
                    keyId
            );
        } catch (Exception e) {
            log.debug("API Key 사용 이력 업데이트 실패 ({}): {}", keyId, e.getMessage());
        }
    }

    /**
     * 1. 서비스 연동 상태 및 Access Key 실시간 검증
     */
    public Map<String, Object> verifyServiceConnection(
            String serviceCode,
            String baseUrlOverride,
            String accessKeyOverride,
            String secretKeyOverride,
            String keyIdToRecord) {
        ServiceEndpointCredentials creds = resolveCredentials(serviceCode);
        String baseUrl = StringUtils.hasText(baseUrlOverride) ? trimTrailingSlash(baseUrlOverride) : creds.getBaseUrl();
        String accessKey = StringUtils.hasText(accessKeyOverride) ? accessKeyOverride.trim() : creds.getAccessKey();
        String secretKey = StringUtils.hasText(secretKeyOverride) ? secretKeyOverride.trim() : creds.getSecretKey();

        ServiceRegistryEntry entry = resolveServiceRegistryEntry(serviceCode);
        String verifyPath = entry.getVerifyPath();
        if (!StringUtils.hasText(verifyPath)) {
            throw new IllegalStateException("서비스 검증 경로(verifyPath)가 설정되지 않았습니다: " + entry.getServiceCode());
        }

        long startMs = System.currentTimeMillis();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("serviceCode", serviceCode);
        result.put("endpoint", baseUrl + verifyPath);
        result.put("accessKey", accessKey);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + verifyPath))
                    .timeout(Duration.ofSeconds(6))
                    .header("Accept", "application/json")
                    .header("X-Sync-Access-Key", accessKey)
                    .header("X-Sync-Secret-Key", secretKey)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            long latencyMs = System.currentTimeMillis() - startMs;
            result.put("latencyMs", latencyMs);
            result.put("httpStatus", response.statusCode());

            Map<String, Object> parsed = parseJsonMap(response.body());
            Object codeObj = parsed.get("code");
            int apiCode = codeObj instanceof Number num ? num.intValue() : response.statusCode();
            boolean ok = response.statusCode() == 200 && apiCode == 200;

            result.put("verified", ok);
            result.put("message", ok ? "연동 인증 및 헬스체크 성공" : String.valueOf(parsed.getOrDefault("message", "인증 실패")));
            if (parsed.get("data") instanceof Map<?, ?> dataMap) {
                result.put("remoteData", dataMap);
            }
            if (ok) {
                markCircuitClosed(serviceCode);
                recordKeyUsage(StringUtils.hasText(keyIdToRecord) ? keyIdToRecord : creds.getKeyId());
            }
            return result;
        } catch (Exception e) {
            markCircuitOpen(serviceCode);
            String reason = formatExceptionReason(e);
            result.put("verified", false);
            result.put("latencyMs", System.currentTimeMillis() - startMs);
            result.put("message", "원격 서비스 연결 실패: " + reason);
            return result;
        }
    }

    /**
     * 2. SyncShop 멀티사이트 부트스트랩 조회 (상품 + 최근 주문)
     */
    public Map<String, Object> fetchShopBootstrap(Long shopSiteId, String siteSlug) {
        String identifier = StringUtils.hasText(siteSlug)
                ? encodeSegment(siteSlug)
                : (shopSiteId != null ? String.valueOf(shopSiteId) : "default");
        return callGet("SYNC_SHOP", "/api/v1/shop/portal/site/" + identifier + "/bootstrap", shopSiteId, siteSlug);
    }

    /**
     * 3. SyncShop 신규 브랜드 스토어 자동 프로비저닝
     */
    public Map<String, Object> provisionShopSite(
            String siteSlug,
            String siteName,
            String brandSlogan,
            String themeColor,
            String category) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("siteSlug", siteSlug);
        payload.put("siteName", siteName);
        payload.put("brandSlogan", brandSlogan);
        payload.put("themeColor", themeColor);
        payload.put("category", category);
        return callPost("SYNC_SHOP", "/api/v1/shop/portal/site/provision", null, siteSlug, payload);
    }

    /**
     * 4. SyncShop 멀티사이트 즉시 주문 생성
     */
    public Map<String, Object> createShopOrder(
            Long shopSiteId,
            String siteSlug,
            Map<String, Object> orderPayload) {
        String identifier = StringUtils.hasText(siteSlug)
                ? encodeSegment(siteSlug)
                : (shopSiteId != null ? String.valueOf(shopSiteId) : "default");
        return callPost("SYNC_SHOP", "/api/v1/shop/portal/site/" + identifier + "/order", shopSiteId, siteSlug, orderPayload);
    }

    /**
     * 5. SyncShop 주문 단건 조회 (PG 승인 전 서버 원장 금액·소유자 검증용)
     */
    public Map<String, Object> fetchShopOrder(
            Long shopSiteId,
            String siteSlug,
            String orderSn) {
        String identifier = StringUtils.hasText(siteSlug)
                ? encodeSegment(siteSlug)
                : (shopSiteId != null ? String.valueOf(shopSiteId) : "default");
        return callGet("SYNC_SHOP", "/api/v1/shop/portal/site/" + identifier + "/order/" + encodeSegment(orderSn), shopSiteId, siteSlug);
    }

    /**
     * 6. SyncShop PG 결제 승인 완료 반영
     */
    public Map<String, Object> confirmShopOrderPayment(
            Long shopSiteId,
            String siteSlug,
            Map<String, Object> paymentPayload) {
        String identifier = StringUtils.hasText(siteSlug)
                ? encodeSegment(siteSlug)
                : (shopSiteId != null ? String.valueOf(shopSiteId) : "default");
        return callPost("SYNC_SHOP", "/api/v1/shop/portal/site/" + identifier + "/order/confirm-payment", shopSiteId, siteSlug, paymentPayload);
    }

    /**
     * 7. SyncCMS 멀티사이트 부트스트랩 조회 (아티클 + 배너 + 동적 폼)
     */
    public Map<String, Object> fetchCmsBootstrap(Long cmsSiteId, String siteSlug) {
        String identifier = cmsSiteId != null
                ? String.valueOf(cmsSiteId)
                : (StringUtils.hasText(siteSlug) ? encodeSegment(siteSlug) : "default");
        return callGet("SYNC_CMS", "/api/v1/cms/multisite/" + identifier + "/bootstrap", cmsSiteId, siteSlug);
    }

    /**
     * 8. SyncCMS 신규 멀티사이트 자동 프로비저닝
     */
    public Map<String, Object> provisionCmsSite(
            String siteSlug,
            String siteName,
            String brandSlogan) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("siteSlug", siteSlug);
        payload.put("siteName", siteName);
        payload.put("brandSlogan", brandSlogan);
        return callPost("SYNC_CMS", "/api/v1/cms/multisite/provision", null, siteSlug, payload);
    }

    /**
     * 9. SyncCMS 멀티사이트 온라인 폼 신청 제출
     */
    public Map<String, Object> submitCmsForm(
            Long cmsSiteId,
            String siteSlug,
            Map<String, Object> formPayload) {
        String identifier = cmsSiteId != null
                ? String.valueOf(cmsSiteId)
                : (StringUtils.hasText(siteSlug) ? encodeSegment(siteSlug) : "default");
        return callPost("SYNC_CMS", "/api/v1/cms/multisite/" + identifier + "/form-submit", cmsSiteId, siteSlug, formPayload);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> callGet(String serviceCode, String path, Long siteId, String siteSlug) {
        if (isCircuitOpen(serviceCode)) {
            throw new IllegalStateException(serviceCode + " 원격 엔드포인트 서킷 오픈 상태입니다. 잠시 후 다시 시도해 주세요.");
        }
        ServiceEndpointCredentials creds = resolveCredentials(serviceCode);
        String url = creds.getBaseUrl() + path;
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(1000))
                    .header("Accept", "application/json")
                    .header("X-Sync-Access-Key", creds.getAccessKey())
                    .header("X-Sync-Secret-Key", creds.getSecretKey());
            if (siteId != null) {
                builder.header("X-Site-Id", String.valueOf(siteId));
            }
            if (StringUtils.hasText(siteSlug)) {
                builder.header("X-Site-Slug", siteSlug);
            }
            HttpResponse<String> response = httpClient.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            markCircuitClosed(serviceCode);
            recordKeyUsage(creds.getKeyId());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                Map<String, Object> envelope = parseJsonMap(response.body());
                Object codeObj = envelope.get("code");
                if (codeObj instanceof Number num && num.intValue() != 200) {
                    throw new IllegalStateException(serviceCode + " API returned error code " + num + ": " + envelope.get("message"));
                }
                if (envelope.get("data") instanceof Map<?, ?> dataMap) {
                    return new LinkedHashMap<>((Map<String, Object>) dataMap);
                }
                return envelope;
            }
            throw new IllegalStateException(serviceCode + " HTTP " + response.statusCode() + " from " + url);
        } catch (Exception e) {
            markCircuitOpen(serviceCode);
            String reason = formatExceptionReason(e);
            log.warn("[SyncServiceApiClient] GET {} 호출 실패: {}", url, reason);
            throw new IllegalStateException(serviceCode + " API 연동 오류: " + reason, e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> callPost(String serviceCode, String path, Long siteId, String siteSlug, Map<String, Object> payload) {
        if (isCircuitOpen(serviceCode)) {
            throw new IllegalStateException(serviceCode + " 원격 엔드포인트 서킷 오픈 상태입니다. 잠시 후 다시 시도해 주세요.");
        }
        ServiceEndpointCredentials creds = resolveCredentials(serviceCode);
        String url = creds.getBaseUrl() + path;
        try {
            String jsonBody = objectMapper.writeValueAsString(payload != null ? payload : Map.of());
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(1000))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json;charset=UTF-8")
                    .header("X-Sync-Access-Key", creds.getAccessKey())
                    .header("X-Sync-Secret-Key", creds.getSecretKey());
            if (siteId != null) {
                builder.header("X-Site-Id", String.valueOf(siteId));
            }
            if (StringUtils.hasText(siteSlug)) {
                builder.header("X-Site-Slug", siteSlug);
            }
            HttpResponse<String> response = httpClient.send(
                    builder.POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
            markCircuitClosed(serviceCode);
            recordKeyUsage(creds.getKeyId());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                Map<String, Object> envelope = parseJsonMap(response.body());
                Object codeObj = envelope.get("code");
                if (codeObj instanceof Number num && num.intValue() != 200) {
                    throw new IllegalStateException(serviceCode + " API returned error code " + num + ": " + envelope.get("message"));
                }
                if (envelope.get("data") instanceof Map<?, ?> dataMap) {
                    return new LinkedHashMap<>((Map<String, Object>) dataMap);
                }
                return envelope;
            }
            throw new IllegalStateException(serviceCode + " HTTP " + response.statusCode() + " from " + url);
        } catch (Exception e) {
            markCircuitOpen(serviceCode);
            String reason = formatExceptionReason(e);
            log.warn("[SyncServiceApiClient] POST {} 호출 실패: {}", url, reason);
            throw new IllegalStateException(serviceCode + " API 연동 오류: " + reason, e);
        }
    }

    private Map<String, Object> parseJsonMap(String body) {
        if (!StringUtils.hasText(body)) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(body, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String trimTrailingSlash(String url) {
        if (!StringUtils.hasText(url)) {
            return "";
        }
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private String encodeSegment(String value) {
        return URLEncoder.encode(value.trim(), StandardCharsets.UTF_8);
    }
}
