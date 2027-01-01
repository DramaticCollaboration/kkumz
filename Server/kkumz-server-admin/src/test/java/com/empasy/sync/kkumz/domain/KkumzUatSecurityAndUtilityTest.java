package com.empasy.sync.kkumz.domain;

import com.empasy.sync.kkumz.common.GlobalExceptionHandler;
import com.empasy.sync.kkumz.common.LlmGatewayException;
import com.empasy.sync.kkumz.common.Result;
import com.empasy.sync.kkumz.domain.KkumzDTO.PollVoteRequest;
import com.empasy.sync.kkumz.domain.KkumzDTO.UpdateMemberStatusRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Kkumz UAT 보안·무결성 및 AI 컨시어지 실전 개선 단위 테스트")
class KkumzUatSecurityAndUtilityTest {

    @Test
    @DisplayName("실행 파일(.exe, .sh, .php) 업로드는 확장자 화이트리스트에서 즉시 차단된다")
    void uploadExtensionRejectsExecutablesAndAllowsStandardAssets() {
        assertThrows(IllegalArgumentException.class,
                () -> KkumzAssetSupport.validateUploadExtension("payload.exe", "exe"));
        assertThrows(IllegalArgumentException.class,
                () -> KkumzAssetSupport.validateUploadExtension("deploy.sh", "sh"));
        assertThrows(IllegalArgumentException.class,
                () -> KkumzAssetSupport.validateUploadExtension("shell.php", "php"));
        assertThrows(IllegalArgumentException.class,
                () -> KkumzAssetSupport.validateUploadExtension("noext", ""));

        KkumzAssetSupport.validateUploadExtension("hero.jpg", "jpg");
        KkumzAssetSupport.validateUploadExtension("logo.svg", "svg");
        KkumzAssetSupport.validateUploadExtension("site.zip", "zip");
    }

    @Test
    @DisplayName("ZIP 업로드 시 경로 탐색(Zip-Slip) 및 실행 파일 포함 아카이브는 즉시 거부된다")
    void zipUploadValidatorRejectsZipSlipAndExecutableEntries() throws Exception {
        byte[] zipSlipBytes = buildZipBytes(Map.of("../../evil.txt", "pwned"));
        IllegalArgumentException slipEx = assertThrows(IllegalArgumentException.class,
                () -> KkumzAssetSupport.validateUploadedZipArchive(zipSlipBytes, "slip.zip"));
        assertTrue(slipEx.getMessage().contains("Zip-Slip"));

        byte[] exeZipBytes = buildZipBytes(Map.of("index.html", "<h1>ok</h1>", "bin/run.sh", "#!/bin/sh"));
        IllegalArgumentException exeEx = assertThrows(IllegalArgumentException.class,
                () -> KkumzAssetSupport.validateUploadedZipArchive(exeZipBytes, "bad.zip"));
        assertTrue(exeEx.getMessage().contains("실행 가능"));

        byte[] safeZipBytes = buildZipBytes(Map.of("index.html", "<h1>ok</h1>", "styles.css", "body{}"));
        KkumzAssetSupport.validateUploadedZipArchive(safeZipBytes, "safe.zip");
    }

    @Test
    @DisplayName("SVG 업로드 바이트는 저장 전 script 태그와 이벤트 핸들러가 완전히 제거된다")
    void uploadedSvgBytesAreSanitizedBeforeStorage() {
        String malicious = "<svg xmlns=\"http://www.w3.org/2000/svg\" onload=\"alert(1)\">"
                + "<script>alert('xss')</script><circle cx=\"10\" cy=\"10\" r=\"5\" onclick=\"evil()\"/></svg>";
        byte[] cleaned = KkumzAssetSupport.sanitizeUploadedSvgBytes(malicious.getBytes(StandardCharsets.UTF_8));
        String out = new String(cleaned, StandardCharsets.UTF_8);

        assertFalse(out.toLowerCase().contains("<script"));
        assertFalse(out.toLowerCase().contains("onload="));
        assertFalse(out.toLowerCase().contains("onclick="));
        assertTrue(out.contains("<circle"));
    }

