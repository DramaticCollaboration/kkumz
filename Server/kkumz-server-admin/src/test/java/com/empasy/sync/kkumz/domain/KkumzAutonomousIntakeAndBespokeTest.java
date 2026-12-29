package com.empasy.sync.kkumz.domain;

import io.agentscope.core.tool.Toolkit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Kkumz AI 자율 Intake 오케스트레이터, SSRF 방어, Bespoke 코드 빌더 및 HTML 임포트 단위 테스트")
class KkumzAutonomousIntakeAndBespokeTest {

    @TempDir
    Path tempDir;

    private JdbcTemplate jdbcTemplate;
    private KkumzAiGatewayService aiGateway;
    private KkumzService kkumzService;

    @BeforeEach
    void setUp() {
        jdbcTemplate = Mockito.mock(JdbcTemplate.class);
        aiGateway = Mockito.mock(KkumzAiGatewayService.class);
        kkumzService = new KkumzService(jdbcTemplate, new ObjectMapper(), null, null, null, null);
        ReflectionTestUtils.setField(kkumzService, "aiGatewayService", aiGateway);
        ReflectionTestUtils.setField(kkumzService, "storageUploadDir", tempDir.toString());
        ReflectionTestUtils.setField(kkumzService, "storagePublicPrefix", "/api/v1/kkumz/assets/files");
        when(aiGateway.resolveStageTimeout(Mockito.anyLong())).thenReturn(Duration.ofSeconds(120));
    }

    @Test
    @DisplayName("1. [SSRF 방어] 내부망·루프백·클라우드 메타데이터·비허용 스킴 URL 접근을 차단한다")
    void referenceUrlFetcherBlocksPrivateAndMetadataAddresses() {
        KkumzReferenceUrlFetcher fetcher = new KkumzReferenceUrlFetcher();

        Map<String, Object> loopback = fetcher.fetchRawSignals("http://127.0.0.1:8080/admin");
        assertThat(loopback.get("status")).isEqualTo("SSRF_DENIED");

        Map<String, Object> metadata = fetcher.fetchRawSignals("http://169.254.169.254/latest/meta-data/");
        assertThat(metadata.get("status")).isEqualTo("SSRF_DENIED");

        Map<String, Object> privateNet = fetcher.fetchRawSignals("http://10.0.0.5/internal");
        assertThat(privateNet.get("status")).isEqualTo("SSRF_DENIED");

        Map<String, Object> localhost = fetcher.fetchRawSignals("http://localhost:9580");
        assertThat(localhost.get("status")).isEqualTo("INVALID_URL");

        Map<String, Object> fileScheme = fetcher.fetchRawSignals("file:///etc/passwd");
        assertThat(fileScheme.get("status")).isEqualTo("INVALID_URL");
    }

