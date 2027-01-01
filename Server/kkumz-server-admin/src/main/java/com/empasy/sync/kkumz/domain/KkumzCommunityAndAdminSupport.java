package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.common.config.SystemConfigHolder;
import com.empasy.sync.core.prompt.service.SystemPromptHolder;
import com.empasy.sync.core.prompt.service.SystemPromptService;
import com.empasy.sync.kkumz.domain.KkumzDTO.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.type.TypeReference;
import static com.empasy.sync.kkumz.domain.KkumzJsonAndTextUtils.*;

/**
 * Kkumz 창업 쇼케이스 피드, 팀빌딩·댓글·좋아요, 인앱 알림 및 Admin 백오피스·API 키 관제를 담당하는 협력 컴포넌트입니다.
 */
@Slf4j
@RequiredArgsConstructor
class KkumzCommunityAndAdminSupport {

    private static final Set<String> VALID_TRIAGE_SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> VALID_TRIAGE_ACTIONS = Set.of("DISMISS", "WARN", "HIDE_CONTENT", "REVIEW_FOR_SUSPENSION");

    private static final ExecutorService MODERATION_TRIAGE_EXECUTOR = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "kkumz-moderation-triage");
        t.setDaemon(true);
        return t;
    });

    private final KkumzService root;

    List<Map<String, Object>> getCommunityFeed(String siteType, String recruitRole, String sortBy, String keyword) {
        StringBuilder sql = new StringBuilder("""
                SELECT s.id,
                       s.idea_id AS "ideaId",
                       s.site_slug AS "siteSlug",
                       s.site_name AS "siteName",
                       s.site_type AS "siteType",
                       s.category,
                       s.brand_slogan AS "brandSlogan",
                       s.logo_svg AS "logoSvg",
                       s.deploy_mode AS "deployMode",
                       s.active_version AS "activeVersion",
                       s.published_version AS "publishedVersion",
                       s.published_at AS "publishedAt",
                       s.visibility,
                       s.deployed_url AS "deployedUrl",
                       s.custom_domain AS "customDomain",
                       s.custom_domain_status AS "customDomainStatus",
                       s.ssl_status AS "sslStatus",
                       s.is_featured AS "isFeatured",
                       s.like_count AS "likeCount",
                       s.comment_count AS "commentCount",
                       s.view_count AS "viewCount",
                       s.owner_username AS "ownerUsername",
                       s.owner_display_name AS "ownerDisplayName",
                       s.status,
                       s.created_at AS "createdAt",
                       i.prompt_text AS "promptText",
                       i.tags_json::text AS "tagsJson",
                       i.design_tokens_json::text AS "designTokensJson"
                FROM kkumz_site s
                JOIN kkumz_idea i ON i.id = s.idea_id
                WHERE s.status = 'ACTIVE' AND s.visibility = 'PUBLIC' AND s.published_version IS NOT NULL
                """);
        List<Object> params = new ArrayList<>();

        if (siteType != null && !siteType.isBlank() && !"ALL".equalsIgnoreCase(siteType)) {
            sql.append(" AND s.site_type = ?");
            params.add(siteType.trim().toUpperCase(Locale.ROOT));
        }
        if (recruitRole != null && !recruitRole.isBlank() && !"ALL".equalsIgnoreCase(recruitRole)) {
            sql.append(" AND EXISTS (SELECT 1 FROM kkumz_team_recruit r WHERE r.site_id = s.id AND r.status = 'OPEN' AND r.position_role = ?)");
            params.add(recruitRole.trim().toUpperCase(Locale.ROOT));
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (s.site_name ILIKE ? OR s.brand_slogan ILIKE ? OR i.prompt_text ILIKE ?)");
            String kw = "%" + keyword.trim() + "%";
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }

        String normalizedSort = sortBy != null ? sortBy.trim().toUpperCase(Locale.ROOT) : "";
        if (Set.of("RECENT", "LATEST").contains(normalizedSort)) {
            sql.append(" ORDER BY s.created_at DESC");
        } else if ("VIEWS".equals(normalizedSort)) {
            sql.append(" ORDER BY s.view_count DESC, s.like_count DESC");
        } else {
            sql.append(" ORDER BY s.is_featured DESC, s.like_count DESC, s.view_count DESC");
        }

        List<Map<String, Object>> rawSites = root.jdbcTemplate().queryForList(sql.toString(), params.toArray());
        List<Map<String, Object>> sites = new ArrayList<>();
        List<String> publishedSiteIds = new ArrayList<>();
        String currentUser = root.accessMeta().resolveCurrentUsernameFromRequest();
        for (Map<String, Object> rawItem : rawSites) {
            Map<String, Object> item = new LinkedHashMap<>(rawItem);
            if (!root.accessMeta().isSitePubliclyPublished(item)) {
                continue;
            }
            String sId = String.valueOf(item.get("id"));
            publishedSiteIds.add(sId);
            String ownerUser = item.get("ownerUsername") != null ? String.valueOf(item.get("ownerUsername")).trim() : "";
            boolean isOwner = currentUser != null && !currentUser.isBlank() && currentUser.equalsIgnoreCase(ownerUser);
            boolean canEdit = isOwner || (currentUser != null && !currentUser.isBlank() && root.accessMeta().canEditSite(item, currentUser));
            int activeVer = item.get("activeVersion") instanceof Number n ? n.intValue() : 1;
            Integer pubVer = root.accessMeta().resolvePublishedVersion(item);
            item.put("isOwner", isOwner);
            item.put("canEdit", canEdit);
            item.put("isPublished", true);
            item.put("publishedVersion", pubVer != null ? pubVer : activeVer);
            item.put("hasUnpublishedChanges", pubVer != null && activeVer > pubVer);
            item.put("tags", parseJsonList(String.valueOf(item.remove("tagsJson"))));
            item.put("designTokens", parseJsonObject(String.valueOf(item.remove("designTokensJson"))));
            sites.add(item);
        }

        if (!publishedSiteIds.isEmpty()) {
            Map<String, List<Map<String, Object>>> recruitsBySite = batchLoadRecruitsBySiteIds(publishedSiteIds);
            Map<String, List<Map<String, Object>>> membersBySite = batchLoadTeamMembersBySiteIds(publishedSiteIds);
            Map<String, List<Map<String, Object>>> commentsBySite = batchLoadCommentsBySiteIds(publishedSiteIds);
            Map<String, Map<String, Object>> previewBySite = batchLoadReleasePreviewBySiteIds(publishedSiteIds);
            for (Map<String, Object> item : sites) {
                String sId = String.valueOf(item.get("id"));
                item.put("openRecruits", recruitsBySite.getOrDefault(sId, List.of()));
                item.put("teamMembers", membersBySite.getOrDefault(sId, List.of()));
                item.put("recentComments", commentsBySite.getOrDefault(sId, List.of()));
                Map<String, Object> preview = previewBySite.get(sId);
                if (preview != null) {
                    item.put("heroBannerImage", preview.getOrDefault("heroBannerImage", ""));
                    item.put("enabledFeatures", preview.getOrDefault("enabledFeatures", List.of()));
                } else {
                    item.put("heroBannerImage", "");
                    item.put("enabledFeatures", List.of());
                }
            }
        }
        return sites;
    }

    private Map<String, Map<String, Object>> batchLoadReleasePreviewBySiteIds(List<String> siteIds) {
        String placeholders = String.join(",", Collections.nCopies(siteIds.size(), "?"));
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT r.site_id AS "siteId",
                       r.layout_schema_json::text AS "layoutSchemaJson",
                       i.enabled_features_json::text AS "ideaFeaturesJson"
                FROM kkumz_site s
                JOIN kkumz_idea i ON i.id = s.idea_id
                JOIN kkumz_site_release r
                  ON r.site_id = s.id
                 AND r.version_no = COALESCE(s.published_version, s.active_version)
                WHERE s.id IN (""" + placeholders + """
                )
                """, siteIds.toArray());
        Map<String, Map<String, Object>> result = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String siteId = String.valueOf(row.get("siteId"));
            Map<String, Object> layout = parseJsonObject(String.valueOf(row.get("layoutSchemaJson")));
            String heroImg = layout.get("heroBannerImage") != null ? String.valueOf(layout.get("heroBannerImage")).trim() : "";
            List<String> features = new ArrayList<>();
            if (layout.get("enabledFeatures") instanceof List<?> lf) {
                for (Object f : lf) {
                    if (f != null && !String.valueOf(f).isBlank()) {
                        features.add(String.valueOf(f).trim());
                    }
                }
            }
            if (features.isEmpty()) {
                features.addAll(parseJsonStringList(String.valueOf(row.get("ideaFeaturesJson"))));
            }
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("heroBannerImage", heroImg);
            preview.put("enabledFeatures", features);
            result.put(siteId, preview);
        }
        return result;
    }

    private Map<String, List<Map<String, Object>>> batchLoadRecruitsBySiteIds(List<String> siteIds) {
        String placeholders = String.join(",", Collections.nCopies(siteIds.size(), "?"));
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id,
                       site_id AS "siteId",
                       position_role AS "positionRole",
                       title,
                       description,
                       required_skills_json::text AS "requiredSkillsJson",
                       headcount,
                       recruited_count AS "recruitedCount",
                       status,
                       created_at AS "createdAt"
                FROM kkumz_team_recruit
                WHERE site_id IN (""" + placeholders + """
                )
                ORDER BY created_at DESC
                """, siteIds.toArray());
        Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> raw : rows) {
            Map<String, Object> copy = new LinkedHashMap<>(raw);
            copy.put("requiredSkills", parseJsonList(String.valueOf(copy.remove("requiredSkillsJson"))));
            grouped.computeIfAbsent(String.valueOf(copy.get("siteId")), k -> new ArrayList<>()).add(copy);
        }
        return grouped;
    }

    private Map<String, List<Map<String, Object>>> batchLoadTeamMembersBySiteIds(List<String> siteIds) {
        String placeholders = String.join(",", Collections.nCopies(siteIds.size(), "?"));
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id,
                       site_id AS "siteId",
                       recruit_id AS "recruitId",
                       username,
                       display_name AS "displayName",
                       member_role AS "memberRole",
                       position_role AS "positionRole",
                       join_type AS "joinType",
                       application_message AS "applicationMessage",
                       status,
                       joined_at AS "joinedAt"
                FROM kkumz_team_member
                WHERE site_id IN (""" + placeholders + """
                )
                ORDER BY CASE WHEN member_role = 'OWNER' THEN 0 ELSE 1 END, joined_at ASC
                """, siteIds.toArray());
        Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            grouped.computeIfAbsent(String.valueOf(row.get("siteId")), k -> new ArrayList<>()).add(row);
        }
        return grouped;
    }

    private Map<String, List<Map<String, Object>>> batchLoadCommentsBySiteIds(List<String> siteIds) {
        String placeholders = String.join(",", Collections.nCopies(siteIds.size(), "?"));
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id,
                       site_id AS "siteId",
                       username,
                       display_name AS "displayName",
                       author_role_badge AS "authorRoleBadge",
                       content,
                       created_at AS "createdAt"
                FROM kkumz_feed_comment
                WHERE site_id IN (""" + placeholders + """
                )
                ORDER BY created_at DESC
                """, siteIds.toArray());
        Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            grouped.computeIfAbsent(String.valueOf(row.get("siteId")), k -> new ArrayList<>()).add(row);
        }
        return grouped;
    }

    Map<String, Object> toggleSiteLike(String siteIdOrSlug, String username) {
        String authUser = root.accessMeta().resolveCurrentUsernameFromRequest();
        String resolvedUser = (authUser != null && !authUser.isBlank()) ? authUser : username;
        if (resolvedUser == null || resolvedUser.isBlank()) {
            if (root.accessMeta().isHttpRequestActive()) {
                throw new SecurityException("[401] 로그인이 필요한 기능입니다. 먼저 로그인해 주세요.");
            }
            throw new IllegalArgumentException("좋아요 처리를 위한 사용자 계정(username)은 필수입니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        String user = resolvedUser.trim();

        Integer exists = root.jdbcTemplate().queryForObject(
                "SELECT COUNT(*) FROM kkumz_feed_like WHERE site_id = ? AND username = ?",
                Integer.class, siteId, user
        );

        boolean liked;
        if (exists != null && exists > 0) {
            root.jdbcTemplate().update("DELETE FROM kkumz_feed_like WHERE site_id = ? AND username = ?", siteId, user);
            root.jdbcTemplate().update("UPDATE kkumz_site SET like_count = GREATEST(0, like_count - 1) WHERE id = ?", siteId);
            liked = false;
        } else {
            root.jdbcTemplate().update(
                    "INSERT INTO kkumz_feed_like (id, site_id, username, created_at) VALUES (?, ?, ?, CURRENT_TIMESTAMP)",
                    "like-" + UUID.randomUUID().toString().substring(0, 8), siteId, user
            );
            root.jdbcTemplate().update("UPDATE kkumz_site SET like_count = like_count + 1 WHERE id = ?", siteId);
            liked = true;
        }

        Integer newCount = root.jdbcTemplate().queryForObject("SELECT like_count FROM kkumz_site WHERE id = ?", Integer.class, siteId);
        return Map.of("siteId", siteId, "liked", liked, "likeCount", newCount != null ? newCount : 0);
    }

    List<Map<String, Object>> listSiteComments(String siteIdOrSlug) {
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        return listSiteCommentsInternal(siteId);
    }

    List<Map<String, Object>> listSiteCommentsInternal(String siteId) {
        return root.jdbcTemplate().queryForList("""
                SELECT id,
                       site_id AS "siteId",
                       username,
                       display_name AS "displayName",
                       author_role_badge AS "authorRoleBadge",
                       content,
                       created_at AS "createdAt"
                FROM kkumz_feed_comment
                WHERE site_id = ?
                ORDER BY created_at DESC
                """, siteId);
    }

    private static final java.util.regex.Pattern COMMENT_XSS_PATTERN = java.util.regex.Pattern.compile(
            "(?i)(<\\s*/?\\s*(script|iframe|svg|object|embed|img|style|link|meta|form|base)\\b|javascript\\s*:|vbscript\\s*:|data\\s*:\\s*text/html|\\bon[a-z]{2,20}\\s*=)"
    );

    String sanitizeAndValidateCommentContent(String rawContent) {
        return sanitizeAndValidateCommentContent(
                rawContent,
                SystemConfigHolder.getValue("kkumz.moderation.banned-words", "")
        );
    }

    String sanitizeAndValidateCommentContent(String rawContent, String bannedRaw) {
        if (rawContent == null || rawContent.isBlank()) {
            throw new IllegalArgumentException("댓글 내용을 입력해 주세요.");
        }
        String trimmed = rawContent.trim();
        if (trimmed.length() > 2000) {
            throw new IllegalArgumentException("댓글은 2000자 이내로 작성해 주세요.");
        }
        if (COMMENT_XSS_PATTERN.matcher(trimmed).find()) {
            throw new IllegalArgumentException("허용되지 않는 HTML 또는 스크립트 구문이 포함되어 댓글을 등록할 수 없습니다.");
        }
        if (bannedRaw != null && !bannedRaw.isBlank()) {
            String lowerContent = trimmed.toLowerCase(Locale.ROOT);
            for (String token : bannedRaw.split("[,\\n]+")) {
                String word = token.trim().toLowerCase(Locale.ROOT);
                if (!word.isEmpty() && lowerContent.contains(word)) {
                    throw new IllegalArgumentException("커뮤니티 운영 정책에 위반되는 금지어가 포함되어 댓글을 등록할 수 없습니다.");
                }
            }
        }
        String stripped = trimmed.replaceAll("<[^>]*>", "").trim();
        if (stripped.isEmpty()) {
            throw new IllegalArgumentException("유효한 텍스트 댓글 내용을 입력해 주세요.");
        }
        return stripped;
    }

    List<Map<String, Object>> addSiteComment(String siteIdOrSlug, CreateCommentRequest req) {
        if (req == null || req.getContent() == null || req.getContent().isBlank()) {
            throw new IllegalArgumentException("댓글 내용을 입력해 주세요.");
        }
        String safeContent = sanitizeAndValidateCommentContent(req.getContent());
        String authUser = root.accessMeta().isHttpRequestActive() ? root.accessMeta().requireAuthenticatedUsername() : root.accessMeta().resolveCurrentUsernameFromRequest();
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        Map<String, String> author = root.accessMeta().resolveUserIdentity(
                authUser != null ? authUser : req.getUsername(),
                req.getDisplayName()
        );
        String username = author.get("username");
        String displayName = author.get("realname");
        String badge = (req.getAuthorRoleBadge() != null && !req.getAuthorRoleBadge().isBlank())
                ? req.getAuthorRoleBadge().trim()
                : "메이커";

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_feed_comment (
                    id, site_id, username, display_name, author_role_badge, content, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                """,
                "cmt-" + UUID.randomUUID().toString().substring(0, 8),
                siteId, username, displayName, badge, safeContent
        );

        root.jdbcTemplate().update("UPDATE kkumz_site SET comment_count = comment_count + 1 WHERE id = ?", siteId);
        return listSiteCommentsInternal(siteId);
    }

    List<Map<String, Object>> deleteSiteComment(String siteIdOrSlug, String commentId) {
        if (commentId == null || commentId.isBlank()) {
            throw new IllegalArgumentException("삭제할 댓글 ID가 필요합니다.");
        }
        String authUser = root.accessMeta().isHttpRequestActive()
                ? root.accessMeta().requireAuthenticatedUsername()
                : root.accessMeta().resolveCurrentUsernameFromRequest();
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList(
                "SELECT id, username FROM kkumz_feed_comment WHERE id = ? AND site_id = ?",
                commentId.trim(), siteId
        );
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("존재하지 않는 댓글입니다.");
        }
        String commentOwner = String.valueOf(rows.get(0).get("username"));
        boolean isAdmin = authUser != null && root.accessMeta().isAdminUser(authUser);
        if (!isAdmin && (authUser == null || !authUser.equalsIgnoreCase(commentOwner))) {
            throw new SecurityException("본인이 작성한 댓글 또는 관리자만 삭제할 수 있습니다.");
        }
        int deleted = root.jdbcTemplate().update(
                "DELETE FROM kkumz_feed_comment WHERE id = ? AND site_id = ?",
                commentId.trim(), siteId
        );
        if (deleted > 0) {
            root.jdbcTemplate().update(
                    "UPDATE kkumz_site SET comment_count = GREATEST(0, comment_count - 1) WHERE id = ?",
                    siteId
            );
        }
        return listSiteCommentsInternal(siteId);
    }

    List<Map<String, Object>> listSiteRecruits(String siteIdOrSlug) {
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        return listSiteRecruitsInternal(siteId);
    }

    List<Map<String, Object>> listSiteRecruitsInternal(String siteId) {
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id,
                       site_id AS "siteId",
                       position_role AS "positionRole",
                       title,
                       description,
                       required_skills_json::text AS "requiredSkillsJson",
                       headcount,
                       recruited_count AS "recruitedCount",
                       status,
                       created_at AS "createdAt"
                FROM kkumz_team_recruit
                WHERE site_id = ?
                ORDER BY created_at DESC
                """, siteId);
        rows.forEach(r -> r.put("requiredSkills", parseJsonList(String.valueOf(r.remove("requiredSkillsJson")))));
        return rows;
    }

    List<Map<String, Object>> createSiteRecruit(String siteIdOrSlug, CreateRecruitRequest req) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        if (req == null || req.getTitle() == null || req.getTitle().isBlank()) {
            throw new IllegalArgumentException("팀원 모집 공고 제목(title)은 필수입니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String role = (req.getPositionRole() != null && !req.getPositionRole().isBlank())
                ? req.getPositionRole().trim().toUpperCase(Locale.ROOT)
                : "FRONTEND";
        int headcount = (req.getHeadcount() != null && req.getHeadcount() > 0) ? req.getHeadcount() : 1;
        List<String> skills = (req.getRequiredSkills() != null && !req.getRequiredSkills().isEmpty())
                ? req.getRequiredSkills()
                : List.of(role);

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_team_recruit (
                    id, site_id, position_role, title, description, required_skills_json, headcount, recruited_count, status, created_at
                ) VALUES (?, ?, ?, ?, ?, ?::jsonb, ?, 0, 'OPEN', CURRENT_TIMESTAMP)
                """,
                "rec-" + UUID.randomUUID().toString().substring(0, 8),
                siteId, role, req.getTitle().trim(),
                req.getDescription() != null ? req.getDescription().trim() : "",
                toJson(skills), headcount
        );

        return listSiteRecruitsInternal(siteId);
    }

    List<Map<String, Object>> listSiteTeamMembers(String siteIdOrSlug) {
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        return listSiteTeamMembersInternal(siteId);
    }

    List<Map<String, Object>> listSiteTeamMembersInternal(String siteId) {
        return root.jdbcTemplate().queryForList("""
                SELECT id,
                       site_id AS "siteId",
                       recruit_id AS "recruitId",
                       username,
                       display_name AS "displayName",
                       member_role AS "memberRole",
                       position_role AS "positionRole",
                       join_type AS "joinType",
                       application_message AS "applicationMessage",
                       status,
                       joined_at AS "joinedAt"
                FROM kkumz_team_member
                WHERE site_id = ?
                ORDER BY CASE WHEN member_role = 'OWNER' THEN 0 ELSE 1 END, joined_at ASC
                """, siteId);
    }

    List<Map<String, Object>> applyToTeam(String siteIdOrSlug, TeamApplyRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("팀 합류 신청 정보(req)는 필수입니다.");
        }
        String authUser = root.accessMeta().isHttpRequestActive() ? root.accessMeta().requireAuthenticatedUsername() : root.accessMeta().resolveCurrentUsernameFromRequest();
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        Map<String, String> applicant = root.accessMeta().resolveUserIdentity(
                authUser != null ? authUser : req.getUsername(),
                req.getDisplayName()
        );
        String username = applicant.get("username");
        String displayName = applicant.get("realname");
        String posRole = (req.getPositionRole() != null && !req.getPositionRole().isBlank())
                ? req.getPositionRole().trim().toUpperCase(Locale.ROOT)
                : "FRONTEND";
        String memberRole = "FRONTEND".equals(posRole) ? "DEVELOPER" : ("MD".equals(posRole) ? "MD" : "EDITOR");

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_team_member (
                    id, site_id, recruit_id, username, display_name, member_role, position_role,
                    join_type, application_message, status, joined_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, 'APPLIED', ?, 'PENDING', CURRENT_TIMESTAMP)
                """,
                "tmem-" + UUID.randomUUID().toString().substring(0, 8),
                siteId, req.getRecruitId(), username, displayName, memberRole, posRole,
                req.getApplicationMessage() != null ? req.getApplicationMessage().trim() : ""
        );

        root.accessMeta().createNotification(
                String.valueOf(site.get("ownerUsername")),
                "TEAM_APPLY",
                "[" + site.get("siteName") + "] " + posRole + " 포지션 신규 지원",
                displayName + "님이 프로젝트 합류를 신청했습니다.",
                "/lounge/" + site.get("siteSlug")
        );

        return listSiteTeamMembersInternal(siteId);
    }

    List<Map<String, Object>> inviteTeamMember(String siteIdOrSlug, TeamInviteRequest req) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        if (req == null || req.getUsername() == null || req.getUsername().isBlank()) {
            throw new IllegalArgumentException("초대할 팀원 아이디(username)는 필수입니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        Map<String, String> invited = root.accessMeta().resolveUserIdentity(req.getUsername(), req.getDisplayName());
        String username = invited.get("username");
        String displayName = invited.get("realname");
        String posRole = (req.getPositionRole() != null && !req.getPositionRole().isBlank())
                ? req.getPositionRole().trim().toUpperCase(Locale.ROOT)
                : "FRONTEND";
        String requestedInviteRole = (req.getMemberRole() != null && !req.getMemberRole().isBlank())
                ? req.getMemberRole().trim().toUpperCase(Locale.ROOT)
                : "EDITOR";
        if ("OWNER".equals(requestedInviteRole)) {
            throw new SecurityException("[403] 프로젝트 소유자 권한은 팀원 초대 API로 부여할 수 없습니다.");
        }
        if (!ASSIGNABLE_MEMBER_ROLES.contains(requestedInviteRole)) {
            throw new IllegalArgumentException("허용되지 않는 팀원 역할입니다: " + requestedInviteRole);
        }
        String memberRole = requestedInviteRole;

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_team_member (
                    id, site_id, recruit_id, username, display_name, member_role, position_role,
                    join_type, application_message, status, joined_at
                ) VALUES (?, ?, NULL, ?, ?, ?, ?, 'INVITED', ?, 'ACTIVE', CURRENT_TIMESTAMP)
                """,
                "tmem-" + UUID.randomUUID().toString().substring(0, 8),
                siteId, username, displayName, memberRole, posRole,
                req.getMessage() != null ? req.getMessage().trim() : ""
        );

        root.accessMeta().createNotification(
                username,
                "TEAM_INVITE",
                "[" + site.get("siteName") + "] 프로젝트 합류 초대 도착",
                site.get("siteName") + " 팀에 합류되었습니다.",
                "/lounge/" + site.get("siteSlug")
        );

        return listSiteTeamMembersInternal(siteId);
    }

    private static final Set<String> ASSIGNABLE_MEMBER_ROLES = Set.of("EDITOR", "DEVELOPER", "MD", "VIEWER");

    List<Map<String, Object>> updateTeamMemberStatus(String siteIdOrSlug, String memberId, UpdateMemberStatusRequest req) {
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList(
                "SELECT site_id AS \"siteId\", recruit_id AS \"recruitId\", username, display_name AS \"displayName\", member_role AS \"memberRole\" FROM kkumz_team_member WHERE id = ?",
                memberId
        );
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("존재하지 않는 팀 지원 내역입니다: " + memberId);
        }
        Map<String, Object> member = rows.get(0);
        String siteId = String.valueOf(member.get("siteId"));
        root.accessMeta().assertSiteEditable(siteId);
        String status = (req.getStatus() != null && !req.getStatus().isBlank())
                ? req.getStatus().trim().toUpperCase(Locale.ROOT)
                : "ACTIVE";
        String existingRole = member.get("memberRole") != null
                ? String.valueOf(member.get("memberRole")).trim().toUpperCase(Locale.ROOT)
                : "EDITOR";
        if ("OWNER".equals(existingRole)) {
            throw new SecurityException("[403] 프로젝트 소유자 권한은 팀원 상태 API로 변경할 수 없습니다.");
        }
        String requestedRole = (req.getMemberRole() != null && !req.getMemberRole().isBlank())
                ? req.getMemberRole().trim().toUpperCase(Locale.ROOT)
                : existingRole;
        if ("OWNER".equals(requestedRole)) {
            throw new SecurityException("[403] 프로젝트 소유자 권한은 팀원 상태 API로 부여할 수 없습니다.");
        }
        if (!ASSIGNABLE_MEMBER_ROLES.contains(requestedRole)) {
            throw new IllegalArgumentException("허용되지 않는 팀원 역할입니다: " + requestedRole);
        }
        String memberRole = requestedRole;

        root.jdbcTemplate().update("UPDATE kkumz_team_member SET status = ?, member_role = ? WHERE id = ?",
                status, memberRole, memberId);

        if ("ACTIVE".equals(status) && member.get("recruitId") != null) {
            root.jdbcTemplate().update("""
                    UPDATE kkumz_team_recruit
                    SET recruited_count = recruited_count + 1,
                        status = CASE WHEN recruited_count + 1 >= headcount THEN 'CLOSED' ELSE status END
                    WHERE id = ?
                    """, member.get("recruitId"));
        }

        root.accessMeta().createNotification(
                String.valueOf(member.get("username")),
                "TEAM_DECISION",
                "팀 합류 심사 결과 안내 (" + ("ACTIVE".equals(status) ? "승인" : "반려") + ")",
                "지원하신 프로젝트 팀 합류 상태가 '" + status + "'(으)로 업데이트되었습니다.",
                "/lounge"
        );

        return listSiteTeamMembersInternal(siteId);
    }

    List<Map<String, Object>> getTeamRoleRecommendations(String siteIdOrSlug) {
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        String siteName = String.valueOf(site.getOrDefault("siteName", siteIdOrSlug));
        String siteType = String.valueOf(site.getOrDefault("siteType", "COMMERCE")).toUpperCase(Locale.ROOT);
        String deployMode = String.valueOf(site.getOrDefault("deployMode", "DYNAMIC_SDUI")).toUpperCase(Locale.ROOT);

        List<Map<String, Object>> activeMembers = listSiteTeamMembersInternal(siteId);
        List<Map<String, Object>> openRecruits = listSiteRecruitsInternal(siteId);

        Set<String> coveredRoles = new java.util.HashSet<>();
        for (Map<String, Object> m : activeMembers) {
            if ("ACTIVE".equalsIgnoreCase(String.valueOf(m.get("status")))) {
                coveredRoles.add(String.valueOf(m.getOrDefault("positionRole", "")).toUpperCase(Locale.ROOT));
                coveredRoles.add(String.valueOf(m.getOrDefault("memberRole", "")).toUpperCase(Locale.ROOT));
            }
        }
        for (Map<String, Object> r : openRecruits) {
            if ("OPEN".equalsIgnoreCase(String.valueOf(r.get("status")))) {
                coveredRoles.add(String.valueOf(r.getOrDefault("positionRole", "")).toUpperCase(Locale.ROOT));
            }
        }

        List<Map<String, Object>> recs = new ArrayList<>();
        if (Set.of("COMMERCE", "HYBRID").contains(siteType) && !coveredRoles.contains("MD")) {
            recs.add(buildRoleRec(
                    "MD", "MD",
                    siteName + " 상품 소싱 및 프로모션 커머스 MD 모집",
                    "스토어 상품 구성, 번들 할인 기획 및 첫 구매 전환 최적화를 함께 담당할 커머스 MD를 찾습니다.",
                    List.of("상품 기획", "커머스 운영", "프로모션"),
                    "커머스 스토어 활성도와 월간 실주문 전환율을 끌어올리는 핵심 역할입니다."
            ));
        }
        if (Set.of("CUSTOM_BUNDLE", "BESPOKE_CODE_RUNTIME").contains(deployMode) && !coveredRoles.contains("FRONTEND") && !coveredRoles.contains("DEVELOPER")) {
            recs.add(buildRoleRec(
                    "FRONTEND", "DEVELOPER",
                    siteName + " WebIDE 커스텀 인터랙션 프론트엔드 개발자 모집",
                    "커스텀 코드 번들 고도화, 반응형 UI 인터랙션 및 성능 최적화를 담당할 개발자를 모집합니다.",
                    List.of("Vue 3", "TypeScript", "CSS"),
                    "커스텀 코드 배포 트랙에서 WebIDE 및 GitHub 동기화를 주도할 개발자가 필요합니다."
            ));
        }
        if (!coveredRoles.contains("MARKETER")) {
            recs.add(buildRoleRec(
                    "MARKETER", "EDITOR",
                    siteName + " 초기 고객 유입 그로스 마케터 모집",
                    "쇼케이스 피드 홍보, 검색 유입 콘텐츠 및 리드 전환 퍼널을 함께 설계할 그로스 마케터를 찾습니다.",
                    List.of("퍼포먼스 마케팅", "콘텐츠 기획", "퍼널 분석"),
                    "배포된 멀티사이트의 방문자 유입과 리드·주문 전환을 가속합니다."
            ));
        }
        if (!coveredRoles.contains("DESIGNER")) {
            recs.add(buildRoleRec(
                    "DESIGNER", "EDITOR",
                    siteName + " 브랜드 비주얼 및 상세페이지 디자이너 모집",
                    "브랜드 톤앤매너 정교화, 대표 배너 및 상품 비주얼 키트 제작을 함께할 디자이너를 모집합니다.",
                    List.of("BX 디자인", "UI 디자인", "상세페이지"),
                    "첫 화면 이탈률을 낮추고 브랜드 신뢰도를 높이는 디자인 역량을 보강합니다."
            ));
        }
        return recs;
    }

    private Map<String, Object> buildRoleRec(
            String positionRole,
            String memberRole,
            String title,
            String description,
            List<String> skills,
            String reason
    ) {
        Map<String, Object> rec = new LinkedHashMap<>();
        rec.put("positionRole", positionRole);
        rec.put("recommendedMemberRole", memberRole);
        rec.put("suggestedTitle", title);
        rec.put("suggestedDescription", description);
        rec.put("suggestedSkills", skills);
        rec.put("reason", reason);
        return rec;
    }

    List<Map<String, Object>> listNotifications(String username) {
        String authUser = root.accessMeta().resolveCurrentUsernameFromRequest();
        String targetUser = (authUser != null && !authUser.isBlank())
                ? authUser
                : (username != null && !username.isBlank() ? username.trim() : null);
        if (root.accessMeta().isHttpRequestActive() && (targetUser == null || targetUser.isBlank())) {
            return List.of();
        }
        StringBuilder sql = new StringBuilder("""
                SELECT id,
                       recipient_username AS "recipientUsername",
                       notif_type AS "notifType",
                       title,
                       message,
                       link_url AS "linkUrl",
                       is_read AS "isRead",
                       created_at AS "createdAt"
                FROM kkumz_notification
                """);
        List<Object> params = new ArrayList<>();
        if (targetUser != null && !targetUser.isBlank()) {
            sql.append(" WHERE LOWER(recipient_username) = LOWER(?)");
            params.add(targetUser.trim());
        }
        sql.append(" ORDER BY created_at DESC LIMIT 30");
        return root.jdbcTemplate().queryForList(sql.toString(), params.toArray());
    }

    void markAllNotificationsRead(String username) {
        String authUser = root.accessMeta().resolveCurrentUsernameFromRequest();
        String targetUser = (authUser != null && !authUser.isBlank())
                ? authUser
                : (username != null && !username.isBlank() ? username.trim() : null);
        if (targetUser != null && !targetUser.isBlank()) {
            root.jdbcTemplate().update("UPDATE kkumz_notification SET is_read = TRUE WHERE LOWER(recipient_username) = LOWER(?)", targetUser.trim());
        } else if (!root.accessMeta().isHttpRequestActive()) {
            root.jdbcTemplate().update("UPDATE kkumz_notification SET is_read = TRUE");
        }
    }

    Map<String, Object> getAdminDashboardSummary() {
        Map<String, Object> kpiRow = root.jdbcTemplate().queryForMap("""
                SELECT
                    (SELECT COUNT(*) FROM kkumz_idea) AS "totalIdeas",
                    (SELECT COUNT(*) FROM kkumz_idea WHERE status IN ('PUBLISHED', 'DEPLOYED', 'ACTIVE')) AS "publishedIdeas",
                    (SELECT COUNT(*) FROM kkumz_idea WHERE spec_markdown IS NOT NULL AND TRIM(spec_markdown) <> '') AS "specVersionCount",
                    (SELECT COUNT(*) FROM kkumz_site) AS "totalSites",
                    (SELECT COUNT(*) FROM kkumz_site WHERE status IN ('ACTIVE', 'PUBLISHED')) AS "activeSites",
                    (SELECT COALESCE(SUM(view_count), 0)::int FROM kkumz_site) AS "totalViews",
                    (SELECT COALESCE(SUM(like_count), 0)::int FROM kkumz_site) AS "totalLikes",
                    (SELECT COUNT(*) FROM kkumz_build_job) AS "totalBuilds",
                    (SELECT COUNT(*) FROM kkumz_build_job WHERE status = 'SUCCESS') AS "successBuilds",
                    (SELECT COUNT(*) FROM kkumz_build_job WHERE ai_patch_applied = TRUE) AS "aiHealedBuilds",
                    (SELECT COALESCE(ROUND(AVG(duration_ms))::int, 0) FROM kkumz_build_job) AS "avgBuildDurationMs",
                    (SELECT COUNT(*) FROM kkumz_team_recruit) AS "totalRecruits",
                    (SELECT COUNT(*) FROM kkumz_team_recruit WHERE status = 'OPEN') AS "openRecruits",
                    (SELECT COUNT(*) FROM kkumz_team_member WHERE status = 'ACTIVE') AS "activeTeamMembers",
                    (SELECT COUNT(*) FROM kkumz_team_member WHERE status = 'ACTIVE' AND member_role <> 'OWNER') AS "matchedActiveMembers",
                    (SELECT COUNT(*) FROM kkumz_team_member WHERE status IN ('PENDING', 'APPLIED')) AS "pendingApplicants",
                    (SELECT COUNT(*) FROM kkumz_moderation_report) AS "totalReports",
                    (SELECT COUNT(*) FROM kkumz_moderation_report WHERE status = 'PENDING') AS "pendingReports",
                    (SELECT COUNT(*) FROM kkumz_moderation_report WHERE status = 'PENDING' AND created_at < CURRENT_TIMESTAMP - INTERVAL '24 hours') AS "overduePendingReports",
                    (SELECT COUNT(*) FROM kkumz_moderation_report WHERE status IN ('RESOLVED', 'DISMISSED') AND resolved_at IS NOT NULL) AS "resolvedReports",
                    (SELECT COUNT(*) FROM kkumz_moderation_report WHERE status IN ('RESOLVED', 'DISMISSED') AND resolved_at IS NOT NULL AND EXTRACT(EPOCH FROM (resolved_at - created_at)) <= 86400) AS "slaCompliantReports",
                    (SELECT COALESCE(ROUND(AVG(EXTRACT(EPOCH FROM (resolved_at - created_at)) / 3600.0)::numeric, 1), 0) FROM kkumz_moderation_report WHERE status IN ('RESOLVED', 'DISMISSED') AND resolved_at IS NOT NULL) AS "avgModerationSlaHours",
                    (SELECT COUNT(*) FROM kkumz_build_job b WHERE b.status = 'FAILED' AND NOT EXISTS (SELECT 1 FROM kkumz_build_job b2 WHERE b2.site_id = b.site_id AND b2.status = 'SUCCESS' AND b2.started_at >= b.started_at)) AS "unresolvedFailedBuilds",
                    (SELECT COUNT(*) FROM kkumz_feed_comment) AS "totalComments",
                    (SELECT COUNT(*) FROM sys_prompt_template WHERE app_code = 'KKUMZ' AND status = 'ACTIVE' AND del_flag = 0) AS "activePrompts",
                    (SELECT COUNT(*) FROM kkumz_name_suggestion) AS "totalNameSuggestions",
                    (SELECT COUNT(*) FROM kkumz_logo_suggestion) AS "totalLogoSuggestions",
                    (SELECT COUNT(*) FROM kkumz_screen_spec) AS "totalScreenSpecs"
                """);

        int totalIdeas = toIntMetric(kpiRow, "totalIdeas");
        int publishedIdeas = toIntMetric(kpiRow, "publishedIdeas");
        int totalSites = toIntMetric(kpiRow, "totalSites");
        int activeSites = toIntMetric(kpiRow, "activeSites");
        int totalViews = toIntMetric(kpiRow, "totalViews");
        int totalLikes = toIntMetric(kpiRow, "totalLikes");
        int totalB = toIntMetric(kpiRow, "totalBuilds");
        int succB = toIntMetric(kpiRow, "successBuilds");
        int aiHealedBuilds = toIntMetric(kpiRow, "aiHealedBuilds");
        int openRecruits = toIntMetric(kpiRow, "openRecruits");
        int totalRecruits = toIntMetric(kpiRow, "totalRecruits");
        int activeTeamMembers = toIntMetric(kpiRow, "activeTeamMembers");
        int matchedActiveMembers = toIntMetric(kpiRow, "matchedActiveMembers");
        int pendingApplicants = toIntMetric(kpiRow, "pendingApplicants");
        int reportTotal = toIntMetric(kpiRow, "totalReports");
        int reportPending = toIntMetric(kpiRow, "pendingReports");
        int overduePendingReports = toIntMetric(kpiRow, "overduePendingReports");
        int resolvedReports = toIntMetric(kpiRow, "resolvedReports");
        int slaCompliantReports = toIntMetric(kpiRow, "slaCompliantReports");
        double avgModerationSlaHours = kpiRow.get("avgModerationSlaHours") instanceof Number n ? n.doubleValue() : 0.0;
        int unresolvedFailedBuilds = toIntMetric(kpiRow, "unresolvedFailedBuilds");
        int totalComments = toIntMetric(kpiRow, "totalComments");
        int activePrompts = toIntMetric(kpiRow, "activePrompts");
        int namingCnt = toIntMetric(kpiRow, "totalNameSuggestions");
        int logoCnt = toIntMetric(kpiRow, "totalLogoSuggestions");
        int screenSpecCnt = toIntMetric(kpiRow, "totalScreenSpecs");
        int specVerCnt = toIntMetric(kpiRow, "specVersionCount");
        int avgBuildDurationMs = toIntMetric(kpiRow, "avgBuildDurationMs");

        List<Map<String, Object>> bySiteType = root.jdbcTemplate().queryForList("""
                SELECT site_type AS "siteType",
                       COUNT(*) AS "count",
                       COALESCE(SUM(view_count), 0) AS "totalViews",
                       COALESCE(SUM(like_count), 0) AS "totalLikes"
                FROM kkumz_site
                GROUP BY site_type
                ORDER BY "count" DESC
                """);

        List<Map<String, Object>> byDeployMode = root.jdbcTemplate().queryForList("""
                SELECT deploy_mode AS "deployMode",
                       COUNT(*) AS "count"
                FROM kkumz_site
                GROUP BY deploy_mode
                ORDER BY "count" DESC
                """);

        List<Map<String, Object>> recentBuilds = listAdminBuilds(null, null, 5);
        List<Map<String, Object>> recentReports = listModerationReports(null, 5);
        List<Map<String, Object>> recentIdeas = listAdminIdeas(null, null, null, 5);
        List<Map<String, Object>> topSites = listAdminSites(null, null, null, 5);

        int buildSuccessRate = totalB > 0 ? Math.round((succB * 100.0f) / totalB) : 100;
        int resolvedOrSuccessBuilds = Math.max(0, totalB - unresolvedFailedBuilds);
        double finalBuildSuccessRate = totalB > 0
                ? Math.round((resolvedOrSuccessBuilds * 1000.0) / totalB) / 10.0
                : 100.0;
        int failedTotal = Math.max(0, totalB - succB);
        double aiHealRecoveryRate = failedTotal > 0
                ? Math.min(100.0, Math.round((Math.max(aiHealedBuilds, failedTotal - unresolvedFailedBuilds) * 1000.0) / failedTotal) / 10.0)
                : 100.0;
        int effectivePublishedIdeas = publishedIdeas > 0 ? publishedIdeas : activeSites;
        double studioConversionRate = totalIdeas > 0
                ? Math.min(100.0, Math.round((effectivePublishedIdeas * 1000.0) / totalIdeas) / 10.0)
                : 0.0;
        double teamMatchingRate = totalRecruits > 0
                ? Math.round((matchedActiveMembers * 100.0) / totalRecruits) / 100.0
                : 0.0;
        double slaComplianceRate = resolvedReports > 0
                ? Math.round((slaCompliantReports * 1000.0) / resolvedReports) / 10.0
                : (overduePendingReports == 0 ? 100.0 : 0.0);

        int monthlyActiveSites = 0;
        int monthlyOrderCount = 0;
        int monthlyFormCount = 0;
        try {
            Map<String, Object> actRow = root.jdbcTemplate().queryForMap("""
                    SELECT
                        (SELECT COUNT(DISTINCT site_id) FROM (
                            SELECT site_id FROM kkumz_site_conversion_event
                             WHERE site_id IS NOT NULL
                               AND event_type IN ('ORDER_CREATED', 'ORDER_PAID', 'FORM_SUBMITTED')
                               AND occurred_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
                            UNION
                            SELECT site_id FROM kkumz_form_submission
                             WHERE submitted_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
                        ) act_sites) AS "monthlyActiveSites",
                        (SELECT COUNT(*) FROM kkumz_site_conversion_event
                          WHERE event_type IN ('ORDER_CREATED', 'ORDER_PAID')
                            AND occurred_at >= CURRENT_TIMESTAMP - INTERVAL '30 days') AS "monthlyOrderCount",
                        (SELECT GREATEST(
                            (SELECT COUNT(*) FROM kkumz_form_submission WHERE submitted_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'),
                            (SELECT COUNT(*) FROM kkumz_site_conversion_event WHERE event_type = 'FORM_SUBMITTED' AND occurred_at >= CURRENT_TIMESTAMP - INTERVAL '30 days')
                        )) AS "monthlyFormCount"
                    """);
            monthlyActiveSites = toIntMetric(actRow, "monthlyActiveSites");
            monthlyOrderCount = toIntMetric(actRow, "monthlyOrderCount");
            monthlyFormCount = toIntMetric(actRow, "monthlyFormCount");
        } catch (Exception ignored) {
        }
        double multisiteActivityRate = activeSites > 0
                ? Math.min(100.0, Math.round((monthlyActiveSites * 1000.0) / activeSites) / 10.0)
                : 0.0;

        List<Map<String, Object>> studioFunnel = new ArrayList<>();
        try {
            List<Map<String, Object>> stepCounts = root.jdbcTemplate().queryForList("""
                    SELECT current_step AS "step", COUNT(*) AS "count"
                    FROM kkumz_idea
                    GROUP BY current_step
                    ORDER BY current_step ASC
                    """);
            Map<Integer, Integer> byStep = new LinkedHashMap<>();
            for (Map<String, Object> row : stepCounts) {
                int step = row.get("step") instanceof Number n ? n.intValue() : 1;
                int cnt = row.get("count") instanceof Number n ? n.intValue() : 0;
                byStep.put(step, cnt);
            }
            for (int s = 1; s <= 6; s++) {
                int reached = 0;
                for (Map.Entry<Integer, Integer> entry : byStep.entrySet()) {
                    if (entry.getKey() >= s) {
                        reached += entry.getValue();
                    }
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("step", s);
                item.put("stepCode", "STEP_" + s);
                item.put("count", reached);
                item.put("rate", totalIdeas > 0 ? Math.round((reached * 1000.0) / totalIdeas) / 10.0 : 0.0);
                studioFunnel.add(item);
            }
        } catch (Exception ignored) {
        }

        int effectiveSpecCount = screenSpecCnt > 0 ? screenSpecCnt : specVerCnt;
        int totalAiGenerations = namingCnt + logoCnt + effectiveSpecCount + aiHealedBuilds;

        int viewsTotal = totalViews;
        if (viewsTotal == 0 && bySiteType != null) {
            for (Map<String, Object> row : bySiteType) {
                Object v = row.get("totalViews");
                if (v instanceof Number n) {
                    viewsTotal += n.intValue();
                }
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalIdeas", totalIdeas);
        summary.put("publishedIdeas", effectivePublishedIdeas);
        summary.put("studioConversionRate", studioConversionRate);
        summary.put("studioConversionTarget", 65.0);
        summary.put("studioFunnel", studioFunnel);
        summary.put("totalSites", totalSites);
        summary.put("activeSites", activeSites);
        summary.put("monthlyActiveSites", monthlyActiveSites);
        summary.put("monthlyOrderCount", monthlyOrderCount);
        summary.put("monthlyFormCount", monthlyFormCount);
        summary.put("multisiteActivityRate", multisiteActivityRate);
        summary.put("multisiteActivityTarget", 50.0);
        summary.put("totalViews", viewsTotal);
        summary.put("totalLikes", totalLikes);
        summary.put("totalBuilds", totalB);
        summary.put("successBuilds", succB);
        summary.put("buildSuccessRate", buildSuccessRate);
        summary.put("finalBuildSuccessRate", finalBuildSuccessRate);
        summary.put("buildStabilityTarget", 98.0);
        summary.put("aiHealRecoveryRate", aiHealRecoveryRate);
        summary.put("avgBuildDurationMs", avgBuildDurationMs);
        summary.put("aiHealedBuilds", aiHealedBuilds);
        summary.put("activePrompts", activePrompts);
        summary.put("totalAiPromptCalls", totalAiGenerations);
        summary.put("namingCount", namingCnt);
        summary.put("logoCount", logoCnt);
        summary.put("specCount", effectiveSpecCount);
        summary.put("screenBlueprintCount", screenSpecCnt);
        summary.put("specVersionCount", specVerCnt);
        summary.put("totalRecruits", totalRecruits);
        summary.put("openRecruits", openRecruits);
        summary.put("activeTeamMembers", activeTeamMembers);
        summary.put("matchedActiveMembers", matchedActiveMembers);
        summary.put("pendingApplicants", pendingApplicants);
        summary.put("teamMatchingRate", teamMatchingRate);
        summary.put("teamMatchingTarget", 1.5);
        summary.put("totalReports", Math.max(reportTotal, reportPending));
        summary.put("pendingReports", reportPending);
        summary.put("overduePendingReports", overduePendingReports);
        summary.put("avgModerationSlaHours", avgModerationSlaHours);
        summary.put("slaComplianceRate", slaComplianceRate);
        summary.put("moderationSlaTargetHours", 24.0);
        summary.put("totalComments", totalComments);
        summary.put("siteTypeDistribution", bySiteType);
        summary.put("deployModeDistribution", byDeployMode);
        summary.put("recentIdeas", recentIdeas);
        summary.put("topSites", topSites);
        summary.put("recentBuilds", recentBuilds);
        summary.put("recentReports", recentReports);
        return summary;
    }

    private int toIntMetric(Map<String, Object> row, String key) {
        if (row == null) {
            return 0;
        }
        Object value = row.get(key);
        return value instanceof Number n ? n.intValue() : 0;
    }

    List<Map<String, Object>> listAdminIdeas(String siteType, String status, String keyword) {
        return listAdminIdeas(siteType, status, keyword, null);
    }

    private List<Map<String, Object>> listAdminIdeas(String siteType, String status, String keyword, Integer limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT i.id,
                       i.author_username AS "authorUsername",
                       i.author_display_name AS "authorDisplayName",
                       i.title,
                       i.prompt_text AS "promptText",
                       i.site_type AS "siteType",
                       i.category,
                       i.tags_json::text AS "tagsJson",
                       i.enabled_features_json::text AS "enabledFeaturesJson",
                       i.ai_intent_analysis_json::text AS "aiIntentAnalysisJson",
                       i.visibility,
                       i.current_step AS "currentStep",
                       i.selected_brand_name AS "selectedBrandName",
                       i.selected_site_slug AS "selectedSiteSlug",
                       i.selected_logo_svg AS "selectedLogoSvg",
                       i.design_tokens_json::text AS "designTokensJson",
                       i.spec_markdown AS "specMarkdown",
                       i.screens_json::text AS "screensJson",
                       i.status,
                       s.active_version AS "activeVersion",
                       s.published_version AS "publishedVersion",
                       COALESCE(s.published_version, s.active_version) AS "currentVersionNo",
                       i.created_at AS "createdAt",
                       i.updated_at AS "updatedAt"
                FROM kkumz_idea i
                LEFT JOIN kkumz_site s ON s.idea_id = i.id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (siteType != null && !siteType.isBlank() && !"ALL".equalsIgnoreCase(siteType)) {
            sql.append(" AND i.site_type = ?");
            params.add(siteType.trim().toUpperCase(Locale.ROOT));
        }
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append(" AND i.status = ?");
            params.add(status.trim().toUpperCase(Locale.ROOT));
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (i.title ILIKE ? OR i.prompt_text ILIKE ? OR i.selected_brand_name ILIKE ?)");
            String kw = "%" + keyword.trim() + "%";
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }
        sql.append(" ORDER BY i.updated_at DESC");
        if (limit != null && limit > 0) {
            sql.append(" LIMIT ").append(limit);
        }

        List<Map<String, Object>> list = root.jdbcTemplate().queryForList(sql.toString(), params.toArray());
        list.forEach(root.accessMeta()::enrichIdeaRow);
        return list;
    }

    void deleteAdminIdea(String ideaId) {
        root.jdbcTemplate().update("DELETE FROM kkumz_idea WHERE id = ?", ideaId);
    }

    List<Map<String, Object>> listAdminPromptTemplates(String stageType) {
        StringBuilder sql = new StringBuilder("""
                SELECT id,
                       prompt_code AS "templateCode",
                       prompt_name AS "templateName",
                       category AS "stageType",
                       COALESCE(model_override, '') AS "modelName",
                       temperature,
                       version,
                       system_prompt AS "systemPrompt",
                       user_prompt_template AS "userPromptTemplate",
                       status,
                       COALESCE(update_by, create_by) AS "updatedBy",
                       COALESCE(update_time, create_time) AS "updatedAt"
                FROM sys_prompt_template
                WHERE app_code = 'KKUMZ' AND del_flag = 0
                """);
        List<Object> params = new ArrayList<>();
        if (stageType != null && !stageType.isBlank() && !"ALL".equalsIgnoreCase(stageType)) {
            sql.append(" AND category = ?");
            params.add(stageType.trim().toUpperCase(Locale.ROOT));
        }
        sql.append(" ORDER BY category ASC, prompt_code ASC");

        List<Map<String, Object>> list = root.jdbcTemplate().queryForList(sql.toString(), params.toArray());
        Map<String, List<String>> forbiddenByStage = loadStageForbiddenWordsMap();
        List<Map<String, Object>> result = new ArrayList<>(list.size());
        for (Map<String, Object> raw : list) {
            Map<String, Object> item = new LinkedHashMap<>(raw);
            String st = String.valueOf(item.getOrDefault("stageType", "")).toUpperCase(Locale.ROOT);
            item.put("forbiddenWords", forbiddenByStage.getOrDefault(st, List.of()));
            result.add(item);
        }
        return result;
    }

    private Map<String, List<String>> loadStageForbiddenWordsMap() {
        String rawJson = SystemConfigHolder.getValue("kkumz.ai.stage-forbidden-words-json", "");
        if (rawJson == null || rawJson.isBlank()) {
            return Map.of();
        }
        try {
            return root.objectMapper().readValue(rawJson, new TypeReference<Map<String, List<String>>>() {});
        } catch (Exception e) {
            log.warn("kkumz.ai.stage-forbidden-words-json 파싱 경고: {}", e.getMessage());
            return Map.of();
        }
    }

    Map<String, Object> saveAdminPromptTemplate(SavePromptTemplateRequest req) {
        if (req == null || req.getTemplateName() == null || req.getTemplateName().isBlank()) {
            throw new IllegalArgumentException("프롬프트 템플릿 이름(templateName)은 필수입니다.");
        }
        BigDecimal temp = req.getTemperature() != null ? req.getTemperature() : new BigDecimal("0.70");
        String modelName = (req.getModelName() != null && !req.getModelName().isBlank()) ? req.getModelName().trim() : "";
        if (modelName.isBlank()) {
            throw new IllegalArgumentException("대상 모델명(modelName)은 필수입니다.");
        }
        String status = (req.getStatus() != null && !req.getStatus().isBlank()) ? req.getStatus().trim() : "ACTIVE";
        String id;

        if (req.getId() != null && !req.getId().isBlank()) {
            id = req.getId().trim();
            root.jdbcTemplate().update("""
                    UPDATE sys_prompt_template
                    SET prompt_name = ?,
                        category = COALESCE(?, category),
                        model_override = ?,
                        temperature = ?,
                        system_prompt = ?,
                        user_prompt_template = COALESCE(?, user_prompt_template),
                        status = ?,
                        version = version + 1,
                        update_by = 'admin',
                        update_time = CURRENT_TIMESTAMP
                    WHERE id = ? AND app_code = 'KKUMZ' AND del_flag = 0
                    """,
                    req.getTemplateName().trim(),
                    req.getStageType(),
                    modelName,
                    temp,
                    req.getSystemPrompt(),
                    req.getUserPromptTemplate(),
                    status,
                    id
            );
        } else {
            id = "prm-kkumz-" + UUID.randomUUID().toString().substring(0, 8);
            String code = (req.getTemplateCode() != null && !req.getTemplateCode().isBlank())
                    ? req.getTemplateCode().trim().toUpperCase(Locale.ROOT)
                    : "KKUMZ_TPL_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
            root.jdbcTemplate().update("""
                    INSERT INTO sys_prompt_template (
                        id, app_code, prompt_code, prompt_name, category, model_override, temperature,
                        system_prompt, user_prompt_template, status, version, del_flag, create_by, update_by, create_time, update_time
                    ) VALUES (?, 'KKUMZ', ?, ?, ?, ?, ?, ?, ?, ?, 1, 0, 'admin', 'admin', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """,
                    id, code, req.getTemplateName().trim(),
                    req.getStageType() != null ? req.getStageType() : "NAMING",
                    modelName, temp,
                    req.getSystemPrompt() != null ? req.getSystemPrompt() : "",
                    req.getUserPromptTemplate() != null ? req.getUserPromptTemplate() : "",
                    status
            );
        }

        SystemPromptService promptService = SystemPromptHolder.getActiveService();
        if (promptService != null) {
            try {
                promptService.refreshCache();
            } catch (Exception e) {
                log.debug("SystemPromptService 캐시 갱신 생략: {}", e.getMessage());
            }
        }

        List<Map<String, Object>> savedRows = root.jdbcTemplate().queryForList("""
                SELECT id,
                       prompt_code AS "templateCode",
                       prompt_name AS "templateName",
                       category AS "stageType",
                       COALESCE(model_override, '') AS "modelName",
                       temperature,
                       version,
                       system_prompt AS "systemPrompt",
                       user_prompt_template AS "userPromptTemplate",
                       status,
                       COALESCE(update_by, create_by) AS "updatedBy",
                       COALESCE(update_time, create_time) AS "updatedAt"
                FROM sys_prompt_template
                WHERE id = ? AND app_code = 'KKUMZ' AND del_flag = 0
                LIMIT 1
                """, id);
        if (savedRows.isEmpty()) {
            return Map.of("id", id);
        }
        Map<String, Object> saved = new LinkedHashMap<>(savedRows.get(0));
        String st = String.valueOf(saved.getOrDefault("stageType", "")).toUpperCase(Locale.ROOT);
        saved.put("forbiddenWords", loadStageForbiddenWordsMap().getOrDefault(st, List.of()));
        return saved;
    }

    void deleteAdminPromptTemplate(String promptId) {
        root.jdbcTemplate().update(
                "UPDATE sys_prompt_template SET del_flag = 1, update_time = CURRENT_TIMESTAMP WHERE id = ? AND app_code = 'KKUMZ'",
                promptId
        );
        SystemPromptService promptService = SystemPromptHolder.getActiveService();
        if (promptService != null) {
            try {
                promptService.refreshCache();
            } catch (Exception e) {
                log.debug("SystemPromptService 캐시 갱신 생략: {}", e.getMessage());
            }
        }
    }

    List<Map<String, Object>> listAdminSites(String siteType, String status, String keyword) {
        return listAdminSites(siteType, status, keyword, null);
    }

    private List<Map<String, Object>> listAdminSites(String siteType, String status, String keyword, Integer limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT s.id,
                       s.idea_id AS "ideaId",
                       s.site_slug AS "siteSlug",
                       s.site_name AS "siteName",
                       s.site_type AS "siteType",
                       s.category,
                       s.brand_slogan AS "brandSlogan",
                       s.logo_svg AS "logoSvg",
                       s.shop_site_id AS "shopSiteId",
                       s.cms_site_id AS "cmsSiteId",
                       s.deploy_mode AS "deployMode",
                       s.active_version AS "activeVersion",
                       s.published_version AS "publishedVersion",
                       s.published_at AS "publishedAt",
                       s.deployed_url AS "deployedUrl",
                       s.custom_domain AS "customDomain",
                       s.custom_domain_status AS "customDomainStatus",
                       s.ssl_status AS "sslStatus",
                       s.is_featured AS "isFeatured",
                       s.visibility,
                       s.like_count AS "likeCount",
                       s.comment_count AS "commentCount",
                       s.view_count AS "viewCount",
                       s.owner_username AS "ownerUsername",
                       s.owner_display_name AS "ownerDisplayName",
                       s.status,
                       s.created_at AS "createdAt",
                       s.updated_at AS "updatedAt"
                FROM kkumz_site s
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (siteType != null && !siteType.isBlank() && !"ALL".equalsIgnoreCase(siteType)) {
            sql.append(" AND s.site_type = ?");
            params.add(siteType.trim().toUpperCase(Locale.ROOT));
        }
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append(" AND s.status = ?");
            params.add(status.trim().toUpperCase(Locale.ROOT));
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (s.site_name ILIKE ? OR s.site_slug ILIKE ? OR s.brand_slogan ILIKE ?)");
            String kw = "%" + keyword.trim() + "%";
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }
        sql.append(" ORDER BY s.active_version DESC, s.like_count DESC, s.created_at DESC");
        if (limit != null && limit > 0) {
            sql.append(" LIMIT ").append(limit);
        }
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList(sql.toString(), params.toArray());
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> raw : rows) {
            Map<String, Object> item = new LinkedHashMap<>(raw);
            boolean isPub = root.accessMeta().isSiteLinkAccessible(item);
            int activeVer = item.get("activeVersion") instanceof Number n ? n.intValue() : 1;
            Integer pubVer = root.accessMeta().resolvePublishedVersion(item);
            item.put("isPublished", isPub);
            item.put("publishedVersion", pubVer);
            item.put("hasUnpublishedChanges", !isPub || (pubVer != null && activeVer > pubVer));
            list.add(item);
        }
        return list;
    }

    Map<String, Object> updateAdminSiteStatus(String siteId, UpdateSiteStatusRequest req) {
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteId);
        String resolvedId = String.valueOf(site.get("id"));
        String nextStatus = (req.getStatus() != null && !req.getStatus().isBlank())
                ? req.getStatus().trim().toUpperCase(Locale.ROOT)
                : String.valueOf(site.getOrDefault("status", "DRAFT")).toUpperCase(Locale.ROOT);
        String nextVis = (req.getVisibility() != null && !req.getVisibility().isBlank())
                ? req.getVisibility().trim().toUpperCase(Locale.ROOT)
                : String.valueOf(site.getOrDefault("visibility", "PRIVATE")).toUpperCase(Locale.ROOT);

        if (req.getStatus() != null && !req.getStatus().isBlank()) {
            root.jdbcTemplate().update("UPDATE kkumz_site SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                    nextStatus, resolvedId);
        }
        if (req.getVisibility() != null && !req.getVisibility().isBlank()) {
            root.jdbcTemplate().update("UPDATE kkumz_site SET visibility = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                    nextVis, resolvedId);
        }
        if ("PRIVATE".equals(nextVis) || "DRAFT".equals(nextStatus)) {
            root.jdbcTemplate().update("UPDATE kkumz_site SET published_version = NULL, updated_at = CURRENT_TIMESTAMP WHERE id = ?", resolvedId);
        } else if ("ACTIVE".equals(nextStatus) && Set.of("PUBLIC", "UNLISTED").contains(nextVis)) {
            root.jdbcTemplate().update("""
                    UPDATE kkumz_site
                    SET published_version = COALESCE(published_version, active_version),
                        published_at = COALESCE(published_at, CURRENT_TIMESTAMP),
                        updated_at = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """, resolvedId);
        }
        if (req.getIsFeatured() != null) {
            root.jdbcTemplate().update("UPDATE kkumz_site SET is_featured = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                    req.getIsFeatured(), resolvedId);
        }
        if (req.getCustomDomain() != null && !req.getCustomDomain().isBlank()) {
            root.jdbcTemplate().update("UPDATE kkumz_site SET custom_domain = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                    req.getCustomDomain().trim(), resolvedId);
        }
        return root.accessMeta().findSiteByIdOrSlug(resolvedId);
    }

    List<Map<String, Object>> listAdminBuilds(String status, String deployMode) {
        return listAdminBuilds(status, deployMode, null);
    }

    private List<Map<String, Object>> listAdminBuilds(String status, String deployMode, Integer limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT b.id,
                       b.site_id AS "siteId",
                       s.site_slug AS "siteSlug",
                       s.site_name AS "siteName",
                       b.release_id AS "releaseId",
                       COALESCE(r.version_no, s.active_version) AS "versionNo",
                       b.job_type AS "jobType",
                       b.deploy_mode AS "deployMode",
                       b.status,
                       b.duration_ms AS "durationMs",
                       b.error_summary AS "errorSummary",
                       b.ai_patch_applied AS "aiPatchApplied",
                       b.build_log AS "buildLog",
                       b.triggered_by AS "triggeredBy",
                       b.started_at AS "startedAt",
                       b.finished_at AS "finishedAt"
                FROM kkumz_build_job b
                JOIN kkumz_site s ON s.id = b.site_id
                LEFT JOIN kkumz_site_release r ON r.id = b.release_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append(" AND b.status = ?");
            params.add(status.trim().toUpperCase(Locale.ROOT));
        }
        if (deployMode != null && !deployMode.isBlank() && !"ALL".equalsIgnoreCase(deployMode)) {
            sql.append(" AND b.deploy_mode = ?");
            params.add(deployMode.trim().toUpperCase(Locale.ROOT));
        }
        sql.append(" ORDER BY b.started_at DESC");
        if (limit != null && limit > 0) {
            sql.append(" LIMIT ").append(limit);
        }
        return root.jdbcTemplate().queryForList(sql.toString(), params.toArray());
    }

    List<Map<String, Object>> listAdminCommunityProjects(String siteType, String keyword) {
        return getCommunityFeed(siteType, null, "POPULAR", keyword);
    }

    List<Map<String, Object>> listModerationReports(String status) {
        return listModerationReports(status, null);
    }

    private List<Map<String, Object>> listModerationReports(String status, Integer limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT r.id,
                       r.target_type AS "targetType",
                       r.target_id AS "targetId",
                       r.site_id AS "siteId",
                       s.site_slug AS "siteSlug",
                       s.site_name AS "siteName",
                       r.reporter_username AS "reporterUsername",
                       r.reason_category AS "reasonCategory",
                       r.reason_detail AS "reasonDetail",
                       r.status,
                       r.action_taken AS "actionTaken",
                       r.moderator_username AS "moderatorUsername",
                       r.ai_triage_json::text AS "aiTriageJson",
                       r.resolved_at AS "resolvedAt",
                       r.created_at AS "createdAt",
                       ROUND((EXTRACT(EPOCH FROM (COALESCE(r.resolved_at, CURRENT_TIMESTAMP) - r.created_at)) / 3600.0)::numeric, 1) AS "elapsedHours"
                FROM kkumz_moderation_report r
                JOIN kkumz_site s ON s.id = r.site_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append(" AND r.status = ?");
            params.add(status.trim().toUpperCase(Locale.ROOT));
        }
        sql.append(" ORDER BY CASE WHEN r.status = 'PENDING' THEN 0 ELSE 1 END, r.created_at DESC");
        if (limit != null && limit > 0) {
            sql.append(" LIMIT ").append(limit);
        }
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList(sql.toString(), params.toArray());
        List<Map<String, Object>> result = new ArrayList<>(rows.size());
        for (Map<String, Object> raw : rows) {
            Map<String, Object> item = new LinkedHashMap<>(raw);
            Object triageJson = item.remove("aiTriageJson");
            if (triageJson != null && !String.valueOf(triageJson).isBlank() && !"null".equalsIgnoreCase(String.valueOf(triageJson))) {
                item.put("aiTriage", parseJsonObject(String.valueOf(triageJson)));
            }
            double elapsed = item.get("elapsedHours") instanceof Number n ? n.doubleValue() : 0.0;
            double remaining = Math.round((24.0 - elapsed) * 10.0) / 10.0;
            String repStatus = String.valueOf(item.getOrDefault("status", "PENDING")).toUpperCase(Locale.ROOT);
            String slaStatus;
            if ("PENDING".equals(repStatus)) {
                slaStatus = elapsed > 24.0 ? "BREACHED" : (remaining <= 6.0 ? "AT_RISK" : "ON_TRACK");
            } else {
                slaStatus = elapsed <= 24.0 ? "COMPLETED_ON_TIME" : "COMPLETED_LATE";
            }
            item.put("elapsedHours", elapsed);
            item.put("remainingSlaHours", remaining);
            item.put("slaStatus", slaStatus);
            item.put("slaOverdue", "PENDING".equals(repStatus) && elapsed > 24.0);
            result.add(item);
        }
        return result;
    }

    Map<String, Object> getSyncInsightFunnelAnalytics() {
        Map<String, Object> dashboard = getAdminDashboardSummary();
        List<Map<String, Object>> eventsByType = List.of();
        List<Map<String, Object>> perSiteConversions = List.of();
        try {
            eventsByType = root.jdbcTemplate().queryForList("""
                    SELECT event_type AS "eventType",
                           COUNT(*) AS "eventCount",
                           COALESCE(SUM(amount_krw), 0)::bigint AS "totalAmountKrw"
                    FROM kkumz_site_conversion_event
                    WHERE occurred_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
                    GROUP BY event_type
                    ORDER BY "eventCount" DESC
                    """);
            perSiteConversions = root.jdbcTemplate().queryForList("""
                    SELECT s.site_slug AS "siteSlug",
                           s.site_name AS "siteName",
                           s.site_type AS "siteType",
                           COALESCE(SUM(CASE WHEN e.event_type IN ('ORDER_CREATED', 'ORDER_PAID') THEN 1 ELSE 0 END), 0)::int AS "orderCount",
                           COALESCE(SUM(CASE WHEN e.event_type = 'FORM_SUBMITTED' THEN 1 ELSE 0 END), 0)::int AS "formCount",
                           COALESCE(SUM(e.amount_krw), 0)::bigint AS "gmvKrw"
                    FROM kkumz_site s
                    LEFT JOIN kkumz_site_conversion_event e
                           ON e.site_id = s.id AND e.occurred_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
                    WHERE s.status = 'ACTIVE'
                    GROUP BY s.id, s.site_slug, s.site_name, s.site_type
                    ORDER BY "orderCount" DESC, "formCount" DESC
                    """);
        } catch (Exception ignored) {
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sourceService", "kkumz");
        out.put("syncInsightSchemaVersion", "1.0");
        out.put("studioConversionRate", dashboard.get("studioConversionRate"));
        out.put("multisiteActivityRate", dashboard.get("multisiteActivityRate"));
        out.put("studioFunnel", dashboard.get("studioFunnel"));
        out.put("eventsByType30d", eventsByType);
        out.put("perSiteConversions30d", perSiteConversions);
        return out;
    }

    Map<String, Object> createModerationReport(String siteIdOrSlug, CreateReportRequest req) {
        if (req == null || req.getReasonDetail() == null || req.getReasonDetail().isBlank()) {
            throw new IllegalArgumentException("신고 상세 사유(reasonDetail)를 입력해 주세요.");
        }
        String authUser = root.accessMeta().resolveCurrentUsernameFromRequest();
        String reporter = (authUser != null && !authUser.isBlank()) ? authUser : req.getReporterUsername();
        if (reporter == null || reporter.isBlank()) {
            if (root.accessMeta().isHttpRequestActive()) {
                throw new SecurityException("[401] 로그인이 필요한 기능입니다. 먼저 로그인해 주세요.");
            }
            throw new IllegalArgumentException("신고자 계정(reporterUsername)은 필수입니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        String siteName = String.valueOf(site.getOrDefault("siteName", siteIdOrSlug));
        String siteSlug = String.valueOf(site.getOrDefault("siteSlug", siteIdOrSlug));
        String targetType = (req.getTargetType() != null && !req.getTargetType().isBlank())
                ? req.getTargetType().trim().toUpperCase(Locale.ROOT)
                : "SITE";
        String targetId = (req.getTargetId() != null && !req.getTargetId().isBlank())
                ? req.getTargetId().trim()
                : siteId;
        String reasonCategory = req.getReasonCategory() != null && !req.getReasonCategory().isBlank()
                ? req.getReasonCategory().trim()
                : "SPAM_PROMOTION";
        String reasonDetail = req.getReasonDetail().trim();
        String reportId = "rep-" + UUID.randomUUID().toString().substring(0, 8);

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_moderation_report (
                    id, target_type, target_id, site_id, reporter_username, reason_category, reason_detail, status, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING', CURRENT_TIMESTAMP)
                """,
                reportId,
                targetType, targetId, siteId,
                reporter.trim(),
                reasonCategory,
                reasonDetail
        );

        // 비동기 자문용 LLM 사전 심사(Pre-Triage) — 절대 자동 사이트 정지를 수행하지 않음
        if (root.ensureAiGateway().isGatewayConfigured()) {
            CompletableFuture.runAsync(() -> {
                try {
                    triageModerationReport(reportId, targetType, siteName, siteSlug, reasonCategory, reasonDetail);
                } catch (Exception e) {
                    log.warn("[KkumzModeration] 비동기 LLM 사전 심사 실패 (reportId={}): {}", reportId, e.getMessage());
                }
            }, MODERATION_TRIAGE_EXECUTOR);
        }

        return Map.of("id", reportId, "siteId", siteId, "status", "PENDING");
    }

    /**
     * 접수된 신고에 대해 LLM({@code KKUMZ_MODERATION_TRIAGE}) 사전 심사 자문 결과를 생성·저장합니다.
     * 자문 전용(advisory only)이며 사이트 상태를 변경하지 않습니다.
     */
    Map<String, Object> triageModerationReport(
            String reportId,
            String targetType,
            String siteName,
            String siteSlug,
            String reasonCategory,
            String reasonDetail
    ) {
        String rawJson = root.ensureAiGateway().executePromptByCode(
                "KKUMZ_MODERATION_TRIAGE",
                Map.of(
                        "targetType", targetType != null ? targetType : "SITE",
                        "siteName", siteName != null ? siteName : "",
                        "siteSlug", siteSlug != null ? siteSlug : "",
                        "reasonCategory", reasonCategory != null ? reasonCategory : "",
                        "reasonDetail", reasonDetail != null ? reasonDetail : ""
                )
        );
        Map<String, Object> parsed = parseJsonObject(rawJson);
        if (parsed.isEmpty()) {
            throw new IllegalStateException("KKUMZ_MODERATION_TRIAGE LLM 응답이 유효한 JSON 객체가 아닙니다.");
        }
        String severity = String.valueOf(parsed.getOrDefault("severity", "")).trim().toUpperCase(Locale.ROOT);
        String recommendedAction = String.valueOf(parsed.getOrDefault("recommendedAction", "")).trim().toUpperCase(Locale.ROOT);
        String rationale = String.valueOf(parsed.getOrDefault("rationale", "")).trim();
        Object rawViolations = parsed.get("policyViolations");
        Object rawConfidence = parsed.get("confidence");

        if (!VALID_TRIAGE_SEVERITIES.contains(severity)) {
            throw new IllegalStateException("KKUMZ_MODERATION_TRIAGE 응답의 severity가 유효하지 않습니다: " + severity);
        }
        if (!VALID_TRIAGE_ACTIONS.contains(recommendedAction)) {
            throw new IllegalStateException("KKUMZ_MODERATION_TRIAGE 응답의 recommendedAction이 유효하지 않습니다: " + recommendedAction);
        }
        if (!(rawViolations instanceof List<?>)) {
            throw new IllegalStateException("KKUMZ_MODERATION_TRIAGE 응답에 policyViolations 배열이 누락되었습니다.");
        }
        if (!(rawConfidence instanceof Number confNum) || confNum.doubleValue() < 0.0 || confNum.doubleValue() > 1.0) {
            throw new IllegalStateException("KKUMZ_MODERATION_TRIAGE 응답의 confidence 값이 유효하지 않습니다: " + rawConfidence);
        }
        if (rationale.isBlank()) {
            throw new IllegalStateException("KKUMZ_MODERATION_TRIAGE 응답에 rationale이 비어 있습니다.");
        }

        List<String> policyViolations = ((List<?>) rawViolations).stream()
                .filter(v -> v != null && !String.valueOf(v).isBlank())
                .map(v -> String.valueOf(v).trim())
                .toList();

        Map<String, Object> triage = new LinkedHashMap<>();
        triage.put("advisoryOnly", true);
        triage.put("severity", severity);
        triage.put("policyViolations", policyViolations);
        triage.put("recommendedAction", recommendedAction);
        triage.put("confidence", confNum.doubleValue());
        triage.put("rationale", rationale);

        root.jdbcTemplate().update(
                "UPDATE kkumz_moderation_report SET ai_triage_json = ?::jsonb WHERE id = ?",
                toJson(triage), reportId
        );
        return triage;
    }

    List<Map<String, Object>> resolveModerationReport(String reportId, ResolveReportRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("신고 심사 요청 정보(req)는 필수입니다.");
        }
        String status = (req.getStatus() != null && !req.getStatus().isBlank())
                ? req.getStatus().trim().toUpperCase(Locale.ROOT)
                : "RESOLVED";
        String actionTaken = (req.getActionTaken() != null && !req.getActionTaken().isBlank())
                ? req.getActionTaken().trim()
                : "모더레이터 심사 완료";
        String authUser = root.accessMeta().resolveCurrentUsernameFromRequest();
        String moderator = (authUser != null && !authUser.isBlank())
                ? authUser
                : (req.getModeratorUsername() != null && !req.getModeratorUsername().isBlank()
                ? req.getModeratorUsername().trim()
                : null);
        if (moderator == null || moderator.isBlank()) {
            throw new IllegalArgumentException("모더레이터 계정(moderatorUsername)은 필수입니다.");
        }

        root.jdbcTemplate().update("""
                UPDATE kkumz_moderation_report
                SET status = ?, action_taken = ?, moderator_username = ?, resolved_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                status, actionTaken, moderator, reportId
        );

        // 사이트 정지는 자유 텍스트 추측 금지 — 오직 명시적 구조화 플래그(suspendSite=true) 또는 actionCode=SUSPEND_SITE일 때만 수행
        boolean shouldSuspend = Boolean.TRUE.equals(req.getSuspendSite())
                || "SUSPEND_SITE".equalsIgnoreCase(req.getActionCode());
        if (shouldSuspend) {
            root.jdbcTemplate().update("""
                    UPDATE kkumz_site SET status = 'SUSPENDED', updated_at = CURRENT_TIMESTAMP
                    WHERE id = (SELECT site_id FROM kkumz_moderation_report WHERE id = ?)
                    """, reportId);
        }

        return listModerationReports(null);
    }

    List<Map<String, Object>> listAdminApiKeys(String direction, String serviceCode, String status, String keyword) {
        StringBuilder sql = new StringBuilder("""
                SELECT id,
                       key_name AS "keyName",
                       direction,
                       service_code AS "serviceCode",
                       base_url AS "baseUrl",
                       access_key AS "accessKey",
                       secret_key AS "secretKey",
                       scopes_json::text AS "scopesJson",
                       rate_limit_rpm AS "rateLimitPerMin",
                       status,
                       last_used_at AS "lastUsedAt",
                       call_count AS "callCount",
                       expires_at AS "expiresAt",
                       description,
                       created_by AS "createdBy",
                       created_at AS "createdAt",
                       updated_at AS "updatedAt"
                FROM kkumz_api_access_key
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (direction != null && !direction.isBlank() && !"ALL".equalsIgnoreCase(direction)) {
            sql.append(" AND direction = ?");
            params.add(direction.trim().toUpperCase(Locale.ROOT));
        }
        if (serviceCode != null && !serviceCode.isBlank() && !"ALL".equalsIgnoreCase(serviceCode)) {
            sql.append(" AND service_code = ?");
            params.add(serviceCode.trim().toUpperCase(Locale.ROOT));
        }
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append(" AND status = ?");
            params.add(status.trim().toUpperCase(Locale.ROOT));
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (key_name ILIKE ? OR access_key ILIKE ? OR description ILIKE ?)");
            String kw = "%" + keyword.trim() + "%";
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }
        sql.append(" ORDER BY CASE WHEN direction = 'OUTBOUND' THEN 0 ELSE 1 END, created_at ASC");

        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList(sql.toString(), params.toArray());
        List<Map<String, Object>> sanitized = new ArrayList<>(rows.size());
        for (Map<String, Object> raw : rows) {
            sanitized.add(toPublicApiKeyRow(raw));
        }
        return sanitized;
    }

    Map<String, Object> saveAdminApiKey(SaveApiAccessKeyRequest req) {
        if (req == null || req.getKeyName() == null || req.getKeyName().isBlank()) {
            throw new IllegalArgumentException("액세스 키 명칭(keyName)은 필수입니다.");
        }
        String direction = (req.getDirection() != null && !req.getDirection().isBlank())
                ? req.getDirection().trim().toUpperCase(Locale.ROOT)
                : "INBOUND";
        String serviceCode = (req.getServiceCode() != null && !req.getServiceCode().isBlank())
                ? req.getServiceCode().trim().toUpperCase(Locale.ROOT)
                : "";
        if (serviceCode.isBlank()) {
            throw new IllegalArgumentException("연동 서비스 코드(serviceCode)는 필수입니다.");
        }
        String status = (req.getStatus() != null && !req.getStatus().isBlank())
                ? req.getStatus().trim().toUpperCase(Locale.ROOT)
                : "ACTIVE";
        int rateLimit = (req.getRateLimitPerMin() != null && req.getRateLimitPerMin() > 0)
                ? req.getRateLimitPerMin()
                : SystemConfigHolder.getInt("kkumz.policy.default-rate-limit-rpm", 600);

        SyncServiceApiClient.ServiceRegistryEntry outboundEntry = null;
        if ("OUTBOUND".equals(direction)) {
            outboundEntry = resolveOutboundRegistryEntry(serviceCode);
        }

        List<String> scopes;
        if (req.getScopes() != null && !req.getScopes().isEmpty()) {
            scopes = req.getScopes();
        } else if (outboundEntry != null && !outboundEntry.getDefaultOutboundScopes().isEmpty()) {
            scopes = outboundEntry.getDefaultOutboundScopes();
        } else {
            scopes = List.of("kkumz:idea:read", "kkumz:site:read", "kkumz:site:deploy");
        }
        String scopesJson = toJson(scopes);
        String baseUrl = req.getBaseUrl() != null ? req.getBaseUrl().trim() : "";
        if (baseUrl.isEmpty() && outboundEntry != null && root.syncServiceApiClient() != null) {
            baseUrl = root.syncServiceApiClient().resolveConfiguredBaseUrl(serviceCode);
        }
        String description = req.getDescription() != null ? req.getDescription().trim() : "";
        String createdBy = (req.getCreatedBy() != null && !req.getCreatedBy().isBlank()) ? req.getCreatedBy().trim() : "admin";

        String keyPrefix = outboundEntry != null ? outboundEntry.getKeyPrefix() : "ak_kkumz_";
        String secretPrefix = outboundEntry != null ? outboundEntry.getSecretPrefix() : "sk_kkumz_";

        String id;
        String finalAccessKey;
        String finalSecretKey;
        boolean newlyIssuedSecret = false;

        if (req.getId() != null && !req.getId().isBlank()) {
            id = req.getId().trim();
            List<Map<String, Object>> existing = root.jdbcTemplate().queryForList(
                    "SELECT access_key, secret_key FROM kkumz_api_access_key WHERE id = ?", id
            );
            if (existing.isEmpty()) {
                throw new IllegalArgumentException("존재하지 않는 API 액세스 키 ID입니다: " + id);
            }
            finalAccessKey = (req.getAccessKey() != null && !req.getAccessKey().isBlank())
                    ? req.getAccessKey().trim()
                    : String.valueOf(existing.get(0).get("access_key"));
            if (req.getSecretKey() != null && !req.getSecretKey().isBlank() && !req.getSecretKey().contains("****")) {
                finalSecretKey = req.getSecretKey().trim();
            } else {
                finalSecretKey = String.valueOf(existing.get(0).get("secret_key"));
            }

            root.jdbcTemplate().update("""
                    UPDATE kkumz_api_access_key
                    SET key_name = ?,
                        direction = ?,
                        service_code = ?,
                        base_url = ?,
                        access_key = ?,
                        secret_key = ?,
                        scopes_json = ?::jsonb,
                        rate_limit_rpm = ?,
                        status = ?,
                        description = ?,
                        updated_at = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """,
                    req.getKeyName().trim(), direction, serviceCode, baseUrl,
                    finalAccessKey, finalSecretKey, scopesJson, rateLimit, status, description, id
            );
        } else {
            id = "ak-kkumz-" + UUID.randomUUID().toString().substring(0, 8);
            finalAccessKey = (req.getAccessKey() != null && !req.getAccessKey().isBlank())
                    ? req.getAccessKey().trim()
                    : keyPrefix + UUID.randomUUID().toString().replace("-", "").substring(0, 18);
            finalSecretKey = (req.getSecretKey() != null && !req.getSecretKey().isBlank())
                    ? req.getSecretKey().trim()
                    : secretPrefix + UUID.randomUUID().toString().replace("-", "").substring(0, 26);
            newlyIssuedSecret = true;

            root.jdbcTemplate().update("""
                    INSERT INTO kkumz_api_access_key (
                        id, key_name, direction, service_code, base_url, access_key, secret_key,
                        scopes_json, rate_limit_rpm, status, call_count, expires_at, description, created_by, created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, 0, CURRENT_TIMESTAMP + INTERVAL '365 days', ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """,
                    id, req.getKeyName().trim(), direction, serviceCode, baseUrl,
                    finalAccessKey, finalSecretKey, scopesJson, rateLimit, status, description, createdBy
            );
        }

        Map<String, Object> saved = getAdminApiKeyById(id);
        if (newlyIssuedSecret) {
            saved.put("issuedSecretKey", finalSecretKey);
        }
        return saved;
    }

    Map<String, Object> rotateAdminApiKey(String keyId) {
        Map<String, Object> existing = findRawAdminApiKeyById(keyId);
        String direction = String.valueOf(existing.get("direction"));
        String serviceCode = String.valueOf(existing.get("serviceCode"));

        String secretPrefix = "OUTBOUND".equalsIgnoreCase(direction)
                ? resolveOutboundRegistryEntry(serviceCode).getSecretPrefix()
                : "sk_kkumz_";
        String rotatedSecret = secretPrefix + UUID.randomUUID().toString().replace("-", "").substring(0, 26);

        root.jdbcTemplate().update(
                "UPDATE kkumz_api_access_key SET secret_key = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                rotatedSecret, keyId
        );

        Map<String, Object> updated = getAdminApiKeyById(keyId);
        updated.put("issuedSecretKey", rotatedSecret);
        return updated;
    }

    Map<String, Object> updateAdminApiKeyStatus(String keyId, String status) {
        findRawAdminApiKeyById(keyId);
        String normalized = (status != null && !status.isBlank()) ? status.trim().toUpperCase(Locale.ROOT) : "ACTIVE";
        root.jdbcTemplate().update(
                "UPDATE kkumz_api_access_key SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                normalized, keyId
        );
        return getAdminApiKeyById(keyId);
    }

    Map<String, Object> verifyAdminApiKey(String keyId) {
        long startNs = System.nanoTime();
        Map<String, Object> rawKeyRow = findRawAdminApiKeyById(keyId);
        String direction = String.valueOf(rawKeyRow.get("direction"));
        String serviceCode = String.valueOf(rawKeyRow.get("serviceCode"));
        String baseUrl = rawKeyRow.get("baseUrl") != null ? String.valueOf(rawKeyRow.get("baseUrl")) : "";
        String accessKey = String.valueOf(rawKeyRow.get("accessKey"));
        String secretKey = String.valueOf(rawKeyRow.get("secretKey"));
        String status = String.valueOf(rawKeyRow.get("status"));

        if (!"ACTIVE".equalsIgnoreCase(status)) {
            Map<String, Object> inactiveRes = new LinkedHashMap<>();
            inactiveRes.put("keyId", keyId);
            inactiveRes.put("verified", false);
            inactiveRes.put("serviceCode", serviceCode);
            inactiveRes.put("direction", direction);
            inactiveRes.put("latencyMs", Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L));
            inactiveRes.put("message", "비활성화(REVOKED) 상태인 액세스 키입니다.");
            return inactiveRes;
        }

        if ("OUTBOUND".equalsIgnoreCase(direction)) {
            SyncServiceApiClient apiClient = root.syncServiceApiClient();
            if (apiClient == null) {
                throw new IllegalStateException("외부 서비스 연동 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
            }
            Map<String, Object> remoteCheck = apiClient.verifyServiceConnection(
                    serviceCode, baseUrl, accessKey, secretKey, keyId
            );
            remoteCheck.put("keyId", keyId);
            remoteCheck.put("keyName", rawKeyRow.get("keyName"));
            remoteCheck.put("direction", direction);
            remoteCheck.put("updatedKey", getAdminApiKeyById(keyId));
            return remoteCheck;
        }

        root.jdbcTemplate().update(
                "UPDATE kkumz_api_access_key SET last_used_at = NOW(), call_count = COALESCE(call_count, 0) + 1 WHERE id = ?",
                keyId
        );
        long measuredLatencyMs = Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L);
        Map<String, Object> inboundRes = new LinkedHashMap<>();
        inboundRes.put("keyId", keyId);
        inboundRes.put("keyName", rawKeyRow.get("keyName"));
        inboundRes.put("direction", direction);
        inboundRes.put("serviceCode", serviceCode);
        inboundRes.put("accessKey", accessKey);
        inboundRes.put("verified", true);
        inboundRes.put("latencyMs", measuredLatencyMs);
        inboundRes.put("message", "Kkumz 인바운드 API 액세스 키 유효성 및 스코프 검증 완료");
        inboundRes.put("updatedKey", getAdminApiKeyById(keyId));
        return inboundRes;
    }

    void deleteAdminApiKey(String keyId) {
        root.jdbcTemplate().update("DELETE FROM kkumz_api_access_key WHERE id = ?", keyId);
    }

    /**
     * 로그인 창작자의 소유·협업 사이트별 런칭 준비도, 30일 실전 전환 지표, 대기 팀 지원자를 단일 배치로 집계합니다.
     */
    Map<String, Object> getWorkspaceSummary() {
        String actor = root.accessMeta().resolveCurrentUsernameFromRequest();
        if (actor == null || actor.isBlank()) {
            throw new SecurityException("[401] 워크스페이스 요약 조회를 위해 로그인이 필요합니다.");
        }

        List<Map<String, Object>> sites = root.jdbcTemplate().queryForList("""
                SELECT DISTINCT
                       s.id,
                       s.site_slug AS "siteSlug",
                       s.site_name AS "siteName",
                       s.site_type AS "siteType",
                       s.status,
                       s.visibility,
                       s.custom_domain AS "customDomain",
                       s.custom_domain_status AS "customDomainStatus",
                       s.ssl_status AS "sslStatus"
                FROM kkumz_site s
                LEFT JOIN kkumz_team_member tm
                  ON tm.site_id = s.id AND LOWER(tm.username) = LOWER(?) AND tm.status = 'ACTIVE'
                WHERE LOWER(s.owner_username) = LOWER(?)
                   OR tm.member_role IN ('OWNER', 'EDITOR', 'DEVELOPER', 'MD')
                ORDER BY s.site_slug ASC
                """, actor, actor);

        Map<String, Map<String, Object>> conversionBySiteId = new LinkedHashMap<>();
        List<Map<String, Object>> convRows = root.jdbcTemplate().queryForList("""
                SELECT site_id AS "siteId",
                       COUNT(*) FILTER (WHERE event_type IN ('ORDER_CREATED', 'ORDER_PAID'))::int AS "monthlyOrderCount",
                       COUNT(*) FILTER (WHERE event_type = 'FORM_SUBMITTED')::int AS "monthlyFormCount",
                       COALESCE(SUM(amount_krw) FILTER (WHERE event_type = 'ORDER_PAID'), 0)::bigint AS "monthlyRevenueKrw"
                FROM kkumz_site_conversion_event
                WHERE occurred_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
                GROUP BY site_id
                """);
        for (Map<String, Object> row : convRows) {
            if (row.get("siteId") != null) {
                conversionBySiteId.put(String.valueOf(row.get("siteId")), row);
            }
        }

        Map<String, Integer> formSubsBySiteId = new LinkedHashMap<>();
        List<Map<String, Object>> formSubRows = root.jdbcTemplate().queryForList("""
                SELECT site_id AS "siteId",
                       COUNT(*)::int AS "formSubCount"
                FROM kkumz_form_submission
                WHERE submitted_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
                GROUP BY site_id
                """);
        for (Map<String, Object> row : formSubRows) {
            if (row.get("siteId") != null) {
                formSubsBySiteId.put(String.valueOf(row.get("siteId")), toIntMetric(row, "formSubCount"));
            }
        }

        Map<String, Object> siteMetrics = new LinkedHashMap<>();
        int totalMonthlyOrders = 0;
        int totalMonthlyForms = 0;
        long totalMonthlyRevenueKrw = 0L;
        int readinessSum = 0;

        for (Map<String, Object> site : sites) {
            String siteId = String.valueOf(site.get("id"));
            String siteSlug = String.valueOf(site.get("siteSlug"));
            Map<String, Object> readiness = root.buildDeploy().getSiteLaunchReadiness(siteSlug);
            Map<String, Object> conv = conversionBySiteId.getOrDefault(siteId, Map.of());
            int orders = toIntMetric(conv, "monthlyOrderCount");
            int forms = Math.max(toIntMetric(conv, "monthlyFormCount"), formSubsBySiteId.getOrDefault(siteId, 0));
            long revenue = conv.get("monthlyRevenueKrw") instanceof Number n ? n.longValue() : 0L;
            int score = toIntMetric(readiness, "score");

            totalMonthlyOrders += orders;
            totalMonthlyForms += forms;
            totalMonthlyRevenueKrw += revenue;
            readinessSum += score;

            Map<String, Object> metric = new LinkedHashMap<>();
            metric.put("siteId", siteId);
            metric.put("siteSlug", siteSlug);
            metric.put("readinessScore", score);
            metric.put("readinessGrade", readiness.getOrDefault("grade", "NEEDS_WORK"));
            metric.put("readyToLaunch", Boolean.TRUE.equals(readiness.get("readyToLaunch")));
            metric.put("nextAction", readiness.get("nextAction"));
            metric.put("monthlyOrderCount", orders);
            metric.put("monthlyFormCount", forms);
            metric.put("monthlyConversions", orders + forms);
            metric.put("monthlyRevenueKrw", revenue);
            metric.put("customDomainStatus", site.getOrDefault("customDomainStatus", "UNCONFIGURED"));
            metric.put("sslStatus", site.getOrDefault("sslStatus", "NONE"));
            siteMetrics.put(siteSlug, metric);
        }

        List<Map<String, Object>> pendingApplicants = root.jdbcTemplate().queryForList("""
                SELECT DISTINCT
                       m.id,
                       m.site_id AS "siteId",
                       s.site_slug AS "siteSlug",
                       s.site_name AS "siteName",
                       m.recruit_id AS "recruitId",
                       m.username,
                       m.display_name AS "displayName",
                       m.member_role AS "memberRole",
                       m.position_role AS "positionRole",
                       m.join_type AS "joinType",
                       m.application_message AS "applicationMessage",
                       m.status,
                       m.joined_at AS "joinedAt"
                FROM kkumz_team_member m
                JOIN kkumz_site s ON s.id = m.site_id
                LEFT JOIN kkumz_team_member own
                  ON own.site_id = s.id AND LOWER(own.username) = LOWER(?) AND own.status = 'ACTIVE'
                WHERE m.status IN ('PENDING', 'APPLIED')
                  AND (LOWER(s.owner_username) = LOWER(?) OR own.member_role IN ('OWNER', 'EDITOR', 'DEVELOPER', 'MD'))
                ORDER BY m.joined_at DESC
                LIMIT 50
                """, actor, actor);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("username", actor);
        result.put("managedSiteCount", sites.size());
        result.put("avgReadinessScore", sites.isEmpty() ? 0 : Math.round((double) readinessSum / sites.size()));
        result.put("totalMonthlyOrders", totalMonthlyOrders);
        result.put("totalMonthlyForms", totalMonthlyForms);
        result.put("totalMonthlyConversions", totalMonthlyOrders + totalMonthlyForms);
        result.put("totalMonthlyRevenueKrw", totalMonthlyRevenueKrw);
        result.put("siteMetrics", siteMetrics);
        result.put("pendingApplicants", pendingApplicants);
        return result;
    }

    private SyncServiceApiClient.ServiceRegistryEntry resolveOutboundRegistryEntry(String serviceCode) {
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("외부 서비스 레지스트리 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
        }
        return apiClient.resolveServiceRegistryEntry(serviceCode);
    }

    private Map<String, Object> getAdminApiKeyById(String keyId) {
        return toPublicApiKeyRow(findRawAdminApiKeyById(keyId));
    }

    private Map<String, Object> findRawAdminApiKeyById(String keyId) {
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id,
                       key_name AS "keyName",
                       direction,
                       service_code AS "serviceCode",
                       base_url AS "baseUrl",
                       access_key AS "accessKey",
                       secret_key AS "secretKey",
                       scopes_json::text AS "scopesJson",
                       rate_limit_rpm AS "rateLimitPerMin",
                       status,
                       last_used_at AS "lastUsedAt",
                       call_count AS "callCount",
                       expires_at AS "expiresAt",
                       description,
                       created_by AS "createdBy",
                       created_at AS "createdAt",
                       updated_at AS "updatedAt"
                FROM kkumz_api_access_key
                WHERE id = ?
                LIMIT 1
                """, keyId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("존재하지 않는 API 액세스 키입니다: " + keyId);
        }
        Map<String, Object> row = new LinkedHashMap<>(rows.get(0));
        row.put("scopes", parseJsonList(String.valueOf(row.remove("scopesJson"))));
        return row;
    }

    private Map<String, Object> toPublicApiKeyRow(Map<String, Object> raw) {
        Map<String, Object> copy = new LinkedHashMap<>(raw);
        if (copy.containsKey("scopesJson")) {
            copy.put("scopes", parseJsonList(String.valueOf(copy.remove("scopesJson"))));
        }
        Object rawSecret = copy.get("secretKey");
        copy.put("secretKey", maskSecretKey(rawSecret != null ? String.valueOf(rawSecret) : null));
        return copy;
    }

    static String maskSecretKey(String secret) {
        if (secret == null || secret.isBlank()) {
            return "********";
        }
        String trimmed = secret.trim();
        if (trimmed.length() <= 10) {
            return "********";
        }
        return trimmed.substring(0, 6) + "****" + trimmed.substring(trimmed.length() - 4);
    }
}
