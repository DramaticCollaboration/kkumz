package com.empasy.sync.kkumz.domain;

import com.empasy.sync.kkumz.domain.KkumzDTO.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KkumzKpiAndExtensibilityTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private ObjectMapper objectMapper;
    private KkumzService service;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new KkumzService(jdbcTemplate, objectMapper, null, null, null, null);
    }

    @Test
    @DisplayName("5대 정량 KPI(전환율·빌드안정성·멀티사이트활성도·팀매칭률·모더레이션SLA)가 실측 집계된다")
    void getAdminDashboardSummary_computesAllFiveBenchmarkKpis() {
        Map<String, Object> kpiRow = new LinkedHashMap<>();
        kpiRow.put("totalIdeas", 10);
        kpiRow.put("publishedIdeas", 7);
        kpiRow.put("specVersionCount", 8);
        kpiRow.put("totalSites", 7);
        kpiRow.put("activeSites", 6);
        kpiRow.put("totalViews", 5200);
        kpiRow.put("totalLikes", 420);
        kpiRow.put("totalBuilds", 20);
        kpiRow.put("successBuilds", 19);
        kpiRow.put("aiHealedBuilds", 1);
        kpiRow.put("avgBuildDurationMs", 840);
        kpiRow.put("totalRecruits", 4);
        kpiRow.put("openRecruits", 2);
        kpiRow.put("activeTeamMembers", 11);
        kpiRow.put("matchedActiveMembers", 7);
        kpiRow.put("pendingApplicants", 3);
        kpiRow.put("totalReports", 4);
        kpiRow.put("pendingReports", 1);
        kpiRow.put("overduePendingReports", 0);
        kpiRow.put("resolvedReports", 3);
        kpiRow.put("slaCompliantReports", 3);
        kpiRow.put("avgModerationSlaHours", 6.5);
        kpiRow.put("unresolvedFailedBuilds", 0);
        kpiRow.put("totalComments", 35);
        kpiRow.put("activePrompts", 12);
        kpiRow.put("totalNameSuggestions", 48);
        kpiRow.put("totalLogoSuggestions", 36);
        kpiRow.put("totalScreenSpecs", 24);

        Map<String, Object> actRow = new LinkedHashMap<>();
        actRow.put("monthlyActiveSites", 4);
        actRow.put("monthlyOrderCount", 9);
        actRow.put("monthlyFormCount", 5);

        when(jdbcTemplate.queryForMap(contains("totalIdeas"))).thenReturn(kpiRow);
        when(jdbcTemplate.queryForMap(contains("monthlyActiveSites"))).thenReturn(actRow);
        when(jdbcTemplate.queryForList(contains("GROUP BY current_step"))).thenReturn(List.of(
                Map.of("step", 2, "count", 3),
                Map.of("step", 6, "count", 7)
        ));
        when(jdbcTemplate.queryForList(contains("GROUP BY site_type"))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("GROUP BY deploy_mode"))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_build_job"), any(Object[].class))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_moderation_report"), any(Object[].class))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_idea i"), any(Object[].class))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site s"), any(Object[].class))).thenReturn(List.of());

        Map<String, Object> summary = service.getAdminDashboardSummary();

        assertEquals(70.0, summary.get("studioConversionRate"));
        assertEquals(100.0, summary.get("finalBuildSuccessRate"));
        assertEquals(66.7, summary.get("multisiteActivityRate"));
        assertEquals(1.75, summary.get("teamMatchingRate"));
        assertEquals(3, summary.get("pendingApplicants"));
        assertEquals(6.5, summary.get("avgModerationSlaHours"));
        assertEquals(100.0, summary.get("slaComplianceRate"));
        assertEquals(0, summary.get("overduePendingReports"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> funnel = (List<Map<String, Object>>) summary.get("studioFunnel");
        assertEquals(6, funnel.size());
        assertEquals(10, funnel.get(0).get("count"));
        assertEquals(7, funnel.get(5).get("count"));
    }

    @Test
    @DisplayName("모더레이션 신고 목록 조회 시 24시간 SLA 상태(ON_TRACK/AT_RISK/BREACHED/COMPLETED_ON_TIME)가 정확히 계산된다")
    void listModerationReports_calculatesSlaStatusAndRemainingHours() {
        Map<String, Object> pendingBreached = new LinkedHashMap<>();
        pendingBreached.put("id", "rep-1");
        pendingBreached.put("status", "PENDING");
        pendingBreached.put("elapsedHours", 26.5);

        Map<String, Object> pendingAtRisk = new LinkedHashMap<>();
        pendingAtRisk.put("id", "rep-2");
        pendingAtRisk.put("status", "PENDING");
        pendingAtRisk.put("elapsedHours", 20.0);

        Map<String, Object> resolvedOnTime = new LinkedHashMap<>();
        resolvedOnTime.put("id", "rep-3");
        resolvedOnTime.put("status", "RESOLVED");
        resolvedOnTime.put("elapsedHours", 4.2);

        when(jdbcTemplate.queryForList(contains("FROM kkumz_moderation_report r"), any(Object[].class)))
                .thenReturn(List.of(pendingBreached, pendingAtRisk, resolvedOnTime));

        List<Map<String, Object>> reports = service.listModerationReports(null);

        assertEquals(3, reports.size());
        assertEquals("BREACHED", reports.get(0).get("slaStatus"));
        assertEquals(true, reports.get(0).get("slaOverdue"));
        assertEquals("AT_RISK", reports.get(1).get("slaStatus"));
        assertEquals(4.0, reports.get(1).get("remainingSlaHours"));
        assertEquals("COMPLETED_ON_TIME", reports.get(2).get("slaStatus"));
        assertEquals(false, reports.get(2).get("slaOverdue"));
    }

    @Test
    @DisplayName("MD 역할 팀원도 승인(ACTIVE) 시 사이트 편집 권한이 부여되며 UNLISTED 사이트는 링크 접속이 허용된다")
    void accessControl_grantsMdEditPermissionAndAllowsUnlistedDirectView() {
        KkumzAccessAndMetadataSupport meta = service.accessMeta();
        when(jdbcTemplate.queryForObject(contains("FROM sys_role r"), eq(Integer.class), eq("md.user")))
                .thenReturn(0);
        when(jdbcTemplate.queryForObject(contains("member_role IN ('OWNER', 'DEVELOPER', 'EDITOR', 'MD')"),
                eq(Integer.class), eq("site-1"), eq("md.user")))
                .thenReturn(1);

        Map<String, Object> siteRow = new LinkedHashMap<>();
        siteRow.put("id", "site-1");
        siteRow.put("ownerUsername", "founder.a");
        siteRow.put("status", "ACTIVE");
        siteRow.put("visibility", "UNLISTED");
        siteRow.put("publishedVersion", 2);

        assertTrue(meta.canEditSite(siteRow, "md.user"));
        assertFalse(meta.isSitePubliclyPublished(siteRow));
        assertTrue(meta.isSiteLinkAccessible(siteRow));
        assertTrue(meta.canViewSite(siteRow, null));
    }

    @Test
    @DisplayName("스마트 팀원 추천은 COMMERCE + CUSTOM_BUNDLE 사이트에서 부족한 MD·FRONTEND 포지션을 도출한다")
    void getTeamRoleRecommendations_suggestsMissingCommerceAndDeveloperRoles() {
        Map<String, Object> site = new LinkedHashMap<>();
        site.put("id", "site-rec-1");
        site.put("siteSlug", "tea-house");
        site.put("siteName", "티하우스");
        site.put("siteType", "COMMERCE");
        site.put("deployMode", "CUSTOM_BUNDLE");
        site.put("status", "ACTIVE");
        site.put("visibility", "PUBLIC");
        site.put("publishedVersion", 1);

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("site-rec-1"), eq("site-rec-1")))
                .thenReturn(List.of(site));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_team_member"), eq("site-rec-1")))
                .thenReturn(List.of(Map.of("status", "ACTIVE", "positionRole", "CO_FOUNDER", "memberRole", "OWNER")));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_team_recruit"), eq("site-rec-1")))
                .thenReturn(List.of());

        List<Map<String, Object>> recs = service.getTeamRoleRecommendations("site-rec-1");

        List<String> roles = recs.stream().map(r -> String.valueOf(r.get("positionRole"))).toList();
        assertTrue(roles.contains("MD"));
        assertTrue(roles.contains("FRONTEND"));
        assertTrue(roles.contains("MARKETER"));
        assertTrue(roles.contains("DESIGNER"));
    }

    @Test
    @DisplayName("커스텀 도메인 검증은 관리형 서브도메인을 VERIFIED/ACTIVE로 승인하고 잘못된 도메인 형식을 거부한다")
    void verifyCustomDomain_verifiesManagedDomainAndRejectsInvalidFormat() {
        Map<String, Object> site = new LinkedHashMap<>();
        site.put("id", "site-dom-1");
        site.put("siteSlug", "matcha-atelier");
        site.put("siteName", "말차 아뜰리에");
        site.put("dnsCnameTarget", "sites.kkumz.empasy.io");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("matcha-atelier"), eq("matcha-atelier")))
                .thenReturn(List.of(site));

        Map<String, Object> verified = service.verifyCustomDomain(
                "matcha-atelier",
                VerifyCustomDomainRequest.builder().customDomain("matcha-atelier.kkumz.io").build()
        );
        assertEquals(true, verified.get("verified"));
        assertEquals("VERIFIED", verified.get("customDomainStatus"));
        assertEquals("ACTIVE", verified.get("sslStatus"));

        assertThrows(IllegalArgumentException.class, () -> service.verifyCustomDomain(
                "matcha-atelier",
                VerifyCustomDomainRequest.builder().customDomain("not a valid domain!!").build()
        ));
    }

    @Test
    @DisplayName("Git 웹훅은 HMAC-SHA256 서명 누락(401)·위조(403)를 차단하고 정상 서명을 검증 통과시킨다")
    void handleGitWebhook_enforcesHmacSha256Signature() throws Exception {
        Map<String, Object> site = new LinkedHashMap<>();
        site.put("id", "site-git-1");
        site.put("siteSlug", "desk-orbit");
        site.put("activeVersion", 2);

        String secret = "whsec_kkumz_unit_test_key_2026";
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("desk-orbit"), eq("desk-orbit")))
                .thenReturn(List.of(site));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_site_git_repo WHERE site_id = ?"), eq("site-git-1")))
                .thenReturn(List.of(Map.of("id", "git-1", "siteSecretKey", secret, "defaultBranch", "main")));

        GitWebhookSyncRequest payload = GitWebhookSyncRequest.builder()
                .ref("refs/heads/main")
                .commitSha("abcdef1234567890")
                .commitMessage("fix: update hero spacing")
                .pusher("dev.user")
                .build();

        assertThrows(SecurityException.class, () -> service.handleGitWebhook("desk-orbit", "", payload));
        assertThrows(SecurityException.class, () -> service.handleGitWebhook("desk-orbit", "sha256=deadbeef", payload));

        String canonical = objectMapper.writeValueAsString(payload);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] digest = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder("sha256=");
        for (byte b : digest) {
            hex.append(String.format("%02x", b));
        }

        Map<String, Object> ok = service.handleGitWebhook("desk-orbit", hex.toString(), payload);
        assertEquals(true, ok.get("verified"));
        assertEquals("abcdef1234567890", ok.get("commitSha"));
    }

    @Test
    @DisplayName("UNLISTED 사이트는 비회원도 publishedVersion을 조회할 수 있으며 미배포 작업본을 노출하지 않는다")
    void getSiteRuntime_allowsUnlistedSitePublicLinkAccessAndProtectsDraftVersion() {
        Map<String, Object> site = new LinkedHashMap<>();
        site.put("id", "site-unlisted-1");
        site.put("ideaId", "idea-unlisted-1");
        site.put("siteSlug", "secret-preview");
        site.put("siteName", "시크릿 브랜드");
        site.put("siteType", "CMS_SITE");
        site.put("category", "LIFESTYLE");
        site.put("brandSlogan", "링크 전용 브랜드");
        site.put("logoSvg", "<svg></svg>");
        site.put("deployMode", "DYNAMIC_SDUI");
        site.put("activeVersion", 2);
        site.put("publishedVersion", 1);
        site.put("status", "ACTIVE");
        site.put("visibility", "UNLISTED");
        site.put("ownerUsername", "founder.a");

        Map<String, Object> relV1 = new LinkedHashMap<>();
        relV1.put("id", "rel-u-1");
        relV1.put("versionNo", 1);
        relV1.put("releaseNote", "v1 일부 공개 배포");
        relV1.put("deployMode", "DYNAMIC_SDUI");
        relV1.put("designTokensJson", "{}");
        relV1.put("layoutSchemaJson", "{\"heroTitle\":\"v1 공개본\"}");
        relV1.put("webideFilesJson", "[]");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("secret-preview"), eq("secret-preview")))
                .thenReturn(List.of(site));
        when(jdbcTemplate.queryForList(contains("WHERE site_id = ? AND version_no = ?"), eq("site-unlisted-1"), anyInt()))
                .thenReturn(List.of(relV1));
        when(jdbcTemplate.queryForList(contains("ORDER BY version_no DESC"), eq("site-unlisted-1")))
                .thenReturn(List.of(relV1));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_idea_asset"), any(Object[].class))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_feature_catalog"))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_screen_spec"), eq("idea-unlisted-1"))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("SELECT spec_markdown"), eq("idea-unlisted-1"))).thenReturn(List.of(Map.of("specMarkdown", "# 시크릿 명세서")));
        when(jdbcTemplate.queryForList(contains("FROM kkumz_team_recruit"), eq("site-unlisted-1"))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_team_member"), eq("site-unlisted-1"))).thenReturn(List.of());
        when(jdbcTemplate.queryForList(contains("FROM kkumz_feed_comment"), eq("site-unlisted-1"))).thenReturn(List.of());

        Map<String, Object> runtime = service.getSiteRuntime("secret-preview");
        assertEquals(true, runtime.get("isPublished"));
        assertEquals("UNLISTED", runtime.get("visibility"));
        assertEquals("# 시크릿 명세서", runtime.get("specMarkdown"));
    }

    @Test
    @DisplayName("팀원 승인·초대 API는 OWNER 권한 상승 요청을 차단하고 허용 역할(EDITOR/DEVELOPER/MD/VIEWER)만 부여한다")
    void teamMemberStatus_blocksOwnerEscalationAndMapsMissingSiteTo404() {
        Map<String, Object> existingMember = new LinkedHashMap<>();
        existingMember.put("siteId", "site-rbac-1");
        existingMember.put("recruitId", null);
        existingMember.put("username", "dev.bob");
        existingMember.put("displayName", "밥 개발자");
        existingMember.put("memberRole", "DEVELOPER");

        when(jdbcTemplate.queryForList(contains("FROM kkumz_team_member WHERE id = ?"), eq("tmem-1")))
                .thenReturn(List.of(existingMember));
        when(jdbcTemplate.queryForList(contains("ORDER BY CASE WHEN member_role = 'OWNER'"), eq("site-rbac-1")))
                .thenReturn(List.of(existingMember));

        service.updateTeamMemberStatus(
                "site-rbac-1",
                "tmem-1",
                UpdateMemberStatusRequest.builder().status("ACTIVE").memberRole("OWNER").build()
        );
        verify(jdbcTemplate).update(contains("UPDATE kkumz_team_member SET status = ?, member_role = ?"),
                eq("ACTIVE"), eq("EDITOR"), eq("tmem-1"));

        when(jdbcTemplate.queryForList(contains("FROM kkumz_site WHERE site_slug = ?"), eq("no-such-slug"), eq("no-such-slug")))
                .thenReturn(List.of());
        IllegalArgumentException notFound = assertThrows(IllegalArgumentException.class,
                () -> service.accessMeta().findSiteByIdOrSlug("no-such-slug"));
        assertTrue(notFound.getMessage().startsWith("[404]"));

        var handler = new com.empasy.sync.kkumz.common.GlobalExceptionHandler();
        var response = handler.handleIllegalArgument(notFound);
        assertEquals(404, response.getStatusCode().value());
    }
}