    @Test
    @DisplayName("AI 컨시어지 컨텍스트 빌더는 실시간 상품·가격·FAQ·일정·위치 정보를 프롬프트에 포함한다")
    void conciergeContextIncludesLiveProductsFaqAndTimetable() {
        Map<String, Object> runtime = new LinkedHashMap<>();
        runtime.put("products", List.of(
                Map.of(
                        "name", "제주 첫물 세레모니얼 말차 30g",
                        "price", 38000,
                        "promotionPrice", 32000,
                        "stock", 42,
                        "productCategoryName", "말차 파우더",
                        "subTitle", "차광 재배 첫물 찻잎 석구 분쇄"
                )
        ));
        runtime.put("featureBlocks", Map.of(
                "faqItems", List.of(Map.of("q", "보관 방법이 궁금해요", "a", "개봉 후 냉장 밀폐 보관하세요.")),
                "locationGuide", Map.of("address", "제주 서귀포시 안덕면 다원길 12")
        ));

        StringBuilder ctx = new StringBuilder();
        KkumzAssetSupport.appendConciergeRuntimeContext(ctx, runtime);
        String rendered = ctx.toString();

        assertTrue(rendered.contains("제주 첫물 세레모니얼 말차 30g"));
        assertTrue(rendered.contains("32,000원"));
        assertTrue(rendered.contains("38,000원"));
        assertTrue(rendered.contains("보관 방법이 궁금해요"));
        assertTrue(rendered.contains("제주 서귀포시 안덕면"));
    }

    @Test
    @DisplayName("BUILD_FIX 스크립트 태그 치환과 복원은 Vue/HTML <script> 블록을 무손실 왕복 보존한다")
    void buildFixScriptTagMaskAndRestoreRoundTrip() {
        String source = "<template><div>hi</div></template>\n<script setup lang=\"ts\">\nconst a = 1;\n</script>";
        String masked = KkumzSiteBuildAndDeploySupport.maskScriptTagsForBuildFix(source);

        assertFalse(masked.toLowerCase().contains("<script"));
        assertFalse(masked.toLowerCase().contains("</script"));
        assertEquals(source, KkumzSiteBuildAndDeploySupport.restoreScriptTagsFromBuildFix(masked));
    }

    @Test
    @DisplayName("관리형 와일드카드 도메인 자동 검증은 단일 라벨 *.kkumz.io만 허용하고 임의 *.empasy.io는 DNS 조회를 요구한다")
    void managedWildcardDomainCheckIsStrictSingleLabelKkumzIo() {
        assertTrue(KkumzSiteBuildAndDeploySupport.isManagedWildcardDomain("matcha-atelier.kkumz.io"));
        assertFalse(KkumzSiteBuildAndDeploySupport.isManagedWildcardDomain("sub.nested.kkumz.io"));
        assertFalse(KkumzSiteBuildAndDeploySupport.isManagedWildcardDomain("unverified.invalid.empasy.io"));
        assertFalse(KkumzSiteBuildAndDeploySupport.isManagedWildcardDomain("unverified.example.invalid"));
    }

