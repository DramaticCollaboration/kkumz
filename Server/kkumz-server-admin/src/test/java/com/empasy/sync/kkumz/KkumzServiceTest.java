package com.empasy.sync.kkumz;

import com.empasy.sync.kkumz.common.GlobalExceptionHandler;
import com.empasy.sync.kkumz.config.AuthCaptchaPolicy;
import com.empasy.sync.kkumz.domain.KkumzController;
import com.empasy.sync.kkumz.domain.KkumzDTO.*;
import com.empasy.sync.kkumz.domain.KkumzService;
import com.empasy.sync.kkumz.domain.SyncServiceApiClient;
import com.empasy.sync.kkumz.system.KkumzCaptchaService;
import com.empasy.sync.kkumz.system.KkumzSystemController;
import com.empasy.sync.kkumz.system.KkumzSystemService;
import com.empasy.sync.kkumz.system.SysDictController;
import org.springframework.mock.env.MockEnvironment;
import java.util.Optional;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class KkumzServiceTest {

    private JdbcTemplate jdbcTemplate;
    private SyncServiceApiClient syncServiceApiClient;
    private KkumzService kkumzService;
    private KkumzSystemService systemService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        jdbcTemplate = Mockito.mock(JdbcTemplate.class);
        syncServiceApiClient = Mockito.mock(SyncServiceApiClient.class);

        kkumzService = new KkumzService(jdbcTemplate, new ObjectMapper(), null, null, null, null);
        kkumzService.setSyncServiceApiClient(syncServiceApiClient);
        when(syncServiceApiClient.provisionShopSite(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(Map.of("shopSiteId", 10L));
        when(syncServiceApiClient.provisionCmsSite(anyString(), anyString(), anyString()))
                .thenReturn(Map.of("cmsSiteId", 105L));
        when(syncServiceApiClient.fetchShopBootstrap(any(), any()))
                .thenReturn(new LinkedHashMap<>(Map.of("products", List.of(), "banners", List.of(), "categories", List.of(), "coupons", List.of())));
        when(syncServiceApiClient.fetchCmsBootstrap(any(), any()))
                .thenReturn(new LinkedHashMap<>(Map.of("articles", List.of(), "banners", List.of(), "forms", List.of())));

        MockEnvironment testEnv = new MockEnvironment().withProperty(AuthCaptchaPolicy.PROPERTY_KEY, "false");
        testEnv.setActiveProfiles("local");
        AuthCaptchaPolicy authCaptchaPolicy = new AuthCaptchaPolicy(testEnv);
        KkumzCaptchaService captchaService = new KkumzCaptchaService(Optional.empty());
        systemService = new KkumzSystemService(jdbcTemplate, authCaptchaPolicy, captchaService, Optional.empty());

        KkumzController domainController = new KkumzController(kkumzService);
        KkumzSystemController sysController = new KkumzSystemController(systemService, authCaptchaPolicy, captchaService);
        SysDictController dictController = new SysDictController(systemService);
        mockMvc = MockMvcBuilders.standaloneSetup(domainController, sysController, dictController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("1. [아이디어 목록 조회] GET /api/v1/kkumz/ideas 본인 소유 격리 및 비로그인 빈 목록 반환 검증")
    void testListIdeas() throws Exception {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", "idea-kkumz-001");
        row.put("authorUsername", "soyeon.jeju");
        row.put("title", "제주 유기농 말차 & 다기 브랜드 스토어");
        row.put("siteType", "COMMERCE");
        row.put("tagsJson", "[\"제주말차\",\"다기\"]");
        row.put("selectedBrandName", "말차 아뜰리에");
        row.put("selectedSiteSlug", "matcha-atelier");

        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(row));

        // 1) 비로그인 시 빈 목록 반환 (타인 아이디어 노출 원천 차단)
        mockMvc.perform(get("/api/v1/kkumz/ideas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result").isEmpty());

        // 2) 로그인한 소유자(soyeon.jeju) 요청 시 본인 아이디어 정상 반환
        mockMvc.perform(get("/api/v1/kkumz/ideas")
                        .header("X-Access-Token", KkumzSystemService.issueSignedToken("soyeon.jeju", List.of("ROLE_CREATOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result[0].id").value("idea-kkumz-001"))
                .andExpect(jsonPath("$.result[0].selectedSiteSlug").value("matcha-atelier"))
                .andExpect(jsonPath("$.result[0].tags[0]").value("제주말차"));
    }

    @Test
    @DisplayName("2. [동적 메뉴 인가 API] GET /api/v1/kkumz/sys/permission/getUserPermissionByToken 트리 반환 검증")
    void testGetUserPermissionByToken() throws Exception {
        Map<String, Object> rootMenu = new LinkedHashMap<>();
        rootMenu.put("id", "perm-kkumz-001");
        rootMenu.put("parentId", null);
        rootMenu.put("name", "대시보드");
        rootMenu.put("url", "/dashboard");
        rootMenu.put("component", "layouts/default/index");
        rootMenu.put("componentName", "KkumzDashboard");
        rootMenu.put("redirect", "/dashboard/analysis");
        rootMenu.put("menuType", 0);
        rootMenu.put("sortNo", 1.0);
        rootMenu.put("icon", "ant-design:dashboard-outlined");
        rootMenu.put("isRoute", true);

        Map<String, Object> childMenu = new LinkedHashMap<>();
        childMenu.put("id", "perm-kkumz-002");
        childMenu.put("parentId", "perm-kkumz-001");
        childMenu.put("name", "운영 종합 대시보드");
        childMenu.put("url", "/dashboard/analysis");
        childMenu.put("component", "dashboard/analysis/index");
        childMenu.put("componentName", "KkumzAnalysis");
        childMenu.put("menuType", 1);
        childMenu.put("perms", "kkumz:dashboard:view");
        childMenu.put("sortNo", 1.0);
        childMenu.put("icon", "ant-design:fund-projection-screen-outlined");
        childMenu.put("isRoute", true);

        when(jdbcTemplate.queryForList(contains("FROM sys_permission"), any(Object[].class))).thenReturn(List.of(rootMenu, childMenu));

        mockMvc.perform(get("/api/v1/kkumz/sys/permission/getUserPermissionByToken")
                        .header("X-Access-Token", KkumzSystemService.issueSignedToken("admin", List.of("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result.menu[0].path").value("/dashboard"))
                .andExpect(jsonPath("$.result.menu[0].children[0].path").value("/dashboard/analysis"))
                .andExpect(jsonPath("$.result.codeList[0]").value("kkumz:dashboard:view"));
    }

    @Test
    @DisplayName("3. [쇼케이스 피드 조회] GET /api/v1/kkumz/feed 필터 및 모집 공고 병합 검증")
    void testGetCommunityFeed() {
        Map<String, Object> siteRow = new LinkedHashMap<>();
        siteRow.put("id", "site-kkumz-001");
        siteRow.put("ideaId", "idea-kkumz-001");
        siteRow.put("siteSlug", "matcha-atelier");
        siteRow.put("siteName", "말차 아뜰리에");
        siteRow.put("siteType", "COMMERCE");
        siteRow.put("tagsJson", "[\"D2C\",\"티하우스\"]");
        siteRow.put("designTokensJson", "{\"primary\":\"#14532d\"}");

        Map<String, Object> recruitRow = new LinkedHashMap<>();
        recruitRow.put("id", "rec-001");
        recruitRow.put("siteId", "site-kkumz-001");
        recruitRow.put("positionRole", "FRONTEND");
        recruitRow.put("title", "프론트엔드 개발자 모집");
        recruitRow.put("requiredSkillsJson", "[\"Vue 3\",\"TypeScript\"]");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site s"), any(Object[].class)))
                .thenReturn(List.of(siteRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_team_recruit"), any(Object[].class)))
                .thenReturn(List.of(recruitRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_team_member"), any(Object[].class)))
                .thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_feed_comment"), any(Object[].class)))
                .thenReturn(List.of());

        List<Map<String, Object>> feed = kkumzService.getCommunityFeed("COMMERCE", null, "POPULAR", null);
        assertEquals(1, feed.size());
        assertEquals("matcha-atelier", feed.get(0).get("siteSlug"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> recruits = (List<Map<String, Object>>) feed.get(0).get("openRecruits");
        assertEquals(1, recruits.size());
        assertEquals("FRONTEND", recruits.get(0).get("positionRole"));
        // 배치 IN 절로 recruits/members/comments 각 1회씩 총 3회만 조회됨을 검증 (N+1 차단)
        verify(jdbcTemplate, times(3)).queryForList(contains("WHERE site_id IN"), any(Object[].class));
    }

    @Test
    @DisplayName("4. [멀티사이트 실주문 처리] SyncShop REST API PENDING_PAYMENT 생성 및 Toss PG 서버 원장 검증 후 결제 확정 검증")
    void testCreateCommerceOrder() {
        Map<String, Object> siteRow = new LinkedHashMap<>();
        siteRow.put("id", "site-kkumz-001");
        siteRow.put("siteSlug", "matcha-atelier");
        siteRow.put("siteName", "말차 아뜰리에");
        siteRow.put("ownerUsername", "soyeon.jeju");
        siteRow.put("shopSiteId", 2L);

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site"), eq("matcha-atelier"), eq("matcha-atelier")))
                .thenReturn(List.of(siteRow));

        String createdOrderSn = "KKUMZ-20261122-001";
        Map<String, Object> apiOrderResp = new LinkedHashMap<>();
        apiOrderResp.put("orderId", 9001L);
        apiOrderResp.put("orderSn", createdOrderSn);
        apiOrderResp.put("productId", 201L);
        apiOrderResp.put("productName", "첫물 유기농 세레모니얼 말차 40g 틴케이스");
        apiOrderResp.put("totalAmount", new BigDecimal("72000"));
        apiOrderResp.put("discountAmount", BigDecimal.ZERO);
        apiOrderResp.put("payAmount", new BigDecimal("72000"));
        apiOrderResp.put("remainingStock", 118);

        org.mockito.ArgumentCaptor<Map<String, Object>> orderPayloadCaptor = org.mockito.ArgumentCaptor.forClass(Map.class);
        when(syncServiceApiClient.createShopOrder(eq(2L), eq("matcha-atelier"), orderPayloadCaptor.capture()))
                .thenReturn(apiOrderResp);

        CommerceOrderRequest req = CommerceOrderRequest.builder()
                .productId(201L)
                .quantity(2)
                .receiverName("홍길동")
                .receiverPhone("010-1111-2222")
                .receiverAddress("서울특별시 성동구 성수이로 77")
                .discountAmount(new BigDecimal("50000")) // 미검증 클라이언트 할인액은 SyncShop API로 전송되지 않아야 함
                .build();

        Map<String, Object> orderResult = kkumzService.createCommerceOrder("matcha-atelier", req);
        assertEquals(9001L, orderResult.get("orderId"));
        assertEquals(0, new BigDecimal("72000").compareTo((BigDecimal) orderResult.get("payAmount")));
        assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) orderResult.get("discountAmount")));
        assertEquals("PENDING_PAYMENT", orderResult.get("status"));
        assertFalse(orderPayloadCaptor.getValue().containsKey("discountAmount"), "미검증 클라이언트 discountAmount는 전송되어서는 안 됩니다.");

        // Toss Payments PG 검증 후 SyncShop REST API로 PAID_READY_FOR_SHIPMENT 전이 검증
        com.empasy.sync.core.payment.TossPaymentsClient mockToss = Mockito.mock(com.empasy.sync.core.payment.TossPaymentsClient.class);
        when(mockToss.confirmPayment("pay_key_test_001", createdOrderSn, 72000L))
                .thenReturn(com.empasy.sync.core.payment.TossPaymentConfirmResponse.builder()
                        .paymentKey("pay_key_test_001")
                        .orderId(createdOrderSn)
                        .status("DONE")
                        .totalAmount(72000L)
                        .method("카드")
                        .approvedAt("2026-11-22T10:30:00+09:00")
                        .build());
        kkumzService.setTossPaymentsClient(mockToss);

        Map<String, Object> orderRow = new LinkedHashMap<>();
        orderRow.put("id", 9001L);
        orderRow.put("orderSn", createdOrderSn);
        orderRow.put("memberUsername", "홍길동");
        orderRow.put("payAmount", new BigDecimal("72000"));
        orderRow.put("status", 0);
        orderRow.put("receiverName", "홍길동");
        orderRow.put("productName", "첫물 유기농 세레모니얼 말차 40g 틴케이스");
        orderRow.put("quantity", 2);
        when(syncServiceApiClient.fetchShopOrder(eq(2L), eq("matcha-atelier"), eq(createdOrderSn)))
                .thenReturn(orderRow);
        when(syncServiceApiClient.confirmShopOrderPayment(eq(2L), eq("matcha-atelier"), anyMap()))
                .thenReturn(new LinkedHashMap<>(Map.of("orderId", 9001L, "productName", "첫물 유기농 세레모니얼 말차 40g 틴케이스")));

        Map<String, Object> confirmed = kkumzService.confirmCommerceOrderPayment("matcha-atelier",
                ConfirmCommercePaymentRequest.builder().paymentKey("pay_key_test_001").orderSn(createdOrderSn).build());
        assertEquals("PAID_READY_FOR_SHIPMENT", confirmed.get("status"));
        verify(mockToss, times(1)).confirmPayment("pay_key_test_001", createdOrderSn, 72000L);
        verify(syncServiceApiClient, times(1)).confirmShopOrderPayment(eq(2L), eq("matcha-atelier"), anyMap());
        verify(jdbcTemplate, times(2)).update(contains("INSERT INTO kkumz_notification"), anyString(), eq("soyeon.jeju"), eq("COMMERCE_ORDER"), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("5. [모더레이션 신고 심사] 명시적 suspendSite/actionCode만 사이트 정지 수행 및 텍스트 '정지' 문자열 오탐 차단 검증")
    void testResolveModerationReport() {
        when(jdbcTemplate.queryForList(contains("FROM kkumz_moderation_report"), any(Object[].class)))
                .thenReturn(List.of(Map.of("id", "rep-kkumz-001", "status", "RESOLVED")));

        // 1) actionTaken 텍스트에 '정지'/'SUSPEND'가 포함되어도 suspendSite=false이고 actionCode가 없으면 절대 정지되지 않음
        ResolveReportRequest noSuspendReq = ResolveReportRequest.builder()
                .status("RESOLVED")
                .actionTaken("심사 결과 사이트 정지 사유에 해당하지 않음 (SUSPEND not warranted)")
                .suspendSite(false)
                .moderatorUsername("admin")
                .build();
        kkumzService.resolveModerationReport("rep-kkumz-001", noSuspendReq);
        verify(jdbcTemplate, never()).update(contains("UPDATE kkumz_site SET status = 'SUSPENDED'"), anyString());

        // 2) 명시적 suspendSite=true 시 사이트 정지 수행
        ResolveReportRequest explicitSuspendReq = ResolveReportRequest.builder()
                .status("RESOLVED")
                .actionTaken("커뮤니티 운영 정책에 따라 사이트 일시 정지 조치")
                .suspendSite(true)
                .moderatorUsername("admin")
                .build();

        List<Map<String, Object>> updated = kkumzService.resolveModerationReport("rep-kkumz-001", explicitSuspendReq);
        assertEquals(1, updated.size());
        verify(jdbcTemplate, times(2)).update(contains("UPDATE kkumz_moderation_report"), eq("RESOLVED"), anyString(), eq("admin"), eq("rep-kkumz-001"));
        verify(jdbcTemplate, times(1)).update(contains("UPDATE kkumz_site SET status = 'SUSPENDED'"), eq("rep-kkumz-001"));

        // 3) 명시적 actionCode="SUSPEND_SITE" 시에도 사이트 정지 수행
        ResolveReportRequest actionCodeSuspendReq = ResolveReportRequest.builder()
                .status("RESOLVED")
                .actionCode("SUSPEND_SITE")
                .actionTaken("정책 위반으로 접근 차단")
                .suspendSite(false)
                .moderatorUsername("moderator.kim")
                .build();
        kkumzService.resolveModerationReport("rep-kkumz-002", actionCodeSuspendReq);
        verify(jdbcTemplate, times(1)).update(contains("UPDATE kkumz_site SET status = 'SUSPENDED'"), eq("rep-kkumz-002"));
    }

    @Test
    @DisplayName("6. [운영 종합 대시보드 요약] GET /api/v1/kkumz/admin/dashboard/summary 단일 SQL 집계 및 LIMIT 5 검증")
    void testGetAdminDashboardSummary() throws Exception {
        Map<String, Object> kpiRow = new LinkedHashMap<>();
        kpiRow.put("totalIdeas", 4);
        kpiRow.put("publishedIdeas", 4);
        kpiRow.put("specVersionCount", 4);
        kpiRow.put("totalSites", 4);
        kpiRow.put("activeSites", 4);
        kpiRow.put("totalViews", 4530);
        kpiRow.put("totalLikes", 363);
        kpiRow.put("totalBuilds", 4);
        kpiRow.put("successBuilds", 4);
        kpiRow.put("aiHealedBuilds", 4);
        kpiRow.put("avgBuildDurationMs", 1200);
        kpiRow.put("openRecruits", 4);
        kpiRow.put("activeTeamMembers", 4);
        kpiRow.put("totalReports", 4);
        kpiRow.put("pendingReports", 4);
        kpiRow.put("totalComments", 4);
        kpiRow.put("activePrompts", 18);
        kpiRow.put("totalNameSuggestions", 4);
        kpiRow.put("totalLogoSuggestions", 4);
        kpiRow.put("totalScreenSpecs", 4);

        when(jdbcTemplate.queryForMap(contains("AS \"totalIdeas\""))).thenReturn(kpiRow);
        when(jdbcTemplate.queryForList(contains("GROUP BY site_type")))
                .thenReturn(List.of(Map.of("siteType", "COMMERCE", "count", 2, "totalViews", 4530, "totalLikes", 363)));
        when(jdbcTemplate.queryForList(contains("GROUP BY deploy_mode")))
                .thenReturn(List.of(Map.of("deployMode", "CUSTOM_BUNDLE", "count", 2)));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_build_job b"), any(Object[].class)))
                .thenReturn(List.of(Map.of("id", "job-kkumz-002", "siteName", "말차 아뜰리에 제주", "status", "SUCCESS", "versionNo", 2)));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_moderation_report r"), any(Object[].class)))
                .thenReturn(List.of(Map.of("id", "rep-kkumz-001", "siteName", "데스크 오빗", "status", "PENDING", "reasonCategory", "SPAM_PROMOTION")));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_idea i"), any(Object[].class)))
                .thenReturn(List.of(new LinkedHashMap<>(Map.of("id", "idea-kkumz-001", "selectedBrandName", "말차 아뜰리에 제주", "status", "PUBLISHED"))));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site s"), any(Object[].class)))
                .thenReturn(List.of(Map.of("id", "site-kkumz-001", "siteName", "말차 아뜰리에 제주", "viewCount", 1890)));

        mockMvc.perform(get("/api/v1/kkumz/admin/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result.totalIdeas").value(4))
                .andExpect(jsonPath("$.result.buildSuccessRate").value(100))
                .andExpect(jsonPath("$.result.totalAiPromptCalls").value(16))
                .andExpect(jsonPath("$.result.activePrompts").value(18))
                .andExpect(jsonPath("$.result.siteTypeDistribution[0].siteType").value("COMMERCE"))
                .andExpect(jsonPath("$.result.recentBuilds[0].siteName").value("말차 아뜰리에 제주"))
                .andExpect(jsonPath("$.result.recentReports[0].siteName").value("데스크 오빗"));
    }

    @Test
    @DisplayName("7. [스튜디오 메타데이터 조회] GET /api/v1/kkumz/studio/metadata DB 사전 & 52종 기능 카탈로그 연동 검증")
    void testGetStudioMetadata() throws Exception {
        when(jdbcTemplate.queryForList(contains("FROM sys_dict_item i")))
                .thenReturn(List.of(
                        Map.of("dictCode", "kkumz_layout_type", "itemValue", "HERO_SPLIT", "itemText", "히어로 스플릿 배너", "description", ""),
                        Map.of("dictCode", "kkumz_component_type", "itemValue", "BrandSplitHero", "itemText", "브랜드 스플릿 히어로", "description", ""),
                        Map.of("dictCode", "kkumz_feature_category", "itemValue", "COMMERCE_CATALOG", "itemText", "상품·객실·메뉴 카탈로그", "description", "커머스 진열"),
                        Map.of("dictCode", "kkumz_hero_style", "itemValue", "FULL_SCENIC", "itemText", "풀스크린 시닉 히어로", "description", "풍경 강조"),
                        Map.of("dictCode", "kkumz_starter_preset", "itemValue", "COMMERCE_ORGANIC_TEA", "itemText", "유기농 D2C 티 스토어",
                                "description", "{\"siteType\":\"COMMERCE\",\"category\":\"F&B · 웰니스\",\"prompt\":\"제주 유기농 말차 다기 D2C 스토어\",\"tags\":[\"제주말차\",\"D2C\"]}")
                ));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_feature_catalog")))
                .thenReturn(List.of(
                        new LinkedHashMap<>(Map.of(
                                "id", "fcat-kkumz-001",
                                "featureCode", "SHOP_PRODUCT_CATALOG",
                                "engineCode", "SYNC_SHOP",
                                "categoryCode", "COMMERCE_CATALOG",
                                "categoryName", "상품·객실·메뉴 카탈로그",
                                "title", "시그니처 상품·객실·메뉴 쇼케이스",
                                "subtitle", "대표 상품과 객실·메뉴를 카드로 진열",
                                "description", "상세 진열 모듈",
                                "searchKeywordsJson", "[\"상품\",\"객실\",\"민박\"]",
                                "recommendedCategoriesJson", "[\"숙박\",\"민박\"]"
                        ))
                ));

        mockMvc.perform(get("/api/v1/kkumz/studio/metadata"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result.layoutLabels.HERO_SPLIT").value("히어로 스플릿 배너"))
                .andExpect(jsonPath("$.result.componentLabels.BrandSplitHero").value("브랜드 스플릿 히어로"))
                .andExpect(jsonPath("$.result.componentLabels.SHOP_PRODUCT_CATALOG").value("시그니처 상품·객실·메뉴 쇼케이스"))
                .andExpect(jsonPath("$.result.featureCategories[0].code").value("COMMERCE_CATALOG"))
                .andExpect(jsonPath("$.result.featureCatalog[0].featureCode").value("SHOP_PRODUCT_CATALOG"))
                .andExpect(jsonPath("$.result.starterPresets[0].code").value("COMMERCE_ORGANIC_TEA"))
                .andExpect(jsonPath("$.result.starterPresets[0].siteType").value("COMMERCE"));
    }

    @Test
    @DisplayName("8. [SyncCMS 실데이터 연동] cms_content 조회 및 cms_form_data 신청 접수 검증")
    void testCmsRuntimeAndFormSubmission() {
        Map<String, Object> siteRow = new LinkedHashMap<>();
        siteRow.put("id", "site-kkumz-003");
        siteRow.put("ideaId", "idea-kkumz-003");
        siteRow.put("siteSlug", "seoul-run-club");
        siteRow.put("siteName", "서울 나이트 런 클럽");
        siteRow.put("siteType", "CMS_SITE");
        siteRow.put("activeVersion", 1);
        siteRow.put("cmsSiteId", 101L);
        siteRow.put("ownerUsername", "jihoon.run");

        Map<String, Object> releaseRow = new LinkedHashMap<>();
        releaseRow.put("id", "rel-kkumz-003-v1");
        releaseRow.put("versionNo", 1);
        releaseRow.put("deployMode", "DYNAMIC_SDUI");
        releaseRow.put("releaseNote", "초기 배포");
        releaseRow.put("designTokensJson", "{\"primary\":\"#ea580c\"}");
        releaseRow.put("layoutSchemaJson", "{\"heroTitle\":\"서울 나이트 런 클럽\"}");
        releaseRow.put("webideFilesJson", "[]");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("seoul-run-club"), eq("seoul-run-club")))
                .thenReturn(List.of(siteRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("site-kkumz-003"), eq("site-kkumz-003")))
                .thenReturn(List.of(siteRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-kkumz-003"), eq(1)))
                .thenReturn(List.of(releaseRow));
        when(syncServiceApiClient.isCmsEnabled()).thenReturn(true);
        when(syncServiceApiClient.fetchCmsBootstrap(eq(101L), eq("seoul-run-club")))
                .thenReturn(new LinkedHashMap<>(Map.of(
                        "cmsSiteId", 101L,
                        "articles", List.of(Map.of("id", 101001L, "title", "반포 한강 나이트 런", "summary", "7.5K 템포런")),
                        "banners", List.of(Map.of("id", 10101L, "title", "목요일 세션 오픈")),
                        "forms", List.of(new LinkedHashMap<>(Map.of("id", 101L, "title", "게스트 런 신청", "fields", List.of())))
                )));

        Map<String, Object> runtime = kkumzService.getSiteRuntime("seoul-run-club");
        assertNotNull(runtime.get("cms"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cms = (Map<String, Object>) runtime.get("cms");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> articles = (List<Map<String, Object>>) cms.get("articles");
        assertEquals(1, articles.size());
        assertEquals("반포 한강 나이트 런", articles.get(0).get("title"));

        when(syncServiceApiClient.submitCmsForm(eq(101L), eq("seoul-run-club"), anyMap()))
                .thenReturn(new LinkedHashMap<>(Map.of("submissionId", 5001L, "totalSubmissions", 2)));

        CmsFormSubmitRequest submitReq = CmsFormSubmitRequest.builder()
                .applicantName("김러너")
                .phone("010-9999-8888")
                .optionValue("600 그룹")
                .message("첫 참가 신청합니다.")
                .build();
        Map<String, Object> submitRes = kkumzService.submitCmsForm("seoul-run-club", submitReq);
        assertEquals(5001L, submitRes.get("submissionId"));
        assertEquals(2, submitRes.get("totalSubmissions"));
    }

    @Test
    @DisplayName("10. [API 연동·액세스키 관제] GET /api/v1/kkumz/admin/api-keys 평문 시크릿 마스킹 및 인바운드 키 단건 조회/실측 latency 검증")
    void testAdminApiKeyManagement() throws Exception {
        Map<String, Object> keyRow = new LinkedHashMap<>();
        keyRow.put("id", "ak-kkumz-out-cms");
        keyRow.put("keyName", "SyncCMS 멀티사이트 연동 키");
        keyRow.put("direction", "OUTBOUND");
        keyRow.put("serviceCode", "SYNC_CMS");
        keyRow.put("baseUrl", "http://localhost:18085");
        keyRow.put("accessKey", "ak_cms_kkumz_live_01");
        keyRow.put("secretKey", "sk_cms_kkumz_test_secret_value_99");
        keyRow.put("scopesJson", "[\"cms:site:read\",\"cms:site:provision\"]");
        keyRow.put("rateLimitPerMin", 1000);
        keyRow.put("status", "ACTIVE");
        keyRow.put("callCount", 42L);

        when(jdbcTemplate.queryForList(contains("FROM kkumz_api_access_key"), any(Object[].class)))
                .thenReturn(List.of(new LinkedHashMap<>(keyRow)));

        mockMvc.perform(get("/api/v1/kkumz/admin/api-keys"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result[0].id").value("ak-kkumz-out-cms"))
                .andExpect(jsonPath("$.result[0].serviceCode").value("SYNC_CMS"))
                .andExpect(jsonPath("$.result[0].accessKey").value("ak_cms_kkumz_live_01"))
                .andExpect(jsonPath("$.result[0].secretKey").value("sk_cms****e_99"))
                .andExpect(jsonPath("$.result[0].scopes[0]").value("cms:site:read"));

        // 인바운드 키 검증 시 WHERE id = ? 단건 조회 및 실측 latencyMs >= 0 반환
        Map<String, Object> inboundRow = new LinkedHashMap<>(keyRow);
        inboundRow.put("id", "ak-kkumz-in-01");
        inboundRow.put("direction", "INBOUND");
        inboundRow.put("serviceCode", "SYNC_VERSE");
        when(jdbcTemplate.queryForList(contains("WHERE id = ?"), eq("ak-kkumz-in-01")))
                .thenReturn(List.of(new LinkedHashMap<>(inboundRow)));
        Map<String, Object> verifyRes = kkumzService.verifyAdminApiKey("ak-kkumz-in-01");
        assertEquals(Boolean.TRUE, verifyRes.get("verified"));
        assertTrue(((Number) verifyRes.get("latencyMs")).longValue() >= 0L);
        @SuppressWarnings("unchecked")
        Map<String, Object> updatedKey = (Map<String, Object>) verifyRes.get("updatedKey");
        assertEquals("sk_cms****e_99", updatedKey.get("secretKey"));
    }

    @Test
    @DisplayName("10-2. [신원 권한 상승 차단] username 누락 시 admin 폴백 없이 Fail-Fast 예외 발생 검증")
    void testMissingUsernameFailsFastWithoutAdminEscalation() {
        CreateIdeaRequest req = CreateIdeaRequest.builder()
                .promptText("신원 누락 테스트 아이디어")
                .authorUsername("   ")
                .build();
        assertThrows(IllegalArgumentException.class, () -> kkumzService.createIdea(req));
    }

    @Test
    @DisplayName("11. [AI 의도 분석 & 기능 선택] analyzeIdeaIntent 및 updateIdeaFeatures 하이브리드 자동 판별 검증")
    void testAnalyzeIdeaIntentAndUpdateFeatures() {
        Map<String, Object> ideaRow = new LinkedHashMap<>();
        ideaRow.put("id", "idea-01137479");
        ideaRow.put("authorUsername", "admin");
        ideaRow.put("authorDisplayName", "최고관리자");
        ideaRow.put("title", "맑은물 민박");
        ideaRow.put("promptText", "충남 공주 시골에 있는 냇가 옆에 위치한 맑은물 민박 사이트 만들고 싶어");
        ideaRow.put("siteType", "HYBRID");
        ideaRow.put("category", "숙박 · 민박 · 스테이");
        ideaRow.put("tagsJson", "[\"공주민박\",\"냇가평상\"]");
        ideaRow.put("enabledFeaturesJson", "[\"SHOP_PRODUCT_CATALOG\",\"CMS_DYNAMIC_FORM\"]");
        ideaRow.put("aiIntentAnalysisJson", "{\"siteType\":\"HYBRID\"}");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_idea"), eq("idea-01137479")))
                .thenReturn(List.of(new LinkedHashMap<>(ideaRow)));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_feature_catalog")))
                .thenReturn(List.of(
                        new LinkedHashMap<>(Map.of(
                                "id", "fcat-kkumz-001",
                                "featureCode", "SHOP_PRODUCT_CATALOG",
                                "engineCode", "SYNC_SHOP",
                                "categoryCode", "COMMERCE_CATALOG",
                                "categoryName", "상품·객실·메뉴 카탈로그",
                                "title", "시그니처 상품·객실·메뉴 쇼케이스",
                                "subtitle", "객실과 스테이 상품을 진열",
                                "searchKeywordsJson", "[\"민박\",\"객실\",\"숙박\"]",
                                "recommendedCategoriesJson", "[\"숙박\",\"민박\"]"
                        )),
                        new LinkedHashMap<>(Map.of(
                                "id", "fcat-kkumz-036",
                                "featureCode", "CMS_DYNAMIC_FORM",
                                "engineCode", "SYNC_CMS",
                                "categoryCode", "FORM_SCHEDULE",
                                "categoryName", "예약·신청 폼 & 일정",
                                "title", "맞춤형 온라인 예약·신청 동적 폼",
                                "subtitle", "체크인 날짜·인원·옵션 예약 폼",
                                "searchKeywordsJson", "[\"예약\",\"민박\",\"신청\"]",
                                "recommendedCategoriesJson", "[\"숙박\",\"민박\"]"
                        ))
                ));

        UpdateIdeaFeaturesRequest featReq = UpdateIdeaFeaturesRequest.builder()
                .enabledFeatures(List.of("SHOP_PRODUCT_CATALOG", "CMS_DYNAMIC_FORM"))
                .syncScreens(true)
                .build();

        Map<String, Object> updated = kkumzService.updateIdeaFeatures("idea-01137479", featReq);
        assertEquals("HYBRID", updated.get("siteType"));
        verify(jdbcTemplate, atLeastOnce()).update(contains("UPDATE kkumz_idea"), any(), any(), eq("HYBRID"), any(), any(), any(), any(), any(), eq("idea-01137479"));
    }

    @Test
    @DisplayName("12. [자가 치유형 스캐폴딩] 로고(selectedLogoSvg)·디자인 토큰 미선택 상태에서도 예외 없이 자동 복구 및 프로비저닝 검증")
    void testScaffoldSiteSelfHealingWithoutSelectedLogo() {
        Map<String, Object> incompleteIdeaRow = new LinkedHashMap<>();
        incompleteIdeaRow.put("id", "idea-cb4a9d2d");
        incompleteIdeaRow.put("authorUsername", "admin");
        incompleteIdeaRow.put("authorDisplayName", "최고관리자");
        incompleteIdeaRow.put("title", "맑은물 민박 홈페이지를 더 화려하게 만들고 싶어");
        incompleteIdeaRow.put("promptText", "충남 공주 계곡 옆 자연 친화적인 맑은물 민박 홈페이지");
        incompleteIdeaRow.put("siteType", "CMS_SITE");
        incompleteIdeaRow.put("category", "숙박 · 민박 · 스테이");
        incompleteIdeaRow.put("selectedBrandName", "");
        incompleteIdeaRow.put("selectedSiteSlug", "");
        incompleteIdeaRow.put("selectedLogoSvg", "");
        incompleteIdeaRow.put("designTokensJson", "{}");
        incompleteIdeaRow.put("enabledFeaturesJson", "[\"CMS_DYNAMIC_FORM\",\"CMS_PHOTO_GALLERY\"]");

        Map<String, Object> provisionedSiteRow = new LinkedHashMap<>();
        provisionedSiteRow.put("id", "site-self-healed");
        provisionedSiteRow.put("ideaId", "idea-cb4a9d2d");
        provisionedSiteRow.put("siteSlug", "malgeunmul-minbak");
        provisionedSiteRow.put("siteName", "맑은물 민박");
        provisionedSiteRow.put("siteType", "CMS_SITE");
        provisionedSiteRow.put("activeVersion", 1);
        provisionedSiteRow.put("cmsSiteId", 105L);
        provisionedSiteRow.put("ownerUsername", "admin");

        Map<String, Object> releaseRow = new LinkedHashMap<>();
        releaseRow.put("id", "rel-self-healed-v1");
        releaseRow.put("versionNo", 1);
        releaseRow.put("deployMode", "DYNAMIC_SDUI");
        releaseRow.put("releaseNote", "Initial Live Multisite Provisioning");
        releaseRow.put("designTokensJson", "{\"primary\":\"#0284c7\"}");
        releaseRow.put("layoutSchemaJson", "{\"heroTitle\":\"맑은물 민박\"}");
        releaseRow.put("webideFilesJson", "[]");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_idea"), eq("idea-cb4a9d2d")))
                .thenReturn(List.of(incompleteIdeaRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site"), eq("idea-cb4a9d2d")))
                .thenReturn(List.of(provisionedSiteRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), anyString(), anyString()))
                .thenReturn(List.of(provisionedSiteRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-self-healed"), eq(1)))
                .thenReturn(List.of(releaseRow));

        Map<String, Object> runtime = assertDoesNotThrow(() -> kkumzService.scaffoldSite("idea-cb4a9d2d", false));
        assertNotNull(runtime);
        verify(jdbcTemplate, atLeastOnce()).update(
                contains("selected_logo_svg = ?"),
                anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), contains("<svg"), anyString(), eq("idea-cb4a9d2d")
        );
    }

    @Test
    @DisplayName("13. [셀프 회원가입 & 자동 로그인] POST /api/v1/kkumz/sys/register 신규 메이커 가입 및 토큰 발급 검증")
    void testSelfRegisterAndAutoLogin() throws Exception {
        when(jdbcTemplate.queryForObject(contains("SELECT COUNT(*) FROM sys_user WHERE LOWER(username) = LOWER(?)"), eq(Integer.class), eq("new.maker")))
                .thenReturn(0);
        when(jdbcTemplate.queryForObject(contains("SELECT COUNT(*) FROM sys_role WHERE id = ?"), eq(Integer.class), eq("role_creator")))
                .thenReturn(1);

        Map<String, Object> savedUser = new LinkedHashMap<>();
        savedUser.put("id", "user_kkumz_new001");
        savedUser.put("username", "new.maker");
        savedUser.put("realname", "김창업 메이커");
        savedUser.put("avatar", "/images/studio/prod-keycap-artisan.jpg");
        savedUser.put("email", "new.maker@kkumz.io");
        savedUser.put("phone", "010-1234-5678");
        savedUser.put("status", 1);

        when(jdbcTemplate.queryForList(contains("FROM sys_user WHERE id = ?"), anyString()))
                .thenReturn(List.of(savedUser));
        when(jdbcTemplate.queryForList(contains("FROM sys_role r"), anyString()))
                .thenReturn(List.of(Map.of("roleName", "창업가 메이커", "value", "role_creator")));

        String body = """
                {
                  "username": "new.maker",
                  "password": "password123!",
                  "realname": "김창업 메이커",
                  "email": "new.maker@kkumz.io",
                  "phone": "010-1234-5678",
                  "roleCode": "ROLE_CREATOR"
                }
                """;

        mockMvc.perform(post("/api/v1/kkumz/sys/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result.userInfo.username").value("new.maker"))
                .andExpect(jsonPath("$.result.userInfo.realname").value("김창업 메이커"))
                .andExpect(jsonPath("$.result.roles[0].value").value("role_creator"))
                .andExpect(jsonPath("$.result.token").isNotEmpty());

        verify(jdbcTemplate, times(1)).update(
                contains("INSERT INTO sys_user"),
                anyString(), eq("new.maker"), eq("김창업 메이커"), anyString(), anyString(), eq("new.maker@kkumz.io"), eq("010-1234-5678"), eq("new.maker")
        );
        verify(jdbcTemplate, times(1)).update(
                contains("INSERT INTO sys_user_role"),
                anyString(), anyString(), eq("role_creator")
        );
    }

    @Test
    @DisplayName("14. [소유권 기반 수정 인가(Ownership RBAC)] 본인 소유 사이트 수정 허용(200) 및 타인 수정 차단(403) / 비로그인 차단(401) 검증")
    void testOwnershipRbacEnforcementOnIdeaEdit() throws Exception {
        Map<String, Object> ideaRow = new LinkedHashMap<>();
        ideaRow.put("id", "idea-kkumz-001");
        ideaRow.put("authorUsername", "soyeon.jeju");
        ideaRow.put("authorDisplayName", "한소연 대표");
        ideaRow.put("title", "말차 아뜰리에 제주");
        ideaRow.put("promptText", "제주 유기농 말차 스토어");
        ideaRow.put("siteType", "COMMERCE");
        ideaRow.put("category", "F&B · 로스터리 · 웰니스");
        ideaRow.put("tagsJson", "[\"말차\"]");
        ideaRow.put("enabledFeaturesJson", "[\"SHOP_PRODUCT_CATALOG\"]");
        ideaRow.put("specMarkdown", "# 말차 아뜰리에 제주 기획서");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_idea"), eq("idea-kkumz-001")))
                .thenReturn(List.of(ideaRow));
        when(jdbcTemplate.queryForObject(contains("FROM sys_role r"), eq(Integer.class), anyString()))
                .thenReturn(0);
        when(jdbcTemplate.queryForObject(contains("FROM kkumz_team_member tm"), eq(Integer.class), eq("idea-kkumz-001"), anyString()))
                .thenReturn(0);

        String specUpdateJson = """
                {
                  "title": "말차 아뜰리에 제주 리뉴얼",
                  "promptText": "제주 서귀포 유기농 말차 다도 스토어",
                  "siteType": "COMMERCE",
                  "specMarkdown": "# 업데이트된 기획서"
                }
                """;

        // 1) 비로그인 사용자가 수정 시도 -> 401 Unauthorized 차단
        mockMvc.perform(put("/api/v1/kkumz/ideas/idea-kkumz-001/spec")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(specUpdateJson))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(401));

        // 2) 타인(minjun.maker)이 soyeon.jeju 소유 사이트 수정 시도 -> 403 Forbidden 차단
        mockMvc.perform(put("/api/v1/kkumz/ideas/idea-kkumz-001/spec")
                        .header("X-Access-Token", KkumzSystemService.issueSignedToken("minjun.maker", List.of("ROLE_CREATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(specUpdateJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(403));

        // 3) 소유자 본인(soyeon.jeju)이 자신의 사이트 수정 시도 -> 200 OK 정상 허용
        mockMvc.perform(put("/api/v1/kkumz/ideas/idea-kkumz-001/spec")
                        .header("X-Access-Token", KkumzSystemService.issueSignedToken("soyeon.jeju", List.of("ROLE_CREATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(specUpdateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result.id").value("idea-kkumz-001"))
                .andExpect(jsonPath("$.result.canEdit").value(true))
                .andExpect(jsonPath("$.result.isOwner").value(true));
    }

    @Test
    @DisplayName("15. [E2E 소유권 격리 시나리오] 신규 아이디어 생성 귀속 · 피드 소유권 메타데이터 · 타인 사이트 배포/모집 차단 검증")
    void testEndToEndCreateIdeaFeedOwnershipAndSiteMutationIsolation() throws Exception {
        // 비로그인 아이디어 생성 시 401 차단
        mockMvc.perform(post("/api/v1/kkumz/ideas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"promptText\":\"제주 감귤 디저트 스토어\",\"siteType\":\"COMMERCE\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));

        // 사이트 소유권 검증: matcha-atelier는 soyeon.jeju 소유, desk-orbit은 minjun.maker 소유
        Map<String, Object> matchaSite = new LinkedHashMap<>();
        matchaSite.put("id", "site-kkumz-001");
        matchaSite.put("ideaId", "idea-kkumz-001");
        matchaSite.put("siteSlug", "matcha-atelier");
        matchaSite.put("siteName", "말차 아뜰리에 제주");
        matchaSite.put("siteType", "COMMERCE");
        matchaSite.put("ownerUsername", "soyeon.jeju");
        matchaSite.put("tagsJson", "[\"말차\"]");
        matchaSite.put("designTokensJson", "{\"primary\":\"#14532d\"}");

        Map<String, Object> deskSite = new LinkedHashMap<>();
        deskSite.put("id", "site-kkumz-002");
        deskSite.put("ideaId", "idea-kkumz-002");
        deskSite.put("siteSlug", "desk-orbit");
        deskSite.put("siteName", "데스크 오빗");
        deskSite.put("siteType", "COMMERCE");
        deskSite.put("ownerUsername", "minjun.maker");
        deskSite.put("tagsJson", "[\"데스크테리어\"]");
        deskSite.put("designTokensJson", "{\"primary\":\"#1e293b\"}");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site s"), any(Object[].class)))
                .thenReturn(List.of(matchaSite, deskSite));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("site-kkumz-001"), eq("site-kkumz-001")))
                .thenReturn(List.of(matchaSite));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("matcha-atelier"), eq("matcha-atelier")))
                .thenReturn(List.of(matchaSite));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("site-kkumz-002"), eq("site-kkumz-002")))
                .thenReturn(List.of(deskSite));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_team_recruit"), anyString()))
                .thenReturn(List.of());
        when(jdbcTemplate.queryForObject(contains("FROM sys_role r"), eq(Integer.class), anyString()))
                .thenReturn(0);
        when(jdbcTemplate.queryForObject(contains("FROM kkumz_team_member"), eq(Integer.class), anyString(), anyString()))
                .thenReturn(0);

        // soyeon.jeju로 로그인하여 피드 조회 시: 본인 사이트(matcha-atelier)만 canEdit=true, 타인 사이트(desk-orbit)는 canEdit=false
        mockMvc.perform(get("/api/v1/kkumz/feed")
                        .header("X-Access-Token", KkumzSystemService.issueSignedToken("soyeon.jeju", List.of("ROLE_CREATOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0].siteSlug").value("matcha-atelier"))
                .andExpect(jsonPath("$.result[0].isOwner").value(true))
                .andExpect(jsonPath("$.result[0].canEdit").value(true))
                .andExpect(jsonPath("$.result[1].siteSlug").value("desk-orbit"))
                .andExpect(jsonPath("$.result[1].isOwner").value(false))
                .andExpect(jsonPath("$.result[1].canEdit").value(false));

        // 타인(minjun.maker)이 matcha-atelier 사이트에 팀원 모집 공고 등록 시도 -> 403 Forbidden 차단
        mockMvc.perform(post("/api/v1/kkumz/sites/site-kkumz-001/recruits")
                        .header("X-Access-Token", KkumzSystemService.issueSignedToken("minjun.maker", List.of("ROLE_CREATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"positionRole\":\"FRONTEND\",\"title\":\"무단 공고 등록\",\"headcount\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        // 타인(minjun.maker)이 matcha-atelier 사이트에 대화형 디자인 수정 시도 -> 403 Forbidden 차단
        mockMvc.perform(post("/api/v1/kkumz/sites/matcha-atelier/chat-refine")
                        .header("X-Access-Token", KkumzSystemService.issueSignedToken("minjun.maker", List.of("ROLE_CREATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"instruction\":\"헤더 색상을 빨간색으로 변경\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("16. [시나리오 A] 아이디어 생성 및 scaffoldSite 실행 시 DRAFT/PRIVATE/published_version=NULL 격리 및 피드 미노출 검증")
    void testScenarioA_DraftIsolationOnCreateAndScaffold() throws Exception {
        Map<String, Object> draftIdea = new LinkedHashMap<>();
        draftIdea.put("id", "idea-draft-a");
        draftIdea.put("authorUsername", "soyeon.jeju");
        draftIdea.put("authorDisplayName", "한소연 대표");
        draftIdea.put("title", "성수 수제 캔들 공방");
        draftIdea.put("promptText", "성수동 아로마 소이캔들 원데이 클래스 및 온라인 스토어");
        draftIdea.put("siteType", "COMMERCE");
        draftIdea.put("category", "라이프스타일 · 공방");
        draftIdea.put("visibility", "PRIVATE");
        draftIdea.put("status", "DRAFT");
        draftIdea.put("selectedBrandName", "성수 아로마 아뜰리에");
        draftIdea.put("selectedSiteSlug", "seongsu-aroma-draft");
        draftIdea.put("selectedLogoSvg", "<svg viewBox='0 0 100 30'><text>성수 아로마</text></svg>");
        draftIdea.put("designTokensJson", "{\"primary\":\"#14532d\"}");
        draftIdea.put("enabledFeaturesJson", "[\"SHOP_PRODUCT_CATALOG\"]");

        Map<String, Object> draftSite = new LinkedHashMap<>();
        draftSite.put("id", "site-draft-a");
        draftSite.put("ideaId", "idea-draft-a");
        draftSite.put("siteSlug", "seongsu-aroma-draft");
        draftSite.put("siteName", "성수 아로마 아뜰리에");
        draftSite.put("siteType", "COMMERCE");
        draftSite.put("deployMode", "DYNAMIC_SDUI");
        draftSite.put("activeVersion", 1);
        draftSite.put("publishedVersion", null);
        draftSite.put("publishedAt", null);
        draftSite.put("visibility", "PRIVATE");
        draftSite.put("status", "DRAFT");
        draftSite.put("ownerUsername", "soyeon.jeju");
        draftSite.put("shopSiteId", 12L);

        Map<String, Object> releaseV1 = new LinkedHashMap<>();
        releaseV1.put("id", "rel-draft-a-v1");
        releaseV1.put("versionNo", 1);
        releaseV1.put("deployMode", "DYNAMIC_SDUI");
        releaseV1.put("releaseNote", "Initial Live Multisite Provisioning");
        releaseV1.put("designTokensJson", "{\"primary\":\"#14532d\"}");
        releaseV1.put("layoutSchemaJson", "{\"heroTitle\":\"성수 아로마 아뜰리에\"}");
        releaseV1.put("webideFilesJson", "[]");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_idea"), eq("idea-draft-a")))
                .thenReturn(List.of(draftIdea));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE idea_id = ?"), eq("idea-draft-a")))
                .thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), anyString(), anyString()))
                .thenReturn(List.of(draftSite));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-draft-a"), eq(1)))
                .thenReturn(List.of(releaseV1));

        // 소유자(soyeon.jeju)가 스캐폴딩 실행 시 DRAFT & PRIVATE & published_version=NULL로 저장됨을 검증
        mockMvc.perform(post("/api/v1/kkumz/ideas/idea-draft-a/scaffold-site")
                        .header("X-Access-Token", KkumzSystemService.issueSignedToken("soyeon.jeju", List.of("ROLE_CREATOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result.siteSlug").value("seongsu-aroma-draft"))
                .andExpect(jsonPath("$.result.status").value("DRAFT"))
                .andExpect(jsonPath("$.result.visibility").value("PRIVATE"))
                .andExpect(jsonPath("$.result.isPublished").value(false))
                .andExpect(jsonPath("$.result.activeVersion").value(1));

        verify(jdbcTemplate, times(1)).update(
                argThat(sql -> sql != null
                        && sql.contains("INSERT INTO kkumz_site")
                        && sql.contains("1, NULL, NULL")
                        && sql.contains("FALSE, 'PRIVATE'")
                        && sql.contains("'DRAFT'")),
                any(), eq("idea-draft-a"), anyString(), anyString(), anyString(), anyString(),
                anyString(), any(), any(), any(), anyString(), anyString(), anyString(), any(), any()
        );

        // getCommunityFeed 조회 시 미배포(DRAFT/PRIVATE) 사이트는 필터링되어 절대 노출되지 않음
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site s"), any(Object[].class)))
                .thenReturn(List.of(draftSite));
        List<Map<String, Object>> feed = kkumzService.getCommunityFeed(null, null, "POPULAR", null);
        assertTrue(feed.isEmpty(), "미배포 초안 사이트는 쇼케이스 피드에 노출되어서는 안 됩니다.");
    }

    @Test
    @DisplayName("17. [시나리오 B] 미배포 상태에서 소유자 A는 아이디어·사이트 열람 허용(200), 타 사용자 B 및 비로그인은 차단(403/401) 검증")
    void testScenarioB_ReadIsolationRbacForDraftIdeaAndSite() throws Exception {
        Map<String, Object> draftIdea = new LinkedHashMap<>();
        draftIdea.put("id", "idea-draft-b");
        draftIdea.put("authorUsername", "soyeon.jeju");
        draftIdea.put("authorDisplayName", "한소연 대표");
        draftIdea.put("title", "제주 비공개 프라이빗 티룸");
        draftIdea.put("promptText", "회원 전용 다도 예약제 티룸");
        draftIdea.put("siteType", "CMS_SITE");
        draftIdea.put("visibility", "PRIVATE");
        draftIdea.put("status", "DRAFT");
        draftIdea.put("selectedBrandName", "제주시크릿티");
        draftIdea.put("selectedSiteSlug", "jeju-secret-tea");

        Map<String, Object> draftSite = new LinkedHashMap<>();
        draftSite.put("id", "site-draft-b");
        draftSite.put("ideaId", "idea-draft-b");
        draftSite.put("siteSlug", "jeju-secret-tea");
        draftSite.put("siteName", "제주시크릿티");
        draftSite.put("siteType", "CMS_SITE");
        draftSite.put("deployMode", "DYNAMIC_SDUI");
        draftSite.put("activeVersion", 1);
        draftSite.put("publishedVersion", null);
        draftSite.put("visibility", "PRIVATE");
        draftSite.put("status", "DRAFT");
        draftSite.put("ownerUsername", "soyeon.jeju");

        Map<String, Object> releaseV1 = new LinkedHashMap<>();
        releaseV1.put("id", "rel-draft-b-v1");
        releaseV1.put("versionNo", 1);
        releaseV1.put("deployMode", "DYNAMIC_SDUI");
        releaseV1.put("releaseNote", "초안 생성");
        releaseV1.put("designTokensJson", "{\"primary\":\"#0f172a\"}");
        releaseV1.put("layoutSchemaJson", "{\"heroTitle\":\"제주시크릿티 초안\"}");
        releaseV1.put("webideFilesJson", "[]");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_idea"), eq("idea-draft-b")))
                .thenReturn(List.of(draftIdea));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("jeju-secret-tea"), eq("jeju-secret-tea")))
                .thenReturn(List.of(draftSite));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-draft-b"), eq(1)))
                .thenReturn(List.of(releaseV1));
        when(jdbcTemplate.queryForObject(contains("FROM sys_role r"), eq(Integer.class), anyString()))
                .thenReturn(0);
        when(jdbcTemplate.queryForObject(contains("FROM kkumz_team_member"), eq(Integer.class), anyString(), anyString()))
                .thenReturn(0);

        // 1) 비로그인 사용자가 아이디어 상세 조회 시도 -> 401 차단
        mockMvc.perform(get("/api/v1/kkumz/ideas/idea-draft-b"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));

        String minjunToken = KkumzSystemService.issueSignedToken("minjun.maker", List.of("ROLE_CREATOR"));
        String soyeonToken = KkumzSystemService.issueSignedToken("soyeon.jeju", List.of("ROLE_CREATOR"));

        // 2) 타 사용자(minjun.maker)가 타인의 아이디어 상세 조회 시도 -> 403 차단
        mockMvc.perform(get("/api/v1/kkumz/ideas/idea-draft-b")
                        .header("X-Access-Token", minjunToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        // 3) 소유자(soyeon.jeju)가 본인 아이디어 상세 조회 -> 200 성공
        mockMvc.perform(get("/api/v1/kkumz/ideas/idea-draft-b")
                        .header("X-Access-Token", soyeonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.id").value("idea-draft-b"))
                .andExpect(jsonPath("$.result.isOwner").value(true));

        // 4) 비로그인 방문자가 미배포 사이트 런타임(/sites/jeju-secret-tea/runtime) 조회 시도 -> 403 차단
        mockMvc.perform(get("/api/v1/kkumz/sites/jeju-secret-tea/runtime"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        // 5) 타 사용자(minjun.maker)가 미배포 사이트 런타임 조회 시도 -> 403 차단
        mockMvc.perform(get("/api/v1/kkumz/sites/jeju-secret-tea/runtime")
                        .header("X-Access-Token", minjunToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        // 6) 소유자(soyeon.jeju)가 미배포 사이트 런타임 조회 -> 200 성공 및 미리보기 메타데이터 포함
        mockMvc.perform(get("/api/v1/kkumz/sites/jeju-secret-tea/runtime")
                        .header("X-Access-Token", soyeonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.siteSlug").value("jeju-secret-tea"))
                .andExpect(jsonPath("$.result.isPublished").value(false))
                .andExpect(jsonPath("$.result.isPreviewMode").value(true))
                .andExpect(jsonPath("$.result.renderedVersion").value(1));
    }

    @Test
    @DisplayName("18. [시나리오 C & D] deploySite 실행 시 공개 전환, 배포 후 추가 편집 시 작업본(active_version)과 배포본(published_version) 분리 및 비공개 전환(unpublishSite) 검증")
    void testScenarioCAndD_DeployAndWorkingVsPublishedVersionIsolation() throws Exception {
        Map<String, Object> siteState = new LinkedHashMap<>();
        siteState.put("id", "site-lifecycle-cd");
        siteState.put("ideaId", "idea-lifecycle-cd");
        siteState.put("siteSlug", "gongju-stay");
        siteState.put("siteName", "공주 맑은물 스테이");
        siteState.put("siteType", "HYBRID");
        siteState.put("deployMode", "DYNAMIC_SDUI");
        siteState.put("activeVersion", 1);
        siteState.put("publishedVersion", null);
        siteState.put("visibility", "PRIVATE");
        siteState.put("status", "DRAFT");
        siteState.put("ownerUsername", "soyeon.jeju");

        Map<String, Object> releaseV1 = new LinkedHashMap<>();
        releaseV1.put("id", "rel-cd-v1");
        releaseV1.put("versionNo", 1);
        releaseV1.put("deployMode", "DYNAMIC_SDUI");
        releaseV1.put("releaseNote", "v1 공식 오픈 배포본");
        releaseV1.put("designTokensJson", "{\"primary\":\"#14532d\"}");
        releaseV1.put("layoutSchemaJson", "{\"heroTitle\":\"v1 정식 배포 헤드라인\"}");
        releaseV1.put("webideFilesJson", "[]");

        Map<String, Object> releaseV2 = new LinkedHashMap<>();
        releaseV2.put("id", "rel-cd-v2");
        releaseV2.put("versionNo", 2);
        releaseV2.put("deployMode", "DYNAMIC_SDUI");
        releaseV2.put("releaseNote", "v2 스튜디오 작업 중 미배포 수정본");
        releaseV2.put("designTokensJson", "{\"primary\":\"#1e3a8a\"}");
        releaseV2.put("layoutSchemaJson", "{\"heroTitle\":\"v2 미배포 작업 중 헤드라인\"}");
        releaseV2.put("webideFilesJson", "[]");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), anyString(), anyString()))
                .thenAnswer(inv -> List.of(new LinkedHashMap<>(siteState)));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-lifecycle-cd"), eq(1)))
                .thenReturn(List.of(releaseV1));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-lifecycle-cd"), eq(2)))
                .thenReturn(List.of(releaseV2));
        when(jdbcTemplate.queryForObject(contains("FROM sys_role r"), eq(Integer.class), anyString()))
                .thenReturn(0);
        when(jdbcTemplate.queryForObject(contains("FROM kkumz_team_member"), eq(Integer.class), anyString(), anyString()))
                .thenReturn(0);

        // [시나리오 C] 소유자(soyeon.jeju)가 deploySite 실행 -> status='ACTIVE', visibility=PUBLIC/UNLISTED, published_version=1로 전환
        doAnswer(inv -> {
            String vis = inv.getArgument(2);
            siteState.put("status", "ACTIVE");
            siteState.put("visibility", vis);
            siteState.put("activeVersion", 1);
            siteState.put("publishedVersion", 1);
            return 1;
        }).when(jdbcTemplate).update(contains("SET deploy_mode = ?, visibility = ?"),
                any(), any(), any(), any(), any(), any());

        String soyeonToken = KkumzSystemService.issueSignedToken("soyeon.jeju", List.of("ROLE_CREATOR"));
        String minjunToken = KkumzSystemService.issueSignedToken("minjun.maker", List.of("ROLE_CREATOR"));

        mockMvc.perform(post("/api/v1/kkumz/sites/gongju-stay/deploy")
                        .header("X-Access-Token", soyeonToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deployMode\":\"DYNAMIC_SDUI\",\"visibility\":\"PUBLIC\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.isPublished").value(true))
                .andExpect(jsonPath("$.result.publishedVersion").value(1))
                .andExpect(jsonPath("$.result.activeVersion").value(1))
                .andExpect(jsonPath("$.result.hasUnpublishedChanges").value(false));

        // 배포 완료 후 타 사용자(minjun.maker)의 런타임 조회가 200 성공하며 v1 배포본이 반환됨
        mockMvc.perform(get("/api/v1/kkumz/sites/gongju-stay/runtime")
                        .header("X-Access-Token", minjunToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.isPublished").value(true))
                .andExpect(jsonPath("$.result.renderedVersion").value(1))
                .andExpect(jsonPath("$.result.layoutSchema.heroTitle").value("v1 정식 배포 헤드라인"));

        // [시나리오 D] 배포 완료 후 소유자(soyeon.jeju)가 스튜디오에서 추가 편집하여 active_version=2가 되었으나 아직 재배포하지 않은 상태
        siteState.put("activeVersion", 2);
        siteState.put("publishedVersion", 1);

        // 소유자(soyeon.jeju)가 조회할 때는 최신 작업 버전(v2)과 hasUnpublishedChanges=true가 반환됨
        mockMvc.perform(get("/api/v1/kkumz/sites/gongju-stay/runtime")
                        .header("X-Access-Token", soyeonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.activeVersion").value(2))
                .andExpect(jsonPath("$.result.publishedVersion").value(1))
                .andExpect(jsonPath("$.result.renderedVersion").value(2))
                .andExpect(jsonPath("$.result.hasUnpublishedChanges").value(true))
                .andExpect(jsonPath("$.result.layoutSchema.heroTitle").value("v2 미배포 작업 중 헤드라인"));

        // 반면 타 사용자(minjun.maker) 및 비로그인 방문자가 조회할 때는 미배포 작업본(v2)이 아닌 공개 배포본(v1)만 반환됨!
        mockMvc.perform(get("/api/v1/kkumz/sites/gongju-stay/runtime")
                        .header("X-Access-Token", minjunToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.renderedVersion").value(1))
                .andExpect(jsonPath("$.result.layoutSchema.heroTitle").value("v1 정식 배포 헤드라인"));

        // 소유자가 unpublish 실행 시 다시 DRAFT/PRIVATE로 전환되어 타 사용자 접근이 즉시 403 차단됨
        doAnswer(inv -> {
            siteState.put("status", "DRAFT");
            siteState.put("visibility", "PRIVATE");
            siteState.put("publishedVersion", null);
            return 1;
        }).when(jdbcTemplate).update(contains("SET status = 'DRAFT', visibility = 'PRIVATE', published_version = NULL"), anyString());

        mockMvc.perform(post("/api/v1/kkumz/sites/gongju-stay/unpublish")
                        .header("X-Access-Token", soyeonToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.isPublished").value(false))
                .andExpect(jsonPath("$.result.visibility").value("PRIVATE"));

        mockMvc.perform(get("/api/v1/kkumz/sites/gongju-stay/runtime")
                        .header("X-Access-Token", minjunToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("19. [엄격 기능 게이팅 & SyncShop 실데이터 연동] D2C 쇼핑몰(matcha-atelier)에 민박 더미 미오염 및 실리뷰·FAQ·SKU·커스텀CSS 연동 검증")
    void testStrictFeatureGatingAndSyncShopRealDataFederation() {
        Map<String, Object> siteRow = new LinkedHashMap<>();
        siteRow.put("id", "site-kkumz-001");
        siteRow.put("ideaId", "idea-kkumz-001");
        siteRow.put("siteSlug", "matcha-atelier");
        siteRow.put("siteName", "말차 아뜰리에 제주");
        siteRow.put("siteType", "COMMERCE");
        siteRow.put("category", "FOOD_BEVERAGE");
        siteRow.put("brandSlogan", "제주 서귀포 첫물 차광 말차 아뜰리에");
        siteRow.put("shopSiteId", 2L);
        siteRow.put("cmsSiteId", null);
        siteRow.put("deployMode", "CUSTOM_BUNDLE");
        siteRow.put("activeVersion", 2);
        siteRow.put("publishedVersion", 2);
        siteRow.put("visibility", "PUBLIC");
        siteRow.put("status", "ACTIVE");
        siteRow.put("ownerUsername", "soyeon.jeju");

        Map<String, Object> releaseRow = new LinkedHashMap<>();
        releaseRow.put("id", "rel-kkumz-001-v2");
        releaseRow.put("versionNo", 2);
        releaseRow.put("deployMode", "CUSTOM_BUNDLE");
        releaseRow.put("releaseNote", "보태니컬 에디토리얼 개편");
        releaseRow.put("designTokensJson", "{\"primary\":\"#14532d\",\"surface\":\"#f7f5ee\",\"surfaceMode\":\"WARM\",\"fontPreset\":\"SERIF_EDITORIAL\"}");
        releaseRow.put("layoutSchemaJson", "{\"themeArchetype\":\"EDITORIAL_BOTANICAL\",\"heroStyle\":\"EDITORIAL_STORY\",\"showCmsForm\":false,\"enabledFeatures\":[\"SHOP_PRODUCT_GRID\",\"SHOP_PHOTO_REVIEWS\",\"CMS_BRAND_MAGAZINE\",\"CMS_FAQ_ACCORDION\"]}");
        releaseRow.put("webideFilesJson", "[{\"path\":\"src/CustomStyles.css\",\"language\":\"css\",\"content\":\".sf-root { letter-spacing: -0.01em; } <style>body{display:none}</style><script>alert(1)</script>\"}]");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("matcha-atelier"), eq("matcha-atelier")))
                .thenReturn(List.of(siteRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-kkumz-001"), eq(2)))
                .thenReturn(List.of(releaseRow));
        when(jdbcTemplate.queryForList(contains("kkumz_content_category"), eq("FOOD_BEVERAGE")))
                .thenReturn(List.of(Map.of("label", "F&B & 로스터리")));

        Map<String, Object> shopBootstrap = new LinkedHashMap<>();
        shopBootstrap.put("shopSiteId", 2L);
        shopBootstrap.put("products", List.of(new LinkedHashMap<>(Map.of("id", 201L, "name", "첫물 말차 40g 틴캔", "pic", "/images/studio/prod-matcha-tin.jpg", "price", 38000))));
        shopBootstrap.put("banners", List.of(Map.of("id", 201L, "name", "햇차 오픈", "pic", "/images/studio/banner-matcha-jeju.jpg")));
        shopBootstrap.put("categories", List.of(Map.of("id", 201L, "name", "세레모니얼 말차")));
        shopBootstrap.put("coupons", List.of(Map.of("id", 201L, "name", "웰컴 바우처", "amount", 5000, "code", "MATCHA-JEJU-5K")));
        shopBootstrap.put("reviews", List.of(Map.of("id", 201L, "author", "최*우 티소믈리에", "rating", 5, "comment", "에메랄드빛 수색과 깊은 감칠맛이 일품입니다.")));
        shopBootstrap.put("faqs", List.of(Map.of("id", 201L, "q", "개봉 후 말차 가루 보관 방법이 궁금합니다.", "a", "밀봉 후 냉장 보관을 권장합니다.")));
        shopBootstrap.put("subjects", List.of(Map.of("id", 201L, "title", "제주 서귀포 21일 차광 재배의 비밀", "cover", "/images/studio/banner-matcha-jeju.jpg")));
        shopBootstrap.put("skus", List.of(Map.of("id", 2001L, "productId", 201L, "skuCode", "MA-40G", "spData", "[{\"key\":\"용량\",\"value\":\"40g 틴캔\"}]")));
        when(syncServiceApiClient.fetchShopBootstrap(eq(2L), eq("matcha-atelier")))
                .thenReturn(shopBootstrap);

        Map<String, Object> runtime = kkumzService.getSiteRuntime("matcha-atelier");

        assertEquals("EDITORIAL_BOTANICAL", runtime.get("themeArchetype"));
        assertEquals("WARM", runtime.get("surfaceMode"));
        assertEquals("SERIF_EDITORIAL", runtime.get("fontPreset"));
        assertEquals("F&B & 로스터리", runtime.get("categoryLabel"));
        assertNull(runtime.get("cmsForm"), "순수 D2C 스토어에는 강제 예약 폼이 주입되어서는 안 됩니다.");

        @SuppressWarnings("unchecked")
        Map<String, Object> fb = (Map<String, Object>) runtime.get("featureBlocks");
        assertNull(fb.get("pricingMatrix"), "SHOP_PRICING_MATRIX 미선택 사이트에 시즌 요금표가 오염되어서는 안 됩니다.");
        assertNull(fb.get("spaceTour"), "CMS_SPACE_TOUR 미선택 사이트에 스페이스 투어가 오염되어서는 안 됩니다.");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> reviews = (List<Map<String, Object>>) fb.get("reviews");
        assertEquals(1, reviews.size());
        assertEquals("최*우 티소믈리에", reviews.get(0).get("author"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> faqs = (List<Map<String, Object>>) fb.get("faqItems");
        assertEquals(1, faqs.size());
        assertEquals("개봉 후 말차 가루 보관 방법이 궁금합니다.", faqs.get(0).get("q"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> articles = (List<Map<String, Object>>) runtime.get("articles");
        assertEquals(1, articles.size());
        assertEquals("제주 서귀포 21일 차광 재배의 비밀", articles.get(0).get("title"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> products = (List<Map<String, Object>>) runtime.get("products");
        @SuppressWarnings("unchecked")
        List<String> prodOptions = (List<String>) products.get(0).get("options");
        assertNotNull(prodOptions);
        assertEquals("40g 틴캔", prodOptions.get(0));

        String customCss = String.valueOf(runtime.get("customCss"));
        assertTrue(customCss.contains("letter-spacing"));
        assertFalse(customCss.contains("<script>"), "CustomStyles.css 내 스크립트 태그는 반드시 새니타이징되어야 합니다.");
        assertFalse(customCss.contains("<style>"), "CustomStyles.css 내 style 태그도 백엔드에서 새니타이징되어야 합니다.");
    }

    @Test
    @DisplayName("20. [장바구니 쿠폰 할인 & 옵션 메모 반영] createCommerceOrder SyncShop REST API 전달 및 장애 시 Fail-Fast 전파 검증")
    void testCreateCommerceOrderAppliesCouponDiscountAndOptionNote() {
        Map<String, Object> siteRow = new LinkedHashMap<>();
        siteRow.put("id", "site-kkumz-001");
        siteRow.put("siteSlug", "matcha-atelier");
        siteRow.put("siteName", "말차 아뜰리에 제주");
        siteRow.put("shopSiteId", 2L);
        siteRow.put("ownerUsername", "soyeon.jeju");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("matcha-atelier"), eq("matcha-atelier")))
                .thenReturn(List.of(siteRow));

        Map<String, Object> apiOrderResult = new LinkedHashMap<>();
        apiOrderResult.put("orderId", 9001L);
        apiOrderResult.put("orderSn", "KKUMZ-COUPON-001");
        apiOrderResult.put("productName", "첫물 세레모니얼 말차 40g");
        apiOrderResult.put("totalAmount", new BigDecimal("76000"));
        apiOrderResult.put("discountAmount", new BigDecimal("5000"));
        apiOrderResult.put("payAmount", new BigDecimal("71000"));
        apiOrderResult.put("note", "[옵션: 40g 틴캔] [쿠폰: MATCHA-JEJU-5K (-5,000원)]");
        apiOrderResult.put("remainingStock", 23);

        when(syncServiceApiClient.createShopOrder(eq(2L), eq("matcha-atelier"), anyMap()))
                .thenReturn(apiOrderResult);

        CommerceOrderRequest req = new CommerceOrderRequest();
        req.setProductId(201L);
        req.setQuantity(2);
        req.setReceiverName("한소연");
        req.setReceiverPhone("CONTACT-KR-MATCHA");
        req.setReceiverAddress("제주 서귀포시 안덕면");
        req.setCouponCode("MATCHA-JEJU-5K");
        req.setNote("[옵션: 40g 틴캔] [쿠폰: MATCHA-JEJU-5K (-5,000원)]");

        Map<String, Object> res = kkumzService.createCommerceOrder("matcha-atelier", req);

        assertEquals(0, new BigDecimal("76000").compareTo((BigDecimal) res.get("totalAmount")));
        assertEquals(0, new BigDecimal("5000").compareTo((BigDecimal) res.get("discountAmount")));
        assertEquals(0, new BigDecimal("71000").compareTo((BigDecimal) res.get("payAmount")));
        assertEquals("PENDING_PAYMENT", res.get("status"));
        assertEquals("[옵션: 40g 틴캔] [쿠폰: MATCHA-JEJU-5K (-5,000원)]", res.get("note"));
        assertEquals(23, res.get("remainingStock"));

        // SyncShop 원격 API 오류 시 cross-DB 폴백 없이 투명하게 예외 전파
        when(syncServiceApiClient.createShopOrder(eq(2L), eq("matcha-atelier"), anyMap()))
                .thenThrow(new IllegalStateException("SYNC_SHOP API 연동 오류: HTTP 503"));
        assertThrows(IllegalStateException.class, () -> kkumzService.createCommerceOrder("matcha-atelier", req));
    }

    @Test
    @DisplayName("21. [프롬프트 기반 의도 분석] AI 자율 인테이크 에이전트 결과의 카탈로그 검증, 시스템 코드 미노출 및 사용자 직접 요청(customRequests) 보존 검증")
    @SuppressWarnings("unchecked")
    void testAnalyzeIdeaIntentSanitizesSystemEnumsAndPreservesCustomRequests() {
        com.empasy.sync.kkumz.domain.KkumzAiGatewayService mockAiGateway =
                Mockito.mock(com.empasy.sync.kkumz.domain.KkumzAiGatewayService.class);
        org.springframework.beans.factory.ObjectProvider<com.empasy.sync.kkumz.domain.KkumzAiGatewayService> aiProvider =
                Mockito.mock(org.springframework.beans.factory.ObjectProvider.class);
        when(aiProvider.getIfAvailable()).thenReturn(mockAiGateway);
        when(mockAiGateway.executeAutonomousAgentWithTools(eq("INTAKE_ORCHESTRATOR"), anyString(), anyMap(), any(), any(), any(), anyInt()))
                .thenReturn("""
                        {
                          "action": "PROCEED",
                          "renderTrack": "DYNAMIC_SDUI",
                          "brandPolicy": "KEEP_EXPLICIT",
                          "explicitBrandName": "엠파시 디자인 스튜디오",
                          "projectTitle": "엠파시 디자인 스튜디오 포트폴리오",
                          "siteType": "CMS_SITE",
                          "category": "디자인 스튜디오",
                          "summary": "디자인 스튜디오 포트폴리오 및 견적 문의 웹사이트 구성안",
                          "themeArchetype": "MODERN_EDITORIAL",
                          "recommendedFeatures": ["CMS_HERO_SHOWCASE", "CMS_SPACE_TOUR", "CMS_DYNAMIC_BOOKING_FORM", "SHOP_PRICING_MATRIX"],
                          "recommendedReasons": {
                            "CMS_HERO_SHOWCASE": "스튜디오의 대표 작업과 철학을 첫 화면에 강조합니다.",
                            "CMS_SPACE_TOUR": "포트폴리오 작업물을 시각적 갤러리로 탐색할 수 있습니다.",
                            "CMS_DYNAMIC_BOOKING_FORM": "프로젝트 견적과 상담 문의를 즉시 접수합니다."
                          },
                          "tags": ["디자인스튜디오", "포트폴리오", "견적문의"]
                        }
                        """);
        KkumzService aiEnabledService = new KkumzService(jdbcTemplate, new ObjectMapper(), aiProvider, null, null, null);
        aiEnabledService.setSyncServiceApiClient(syncServiceApiClient);

        Map<String, Object> ideaRow = new LinkedHashMap<>();
        ideaRow.put("id", "idea-corp-001");
        ideaRow.put("authorUsername", "admin");
        ideaRow.put("authorDisplayName", "최고관리자");
        ideaRow.put("title", "엠파시 디자인 스튜디오");
        ideaRow.put("promptText", "우리 디자인 스튜디오 포트폴리오와 견적 문의 홈페이지 만들고 싶어");
        ideaRow.put("siteType", "CMS_SITE");
        ideaRow.put("category", "AUTO");
        ideaRow.put("tagsJson", "[]");
        ideaRow.put("enabledFeaturesJson", "[]");
        ideaRow.put("aiIntentAnalysisJson", "{\"customRequests\":[\"포트폴리오 필터 갤러리\",\"카카오톡 상담 버튼\"]}");

        List<Map<String, Object>> catalogRows = List.of(
                new LinkedHashMap<>(Map.of(
                        "id", "fcat-kkumz-006",
                        "featureCode", "CMS_HERO_SHOWCASE",
                        "engineCode", "SYNC_CMS",
                        "categoryCode", "STORY_VISUAL",
                        "categoryName", "소개 · 갤러리",
                        "title", "첫 화면 대표 배너",
                        "subtitle", "대표 사진과 핵심 한 줄 소개로 첫인상을 사로잡아요",
                        "searchKeywordsJson", "[\"첫화면\",\"회사소개\",\"스튜디오\"]",
                        "recommendedCategoriesJson", "[\"HYBRID\",\"전체\",\"회사소개\"]"
                )),
                new LinkedHashMap<>(Map.of(
                        "id", "fcat-kkumz-008",
                        "featureCode", "CMS_SPACE_TOUR",
                        "engineCode", "SYNC_CMS",
                        "categoryCode", "STORY_VISUAL",
                        "categoryName", "소개 · 갤러리",
                        "title", "사진 갤러리 · 공간 둘러보기",
                        "subtitle", "작업물·현장 사진을 앨범으로 모아 크게 확대해 볼 수 있어요",
                        "searchKeywordsJson", "[\"포트폴리오\",\"갤러리\",\"사진\"]",
                        "recommendedCategoriesJson", "[\"HYBRID\",\"포트폴리오\",\"스튜디오\"]"
                )),
                new LinkedHashMap<>(Map.of(
                        "id", "fcat-kkumz-011",
                        "featureCode", "CMS_DYNAMIC_BOOKING_FORM",
                        "engineCode", "SYNC_CMS",
                        "categoryCode", "FORM_SCHEDULE",
                        "categoryName", "예약 · 소통",
                        "title", "예약 · 문의 신청서",
                        "subtitle", "이름, 연락처, 희망 일정과 요청 내용을 온라인으로 접수받아요",
                        "searchKeywordsJson", "[\"견적\",\"문의\",\"신청서\"]",
                        "recommendedCategoriesJson", "[\"HYBRID\",\"전체\",\"회사소개\"]"
                ))
        );

        when(jdbcTemplate.queryForList(contains("FROM kkumz_idea"), eq("idea-corp-001")))
                .thenReturn(List.of(new LinkedHashMap<>(ideaRow)));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_feature_catalog")))
                .thenReturn(catalogRows);

        org.mockito.ArgumentCaptor<String> intentJsonCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        when(jdbcTemplate.update(contains("SET title = ?, prompt_text = ?"),
                any(), any(), any(), any(), any(), any(), intentJsonCaptor.capture(), any(), eq("idea-corp-001")))
                .thenReturn(1);

        AnalyzeIntentRequest req = AnalyzeIntentRequest.builder()
                .title("엠파시 디자인 스튜디오")
                .promptText("우리 디자인 스튜디오 포트폴리오와 견적 문의 홈페이지 만들고 싶어")
                .applyRecommendedFeatures(true)
                .build();

        aiEnabledService.analyzeIdeaIntent("idea-corp-001", req);

        String savedIntentJson = intentJsonCaptor.getValue();
        assertNotNull(savedIntentJson);
        assertFalse(savedIntentJson.contains("'HYBRID' 맥락에 최적화된"), "내부 시스템 코드 HYBRID가 추천 사유에 노출되어서는 안 됩니다.");
        assertTrue(savedIntentJson.contains("포트폴리오 필터 갤러리"), "사용자가 직접 추가한 요청(customRequests)이 분석 후에도 보존되어야 합니다.");
        assertTrue(savedIntentJson.contains("카카오톡 상담 버튼"), "사용자가 직접 추가한 요청(customRequests)이 분석 후에도 보존되어야 합니다.");
        assertFalse(savedIntentJson.contains("SHOP_PRICING_MATRIX"), "카탈로그에 없거나 미등록된 요금표 기능이 필터링 없이 저장되어서는 안 됩니다.");
    }

    @Test
    @DisplayName("22. [Step 4 섹션 제거 & 리뷰/FAQ 엄격 게이팅] chatRefineSite 기능 제외 시 블록·플래그 정리 및 런타임 미노출 검증")
    void testChatRefineDirectFeatureRemovalClearsBlockAndFlags() {
        Map<String, Object> siteRow = new LinkedHashMap<>();
        siteRow.put("id", "site-clean-01");
        siteRow.put("ideaId", "idea-clean-01");
        siteRow.put("siteSlug", "studio-clean");
        siteRow.put("siteName", "클린 스튜디오");
        siteRow.put("siteType", "HYBRID");
        siteRow.put("category", "스튜디오");
        siteRow.put("brandSlogan", "간결한 브랜드 경험");
        siteRow.put("shopSiteId", 5L);
        siteRow.put("activeVersion", 1);
        siteRow.put("publishedVersion", null);
        siteRow.put("visibility", "PRIVATE");
        siteRow.put("status", "DRAFT");
        siteRow.put("ownerUsername", "admin");

        Map<String, Object> releaseV1 = new LinkedHashMap<>();
        releaseV1.put("id", "rel-clean-v1");
        releaseV1.put("versionNo", 1);
        releaseV1.put("deployMode", "DYNAMIC_SDUI");
        releaseV1.put("releaseNote", "초기 생성");
        releaseV1.put("designTokensJson", "{\"primary\":\"#0f766e\"}");
        releaseV1.put("layoutSchemaJson", """
                {
                  "heroTitle": "클린 스튜디오",
                  "showCmsForm": true,
                  "enabledFeatures": ["CMS_HERO_SHOWCASE", "SHOP_PRICING_MATRIX", "SHOP_PHOTO_REVIEWS", "CMS_DYNAMIC_BOOKING_FORM"],
                  "featureBlocks": {
                    "pricingMatrix": {"title": "요금표", "rows": [{"tier": "기본", "price": "100,000원"}]},
                    "reviews": [{"author": "김고객", "rating": 5, "comment": "좋아요"}]
                  }
                }
                """);
        releaseV1.put("webideFilesJson", "[]");

        org.mockito.ArgumentCaptor<String> savedLayoutCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), anyString(), anyString()))
                .thenAnswer(inv -> List.of(new LinkedHashMap<>(siteRow)));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-clean-01"), eq(1)))
                .thenReturn(List.of(releaseV1));
        when(jdbcTemplate.update(contains("INSERT INTO kkumz_site_release"),
                anyString(), eq("site-clean-01"), eq(2), anyString(), anyString(), anyString(), savedLayoutCaptor.capture(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(1);

        // v2 런타임 조회 시 방금 저장된 layout_schema_json을 반환하도록 연결
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-clean-01"), eq(2)))
                .thenAnswer(inv -> {
                    Map<String, Object> relV2 = new LinkedHashMap<>(releaseV1);
                    relV2.put("id", "rel-clean-v2");
                    relV2.put("versionNo", 2);
                    relV2.put("layoutSchemaJson", savedLayoutCaptor.getValue());
                    return List.of(relV2);
                });
        // SyncShop에 기존 리뷰가 있더라도 SHOP_PHOTO_REVIEWS를 뺐으면 런타임에 다시 주입되지 않아야 함
        when(syncServiceApiClient.fetchShopBootstrap(eq(5L), eq("studio-clean")))
                .thenReturn(new LinkedHashMap<>(Map.of(
                        "shopSiteId", 5L,
                        "reviews", List.of(Map.of("id", 1L, "author", "기존리뷰어", "rating", 5, "comment", "재주입 금지"))
                )));
        when(jdbcTemplate.update(contains("SET site_name = ?, brand_slogan = ?, logo_svg = ?, active_version = ?"),
                any(), any(), any(), eq(2), eq("site-clean-01")))
                .thenAnswer(inv -> {
                    siteRow.put("activeVersion", 2);
                    return 1;
                });

        ChatRefineRequest refineReq = ChatRefineRequest.builder()
                .instruction("")
                .layoutOverrides(Map.of("enabledFeatures", List.of("CMS_HERO_SHOWCASE")))
                .build();

        Map<String, Object> runtime = kkumzService.chatRefineSite("studio-clean", refineReq);

        String savedLayout = savedLayoutCaptor.getValue();
        assertTrue(savedLayout.contains("\"showCmsForm\":false"), "CMS_DYNAMIC_BOOKING_FORM 제거 시 showCmsForm이 false로 정리되어야 합니다.");
        assertFalse(savedLayout.contains("pricingMatrix"), "SHOP_PRICING_MATRIX 제거 시 featureBlocks.pricingMatrix가 삭제되어야 합니다.");
        assertFalse(savedLayout.contains("\"reviews\""), "SHOP_PHOTO_REVIEWS 제거 시 featureBlocks.reviews가 삭제되어야 합니다.");

        @SuppressWarnings("unchecked")
        Map<String, Object> runtimeBlocks = (Map<String, Object>) runtime.get("featureBlocks");
        assertNull(runtimeBlocks.get("reviews"), "SHOP_PHOTO_REVIEWS가 제외된 상태에서는 SyncShop 리뷰가 다시 주입되지 않아야 합니다.");
    }

    @Test
    @DisplayName("23. [비숙박 업종 이미지 오매칭 차단 & DEGRADED 투명성] 정육 쇼핑몰 스캐폴딩 시 민박·커피 사진 강제 주입 차단 및 AI 지연 상태 기록 검증")
    void testScaffoldBlocksUnrelatedCuratedMediaAndMarksDegradedWhenAiUnavailable() {
        Map<String, Object> butcherIdea = new LinkedHashMap<>();
        butcherIdea.put("id", "idea-hanwoo-01");
        butcherIdea.put("authorUsername", "admin");
        butcherIdea.put("authorDisplayName", "최고관리자");
        butcherIdea.put("title", "프리미엄 한우 정육 쇼핑몰");
        butcherIdea.put("promptText", "1++ 등급 한우 등심 안심 선물세트를 산지 직송으로 판매하는 프리미엄 정육 쇼핑몰");
        butcherIdea.put("siteType", "COMMERCE");
        butcherIdea.put("category", "프리미엄 온라인 정육 쇼핑몰");
        butcherIdea.put("selectedBrandName", "한우큐레이션");
        butcherIdea.put("selectedSiteSlug", "hanwoo-curation");
        butcherIdea.put("selectedLogoSvg", "<svg viewBox='0 0 100 30'><text>한우큐레이션</text></svg>");
        butcherIdea.put("designTokensJson", "{\"primary\":\"#7c2d12\"}");
        butcherIdea.put("enabledFeaturesJson", "[\"SHOP_PRODUCT_CATALOG\"]");

        List<Map<String, Object>> curatedMediaRows = List.of(
                Map.of(
                        "itemValue", "LIFESTYLE_HYBRID",
                        "itemText", "로스터리·라이프스타일 복합",
                        "mediaJson", "{\"hero\":\"/images/studio/banner-geisha-coffee.jpg\",\"items\":[\"/images/studio/prod-geisha-beans.jpg\"],\"keywords\":[\"로스터리\",\"원두\"]}"
                ),
                Map.of(
                        "itemValue", "HOSPITALITY_STAY",
                        "itemText", "숙박·스테이·공간대여",
                        "mediaJson", "{\"hero\":\"/images/studio/banner-minbak-creek.jpg\",\"items\":[\"/images/studio/minbak-room-ondol.jpg\"],\"keywords\":[\"ACCOMMODATION\",\"숙박\",\"민박\",\"스테이\"]}"
                )
        );

        Map<String, Object> siteRow = new LinkedHashMap<>();
        siteRow.put("id", "site-hanwoo-01");
        siteRow.put("ideaId", "idea-hanwoo-01");
        siteRow.put("siteSlug", "hanwoo-curation");
        siteRow.put("siteName", "한우큐레이션");
        siteRow.put("siteType", "COMMERCE");
        siteRow.put("category", "프리미엄 온라인 정육 쇼핑몰");
        siteRow.put("deployMode", "DYNAMIC_SDUI");
        siteRow.put("activeVersion", 1);
        siteRow.put("status", "DRAFT");
        siteRow.put("visibility", "PRIVATE");
        siteRow.put("ownerUsername", "admin");

        org.mockito.ArgumentCaptor<String> savedLayoutCaptor = org.mockito.ArgumentCaptor.forClass(String.class);

        when(jdbcTemplate.queryForList(
                argThat(sql -> sql != null && sql.contains("FROM kkumz_idea") && !sql.contains("FROM kkumz_idea_")),
                eq("idea-hanwoo-01")))
                .thenReturn(List.of(butcherIdea));
        when(jdbcTemplate.queryForList(contains("kkumz_curated_media")))
                .thenReturn(curatedMediaRows);
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE idea_id = ?"), eq("idea-hanwoo-01"), eq("hanwoo-curation")))
                .thenReturn(List.of());
        when(jdbcTemplate.update(contains("INSERT INTO kkumz_site_release"),
                anyString(), anyString(), eq(1), anyString(), anyString(), anyString(), savedLayoutCaptor.capture(), anyString(), anyString(), anyString(), any()))
                .thenReturn(1);
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("hanwoo-curation"), eq("hanwoo-curation")))
                .thenReturn(List.of(siteRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-hanwoo-01"), eq(1)))
                .thenAnswer(inv -> {
                    Map<String, Object> rel = new LinkedHashMap<>();
                    rel.put("id", "rel-hanwoo-v1");
                    rel.put("versionNo", 1);
                    rel.put("deployMode", "DYNAMIC_SDUI");
                    rel.put("releaseNote", "초안");
                    rel.put("designTokensJson", "{\"primary\":\"#7c2d12\"}");
                    rel.put("layoutSchemaJson", savedLayoutCaptor.getValue());
                    rel.put("webideFilesJson", "[]");
                    return List.of(rel);
                });

        Map<String, Object> runtime = kkumzService.scaffoldSite("idea-hanwoo-01", false);
        String savedLayout = savedLayoutCaptor.getValue();

        assertFalse(savedLayout.contains("minbak-room-ondol.jpg"), "정육 쇼핑몰에 민박 온돌방 이미지가 주입되어서는 안 됩니다.");
        assertFalse(savedLayout.contains("prod-geisha-beans.jpg"), "정육 쇼핑몰에 무관한 커피 원두 이미지가 강제 폴백되어서는 안 됩니다.");
        assertTrue(savedLayout.contains("\"aiProvisionStatus\":\"DEGRADED\""), "AI 미응답 시 DEGRADED 상태가 투명하게 기록되어야 합니다.");
        assertTrue(savedLayout.contains("\"customBadge\":\"공식 온라인 스토어\""), "상단 배지가 카테고리 문자열과 중복되지 않아야 합니다.");
        assertNotNull(runtime.get("products"));
    }

    @Test
    @DisplayName("24. [AI 콘텐츠 전체 필드 반영 & DB 키워드 미디어 매칭] SITE_CONTENT_PROVISION 성공 시 모든 AI 필드 반영 및 숙박 키워드 미디어 매칭 검증")
    @SuppressWarnings("unchecked")
    void testScaffoldAppliesFullAiContentAndMatchesDbKeywordsCuratedMedia() {
        com.empasy.sync.kkumz.domain.KkumzAiGatewayService mockAiGateway =
                Mockito.mock(com.empasy.sync.kkumz.domain.KkumzAiGatewayService.class);
        org.springframework.beans.factory.ObjectProvider<com.empasy.sync.kkumz.domain.KkumzAiGatewayService> aiProvider =
                Mockito.mock(org.springframework.beans.factory.ObjectProvider.class);
        when(aiProvider.getIfAvailable()).thenReturn(mockAiGateway);
        when(mockAiGateway.executeStagePrompt(eq("SITE_CONTENT_PROVISION"), anyMap(), any(), anyInt()))
                .thenReturn("""
                        {
                          "heroTitle": "산골 계곡의 고요한 쉼표",
                          "heroSubtitle": "맑은 시냇물 소리와 따뜻한 온돌이 반겨주는 프라이빗 스테이",
                          "customBadge": "공주 프라이빗 힐링 스테이",
                          "conciergeGreeting": "안녕하세요, 계곡 스테이 예약 문의를 도와드립니다.",
                          "themeArchetype": "SCENIC_HOSPITALITY",
                          "heroStyle": "FULL_SCENIC",
                          "products": [
                            {"name": "시냇가 독채 온돌방", "subTitle": "기준 4인 프라이빗 마당 포함", "price": 180000, "promotionPrice": 160000, "unit": "박", "stock": 3, "productCategoryName": "독채 객실", "badge": "SIGNATURE"}
                          ],
                          "articles": [
                            {"title": "사계절 계곡 산책 코스", "categoryName": "주변 안내", "summary": "민박 바로 앞 맑은 물길 산책로를 소개합니다."}
                          ]
                        }
                        """);

        KkumzService aiEnabledService = new KkumzService(jdbcTemplate, new ObjectMapper(), aiProvider, null, null, null);
        aiEnabledService.setSyncServiceApiClient(syncServiceApiClient);
        Map<String, Object> stayIdea = new LinkedHashMap<>();
        stayIdea.put("id", "idea-stay-02");
        stayIdea.put("authorUsername", "admin");
        stayIdea.put("authorDisplayName", "최고관리자");
        stayIdea.put("title", "맑은물 계곡 민박");
        stayIdea.put("promptText", "충남 공주 계곡 옆 프라이빗 민박 예약 사이트");
        stayIdea.put("siteType", "HYBRID");
        stayIdea.put("category", "숙박 · 민박 · 스테이");
        stayIdea.put("selectedBrandName", "맑은물스테이");
        stayIdea.put("selectedSiteSlug", "malgeunmul-stay");
        stayIdea.put("selectedLogoSvg", "<svg viewBox='0 0 100 30'><text>맑은물스테이</text></svg>");
        stayIdea.put("designTokensJson", "{\"primary\":\"#14532d\"}");
        stayIdea.put("enabledFeaturesJson", "[\"SHOP_PRODUCT_CATALOG\",\"CMS_BRAND_MAGAZINE\"]");

        List<Map<String, Object>> curatedMediaRows = List.of(
                Map.of(
                        "itemValue", "HOSPITALITY_STAY",
                        "itemText", "숙박·스테이·공간대여",
                        "mediaJson", "{\"hero\":\"/images/studio/banner-minbak-creek.jpg\",\"items\":[\"/images/studio/minbak-room-ondol.jpg\"],\"keywords\":[\"ACCOMMODATION\",\"숙박\",\"민박\",\"스테이\"]}"
                )
        );

        Map<String, Object> siteRow = new LinkedHashMap<>();
        siteRow.put("id", "site-stay-02");
        siteRow.put("ideaId", "idea-stay-02");
        siteRow.put("siteSlug", "malgeunmul-stay");
        siteRow.put("siteName", "맑은물스테이");
        siteRow.put("siteType", "HYBRID");
        siteRow.put("category", "숙박 · 민박 · 스테이");
        siteRow.put("deployMode", "DYNAMIC_SDUI");
        siteRow.put("activeVersion", 1);
        siteRow.put("status", "DRAFT");
        siteRow.put("visibility", "PRIVATE");
        siteRow.put("ownerUsername", "admin");

        org.mockito.ArgumentCaptor<String> savedLayoutCaptor = org.mockito.ArgumentCaptor.forClass(String.class);

        when(jdbcTemplate.queryForList(
                argThat(sql -> sql != null && sql.contains("FROM kkumz_idea") && !sql.contains("FROM kkumz_idea_")),
                eq("idea-stay-02")))
                .thenReturn(List.of(stayIdea));
        when(jdbcTemplate.queryForList(contains("kkumz_curated_media")))
                .thenReturn(curatedMediaRows);
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE idea_id = ?"), eq("idea-stay-02"), eq("malgeunmul-stay")))
                .thenReturn(List.of());
        when(jdbcTemplate.update(contains("INSERT INTO kkumz_site_release"),
                anyString(), anyString(), eq(1), anyString(), anyString(), anyString(), savedLayoutCaptor.capture(), anyString(), anyString(), anyString(), any()))
                .thenReturn(1);
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("malgeunmul-stay"), eq("malgeunmul-stay")))
                .thenReturn(List.of(siteRow));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_release"), eq("site-stay-02"), eq(1)))
                .thenAnswer(inv -> {
                    Map<String, Object> rel = new LinkedHashMap<>();
                    rel.put("id", "rel-stay-v1");
                    rel.put("versionNo", 1);
                    rel.put("deployMode", "DYNAMIC_SDUI");
                    rel.put("releaseNote", "초안");
                    rel.put("designTokensJson", "{\"primary\":\"#14532d\"}");
                    rel.put("layoutSchemaJson", savedLayoutCaptor.getValue());
                    rel.put("webideFilesJson", "[]");
                    return List.of(rel);
                });

        aiEnabledService.scaffoldSite("idea-stay-02", false);
        String savedLayout = savedLayoutCaptor.getValue();

        assertTrue(savedLayout.contains("\"aiProvisionStatus\":\"SUCCESS\""), "AI 생성 성공 시 SUCCESS 상태가 기록되어야 합니다.");
        assertTrue(savedLayout.contains("산골 계곡의 고요한 쉼표"), "AI 생성 heroTitle이 반영되어야 합니다.");
        assertTrue(savedLayout.contains("공주 프라이빗 힐링 스테이"), "AI 생성 customBadge가 반영되어야 합니다.");
        assertTrue(savedLayout.contains("계곡 스테이 예약 문의를 도와드립니다"), "AI 생성 conciergeGreeting이 반영되어야 합니다.");
        assertTrue(savedLayout.contains("minbak-room-ondol.jpg"), "DB 키워드가 일치하는 숙박 업종에는 숙박 큐레이션 이미지가 매칭되어야 합니다: " + savedLayout);
    }
}
