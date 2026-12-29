package com.empasy.sync.kkumz.domain;

import com.empasy.sync.kkumz.common.GlobalExceptionHandler;
import com.empasy.sync.kkumz.common.LlmGatewayException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class KkumzResilienceAndErrorHandlingTest {

    @RestController
    static class StubErrorController {
        @GetMapping("/test/timeout")
        public String throwTimeout() {
            throw new LlmGatewayException(
                    "LLM gateway timeout (http://sync-llm-gateway:8080/v1/chat/completions): request timed out",
                    new HttpTimeoutException("request timed out")
            );
        }

        @GetMapping("/test/gateway-error")
        public String throwGatewayError() {
            throw new LlmGatewayException("upstream HTTP 502 bad gateway");
        }

        @GetMapping("/test/plain-illegal-state")
        public String throwPlainIllegalState() {
            throw new IllegalStateException("LLM 게이트웨이 문구가 포함되어도 타입이 다르면 500이어야 함");
        }
    }

    @Test
    @DisplayName("1. [GlobalExceptionHandler] LLM HttpTimeoutException 원인은 504 Gateway Timeout과 안내 메시지를 반환한다")
    void handleIllegalStateWithHttpTimeoutReturns504() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new StubErrorController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(get("/test/timeout").locale(Locale.KOREAN).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(504))
                .andExpect(jsonPath("$.message").value("AI 응답 생성 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요."));

        mockMvc.perform(get("/test/timeout").locale(Locale.ENGLISH).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.code").value(504))
                .andExpect(jsonPath("$.message").value("AI generation timed out. Please try again shortly."));
    }

    @Test
    @DisplayName("2. [GlobalExceptionHandler] LlmGatewayException은 502 Bad Gateway, 일반 IllegalStateException은 500을 반환한다")
    void handleLlmGatewayExceptionReturns502AndPlainIllegalStateReturns500() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new StubErrorController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(get("/test/gateway-error").locale(Locale.KOREAN).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(502))
                .andExpect(jsonPath("$.message").value("AI 생성 서버와의 통신 중 일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."));

        mockMvc.perform(get("/test/plain-illegal-state").locale(Locale.KOREAN).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500));
    }

    @Test
    @DisplayName("3. [GlobalExceptionHandler] SSE Accept 헤더의 404 요청 시 HttpMediaTypeNotAcceptableException 없이 빈 404를 반환한다")
    void handleNoResourceFoundWithEventStreamAcceptReturnsEmpty404() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        MockHttpServletRequest sseReq = new MockHttpServletRequest("GET", "/sse");
        sseReq.addHeader(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE);

        ResponseEntity<?> sseResp = handler.handleNoResourceFound(
                new NoResourceFoundException(HttpMethod.GET, "/sse", "sse"), sseReq);
        assertThat(sseResp.getStatusCode().value()).isEqualTo(404);
        assertThat(sseResp.getBody()).isNull();

        MockHttpServletRequest jsonReq = new MockHttpServletRequest("GET", "/unknown");
        jsonReq.addHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        ResponseEntity<?> jsonResp = handler.handleNoResourceFound(
                new NoResourceFoundException(HttpMethod.GET, "/unknown", "unknown"), jsonReq);
        assertThat(jsonResp.getStatusCode().value()).isEqualTo(404);
        assertThat(jsonResp.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThat(jsonResp.getBody()).isNotNull();
    }

    @Test
    @DisplayName("4. [KkumzAiGatewayService] 기본 타임아웃은 120초이며 스테이지 최소 타임아웃 하한을 보장한다")
    void resolveDefaultAndStageTimeout() {
        JdbcTemplate jdbc = Mockito.mock(JdbcTemplate.class);
        KkumzAiGatewayService gateway = new KkumzAiGatewayService(jdbc, new ObjectMapper(), null);
        ReflectionTestUtils.setField(gateway, "configuredFallbackTimeoutSeconds", 120L);

        assertThat(gateway.resolveDefaultTimeout()).isEqualTo(Duration.ofSeconds(120));
        assertThat(gateway.resolveStageTimeout(90L)).isEqualTo(Duration.ofSeconds(120));
        assertThat(gateway.resolveStageTimeout(150L)).isEqualTo(Duration.ofSeconds(150));
    }

    @Test
    @DisplayName("5. [KkumzIdeaAndSpecSupport] generateSpec 호출 시 120초 타임아웃, maxTokens=2800 및 압축된 컴포넌트 카탈로그를 전달한다")
    void generateSpecUsesExtendedTimeoutAndConciseCatalog() {
        JdbcTemplate jdbc = Mockito.mock(JdbcTemplate.class);
        KkumzAiGatewayService aiGateway = Mockito.mock(KkumzAiGatewayService.class);
        when(aiGateway.resolveStageTimeout(120L)).thenReturn(Duration.ofSeconds(120));
        when(aiGateway.executeStagePrompt(eq("SPEC_FRS"), any(), eq(Duration.ofSeconds(120)), eq(2800)))
                .thenReturn("{\"specMarkdown\":\"# 한우큐레이션 명세서\",\"screens\":[{\"screenKey\":\"SCR_HOME\",\"screenTitle\":\"메인\",\"routePath\":\"/\",\"layoutType\":\"HERO_BANNER_GRID\",\"description\":\"메인\",\"components\":[\"HeroBanner\"]}]}");

        KkumzService service = new KkumzService(jdbc, new ObjectMapper(), null, null, null, null);
        ReflectionTestUtils.setField(service, "aiGatewayService", aiGateway);

        Map<String, Object> ideaRow = new LinkedHashMap<>();
        ideaRow.put("id", "idea-beef-01");
        ideaRow.put("authorUsername", "maker");
        ideaRow.put("title", "소고기 쇼핑몰");
        ideaRow.put("promptText", "프리미엄 한우 직송 쇼핑몰");
        ideaRow.put("siteType", "COMMERCE");
        ideaRow.put("category", "프리미엄 온라인 정육 쇼핑몰");
        ideaRow.put("selectedBrandName", "한우큐레이션");
        ideaRow.put("tagsJson", "[\"한우\"]");
        ideaRow.put("enabledFeaturesJson", "[\"SHOP_PRODUCT_GRID\",\"SHOP_INSTANT_CHECKOUT\"]");
        ideaRow.put("aiIntentAnalysisJson", "{}");
        ideaRow.put("designTokensJson", "{}");
        ideaRow.put("specMarkdown", "");
        ideaRow.put("screensJson", "[]");

        when(jdbc.queryForList(contains("FROM kkumz_idea"), eq("idea-beef-01"))).thenReturn(List.of(ideaRow));
        when(jdbc.queryForList(contains("FROM kkumz_idea_version"), eq("idea-beef-01"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_name_suggestion"), eq("idea-beef-01"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_logo_suggestion"), eq("idea-beef-01"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_screen_spec"), eq("idea-beef-01"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_idea_asset"), eq("idea-beef-01"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_site"), eq("idea-beef-01"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM sys_dict_item i"))).thenReturn(List.of(
                Map.of("dictCode", "kkumz_layout_type", "itemValue", "HERO_BANNER_GRID", "itemText", "메인 히어로", "description", ""),
                Map.of("dictCode", "kkumz_component_type", "itemValue", "HeroBanner", "itemText", "히어로 배너", "description", ""),
                Map.of("dictCode", "kkumz_component_type", "itemValue", "MatchaRitualSteps", "itemText", "다도 리추얼", "description", "")
        ));
        when(jdbc.queryForList(contains("FROM kkumz_feature_catalog"))).thenReturn(List.of(
                new LinkedHashMap<>(Map.ofEntries(
                        Map.entry("id", "f1"), Map.entry("featureCode", "SHOP_PRODUCT_GRID"), Map.entry("engineCode", "SYNC_SHOP"),
                        Map.entry("categoryCode", "COMMERCE_CATALOG"), Map.entry("categoryName", "상품"), Map.entry("title", "상품 그리드"),
                        Map.entry("subtitle", "그리드"), Map.entry("description", "설명"), Map.entry("searchKeywordsJson", "[]"),
                        Map.entry("recommendedCategoriesJson", "[]"), Map.entry("defaultConfigJson", "{}")
                )),
                new LinkedHashMap<>(Map.ofEntries(
                        Map.entry("id", "f2"), Map.entry("featureCode", "SHOP_INSTANT_CHECKOUT"), Map.entry("engineCode", "SYNC_SHOP"),
                        Map.entry("categoryCode", "ORDER_PRICING"), Map.entry("categoryName", "결제"), Map.entry("title", "즉시 결제"),
                        Map.entry("subtitle", "결제"), Map.entry("description", "설명"), Map.entry("searchKeywordsJson", "[]"),
                        Map.entry("recommendedCategoriesJson", "[]"), Map.entry("defaultConfigJson", "{}")
                ))
        ));

        service.generateSpec("idea-beef-01", true);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(aiGateway).executeStagePrompt(eq("SPEC_FRS"), varsCaptor.capture(), eq(Duration.ofSeconds(120)), eq(2800));
        String componentsVar = varsCaptor.getValue().get("availableComponents");
        assertThat(componentsVar).contains("SHOP_PRODUCT_GRID");
        assertThat(componentsVar).contains("HeroBanner");
    }

    @Test
    @DisplayName("5-2. [KkumzIdeaAndSpecSupport] generateSpec 비-JSON 응답 및 빈 screens/components 시 Fail-Fast 예외를 발생시킨다")
    void generateSpecFailsFastOnMalformedOrIncompleteResponse() {
        JdbcTemplate jdbc = Mockito.mock(JdbcTemplate.class);
        KkumzAiGatewayService aiGateway = Mockito.mock(KkumzAiGatewayService.class);
        when(aiGateway.resolveStageTimeout(120L)).thenReturn(Duration.ofSeconds(120));
        when(aiGateway.executeStagePrompt(eq("SPEC_FRS"), any(), eq(Duration.ofSeconds(120)), eq(2800)))
                .thenReturn("평문 마크다운만 반환된 잘못된 응답");

        KkumzService service = new KkumzService(jdbc, new ObjectMapper(), null, null, null, null);
        ReflectionTestUtils.setField(service, "aiGatewayService", aiGateway);

        Map<String, Object> ideaRow = new LinkedHashMap<>();
        ideaRow.put("id", "idea-bad-spec");
        ideaRow.put("authorUsername", "maker");
        ideaRow.put("title", "테스트");
        ideaRow.put("promptText", "테스트");
        ideaRow.put("siteType", "COMMERCE");
        ideaRow.put("selectedBrandName", "테스트브랜드");
        ideaRow.put("tagsJson", "[]");
        ideaRow.put("enabledFeaturesJson", "[]");
        ideaRow.put("aiIntentAnalysisJson", "{}");
        ideaRow.put("designTokensJson", "{}");
        ideaRow.put("specMarkdown", "");
        ideaRow.put("screensJson", "[]");
        when(jdbc.queryForList(contains("FROM kkumz_idea"), eq("idea-bad-spec"))).thenReturn(List.of(ideaRow));
        when(jdbc.queryForList(contains("FROM kkumz_idea_version"), eq("idea-bad-spec"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_name_suggestion"), eq("idea-bad-spec"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_logo_suggestion"), eq("idea-bad-spec"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_screen_spec"), eq("idea-bad-spec"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_idea_asset"), eq("idea-bad-spec"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_site"), eq("idea-bad-spec"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM sys_dict_item i"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("FROM kkumz_feature_catalog"))).thenReturn(List.of());

        assertThatThrownBy(() -> service.generateSpec("idea-bad-spec", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SPEC_FRS");

        when(aiGateway.executeStagePrompt(eq("SPEC_FRS"), any(), eq(Duration.ofSeconds(120)), eq(2800)))
                .thenReturn("{\"specMarkdown\":\"# 명세서\",\"screens\":[{\"screenKey\":\"SCR_HOME\",\"screenTitle\":\"메인\",\"components\":[]}]}");
        assertThatThrownBy(() -> service.generateSpec("idea-bad-spec", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("components");
    }

    @Test
    @DisplayName("6. [SyncServiceApiClient] DB 레지스트리 조회, 컨테이너 주소 우선, 미등록 서비스 코드 및 서킷 오픈 Fail-Fast 검증")
    void resolveEffectiveBaseUrlPrefersContainerHostOverLoopbackSeed() {
        JdbcTemplate jdbc = Mockito.mock(JdbcTemplate.class);
        SyncServiceApiClient client = new SyncServiceApiClient(jdbc, new ObjectMapper());
        ReflectionTestUtils.setField(client, "defaultShopBaseUrl", "http://sync-shop-portal:8501");
        ReflectionTestUtils.setField(client, "defaultCmsBaseUrl", "http://sync-cms-server:8080");

        String registryJson = """
                {
                  "SYNC_CMS": {
                    "verifyPath": "/api/v1/cms/multisite/auth-verify",
                    "baseUrlConfigKey": "kkumz.integration.cms.base-url",
                    "accessKeyConfigKey": "kkumz.integration.cms.access-key",
                    "secretKeyConfigKey": "kkumz.integration.cms.secret-key",
                    "keyPrefix": "ak_cms_",
                    "secretPrefix": "sk_cms_",
                    "defaultOutboundScopes": ["cms:site:read"]
                  },
                  "SYNC_SHOP": {
                    "verifyPath": "/api/v1/shop/portal/site/auth-verify",
                    "baseUrlConfigKey": "kkumz.integration.shop.base-url",
                    "accessKeyConfigKey": "kkumz.integration.shop.access-key",
                    "secretKeyConfigKey": "kkumz.integration.shop.secret-key",
                    "keyPrefix": "ak_shop_",
                    "secretPrefix": "sk_shop_",
                    "defaultOutboundScopes": ["shop:site:read"]
                  }
                }
                """;
        when(jdbc.queryForList(contains("kkumz.integration.service-registry-json")))
                .thenReturn(List.of(Map.of("config_value", registryJson)));

        when(jdbc.queryForList(contains("FROM kkumz_api_access_key"), eq("SYNC_SHOP")))
                .thenReturn(List.of(Map.of(
                        "id", "ak-kkumz-out-shop",
                        "service_code", "SYNC_SHOP",
                        "base_url", "http://localhost:8501",
                        "access_key", "ak_shop_test",
                        "secret_key", "sk_shop_test"
                )));

        SyncServiceApiClient.ServiceEndpointCredentials creds = client.resolveCredentials("SYNC_SHOP");
        assertThat(creds.getBaseUrl()).isEqualTo("http://sync-shop-portal:8501");

        // 미등록 서비스 코드는 절대 SYNC_SHOP으로 폴백하지 않고 Fail-Fast 예외 발생
        assertThatThrownBy(() -> client.resolveCredentials("UNKNOWN_SERVICE"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("UNKNOWN_SERVICE");

        // 서킷 오픈 시 빈 맵 반환 없이 Fail-Fast 예외 발생
        @SuppressWarnings("unchecked")
        Map<String, Long> circuits = (Map<String, Long>) ReflectionTestUtils.getField(client, "unreachableUntilEpochMs");
        circuits.put("SYNC_SHOP", System.currentTimeMillis() + 60_000L);
        assertThatThrownBy(() -> client.fetchShopBootstrap(2L, "matcha-atelier"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("서킷 오픈");

        // 로컬 프로파일에서는 loopback 유지
        assertThat(client.resolveEffectiveBaseUrl("http://localhost:8501/", "http://localhost:8501"))
                .isEqualTo("http://localhost:8501");
        // 사용자가 외부 도메인을 지정한 경우 그대로 보존
        assertThat(client.resolveEffectiveBaseUrl("https://shop-api.example.com/", "http://sync-shop-portal:8501"))
                .isEqualTo("https://shop-api.example.com");
    }

    @Test
    @DisplayName("7. [KkumzAccessAndMetadataSupport] 한글 커머스 카테고리가 민박 미디어(HOSPITALITY_STAY)로 오매핑되지 않는다")
    void resolveCuratedMediaForKoreanCommerceCategoryAvoidsHospitalityFallback() {
        JdbcTemplate jdbc = Mockito.mock(JdbcTemplate.class);
        KkumzService service = new KkumzService(jdbc, new ObjectMapper(), null, null, null, null);

        when(jdbc.queryForList(contains("kkumz_curated_media"))).thenReturn(List.of(
                Map.of("itemValue", "FOOD_BEVERAGE", "itemText", "F&B·티·식품 큐레이션", "mediaJson", "{\"hero\":\"/images/studio/banner-matcha-jeju.jpg\",\"keywords\":[\"말차\",\"차\",\"티\"]}"),
                Map.of("itemValue", "LIFESTYLE_HYBRID", "itemText", "로스터리·라이프스타일 복합", "mediaJson", "{\"hero\":\"/images/studio/banner-geisha-coffee.jpg\",\"keywords\":[\"커피\",\"로스터리\"]}"),
                Map.of("itemValue", "HOSPITALITY_STAY", "itemText", "숙박·스테이·공간대여", "mediaJson", "{\"hero\":\"/images/studio/banner-minbak-creek.jpg\",\"keywords\":[\"숙박\",\"민박\",\"스테이\"]}")
        ));

        Map<String, Object> unmatchedBeefMedia = service.accessMeta().resolveCuratedMediaForCategory("프리미엄 온라인 정육 쇼핑몰");
        assertThat(unmatchedBeefMedia).isEmpty();

        Map<String, Object> coffeeMedia = service.accessMeta().resolveCuratedMediaForCategory("스페셜티 커피 로스터리");
        assertThat(String.valueOf(coffeeMedia.get("hero"))).isEqualTo("/images/studio/banner-geisha-coffee.jpg");

        Map<String, Object> stayMedia = service.accessMeta().resolveCuratedMediaForCategory("숙박 · 민박 · 프라이빗 스테이");
        assertThat(String.valueOf(stayMedia.get("hero"))).isEqualTo("/images/studio/banner-minbak-creek.jpg");

        Map<String, Object> foodCodeMedia = service.accessMeta().resolveCuratedMediaForCategory("FOOD_BEVERAGE");
        assertThat(String.valueOf(foodCodeMedia.get("hero"))).isEqualTo("/images/studio/banner-matcha-jeju.jpg");
    }

    @Test
    @DisplayName("8. [KkumzJsonAndTextUtils] 한국어 인사말 및 대괄호 서두 포함 AI 응답 JSON 배열 파싱 검증")
    void parseAiJsonArrayWithConversationalPrefix() {
        String noisyAiOutput = """
                물론입니다! 요청하신 [제주 말차 브랜드 네이밍 2종] 후보입니다:
                [
                  {"brandName": "말차 아뜰리에 제주", "siteSlug": "matcha-atelier", "score": 98},
                  {"brandName": "비취다원", "siteSlug": "jade-tea-garden", "score": 95}
                ]
                도움이 되셨기를 바랍니다!
                """;
        List<Map<String, Object>> parsed = KkumzJsonAndTextUtils.parseAiJsonArray(noisyAiOutput, "NAMING");
        assertThat(parsed).hasSize(2);
        assertThat(parsed.get(0).get("brandName")).isEqualTo("말차 아뜰리에 제주");
        assertThat(parsed.get(0).get("siteSlug")).isEqualTo("matcha-atelier");
    }

    @Test
    @DisplayName("9. [KkumzCommunityAndAdminSupport] KKUMZ_MODERATION_TRIAGE LLM 사전 심사는 자문 전용(advisoryOnly)으로만 저장하고 비정상 스키마 시 Fail-Fast한다")
    void moderationPreTriageSavesAdvisoryJsonWithoutSuspendingAndFailsFastOnInvalidSchema() {
        JdbcTemplate jdbc = Mockito.mock(JdbcTemplate.class);
        KkumzAiGatewayService aiGateway = Mockito.mock(KkumzAiGatewayService.class);
        KkumzService service = new KkumzService(jdbc, new ObjectMapper(), null, null, null, null);
        ReflectionTestUtils.setField(service, "aiGatewayService", aiGateway);

        when(aiGateway.executePromptByCode(eq("KKUMZ_MODERATION_TRIAGE"), any()))
                .thenReturn("""
                        {
                          "severity": "HIGH",
                          "policyViolations": ["SPAM_PROMOTION", "IMPERSONATION"],
                          "recommendedAction": "REVIEW_FOR_SUSPENSION",
                          "confidence": 0.91,
                          "rationale": "반복적인 외부 도박 링크 홍보 정황이 신고 상세 내용에서 확인됩니다."
                        }
                        """);

        Map<String, Object> triage = service.communityAdmin().triageModerationReport(
                "rep-triage-01", "SITE", "테스트 사이트", "test-site", "SPAM_PROMOTION", "외부 불법 홍보 링크 도배"
        );
        assertThat(triage.get("advisoryOnly")).isEqualTo(true);
        assertThat(triage.get("severity")).isEqualTo("HIGH");
        assertThat(triage.get("recommendedAction")).isEqualTo("REVIEW_FOR_SUSPENSION");
        assertThat(triage.get("confidence")).isEqualTo(0.91);
        verify(jdbc).update(contains("UPDATE kkumz_moderation_report SET ai_triage_json"), anyString(), eq("rep-triage-01"));
        Mockito.verify(jdbc, Mockito.never()).update(contains("UPDATE kkumz_site"), any(Object[].class));

        // 잘못된 severity 반환 시 Fail-Fast
        when(aiGateway.executePromptByCode(eq("KKUMZ_MODERATION_TRIAGE"), any()))
                .thenReturn("{\"severity\":\"UNKNOWN\",\"policyViolations\":[],\"recommendedAction\":\"WARN\",\"confidence\":0.5,\"rationale\":\"x\"}");
        assertThatThrownBy(() -> service.communityAdmin().triageModerationReport(
                "rep-triage-02", "SITE", "테스트", "test", "SPAM", "상세"
        )).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("severity");
    }
}
