package com.empasy.sync.kkumz.controller;

import com.empasy.sync.kkumz.system.KkumzSystemService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KkumzMcpControllerTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private KkumzSystemService systemService;

    private KkumzMcpController controller;

    @BeforeEach
    void setUp() {
        controller = new KkumzMcpController(jdbcTemplate, systemService);
        ReflectionTestUtils.setField(controller, "a2aMasterSecretKey", "test-a2a-secret-key");
    }

    @Test
    void rejectsUnauthenticatedRequestWith401() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/kkumz/mcp/tools");
        ResponseEntity<Map<String, Object>> resp = controller.listTools(req);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(resp.getBody()).containsEntry("code", 401);
    }

    @Test
    void listsToolsAndExecutesHealthWithValidA2aSecret() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/kkumz/mcp/tools");
        req.addHeader("X-Agent-Secret-Key", "test-a2a-secret-key");

        ResponseEntity<Map<String, Object>> toolsResp = controller.listTools(req);
        assertThat(toolsResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(toolsResp.getBody()).containsEntry("agent", "KKUMZ");
        assertThat((List<?>) toolsResp.getBody().get("tools")).hasSize(5);

        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(3, 5);
        ResponseEntity<Map<String, Object>> callResp = controller.callTool(
                Map.of("taskId", "t-1", "toolName", "kkumz_inspect_health"), req);
        assertThat(callResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(callResp.getBody()).containsEntry("status", "SUCCESS");
    }

    @Test
    void listTenantSitesAndIdeasUseCanonicalSchemaColumns() {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/kkumz/mcp/call");
        req.addHeader("X-Agent-Secret-Key", "test-a2a-secret-key");

        when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(Map.of("id", "site-1", "site_slug", "matcha", "site_name", "Matcha")));
        ResponseEntity<Map<String, Object>> siteResp = controller.callTool(
                Map.of("taskId", "t-sites", "toolName", "kkumz_list_tenant_sites"), req);
        assertThat(siteResp.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map<String, Object>> ideaResp = controller.callTool(
                Map.of("taskId", "t-ideas", "toolName", "kkumz_list_ideas"), req);
        assertThat(ideaResp.getStatusCode()).isEqualTo(HttpStatus.OK);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, org.mockito.Mockito.times(2)).queryForList(sqlCaptor.capture());
        List<String> executedSql = sqlCaptor.getAllValues();

        assertThat(executedSql.get(0))
                .contains("site_slug")
                .contains("site_name")
                .contains("ORDER BY created_at DESC")
                .doesNotContain("brand_name")
                .doesNotContain("create_time");
        assertThat(executedSql.get(1))
                .contains("FROM kkumz_idea")
                .contains("ORDER BY created_at DESC")
                .doesNotContain("create_time");
    }

    @Test
    void agentRosterQueriesSysPromptTemplateSsotAndReturnsFiveAgents() {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/kkumz/mcp/call");
        req.addHeader("X-Agent-Secret-Key", "test-a2a-secret-key");

        when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(
                Map.of("stageType", "NAMING", "templateCount", 1, "templateCode", "BRAND_NAMING_8X"),
                Map.of("stageType", "LOGO_SVG", "templateCount", 1, "templateCode", "VECTOR_SVG_LOGO_6X"),
                Map.of("stageType", "SPEC_FRS", "templateCount", 1, "templateCode", "FRS_SPEC_MARKDOWN"),
                Map.of("stageType", "BUILD_FIX", "templateCount", 1, "templateCode", "WEBIDE_AI_BUILD_FIXER"),
                Map.of("stageType", "CONCIERGE", "templateCount", 1, "templateCode", "SITE_CONCIERGE_CHAT")
        ));
        when(jdbcTemplate.queryForMap(anyString())).thenReturn(Map.of(
                "namingOutputs", 40,
                "logoOutputs", 30,
                "specVersions", 12,
                "aiBuildHeals", 2,
                "activeConciergeSites", 5
        ));

        ResponseEntity<Map<String, Object>> resp = controller.callTool(
                Map.of("taskId", "t-agents", "toolName", "kkumz_agent_roster"), req);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).containsEntry("status", "SUCCESS");
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) resp.getBody().get("data");
        assertThat(result).containsEntry("framework", "AgentScope Java").containsEntry("agentCount", 5);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> agents = (List<Map<String, Object>>) result.get("agents");
        assertThat(agents).extracting(a -> a.get("agentName")).containsExactly(
                "BrandNamingAgent",
                "SvgLogoDesignerAgent",
                "FrsArchitectAgent",
                "WebIdeBuildHealerAgent",
                "SiteConciergeAgent"
        );
        assertThat(agents.get(0)).containsEntry("templateCode", "BRAND_NAMING_8X").containsEntry("observedOutputCount", 40);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForList(sqlCaptor.capture());
        assertThat(sqlCaptor.getValue())
                .contains("FROM sys_prompt_template")
                .contains("app_code = 'KKUMZ'")
                .contains("del_flag = 0")
                .doesNotContain("kkumz_ai_prompt_template");
    }
}
