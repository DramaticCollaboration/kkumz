package com.empasy.sync.kkumz.domain;

import com.empasy.sync.ai.harness.relay.SyncVerseHarnessRelayClient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * [AgentScope Builder & Session Chat / Kkumz 크리에이터 AI 브랜드·멀티사이트 템플릿 워크스페이스 공유(RUN/EDIT/FORK) 서비스]
 *
 * <p>크리에이터가 구축한 브랜드 페르소나({@code AGENTS.md} 상당), 디자인 팔레트, 사이트 섹션 스펙을
 * PostgreSQL {@code kz_workspace_asset} 및 {@code kz_workspace_share_acl} 테이블로 관리하고,
 * 타 크리에이터·팀과 {@code RUN}/{@code EDIT}/{@code FORK} 권한으로 공유·복제하며
 * 세션 진행 이벤트를 SyncVerse Durable Session Chat으로 릴레이합니다.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkumzWorkspaceService {

    private static final Set<String> VALID_PERMISSIONS = Set.of("RUN", "EDIT", "FORK");

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<SyncVerseHarnessRelayClient> relayClientProvider;
    private final ObjectProvider<com.empasy.sync.kkumz.system.KkumzSystemService> systemServiceProvider;

    private String resolveAuthenticatedActor() {
        var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (attrs instanceof org.springframework.web.context.request.ServletRequestAttributes sra) {
            var req = sra.getRequest();
            Object attrUser = req.getAttribute(com.empasy.sync.kkumz.config.KkumzAuthInterceptor.ATTR_AUTHENTICATED_USER);
            if (attrUser instanceof String s && !s.isBlank()) {
                return s.trim();
            }
            String xToken = req.getHeader("X-Access-Token");
            String auth = req.getHeader("Authorization");
            String extracted = com.empasy.sync.kkumz.system.KkumzSystemService.extractUsernameFromToken(xToken, auth);
            if (extracted != null && !extracted.isBlank()) {
                com.empasy.sync.kkumz.system.KkumzSystemService sys = systemServiceProvider != null ? systemServiceProvider.getIfAvailable() : null;
                if (sys == null || !sys.isSessionRevoked(xToken, auth)) {
                    return extracted.trim();
                }
            }
            throw new SecurityException("[401] 인증된 사용자 계정으로만 워크스페이스 작업을 수행할 수 있습니다.");
        }
        return null;
    }

    private boolean isAdminActor(String actor) {
        if (!StringUtils.hasText(actor)) {
            return false;
        }
        com.empasy.sync.kkumz.system.KkumzSystemService sys = systemServiceProvider != null ? systemServiceProvider.getIfAvailable() : null;
        return sys != null && sys.isAdminUser(actor);
    }

    private void assertWorkspaceManageable(String workspaceId, String actor, boolean allowEditAcl) {
        if (!StringUtils.hasText(actor)) {
            return;
        }
        Map<String, Object> existing = getWorkspaceById(workspaceId);
        String owner = String.valueOf(existing.getOrDefault("owner_user", ""));
        if (actor.equalsIgnoreCase(owner) || isAdminActor(actor)) {
            return;
        }
        if (allowEditAcl) {
            Integer aclCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(1) FROM kz_workspace_share_acl WHERE workspace_id = ? AND grantee_id = ? AND permission = 'EDIT'",
                    Integer.class,
                    workspaceId,
                    actor
            );
            if (aclCount != null && aclCount > 0) {
                return;
            }
        }
        throw new SecurityException("[403] 해당 워크스페이스를 수정하거나 공유할 권한이 없습니다.");
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KkumzWorkspaceSaveRequest {
        private String id;
        private String workspaceKey;
        private String title;
        private String brandName;
        private String siteType;
        private String ownerUser;
        private String personaMarkdown;
        private String designTokensJson;
        private String sectionsSpecJson;
        private String visibility;
        private String sourceIdeaId;
        private String sessionId;
        private String verseBaseUrl;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KkumzWorkspaceShareRequest {
        private String granteeType;
        private String granteeId;
        private String permission;
        private String grantedBy;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KkumzWorkspaceForkRequest {
        private String newTitle;
        private String newBrandName;
        private String forkedBy;
        private String personaOverrideMarkdown;
        private String sessionId;
        private String verseBaseUrl;
    }

    public List<Map<String, Object>> listWorkspaces(String ownerUser, String siteType, String query) {
        String actor = resolveAuthenticatedActor();
        StringBuilder sql = new StringBuilder(
                "SELECT id, workspace_key, title, brand_name, site_type, owner_user, "
                        + "persona_markdown, design_tokens_json::text AS design_tokens_json, "
                        + "sections_spec_json::text AS sections_spec_json, visibility, "
                        + "parent_workspace_id, source_idea_id, fork_count, version_no, "
                        + "create_time, update_time "
                        + "FROM kz_workspace_asset WHERE del_flag = 0 "
        );
        List<Object> params = new java.util.ArrayList<>();
        if (StringUtils.hasText(actor) && !isAdminActor(actor)) {
            sql.append("AND (owner_user = ? OR visibility = 'PUBLIC' "
                    + "OR EXISTS (SELECT 1 FROM kz_workspace_share_acl acl WHERE acl.workspace_id = kz_workspace_asset.id AND acl.grantee_id = ?)) ");
            params.add(actor);
            params.add(actor);
        }
        if (StringUtils.hasText(ownerUser)) {
            sql.append("AND owner_user = ? ");
            params.add(ownerUser.trim());
        }
        if (StringUtils.hasText(siteType)) {
            sql.append("AND site_type = ? ");
            params.add(siteType.trim());
        }
        if (StringUtils.hasText(query)) {
            String like = "%" + query.trim() + "%";
            sql.append("AND (title ILIKE ? OR brand_name ILIKE ? OR workspace_key ILIKE ?) ");
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append("ORDER BY update_time DESC LIMIT 100");
        return jdbcTemplate.queryForList(sql.toString(), params.toArray());
    }

    public Map<String, Object> saveWorkspace(KkumzWorkspaceSaveRequest req) {
        if (req == null || !StringUtils.hasText(req.getTitle())) {
            throw new IllegalArgumentException("워크스페이스 제목(title)은 필수입니다.");
        }
        Timestamp now = Timestamp.from(Instant.now());
        String designTokens = StringUtils.hasText(req.getDesignTokensJson()) ? req.getDesignTokensJson() : "{}";
        String sectionsSpec = StringUtils.hasText(req.getSectionsSpecJson()) ? req.getSectionsSpecJson() : "[]";
        String actor = resolveAuthenticatedActor();
        String visibility = StringUtils.hasText(req.getVisibility()) ? req.getVisibility().trim().toUpperCase(Locale.ROOT) : "TEAM";
        String owner = StringUtils.hasText(actor)
                ? actor
                : (StringUtils.hasText(req.getOwnerUser()) ? req.getOwnerUser().trim() : "creator");
        String siteType = StringUtils.hasText(req.getSiteType()) ? req.getSiteType().trim() : "BRAND_SITE";

        String workspaceId;
        if (StringUtils.hasText(req.getId())) {
            workspaceId = req.getId().trim();
            assertWorkspaceManageable(workspaceId, actor, true);
            int updated = jdbcTemplate.update(
                    "UPDATE kz_workspace_asset SET title = ?, brand_name = ?, site_type = ?, "
                            + "persona_markdown = ?, design_tokens_json = ?::jsonb, sections_spec_json = ?::jsonb, "
                            + "visibility = ?, version_no = version_no + 1, update_time = ? "
                            + "WHERE id = ? AND del_flag = 0",
                    req.getTitle().trim(),
                    req.getBrandName(),
                    siteType,
                    req.getPersonaMarkdown() != null ? req.getPersonaMarkdown() : "",
                    designTokens,
                    sectionsSpec,
                    visibility,
                    now,
                    workspaceId
            );
            if (updated == 0) {
                throw new IllegalArgumentException("수정할 워크스페이스를 찾을 수 없습니다: " + workspaceId);
            }
        } else {
            workspaceId = "kzw_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            String key = StringUtils.hasText(req.getWorkspaceKey())
                    ? req.getWorkspaceKey().trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "-")
                    : "tpl-" + workspaceId.substring(4, 12);
            jdbcTemplate.update(
                    "INSERT INTO kz_workspace_asset ("
                            + "id, workspace_key, title, brand_name, site_type, owner_user, "
                            + "persona_markdown, design_tokens_json, sections_spec_json, visibility, "
                            + "parent_workspace_id, source_idea_id, fork_count, version_no, "
                            + "create_time, update_time, del_flag"
                            + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, NULL, ?, 0, 1, ?, ?, 0)",
                    workspaceId,
                    key,
                    req.getTitle().trim(),
                    req.getBrandName() != null ? req.getBrandName().trim() : req.getTitle().trim(),
                    siteType,
                    owner,
                    req.getPersonaMarkdown() != null ? req.getPersonaMarkdown() : "",
                    designTokens,
                    sectionsSpec,
                    visibility,
                    req.getSourceIdeaId(),
                    now,
                    now
            );
        }

        emitDurableSessionEventIfConfigured(
                req.getVerseBaseUrl(),
                req.getSessionId(),
                "KKUMZ_WORKSPACE_SAVED",
                owner,
                "크리에이터 브랜드 워크스페이스 저장: " + req.getTitle().trim(),
                Map.of("workspaceId", workspaceId, "siteType", siteType)
        );
        return getWorkspaceById(workspaceId);
    }

    public Map<String, Object> getWorkspaceById(String workspaceId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, workspace_key, title, brand_name, site_type, owner_user, "
                        + "persona_markdown, design_tokens_json::text AS design_tokens_json, "
                        + "sections_spec_json::text AS sections_spec_json, visibility, "
                        + "parent_workspace_id, source_idea_id, fork_count, version_no, "
                        + "create_time, update_time "
                        + "FROM kz_workspace_asset WHERE id = ? AND del_flag = 0",
                workspaceId
        );
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Kkumz 워크스페이스를 찾을 수 없습니다: " + workspaceId);
        }
        return rows.getFirst();
    }

    public List<Map<String, Object>> listShares(String workspaceId) {
        String actor = resolveAuthenticatedActor();
        assertWorkspaceManageable(workspaceId, actor, true);
        return jdbcTemplate.queryForList(
                "SELECT id, workspace_id, grantee_type, grantee_id, permission, granted_by, create_time "
                        + "FROM kz_workspace_share_acl WHERE workspace_id = ? ORDER BY create_time DESC",
                workspaceId
        );
    }

    public Map<String, Object> shareWorkspace(String workspaceId, KkumzWorkspaceShareRequest req) {
        String actor = resolveAuthenticatedActor();
        assertWorkspaceManageable(workspaceId, actor, false);
        if (req == null || !StringUtils.hasText(req.getGranteeId())) {
            throw new IllegalArgumentException("공유 대상(granteeId)은 필수입니다.");
        }
        String permission = StringUtils.hasText(req.getPermission())
                ? req.getPermission().trim().toUpperCase(Locale.ROOT)
                : "RUN";
        if (!VALID_PERMISSIONS.contains(permission)) {
            throw new IllegalArgumentException("허용되지 않는 공유 권한입니다(RUN/EDIT/FORK): " + permission);
        }
        String granteeType = StringUtils.hasText(req.getGranteeType())
                ? req.getGranteeType().trim().toUpperCase(Locale.ROOT)
                : "USER";
        String aclId = "kzacl_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        Timestamp now = Timestamp.from(Instant.now());
        String grantedBy = StringUtils.hasText(actor)
                ? actor
                : (StringUtils.hasText(req.getGrantedBy()) ? req.getGrantedBy().trim() : "admin");
        jdbcTemplate.update(
                "INSERT INTO kz_workspace_share_acl (id, workspace_id, grantee_type, grantee_id, permission, granted_by, create_time) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                aclId,
                workspaceId,
                granteeType,
                req.getGranteeId().trim(),
                permission,
                grantedBy,
                now
        );
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", aclId);
        result.put("workspaceId", workspaceId);
        result.put("granteeType", granteeType);
        result.put("granteeId", req.getGranteeId().trim());
        result.put("permission", permission);
        return result;
    }

    public void revokeShare(String aclId) {
        String actor = resolveAuthenticatedActor();
        if (StringUtils.hasText(actor)) {
            List<String> wsIds = jdbcTemplate.queryForList(
                    "SELECT workspace_id FROM kz_workspace_share_acl WHERE id = ?",
                    String.class,
                    aclId
            );
            if (!wsIds.isEmpty()) {
                assertWorkspaceManageable(wsIds.getFirst(), actor, false);
            }
        }
        jdbcTemplate.update("DELETE FROM kz_workspace_share_acl WHERE id = ?", aclId);
    }

    public Map<String, Object> forkWorkspace(String sourceWorkspaceId, KkumzWorkspaceForkRequest req) {
        Map<String, Object> source = getWorkspaceById(sourceWorkspaceId);
        String authActor = resolveAuthenticatedActor();
        String actor = StringUtils.hasText(authActor)
                ? authActor
                : ((req != null && StringUtils.hasText(req.getForkedBy())) ? req.getForkedBy().trim() : "creator");
        String visibility = String.valueOf(source.getOrDefault("visibility", "PRIVATE"));
        String sourceOwner = String.valueOf(source.getOrDefault("owner_user", ""));

        if (!"PUBLIC".equalsIgnoreCase(visibility) && !actor.equalsIgnoreCase(sourceOwner) && !isAdminActor(actor)) {
            Integer aclCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(1) FROM kz_workspace_share_acl WHERE workspace_id = ? "
                            + "AND grantee_id = ? AND permission IN ('FORK', 'EDIT')",
                    Integer.class,
                    sourceWorkspaceId,
                    actor
            );
            if (aclCount == null || aclCount == 0) {
                throw new SecurityException("[403] 워크스페이스 Fork 권한이 없습니다: workspaceId=" + sourceWorkspaceId);
            }
        }

        String forkedId = "kzw_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String sourceTitle = String.valueOf(source.getOrDefault("title", "Workspace"));
        String forkedTitle = (req != null && StringUtils.hasText(req.getNewTitle()))
                ? req.getNewTitle().trim()
                : sourceTitle + " (Fork)";
        String forkedBrand = (req != null && StringUtils.hasText(req.getNewBrandName()))
                ? req.getNewBrandName().trim()
                : String.valueOf(source.getOrDefault("brand_name", forkedTitle));
        String persona = (req != null && StringUtils.hasText(req.getPersonaOverrideMarkdown()))
                ? req.getPersonaOverrideMarkdown()
                : String.valueOf(source.getOrDefault("persona_markdown", ""));
        String tokens = String.valueOf(source.getOrDefault("design_tokens_json", "{}"));
        String sections = String.valueOf(source.getOrDefault("sections_spec_json", "[]"));
        String siteType = String.valueOf(source.getOrDefault("site_type", "BRAND_SITE"));
        Timestamp now = Timestamp.from(Instant.now());

        jdbcTemplate.update(
                "INSERT INTO kz_workspace_asset ("
                        + "id, workspace_key, title, brand_name, site_type, owner_user, "
                        + "persona_markdown, design_tokens_json, sections_spec_json, visibility, "
                        + "parent_workspace_id, source_idea_id, fork_count, version_no, "
                        + "create_time, update_time, del_flag"
                        + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, 'PRIVATE', ?, ?, 0, 1, ?, ?, 0)",
                forkedId,
                "fork-" + forkedId.substring(4, 12),
                forkedTitle,
                forkedBrand,
                siteType,
                actor,
                persona,
                tokens,
                sections,
                sourceWorkspaceId,
                source.get("source_idea_id"),
                now,
                now
        );
        jdbcTemplate.update(
                "UPDATE kz_workspace_asset SET fork_count = fork_count + 1, update_time = ? WHERE id = ?",
                now,
                sourceWorkspaceId
        );

        emitDurableSessionEventIfConfigured(
                req != null ? req.getVerseBaseUrl() : null,
                req != null ? req.getSessionId() : null,
                "KKUMZ_WORKSPACE_FORKED",
                actor,
                "크리에이터 템플릿 워크스페이스 Fork 완료: " + forkedTitle,
                Map.of("sourceWorkspaceId", sourceWorkspaceId, "forkedWorkspaceId", forkedId)
        );
        return getWorkspaceById(forkedId);
    }

    private void emitDurableSessionEventIfConfigured(
            String verseBaseUrl,
            String sessionId,
            String eventType,
            String actor,
            String message,
            Map<String, Object> payload
    ) {
        if (!StringUtils.hasText(sessionId)) {
            return;
        }
        SyncVerseHarnessRelayClient relay = relayClientProvider != null ? relayClientProvider.getIfAvailable() : null;
        if (relay == null) {
            return;
        }
        relay.emitSessionEvent(
                null,
                sessionId.trim(),
                "kkumz-" + UUID.randomUUID().toString().substring(0, 8),
                "KKUMZ",
                eventType,
                actor,
                message,
                payload
        );
    }
}
