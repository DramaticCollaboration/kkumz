package com.empasy.sync.kkumz.domain;

import io.agentscope.core.tool.Toolkit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.empasy.sync.kkumz.domain.KkumzJsonAndTextUtils.*;

/**
 * Kkumz AI 스튜디오 자율 입력 오케스트레이터 협력 컴포넌트입니다.
 *
 * <p>URL 벤치마킹, 자사 채널 이전/리뉴얼, 상세 디자인 명세, 디자인 시안 이미지, 직접 제작 HTML/CSS/ZIP,
 * 모호한 초단문, 컨설팅 질문 등 모든 입력 유형의 판별과 도구 호출을 코드 하드코딩 없이
 * 전적으로 AgentScope AI 에이전트(INTAKE_ORCHESTRATOR)의 자율 추론에 위임합니다.</p>
 */
@Slf4j
@RequiredArgsConstructor
class KkumzIntakeAgentSupport {

    private static final Set<String> VALID_ACTIONS = Set.of("PROCEED", "ASK_CLARIFICATION", "CONSULT_ONLY", "REJECT");
    private static final Set<String> VALID_RENDER_TRACKS = Set.of("DYNAMIC_SDUI", "BESPOKE_CODE_RUNTIME");
    private static final Set<String> VALID_BRAND_POLICIES = Set.of("GENERATE_ORIGINAL", "KEEP_EXPLICIT", "RENEW_OWN");
    private static final Set<String> VALID_SITE_TYPES = Set.of("COMMERCE", "CMS_SITE", "HYBRID");
    private static final Set<String> BESPOKE_INPUT_CATEGORIES = Set.of(
            "DETAILED_DESIGN_SPEC",
            "DESIGN_MOCKUP_UPLOAD",
            "HTML_TEMPLATE_IMPORT",
            "REFERENCE_URL_BENCHMARK",
            "MULTI_URL_BENCHMARK"
    );
    private static final Set<String> BESPOKE_DESIGN_SOURCES = Set.of(
            "PROMPT_SPEC",
            "DESIGN_MOCKUP",
            "HTML_TEMPLATE",
            "REFERENCE_URL"
    );

    private final KkumzService root;
    private final KkumzReferenceUrlFetcher urlFetcher;

    KkumzIntakeAgentSupport(KkumzService root) {
        this(root, new KkumzReferenceUrlFetcher(root::resolveCrawlBaseUrl, root::resolveCrawlInternalToken));
    }

    /**
     * AgentScope Toolkit을 장착한 자율 오케스트레이터 에이전트를 실행해 구조화된 실행 계획 JSON을 반환합니다.
     */
    Map<String, Object> executeAutonomousIntake(
            String ideaId,
            String promptText,
            Map<String, Object> clarificationAnswers,
            List<Map<String, Object>> assets,
            List<Map<String, Object>> catalog
    ) {
        if (promptText == null || promptText.isBlank()) {
            throw new IllegalArgumentException("분석할 아이디어 설명(promptText)이 비어 있습니다.");
        }

        Toolkit toolkit = new Toolkit();
        toolkit.registerTool(new KkumzAgentTools(root, urlFetcher, ideaId, promptText));

        String assetsSummary = buildAssetsSummary(assets);
        String catalogSummary = buildCatalogSummary(catalog);
        String answersJson = (clarificationAnswers != null && !clarificationAnswers.isEmpty())
                ? toJson(clarificationAnswers)
                : "{}";

        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("ideaId", ideaId != null ? ideaId : "");
        variables.put("promptText", promptText.trim());
        variables.put("clarificationAnswers", answersJson);
        variables.put("assetsSummary", assetsSummary);
        variables.put("catalogSummary", catalogSummary);

        KkumzAiGatewayService gateway = root.ensureAiGateway();
        String rawResponse = gateway.executeAutonomousAgentWithTools(
                "INTAKE_ORCHESTRATOR",
                ideaId,
                variables,
                toolkit,
                gateway.resolveStageTimeout(90L),
                2400,
                6
        );

        Map<String, Object> parsed = parseJsonObject(rawResponse);
        if (parsed.isEmpty()) {
            throw new IllegalStateException("AI 입력 오케스트레이터가 유효한 JSON 실행 계획을 반환하지 않았습니다: " + rawResponse);
        }

        return normalizeAndValidatePlan(parsed, catalog, assets);
    }

    static boolean isBespokeTrackEligible(Map<String, Object> plan, List<Map<String, Object>> assets) {
        if (plan == null) {
            return false;
        }
        if (Boolean.TRUE.equals(plan.get("explicitRenderTrackPreference"))) {
            return true;
        }
        if (assets != null) {
            for (Map<String, Object> asset : assets) {
                String type = String.valueOf(asset.getOrDefault("assetType", "")).trim().toUpperCase(Locale.ROOT);
                if ("HTML_TEMPLATE".equals(type) || "DESIGN_MOCKUP".equals(type)) {
                    return true;
                }
            }
        }
        String inputCategory = String.valueOf(plan.getOrDefault("inputCategory", "")).trim().toUpperCase(Locale.ROOT);
        if (BESPOKE_INPUT_CATEGORIES.contains(inputCategory)) {
            return true;
        }
        if (plan.get("designSystemSpec") instanceof Map<?, ?> spec) {
            String src = String.valueOf(spec.get("sourceType") != null ? spec.get("sourceType") : "").trim().toUpperCase(Locale.ROOT);
            if (BESPOKE_DESIGN_SOURCES.contains(src)) {
                return true;
            }
        }
        return false;
    }

