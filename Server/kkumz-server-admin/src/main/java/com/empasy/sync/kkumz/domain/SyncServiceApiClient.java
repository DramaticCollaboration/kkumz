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

    @Value("${kkumz.integration.cms-enabled:false}")
    private boolean defaultCmsEnabled;

    @Value("${kkumz.integration.cms-base-url:}")
    private String defaultCmsBaseUrl;

    @Value("${kkumz.integration.cms-access-key:}")
    private String defaultCmsAccessKey;

    @Value("${kkumz.integration.cms-secret-key:}")
    private String defaultCmsSecretKey;

    @Value("${kkumz.integration.shop-base-url:}")
    private String defaultShopBaseUrl;

    @Value("${kkumz.integration.shop-admin-base-url:}")
    private String defaultShopAdminBaseUrl;

    @Value("${kkumz.integration.shop-admin-web-url:}")
    private String defaultShopAdminWebUrl;

    @Value("${kkumz.integration.shop-search-base-url:}")
    private String defaultShopSearchBaseUrl;

    @Value("${kkumz.integration.shop-access-key:}")
    private String defaultShopAccessKey;

    @Value("${kkumz.integration.shop-secret-key:}")
    private String defaultShopSecretKey;

    private static final int CIRCUIT_FAILURE_THRESHOLD = 5;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    private final Map<String, Long> unreachableUntilEpochMs = new ConcurrentHashMap<>();
    private final Map<String, java.util.concurrent.atomic.AtomicInteger> consecutiveFailures = new ConcurrentHashMap<>();

    public boolean isCmsEnabled() {
        String raw = SystemConfigHolder.getValue("kkumz.integration.cms.enabled", String.valueOf(defaultCmsEnabled));
        return "true".equalsIgnoreCase(raw != null ? raw.trim() : "");
    }

    public String resolveShopAdminBaseUrl() {
        return resolveEffectiveBaseUrl(
                SystemConfigHolder.getValue("kkumz.integration.shop.admin-base-url", defaultShopAdminBaseUrl),
                defaultShopAdminBaseUrl
        );
    }

    public String resolveShopAdminWebUrl() {
        return resolveEffectiveBaseUrl(
                SystemConfigHolder.getValue("kkumz.integration.shop.admin-web-url", defaultShopAdminWebUrl),
                defaultShopAdminWebUrl
        );
    }

    public String resolveShopSearchBaseUrl() {
        return resolveEffectiveBaseUrl(
                SystemConfigHolder.getValue("kkumz.integration.shop.search-base-url", defaultShopSearchBaseUrl),
                defaultShopSearchBaseUrl
        );
    }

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
        if (StringUtils.hasText(defaultShopAccessKey)) {
            return defaultShopAccessKey;
        }
        return SystemConfigHolder.getValue("kkumz.integration.shop.access-key", defaultShopAccessKey);
    }

    private String resolveShopSecretKey() {
        if (StringUtils.hasText(defaultShopSecretKey)) {
            return defaultShopSecretKey;
        }
        return SystemConfigHolder.getValue("kkumz.integration.shop.secret-key", defaultShopSecretKey);
    }

    private long resolveCircuitCooldownMs() {
        return SystemConfigHolder.getLong("kkumz.integration.circuit-cooldown-ms", 30_000L);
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
        consecutiveFailures.remove(serviceCode.toUpperCase());
        return false;
    }

    private void recordCircuitFailure(String serviceCode) {
        if (!StringUtils.hasText(serviceCode)) {
            return;
        }
        String key = serviceCode.toUpperCase();
        int count = consecutiveFailures.computeIfAbsent(key, k -> new java.util.concurrent.atomic.AtomicInteger(0))
                .incrementAndGet();
        if (count >= CIRCUIT_FAILURE_THRESHOLD) {
            unreachableUntilEpochMs.put(key, System.currentTimeMillis() + resolveCircuitCooldownMs());
            log.warn("[SyncServiceApiClient] Circuit opened for {} after {} consecutive failures (cooldown={}ms)",
                    key, count, resolveCircuitCooldownMs());
        }
    }

    private void markCircuitOpen(String serviceCode) {
        recordCircuitFailure(serviceCode);
    }

    private void markCircuitClosed(String serviceCode) {
        if (StringUtils.hasText(serviceCode)) {
            String key = serviceCode.toUpperCase();
            unreachableUntilEpochMs.remove(key);
            consecutiveFailures.remove(key);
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
        String envAccessKey = resolveEnvFallback(entry.getAccessKeyConfigKey());
        String envSecretKey = resolveEnvFallback(entry.getSecretKeyConfigKey());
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
                String dbAccessKey = row.get("access_key") != null ? String.valueOf(row.get("access_key")).trim() : "";
                String dbSecretKey = row.get("secret_key") != null ? String.valueOf(row.get("secret_key")).trim() : "";
                return ServiceEndpointCredentials.builder()
                        .keyId(String.valueOf(row.get("id")))
                        .serviceCode(normalizedCode)
                        .baseUrl(effectiveBaseUrl)
                        .accessKey(StringUtils.hasText(envAccessKey) ? envAccessKey : dbAccessKey)
                        .secretKey(StringUtils.hasText(envSecretKey) ? envSecretKey : dbSecretKey)
                        .build();
            }
        } catch (Exception e) {
            log.debug("kkumz_api_access_key 조회 생략 또는 설정값 사용 ({}): {}", normalizedCode, e.getMessage());
        }

        String fallbackAccessKey = StringUtils.hasText(envAccessKey)
                ? envAccessKey
                : SystemConfigHolder.getValue(entry.getAccessKeyConfigKey(), "");
        String fallbackSecretKey = StringUtils.hasText(envSecretKey)
                ? envSecretKey
                : SystemConfigHolder.getValue(entry.getSecretKeyConfigKey(), "");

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
     * 6-2. SyncShop 카탈로그(카테고리·상품·SKU·아티클·FAQ) 멱등 동기화
     */
    public Map<String, Object> syncShopCatalog(
            Long shopSiteId,
            String siteSlug,
            Map<String, Object> catalogPayload) {
        String identifier = StringUtils.hasText(siteSlug)
                ? encodeSegment(siteSlug)
                : (shopSiteId != null ? String.valueOf(shopSiteId) : "default");
        return callPost("SYNC_SHOP", "/api/v1/shop/portal/site/" + identifier + "/catalog/sync", shopSiteId, siteSlug, catalogPayload);
    }

    /**
     * 6-3. SyncShop 내장 CMS 콘텐츠(공지/FAQ/매거진/배너) 조회 (SyncCMS 무의존 대체)
     */
    public Map<String, Object> fetchShopCmsContent(Long shopSiteId, String siteSlug) {
        String identifier = StringUtils.hasText(siteSlug)
                ? encodeSegment(siteSlug)
                : (shopSiteId != null ? String.valueOf(shopSiteId) : "default");
        return callGet("SYNC_SHOP", "/api/v1/shop/portal/site/" + identifier + "/cms", shopSiteId, siteSlug);
    }

    /**
     * 6-4. SyncShop 비회원 주문 조회 (orderSn + receiverPhone 또는 guestAccessToken)
     */
    public Map<String, Object> lookupGuestShopOrder(Long shopSiteId, String siteSlug, Map<String, Object> payload) {
        return callPost("SYNC_SHOP", "/api/v1/shop/portal/order/guest/lookup", shopSiteId, siteSlug, payload);
    }

    /**
     * 6-5. SyncShop Search 멀티테넌트 상품 검색 프록시
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> searchShopProducts(Long shopSiteId, Map<String, String> queryParams) {
        String searchBase = resolveShopSearchBaseUrl();
        if (!StringUtils.hasText(searchBase)) {
            throw new IllegalStateException("SyncShop Search URL(kkumz.integration.shop-search-base-url)이 설정되지 않았습니다.");
        }
        StringBuilder qs = new StringBuilder();
        if (shopSiteId != null && shopSiteId > 0) {
            qs.append("siteId=").append(shopSiteId);
        }
        if (queryParams != null) {
            for (Map.Entry<String, String> entry : queryParams.entrySet()) {
                if (StringUtils.hasText(entry.getValue())) {
                    if (!qs.isEmpty()) {
                        qs.append("&");
                    }
                    qs.append(encodeSegment(entry.getKey())).append("=").append(encodeSegment(entry.getValue()));
                }
            }
        }
        String url = searchBase + "/api/v1/shop/search/product/search" + (qs.isEmpty() ? "" : "?" + qs);
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/json");
            if (shopSiteId != null && shopSiteId > 0) {
                builder.header("X-Site-Id", String.valueOf(shopSiteId));
            }
            HttpResponse<String> response = httpClient.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            Map<String, Object> envelope = parseJsonMap(response.body());
            if (response.statusCode() >= 400 && response.statusCode() < 500) {
                throw new com.empasy.sync.kkumz.common.RemoteBusinessException(
                        response.statusCode(),
                        String.valueOf(envelope.getOrDefault("message", "상품 검색 요청 오류")));
            }
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                if (envelope.get("data") instanceof Map<?, ?> dataMap) {
                    return new LinkedHashMap<>((Map<String, Object>) dataMap);
                }
                return envelope;
            }
            throw new IllegalStateException("SYNC_SHOP_SEARCH HTTP " + response.statusCode() + " from " + url);
        } catch (com.empasy.sync.kkumz.common.RemoteBusinessException rbe) {
            throw rbe;
        } catch (Exception e) {
            throw new IllegalStateException("SyncShop 상품 검색 연동 오류: " + formatExceptionReason(e), e);
        }
    }

    /**
     * 6-6. SyncShop Admin 판매자 계정 자동 프로비저닝
     */
    public Map<String, Object> provisionShopSeller(String username, String realname, String email, Long shopSiteId, String siteSlug) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", username);
        payload.put("realname", realname);
        payload.put("email", email);
        payload.put("siteId", shopSiteId);
        payload.put("siteSlug", siteSlug);
        return callShopAdminPost("/api/v1/shop/admin/internal/sellers/provision", payload);
    }

    /**
     * 6-7. SyncShop Admin 1회용 SSO 티켓 발급
     */
    public Map<String, Object> issueShopAdminSsoTicket(String username, Long shopSiteId, String siteSlug) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", username);
        payload.put("siteId", shopSiteId);
        payload.put("siteSlug", siteSlug);
        return callShopAdminPost("/api/v1/shop/admin/internal/sso/ticket", payload);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> callShopAdminPost(String path, Map<String, Object> payload) {
        String adminBase = resolveShopAdminBaseUrl();
        if (!StringUtils.hasText(adminBase)) {
            throw new IllegalStateException("SyncShop Admin 내부 URL(kkumz.integration.shop-admin-base-url)이 설정되지 않았습니다.");
        }
        ServiceEndpointCredentials creds = resolveCredentials("SYNC_SHOP");
        String url = adminBase + path;
        try {
            String jsonBody = objectMapper.writeValueAsString(payload != null ? payload : Map.of());
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json;charset=UTF-8")
                    .header("X-Sync-Access-Key", creds.getAccessKey())
                    .header("X-Sync-Secret-Key", creds.getSecretKey())
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            Map<String, Object> envelope = parseJsonMap(response.body());
            if (response.statusCode() >= 400 && response.statusCode() < 500) {
                throw new com.empasy.sync.kkumz.common.RemoteBusinessException(
                        response.statusCode(),
                        String.valueOf(envelope.getOrDefault("message", "SyncShop Admin 요청 오류")));
            }
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                Object codeObj = envelope.get("code");
                if (codeObj instanceof Number num && num.intValue() != 200) {
                    int apiCode = num.intValue();
                    String msg = String.valueOf(envelope.getOrDefault("message", "SyncShop Admin 오류"));
                    if (apiCode >= 400 && apiCode < 500) {
                        throw new com.empasy.sync.kkumz.common.RemoteBusinessException(apiCode, msg);
                    }
                    throw new IllegalStateException("SYNC_SHOP_ADMIN API error " + apiCode + ": " + msg);
                }
                if (envelope.get("data") instanceof Map<?, ?> dataMap) {
                    return new LinkedHashMap<>((Map<String, Object>) dataMap);
                }
                if (envelope.get("result") instanceof Map<?, ?> resMap) {
                    return new LinkedHashMap<>((Map<String, Object>) resMap);
                }
                return envelope;
            }
            throw new IllegalStateException("SYNC_SHOP_ADMIN HTTP " + response.statusCode() + " from " + url);
        } catch (com.empasy.sync.kkumz.common.RemoteBusinessException rbe) {
            throw rbe;
        } catch (Exception e) {
            throw new IllegalStateException("SyncShop Admin 내부 API 연동 오류: " + formatExceptionReason(e), e);
        }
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
                    .timeout(Duration.ofSeconds(5))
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
            int status = response.statusCode();
            Map<String, Object> envelope = parseJsonMap(response.body());

            if (status >= 400 && status < 500) {
                markCircuitClosed(serviceCode);
                String msg = String.valueOf(envelope.getOrDefault("message", serviceCode + " 요청 오류 (HTTP " + status + ")"));
                throw new com.empasy.sync.kkumz.common.RemoteBusinessException(status, msg);
            }
            if (status >= 200 && status < 300) {
                markCircuitClosed(serviceCode);
                recordKeyUsage(creds.getKeyId());
                Object codeObj = envelope.get("code");
                if (codeObj instanceof Number num && num.intValue() != 200) {
                    int apiCode = num.intValue();
                    String msg = String.valueOf(envelope.getOrDefault("message", serviceCode + " 오류"));
                    int mappedStatus = (apiCode >= 400 && apiCode < 500) ? apiCode : 422;
                    throw new com.empasy.sync.kkumz.common.RemoteBusinessException(mappedStatus, msg);
                }
                if (envelope.get("data") instanceof Map<?, ?> dataMap) {
                    return new LinkedHashMap<>((Map<String, Object>) dataMap);
                }
                if (envelope.get("result") instanceof Map<?, ?> resMap) {
                    return new LinkedHashMap<>((Map<String, Object>) resMap);
                }
                return envelope;
            }
            recordCircuitFailure(serviceCode);
            String errMsg = String.valueOf(envelope.getOrDefault("message", serviceCode + " 원격 처리 오류 (HTTP " + status + ")"));
            throw new com.empasy.sync.kkumz.common.RemoteBusinessException(502, errMsg);
        } catch (com.empasy.sync.kkumz.common.RemoteBusinessException rbe) {
            throw rbe;
        } catch (Exception e) {
            recordCircuitFailure(serviceCode);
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
                    .timeout(Duration.ofSeconds(15))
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
            int status = response.statusCode();
            Map<String, Object> envelope = parseJsonMap(response.body());

            if (status >= 400 && status < 500) {
                markCircuitClosed(serviceCode);
                String msg = String.valueOf(envelope.getOrDefault("message", serviceCode + " 요청 오류 (HTTP " + status + ")"));
                throw new com.empasy.sync.kkumz.common.RemoteBusinessException(status, msg);
            }
            if (status >= 200 && status < 300) {
                markCircuitClosed(serviceCode);
                recordKeyUsage(creds.getKeyId());
                Object codeObj = envelope.get("code");
                if (codeObj instanceof Number num && num.intValue() != 200) {
                    int apiCode = num.intValue();
                    String msg = String.valueOf(envelope.getOrDefault("message", serviceCode + " 오류"));
                    int mappedStatus = (apiCode >= 400 && apiCode < 500) ? apiCode : 422;
                    throw new com.empasy.sync.kkumz.common.RemoteBusinessException(mappedStatus, msg);
                }
                if (envelope.get("data") instanceof Map<?, ?> dataMap) {
                    return new LinkedHashMap<>((Map<String, Object>) dataMap);
                }
                if (envelope.get("result") instanceof Map<?, ?> resMap) {
                    return new LinkedHashMap<>((Map<String, Object>) resMap);
                }
                return envelope;
            }
            recordCircuitFailure(serviceCode);
            String errMsg = String.valueOf(envelope.getOrDefault("message", serviceCode + " 원격 처리 오류 (HTTP " + status + ")"));
            throw new com.empasy.sync.kkumz.common.RemoteBusinessException(502, errMsg);
        } catch (com.empasy.sync.kkumz.common.RemoteBusinessException rbe) {
            throw rbe;
        } catch (Exception e) {
            recordCircuitFailure(serviceCode);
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