    @Test
    @DisplayName("팀원 상태 변경 시 OWNER 권한 상승 시도는 403 SecurityException으로 차단된다")
    void updateTeamMemberStatusRejectsOwnerPrivilegeEscalation() {
        KkumzService root = mock(KkumzService.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        KkumzAccessAndMetadataSupport accessMeta = mock(KkumzAccessAndMetadataSupport.class);
        when(root.jdbcTemplate()).thenReturn(jdbc);
        when(root.accessMeta()).thenReturn(accessMeta);
        when(jdbc.queryForList(anyString(), eq("tmem-1"))).thenReturn(List.of(Map.of(
                "siteId", "site-1",
                "username", "dev.park",
                "displayName", "박개발",
                "memberRole", "DEVELOPER"
        )));

        KkumzCommunityAndAdminSupport support = new KkumzCommunityAndAdminSupport(root);
        UpdateMemberStatusRequest req = UpdateMemberStatusRequest.builder()
                .status("ACTIVE")
                .memberRole("OWNER")
                .build();

        SecurityException ex = assertThrows(SecurityException.class,
                () -> support.updateTeamMemberStatus("site-1", "tmem-1", req));
        assertTrue(ex.getMessage().startsWith("[403]"));
    }

    @Test
    @DisplayName("동시 투표 경합으로 DuplicateKeyException 발생 시 500 대신 alreadyVoted=true로 멱등 응답한다")
    void voteSitePollHandlesConcurrentDuplicateKeyIdempotently() {
        KkumzService root = mock(KkumzService.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        KkumzAccessAndMetadataSupport accessMeta = mock(KkumzAccessAndMetadataSupport.class);
        when(root.jdbcTemplate()).thenReturn(jdbc);
        when(root.accessMeta()).thenReturn(accessMeta);
        when(accessMeta.findSiteByIdOrSlug("seoul-run-club")).thenReturn(Map.of(
                "id", "site-kkumz-003",
                "siteSlug", "seoul-run-club"
        ));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(), any(), any())).thenReturn(0);
        when(jdbc.update(anyString(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate poll vote"));
        when(jdbc.queryForList(anyString(), eq("site-kkumz-003")))
                .thenReturn(List.of(Map.of("pollKey", "default", "optionIndex", 0, "voteCount", 1L)));

        KkumzStorefrontRuntimeSupport support = new KkumzStorefrontRuntimeSupport(root);
        PollVoteRequest req = PollVoteRequest.builder()
                .pollKey("default")
                .optionIndex(0)
                .voterFingerprint("fp-concurrent-1")
                .build();

        Map<String, Object> result = support.voteSitePoll("seoul-run-club", req);
        assertEquals(Boolean.TRUE, result.get("alreadyVoted"));
        assertEquals("seoul-run-club", result.get("siteSlug"));
    }

    @Test
    @DisplayName("LLM 게이트웨이 HTTP 400 가드레일 차단은 502가 아닌 HTTP 400으로 매핑된다")
    void globalExceptionHandlerMapsLlmGuardrail400ToBadRequest() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        LlmGatewayException ex = new LlmGatewayException(400, "LLM 게이트웨이 호출 실패 (HTTP 400): guardrail blocked");

        ResponseEntity<Result<Void>> res = handler.handleLlmGatewayException(ex);
        assertEquals(400, res.getStatusCode().value());
        assertNotNull(res.getBody());
        assertEquals(400, res.getBody().getCode());
    }

    @Test
    @DisplayName("AgentScope 모델이 SyncLLM HTTP 400 가드레일 예외를 던지면 LlmGatewayException(400)으로 변환된다")
    @SuppressWarnings("unchecked")
    void aiGatewayMapsAgentScopeHttp400ToTypedLlmGatewayException() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        org.springframework.beans.factory.ObjectProvider<io.agentscope.core.model.Model> provider =
                mock(org.springframework.beans.factory.ObjectProvider.class);
        io.agentscope.core.model.Model model = mock(io.agentscope.core.model.Model.class);
        when(provider.getIfAvailable()).thenReturn(model);
        when(model.stream(any(), any(), any()))
                .thenThrow(new IllegalStateException("SyncLLM Gateway returned HTTP 400: prompt-injection"));

        KkumzAiGatewayService gateway = new KkumzAiGatewayService(jdbc, new tools.jackson.databind.ObjectMapper(), provider);
        LlmGatewayException ex = assertThrows(LlmGatewayException.class, () ->
                gateway.dispatchMessages(List.of(), "morph-glm53flash", 0.5));
        assertEquals(400, ex.getHttpStatus());
    }

    @Test
    @DisplayName("AI 생성 이미지는 멀티파드 공유를 위해 ObjectStorageAdapter(MinIO S3)를 통해 저장된다")
    void imageGenerationStoresBytesThroughObjectStorageAdapter(@TempDir java.nio.file.Path tmpDir) throws Exception {
        KkumzService root = mock(KkumzService.class);
        KkumzAiGatewayService ai = mock(KkumzAiGatewayService.class);
        KkumzAssetSupport assets = mock(KkumzAssetSupport.class);
        KkumzObjectStorageAdapter storage = mock(KkumzObjectStorageAdapter.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);

        when(root.ensureAiGateway()).thenReturn(ai);
        when(root.assets()).thenReturn(assets);
        when(root.objectStorage()).thenReturn(storage);
        when(root.jdbcTemplate()).thenReturn(jdbc);
        when(root.storagePublicPrefix()).thenReturn("/api/v1/kkumz/assets/files");
        when(assets.resolveUploadDir()).thenReturn(tmpDir);
        when(ai.generateImage(anyString(), any(), any())).thenReturn(
                KkumzAiGatewayService.GeneratedImageResult.builder()
                        .bytes(new byte[]{1, 2, 3, 4})
                        .mimeType("image/png")
                        .model("gemini-2.5-flash-image")
                        .build()
        );

        KkumzImageGenerationSupport imgSupport = new KkumzImageGenerationSupport(root);
        Map<String, Object> asset = imgSupport.generateAndStoreAssetImage("idea-1", "HERO", "배너", "prompt", "1024x768", "admin");

        assertNotNull(asset.get("fileUrl"));
        org.mockito.Mockito.verify(storage).store(eq(tmpDir), anyString(), eq(new byte[]{1, 2, 3, 4}), eq("image/png"));
    }

    @Test
    @DisplayName("Bespoke Air-Gap 새니타이저는 외부 CDN 스타일/스크립트/@import를 제거하고 내부 자산 경로는 보존한다")
    void bespokeSanitizerStripsExternalCdnReferences() {
        String rawHtml = "<link rel=\"preconnect\" href=\"https://fonts.googleapis.com\">"
                + "<link rel=\"stylesheet\" href=\"//fonts.googleapis.com/css2?family=Noto+Serif+KR\">"
                + "<script src=\"https://unpkg.com/gsap@3/dist/gsap.min.js\"></script>"
                + "<img src=\"/api/v1/kkumz/assets/files/hero.png\">"
                + "@import url('https://cdn.jsdelivr.net/font.css'); "
                + "@font-face{src:url('https://fonts.gstatic.com/s/test.woff2');} "
                + "body{background:url('/api/v1/kkumz/assets/files/bg.png');color:#111;}";

        String cleaned = KkumzBespokeSiteSupport.stripExternalCdnReferences(rawHtml);
        assertFalse(cleaned.contains("fonts.googleapis.com"));
        assertFalse(cleaned.contains("fonts.gstatic.com"));
        assertFalse(cleaned.contains("unpkg.com"));
        assertFalse(cleaned.contains("cdn.jsdelivr.net"));
        assertTrue(cleaned.contains("/api/v1/kkumz/assets/files/hero.png"));
        assertTrue(cleaned.contains("/api/v1/kkumz/assets/files/bg.png"));
        assertTrue(cleaned.contains("color:#111;"));
    }

    @Test
    @DisplayName("surfaceMode와 배경 색상의 명도가 충돌하면 자동으로 안전한 표면 색상으로 보정한다")
    void reconcileSurfaceTokenPreventsDarkTextOnDarkBackground() {
        Map<String, Object> warmTokens = new java.util.LinkedHashMap<>();
        warmTokens.put("surface", "#14181F");
        KkumzJsonAndTextUtils.reconcileSurfaceTokenWithMode(warmTokens, "WARM");
        assertEquals("#F8F5EF", warmTokens.get("surface"));

        Map<String, Object> darkTokens = new java.util.LinkedHashMap<>();
        darkTokens.put("surface", "#FFFFFF");
        KkumzJsonAndTextUtils.reconcileSurfaceTokenWithMode(darkTokens, "DARK");
        assertEquals("#090B10", darkTokens.get("surface"));

        Map<String, Object> validDark = new java.util.LinkedHashMap<>();
        validDark.put("surface", "#12151C");
        KkumzJsonAndTextUtils.reconcileSurfaceTokenWithMode(validDark, "DARK");
        assertEquals("#12151C", validDark.get("surface"));
    }

    @Test
    @DisplayName("8대 아키타입은 각각 고유한 기본 히어로·표면모드·타이포 프리셋으로 매핑된다")
    void sevenArchetypesMapToDistinctHeroSurfaceAndFontDefaults() {
        assertEquals("CORPORATE_MINIMAL", KkumzJsonAndTextUtils.resolveThemeArchetype(
                null, "HYBRID", "B2B", List.of("SHOP_SUBSCRIPTION_TIERS")));
        assertEquals("CENTERED_SPOTLIGHT", KkumzJsonAndTextUtils.resolveDefaultHeroStyleForArchetype("CORPORATE_MINIMAL", "HYBRID"));
        assertEquals("KINETIC_POSTER", KkumzJsonAndTextUtils.resolveDefaultHeroStyleForArchetype("COMMUNITY_KINETIC", "CMS_SITE"));
        assertEquals("PROMO_COMMERCE", KkumzJsonAndTextUtils.resolveDefaultHeroStyleForArchetype("DARK_TECH_SHOWCASE", "COMMERCE"));
        assertEquals("BENTO_COLLAGE", KkumzJsonAndTextUtils.resolveDefaultHeroStyleForArchetype("PLAYFUL_POP", "COMMERCE"));
        assertEquals("ASYMMETRIC_GALLERY", KkumzJsonAndTextUtils.resolveDefaultHeroStyleForArchetype("LUXURY_ATELIER", "HYBRID"));
        assertEquals("LIGHT", KkumzJsonAndTextUtils.resolveSurfaceMode(Map.of(), "CORPORATE_MINIMAL"));
        assertEquals("LIGHT", KkumzJsonAndTextUtils.resolveSurfaceMode(Map.of(), "PLAYFUL_POP"));
        assertEquals("WARM", KkumzJsonAndTextUtils.resolveSurfaceMode(Map.of(), "LUXURY_ATELIER"));
        assertEquals("MODERN_SANS", KkumzJsonAndTextUtils.resolveFontPreset(Map.of(), "CORPORATE_MINIMAL"));
    }

    @Test
    @DisplayName("DARK 모드 근접 검정 primary는 선명한 accent로 자동 승격되고 긴 한글 브랜드 SVG viewBox는 자동 확장된다")
    void reconcilePrimaryPromotesVividAccentAndSvgViewBoxExpandsForLongKoreanBrand() {
        Map<String, Object> darkTokens = new java.util.LinkedHashMap<>();
        darkTokens.put("primary", "#0E0F11");
        darkTokens.put("accent", "#D946EF");
        KkumzJsonAndTextUtils.reconcilePrimaryTokenWithSurface(darkTokens, "DARK", "DARK_TECH_SHOWCASE");
        assertEquals("#D946EF", darkTokens.get("primary"));

        Map<String, Object> kineticTokens = new java.util.LinkedHashMap<>();
        kineticTokens.put("primary", "#12100E");
        kineticTokens.put("secondary", "#FF3B2F");
        KkumzJsonAndTextUtils.reconcilePrimaryTokenWithSurface(kineticTokens, "LIGHT", "COMMUNITY_KINETIC");
        assertEquals("#FF3B2F", kineticTokens.get("primary"));

        String tightSvg = "<svg viewBox=\"0 0 185 40\" xmlns=\"http://www.w3.org/2000/svg\"><text x=\"46\" y=\"25\">기존</text></svg>";
        String expanded = KkumzJsonAndTextUtils.replaceBrandTextInSvg(tightSvg, "민수와 지은의 가을 정원", List.of("기존"));
        assertTrue(expanded.contains("민수와 지은의 가을 정원"));
        assertFalse(expanded.contains("viewBox=\"0 0 185 40\""));
    }

    @Test
    @DisplayName("명시적 Hex/HTML/CSS 명세가 없는 일반 분위기 프롬프트는 BESPOKE 트랙 자격에서 제외된다")
    void bespokeTrackEligibilityRequiresExplicitSpecOrAssets() {
        Map<String, Object> detailPlan = Map.of("inputCategory", "DETAILED_DESIGN_SPEC");
        assertFalse(KkumzIntakeAgentSupport.isBespokeTrackEligible(
                detailPlan, List.of(), "청결하고 신뢰감 있는 메디컬 화이트 스타일로 클리닉 사이트를 만들어주세요."));
        assertTrue(KkumzIntakeAgentSupport.isBespokeTrackEligible(
                detailPlan, List.of(), "배경 #FAF7F2, 포인트 #4A5D4E 맞춤 HTML/CSS 디자인으로 제작해 주세요."));
        assertTrue(KkumzIntakeAgentSupport.isBespokeTrackEligible(
                Map.of("inputCategory", "NEW_BRAND_IDEA"),
                List.of(Map.of("assetType", "HTML_TEMPLATE")),
                "업로드 파일 그대로 반영해 주세요."));
    }

    private static byte[] buildZipBytes(Map<String, String> entries) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, String> e : entries.entrySet()) {
                zos.putNextEntry(new ZipEntry(e.getKey()));
                zos.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
        }
        return baos.toByteArray();
    }
}
