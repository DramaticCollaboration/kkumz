package com.empasy.sync.kkumz.domain;

import com.empasy.sync.ai.harness.compaction.HarnessCompactionAdapter;
import com.empasy.sync.core.common.config.SystemConfigHolder;
import com.empasy.sync.core.i18n.SyncI18nPromptHelper;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.lang.Nullable;
import reactor.core.publisher.Mono;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Kkumz AI 스튜디오 및 멀티사이트 에이전트 실행 게이트웨이 (AgentScope Java Harness 기반)
 * - DB(kkumz_ai_prompt_template)에 등록된 단계별 프롬프트 템플릿 및 금지어 정책을 단일 원천으로 조회하여 실행
 * - SyncHarnessAgentFactory + CompactionConfig + SyncAgentGuardrailMiddleware 연동
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkumzAiGatewayService implements ApplicationContextAware {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<Model> agentScopeModelProvider;

    @Nullable
    private volatile KkumzHarnessRuntimeService harnessRuntimeService;

    @Override
    public void setApplicationContext(ApplicationContext ctx) throws BeansException {
        this.harnessRuntimeService = ctx.getBeanProvider(KkumzHarnessRuntimeService.class).getIfAvailable();
    }

    public void setHarnessRuntimeService(@Nullable KkumzHarnessRuntimeService harnessRuntimeService) {
        this.harnessRuntimeService = harnessRuntimeService;
    }

    /**
     * Kkumz AI 스튜디오 단계용 {@link HarnessAgent}를 전사 공통 팩토리({@code SyncHarnessAgentFactory})로 생성합니다.
     */
    public HarnessAgent createStudioHarnessAgent(String siteId, String stageType, String systemPrompt, Path workspaceDir) {
        KkumzHarnessRuntimeService svc = this.harnessRuntimeService;
        if (svc == null) {
            throw new IllegalStateException("KkumzHarnessRuntimeService가 구성되지 않았습니다.");
        }
        return svc.createStudioHarnessAgent(siteId, stageType, systemPrompt, workspaceDir);
    }

    /**
     * {@code SyncAgentGuardrailMiddleware} 인젝션 검증 및 {@code CompactionConfig} 적용 하에 스튜디오 턴을 실행합니다.
     */
    public Mono<String> runGuardedStudioHarnessTurn(
            HarnessAgent agent, String userId, String sessionId, String userPrompt) {
        KkumzHarnessRuntimeService svc = this.harnessRuntimeService;
        if (svc == null) {
            return Mono.error(new IllegalStateException("KkumzHarnessRuntimeService가 구성되지 않았습니다."));
        }
        return svc.runGuardedStudioTurn(agent, userId, sessionId, userPrompt);
    }

    public Mono<HarnessCompactionAdapter.CompactionOutcome> compactStudioConversation(
            com.empasy.sync.ai.core.memory.SlidingWindowMemory memory,
            Model model,
            String sessionId,
            @Nullable Path workspaceDir) {
        KkumzHarnessRuntimeService svc = this.harnessRuntimeService;
        if (svc == null) {
            return Mono.error(new IllegalStateException("KkumzHarnessRuntimeService가 구성되지 않았습니다."));
        }
        return svc.compactStudioHistory(memory, model, sessionId, workspaceDir, null);
    }
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    @Value("${kkumz.ai.llm.base-url:}")
    private String llmBaseUrl;

    @Value("${kkumz.ai.llm.api-key:}")
    private String llmApiKey;

    @Value("${kkumz.ai.llm.model:}")
    private String defaultModelName;

    @Value("${kkumz.ai.llm.image-model:gemini-2.5-flash-image}")
    private String defaultImageModelName;

    @Value("${kkumz.ai.llm.timeout-seconds:${agentscope.llm.timeout-seconds:120}}")
    private long configuredFallbackTimeoutSeconds;

    @Getter
    @Builder
    public static class GeneratedImageResult {
        private final byte[] bytes;
        private final String mimeType;
        private final String model;
        private final String revisedPrompt;
    }

    public boolean isGatewayConfigured() {
        return llmBaseUrl != null && !llmBaseUrl.isBlank() && llmApiKey != null && !llmApiKey.isBlank();
    }

    private String resolveDefaultModelName() {
        String configured = (defaultModelName != null && !defaultModelName.isBlank()) ? defaultModelName.trim() : "morph-glm53flash";
        return SystemConfigHolder.getValue("kkumz.ai.default-model", configured);
    }

    public String resolveDefaultImageModelName() {
        String configured = (defaultImageModelName != null && !defaultImageModelName.isBlank())
                ? defaultImageModelName.trim()
                : "gemini-2.5-flash-image";
        return SystemConfigHolder.getValue("kkumz.ai.image-model", configured);
    }

    Duration resolveDefaultTimeout() {
        long fallbackSeconds = configuredFallbackTimeoutSeconds > 0 ? configuredFallbackTimeoutSeconds : 120L;
        Duration configured = SystemConfigHolder.getDurationSeconds("kkumz.ai.timeout-seconds", fallbackSeconds);
        return configured.getSeconds() > 0 ? configured : Duration.ofSeconds(fallbackSeconds);
    }

    Duration resolveStageTimeout(long minimumSeconds) {
        Duration defaultTimeout = resolveDefaultTimeout();
        Duration minDuration = Duration.ofSeconds(Math.max(1L, minimumSeconds));
        return defaultTimeout.compareTo(minDuration) >= 0 ? defaultTimeout : minDuration;
    }

    public Map<String, Object> loadActiveTemplateByStage(String stageType) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT id,
                       template_code AS "templateCode",
                       template_name AS "templateName",
                       stage_type AS "stageType",
                       model_name AS "modelName",
                       temperature,
                       system_prompt AS "systemPrompt",
                       user_prompt_template AS "userPromptTemplate",
                       forbidden_words_json::text AS "forbiddenWordsJson"
                FROM kkumz_ai_prompt_template
                WHERE stage_type = ? AND status = 'ACTIVE'
                ORDER BY updated_at DESC
                LIMIT 1
                """, stageType);
        if (rows.isEmpty()) {
            throw new IllegalStateException("활성화된 AI 프롬프트 템플릿이 DB(kkumz_ai_prompt_template)에 존재하지 않습니다: stageType=" + stageType);
        }
        return rows.get(0);
    }

    public List<String> extractForbiddenWords(Map<String, Object> templateRow) {
        if (templateRow == null || templateRow.get("forbiddenWordsJson") == null) {
            return List.of();
        }
        try {
            return objectMapper.readValue(String.valueOf(templateRow.get("forbiddenWordsJson")), new TypeReference<List<String>>() {});
        } catch (Exception e) {
            throw new IllegalStateException("금지어 JSON 파싱에 실패했습니다.", e);
        }
    }

    public void validateAgainstForbiddenWords(String text, List<String> forbiddenWords) {
        if (text == null || text.isBlank() || forbiddenWords == null || forbiddenWords.isEmpty()) {
            return;
        }
        String lower = text.toLowerCase();
        for (String forbidden : forbiddenWords) {
            if (forbidden != null && !forbidden.isBlank() && lower.contains(forbidden.trim().toLowerCase())) {
                throw new IllegalArgumentException("금지어 정책에 위배되는 키워드가 포함되어 있습니다: " + forbidden);
            }
        }
    }

    public String executeStagePrompt(String stageType, Map<String, String> variables) {
        return executeStagePrompt(stageType, variables, null, null);
    }

    public String executeStagePrompt(
            String stageType,
            Map<String, String> variables,
            Duration timeoutOverride,
            Integer maxTokensOverride
    ) {
        Map<String, Object> template = loadActiveTemplateByStage(stageType);
        List<String> forbiddenWords = extractForbiddenWords(template);
        for (String val : variables.values()) {
            validateAgainstForbiddenWords(val, forbiddenWords);
        }

        String systemPrompt = SyncI18nPromptHelper.appendCurrentLocaleDirective(
                String.valueOf(template.getOrDefault("systemPrompt", "")));
        String userPrompt = String.valueOf(template.getOrDefault("userPromptTemplate", ""));
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            String value = entry.getValue() != null ? entry.getValue() : "";
            userPrompt = userPrompt.replace(placeholder, value);
        }

        String modelName = String.valueOf(template.getOrDefault("modelName", ""));
        if (modelName.isBlank()) {
            modelName = resolveDefaultModelName();
        }
        double temperature = 0.7;
        if (template.get("temperature") instanceof Number num) {
            temperature = num.doubleValue();
        }

        List<Msg> messages = List.of(
                createMsg(MsgRole.SYSTEM, systemPrompt),
                createMsg(MsgRole.USER, userPrompt)
        );
        if (timeoutOverride == null && maxTokensOverride == null) {
            return dispatchMessages(messages, modelName, temperature);
        }
        return dispatchMessages(messages, modelName, temperature, timeoutOverride, maxTokensOverride);
    }

    public String dispatchMessages(List<Msg> messages, String modelName, double temperature) {
        return dispatchMessages(messages, modelName, temperature, resolveDefaultTimeout(), null);
    }

    public String dispatchMessages(
            List<Msg> messages,
            String modelName,
            double temperature,
            Duration timeoutOverride,
            Integer maxTokensOverride
    ) {
        Duration effectiveTimeout = (timeoutOverride != null && !timeoutOverride.isNegative() && !timeoutOverride.isZero())
                ? timeoutOverride
                : resolveDefaultTimeout();

        Model registeredModel = agentScopeModelProvider != null ? agentScopeModelProvider.getIfAvailable() : null;
        if (registeredModel != null) {
            ChatResponse response = registeredModel.stream(messages, List.of(), GenerateOptions.builder().build())
                    .blockLast(effectiveTimeout);
            if (response != null && response.getContent() != null) {
                StringBuilder sb = new StringBuilder();
                for (ContentBlock block : response.getContent()) {
                    if (block instanceof TextBlock tb) {
                        sb.append(tb.getText());
                    }
                }
                String content = stripCodeFence(sb.toString());
                if (!content.isBlank()) {
                    return content;
                }
            }
        }

        if (llmBaseUrl == null || llmBaseUrl.isBlank()) {
            throw new IllegalStateException("LLM 게이트웨이 URL(kkumz.ai.llm.base-url)이 설정되지 않았습니다.");
        }
        if (llmApiKey == null || llmApiKey.isBlank()) {
            throw new IllegalStateException("LLM API Key(kkumz.ai.llm.api-key)가 설정되지 않았습니다.");
        }
        String resolvedModel = (modelName != null && !modelName.isBlank()) ? modelName : resolveDefaultModelName();
        if (resolvedModel == null || resolvedModel.isBlank()) {
            throw new IllegalStateException("LLM 모델명이 설정되지 않았습니다.");
        }

        String endpoint = llmBaseUrl.endsWith("/chat/completions")
                ? llmBaseUrl
                : (llmBaseUrl.endsWith("/") ? llmBaseUrl + "chat/completions" : llmBaseUrl + "/chat/completions");

        try {
            List<Map<String, String>> reqMessages = new ArrayList<>();
            for (Msg msg : messages) {
                String role = "user";
                if (msg.getRole() == MsgRole.SYSTEM) {
                    role = "system";
                } else if (msg.getRole() == MsgRole.ASSISTANT) {
                    role = "assistant";
                }
                reqMessages.add(Map.of("role", role, "content", extractText(msg)));
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", resolvedModel);
            payload.put("messages", reqMessages);
            payload.put("temperature", temperature);
            payload.put("enable_thinking", false);
            if (maxTokensOverride != null && maxTokensOverride > 0) {
                payload.put("max_tokens", maxTokensOverride);
            }

            String requestBody = objectMapper.writeValueAsString(payload);
            long startMs = System.currentTimeMillis();
            log.info("[KkumzAiGateway] LLM 호출 시작: model={}, payloadChars={}, timeoutSec={}, maxTokens={}",
                    resolvedModel, requestBody.length(), effectiveTimeout.toSeconds(), maxTokensOverride);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + llmApiKey.trim())
                    .header("X-Agent-Id", "KKUMZ_STUDIO")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .timeout(effectiveTimeout)
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            long elapsedMs = System.currentTimeMillis() - startMs;
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                JsonNode root = objectMapper.readTree(response.body());
                JsonNode choices = root.path("choices");
                if (choices.isArray() && !choices.isEmpty()) {
                    String content = choices.get(0).path("message").path("content").asText("");
                    if (!content.isBlank()) {
                        log.info("[KkumzAiGateway] LLM 호출 완료: model={}, elapsedMs={}, responseChars={}",
                                resolvedModel, elapsedMs, content.length());
                        return stripCodeFence(content);
                    }
                }
                throw new IllegalStateException("LLM 게이트웨이 응답에 유효한 choices 콘텐츠가 없습니다.");
            }
            throw new IllegalStateException("LLM 게이트웨이 호출 실패 (HTTP " + response.statusCode() + "): " + response.body());
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            String reason = (e.getMessage() != null && !e.getMessage().isBlank()) ? e.getMessage() : e.getClass().getSimpleName();
            throw new IllegalStateException("LLM 게이트웨이 통신 중 오류가 발생했습니다 (" + endpoint + "): " + reason, e);
        }
    }

    /**
     * SyncLLM 게이트웨이 {@code POST /v1/images/generations} 엔드포인트를 호출하여 도메인 맞춤 이미지를 생성합니다.
     */
    public GeneratedImageResult generateImage(String prompt, String size, String modelOverride) {
        if (prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException("이미지 생성 프롬프트는 비어 있을 수 없습니다.");
        }
        if (llmBaseUrl == null || llmBaseUrl.isBlank()) {
            throw new IllegalStateException("LLM 게이트웨이 URL(kkumz.ai.llm.base-url)이 설정되지 않았습니다.");
        }
        if (llmApiKey == null || llmApiKey.isBlank()) {
            throw new IllegalStateException("LLM API Key(kkumz.ai.llm.api-key)가 설정되지 않았습니다.");
        }

        String resolvedModel = (modelOverride != null && !modelOverride.isBlank())
                ? modelOverride.trim()
                : resolveDefaultImageModelName();
        String effectiveSize = (size != null && !size.isBlank()) ? size.trim() : "1024x768";
        String endpoint = resolveImageEndpoint(llmBaseUrl);

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", resolvedModel);
            payload.put("prompt", prompt.trim());
            payload.put("size", effectiveSize);
            payload.put("n", 1);
            payload.put("response_format", "b64_json");

            String requestBody = objectMapper.writeValueAsString(payload);
            long startMs = System.currentTimeMillis();
            log.info("[KkumzAiGateway] AI 이미지 생성 시작: model={}, size={}, promptChars={}",
                    resolvedModel, effectiveSize, prompt.trim().length());

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + llmApiKey.trim())
                    .header("X-Agent-Id", "KKUMZ_STUDIO")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .timeout(Duration.ofSeconds(75))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            long elapsedMs = System.currentTimeMillis() - startMs;
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("AI 이미지 게이트웨이 호출 실패 (HTTP " + response.statusCode() + "): " + response.body());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode dataArr = root.path("data");
            if (!dataArr.isArray() || dataArr.isEmpty()) {
                throw new IllegalStateException("AI 이미지 게이트웨이 응답에 data 항목이 비어 있습니다.");
            }
            JsonNode first = dataArr.get(0);
            String actualModel = root.path("model").asText(resolvedModel);
            String revisedPrompt = first.path("revised_prompt").asText("");
            String mimeType = first.path("mime_type").asText("image/png");
            byte[] imageBytes = null;

            String b64 = first.path("b64_json").asText("");
            if (!b64.isBlank()) {
                String cleanB64 = b64.contains(",") ? b64.substring(b64.indexOf(',') + 1) : b64;
                imageBytes = java.util.Base64.getDecoder().decode(cleanB64.trim());
            } else {
                String imageUrl = first.path("url").asText("");
                if (!imageUrl.isBlank()) {
                    URI imgUri = URI.create(imageUrl.trim());
                    String scheme = imgUri.getScheme() != null ? imgUri.getScheme().toLowerCase(java.util.Locale.ROOT) : "";
                    if (!"https".equals(scheme) && !"http".equals(scheme)) {
                        throw new IllegalStateException("허용되지 않은 이미지 다운로드 스킴입니다: " + scheme);
                    }
                    HttpRequest imgReq = HttpRequest.newBuilder()
                            .uri(imgUri)
                            .timeout(Duration.ofSeconds(30))
                            .GET()
                            .build();
                    HttpResponse<byte[]> imgResp = httpClient.send(imgReq, HttpResponse.BodyHandlers.ofByteArray());
                    if (imgResp.statusCode() < 200 || imgResp.statusCode() >= 300 || imgResp.body() == null || imgResp.body().length == 0) {
                        throw new IllegalStateException("생성된 이미지 URL 다운로드 실패 (HTTP " + imgResp.statusCode() + ")");
                    }
                    if (imgResp.body().length > 15 * 1024 * 1024) {
                        throw new IllegalStateException("생성된 이미지 크기가 허용 한도(15MB)를 초과했습니다.");
                    }
                    imageBytes = imgResp.body();
                    String contentType = imgResp.headers().firstValue("Content-Type").orElse("");
                    if (contentType.toLowerCase(java.util.Locale.ROOT).startsWith("image/")) {
                        mimeType = contentType.split(";")[0].trim();
                    }
                }
            }

            if (imageBytes == null || imageBytes.length == 0) {
                throw new IllegalStateException("AI 이미지 게이트웨이에서 유효한 이미지 바이너리를 수신하지 못했습니다.");
            }
            log.info("[KkumzAiGateway] AI 이미지 생성 완료: model={}, elapsedMs={}, bytes={}, mime={}",
                    actualModel, elapsedMs, imageBytes.length, mimeType);
            return GeneratedImageResult.builder()
                    .bytes(imageBytes)
                    .mimeType(mimeType)
                    .model(actualModel)
                    .revisedPrompt(revisedPrompt)
                    .build();
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            String reason = (e.getMessage() != null && !e.getMessage().isBlank()) ? e.getMessage() : e.getClass().getSimpleName();
            throw new IllegalStateException("AI 이미지 생성 게이트웨이 통신 오류 (" + endpoint + "): " + reason, e);
        }
    }

    private String resolveImageEndpoint(String rawBaseUrl) {
        String trimmed = rawBaseUrl.trim().replaceAll("/+$", "");
        if (trimmed.endsWith("/images/generations")) {
            return trimmed;
        }
        if (trimmed.endsWith("/chat/completions")) {
            trimmed = trimmed.substring(0, trimmed.length() - "/chat/completions".length());
        }
        return trimmed + "/images/generations";
    }

    private Msg createMsg(MsgRole role, String text) {
        return Msg.builder()
                .role(role)
                .content(List.of(TextBlock.builder().text(text != null ? text : "").build()))
                .build();
    }

    private String extractText(Msg msg) {
        if (msg == null || msg.getContent() == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (ContentBlock block : msg.getContent()) {
            if (block instanceof TextBlock tb) {
                sb.append(tb.getText());
            }
        }
        return sb.toString();
    }

    private String stripCodeFence(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        java.util.regex.Matcher fenceMatcher = java.util.regex.Pattern
                .compile("```(?:json|markdown|html|xml|svg)?\\s*\\r?\\n?([\\s\\S]*?)\\r?\\n?```", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(trimmed);
        if (fenceMatcher.find()) {
            return fenceMatcher.group(1).trim();
        }
        trimmed = trimmed.replaceFirst("^```(?:json|markdown|html|xml|svg)?\\s*\\r?\\n?", "");
        trimmed = trimmed.replaceFirst("\\r?\\n?```$", "");
        return trimmed.trim();
    }
}