    /**
     * AI 에이전트가 반환한 실행 계획의 스키마·허용 코드 경계만 결정론적으로 검증합니다.
     */
    private Map<String, Object> normalizeAndValidatePlan(
            Map<String, Object> rawPlan,
            List<Map<String, Object>> catalog,
            List<Map<String, Object>> assets
    ) {
        Map<String, Object> plan = new LinkedHashMap<>(rawPlan);

        Object rawActionObj = plan.get("action");
        String rawAction = rawActionObj != null ? String.valueOf(rawActionObj).trim().toUpperCase(Locale.ROOT) : "";
        if (!VALID_ACTIONS.contains(rawAction)) {
            throw new IllegalStateException("AI 입력 오케스트레이터 응답에 유효한 action 값이 누락되었거나 허용 범위를 벗어났습니다: " + rawActionObj);
        }
        plan.put("action", rawAction);

        String renderTrack = normalizeEnum(plan.get("renderTrack"), VALID_RENDER_TRACKS, "DYNAMIC_SDUI");
        if (KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE.equals(renderTrack) && !isBespokeTrackEligible(plan, assets)) {
            log.info("[KkumzIntake] 일반 창업 아이디어(inputCategory={})는 즉시 구성 가능한 DYNAMIC_SDUI 트랙으로 정규화합니다.",
                    plan.get("inputCategory"));
            renderTrack = "DYNAMIC_SDUI";
        }
        plan.put("renderTrack", renderTrack);

        String brandPolicy = normalizeEnum(plan.get("brandPolicy"), VALID_BRAND_POLICIES, "GENERATE_ORIGINAL");
        plan.put("brandPolicy", brandPolicy);

        Set<String> validCatalogCodes = new LinkedHashSet<>();
        if (catalog != null) {
            for (Map<String, Object> fc : catalog) {
                if (fc.get("featureCode") != null) {
                    validCatalogCodes.add(String.valueOf(fc.get("featureCode")).trim());
                }
            }
        }

        List<String> validFeatures = new ArrayList<>();
        if (plan.get("recommendedFeatures") instanceof List<?> rfList) {
            for (Object item : rfList) {
                if (item == null) {
                    continue;
                }
                String code = String.valueOf(item).trim();
                if (!code.isBlank()
                        && (validCatalogCodes.isEmpty() || validCatalogCodes.contains(code))
                        && !validFeatures.contains(code)) {
                    validFeatures.add(code);
                }
            }
        }
        plan.put("recommendedFeatures", validFeatures);

        String siteType = normalizeEnum(plan.get("siteType"), VALID_SITE_TYPES, "HYBRID");
        if (hasBothShopAndCmsFeatures(validFeatures, catalog)) {
            siteType = "HYBRID";
        }
        plan.put("siteType", siteType);

        if ("GENERATE_ORIGINAL".equals(brandPolicy)) {
            plan.put("explicitBrandName", null);
        }

        Map<String, String> featureReasons = new LinkedHashMap<>();
        if (plan.get("featureReasons") instanceof Map<?, ?> aiReasons) {
            aiReasons.forEach((k, v) -> {
                if (k != null && v != null && !String.valueOf(v).isBlank()) {
                    featureReasons.put(String.valueOf(k), String.valueOf(v).trim());
                }
            });
        }
        plan.put("featureReasons", featureReasons);

        List<String> tags = extractTrimmedStringList(plan.get("tags"));
        plan.put("tags", tags);
        plan.put("positiveRequirements", extractTrimmedStringList(plan.get("positiveRequirements")));
        plan.put("negativeConstraints", extractTrimmedStringList(plan.get("negativeConstraints")));

        return plan;
    }

    private String normalizeEnum(Object rawValue, Set<String> allowed, String defaultVal) {
        if (rawValue == null) {
            return defaultVal;
        }
        String upper = String.valueOf(rawValue).trim().toUpperCase(Locale.ROOT);
        return allowed.contains(upper) ? upper : defaultVal;
    }

    private List<String> extractTrimmedStringList(Object raw) {
        List<String> result = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                if (o != null) {
                    String trimmed = String.valueOf(o).trim();
                    if (!trimmed.isBlank() && !result.contains(trimmed)) {
                        result.add(trimmed);
                    }
                }
            }
        }
        return result;
    }

    private String buildAssetsSummary(List<Map<String, Object>> assets) {
        if (assets == null || assets.isEmpty()) {
            return "업로드된 자산 없음";
        }
        StringBuilder sb = new StringBuilder();
        for (Map<String, Object> a : assets) {
            sb.append("- assetId=").append(a.get("id"))
                    .append(", originalName=").append(a.get("originalName"))
                    .append(", fileExt=").append(a.getOrDefault("fileExt", ""))
                    .append(", assetType=").append(a.get("assetType"))
                    .append(", isImage=").append(a.getOrDefault("isImage", false))
                    .append(", caption=").append(a.getOrDefault("caption", ""))
                    .append("\n");
        }
        return sb.toString();
    }

    private String buildCatalogSummary(List<Map<String, Object>> catalog) {
        if (catalog == null || catalog.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map<String, Object> fc : catalog) {
            sb.append("- ").append(fc.get("featureCode"))
                    .append(" [").append(fc.get("categoryName")).append("] ")
                    .append(fc.get("title")).append(": ").append(fc.getOrDefault("subtitle", ""))
                    .append("\n");
        }
        return sb.toString();
    }

    KkumzReferenceUrlFetcher urlFetcher() {
        return this.urlFetcher;
    }
}
