package com.empasy.sync.kkumz.system;

import cn.hutool.crypto.digest.BCrypt;
import com.empasy.sync.core.common.config.SystemConfigHolder;
import com.empasy.sync.core.common.util.JwtUtil;
import com.empasy.sync.core.i18n.I18nJsonResolver;
import com.empasy.sync.core.i18n.SyncLocaleConstants;
import com.empasy.sync.core.i18n.SyncLocaleContext;
import com.empasy.sync.core.i18n.SyncMessageResolver;
import com.empasy.sync.kkumz.config.AuthCaptchaPolicy;
import com.empasy.sync.kkumz.system.KkumzSystemDTO.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Kkumz 시스템 인가(RBAC 동적 라우팅 메뉴 트리), 인증 및 사용자·역할·메뉴·공통코드 관리 서비스
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkumzSystemService {

    private static final String REDIS_SESSION_PREFIX = "kkumz:auth:session:";

    private final JdbcTemplate jdbcTemplate;
    private final AuthCaptchaPolicy authCaptchaPolicy;
    private final KkumzCaptchaService captchaService;
    private final Optional<StringRedisTemplate> stringRedisTemplate;

    private String normalizeUsername(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("common.param.missing"));
        }
        return raw.trim();
    }

    public static String issueSignedToken(String username, List<String> roleCodes) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("토큰 발급 대상 사용자명이 비어 있습니다.");
        }
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("username", username.trim());
        claims.put("roles", roleCodes != null ? roleCodes : List.of());
        return JwtUtil.generateToken(username.trim(), null, JwtUtil.EXPIRE_TIME, claims);
    }

    public static String extractRawToken(String xAccessToken, String authorization) {
        String rawToken = (xAccessToken != null && !xAccessToken.isBlank()) ? xAccessToken.trim() : authorization;
        if (rawToken == null || rawToken.isBlank()) {
            return null;
        }
        rawToken = rawToken.trim();
        if (rawToken.regionMatches(true, 0, "Bearer ", 0, 7)) {
            rawToken = rawToken.substring(7).trim();
        }
        if (rawToken.isEmpty() || rawToken.chars().filter(ch -> ch == '.').count() != 2) {
            return null;
        }
        return rawToken;
    }

    public static String extractUsernameFromToken(String xAccessToken, String authorization) {
        String rawToken = extractRawToken(xAccessToken, authorization);
        if (rawToken == null) {
            return null;
        }
        String verifiedSubject = JwtUtil.getUsername(rawToken, null);
        return (verifiedSubject != null && !verifiedSubject.isBlank()) ? verifiedSubject.trim() : null;
    }

    public static String computeTokenHash(String rawToken) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private String sessionKey(String rawToken) {
        return REDIS_SESSION_PREFIX + computeTokenHash(rawToken);
    }

    private long resolveJwtExpireMs() {
        long configured = SystemConfigHolder.getLong("kkumz.security.jwt-expire-ms", JwtUtil.EXPIRE_TIME);
        return configured > 0 ? configured : JwtUtil.EXPIRE_TIME;
    }

    private void persistRedisSession(String rawToken, String username) {
        if (stringRedisTemplate == null || stringRedisTemplate.isEmpty() || rawToken == null || rawToken.isBlank()) {
            return;
        }
        stringRedisTemplate.get().opsForValue()
                .set(sessionKey(rawToken), username, Duration.ofMillis(resolveJwtExpireMs()));
    }

    public void logout(String xAccessToken, String authorization) {
        String rawToken = extractRawToken(xAccessToken, authorization);
        if (rawToken == null || stringRedisTemplate == null || stringRedisTemplate.isEmpty()) {
            return;
        }
        stringRedisTemplate.get().delete(sessionKey(rawToken));
    }

    public boolean isSessionRevoked(String xAccessToken, String authorization) {
        String rawToken = extractRawToken(xAccessToken, authorization);
        if (rawToken == null) {
            return true;
        }
        if (stringRedisTemplate == null || stringRedisTemplate.isEmpty()) {
            return false;
        }
        return !Boolean.TRUE.equals(stringRedisTemplate.get().hasKey(sessionKey(rawToken)));
    }

    public boolean isAdminUser(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        try {
            Integer cnt = jdbcTemplate.queryForObject("""
                    SELECT COUNT(*)
                    FROM sys_user_role ur
                    JOIN sys_user u ON u.id = ur.user_id
                    JOIN sys_role r ON r.id = ur.role_id
                    WHERE LOWER(u.username) = LOWER(?) AND u.del_flag = 0
                      AND (r.id = 'role_admin' OR UPPER(r.role_code) IN ('ROLE_ADMIN', 'ADMIN'))
                    """, Integer.class, username.trim());
            return cnt != null && cnt > 0;
        } catch (Exception e) {
            log.warn("관리자 역할 검증 조회 실패: username={}, err={}", username, e.getMessage());
            return false;
        }
    }

    public boolean isModeratorOrAdminUser(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        try {
            Integer cnt = jdbcTemplate.queryForObject("""
                    SELECT COUNT(*)
                    FROM sys_user_role ur
                    JOIN sys_user u ON u.id = ur.user_id
                    JOIN sys_role r ON r.id = ur.role_id
                    WHERE LOWER(u.username) = LOWER(?) AND u.del_flag = 0
                      AND (r.id IN ('role_admin', 'role_moderator')
                           OR UPPER(r.role_code) IN ('ROLE_ADMIN', 'ADMIN', 'ROLE_MODERATOR', 'MODERATOR'))
                    """, Integer.class, username.trim());
            return cnt != null && cnt > 0;
        } catch (Exception e) {
            log.warn("심사자/관리자 역할 검증 조회 실패: username={}, err={}", username, e.getMessage());
            return false;
        }
    }

    @Transactional
    public Map<String, Object> register(RegisterRequest req) {
        if (req == null || req.getUsername() == null || req.getUsername().isBlank()) {
            throw new IllegalArgumentException("가입할 아이디(username)를 입력해 주세요.");
        }
        String username = req.getUsername().trim();
        if (username.length() < 3 || username.length() > 32 || !username.matches("^[a-zA-Z0-9._-]+$")) {
            throw new IllegalArgumentException("아이디는 영문, 숫자, 마침표(.), 밑줄(_), 하이픈(-) 조합 3~32자로 입력해 주세요.");
        }
        if (req.getPassword() == null || req.getPassword().trim().length() < 6) {
            throw new IllegalArgumentException("비밀번호는 6자 이상 입력해 주세요.");
        }
        if (req.getRealname() == null || req.getRealname().isBlank()) {
            throw new IllegalArgumentException("이름(또는 메이커 활동명)을 입력해 주세요.");
        }
        String realname = req.getRealname().trim();

        Integer dupCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE LOWER(username) = LOWER(?) AND del_flag = 0",
                Integer.class,
                username
        );
        if (dupCount != null && dupCount > 0) {
            throw new IllegalArgumentException("이미 사용 중인 아이디입니다: " + username);
        }

        String userId = "u_kkumz_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String hashedPw = BCrypt.hashpw(req.getPassword().trim(), BCrypt.gensalt(10));
        String salt = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String email = (req.getEmail() != null && !req.getEmail().isBlank())
                ? req.getEmail().trim()
                : username + "@kkumz.kr";
        String phone = (req.getPhone() != null && !req.getPhone().isBlank())
                ? req.getPhone().trim()
                : null;

        jdbcTemplate.update(
                "INSERT INTO sys_user (id, username, realname, password, salt, email, phone, org_code, status, del_flag, create_by, create_time) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, 'KKUMZ_CREATORS', 1, 0, ?, CURRENT_TIMESTAMP)",
                userId, username, realname, hashedPw, salt, email, phone, username
        );

        String requestedRole = req.getRoleCode() != null ? req.getRoleCode().trim().toUpperCase() : "ROLE_CREATOR";
        String roleId = "ROLE_DEVELOPER".equals(requestedRole) ? "role_developer" : "role_creator";
        Integer roleExists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role WHERE id = ?",
                Integer.class,
                roleId
        );
        if (roleExists != null && roleExists > 0) {
            jdbcTemplate.update(
                    "INSERT INTO sys_user_role (id, user_id, role_id) VALUES (?, ?, ?)",
                    "sur_kkumz_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8),
                    userId,
                    roleId
            );
        }

        return buildAuthSessionPayload(userId, username);
    }

    public Map<String, Object> login(LoginRequest req) {
        if (req == null || req.getUsername() == null || req.getUsername().isBlank()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("common.param.missing"));
        }
        if (req.getPassword() == null || req.getPassword().isBlank()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("common.param.missing"));
        }
        String username = normalizeUsername(req.getUsername());
        if (captchaService.isLoginLocked(username)) {
            throw new IllegalArgumentException("이 사용자는 로그인에 여러 번 실패했습니다. 10분 후에 다시 로그인해 주세요.");
        }
        if (authCaptchaPolicy.isCaptchaEnabled()) {
            if (req.getCaptcha() == null || req.getCaptcha().isBlank()) {
                throw new IllegalArgumentException("보안문자를 입력해 주세요.");
            }
            if (!captchaService.verifyAndConsumeCaptcha(req.getCheckKey(), req.getCaptcha())) {
                throw new IllegalArgumentException("보안문자가 일치하지 않거나 만료되었습니다.");
            }
        }
        List<Map<String, Object>> users = jdbcTemplate.queryForList(
                "SELECT id, username, realname, password, avatar, email, phone, org_code AS \"orgCode\", status, preferred_locale AS \"preferredLocale\" " +
                "FROM sys_user WHERE username = ? AND del_flag = 0 LIMIT 1",
                username
        );
        if (users.isEmpty()) {
            captchaService.recordLoginFailure(username);
            throw new IllegalArgumentException(SyncMessageResolver.resolve("auth.invalid.credentials"));
        }
        Map<String, Object> user = new LinkedHashMap<>(users.get(0));
        int status = user.get("status") instanceof Number n ? n.intValue() : 1;
        if (status != 1) {
            throw new SecurityException("[403] 비활성화(동결)된 계정입니다. 관리자에게 문의해 주세요.");
        }
        String storedHash = user.remove("password") != null ? String.valueOf(users.get(0).get("password")) : "";
        if (!storedHash.startsWith("$2") || !BCrypt.checkpw(req.getPassword(), storedHash)) {
            captchaService.recordLoginFailure(username);
            throw new IllegalArgumentException(SyncMessageResolver.resolve("auth.invalid.credentials"));
        }
        captchaService.clearLoginFailures(username);

        return buildAuthSessionPayload(String.valueOf(user.get("id")), String.valueOf(user.get("username")));
    }

    private Map<String, Object> buildAuthSessionPayload(String userId, String username) {
        List<Map<String, Object>> users = jdbcTemplate.queryForList(
                "SELECT id, username, realname, avatar, email, phone, org_code AS \"orgCode\", status, preferred_locale AS \"preferredLocale\" " +
                "FROM sys_user WHERE id = ? AND del_flag = 0 LIMIT 1",
                userId
        );
        if (users.isEmpty()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("user.not.found"));
        }
        Map<String, Object> user = new LinkedHashMap<>(users.get(0));
        user.put("preferredLocale", SyncLocaleConstants.normalizeLocaleTag(toStr(user.get("preferredLocale"))));
        List<Map<String, Object>> firstMenu = jdbcTemplate.queryForList("""
                SELECT p.url
                FROM sys_permission p
                JOIN sys_role_permission rp ON rp.permission_id = p.id
                JOIN sys_user_role ur ON ur.role_id = rp.role_id
                WHERE ur.user_id = ? AND p.del_flag = 0 AND p.status = 1 AND p.menu_type = 1
                ORDER BY p.sort_no ASC
                LIMIT 1
                """, userId);
        String homePath = !firstMenu.isEmpty() ? String.valueOf(firstMenu.get(0).get("url")) : "/dashboard/analysis";
        user.put("homePath", homePath);

        List<Map<String, Object>> roles = getUserRoles(userId);
        user.put("roles", roles);

        List<String> roleCodes = roles.stream()
                .map(r -> r.get("roleCode") != null ? String.valueOf(r.get("roleCode")) : "")
                .filter(s -> !s.isBlank())
                .toList();
        String token = issueSignedToken(String.valueOf(user.get("username")), roleCodes);
        persistRedisSession(token, String.valueOf(user.get("username")));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("token", token);
        res.put("userInfo", user);
        res.put("roles", roles);
        return res;
    }

    public Map<String, Object> getUserInfo(String usernameHint) {
        String username = normalizeUsername(usernameHint);
        List<Map<String, Object>> users = jdbcTemplate.queryForList(
                "SELECT id, username, realname, avatar, email, phone, org_code AS \"orgCode\", status, preferred_locale AS \"preferredLocale\" " +
                "FROM sys_user WHERE username = ? AND del_flag = 0 LIMIT 1",
                username
        );
        if (users.isEmpty()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("user.not.found"));
        }
        Map<String, Object> user = new LinkedHashMap<>(users.get(0));
        user.put("userId", user.get("id"));
        user.put("preferredLocale", SyncLocaleConstants.normalizeLocaleTag(toStr(user.get("preferredLocale"))));
        user.put("roles", getUserRoles(String.valueOf(user.get("id"))));

        Map<String, Object> res = new LinkedHashMap<>(user);
        res.put("userInfo", user);
        res.put("sysAllDictItems", queryAllDictItems());
        return res;
    }

    @Transactional
    public Map<String, Object> updateUserLocale(String usernameHint, String rawLocale) {
        String username = normalizeUsername(usernameHint);
        String normalized = SyncLocaleConstants.normalizeLocaleTag(rawLocale);
        List<Map<String, Object>> users = jdbcTemplate.queryForList(
                "SELECT id, username FROM sys_user WHERE username = ? AND del_flag = 0 LIMIT 1",
                username
        );
        if (users.isEmpty()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("user.not.found"));
        }
        String userId = String.valueOf(users.get(0).get("id"));
        jdbcTemplate.update(
                "UPDATE sys_user SET preferred_locale = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                normalized, userId
        );
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", userId);
        res.put("username", username);
        res.put("preferredLocale", normalized);
        return res;
    }

    public List<Map<String, Object>> getUserRoles(String userId) {
        return jdbcTemplate.queryForList(
                "SELECT r.id, r.role_name AS \"roleName\", r.role_code AS \"roleCode\", r.role_code AS \"value\" " +
                "FROM sys_role r JOIN sys_user_role ur ON ur.role_id = r.id WHERE ur.user_id = ?",
                userId
        );
    }

    /**
     * 전사 표준 동적 메뉴/권한 조회 (/api/v1/kkumz/sys/permission/getUserPermissionByToken)
     */
    public Map<String, Object> getUserPermissionByToken(String usernameHint) {
        String username = normalizeUsername(usernameHint);
        List<Map<String, Object>> allPerms = jdbcTemplate.queryForList(
                "SELECT DISTINCT p.id, p.parent_id AS \"parentId\", p.name, p.name_i18n AS \"nameI18n\", p.description_i18n AS \"descriptionI18n\", " +
                "p.url, p.component, p.component_name AS \"componentName\", " +
                "p.redirect, p.menu_type AS \"menuType\", p.perms, p.sort_no AS \"sortNo\", p.icon, " +
                "p.is_route AS \"isRoute\", p.is_leaf AS \"isLeaf\", p.keep_alive AS \"keepAlive\", " +
                "p.hidden, p.status " +
                "FROM sys_permission p " +
                "JOIN sys_role_permission rp ON rp.permission_id = p.id " +
                "JOIN sys_user_role ur ON ur.role_id = rp.role_id " +
                "JOIN sys_user u ON u.id = ur.user_id " +
                "WHERE u.username = ? AND u.del_flag = 0 AND p.del_flag = 0 AND p.status = 1 " +
                "ORDER BY p.sort_no ASC, p.id ASC",
                username
        );

        List<Map<String, Object>> menuItems = new ArrayList<>();
        List<Map<String, Object>> authItems = new ArrayList<>();
        List<String> codeList = new ArrayList<>();

        for (Map<String, Object> row : allPerms) {
            int menuType = row.get("menuType") != null ? ((Number) row.get("menuType")).intValue() : 1;
            String perms = row.get("perms") != null ? String.valueOf(row.get("perms")) : null;
            if (perms != null && !perms.isBlank()) {
                String localizedName = I18nJsonResolver.resolveCurrent(toStr(row.get("nameI18n")), toStr(row.get("name")));
                codeList.add(perms);
                Map<String, Object> auth = new LinkedHashMap<>();
                auth.put("action", perms);
                auth.put("describe", localizedName);
                auth.put("type", "1");
                auth.put("status", "1");
                auth.put("isAuth", true);
                authItems.add(auth);
            }
            if (menuType == 0 || menuType == 1) {
                menuItems.add(row);
            }
        }

        List<Map<String, Object>> routeTree = buildRouteTree(menuItems, null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("menu", routeTree);
        result.put("auth", authItems);
        result.put("allAuth", authItems);
        result.put("codeList", codeList);
        result.put("sysSafeMode", false);
        return result;
    }

    private List<Map<String, Object>> buildRouteTree(List<Map<String, Object>> rows, String parentId) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String rowParent = row.get("parentId") != null ? String.valueOf(row.get("parentId")).trim() : "";
            boolean isRoot = (parentId == null || parentId.isBlank()) && rowParent.isEmpty();
            boolean isChild = parentId != null && !parentId.isBlank() && parentId.equals(rowParent);
            if (!isRoot && !isChild) {
                continue;
            }

            String id = String.valueOf(row.get("id"));
            String nameI18n = toStr(row.get("nameI18n"));
            String descriptionI18n = toStr(row.get("descriptionI18n"));
            String localizedTitle = I18nJsonResolver.resolveCurrent(nameI18n, toStr(row.get("name")));

            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", id);
            node.put("path", row.get("url"));
            node.put("name", row.get("componentName") != null ? row.get("componentName") : id);
            node.put("nameI18n", nameI18n);
            node.put("descriptionI18n", descriptionI18n);
            node.put("component", row.get("component"));
            if (row.get("redirect") != null && !String.valueOf(row.get("redirect")).isBlank()) {
                node.put("redirect", row.get("redirect"));
            }
            node.put("route", row.get("isRoute") != null ? row.get("isRoute") : true);

            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("title", localizedTitle);
            meta.put("icon", row.get("icon"));
            meta.put("keepAlive", Boolean.TRUE.equals(row.get("keepAlive")));
            meta.put("hideMenu", Boolean.TRUE.equals(row.get("hidden")));
            meta.put("orderNo", row.get("sortNo"));
            node.put("meta", meta);

            List<Map<String, Object>> children = buildRouteTree(rows, id);
            if (!children.isEmpty()) {
                node.put("children", children);
            }
            list.add(node);
        }
        return list;
    }

    // =========================================================================
    // 사용자(sys_user) CRUD
    // =========================================================================

    public Map<String, Object> listUsers(String keyword, Integer status, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder(
                "SELECT u.id, u.username, u.realname, u.avatar, u.email, u.phone, u.org_code AS \"orgCode\", " +
                "COALESCE(d.depart_name, u.org_code) AS \"orgCodeTxt\", " +
                "u.status, u.preferred_locale AS \"preferredLocale\", u.create_time AS \"createTime\" " +
                "FROM sys_user u LEFT JOIN sys_depart d ON d.org_code = u.org_code AND d.del_flag = 0 " +
                "WHERE u.del_flag = 0 "
        );
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.username ILIKE ? OR u.realname ILIKE ? OR u.email ILIKE ?) ");
            String kw = "%" + keyword.trim() + "%";
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }
        if (status != null) {
            sql.append(" AND u.status = ? ");
            params.add(status);
        }
        sql.append(" ORDER BY u.create_time DESC ");
        List<Map<String, Object>> records = jdbcTemplate.queryForList(sql.toString(), params.toArray());
        for (Map<String, Object> rec : records) {
            rec.put("preferredLocale", SyncLocaleConstants.normalizeLocaleTag(toStr(rec.get("preferredLocale"))));
            rec.put("status_dictText", Integer.valueOf(2).equals(rec.get("status")) ? "비활성" : "정상");
            rec.put("roles", getUserRoles(String.valueOf(rec.get("id"))));
        }
        return toPageResult(records, pageNo, pageSize);
    }

    @Transactional
    public Map<String, Object> saveUser(SaveUserRequest req) {
        if (req.getUsername() == null || req.getUsername().isBlank()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("common.param.missing"));
        }
        String userId = (req.getId() != null && !req.getId().isBlank())
                ? req.getId().trim()
                : "user_" + UUID.randomUUID().toString().substring(0, 8);
        Integer exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_user WHERE id = ?", Integer.class, userId);

        if (exists != null && exists > 0) {
            if (req.getPreferredLocale() != null && !req.getPreferredLocale().isBlank()) {
                jdbcTemplate.update(
                        "UPDATE sys_user SET realname = ?, email = ?, phone = ?, org_code = ?, status = ?, preferred_locale = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getRealname(), req.getEmail(), req.getPhone(),
                        req.getOrgCode() != null ? req.getOrgCode() : "KKUMZ",
                        req.getStatus() != null ? req.getStatus() : 1,
                        SyncLocaleConstants.normalizeLocaleTag(req.getPreferredLocale()),
                        userId
                );
            } else {
                jdbcTemplate.update(
                        "UPDATE sys_user SET realname = ?, email = ?, phone = ?, org_code = ?, status = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getRealname(), req.getEmail(), req.getPhone(),
                        req.getOrgCode() != null ? req.getOrgCode() : "KKUMZ",
                        req.getStatus() != null ? req.getStatus() : 1,
                        userId
                );
            }
        } else {
            String rawPw = (req.getPassword() != null && !req.getPassword().isBlank()) ? req.getPassword().trim() : UUID.randomUUID().toString();
            String hashedPw = BCrypt.hashpw(rawPw, BCrypt.gensalt(10));
            String salt = UUID.randomUUID().toString().substring(0, 8);
            jdbcTemplate.update(
                    "INSERT INTO sys_user (id, username, realname, password, salt, email, phone, org_code, status, preferred_locale, del_flag, create_by, create_time) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 'admin', CURRENT_TIMESTAMP)",
                    userId, req.getUsername().trim(),
                    req.getRealname() != null ? req.getRealname().trim() : req.getUsername().trim(),
                    hashedPw, salt,
                    req.getEmail(), req.getPhone(),
                    req.getOrgCode() != null ? req.getOrgCode() : "KKUMZ",
                    req.getStatus() != null ? req.getStatus() : 1,
                    SyncLocaleConstants.normalizeLocaleTag(req.getPreferredLocale())
            );
        }

        if (req.getRoleIds() != null && !req.getRoleIds().isEmpty()) {
            jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id = ?", userId);
            for (String roleId : req.getRoleIds()) {
                jdbcTemplate.update(
                        "INSERT INTO sys_user_role (id, user_id, role_id) VALUES (?, ?, ?)",
                        "sur_" + UUID.randomUUID().toString().substring(0, 8), userId, roleId
                );
            }
        }
        return getUserInfo(req.getUsername());
    }

    @Transactional
    public void deleteUser(String id) {
        jdbcTemplate.update("UPDATE sys_user SET del_flag = 1, update_time = CURRENT_TIMESTAMP WHERE id = ?", id);
    }

    public byte[] exportUsersCsv(String keyword, Integer status) {
        Map<String, Object> page = listUsers(keyword, status, 1, 10000);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.getOrDefault("records", List.of());
        List<List<Object>> rows = new ArrayList<>();
        for (Map<String, Object> r : records) {
            rows.add(List.of(
                    safeCell(r.get("id")),
                    safeCell(r.get("username")),
                    safeCell(r.get("realname")),
                    safeCell(r.get("email")),
                    safeCell(r.get("phone")),
                    safeCell(r.get("orgCode")),
                    Integer.valueOf(2).equals(r.get("status")) ? "비활성" : "정상"
            ));
        }
        return toCsvBytes(List.of("id", "username", "realname", "email", "phone", "orgCode", "status"), rows);
    }

    public Map<String, Object> listUserRecycleBin(int pageNo, int pageSize) {
        List<Map<String, Object>> records = jdbcTemplate.queryForList(
                "SELECT u.id, u.username, u.realname, u.avatar, u.email, u.phone, u.org_code AS \"orgCode\", " +
                "u.status, u.update_time AS \"updateTime\", u.create_time AS \"createTime\" " +
                "FROM sys_user u WHERE u.del_flag = 1 ORDER BY u.update_time DESC"
        );
        return toPageResult(records, pageNo, pageSize);
    }

    @Transactional
    public void restoreUsersFromRecycleBin(String userIds) {
        for (String id : splitCsvIds(userIds)) {
            jdbcTemplate.update("UPDATE sys_user SET del_flag = 0, update_time = CURRENT_TIMESTAMP WHERE id = ?", id);
        }
    }

    @Transactional
    public void deleteUsersPermanently(String userIds) {
        for (String id : splitCsvIds(userIds)) {
            jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id = ?", id);
            jdbcTemplate.update("DELETE FROM sys_user WHERE id = ? AND del_flag = 1", id);
        }
    }

    @Transactional
    public void frozenUsersBatch(String ids, Integer status) {
        int targetStatus = (status != null && status == 2) ? 2 : 1;
        for (String id : splitCsvIds(ids)) {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT username FROM sys_user WHERE id = ?", id);
            if (!rows.isEmpty() && "admin".equalsIgnoreCase(String.valueOf(rows.get(0).get("username")))) {
                throw new IllegalArgumentException("최고관리자(admin) 계정은 비활성화할 수 없습니다.");
            }
            jdbcTemplate.update("UPDATE sys_user SET status = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?", targetStatus, id);
        }
    }

    @Transactional
    public void changeUserPassword(String username, String newPassword) {
        if (username == null || username.isBlank() || newPassword == null || newPassword.trim().length() < 4) {
            throw new IllegalArgumentException("사용자명과 4자 이상의 새 비밀번호는 필수입니다.");
        }
        String hashed = BCrypt.hashpw(newPassword.trim(), BCrypt.gensalt(10));
        int updated = jdbcTemplate.update(
                "UPDATE sys_user SET password = ?, update_time = CURRENT_TIMESTAMP WHERE LOWER(username) = LOWER(?) AND del_flag = 0",
                hashed, username.trim()
        );
        if (updated == 0) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("user.not.found"));
        }
    }

    @Transactional
    public void updateOwnPassword(String authenticatedUsername, String oldPassword, String newPassword) {
        if (authenticatedUsername == null || authenticatedUsername.isBlank()) {
            throw new SecurityException("[401] " + SyncMessageResolver.resolve("auth.login.required"));
        }
        if (oldPassword == null || oldPassword.isBlank() || newPassword == null || newPassword.trim().length() < 6) {
            throw new IllegalArgumentException("현재 비밀번호와 6자 이상의 새 비밀번호를 입력해 주세요.");
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, password FROM sys_user WHERE LOWER(username) = LOWER(?) AND del_flag = 0 LIMIT 1",
                authenticatedUsername.trim()
        );
        if (rows.isEmpty()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("user.not.found"));
        }
        String storedHash = rows.get(0).get("password") != null ? String.valueOf(rows.get(0).get("password")) : "";
        if (storedHash.isBlank() || !BCrypt.checkpw(oldPassword, storedHash)) {
            throw new IllegalArgumentException("현재 비밀번호가 일치하지 않습니다.");
        }
        String hashed = BCrypt.hashpw(newPassword.trim(), BCrypt.gensalt(10));
        jdbcTemplate.update(
                "UPDATE sys_user SET password = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                hashed, String.valueOf(rows.get(0).get("id"))
        );
    }

    public Map<String, Object> listUsersByRole(String roleId, String username, int pageNo, int pageSize) {
        if (roleId == null || roleId.isBlank()) {
            return toPageResult(List.of(), pageNo, pageSize);
        }
        StringBuilder sql = new StringBuilder(
                "SELECT u.id, u.username, u.realname, u.avatar, u.email, u.phone, u.org_code AS \"orgCode\", " +
                "u.status, u.create_time AS \"createTime\" " +
                "FROM sys_user u JOIN sys_user_role ur ON ur.user_id = u.id " +
                "WHERE ur.role_id = ? AND u.del_flag = 0 "
        );
        List<Object> params = new ArrayList<>();
        params.add(roleId.trim());
        if (username != null && !username.isBlank()) {
            sql.append(" AND (u.username ILIKE ? OR u.realname ILIKE ?) ");
            String kw = "%" + username.trim() + "%";
            params.add(kw);
            params.add(kw);
        }
        sql.append(" ORDER BY u.create_time DESC ");
        List<Map<String, Object>> records = jdbcTemplate.queryForList(sql.toString(), params.toArray());
        for (Map<String, Object> rec : records) {
            int st = rec.get("status") instanceof Number n ? n.intValue() : 1;
            rec.put("status_dictText", st == 2 ? "비활성" : "정상");
        }
        return toPageResult(records, pageNo, pageSize);
    }

    @Transactional
    public void addUsersToRole(String roleId, List<String> userIdList) {
        if (roleId == null || roleId.isBlank()) {
            throw new IllegalArgumentException("역할 식별자(roleId)는 필수입니다.");
        }
        if (userIdList == null || userIdList.isEmpty()) {
            return;
        }
        String cleanRoleId = roleId.trim();
        for (String rawUid : userIdList) {
            if (rawUid == null || rawUid.isBlank()) {
                continue;
            }
            String uid = rawUid.trim();
            Integer exists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM sys_user_role WHERE user_id = ? AND role_id = ?",
                    Integer.class, uid, cleanRoleId
            );
            if (exists == null || exists == 0) {
                jdbcTemplate.update(
                        "INSERT INTO sys_user_role (id, user_id, role_id) VALUES (?, ?, ?)",
                        "sur_" + UUID.randomUUID().toString().substring(0, 8), uid, cleanRoleId
                );
            }
        }
    }

    @Transactional
    public void deleteUserRole(String roleId, String userId) {
        if (roleId == null || roleId.isBlank() || userId == null || userId.isBlank()) {
            return;
        }
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE role_id = ? AND user_id = ?", roleId.trim(), userId.trim());
    }

    @Transactional
    public void deleteUserRoleBatch(String roleId, String userIds) {
        if (roleId == null || roleId.isBlank()) {
            return;
        }
        for (String uid : splitCsvIds(userIds)) {
            jdbcTemplate.update("DELETE FROM sys_user_role WHERE role_id = ? AND user_id = ?", roleId.trim(), uid);
        }
    }

    public List<Map<String, Object>> listUserDeparts(String userId) {
        if (userId == null || userId.isBlank()) {
            return List.of();
        }
        return jdbcTemplate.queryForList(
                "SELECT d.id AS \"value\", d.depart_name AS \"title\", d.org_code AS \"orgCode\" " +
                "FROM sys_depart d JOIN sys_user u ON u.org_code = d.org_code " +
                "WHERE u.id = ? AND d.del_flag = 0",
                userId.trim()
        );
    }

    // =========================================================================
    // 역할(sys_role) CRUD
    // =========================================================================

    public Map<String, Object> listRoles(String keyword, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, role_name AS \"roleName\", role_code AS \"roleCode\", description, create_time AS \"createTime\" " +
                "FROM sys_role WHERE 1=1 "
        );
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (role_name ILIKE ? OR role_code ILIKE ?) ");
            String kw = "%" + keyword.trim() + "%";
            params.add(kw);
            params.add(kw);
        }
        sql.append(" ORDER BY create_time ASC ");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString(), params.toArray());
        for (Map<String, Object> r : rows) {
            List<String> permIds = jdbcTemplate.queryForList(
                    "SELECT permission_id FROM sys_role_permission WHERE role_id = ?",
                    String.class, r.get("id")
            );
            r.put("permissionIds", permIds);
        }
        return toPageResult(rows, pageNo, pageSize);
    }

    @Transactional
    public Map<String, Object> saveRole(SaveRoleRequest req) {
        String roleId = (req.getId() != null && !req.getId().isBlank())
                ? req.getId().trim()
                : "role_" + UUID.randomUUID().toString().substring(0, 8);
        List<Map<String, Object>> existingRows = jdbcTemplate.queryForList(
                "SELECT id, role_name AS \"roleName\", role_code AS \"roleCode\", description FROM sys_role WHERE id = ?",
                roleId
        );
        boolean exists = !existingRows.isEmpty();
        String resolvedRoleName;
        if (exists) {
            Map<String, Object> cur = existingRows.get(0);
            resolvedRoleName = (req.getRoleName() != null && !req.getRoleName().isBlank())
                    ? req.getRoleName().trim()
                    : String.valueOf(cur.get("roleName"));
            String resolvedRoleCode = (req.getRoleCode() != null && !req.getRoleCode().isBlank())
                    ? req.getRoleCode().trim()
                    : toStr(cur.get("roleCode"));
            String resolvedDesc = req.getDescription() != null
                    ? req.getDescription()
                    : toStr(cur.get("description"));
            jdbcTemplate.update(
                    "UPDATE sys_role SET role_name = ?, role_code = ?, description = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                    resolvedRoleName, resolvedRoleCode, resolvedDesc, roleId
            );
        } else {
            if (req.getRoleName() == null || req.getRoleName().isBlank()) {
                throw new IllegalArgumentException("역할명(roleName)은 필수입니다.");
            }
            resolvedRoleName = req.getRoleName().trim();
            jdbcTemplate.update(
                    "INSERT INTO sys_role (id, role_name, role_code, description, create_by, create_time) " +
                    "VALUES (?, ?, ?, ?, 'admin', CURRENT_TIMESTAMP)",
                    roleId, resolvedRoleName,
                    req.getRoleCode() != null && !req.getRoleCode().isBlank() ? req.getRoleCode().trim() : roleId.toUpperCase(),
                    req.getDescription()
            );
        }

        if (req.getPermissionIds() != null) {
            jdbcTemplate.update("DELETE FROM sys_role_permission WHERE role_id = ?", roleId);
            for (String permId : req.getPermissionIds()) {
                if (permId == null || permId.isBlank()) {
                    continue;
                }
                Integer permExists = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM sys_permission WHERE id = ?",
                        Integer.class, permId.trim()
                );
                if (permExists != null && permExists > 0) {
                    jdbcTemplate.update(
                            "INSERT INTO sys_role_permission (id, role_id, permission_id) VALUES (?, ?, ?)",
                            "srp_" + UUID.randomUUID().toString().substring(0, 8), roleId, permId.trim()
                    );
                }
            }
        }
        return Map.of("id", roleId, "roleName", resolvedRoleName);
    }

    public byte[] exportRolesCsv(String keyword) {
        Map<String, Object> page = listRoles(keyword, 1, 10000);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.getOrDefault("records", List.of());
        List<List<Object>> rows = new ArrayList<>();
        for (Map<String, Object> r : records) {
            rows.add(List.of(
                    safeCell(r.get("id")),
                    safeCell(r.get("roleName")),
                    safeCell(r.get("roleCode")),
                    safeCell(r.get("description")),
                    safeCell(r.get("createTime"))
            ));
        }
        return toCsvBytes(List.of("id", "roleName", "roleCode", "description", "createTime"), rows);
    }

    public Map<String, Object> queryRoleDataRule(String functionId, String roleId) {
        List<Map<String, Object>> rules = jdbcTemplate.queryForList(
                "SELECT id, permission_id AS \"permissionId\", rule_name AS \"ruleName\", rule_column AS \"ruleColumn\", " +
                "rule_conditions AS \"ruleConditions\", rule_value AS \"ruleValue\", status " +
                "FROM sys_permission_data_rule WHERE permission_id = ? AND status = '1' ORDER BY create_time ASC",
                functionId
        );
        List<String> checkedRows = jdbcTemplate.queryForList(
                "SELECT COALESCE(data_rule_ids, '') FROM sys_role_permission WHERE role_id = ? AND permission_id = ? LIMIT 1",
                String.class, roleId, functionId
        );
        String drChecked = checkedRows.isEmpty() ? "" : checkedRows.get(0);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("datarule", rules);
        res.put("drChecked", drChecked);
        return res;
    }

    @Transactional
    public void saveRoleDataRule(String roleId, String permissionId, String dataRuleIds) {
        if (roleId == null || roleId.isBlank() || permissionId == null || permissionId.isBlank()) {
            throw new IllegalArgumentException("역할 식별자(roleId)와 권한 식별자(permissionId)는 필수입니다.");
        }
        int updated = jdbcTemplate.update(
                "UPDATE sys_role_permission SET data_rule_ids = ? WHERE role_id = ? AND permission_id = ?",
                dataRuleIds != null ? dataRuleIds.trim() : "", roleId.trim(), permissionId.trim()
        );
        if (updated == 0) {
            Integer permExists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM sys_permission WHERE id = ?",
                    Integer.class, permissionId.trim()
            );
            if (permExists != null && permExists > 0) {
                jdbcTemplate.update(
                        "INSERT INTO sys_role_permission (id, role_id, permission_id, data_rule_ids) VALUES (?, ?, ?, ?)",
                        "srp_" + UUID.randomUUID().toString().substring(0, 8),
                        roleId.trim(), permissionId.trim(), dataRuleIds != null ? dataRuleIds.trim() : ""
                );
            }
        }
    }

    @Transactional
    public void deleteRole(String id) {
        jdbcTemplate.update("DELETE FROM sys_role_permission WHERE role_id = ?", id);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id = ?", id);
    }

    // =========================================================================
    // 메뉴/권한(sys_permission) CRUD
    // =========================================================================

    public List<Map<String, Object>> listPermissions() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, parent_id AS \"parentId\", name, name_i18n AS \"nameI18n\", description_i18n AS \"descriptionI18n\", " +
                "url, component, component_name AS \"componentName\", " +
                "redirect, menu_type AS \"menuType\", perms, sort_no AS \"sortNo\", icon, " +
                "is_route AS \"isRoute\", is_leaf AS \"isLeaf\", hidden, rule_flag AS \"ruleFlag\", status, create_time AS \"createTime\" " +
                "FROM sys_permission WHERE del_flag = 0 ORDER BY sort_no ASC, id ASC"
        );
        return buildPermissionManageTree(rows, null);
    }

    private List<Map<String, Object>> buildPermissionManageTree(List<Map<String, Object>> rows, String parentId) {
        List<Map<String, Object>> tree = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String rowParent = row.get("parentId") != null ? String.valueOf(row.get("parentId")).trim() : "";
            boolean isRoot = (parentId == null || parentId.isBlank()) && rowParent.isEmpty();
            boolean isChild = parentId != null && !parentId.isBlank() && parentId.equals(rowParent);
            if (!isRoot && !isChild) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>(row);
            String id = String.valueOf(row.get("id"));
            String nameI18n = toStr(row.get("nameI18n"));
            String descriptionI18n = toStr(row.get("descriptionI18n"));
            String localizedName = I18nJsonResolver.resolveCurrent(nameI18n, toStr(row.get("name")));
            item.put("key", id);
            item.put("value", id);
            item.put("name", localizedName);
            item.put("title", localizedName);
            item.put("slotTitle", localizedName);
            item.put("nameI18n", nameI18n);
            item.put("descriptionI18n", descriptionI18n);
            List<Map<String, Object>> children = buildPermissionManageTree(rows, id);
            if (!children.isEmpty()) {
                item.put("children", children);
            }
            tree.add(item);
        }
        return tree;
    }

    public List<Map<String, Object>> listPermissionDataRules(String permissionId, String ruleName, String ruleValue) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, permission_id AS \"permissionId\", rule_name AS \"ruleName\", rule_column AS \"ruleColumn\", " +
                "rule_conditions AS \"ruleConditions\", rule_value AS \"ruleValue\", status, create_time AS \"createTime\" " +
                "FROM sys_permission_data_rule WHERE 1=1 "
        );
        List<Object> params = new ArrayList<>();
        if (permissionId != null && !permissionId.isBlank()) {
            sql.append(" AND permission_id = ? ");
            params.add(permissionId.trim());
        }
        if (ruleName != null && !ruleName.isBlank()) {
            sql.append(" AND rule_name ILIKE ? ");
            params.add("%" + ruleName.trim() + "%");
        }
        if (ruleValue != null && !ruleValue.isBlank()) {
            sql.append(" AND rule_value ILIKE ? ");
            params.add("%" + ruleValue.trim() + "%");
        }
        sql.append(" ORDER BY create_time ASC ");
        return jdbcTemplate.queryForList(sql.toString(), params.toArray());
    }

    @Transactional
    public Map<String, Object> savePermissionDataRule(SaveDataRuleRequest req, boolean isUpdate) {
        if (req == null || req.getPermissionId() == null || req.getPermissionId().isBlank()) {
            throw new IllegalArgumentException("메뉴 권한 식별자(permissionId)는 필수입니다.");
        }
        if (req.getRuleName() == null || req.getRuleName().isBlank()) {
            throw new IllegalArgumentException("규칙 이름은 필수입니다.");
        }
        String id = (req.getId() != null && !req.getId().isBlank())
                ? req.getId().trim()
                : "pdr-" + UUID.randomUUID().toString().substring(0, 8);
        String cond = (req.getRuleConditions() != null && !req.getRuleConditions().isBlank()) ? req.getRuleConditions().trim() : "=";
        String val = req.getRuleValue() != null ? req.getRuleValue().trim() : "";
        String status = (req.getStatus() != null && !req.getStatus().isBlank()) ? req.getStatus().trim() : "1";
        if (isUpdate) {
            jdbcTemplate.update(
                    "UPDATE sys_permission_data_rule SET rule_name = ?, rule_column = ?, rule_conditions = ?, rule_value = ?, status = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                    req.getRuleName().trim(), req.getRuleColumn(), cond, val, status, id
            );
        } else {
            jdbcTemplate.update(
                    "INSERT INTO sys_permission_data_rule (id, permission_id, rule_name, rule_column, rule_conditions, rule_value, status, create_by) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, 'admin')",
                    id, req.getPermissionId().trim(), req.getRuleName().trim(), req.getRuleColumn(), cond, val, status
            );
        }
        jdbcTemplate.update("UPDATE sys_permission SET rule_flag = 1 WHERE id = ?", req.getPermissionId().trim());
        return Map.of("id", id, "permissionId", req.getPermissionId().trim(), "ruleName", req.getRuleName().trim());
    }

    @Transactional
    public void deletePermissionDataRule(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        List<String> permIds = jdbcTemplate.queryForList(
                "SELECT permission_id FROM sys_permission_data_rule WHERE id = ?",
                String.class, id.trim()
        );
        jdbcTemplate.update("DELETE FROM sys_permission_data_rule WHERE id = ?", id.trim());
        if (!permIds.isEmpty()) {
            String permId = permIds.get(0);
            Integer rem = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM sys_permission_data_rule WHERE permission_id = ?",
                    Integer.class, permId
            );
            if (rem == null || rem == 0) {
                jdbcTemplate.update("UPDATE sys_permission SET rule_flag = 0 WHERE id = ?", permId);
            }
        }
    }

    @Transactional
    public Map<String, Object> savePermission(SavePermissionRequest req) {
        if (req.getName() == null || req.getName().isBlank()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("common.param.missing"));
        }
        String permId = (req.getId() != null && !req.getId().isBlank())
                ? req.getId().trim()
                : "perm-kkumz-" + UUID.randomUUID().toString().substring(0, 6);
        boolean hasExplicitNameI18n = req.getNameI18n() != null && !req.getNameI18n().isBlank();
        boolean hasExplicitDescI18n = req.getDescriptionI18n() != null && !req.getDescriptionI18n().isBlank();
        String nameI18n = hasExplicitNameI18n
                ? req.getNameI18n().trim()
                : buildCurrentLocaleI18nJson(req.getName());
        String descriptionI18n = hasExplicitDescI18n
                ? req.getDescriptionI18n().trim()
                : "{}";
        Integer exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_permission WHERE id = ?", Integer.class, permId);
        if (exists != null && exists > 0) {
            if (hasExplicitNameI18n && hasExplicitDescI18n) {
                jdbcTemplate.update(
                        "UPDATE sys_permission SET parent_id = ?, name = ?, name_i18n = CAST(? AS jsonb), description_i18n = CAST(? AS jsonb), " +
                        "url = ?, component = ?, component_name = ?, " +
                        "redirect = ?, menu_type = ?, perms = ?, sort_no = ?, icon = ?, is_route = ?, is_leaf = ?, " +
                        "hidden = ?, status = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getParentId(), req.getName().trim(), nameI18n, descriptionI18n,
                        req.getUrl(), req.getComponent(), req.getComponentName(),
                        req.getRedirect(), req.getMenuType() != null ? req.getMenuType() : 1, req.getPerms(),
                        req.getSortNo() != null ? req.getSortNo() : 10.0, req.getIcon(),
                        req.getIsRoute() != null ? req.getIsRoute() : true,
                        req.getIsLeaf() != null ? req.getIsLeaf() : true,
                        req.getHidden() != null ? req.getHidden() : false,
                        req.getStatus() != null ? req.getStatus() : 1,
                        permId
                );
            } else if (hasExplicitNameI18n) {
                jdbcTemplate.update(
                        "UPDATE sys_permission SET parent_id = ?, name = ?, name_i18n = CAST(? AS jsonb), " +
                        "url = ?, component = ?, component_name = ?, " +
                        "redirect = ?, menu_type = ?, perms = ?, sort_no = ?, icon = ?, is_route = ?, is_leaf = ?, " +
                        "hidden = ?, status = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getParentId(), req.getName().trim(), nameI18n,
                        req.getUrl(), req.getComponent(), req.getComponentName(),
                        req.getRedirect(), req.getMenuType() != null ? req.getMenuType() : 1, req.getPerms(),
                        req.getSortNo() != null ? req.getSortNo() : 10.0, req.getIcon(),
                        req.getIsRoute() != null ? req.getIsRoute() : true,
                        req.getIsLeaf() != null ? req.getIsLeaf() : true,
                        req.getHidden() != null ? req.getHidden() : false,
                        req.getStatus() != null ? req.getStatus() : 1,
                        permId
                );
            } else if (hasExplicitDescI18n) {
                jdbcTemplate.update(
                        "UPDATE sys_permission SET parent_id = ?, name = ?, name_i18n = COALESCE(name_i18n, '{}'::jsonb) || CAST(? AS jsonb), description_i18n = CAST(? AS jsonb), " +
                        "url = ?, component = ?, component_name = ?, " +
                        "redirect = ?, menu_type = ?, perms = ?, sort_no = ?, icon = ?, is_route = ?, is_leaf = ?, " +
                        "hidden = ?, status = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getParentId(), req.getName().trim(), nameI18n, descriptionI18n,
                        req.getUrl(), req.getComponent(), req.getComponentName(),
                        req.getRedirect(), req.getMenuType() != null ? req.getMenuType() : 1, req.getPerms(),
                        req.getSortNo() != null ? req.getSortNo() : 10.0, req.getIcon(),
                        req.getIsRoute() != null ? req.getIsRoute() : true,
                        req.getIsLeaf() != null ? req.getIsLeaf() : true,
                        req.getHidden() != null ? req.getHidden() : false,
                        req.getStatus() != null ? req.getStatus() : 1,
                        permId
                );
            } else {
                jdbcTemplate.update(
                        "UPDATE sys_permission SET parent_id = ?, name = ?, name_i18n = COALESCE(name_i18n, '{}'::jsonb) || CAST(? AS jsonb), url = ?, component = ?, component_name = ?, " +
                        "redirect = ?, menu_type = ?, perms = ?, sort_no = ?, icon = ?, is_route = ?, is_leaf = ?, " +
                        "hidden = ?, status = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getParentId(), req.getName().trim(), nameI18n, req.getUrl(), req.getComponent(), req.getComponentName(),
                        req.getRedirect(), req.getMenuType() != null ? req.getMenuType() : 1, req.getPerms(),
                        req.getSortNo() != null ? req.getSortNo() : 10.0, req.getIcon(),
                        req.getIsRoute() != null ? req.getIsRoute() : true,
                        req.getIsLeaf() != null ? req.getIsLeaf() : true,
                        req.getHidden() != null ? req.getHidden() : false,
                        req.getStatus() != null ? req.getStatus() : 1,
                        permId
                );
            }
        } else {
            jdbcTemplate.update(
                    "INSERT INTO sys_permission (id, parent_id, name, name_i18n, description_i18n, url, component, component_name, redirect, " +
                    "menu_type, perms, sort_no, icon, is_route, is_leaf, keep_alive, hidden, status, del_flag, create_by, create_time) " +
                    "VALUES (?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, false, ?, ?, 0, 'admin', CURRENT_TIMESTAMP)",
                    permId, req.getParentId(), req.getName().trim(), nameI18n, descriptionI18n, req.getUrl(),
                    req.getComponent() != null ? req.getComponent() : "layouts/default/index",
                    req.getComponentName() != null ? req.getComponentName() : permId,
                    req.getRedirect(),
                    req.getMenuType() != null ? req.getMenuType() : 1,
                    req.getPerms(),
                    req.getSortNo() != null ? req.getSortNo() : 10.0,
                    req.getIcon() != null ? req.getIcon() : "ant-design:appstore-outlined",
                    req.getIsRoute() != null ? req.getIsRoute() : true,
                    req.getIsLeaf() != null ? req.getIsLeaf() : true,
                    req.getHidden() != null ? req.getHidden() : false,
                    req.getStatus() != null ? req.getStatus() : 1
            );
            jdbcTemplate.update(
                    "INSERT INTO sys_role_permission (id, role_id, permission_id) VALUES (?, 'role_admin', ?)",
                    "srp_" + UUID.randomUUID().toString().substring(0, 8), permId
            );
        }
        return Map.of("id", permId, "name", req.getName(), "nameI18n", nameI18n);
    }

    @Transactional
    public void deletePermission(String id) {
        jdbcTemplate.update("UPDATE sys_permission SET del_flag = 1, update_time = CURRENT_TIMESTAMP WHERE id = ?", id);
    }

    // =========================================================================
    // 공통 사전 코드(sys_dict, sys_dict_item) CRUD
    // =========================================================================

    public Map<String, Object> listDicts(String keyword, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, dict_name AS \"dictName\", dict_name_i18n AS \"dictNameI18n\", dict_code AS \"dictCode\", description, type, create_time AS \"createTime\" " +
                "FROM sys_dict WHERE del_flag = 0 "
        );
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (dict_name ILIKE ? OR dict_code ILIKE ?) ");
            String kw = "%" + keyword.trim() + "%";
            params.add(kw);
            params.add(kw);
        }
        sql.append(" ORDER BY create_time ASC ");
        List<Map<String, Object>> dicts = jdbcTemplate.queryForList(sql.toString(), params.toArray());
        for (Map<String, Object> d : dicts) {
            String dictNameI18n = toStr(d.get("dictNameI18n"));
            d.put("dictName", I18nJsonResolver.resolveCurrent(dictNameI18n, toStr(d.get("dictName"))));
            d.put("dictNameI18n", dictNameI18n);
            d.put("items", listDictItems(String.valueOf(d.get("id")), null));
        }
        return toPageResult(dicts, pageNo, pageSize);
    }

    public List<Map<String, Object>> listDictItems(String dictId, String dictCode) {
        List<Map<String, Object>> rows;
        if (dictId != null && !dictId.isBlank()) {
            rows = jdbcTemplate.queryForList(
                    "SELECT id, dict_id AS \"dictId\", item_text AS \"itemText\", item_text_i18n AS \"itemTextI18n\", item_value AS \"itemValue\", " +
                    "description, sort_order AS \"sortOrder\", status FROM sys_dict_item WHERE dict_id = ? ORDER BY sort_order ASC",
                    dictId
            );
        } else if (dictCode != null && !dictCode.isBlank()) {
            rows = jdbcTemplate.queryForList(
                    "SELECT i.id, i.dict_id AS \"dictId\", i.item_text AS \"itemText\", i.item_text_i18n AS \"itemTextI18n\", i.item_value AS \"itemValue\", " +
                    "i.description, i.sort_order AS \"sortOrder\", i.status " +
                    "FROM sys_dict_item i JOIN sys_dict d ON d.id = i.dict_id WHERE d.dict_code = ? ORDER BY i.sort_order ASC",
                    dictCode
            );
        } else {
            return List.of();
        }
        List<Map<String, Object>> localized = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> m = new LinkedHashMap<>(row);
            String textI18n = toStr(row.get("itemTextI18n"));
            m.put("itemText", I18nJsonResolver.resolveCurrent(textI18n, toStr(row.get("itemText"))));
            m.put("itemTextI18n", textI18n);
            localized.add(m);
        }
        return localized;
    }

    public List<Map<String, Object>> getDictItemsByCode(String dictCode) {
        if (dictCode == null || dictCode.isBlank()) {
            return List.of();
        }
        List<Map<String, Object>> raw = listDictItems(null, dictCode.trim());
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : raw) {
            int status = row.get("status") instanceof Number num ? num.intValue() : 1;
            if (status != 1) {
                continue;
            }
            String text = row.get("itemText") != null ? String.valueOf(row.get("itemText")) : "";
            String val = row.get("itemValue") != null ? String.valueOf(row.get("itemValue")) : "";
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.get("id"));
            item.put("dictId", row.get("dictId"));
            item.put("value", val);
            item.put("text", text);
            item.put("title", text);
            item.put("label", text);
            item.put("itemValue", val);
            item.put("itemText", text);
            item.put("itemTextI18n", row.get("itemTextI18n"));
            item.put("description", row.get("description"));
            item.put("sortOrder", row.get("sortOrder"));
            item.put("status", status);
            items.add(item);
        }
        return items;
    }

    public Map<String, List<Map<String, Object>>> queryAllDictItems() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT d.dict_code AS \"dictCode\", i.id, i.dict_id AS \"dictId\", i.item_text AS \"itemText\", " +
                "i.item_text_i18n AS \"itemTextI18n\", i.item_value AS \"itemValue\", i.description, " +
                "i.sort_order AS \"sortOrder\", i.status " +
                "FROM sys_dict d JOIN sys_dict_item i ON d.id = i.dict_id " +
                "WHERE d.del_flag = 0 AND i.status = 1 ORDER BY d.dict_code ASC, i.sort_order ASC"
        );
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String code = toStr(row.get("dictCode"));
            if (code == null || code.isBlank()) {
                continue;
            }
            String textI18n = toStr(row.get("itemTextI18n"));
            String resolvedText = I18nJsonResolver.resolveCurrent(textI18n, toStr(row.get("itemText")));
            String val = toStr(row.get("itemValue"));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("value", val != null ? val : "");
            item.put("text", resolvedText != null ? resolvedText : "");
            item.put("title", resolvedText != null ? resolvedText : "");
            item.put("label", resolvedText != null ? resolvedText : "");
            result.computeIfAbsent(code, k -> new ArrayList<>()).add(item);
        }
        return result;
    }

    @Transactional
    public Map<String, Object> saveDict(SaveDictRequest req) {
        if (req.getDictCode() == null || req.getDictCode().isBlank()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("common.param.missing"));
        }
        String dictId = (req.getId() != null && !req.getId().isBlank())
                ? req.getId().trim()
                : "dict_" + UUID.randomUUID().toString().substring(0, 8);
        String dictNameI18n = (req.getDictNameI18n() != null && !req.getDictNameI18n().isBlank())
                ? req.getDictNameI18n().trim()
                : buildCurrentLocaleI18nJson(req.getDictName());
        Integer exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_dict WHERE id = ?", Integer.class, dictId);
        if (exists != null && exists > 0) {
            if (req.getDictNameI18n() != null && !req.getDictNameI18n().isBlank()) {
                jdbcTemplate.update(
                        "UPDATE sys_dict SET dict_name = ?, dict_name_i18n = CAST(? AS jsonb), dict_code = ?, description = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getDictName(), dictNameI18n, req.getDictCode().trim(), req.getDescription(), dictId
                );
            } else {
                jdbcTemplate.update(
                        "UPDATE sys_dict SET dict_name = ?, dict_name_i18n = COALESCE(dict_name_i18n, '{}'::jsonb) || CAST(? AS jsonb), dict_code = ?, description = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getDictName(), dictNameI18n, req.getDictCode().trim(), req.getDescription(), dictId
                );
            }
        } else {
            jdbcTemplate.update(
                    "INSERT INTO sys_dict (id, dict_name, dict_name_i18n, dict_code, description, del_flag, type, create_by, create_time) " +
                    "VALUES (?, ?, CAST(? AS jsonb), ?, ?, 0, ?, 'admin', CURRENT_TIMESTAMP)",
                    dictId, req.getDictName(), dictNameI18n, req.getDictCode().trim(), req.getDescription(),
                    req.getType() != null ? req.getType() : 0
            );
        }
        return Map.of("id", dictId, "dictCode", req.getDictCode(), "dictNameI18n", dictNameI18n);
    }

    @Transactional
    public Map<String, Object> saveDictItem(SaveDictItemRequest req) {
        if (req.getItemText() == null || req.getItemText().isBlank()) {
            throw new IllegalArgumentException(SyncMessageResolver.resolve("common.param.missing"));
        }
        String itemId = (req.getId() != null && !req.getId().isBlank())
                ? req.getId().trim()
                : "ditem_" + UUID.randomUUID().toString().substring(0, 8);
        String itemTextI18n = (req.getItemTextI18n() != null && !req.getItemTextI18n().isBlank())
                ? req.getItemTextI18n().trim()
                : buildCurrentLocaleI18nJson(req.getItemText());
        Integer exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_dict_item WHERE id = ?", Integer.class, itemId);
        if (exists != null && exists > 0) {
            if (req.getItemTextI18n() != null && !req.getItemTextI18n().isBlank()) {
                jdbcTemplate.update(
                        "UPDATE sys_dict_item SET item_text = ?, item_text_i18n = CAST(? AS jsonb), item_value = ?, description = ?, sort_order = ?, status = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getItemText(), itemTextI18n, req.getItemValue(), req.getDescription(),
                        req.getSortOrder() != null ? req.getSortOrder() : 1,
                        req.getStatus() != null ? req.getStatus() : 1,
                        itemId
                );
            } else {
                jdbcTemplate.update(
                        "UPDATE sys_dict_item SET item_text = ?, item_text_i18n = COALESCE(item_text_i18n, '{}'::jsonb) || CAST(? AS jsonb), item_value = ?, description = ?, sort_order = ?, status = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        req.getItemText(), itemTextI18n, req.getItemValue(), req.getDescription(),
                        req.getSortOrder() != null ? req.getSortOrder() : 1,
                        req.getStatus() != null ? req.getStatus() : 1,
                        itemId
                );
            }
        } else {
            jdbcTemplate.update(
                    "INSERT INTO sys_dict_item (id, dict_id, item_text, item_text_i18n, item_value, description, sort_order, status, create_by, create_time) " +
                    "VALUES (?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?, 'admin', CURRENT_TIMESTAMP)",
                    itemId, req.getDictId(), req.getItemText(), itemTextI18n, req.getItemValue(), req.getDescription(),
                    req.getSortOrder() != null ? req.getSortOrder() : 1,
                    req.getStatus() != null ? req.getStatus() : 1
            );
        }
        return Map.of("id", itemId, "itemText", req.getItemText(), "itemTextI18n", itemTextI18n);
    }

    private static String buildCurrentLocaleI18nJson(String text) {
        if (text == null || text.isBlank()) {
            return "{}";
        }
        Map<String, String> map = new LinkedHashMap<>();
        map.put(SyncLocaleContext.currentLocaleTag(), text.trim());
        return I18nJsonResolver.toJson(map);
    }

    private String toStr(Object obj) {
        return obj != null ? obj.toString() : null;
    }

    @Transactional
    public void deleteDict(String id) {
        jdbcTemplate.update("UPDATE sys_dict SET del_flag = 1, update_time = CURRENT_TIMESTAMP WHERE id = ?", id);
    }

    @Transactional
    public void deleteDictItem(String id) {
        jdbcTemplate.update("DELETE FROM sys_dict_item WHERE id = ?", id);
    }

    public List<Map<String, Object>> listDictRecycleBin() {
        List<Map<String, Object>> dicts = jdbcTemplate.queryForList(
                "SELECT id, dict_name AS \"dictName\", dict_name_i18n AS \"dictNameI18n\", dict_code AS \"dictCode\", " +
                "description, type, update_time AS \"updateTime\" FROM sys_dict WHERE del_flag = 1 ORDER BY update_time DESC"
        );
        for (Map<String, Object> d : dicts) {
            String dictNameI18n = toStr(d.get("dictNameI18n"));
            d.put("dictName", I18nJsonResolver.resolveCurrent(dictNameI18n, toStr(d.get("dictName"))));
        }
        return dicts;
    }

    @Transactional
    public void restoreDict(String id) {
        for (String cleanId : splitCsvIds(id)) {
            jdbcTemplate.update("UPDATE sys_dict SET del_flag = 0, update_time = CURRENT_TIMESTAMP WHERE id = ?", cleanId);
        }
    }

    @Transactional
    public void deleteDictPhysic(String id) {
        for (String cleanId : splitCsvIds(id)) {
            jdbcTemplate.update("DELETE FROM sys_dict_item WHERE dict_id = ?", cleanId);
            jdbcTemplate.update("DELETE FROM sys_dict WHERE id = ? AND del_flag = 1", cleanId);
        }
    }

    public byte[] exportDictsCsv(String keyword) {
        Map<String, Object> page = listDicts(keyword, 1, 10000);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.getOrDefault("records", List.of());
        List<List<Object>> rows = new ArrayList<>();
        for (Map<String, Object> d : records) {
            rows.add(List.of(
                    safeCell(d.get("id")),
                    safeCell(d.get("dictName")),
                    safeCell(d.get("dictCode")),
                    safeCell(d.get("description"))
            ));
        }
        return toCsvBytes(List.of("id", "dictName", "dictCode", "description"), rows);
    }

    private List<String> splitCsvIds(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String part : raw.split(",")) {
            String t = part.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    private String safeCell(Object val) {
        return val != null ? String.valueOf(val) : "";
    }

    public static byte[] toCsvBytes(List<String> headers, List<List<Object>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        appendCsvLine(sb, headers);
        for (List<Object> row : rows) {
            appendCsvLine(sb, row);
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendCsvLine(StringBuilder sb, List<?> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            String s = values.get(i) != null ? String.valueOf(values.get(i)) : "";
            boolean needQuote = s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r");
            if (needQuote) {
                sb.append('"').append(s.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(s);
            }
        }
        sb.append("\r\n");
    }

    private Map<String, Object> toPageResult(List<Map<String, Object>> allRecords, int pageNo, int pageSize) {
        int safePageNo = Math.max(1, pageNo);
        int safePageSize = Math.max(1, pageSize);
        int total = allRecords != null ? allRecords.size() : 0;
        int fromIndex = (safePageNo - 1) * safePageSize;
        List<Map<String, Object>> pagedRecords = (allRecords == null || fromIndex >= total)
                ? Collections.emptyList()
                : allRecords.subList(fromIndex, Math.min(fromIndex + safePageSize, total));
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("records", pagedRecords);
        page.put("items", pagedRecords);
        page.put("total", total);
        page.put("current", safePageNo);
        page.put("size", safePageSize);
        return page;
    }
}
