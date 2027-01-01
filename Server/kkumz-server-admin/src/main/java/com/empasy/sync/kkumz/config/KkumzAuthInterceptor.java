package com.empasy.sync.kkumz.config;

import com.empasy.sync.kkumz.system.KkumzSystemService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Kkumz API 전역 인증·인가 인터셉터.
 *
 * <p>HMAC-SHA256 서명 JWT 토큰을 검증하며, 관리자 전용 경로(/admin/**, /sys/user/**, /sys/role/**, /sys/permission/** 등)와
 * 사이트 작성·배포·WebIDE·SSH 개인키 다운로드 경로를 보호합니다.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KkumzAuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_AUTHENTICATED_USER = "kkumz_authenticated_user";

    private static final Set<String> PUBLIC_EXACT_PATHS = Set.of(
            "/api/v1/kkumz/sys/login",
            "/api/v1/kkumz/sys/login/config",
            "/api/v1/kkumz/sys/register",
            "/api/v1/kkumz/sys/logout",
            "/api/v1/kkumz/sys/health",
            "/api/v1/kkumz/studio/metadata",
            "/api/v1/kkumz/feed",
            "/api/v1/kkumz/ideas"
    );

    private static final Set<String> PUBLIC_POST_EXACT_PATHS = Set.of(
            "/api/v1/kkumz/sys/login",
            "/api/v1/kkumz/sys/register"
    );

    private static final java.util.List<String> PUBLIC_READ_PREFIXES = java.util.List.of(
            "/api/v1/kkumz/assets/files/",
            "/api/v1/kkumz/sys/randomImage/",
            "/api/v1/kkumz/sys/dict/",
            "/api/v1/kkumz/sys/help"
    );

    private static final java.util.List<String> ADMIN_PREFIX_PATHS = java.util.List.of(
            "/api/v1/kkumz/admin/"
    );

    private static final Set<String> MODERATOR_READ_EXACT_PATHS = Set.of(
            "/api/v1/kkumz/admin/dashboard/summary",
            "/api/v1/kkumz/admin/projects"
    );

    private static final Set<String> SELF_AUTH_SYS_PATHS = Set.of(
            "/api/v1/kkumz/sys/user/getUserInfo",
            "/api/v1/kkumz/sys/user/locale",
            "/api/v1/kkumz/sys/user/updatePassword",
            "/api/v1/kkumz/sys/permission/getUserPermissionByToken"
    );

    private static final Pattern PUBLIC_SITE_READ_PATTERN = Pattern.compile(
            "^/api/v1/kkumz/sites/[^/]+/(runtime|comments|recruits|members|readiness|team/recommendations|commerce/search|robots\\.txt|sitemap\\.xml)$"
    );

    private static final Pattern PUBLIC_SITE_INTERACTION_PATTERN = Pattern.compile(
            "^/api/v1/kkumz/sites/[^/]+/(cms/form-submit|concierge|polls/vote|commerce/order|commerce/order/guest-lookup|commerce/payment/toss/confirm|git/webhook)$"
    );

    private final KkumzSystemService systemService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String uri = request.getRequestURI();
        String method = request.getMethod();
        String verifiedUser = extractVerifiedUsername(request);
        if (verifiedUser != null) {
            request.setAttribute(ATTR_AUTHENTICATED_USER, verifiedUser);
        }

        if (isPublicEndpoint(uri, method)) {
            return true;
        }

        if (verifiedUser == null || verifiedUser.isBlank()) {
            log.warn("미인증 요청 차단 (401): method={}, uri={}", method, uri);
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, 401, "유효한 인증 토큰이 필요합니다.");
            return false;
        }

        // [SECURITY_BOUNDARY_ALLOWLIST] Deterministic RBAC boundary permitting ROLE_MODERATOR or ADMIN on moderation and assigned read views
        if (isModeratorAccessibleEndpoint(uri, method)) {
            if (!systemService.isModeratorOrAdminUser(verifiedUser)) {
                log.warn("심사자/관리자 권한 없는 접근 차단 (403): user={}, method={}, uri={}", verifiedUser, method, uri);
                writeError(response, HttpServletResponse.SC_FORBIDDEN, 403, "심사자 또는 관리자 권한이 필요한 요청입니다.");
                return false;
            }
            return true;
        }

        if (requiresAdminRole(uri)) {
            if (!systemService.isAdminUser(verifiedUser)) {
                log.warn("관리자 권한 없는 접근 차단 (403): user={}, method={}, uri={}", verifiedUser, method, uri);
                writeError(response, HttpServletResponse.SC_FORBIDDEN, 403, "관리자 권한이 필요한 요청입니다.");
                return false;
            }
        }

        return true;
    }

    private String extractVerifiedUsername(HttpServletRequest request) {
        String xToken = request.getHeader("X-Access-Token");
        String authHeader = request.getHeader("Authorization");
        String username = KkumzSystemService.extractUsernameFromToken(xToken, authHeader);
        if (username == null || username.isBlank()) {
            return null;
        }
        if (systemService.isSessionRevoked(xToken, authHeader)) {
            return null;
        }
        return username;
    }

    private boolean isReadMethod(String method) {
        return "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method);
    }

    private boolean matchesAnyPrefix(String uri, java.util.List<String> prefixes) {
        for (String prefix : prefixes) {
            if (uri.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private boolean isPublicEndpoint(String uri, String method) {
        if (uri == null || uri.isBlank()) {
            return false;
        }
        if (uri.startsWith("/actuator/health") || uri.equals("/error")) {
            return true;
        }
        // [SECURITY_BOUNDARY_ALLOWLIST] Deterministic MCP transport boundary authenticated by dedicated MCP A2A token check in KkumzMcpController
        if (uri.startsWith("/api/v1/kkumz/mcp/")) {
            return true;
        }
        if (isReadMethod(method) && matchesAnyPrefix(uri, PUBLIC_READ_PREFIXES)) {
            return true;
        }
        if (isReadMethod(method) && PUBLIC_EXACT_PATHS.contains(uri)) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && PUBLIC_POST_EXACT_PATHS.contains(uri)) {
            return true;
        }
        if (isReadMethod(method) && PUBLIC_SITE_READ_PATTERN.matcher(uri).matches()) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && PUBLIC_SITE_INTERACTION_PATTERN.matcher(uri).matches()) {
            return true;
        }
        return false;
    }

    private boolean isModeratorAccessibleEndpoint(String uri, String method) {
        if (uri == null) {
            return false;
        }
        if (uri.startsWith("/api/v1/kkumz/admin/moderation/")) {
            return true;
        }
        return isReadMethod(method) && MODERATOR_READ_EXACT_PATHS.contains(uri);
    }

    private boolean requiresAdminRole(String uri) {
        if (uri == null) {
            return false;
        }
        if (SELF_AUTH_SYS_PATHS.contains(uri)) {
            return false;
        }
        if (matchesAnyPrefix(uri, ADMIN_PREFIX_PATHS)) {
            return true;
        }
        return uri.startsWith("/api/v1/kkumz/sys/");
    }

    private void writeError(HttpServletResponse response, int httpStatus, int code, String message) throws IOException {
        response.setStatus(httpStatus);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"success\":false,\"code\":" + code + ",\"message\":\"" + message + "\"}");
    }
}