    @Test
    @DisplayName("2. [자율 Intake 에이전트] AgentScope Toolkit 7종을 등록하고 GENERATE_ORIGINAL 시 타사 명시 브랜드명을 비운다")
    void intakeAgentRegistersAtomicToolsAndValidatesPlan() {
        String aiPlanJson = """
                {
                  "action": "PROCEED",
                  "inputCategory": "REFERENCE_URL_BENCHMARK",
                  "projectTitle": "하이엔드 미니멀 라이프스타일 스토어",
                  "renderTrack": "BESPOKE_CODE_RUNTIME",
                  "brandPolicy": "GENERATE_ORIGINAL",
                  "explicitBrandName": "should-be-cleared",
                  "siteType": "COMMERCE",
                  "category": "컨템포러리 라이프스타일",
                  "recommendedFeatures": ["SHOP_PRODUCT_GRID", "NON_EXISTENT_CODE"],
                  "featureReasons": {"SHOP_PRODUCT_GRID": "대표 컬렉션 진열"},
                  "tags": ["미니멀", "에디토리얼"],
                  "negativeConstraints": ["팝업 광고 제외"]
                }
                """;
        when(aiGateway.executeAutonomousAgentWithTools(
                eq("INTAKE_ORCHESTRATOR"),
                eq("idea-ref-01"),
                anyMap(),
                any(Toolkit.class),
                any(Duration.class),
                anyInt(),
                anyInt()
        )).thenReturn(aiPlanJson);

        List<Map<String, Object>> catalog = List.of(
                Map.of("featureCode", "SHOP_PRODUCT_GRID", "engineCode", "SYNC_SHOP", "categoryName", "판매", "title", "상품 그리드")
        );

        KkumzIntakeAgentSupport intake = new KkumzIntakeAgentSupport(kkumzService);
        Map<String, Object> plan = intake.executeAutonomousIntake(
                "idea-ref-01",
                "https://marquise.kr/ 같은 쇼핑몰 만들고 싶어",
                Map.of(),
                List.of(),
                catalog
        );

        ArgumentCaptor<Toolkit> toolkitCaptor = ArgumentCaptor.forClass(Toolkit.class);
        verify(aiGateway).executeAutonomousAgentWithTools(
                eq("INTAKE_ORCHESTRATOR"),
                eq("idea-ref-01"),
                anyMap(),
                toolkitCaptor.capture(),
                any(Duration.class),
                anyInt(),
                anyInt()
        );
        assertThat(toolkitCaptor.getValue().getToolNames()).contains(
                "inspect_reference_url",
                "inspect_uploaded_assets",
                "inspect_image_vision",
                "inspect_html_archive",
                "query_feature_catalog",
                "check_brand_slugs",
                "generate_domain_image"
        );
        assertThat(plan.get("renderTrack")).isEqualTo("BESPOKE_CODE_RUNTIME");
        assertThat(plan.get("brandPolicy")).isEqualTo("GENERATE_ORIGINAL");
        assertThat(plan.get("explicitBrandName")).isNull();
        assertThat(plan.get("recommendedFeatures")).isEqualTo(List.of("SHOP_PRODUCT_GRID"));
        assertThat(plan.get("negativeConstraints")).isEqualTo(List.of("팝업 광고 제외"));
    }

