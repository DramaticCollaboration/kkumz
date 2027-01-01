package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.common.config.SystemConfigHolder;
import com.empasy.sync.core.i18n.SyncI18nPromptHelper;
import com.empasy.sync.core.prompt.dto.SysPromptDTO;
import com.empasy.sync.core.prompt.dto.SysPromptRenderResultDTO;
import com.empasy.sync.core.prompt.service.SystemPromptHolder;
import com.empasy.sync.core.prompt.service.SystemPromptService;
import com.empasy.sync.kkumz.common.LlmGatewayException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.agentscope.core.message.Base64Source;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.ImageBlock;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ToolSchema;
import io.agentscope.core.tool.ToolCallParam;
import io.agentscope.core.tool.Toolkit;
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
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Kkumz AI 스튜디오 및 멀티사이트 에이전트 실행 게이트웨이 (AgentScope Java 기반)
 * - 전사 표준 DB(sys_prompt_template / SystemPromptHolder)에 등록된 프롬프트 템플릿을 단일 원천으로 조회하여 실행
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkumzAiGatewayService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<Model> agentScopeModelProvider;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    @Value("${kkumz.ai.llm.provider:${agentscope.llm.provider:syncllm}}")
    private String llmProvider;

    @Value("${kkumz.ai.llm.base-url:}")
    private String llmBaseUrl;

    @Value("${kkumz.ai.llm.api-key:}")
    private String llmApiKey;

    @Value("${kkumz.ai.llm.model:}")
    private String defaultModelName;

    @Value("${kkumz.ai.llm.vision-model:}")
    private String defaultVisionModelName;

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

    @Getter
    @Builder
    public static class ImageInput {
        private final byte[] bytes;
        private final String mimeType;
        private final String label;
    }

    public String resolveLlmProvider() {
        String configured = (llmProvider != null && !llmProvider.isBlank()) ? llmProvider.trim() : "syncllm";
        return SystemConfigHolder.getValue("kkumz.ai.llm.provider", configured).trim().toLowerCase(Locale.ROOT);
    }

    private static final java.util.List<String> THINKING_TOGGLE_MODEL_PREFIXES =
            java.util.List.of("qwen", "morph", "deepseek");

    boolean shouldInjectDisableThinking(String modelName) {
        String provider = resolveLlmProvider();
        if ("openai".equals(provider) || "gemini".equals(provider)) {
            return false;
        }
        if (llmBaseUrl != null) {
            String lowerUrl = llmBaseUrl.toLowerCase(Locale.ROOT);
            if (lowerUrl.contains("api.openai.com") || lowerUrl.contains("generativelanguage.googleapis.com")) {
                return false;
            }
        }
        String lowerModel = modelName != null ? modelName.trim().toLowerCase(Locale.ROOT) : "";
        return THINKING_TOGGLE_MODEL_PREFIXES.stream().anyMatch(lowerModel::startsWith);
    }

    String normalizeImageSizeForProvider(String requestedSize, String modelName) {
        String effective = (requestedSize != null && !requestedSize.isBlank()) ? requestedSize.trim() : "1024x768";
        String provider = resolveLlmProvider();
        String lowerModel = modelName != null ? modelName.toLowerCase(Locale.ROOT) : "";
        boolean openAiStyle = "openai".equals(provider)
                || (llmBaseUrl != null && llmBaseUrl.toLowerCase(Locale.ROOT).contains("api.openai.com"))
                || lowerModel.startsWith("gpt-image")
                || lowerModel.startsWith("dall-e");
        if (!openAiStyle) {
            return effective;
        }
        if ("1344x768".equals(effective)) {
            return lowerModel.startsWith("dall-e") ? "1792x1024" : "1536x1024";
        }
        if ("1024x768".equals(effective)) {
            return "1024x1024";
        }
        return effective;
    }

    public boolean isGatewayConfigured() {
        return llmBaseUrl != null && !llmBaseUrl.isBlank() && llmApiKey != null && !llmApiKey.isBlank();
    }

    String sanitizeModelName(Object raw, String fallback) {
        if (raw == null) {
            return fallback;
        }
        String s = String.valueOf(raw).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return fallback;
        }
        return s;
    }

    private String resolveDefaultModelName() {
        String configured = (defaultModelName != null && !defaultModelName.isBlank()) ? defaultModelName.trim() : "morph-glm53flash";
        return SystemConfigHolder.getValue("kkumz.ai.default-model", configured);
    }

    public String resolveDefaultVisionModelName() {
        String configured = (defaultVisionModelName != null && !defaultVisionModelName.isBlank())
                ? defaultVisionModelName.trim()
                : resolveDefaultModelName();
        return SystemConfigHolder.getValue("kkumz.ai.vision-model", configured);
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
        if (stageType == null || stageType.isBlank()) {
            throw new IllegalArgumentException("프롬프트 단계 또는 코드(stageType)는 필수입니다.");
        }
        String key = stageType.trim();

        // 1. 전사 표준 SystemPromptHolder(sys_prompt_template 런타임 캐시/카탈로그) 우선 조회
        SysPromptDTO holderDto = findInSystemPromptHolder(key);
        if (holderDto != null) {
            return toTemplateMap(holderDto);
        }

        // 2. 전사 표준 sys_prompt_template 테이블 단일 원천 조회 (category 또는 prompt_code 일치)
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT id,
                       prompt_code AS "templateCode",
                       prompt_name AS "templateName",
                       category AS "stageType",
                       model_override AS "modelName",
                       temperature,
                       system_prompt AS "systemPrompt",
                       user_prompt_template AS "userPromptTemplate"
                FROM sys_prompt_template
                WHERE app_code = 'KKUMZ'
                  AND (category = ? OR prompt_code = ?)
                  AND status = 'ACTIVE'
                  AND del_flag = 0
                ORDER BY update_time DESC
                LIMIT 1
                """, key, key);
        if (rows.isEmpty()) {
            throw new IllegalStateException("활성화된 AI 프롬프트 템플릿이 DB(sys_prompt_template)에 존재하지 않습니다: stageType=" + key);
        }
        return rows.get(0);
    }

    private SysPromptDTO findInSystemPromptHolder(String stageOrCode) {
        SystemPromptService activeSvc = SystemPromptHolder.getActiveService();
        if (activeSvc != null) {
            try {
                SysPromptDTO byCode = activeSvc.getByPromptCode(stageOrCode);
                if (byCode != null && "ACTIVE".equalsIgnoreCase(byCode.getStatus())) {
                    return byCode;
                }
            } catch (Exception e) {
                log.debug("SystemPromptHolder 코드 조회 생략 ({}): {}", stageOrCode, e.getMessage());
            }
        }
        Map<String, SysPromptDTO> builtIn = SystemPromptHolder.getBuiltInCatalog();
        SysPromptDTO direct = builtIn.get(stageOrCode);
        if (direct != null && !"INACTIVE".equalsIgnoreCase(direct.getStatus())) {
            return direct;
        }
        for (SysPromptDTO candidate : builtIn.values()) {
            if (candidate != null
                    && !"INACTIVE".equalsIgnoreCase(candidate.getStatus())
                    && stageOrCode.equalsIgnoreCase(candidate.getCategory())) {
                return candidate;
            }
        }
        return null;
    }

    private Map<String, Object> toTemplateMap(SysPromptDTO dto) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", dto.getId());
        map.put("templateCode", dto.getPromptCode());
        map.put("templateName", dto.getPromptName());
        map.put("stageType", dto.getCategory());
        map.put("modelName", dto.getModelOverride() != null ? dto.getModelOverride() : "");
        map.put("temperature", dto.getTemperature() != null ? dto.getTemperature() : 0.7);
        map.put("systemPrompt", dto.getSystemPrompt() != null ? dto.getSystemPrompt() : "");
        map.put("userPromptTemplate", dto.getUserPromptTemplate() != null ? dto.getUserPromptTemplate() : "");
        return map;
    }

    /**
     * 전사 표준 {@link SystemPromptHolder} / {@code sys_prompt_template}에서 프롬프트 코드로 렌더링해 실행합니다.
     */
    public String executePromptByCode(String promptCode, Map<String, Object> variables) {
        SysPromptRenderResultDTO rendered = renderPromptByCode(promptCode, variables);
        String systemPrompt = SyncI18nPromptHelper.appendCurrentLocaleDirective(
                rendered.getRenderedSystemPrompt() != null ? rendered.getRenderedSystemPrompt() : "");
        String userPrompt = rendered.getRenderedUserPrompt() != null ? rendered.getRenderedUserPrompt() : "";
        String modelName = sanitizeModelName(rendered.getModelOverride(), resolveDefaultModelName());
        double temperature = rendered.getTemperature() != null ? rendered.getTemperature().doubleValue() : 0.2;
        return dispatchMessages(
                List.of(createMsg(MsgRole.SYSTEM, systemPrompt), createMsg(MsgRole.USER, userPrompt)),
                modelName,
                temperature
        );
    }

    /**
     * {@link SystemPromptHolder} 우선 조회 후 DB {@code sys_prompt_template}을 통해 프롬프트 변수를 치환합니다.
     * 템플릿이 존재하지 않으면 Fail-Fast {@link IllegalStateException}을 발생시킵니다.
     */
    public SysPromptRenderResultDTO renderPromptByCode(String promptCode, Map<String, Object> variables) {
        if (promptCode == null || promptCode.isBlank()) {
            throw new IllegalArgumentException("프롬프트 코드(promptCode)는 필수입니다.");
        }
        String key = promptCode.trim();
        if (SystemPromptHolder.getActiveService() != null || SystemPromptHolder.getBuiltInCatalog().containsKey(key)) {
            return SystemPromptHolder.requireRendered(key, variables);
        }
        Map<String, Object> tpl = loadActiveTemplateByStage(key);
        String renderedSys = SystemPromptHolder.substituteVariables(
                String.valueOf(tpl.getOrDefault("systemPrompt", "")), variables);
        String renderedUsr = SystemPromptHolder.substituteVariables(
                String.valueOf(tpl.getOrDefault("userPromptTemplate", "")), variables);
        if (renderedSys.isBlank() && renderedUsr.isBlank()) {
            throw new IllegalStateException("DB 프롬프트 템플릿(sys_prompt_template)의 내용이 비어 있습니다: " + key);
        }
        Double temp = tpl.get("temperature") instanceof Number n ? n.doubleValue() : 0.2;
        return SysPromptRenderResultDTO.builder()
                .promptCode(key)
                .renderedSystemPrompt(renderedSys)
                .renderedUserPrompt(renderedUsr)
                .modelOverride(sanitizeModelName(tpl.get("modelName"), ""))
                .temperature(temp)
                .valid(true)
                .build();
    }

    public List<String> extractForbiddenWords(Map<String, Object> templateRow) {
        if (templateRow == null) {
            return List.of();
        }
        if (templateRow.get("forbiddenWordsJson") != null) {
            try {
                return objectMapper.readValue(String.valueOf(templateRow.get("forbiddenWordsJson")), new TypeReference<List<String>>() {});
            } catch (Exception e) {
                throw new IllegalStateException("금지어 JSON 파싱에 실패했습니다.", e);
            }
        }
        String stageType = templateRow.get("stageType") != null
                ? String.valueOf(templateRow.get("stageType")).trim().toUpperCase(Locale.ROOT)
                : "";
        if (stageType.isBlank()) {
            return List.of();
        }
        String cfgJson = SystemConfigHolder.getValue("kkumz.ai.stage-forbidden-words-json", "");
        if (cfgJson == null || cfgJson.isBlank()) {
            return List.of();
        }
        try {
            Map<String, List<String>> policyMap = objectMapper.readValue(cfgJson, new TypeReference<Map<String, List<String>>>() {});
            List<String> words = policyMap.get(stageType);
            return words != null ? words : List.of();
        } catch (Exception e) {
            throw new IllegalStateException("kkumz.ai.stage-forbidden-words-json 정책 파싱에 실패했습니다.", e);
        }
    }

    private static final Set<String> RESERVED_SLUG_WORDS = Set.of(
            "admin", "root", "system", "kkumz-official", "test", "null"
    );

    private static final Set<String> INTERNAL_STRUCTURED_VAR_KEYS = Set.of(
            "intakeContext", "designSpecContext", "designSystemSpec", "referenceSiteBrief",
            "existingSchema", "currentLayoutJson", "layoutSchema", "siteContext",
            "filesJson", "currentFilesJson", "blueprintJson", "specJson",
            "assetCatalog", "featureCatalog", "featureSpecs", "existingHtml",
            "currentCode", "storeContext", "catalogJson", "productsJson",
            "buildErrorLog", "validationErrors"
    );

    private static final Pattern ASCII_TOKEN_PATTERN = Pattern.compile("^[a-z0-9_-]+$");

    public void validateAgainstForbiddenWords(String text, List<String> forbiddenWords) {
        if (text == null || text.isBlank() || forbiddenWords == null || forbiddenWords.isEmpty()) {
            return;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String forbidden : forbiddenWords) {
            if (forbidden == null || forbidden.isBlank()) {
                continue;
            }
            String token = forbidden.trim().toLowerCase(Locale.ROOT);
            if (RESERVED_SLUG_WORDS.contains(token)) {
                continue;
            }
            boolean matched;
            if (ASCII_TOKEN_PATTERN.matcher(token).matches()) {
                Pattern boundary = Pattern.compile(
                        "(?<![\\p{L}\\p{N}_-])" + Pattern.quote(token) + "(?![\\p{L}\\p{N}_-])",
                        Pattern.CASE_INSENSITIVE
                );
                matched = boundary.matcher(lower).find();
            } else {
                matched = lower.contains(token);
            }
            if (matched) {
                throw new IllegalArgumentException("금지어 정책에 위배되는 키워드가 포함되어 있습니다: " + forbidden);
            }
        }
    }

    public void validateVariablesAgainstForbiddenWords(Map<String, String> variables, List<String> forbiddenWords) {
        if (variables == null || variables.isEmpty() || forbiddenWords == null || forbiddenWords.isEmpty()) {
            return;
        }
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            String key = entry.getKey();
            if (isInternalStructuredVariableKey(key)) {
                continue;
            }
            validateAgainstForbiddenWords(entry.getValue(), forbiddenWords);
        }
    }

    private static final List<String> INTERNAL_STRUCTURED_SUFFIXES = List.of(
            "Context", "Json", "Schema", "Spec", "Html", "Code"
    );

    private boolean isInternalStructuredVariableKey(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        if (INTERNAL_STRUCTURED_VAR_KEYS.contains(key)) {
            return true;
        }
        for (String suffix : INTERNAL_STRUCTURED_SUFFIXES) {
            if (key.endsWith(suffix)) {
                return true;
            }
        }
        return false;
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
        validateVariablesAgainstForbiddenWords(variables, forbiddenWords);

        String systemPrompt = SyncI18nPromptHelper.appendCurrentLocaleDirective(
                String.valueOf(template.getOrDefault("systemPrompt", "")));
        String userPrompt = String.valueOf(template.getOrDefault("userPromptTemplate", ""));
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            String value = entry.getValue() != null ? entry.getValue() : "";
            userPrompt = userPrompt.replace(placeholder, value);
        }

        String modelName = sanitizeModelName(template.get("modelName"), resolveDefaultModelName());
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

    /**
     * 멀티모달 Vision 이미지(ImageInput)와 DB 프롬프트 템플릿을 결합해 시각 분석 추론을 실행합니다.
     */
    public String executeStagePromptWithImages(
            String stageType,
            Map<String, String> variables,
            List<ImageInput> images,
            Duration timeoutOverride,
            Integer maxTokensOverride
    ) {
        if (images == null || images.isEmpty()) {
            return executeStagePrompt(stageType, variables, timeoutOverride, maxTokensOverride);
        }
        Map<String, Object> template = loadActiveTemplateByStage(stageType);
        List<String> forbiddenWords = extractForbiddenWords(template);
        validateVariablesAgainstForbiddenWords(variables, forbiddenWords);

        String systemPrompt = SyncI18nPromptHelper.appendCurrentLocaleDirective(
                String.valueOf(template.getOrDefault("systemPrompt", "")));
        String userPrompt = interpolateTemplate(String.valueOf(template.getOrDefault("userPromptTemplate", "")), variables);

        String modelName = sanitizeModelName(template.get("modelName"), resolveDefaultVisionModelName());
        double temperature = template.get("temperature") instanceof Number num ? num.doubleValue() : 0.2;
        Duration effectiveTimeout = (timeoutOverride != null && !timeoutOverride.isNegative() && !timeoutOverride.isZero())
                ? timeoutOverride
                : resolveDefaultTimeout();

        Model registeredModel = agentScopeModelProvider != null ? agentScopeModelProvider.getIfAvailable() : null;
        if (registeredModel != null) {
            List<ContentBlock> userBlocks = new ArrayList<>();
            userBlocks.add(TextBlock.builder().text(userPrompt).build());
            for (ImageInput img : images) {
                if (img == null || img.getBytes() == null || img.getBytes().length == 0) {
                    continue;
                }
                String mime = (img.getMimeType() != null && !img.getMimeType().isBlank()) ? img.getMimeType().trim() : "image/png";
                String b64 = java.util.Base64.getEncoder().encodeToString(img.getBytes());
                userBlocks.add(ImageBlock.builder().source(new Base64Source(mime, b64)).build());
            }
            List<Msg> agentMsgs = List.of(
                    createMsg(MsgRole.SYSTEM, systemPrompt),
                    Msg.builder().role(MsgRole.USER).content(userBlocks).build()
            );
            GenerateOptions.Builder optBuilder = GenerateOptions.builder().temperature(temperature);
            if (maxTokensOverride != null && maxTokensOverride > 0) {
                optBuilder.maxTokens(maxTokensOverride);
            }
            String safeModel = sanitizeModelName(modelName, resolveDefaultModelName());
            if (safeModel != null && !safeModel.isBlank()) {
                optBuilder.additionalBodyParams(Map.of("model", safeModel));
            }
            ChatResponse response = registeredModel.stream(agentMsgs, List.of(), optBuilder.build())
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

        List<Map<String, Object>> userContentParts = new ArrayList<>();
        userContentParts.add(Map.of("type", "text", "text", userPrompt));
        for (ImageInput img : images) {
            if (img == null || img.getBytes() == null || img.getBytes().length == 0) {
                continue;
            }
            String mime = (img.getMimeType() != null && !img.getMimeType().isBlank()) ? img.getMimeType().trim() : "image/png";
            String b64 = java.util.Base64.getEncoder().encodeToString(img.getBytes());
            userContentParts.add(Map.of(
                    "type", "image_url",
                    "image_url", Map.of("url", "data:" + mime + ";base64," + b64)
            ));
        }

        List<Map<String, Object>> rawMessages = new ArrayList<>();
        rawMessages.add(Map.of("role", "system", "content", systemPrompt));
        rawMessages.add(Map.of("role", "user", "content", userContentParts));
        return dispatchRawOpenAiChat(rawMessages, modelName, temperature, effectiveTimeout, maxTokensOverride, null);
    }

    /**
     * AgentScope {@link Toolkit}을 장착해 AI 에이전트가 자율적으로 도구를 호출(ReAct Loop)하며 판단·실행하도록 구동합니다.
     */
    public String executeAutonomousAgentWithTools(
            String stageType,
            String sessionKey,
            Map<String, String> variables,
            Toolkit toolkit,
            Duration timeoutOverride,
            Integer maxTokensOverride,
            int maxIterations
    ) {
        Map<String, Object> template = loadActiveTemplateByStage(stageType);
        List<String> forbiddenWords = extractForbiddenWords(template);
        validateVariablesAgainstForbiddenWords(variables, forbiddenWords);

        String systemPrompt = SyncI18nPromptHelper.appendCurrentLocaleDirective(
                String.valueOf(template.getOrDefault("systemPrompt", "")));
        String userPrompt = interpolateTemplate(String.valueOf(template.getOrDefault("userPromptTemplate", "")), variables);

        String modelName = sanitizeModelName(template.get("modelName"), resolveDefaultModelName());
        double temperature = template.get("temperature") instanceof Number num ? num.doubleValue() : 0.25;
        Duration effectiveTimeout = (timeoutOverride != null && !timeoutOverride.isNegative() && !timeoutOverride.isZero())
                ? timeoutOverride
                : resolveDefaultTimeout();
        int safeMaxIters = Math.max(1, Math.min(maxIterations, 8));

        // AgentScope Toolkit 스키마 기반 OpenAI-compatible ReAct Tool-Calling 루프 실행
        if (toolkit == null || toolkit.getToolSchemas().isEmpty()) {
            return executeStagePrompt(stageType, variables, effectiveTimeout, maxTokensOverride);
        }

        List<Map<String, Object>> openAiTools = buildOpenAiToolSchemas(toolkit);
        List<Map<String, Object>> conversation = new ArrayList<>();
        conversation.add(new LinkedHashMap<>(Map.of("role", "system", "content", systemPrompt)));
        conversation.add(new LinkedHashMap<>(Map.of("role", "user", "content", userPrompt)));

        for (int iter = 0; iter < safeMaxIters; iter++) {
            JsonNode choiceMessage = dispatchRawOpenAiChatMessage(
                    conversation, modelName, temperature, effectiveTimeout, maxTokensOverride, openAiTools
            );
            JsonNode toolCalls = choiceMessage.path("tool_calls");
            if (toolCalls.isArray() && !toolCalls.isEmpty()) {
                Map<String, Object> assistantMsg = new LinkedHashMap<>();
                assistantMsg.put("role", "assistant");
                String assistantContent = choiceMessage.path("content").asText("");
                assistantMsg.put("content", assistantContent.isBlank() ? null : assistantContent);
                assistantMsg.put("tool_calls", objectMapper.convertValue(toolCalls, new TypeReference<List<Map<String, Object>>>() {}));
                conversation.add(assistantMsg);

                for (JsonNode tc : toolCalls) {
                    String callId = tc.path("id").asText("call_" + iter + "_" + System.nanoTime());
                    String fnName = tc.path("function").path("name").asText("");
                    String rawArgs = tc.path("function").path("arguments").asText("{}");
                    Map<String, Object> argMap = parseToolArguments(rawArgs);
                    String toolOutput = invokeToolkitTool(toolkit, callId, fnName, argMap);

                    Map<String, Object> toolMsg = new LinkedHashMap<>();
                    toolMsg.put("role", "tool");
                    toolMsg.put("tool_call_id", callId);
                    toolMsg.put("name", fnName);
                    toolMsg.put("content", toolOutput);
                    conversation.add(toolMsg);
                }
                continue;
            }
            String finalContent = choiceMessage.path("content").asText("");
            if (!finalContent.isBlank()) {
                return stripCodeFence(finalContent);
            }
            throw new IllegalStateException("AI 에이전트(" + stageType + ")가 최종 응답을 반환하지 않았습니다.");
        }

        // 최대 도구 호출 반복 도달 시 도구 결과 종합 최종 JSON 생성 1회 요청
        conversation.add(new LinkedHashMap<>(Map.of(
                "role", "user",
                "content", "지금까지 수집한 모든 도구 실행 결과를 종합해 지정된 순수 JSON 객체만 즉시 출력하십시오."
        )));
        return dispatchRawOpenAiChat(conversation, modelName, temperature, effectiveTimeout, maxTokensOverride, null);
    }

    private String interpolateTemplate(String template, Map<String, String> variables) {
        String rendered = template != null ? template : "";
        if (variables != null) {
            for (Map.Entry<String, String> entry : variables.entrySet()) {
                String placeholder = "{{" + entry.getKey() + "}}";
                String value = entry.getValue() != null ? entry.getValue() : "";
                rendered = rendered.replace(placeholder, value);
            }
        }
        return rendered;
    }

    private List<Map<String, Object>> buildOpenAiToolSchemas(Toolkit toolkit) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ToolSchema schema : toolkit.getToolSchemas()) {
            Map<String, Object> fn = new LinkedHashMap<>();
            fn.put("name", schema.getName());
            fn.put("description", schema.getDescription() != null ? schema.getDescription() : "");
            fn.put("parameters", schema.getParameters() != null
                    ? schema.getParameters()
                    : Map.of("type", "object", "properties", Map.of()));
            result.add(Map.of("type", "function", "function", fn));
        }
        return result;
    }

    private Map<String, Object> parseToolArguments(String rawArgs) {
        if (rawArgs == null || rawArgs.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(rawArgs, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("[KkumzAiGateway] 도구 인자 JSON 파싱 경고: {}", e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private String invokeToolkitTool(Toolkit toolkit, String callId, String toolName, Map<String, Object> argMap) {
        try {
            ToolUseBlock useBlock = new ToolUseBlock(callId, toolName, argMap);
            ToolCallParam param = ToolCallParam.builder()
                    .toolUseBlock(useBlock)
                    .input(argMap)
                    .build();
            ToolResultBlock res = toolkit.callTool(param).block(Duration.ofSeconds(45));
            if (res == null || res.getOutput() == null || res.getOutput().isEmpty()) {
                return "{}";
            }
            StringBuilder out = new StringBuilder();
            for (ContentBlock block : res.getOutput()) {
                if (block instanceof TextBlock tb && tb.getText() != null) {
                    if (!out.isEmpty()) {
                        out.append("\n");
                    }
                    out.append(tb.getText());
                }
            }
            return out.isEmpty() ? "{}" : out.toString();
        } catch (Exception e) {
            log.warn("[KkumzAiGateway] 도구 실행 오류 ({}): {}", toolName, e.getMessage());
            try {
                return objectMapper.writeValueAsString(Map.of(
                        "status", "TOOL_ERROR",
                        "toolName", toolName,
                        "error", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()
                ));
            } catch (Exception ignored) {
                return "{\"status\":\"TOOL_ERROR\"}";
            }
        }
    }

    private String dispatchRawOpenAiChat(
            List<Map<String, Object>> reqMessages,
            String modelName,
            double temperature,
            Duration effectiveTimeout,
            Integer maxTokensOverride,
            List<Map<String, Object>> tools
    ) {
        JsonNode msg = dispatchRawOpenAiChatMessage(reqMessages, modelName, temperature, effectiveTimeout, maxTokensOverride, tools);
        String content = msg.path("content").asText("");
        if (!content.isBlank()) {
            return stripCodeFence(content);
        }
        throw new LlmGatewayException("LLM 게이트웨이 응답에 유효한 message.content가 없습니다.");
    }

    private JsonNode dispatchRawOpenAiChatMessage(
            List<Map<String, Object>> reqMessages,
            String modelName,
            double temperature,
            Duration effectiveTimeout,
            Integer maxTokensOverride,
            List<Map<String, Object>> tools
    ) {
        if (llmBaseUrl == null || llmBaseUrl.isBlank()) {
            throw new LlmGatewayException("LLM 게이트웨이 URL(kkumz.ai.llm.base-url)이 설정되지 않았습니다.");
        }
        if (llmApiKey == null || llmApiKey.isBlank()) {
            throw new LlmGatewayException("LLM API Key(kkumz.ai.llm.api-key)가 설정되지 않았습니다.");
        }
        String resolvedModel = sanitizeModelName(modelName, resolveDefaultModelName());
        String endpoint = llmBaseUrl.endsWith("/chat/completions")
                ? llmBaseUrl
                : (llmBaseUrl.endsWith("/") ? llmBaseUrl + "chat/completions" : llmBaseUrl + "/chat/completions");
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", resolvedModel);
            payload.put("messages", reqMessages);
            payload.put("temperature", temperature);
            if (shouldInjectDisableThinking(resolvedModel)) {
                payload.put("enable_thinking", false);
            }
            if (maxTokensOverride != null && maxTokensOverride > 0) {
                payload.put("max_tokens", maxTokensOverride);
            }
            if (tools != null && !tools.isEmpty()) {
                payload.put("tools", tools);
                payload.put("tool_choice", "auto");
            }
            String requestBody = objectMapper.writeValueAsString(payload);
            long startMs = System.currentTimeMillis();
            log.info("[KkumzAiGateway] 멀티모달/에이전트 LLM 호출 시작: model={}, tools={}, payloadChars={}",
                    resolvedModel, tools != null ? tools.size() : 0, requestBody.length());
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
                    log.info("[KkumzAiGateway] 멀티모달/에이전트 LLM 응답 완료: model={}, elapsedMs={}", resolvedModel, elapsedMs);
                    return choices.get(0).path("message");
                }
                throw new LlmGatewayException("LLM 게이트웨이 응답에 유효한 choices가 없습니다.");
            }
            throw new LlmGatewayException(response.statusCode(), "LLM 게이트웨이 호출 실패 (HTTP " + response.statusCode() + "): " + response.body());
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            String reason = (e.getMessage() != null && !e.getMessage().isBlank()) ? e.getMessage() : e.getClass().getSimpleName();
            throw new LlmGatewayException("LLM 게이트웨이 통신 중 오류가 발생했습니다 (" + endpoint + "): " + reason, e);
        }
    }

    public String dispatchMessages(List<Msg> messages, String modelName, double temperature) {
        return dispatchMessages(messages, modelName, temperature, resolveDefaultTimeout(), null);
    }

    private static final Pattern HTTP_400_STATUS_PATTERN = Pattern.compile("\\bHTTP\\s+400\\b");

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
            GenerateOptions.Builder optBuilder = GenerateOptions.builder().temperature(temperature);
            if (maxTokensOverride != null && maxTokensOverride > 0) {
                optBuilder.maxTokens(maxTokensOverride);
            }
            String safeModel = sanitizeModelName(modelName, resolveDefaultModelName());
            if (safeModel != null && !safeModel.isBlank()) {
                optBuilder.additionalBodyParams(Map.of("model", safeModel));
            }
            ChatResponse response;
            try {
                response = registeredModel.stream(messages, List.of(), optBuilder.build())
                        .blockLast(effectiveTimeout);
            } catch (Exception modelEx) {
                String errMsg = modelEx.getMessage() != null ? modelEx.getMessage() : "";
                if (HTTP_400_STATUS_PATTERN.matcher(errMsg).find()) {
                    throw new LlmGatewayException(400, errMsg, modelEx);
                }
                throw new LlmGatewayException(errMsg.isBlank() ? "AgentScope LLM 모델 호출 실패" : errMsg, modelEx);
            }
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
            throw new LlmGatewayException("LLM 게이트웨이 URL(kkumz.ai.llm.base-url)이 설정되지 않았습니다.");
        }
        if (llmApiKey == null || llmApiKey.isBlank()) {
            throw new LlmGatewayException("LLM API Key(kkumz.ai.llm.api-key)가 설정되지 않았습니다.");
        }
        String resolvedModel = sanitizeModelName(modelName, resolveDefaultModelName());
        if (resolvedModel == null || resolvedModel.isBlank()) {
            throw new LlmGatewayException("LLM 모델명이 설정되지 않았습니다.");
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
            if (shouldInjectDisableThinking(resolvedModel)) {
                payload.put("enable_thinking", false);
            }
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
                throw new LlmGatewayException("LLM 게이트웨이 응답에 유효한 choices 콘텐츠가 없습니다.");
            }
            throw new LlmGatewayException(response.statusCode(), "LLM 게이트웨이 호출 실패 (HTTP " + response.statusCode() + "): " + response.body());
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            String reason = (e.getMessage() != null && !e.getMessage().isBlank()) ? e.getMessage() : e.getClass().getSimpleName();
            throw new LlmGatewayException("LLM 게이트웨이 통신 중 오류가 발생했습니다 (" + endpoint + "): " + reason, e);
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
            throw new LlmGatewayException("LLM 게이트웨이 URL(kkumz.ai.llm.base-url)이 설정되지 않았습니다.");
        }
        if (llmApiKey == null || llmApiKey.isBlank()) {
            throw new LlmGatewayException("LLM API Key(kkumz.ai.llm.api-key)가 설정되지 않았습니다.");
        }

        String resolvedModel = sanitizeModelName(modelOverride, resolveDefaultImageModelName());
        String effectiveSize = normalizeImageSizeForProvider(size, resolvedModel);
        String endpoint = resolveImageEndpoint(llmBaseUrl);

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", resolvedModel);
            payload.put("prompt", prompt.trim());
            payload.put("size", effectiveSize);
            payload.put("n", 1);
            if (!resolvedModel.toLowerCase(Locale.ROOT).startsWith("gpt-image")) {
                payload.put("response_format", "b64_json");
            }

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
                throw new LlmGatewayException("AI 이미지 게이트웨이 호출 실패 (HTTP " + response.statusCode() + "): " + response.body());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode dataArr = root.path("data");
            if (!dataArr.isArray() || dataArr.isEmpty()) {
                throw new LlmGatewayException("AI 이미지 게이트웨이 응답에 data 항목이 비어 있습니다.");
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
                    URI gatewayUri = URI.create(llmBaseUrl.trim());
                    boolean sameGatewayOrigin = gatewayUri.getHost() != null
                            && gatewayUri.getHost().equalsIgnoreCase(imgUri.getHost())
                            && gatewayUri.getPort() == imgUri.getPort();
                    if (!sameGatewayOrigin) {
                        String ssrfErr = new KkumzReferenceUrlFetcher().validatePublicUri(imgUri);
                        if (ssrfErr != null) {
                            throw new IllegalStateException("SSRF 정책상 외부 이미지 URL 다운로드가 차단되었습니다: " + ssrfErr);
                        }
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
                throw new LlmGatewayException("AI 이미지 게이트웨이에서 유효한 이미지 바이너리를 수신하지 못했습니다.");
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
            throw new LlmGatewayException("AI 이미지 생성 게이트웨이 통신 오류 (" + endpoint + "): " + reason, e);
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
