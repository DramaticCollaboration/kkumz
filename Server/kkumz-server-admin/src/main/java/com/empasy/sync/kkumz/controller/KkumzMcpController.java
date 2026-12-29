package com.empasy.sync.kkumz.controller;

import com.empasy.sync.kkumz.config.KkumzAuthInterceptor;
import com.empasy.sync.kkumz.system.KkumzSystemService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Kkumz A2A MCP Server Controller (/api/v1/kkumz/mcp).
 * Enforces strict A2A master secret key or verified admin JWT authentication.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/kkumz/mcp")
@RequiredArgsConstructor
public class KkumzMcpController {

    private record ToolSpec(String name, String description, Function<JdbcTemplate, Map<String, Object>> executor) {}

    private static final Map<String, ToolSpec> TOOL_REGISTRY = buildToolRegistry();

    private final JdbcTemplate jdbcTemplate;
    private final KkumzSystemService systemService;

    @Value("${sync.a2a.master-secret-key:${SYNC_A2A_MASTER_TOKEN:}}")
    private String a2aMasterSecretKey;

    private static Map<String, ToolSpec> buildToolRegistry() {
        Map<String, ToolSpec> map = new LinkedHashMap<>();
        map.put("kkumz_list_tenant_sites", new ToolSpec(
                "kkumz_list_tenant_sites",
                "Kkumz 멀티사이트 테넌트 목록 및 상태 조회",
                jdbc -> {
                    List<Map<String, Object>> rows = jdbc.queryForList(
                            "SELECT id, site_slug, site_name, site_type, status, visibility FROM kkumz_site ORDER BY created_at DESC LIMIT 20");
                    return Map.of("sites", rows, "count", rows.size());
                }));
        map.put("kkumz_list_ideas", new ToolSpec(
                "kkumz_list_ideas",
                "창작자 아이디어 및 스캐폴딩 현황 조회",
                jdbc -> {
                    List<Map<String, Object>> rows = jdbc.queryForList(
                            "SELECT id, title, site_type, category, visibility FROM kkumz_idea ORDER BY created_at DESC LIMIT 20");
                    return Map.of("ideas", rows, "count", rows.size());
                }));
        map.put("kkumz_list_workspaces", new ToolSpec(
                "kkumz_list_workspaces",
                "워크스페이스 템플릿 및 포크 현황 조회",
                jdbc -> {
                    List<Map<String, Object>> rows = jdbc.queryForList(
                            "SELECT id, title, brand_name, owner_user, visibility FROM kz_workspace_asset ORDER BY create_time DESC LIMIT 20");
                    return Map.of("workspaces", rows, "count", rows.size());
                }));
        map.put("kkumz_inspect_health", new ToolSpec(
                "kkumz_inspect_health",
                "Kkumz 서버 및 DB 실시간 상태 진단",
                jdbc -> {
                    Integer siteCount = jdbc.queryForObject("SELECT COUNT(*) FROM kkumz_site", Integer.class);
                    Integer ideaCount = jdbc.queryForObject("SELECT COUNT(*) FROM kkumz_idea", Integer.class);
                    return Map.of(
                            "status", "UP",
                            "siteCount", siteCount != null ? siteCount : 0,
                            "ideaCount", ideaCount != null ? ideaCount : 0
                    );
                }));
        map.put("kkumz_agent_roster", new ToolSpec(
                "kkumz_agent_roster",
                "Kkumz 5대 AgentScope Java 에이전트 활성 템플릿 및 실측 호출 현황 조회",
                jdbc -> {
                    List<Map<String, Object>> stageRows = jdbc.queryForList("""
                            SELECT category AS "stageType",
                                   COUNT(*)::int AS "templateCount",
                                   MAX(prompt_code) AS "templateCode"
                            FROM sys_prompt_template
                            WHERE app_code = 'KKUMZ' AND status = 'ACTIVE' AND del_flag = 0
                            GROUP BY category
                            """);
                    Map<String, Map<String, Object>> stageByCode = new LinkedHashMap<>();
                    for (Map<String, Object> row : stageRows) {
                        if (row.get("stageType") != null) {
                            stageByCode.put(String.valueOf(row.get("stageType")), row);
                        }
                    }
                    Map<String, Object> stats = jdbc.queryForMap("""
                            SELECT
                                (SELECT COUNT(*)::int FROM kkumz_name_suggestion) AS "namingOutputs",
                                (SELECT COUNT(*)::int FROM kkumz_logo_suggestion) AS "logoOutputs",
                                (SELECT COUNT(*)::int FROM kkumz_idea_version) AS "specVersions",
                                (SELECT COUNT(*)::int FROM kkumz_build_job WHERE ai_patch_applied = TRUE) AS "aiBuildHeals",
                                (SELECT COUNT(*)::int FROM kkumz_site WHERE status = 'ACTIVE') AS "activeConciergeSites"
                            """);
                    List<Map<String, Object>> agents = new ArrayList<>();
                    agents.add(buildAgentRosterItem("BrandNamingAgent", "NAMING", stageByCode, stats.get("namingOutputs")));
                    agents.add(buildAgentRosterItem("SvgLogoDesignerAgent", "LOGO_SVG", stageByCode, stats.get("logoOutputs")));
                    agents.add(buildAgentRosterItem("FrsArchitectAgent", "SPEC_FRS", stageByCode, stats.get("specVersions")));
                    agents.add(buildAgentRosterItem("WebIdeBuildHealerAgent", "BUILD_FIX", stageByCode, stats.get("aiBuildHeals")));
                    agents.add(buildAgentRosterItem("SiteConciergeAgent", "CONCIERGE", stageByCode, stats.get("activeConciergeSites")));
                    return Map.of("framework", "AgentScope Java", "agentCount", agents.size(), "agents", agents);
                }));
        return map;
    }