    @Test
    @DisplayName("3. [Fail-Fast] Intake 에이전트가 유효하지 않은 비-JSON 응답을 반환하면 즉시 예외를 발생시킨다")
    void intakeAgentFailsFastOnMalformedResponse() {
        when(aiGateway.executeAutonomousAgentWithTools(
                eq("INTAKE_ORCHESTRATOR"),
                anyString(),
                anyMap(),
                any(Toolkit.class),
                any(Duration.class),
                anyInt(),
                anyInt()
        )).thenReturn("invalid-non-json-response");

        KkumzIntakeAgentSupport intake = new KkumzIntakeAgentSupport(kkumzService);
        assertThatThrownBy(() -> intake.executeAutonomousIntake("idea-bad", "테스트 요청", Map.of(), List.of(), List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("유효한 JSON 실행 계획");
    }

    @Test
    @DisplayName("4. [브랜드 오염 차단 및 디자인 토큰 계승] URL 원문은 브랜드명으로 채택되지 않으며 AI 추출 팔레트가 우선 적용된다")
    void brandKitPreventsRawUrlBrandAndAppliesAiDesignSpecPalette() {
        KkumzBrandKitSupport brandKit = new KkumzBrandKitSupport(kkumzService);
        Map<String, Object> idea = new LinkedHashMap<>();
        idea.put("title", "https://marquise.kr/ 같은 쇼핑몰 만들고 싶어");
        idea.put("aiIntentAnalysis", Map.of(
                "projectTitle", "미니멀 라이프스타일 편집샵",
                "designSystemSpec", Map.of(
                        "colorPalette", Map.of(
                                "primary", "#1A1A1A",
                                "secondary", "#8C857B",
                                "accent", "#C5A880",
                                "surface", "#F9F8F6"
                        )
                )
        ));

        String resolvedName = brandKit.resolveScaffoldBrandName(idea);
        assertThat(resolvedName).isEqualTo("미니멀 라이프스타일 편집샵");
        assertThat(resolvedName).doesNotContain("https://");

        Map<String, Object> tokens = brandKit.resolveOrProvisionDesignTokens(idea, resolvedName, "minimal-edit", "리빙", Map.of());
        assertThat(tokens.get("primary")).isEqualTo("#1A1A1A");
        assertThat(tokens.get("surface")).isEqualTo("#F9F8F6");
    }

    @Test
    @DisplayName("5. [HTML/ZIP 원본 보존 및 Zip-Slip 방어] HTML_TEMPLATE 자산은 태그를 보존하고 상위 경로 탈출 엔트리를 차단한다")
    void htmlArchiveToolPreservesMarkupAndBlocksZipSlip() throws Exception {
        assertThat(KkumzJsonAndTextUtils.classifyAssetTypeByMediaFormat("AUTO", "html", "text/html")).isEqualTo("HTML_TEMPLATE");
        assertThat(KkumzJsonAndTextUtils.classifyAssetTypeByMediaFormat("AUTO", "zip", "application/zip")).isEqualTo("HTML_TEMPLATE");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("index.html"));
            zos.write("<html><head><style>.hero{height:100vh;}</style></head><body><form id=\"contact\"></form></body></html>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("../evil.html"));
            zos.write("<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        String storedZip = "idea-html-ast-01.zip";
        Files.write(tempDir.resolve(storedZip), baos.toByteArray());

        when(jdbcTemplate.queryForList(anyString(), eq("ast-01"), eq("idea-html"))).thenReturn(List.of(
                Map.of("id", "ast-01", "originalName", "custom-site.zip", "storedName", storedZip, "mimeType", "application/zip")
        ));

        KkumzAgentTools tools = new KkumzAgentTools(kkumzService, new KkumzReferenceUrlFetcher(), "idea-html", "업로드한 HTML 적용");
        String archiveJson = tools.inspectHtmlArchive("ast-01");
        assertThat(archiveJson).contains("index.html");
        assertThat(archiveJson).contains(".hero{height:100vh;}");
        assertThat(archiveJson).contains("<form id=\\\"contact\\\">");
        assertThat(archiveJson).doesNotContain("evil.html");
    }

    @Test
    @DisplayName("6. [Bespoke 코드 검증 및 HTML 임포트] 금지된 호스트 쿠키 접근을 차단하고 HTML_TEMPLATE 자산을 어댑터로 위임한다")
    void bespokeSiteValidatesSecurityAndAdaptsUploadedHtml() throws Exception {
        KkumzBespokeSiteSupport bespoke = new KkumzBespokeSiteSupport(kkumzService);

        List<String> unsafeErrors = bespoke.validateBespokeFiles(List.of(
                Map.of("path", "index.html", "language", "html", "content", "<html><body><script>console.log(document.cookie)</script></body></html>")
        ));
        assertThat(unsafeErrors).anyMatch(msg -> msg.contains("document.cookie"));

        String storedHtml = "idea-up-ast-html.html";
        Files.writeString(tempDir.resolve(storedHtml), "<!DOCTYPE html><html><body><header>ATELIER</header><form></form></body></html>", StandardCharsets.UTF_8);

        when(aiGateway.executeStagePrompt(eq("HTML_IMPORT_ADAPTER"), anyMap(), any(Duration.class), anyInt()))
                .thenReturn("""
                        [
                          {"path":"index.html","language":"html","content":"<!DOCTYPE html><html><head><link rel=\\"stylesheet\\" href=\\"styles.css\\"></head><body><header>ATELIER</header><form id=\\"inquiry\\"></form><script src=\\"app.js\\" defer></script></body></html>"},
                          {"path":"styles.css","language":"css","content":"body{background:#F9F8F6;color:#1A1A1A;}"},
                          {"path":"app.js","language":"javascript","content":"document.getElementById('inquiry')?.addEventListener('submit', e => { e.preventDefault(); window.KkumzRuntime.submitForm({applicantName:'홍길동',phone:'010-0000-0000'}); });"}
                        ]
                        """);

        List<Map<String, Object>> resultFiles = bespoke.buildOrAdaptBespokeFiles(
                Map.of("id", "idea-up", "promptText", "업로드 HTML 그대로 적용"),
                "ATELIER",
                "미니멀 공간 스튜디오",
                "건축 · 인테리어",
                "CMS_SITE",
                "",
                Map.of("primary", "#1A1A1A"),
                Map.of(),
                List.of(Map.of("assetType", "HTML_TEMPLATE", "originalName", "index.html", "storedName", storedHtml, "fileUrl", "/api/v1/kkumz/assets/files/" + storedHtml)),
                "admin"
        );

        assertThat(resultFiles).hasSize(3);
        assertThat(resultFiles.get(0).get("path")).isEqualTo("index.html");
        assertThat(String.valueOf(resultFiles.get(2).get("content"))).contains("window.KkumzRuntime.submitForm");
    }

    @Test
    @DisplayName("7. [Bespoke 코드 빌더 & BUILD_FIX 자가 복구] 호스트 쿠키 접근이 포함된 초안을 BUILD_FIX로 자동 복구한다")
    void bespokeCodeBuilderTriggersSelfHealingWhenValidationFails() {
        KkumzBespokeSiteSupport bespoke = new KkumzBespokeSiteSupport(kkumzService);

        when(aiGateway.executeStagePrompt(
                eq("BESPOKE_CODE_BUILDER"),
                anyMap(),
                any(Duration.class),
                anyInt()
        )).thenReturn("""
                [
                  {"path":"index.html","language":"html","content":"<!DOCTYPE html><html><body><script>console.log(document.cookie)</script></body></html>"}
                ]
                """);
        when(aiGateway.executeStagePrompt(eq("BUILD_FIX"), anyMap(), any(Duration.class), anyInt()))
                .thenReturn("""
                        [
                          {"path":"index.html","language":"html","content":"<!DOCTYPE html><html><head><link rel=\\"stylesheet\\" href=\\"styles.css\\"></head><body><main class=\\"hero\\"><h1>ATELIER LUMI</h1></main></body></html>"},
                          {"path":"styles.css","language":"css","content":"body{background:#F9F8F6;color:#1A1A1A;}"}
                        ]
                        """);

        List<Map<String, Object>> repaired = bespoke.buildOrAdaptBespokeFiles(
                Map.of(
                        "id", "idea-lux",
                        "promptText", "아이보리 배경과 세리프 타이포그래피 기반 하이엔드 포트폴리오",
                        "aiIntentAnalysis", Map.of("renderTrack", "BESPOKE_CODE_RUNTIME")
                ),
                "ATELIER LUMI",
                "절제된 여백의 공간 스튜디오",
                "건축 · 인테리어",
                "CMS_SITE",
                "<svg/>",
                Map.of("primary", "#1A1A1A", "surface", "#F9F8F6"),
                Map.of(),
                List.of(),
                "admin"
        );

        assertThat(repaired).hasSize(2);
        assertThat(String.valueOf(repaired.get(0).get("content"))).doesNotContain("document.cookie");
        verify(aiGateway).executeStagePrompt(eq("BUILD_FIX"), anyMap(), any(Duration.class), anyInt());
    }

    @Test
    @DisplayName("8. [Bespoke 대화형 코드 편집] BESPOKE_CHAT_REFINE 호출로 HTML/CSS 소스를 패치하고 검증한다")
    void bespokeChatRefineUpdatesFilesAndReturnsSummary() {
        KkumzBespokeSiteSupport bespoke = new KkumzBespokeSiteSupport(kkumzService);

        when(aiGateway.executeStagePrompt(eq("BESPOKE_CHAT_REFINE"), anyMap(), any(Duration.class), anyInt()))
                .thenReturn("""
                        {
                          "summary": "히어로 섹션 여백과 샴페인 골드 액센트 컬러를 반영했습니다.",
                          "designTokens": {"accent": "#C5A880"},
                          "files": [
                            {"path":"index.html","language":"html","content":"<!DOCTYPE html><html><body><header>LUMI</header><section class=\\"hero\\"></section></body></html>"},
                            {"path":"styles.css","language":"css","content":".hero{min-height:100vh;border-color:#C5A880;}"}
                          ]
                        }
                        """);

        Map<String, Object> refined = bespoke.refineBespokeSiteFiles(
                Map.of("ideaId", "idea-lux", "siteName", "LUMI", "category", "건축"),
                List.of(Map.of("path", "index.html", "language", "html", "content", "<html><body>OLD</body></html>")),
                "히어로 섹션에 샴페인 골드 포인트 적용해줘",
                List.of()
        );

        assertThat(refined.get("summary")).isEqualTo("히어로 섹션 여백과 샴페인 골드 액센트 컬러를 반영했습니다.");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> files = (List<Map<String, Object>>) refined.get("files");
        assertThat(files).hasSize(2);
        assertThat(String.valueOf(files.get(1).get("content"))).contains("#C5A880");
    }

    @Test
    @DisplayName("9. [AgentScope 원자적 도구] Vision 시안 분석, 업로드 자산 조회, 카탈로그 조회 및 슬러그 중복 검사 도구를 검증한다")
    void agentToolsExposeVisionCatalogAndSlugInspection() throws Exception {
        String storedMockup = "idea-vis-mockup.png";
        Files.write(tempDir.resolve(storedMockup), new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A});

        when(jdbcTemplate.queryForList(anyString(), eq("ast-vis-01"), eq("idea-vis"))).thenReturn(List.of(
                Map.of("id", "ast-vis-01", "ideaId", "idea-vis", "originalName", "home-mockup.png",
                        "storedName", storedMockup, "mimeType", "image/png", "caption", "메인 디자인 시안", "assetType", "DESIGN_MOCKUP")
        ));
        when(aiGateway.executeStagePromptWithImages(
                eq("VISION_DESIGN_ANALYZER"),
                anyMap(),
                Mockito.anyList(),
                any(Duration.class),
                anyInt()
        )).thenReturn("""
                {
                  "imageRole": "DESIGN_MOCKUP",
                  "designSystemSpec": {
                    "colorPalette": {"surface": "#F9F8F6", "primary": "#1A1A1A"}
                  }
                }
                """);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq("lumi-studio"), eq("idea-vis"))).thenReturn(0);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq("taken-slug"), eq("idea-vis"))).thenReturn(1);

        KkumzAgentTools tools = new KkumzAgentTools(kkumzService, new KkumzReferenceUrlFetcher(), "idea-vis", "시안대로 사이트 제작");
        String visionResult = tools.inspectImageVision("ast-vis-01");
        assertThat(visionResult).contains("DESIGN_MOCKUP");
        assertThat(visionResult).contains("#F9F8F6");

        String slugResult = tools.checkBrandSlugs("lumi-studio, taken-slug");
        assertThat(slugResult).contains("\"lumi-studio\":true");
        assertThat(slugResult).contains("\"taken-slug\":false");
    }

    @Test
    @DisplayName("10. [보안·Fail-Fast 강화] 타 아이디어 IDOR 차단, action 누락 Fail-Fast, bare 도메인 브랜드 차단 및 확장 호스트 탈출 검증")
    void enforcesCrossIdeaIdorMissingActionFailFastBareDomainAndHostEscape() {
        KkumzAgentTools tools = new KkumzAgentTools(kkumzService, new KkumzReferenceUrlFetcher(), "idea-owner-1", "테스트");
        String denied = tools.inspectUploadedAssets("idea-victim-999");
        assertThat(denied).contains("ACCESS_DENIED");

        when(aiGateway.executeAutonomousAgentWithTools(
                eq("INTAKE_ORCHESTRATOR"),
                anyString(),
                anyMap(),
                any(Toolkit.class),
                any(Duration.class),
                anyInt(),
                anyInt()
        )).thenReturn("{\"error\":\"upstream_timeout\"}");
        KkumzIntakeAgentSupport intake = new KkumzIntakeAgentSupport(kkumzService);
        assertThatThrownBy(() -> intake.executeAutonomousIntake("idea-owner-1", "테스트 요청", Map.of(), List.of(), List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("action");

        KkumzBrandKitSupport brandKit = new KkumzBrandKitSupport(kkumzService);
        Map<String, Object> bareDomainIdea = new LinkedHashMap<>();
        bareDomainIdea.put("title", "marquise.kr/ 같은 사이트");
        assertThat(brandKit.resolveScaffoldBrandName(bareDomainIdea)).isEqualTo("신규 브랜드");

        KkumzBespokeSiteSupport bespoke = new KkumzBespokeSiteSupport(kkumzService);
        List<String> hostEscapeErrors = bespoke.validateBespokeFiles(List.of(
                Map.of("path", "index.html", "language", "html", "content", "<html><body><script>eval('1');parent.location='https://evil.test'</script></body></html>")
        ));
        assertThat(hostEscapeErrors).anyMatch(msg -> msg.contains("eval("));
        assertThat(hostEscapeErrors).anyMatch(msg -> msg.contains("parent.location"));
    }

    @Test
    @DisplayName("11. [일반 아이디어 SDUI 정규화] HTML·시안·상세명세 없는 일반 창업 아이디어는 DYNAMIC_SDUI로 자동 정규화된다")
    void intakeNormalizesPlainStartupIdeaFromBespokeToDynamicSdui() {
        String aiPlanJson = """
                {
                  "action": "PROCEED",
                  "inputCategory": "NEW_BRAND_IDEA",
                  "projectTitle": "커스텀 키보드 & 데스크 기어",
                  "renderTrack": "BESPOKE_CODE_RUNTIME",
                  "brandPolicy": "GENERATE_ORIGINAL",
                  "siteType": "COMMERCE",
                  "category": "테크 & 데스크기어",
                  "designSystemSpec": {"sourceType": "PROMPT_SPEC"},
                  "recommendedFeatures": ["SHOP_PRODUCT_GRID"]
                }
                """;
        when(aiGateway.executeAutonomousAgentWithTools(
                eq("INTAKE_ORCHESTRATOR"),
                eq("idea-plain-01"),
                anyMap(),
                any(Toolkit.class),
                any(Duration.class),
                anyInt(),
                anyInt()
        )).thenReturn(aiPlanJson);

        KkumzIntakeAgentSupport intake = new KkumzIntakeAgentSupport(kkumzService);
        Map<String, Object> plan = intake.executeAutonomousIntake(
                "idea-plain-01",
                "알루미늄 충전 스테이션과 월넛 데스크 쉘프를 판매하는 테크 브랜드 스토어를 만들고 싶습니다.",
                Map.of(),
                List.of(),
                List.of(Map.of("featureCode", "SHOP_PRODUCT_GRID", "engineCode", "SYNC_SHOP", "title", "상품 그리드"))
        );

        assertThat(plan.get("renderTrack")).isEqualTo("DYNAMIC_SDUI");
    }

    @Test
    @DisplayName("12. [게이트웨이 마스킹 잔여물 정제] Bespoke 번들 생성 시 [REDACTED_SCRIPT] 토큰을 자동 제거한다")
    void bespokeSiteStripsGatewayRedactedScriptArtifacts() {
        KkumzBespokeSiteSupport bespoke = new KkumzBespokeSiteSupport(kkumzService);
        when(aiGateway.executeStagePrompt(
                eq("BESPOKE_CODE_BUILDER"),
                anyMap(),
                any(Duration.class),
                anyInt()
        )).thenReturn("""
                [
                  {"path":"index.html","language":"html","content":"<!DOCTYPE html><html><head><link rel=\\"stylesheet\\" href=\\"styles.css\\"></head><body>[REDACTED_SCRIPT]<main><h1>ALUWOLNUT</h1></main>[redacted_script]</body></html>"},
                  {"path":"styles.css","language":"css","content":"body{background:#0F1114;color:#F8FAFC;}"},
                  {"path":"app.js","language":"javascript","content":"const $ = (s) => document.querySelector(s); const $$ = (s) => [...document.querySelectorAll(s)];"}
                ]
                """);

        List<Map<String, Object>> files = bespoke.buildOrAdaptBespokeFiles(
                Map.of("id", "idea-redact-01", "promptText", "다크 알루미늄 데스크 기어", "aiIntentAnalysis", Map.of("renderTrack", "BESPOKE_CODE_RUNTIME")),
                "알루월넛",
                "데스크 셋업",
                "디지털 테크",
                "COMMERCE",
                "<svg/>",
                Map.of("primary", "#0F1114"),
                Map.of(),
                List.of(),
                "admin"
        );

        assertThat(files).hasSize(3);
        assertThat(String.valueOf(files.get(0).get("content"))).doesNotContainIgnoringCase("REDACTED_SCRIPT");
        assertThat(String.valueOf(files.get(2).get("content"))).contains("const $$ =");
    }
}
