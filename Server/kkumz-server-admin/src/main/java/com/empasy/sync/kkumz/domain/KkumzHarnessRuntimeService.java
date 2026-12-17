package com.empasy.sync.kkumz.domain;

import com.empasy.sync.ai.core.memory.SlidingWindowMemory;
import com.empasy.sync.ai.harness.SyncHarnessAgentFactory;
import com.empasy.sync.ai.harness.SyncHarnessProfile;
import com.empasy.sync.ai.harness.compaction.HarnessCompactionAdapter;
import com.empasy.sync.ai.middleware.SyncAgentGuardrailMiddleware;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.model.Model;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.memory.compaction.CompactionConfig;
import io.agentscope.harness.agent.workspace.WorkspaceManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Mono;

import java.nio.file.Path;

/**
 * Kkumz AI 스튜디오용 AgentScope Harness 런타임 어댑터.
 *
 * <p>{@link SyncHarnessAgentFactory}, {@link CompactionConfig}({@link HarnessCompactionAdapter}),
 * {@link SyncAgentGuardrailMiddleware}를 표준 조합하여 Kkumz 멀티사이트 콘텐츠/챗봇 에이전트를 생성하고
 * 프롬프트 인젝션 방어 및 장문 컨텍스트 압축을 강제합니다.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkumzHarnessRuntimeService {

    private final SyncHarnessAgentFactory harnessAgentFactory;
    private final HarnessCompactionAdapter compactionAdapter;
    private final SyncAgentGuardrailMiddleware guardrailMiddleware;

    /**
     * Kkumz AI 스튜디오 세션용 {@link HarnessAgent}를 생성합니다.
     * 전사 표준 {@code SyncLlmAgentScopeModel}, {@code CompactionConfig}, {@code SyncAgentGuardrailMiddleware}가 적용됩니다.
     */
    public HarnessAgent createStudioHarnessAgent(
            String siteId,
            String stageType,
            String systemPrompt,
            Path workspaceDir) {
        return createToolEnabledStudioAgent(siteId, stageType, systemPrompt, workspaceDir, null, 0);
    }

    /**
     * Kkumz AI 스튜디오 단계용 도구(Toolkit) 장착 {@link HarnessAgent}를 생성합니다.
     *
     * <p>파일시스템/쉘 기본 도구를 차단하고 도메인 전용 원자적 {@link Toolkit}과 보안 가드레일만 장착합니다.</p>
     */
    public HarnessAgent createToolEnabledStudioAgent(
            String siteId,
            String stageType,
            String systemPrompt,
            Path workspaceDir,
            @Nullable Toolkit toolkit,
            int maxIters) {
        if (!StringUtils.hasText(siteId) || workspaceDir == null) {
            throw new IllegalArgumentException("siteId와 workspaceDir은 필수입니다.");
        }
        String safeStage = StringUtils.hasText(stageType) ? stageType.trim() : "GENERAL";
        SyncHarnessProfile.SyncHarnessProfileBuilder profileBuilder = SyncHarnessProfile.builder()
                .agentId("kkumz-" + siteId.trim() + "-" + safeStage.toLowerCase())
                .name("KkumzStudioHarnessAgent")
                .sysPrompt(StringUtils.hasText(systemPrompt)
                        ? systemPrompt
                        : "You are Kkumz AI Studio creative and multi-site assistant.")
                .workspacePath(workspaceDir)
                .enableCompaction(true)
                .enableToolResultEviction(true)
                .enableTracing(true)
                .enableGuardrail(true)
                .disableShellTool(true);
        if (toolkit != null) {
            profileBuilder.toolkit(toolkit)
                    .disableFilesystemTools(true)
                    .useRemoteFilesystem(false);
        }
        if (maxIters > 0) {
            profileBuilder.maxIters(maxIters);
        }
        return harnessAgentFactory.createAgent(profileBuilder.build());
    }

    /**
     * 사용자 입력에 대해 {@link SyncAgentGuardrailMiddleware} 프롬프트 인젝션 사전 검증을 수행합니다.
     */
    public String validatePromptInput(String userPrompt) {
        if (!StringUtils.hasText(userPrompt)) {
            throw new IllegalArgumentException("프롬프트 입력이 비어 있습니다.");
        }
        guardrailMiddleware.validatePromptSafety(userPrompt);
        return userPrompt;
    }

    /**
     * Kkumz 장기 세션 대화 메모리를 {@link CompactionConfig} 기준으로 구조적 압축합니다.
     */
    public Mono<HarnessCompactionAdapter.CompactionOutcome> compactStudioHistory(
            SlidingWindowMemory memory,
            Model model,
            String sessionId,
            @Nullable Path workspaceDir,
            @Nullable CompactionConfig customConfig) {
        RuntimeContext ctx = RuntimeContext.builder()
                .sessionId(StringUtils.hasText(sessionId) ? sessionId.trim() : "kkumz-studio-session")
                .build();
        WorkspaceManager ws = workspaceDir != null
                ? new WorkspaceManager(workspaceDir, new io.agentscope.harness.agent.filesystem.local.LocalFilesystem(workspaceDir))
                : null;
        return compactionAdapter.compactSlidingWindow(memory, model, ctx, ws, customConfig, "kkumz-studio-agent")
                .doFinally(sig -> {
                    if (ws != null) {
                        ws.close();
                    }
                });
    }

    /**
     * 지정 {@link HarnessAgent}에 사용자 메시지를 실행하고 최종 응답 텍스트를 반환합니다.
     */
    public Mono<String> runGuardedStudioTurn(
            HarnessAgent agent,
            String userId,
            String sessionId,
            String userPrompt) {
        validatePromptInput(userPrompt);
        RuntimeContext ctx = RuntimeContext.builder()
                .userId(StringUtils.hasText(userId) ? userId.trim() : "kkumz-user")
                .sessionId(StringUtils.hasText(sessionId) ? sessionId.trim() : "kkumz-session")
                .build();
        return harnessAgentFactory.streamTypedEvents(agent, userPrompt, ctx)
                .filter(ev -> "TEXT_DELTA".equals(ev.getEventType()) && StringUtils.hasText(ev.getDelta()))
                .map(ev -> ev.getDelta())
                .reduce("", String::concat);
    }

    public CompactionConfig getCompactionConfig(@Nullable Model model) {
        return compactionAdapter.buildDefaultCompactionConfig(model);
    }
}