    private static Map<String, Object> buildAgentRosterItem(
            String agentName,
            String stageType,
            Map<String, Map<String, Object>> stageByCode,
            Object metricValue
    ) {
        Map<String, Object> stageInfo = stageByCode.getOrDefault(stageType, Map.of());
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("agentName", agentName);
        item.put("stageType", stageType);
        item.put("templateCode", stageInfo.getOrDefault("templateCode", ""));
        item.put("activeTemplates", stageInfo.getOrDefault("templateCount", 0));
        item.put("observedOutputCount", metricValue != null ? metricValue : 0);
        return item;
    }

    @GetMapping("/tools")
    public ResponseEntity<Map<String, Object>> listTools(HttpServletRequest request) {
        if (!isAuthorized(request)) {
            return unauthorizedResponse();
        }
        List<Map<String, Object>> tools = new ArrayList<>();
        for (ToolSpec spec : TOOL_REGISTRY.values()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", spec.name());
            item.put("description", spec.description());
            tools.add(item);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("agent", "KKUMZ");
        body.put("status", "SUCCESS");
        body.put("total_tools", tools.size());
        body.put("tools", tools);
        return ResponseEntity.ok(body);
    }

    @GetMapping(value = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter connectSse(
            HttpServletRequest request,
            @RequestHeader(value = "X-Caller-Agent-Id", required = false) String callerAgentId) {
        if (!isAuthorized(request)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized");
        }
        SseEmitter emitter = new SseEmitter(180_000L);
        try {
            emitter.send(SseEmitter.event()
                    .name("endpoint")
                    .data(Map.of(
                            "agent", "KKUMZ",
                            "caller", callerAgentId != null ? callerAgentId : "syncverse",
                            "tools_url", "/api/v1/kkumz/mcp/tools",
                            "tools_count", TOOL_REGISTRY.size()
                    )));
        } catch (IOException e) {
            log.warn("[Kkumz MCP] Failed to send initial SSE endpoint event: {}", e.getMessage());
        }
        return emitter;
    }

    @PostMapping("/call")
    public ResponseEntity<Map<String, Object>> callTool(
            @RequestBody(required = false) Map<String, Object> payload,
            HttpServletRequest request) {
        if (!isAuthorized(request)) {
            return unauthorizedResponse();
        }
        Map<String, Object> safePayload = payload != null ? payload : Map.of();
        String taskId = firstNonBlank(safePayload.get("taskId"), safePayload.get("task_id"), UUID.randomUUID().toString());
        String toolName = firstNonBlank(safePayload.get("toolName"), safePayload.get("tool"), "");
        ToolSpec spec = TOOL_REGISTRY.get(toolName);
        if (spec == null) {
            return ResponseEntity.badRequest().body(Map.of("taskId", taskId, "status", "ERROR", "message", "Unsupported tool: " + toolName));
        }

        Map<String, Object> data = spec.executor().apply(jdbcTemplate);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("taskId", taskId);
        resp.put("status", "SUCCESS");
        resp.put("toolName", toolName);
        resp.put("data", data);
        return ResponseEntity.ok(resp);
    }

    // [SECURITY_BOUNDARY_ALLOWLIST] Deterministic A2A secret or verified admin JWT enforcement
    boolean isAuthorized(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String secretHeader = firstNonBlank(
                request.getHeader("X-Agent-Secret-Key"),
                request.getHeader("X-A2A-Token"),
                null
        );
        if (secretHeader != null && a2aMasterSecretKey != null && !a2aMasterSecretKey.isBlank()
                && MessageDigest.isEqual(
                        secretHeader.trim().getBytes(StandardCharsets.UTF_8),
                        a2aMasterSecretKey.trim().getBytes(StandardCharsets.UTF_8))) {
            return true;
        }
        Object verifiedAttr = request.getAttribute(KkumzAuthInterceptor.ATTR_AUTHENTICATED_USER);
        return verifiedAttr instanceof String verifiedUser
                && !verifiedUser.isBlank()
                && systemService.isAdminUser(verifiedUser);
    }

    private ResponseEntity<Map<String, Object>> unauthorizedResponse() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("success", false, "code", 401, "message", "Unauthorized: valid A2A secret key or admin JWT is required"));
    }

    private String firstNonBlank(Object a, Object b, String fallback) {
        if (a != null && !String.valueOf(a).isBlank()) {
            return String.valueOf(a).trim();
        }
        if (b != null && !String.valueOf(b).isBlank()) {
            return String.valueOf(b).trim();
        }
        return fallback;
    }
}
