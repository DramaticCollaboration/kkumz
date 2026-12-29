package com.empasy.sync.kkumz.domain;

import com.empasy.sync.ai.harness.relay.SyncVerseHarnessRelayClient;
import com.empasy.sync.kkumz.domain.KkumzWorkspaceService.KkumzWorkspaceForkRequest;
import com.empasy.sync.kkumz.domain.KkumzWorkspaceService.KkumzWorkspaceShareRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("W4/W2: KkumzWorkspaceService 크리에이터 템플릿 공유(RUN/EDIT/FORK) 및 세션 릴레이 단위 테스트")
class KkumzWorkspaceServiceTest {

    @Test
    @DisplayName("비공개 템플릿 미인가 Fork 차단, FORK ACL 인가 후 복제 및 SyncVerse 세션 이벤트 릴레이 검증")
    @SuppressWarnings("unchecked")
    void workspaceShareForkAclAndRelay() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SyncVerseHarnessRelayClient relay = mock(SyncVerseHarnessRelayClient.class);
        ObjectProvider<SyncVerseHarnessRelayClient> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(relay);

        KkumzWorkspaceService svc = new KkumzWorkspaceService(jdbc, new ObjectMapper(), provider, null);

        Map<String, Object> sourceRow = Map.of(
                "id", "kzw_src_001",
                "title", "로스터리 브랜드 키트",
                "brand_name", "모닝브루",
                "site_type", "COMMERCE",
                "owner_user", "creator-a",
                "persona_markdown", "# Brand Persona",
                "design_tokens_json", "{\"primary\":\"#0f766e\"}",
                "sections_spec_json", "[]",
                "visibility", "PRIVATE"
        );
        when(jdbc.queryForList(contains("FROM kz_workspace_asset WHERE id = ?"), eq("kzw_src_001")))
                .thenReturn(List.of(sourceRow));
        when(jdbc.queryForObject(contains("FROM kz_workspace_share_acl"), eq(Integer.class), eq("kzw_src_001"), eq("creator-b")))
                .thenReturn(0);

        // Unauthorized fork blocked
        assertThrows(SecurityException.class, () -> svc.forkWorkspace("kzw_src_001",
                KkumzWorkspaceForkRequest.builder().forkedBy("creator-b").build()));

        // Grant FORK permission
        when(jdbc.update(contains("INSERT INTO kz_workspace_share_acl"), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);
        Map<String, Object> acl = svc.shareWorkspace("kzw_src_001", KkumzWorkspaceShareRequest.builder()
                .granteeType("USER").granteeId("creator-b").permission("FORK").grantedBy("creator-a").build());
        assertEquals("FORK", acl.get("permission"));

        // Now authorized fork succeeds and emits Session Chat event (caller-supplied verseBaseUrl stripped for SSRF protection)
        when(jdbc.queryForObject(contains("FROM kz_workspace_share_acl"), eq(Integer.class), eq("kzw_src_001"), eq("creator-b")))
                .thenReturn(1);
        when(jdbc.update(contains("INSERT INTO kz_workspace_asset"), any(Object[].class))).thenReturn(1);
        when(jdbc.update(contains("SET fork_count = fork_count + 1"), any(), eq("kzw_src_001"))).thenReturn(1);
        when(jdbc.queryForList(contains("FROM kz_workspace_asset WHERE id = ?"), anyString()))
                .thenAnswer(inv -> {
                    String argId = inv.getArgument(1, String.class);
                    if ("kzw_src_001".equals(argId)) {
                        return List.of(sourceRow);
                    }
                    return List.of(Map.of("id", argId, "title", "세컨드 로스터리", "parent_workspace_id", "kzw_src_001"));
                });
        when(relay.emitSessionEvent(isNull(), eq("sess-kz-1"), anyString(), eq("KKUMZ"),
                eq("KKUMZ_WORKSPACE_FORKED"), eq("creator-b"), anyString(), any()))
                .thenReturn(new ObjectMapper().readTree("{\"success\":true}"));

        Map<String, Object> forked = svc.forkWorkspace("kzw_src_001", KkumzWorkspaceForkRequest.builder()
                .forkedBy("creator-b")
                .newTitle("세컨드 로스터리")
                .sessionId("sess-kz-1")
                .verseBaseUrl("https://verse.internal.example")
                .build());
        assertEquals("kzw_src_001", forked.get("parent_workspace_id"));
        verify(relay).emitSessionEvent(isNull(), eq("sess-kz-1"), anyString(),
                eq("KKUMZ"), eq("KKUMZ_WORKSPACE_FORKED"), eq("creator-b"), anyString(), any());
    }
}
