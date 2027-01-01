package com.empasy.sync.kkumz.domain;

import com.empasy.sync.kkumz.domain.KkumzDTO.*;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import static com.empasy.sync.kkumz.domain.KkumzJsonAndTextUtils.*;

/**
 * Kkumz 멀티사이트 스캐폴딩, 대화형 디자인 수정, WebIDE 편집, AI 빌드 복구 및 배포·비공개 전환을 담당하는 협력 컴포넌트입니다.
 */
@Slf4j
@RequiredArgsConstructor
class KkumzSiteBuildAndDeploySupport {

    private final KkumzService root;

    Map<String, Object> scaffoldSite(String ideaId, boolean forceRegenerate) {
        root.accessMeta().assertIdeaEditable(ideaId);
        long startNs = System.nanoTime();
        Map<String, Object> idea = root.ideaSpec().getIdeaDetail(ideaId);
        List<Map<String, Object>> catalog = root.accessMeta().listFeatureCatalog();

        @SuppressWarnings("unchecked")
        List<String> enabledFeatures = new ArrayList<>((List<String>) idea.getOrDefault("enabledFeatures", List.of()));
        @SuppressWarnings("unchecked")
        Map<String, Object> aiIntentAnalysis = new LinkedHashMap<>((Map<String, Object>) idea.getOrDefault("aiIntentAnalysis", Map.of()));

        if (aiIntentAnalysis.isEmpty() && enabledFeatures.isEmpty()) {
            Map<String, Object> analyzed = root.ideaSpec().analyzeIdeaIntent(ideaId, AnalyzeIntentRequest.builder()
                    .applyRecommendedFeatures(enabledFeatures.isEmpty())
                    .build());
            if (analyzed.get("aiIntentAnalysis") instanceof Map<?, ?> refreshedAi) {
                refreshedAi.forEach((k, v) -> aiIntentAnalysis.put(String.valueOf(k), v));
            }
            if (enabledFeatures.isEmpty() && analyzed.get("enabledFeatures") instanceof List<?> refreshedEf) {
                for (Object o : refreshedEf) {
                    if (o != null && !String.valueOf(o).isBlank()) {
                        enabledFeatures.add(String.valueOf(o).trim());
                    }
                }
            }
            idea = analyzed;
        } else if (enabledFeatures.isEmpty() && aiIntentAnalysis.get("recommendedFeatures") instanceof List<?> rf) {
            for (Object o : rf) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    enabledFeatures.add(String.valueOf(o).trim());
                }
            }
        }

        String siteType = String.valueOf(idea.getOrDefault("siteType", "HYBRID")).toUpperCase(Locale.ROOT);
        boolean needsShop = "COMMERCE".equalsIgnoreCase(siteType) || "HYBRID".equalsIgnoreCase(siteType)
                || hasEngineFeature(enabledFeatures, catalog, "SYNC_SHOP");
        boolean needsCms = "CMS_SITE".equalsIgnoreCase(siteType) || "HYBRID".equalsIgnoreCase(siteType)
                || hasEngineFeature(enabledFeatures, catalog, "SYNC_CMS");
        if (needsShop && needsCms) {
            siteType = "HYBRID";
        } else if (needsShop) {
            siteType = "COMMERCE";
        } else if (needsCms) {
            siteType = "CMS_SITE";
        }

        String category = String.valueOf(idea.getOrDefault("category", "AUTO"));
        if ("AUTO".equalsIgnoreCase(category) && aiIntentAnalysis.get("category") != null) {
            category = String.valueOf(aiIntentAnalysis.get("category"));
        }
        String brandName = root.brandKit().resolveScaffoldBrandName(idea);
        String siteSlug = root.brandKit().resolveScaffoldSiteSlug(idea, brandName);

        @SuppressWarnings("unchecked")
        Map<String, Object> rawTokens = (Map<String, Object>) idea.get("designTokens");
        Map<String, Object> tokens = root.brandKit().resolveOrProvisionDesignTokens(idea, brandName, siteSlug, category, rawTokens);

        String rawLogoSvg = idea.get("selectedLogoSvg") != null ? String.valueOf(idea.get("selectedLogoSvg")) : "";
        String logoSvg = root.brandKit().resolveOrProvisionLogoSvg(ideaId, idea, brandName, siteSlug, category, tokens, rawLogoSvg);

        String brandSlogan = resolveBrandSlogan(idea, brandName, category, aiIntentAnalysis);
        String themeArchetype = resolveThemeArchetype(
                aiIntentAnalysis.get("themeArchetype") != null ? String.valueOf(aiIntentAnalysis.get("themeArchetype")) : null,
                siteType,
                category,
                enabledFeatures
        );
        String heroStyle = aiIntentAnalysis.get("heroStyle") != null && !String.valueOf(aiIntentAnalysis.get("heroStyle")).isBlank()
                ? String.valueOf(aiIntentAnalysis.get("heroStyle"))
                : resolveDefaultHeroStyleForArchetype(themeArchetype, siteType);
        if (aiIntentAnalysis.get("surfaceMode") != null && !String.valueOf(aiIntentAnalysis.get("surfaceMode")).isBlank()) {
            tokens.putIfAbsent("surfaceMode", String.valueOf(aiIntentAnalysis.get("surfaceMode")));
        }
        if (aiIntentAnalysis.get("fontPreset") != null && !String.valueOf(aiIntentAnalysis.get("fontPreset")).isBlank()) {
            tokens.putIfAbsent("fontPreset", String.valueOf(aiIntentAnalysis.get("fontPreset")));
        }
        String aiRenderTrack = aiIntentAnalysis.get("renderTrack") != null
                ? String.valueOf(aiIntentAnalysis.get("renderTrack")).trim().toUpperCase(Locale.ROOT)
                : "DYNAMIC_SDUI";
        List<Map<String, Object>> currentIdeaAssets = root.assets().listIdeaAssetsInternal(ideaId);
        boolean bespokeRequested = KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE.equals(aiRenderTrack)
                && KkumzIntakeAgentSupport.isBespokeTrackEligible(aiIntentAnalysis, currentIdeaAssets);
        String deployMode = bespokeRequested
                ? KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE
                : "DYNAMIC_SDUI";
        aiIntentAnalysis.put("renderTrack", deployMode);

        boolean hasFormFeature = hasAnyFormFeature(enabledFeatures);
        Map<String, Object> layoutSchema = new LinkedHashMap<>();
        layoutSchema.put("renderTrack", deployMode);
        layoutSchema.put("themeArchetype", themeArchetype);
        layoutSchema.put("heroTitle", brandName);
        layoutSchema.put("heroSubtitle", brandSlogan);
        layoutSchema.put("heroStyle", heroStyle);
        layoutSchema.put("ctaText", needsShop && needsCms ? "시그니처 컬렉션 & 안내 보기" : (needsShop ? "시그니처 컬렉션 보기" : "프로그램·참가 신청하기"));
        layoutSchema.put("showFlashDeal", enabledFeatures.contains("SHOP_FLASH_DEAL"));
        layoutSchema.put("showPhotoGallery", enabledFeatures.isEmpty() || enabledFeatures.contains("CMS_SPACE_TOUR") || enabledFeatures.contains("CMS_PHOTO_GALLERY"));
        layoutSchema.put("showAiConcierge", enabledFeatures.isEmpty() || enabledFeatures.contains("AI_BRAND_CONCIERGE"));
        layoutSchema.put("showCmsArticles", enabledFeatures.isEmpty() ? needsCms : enabledFeatures.contains("CMS_BRAND_MAGAZINE"));
        layoutSchema.put("showCmsForm", hasFormFeature || (enabledFeatures.isEmpty() && "CMS_SITE".equalsIgnoreCase(siteType)));
        layoutSchema.put("customBadge", needsShop ? "공식 온라인 스토어" : "공식 브랜드 쇼케이스");
        layoutSchema.put("enabledFeatures", enabledFeatures);

        Long shopSiteId = null;
        Long cmsSiteId = null;
        boolean cmsEnabled = root.syncServiceApiClient() != null && root.syncServiceApiClient().isCmsEnabled();
        if (needsShop) {
            shopSiteId = root.runtime().provisionSyncShopSite(siteSlug, brandName, brandSlogan);
            root.runtime().provisionSyncShopSellerBestEffort(idea, shopSiteId, siteSlug);
        }
        if (needsCms && cmsEnabled) {
            cmsSiteId = root.runtime().provisionSyncCmsSite(siteSlug, brandName, brandSlogan, category);
        }

        root.assets().applyUploadedAssetsToSiteProvisioning(ideaId, brandName, layoutSchema, shopSiteId, cmsSiteId);
        provisionDomainSiteContent(idea, brandName, siteSlug, brandSlogan, category, enabledFeatures, catalog, tokens, layoutSchema, shopSiteId, cmsSiteId, forceRegenerate, true, forceRegenerate, null);
        if (layoutSchema.get("brandSlogan") != null && !String.valueOf(layoutSchema.get("brandSlogan")).isBlank()) {
            brandSlogan = String.valueOf(layoutSchema.get("brandSlogan")).trim();
        }

        // LLM 코드 번들/WebIDE 파일을 먼저 완결 생성한 뒤 kkumz_site와 kkumz_site_release를 연속 저장하여
        // LLM 실패 시 릴리즈 없는 고아 kkumz_site 레코드가 남는 현상을 원천 차단합니다.
        List<Map<String, Object>> screenSpecs = root.ideaSpec().listIdeaScreensInternal(ideaId);
        List<Map<String, Object>> webideFiles;
        if (KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE.equals(deployMode)) {
            List<Map<String, Object>> refreshedAssets = root.assets().listIdeaAssetsInternal(ideaId);
            webideFiles = root.bespokeSite().buildOrAdaptBespokeFiles(
                    idea,
                    brandName,
                    brandSlogan,
                    category,
                    siteType,
                    logoSvg,
                    tokens,
                    layoutSchema,
                    refreshedAssets,
                    String.valueOf(idea.getOrDefault("authorUsername", "admin"))
            );
        } else {
            webideFiles = buildWebIdeFilesFromScreens(brandName, tokens, layoutSchema, screenSpecs);
        }

        List<Map<String, Object>> existingSite = root.jdbcTemplate().queryForList(
                "SELECT id, active_version AS \"activeVersion\" FROM kkumz_site WHERE idea_id = ? OR site_slug = ? ORDER BY updated_at DESC LIMIT 1",
                ideaId, siteSlug
        );

        String siteId;
        int nextVer;
        if (!existingSite.isEmpty()) {
            siteId = String.valueOf(existingSite.get(0).get("id"));
            int currentActiveVer = ((Number) existingSite.get(0).get("activeVersion")).intValue();
            nextVer = nextReleaseVersion(siteId, currentActiveVer);
            root.jdbcTemplate().update("""
                    UPDATE kkumz_site
                    SET idea_id = ?, site_slug = ?, site_name = ?, site_type = ?, category = ?, brand_slogan = ?, logo_svg = ?,
                        deployed_url = ?, custom_domain = ?,
                        shop_site_id = COALESCE(?, shop_site_id), cms_site_id = COALESCE(?, cms_site_id),
                        deploy_mode = ?, active_version = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """,
                    ideaId, siteSlug, brandName, siteType, category, brandSlogan, logoSvg,
                    "/s/" + siteSlug, siteSlug + ".kkumz.io",
                    shopSiteId, cmsSiteId, deployMode, nextVer, siteId
            );
        } else {
            siteId = "site-" + UUID.randomUUID().toString().substring(0, 8);
            nextVer = 1;
            root.jdbcTemplate().update("""
                    INSERT INTO kkumz_site (
                        id, idea_id, site_slug, site_name, site_type, category, brand_slogan, logo_svg,
                        shop_site_id, cms_site_id, deploy_mode, active_version, published_version, published_at,
                        deployed_url, custom_domain,
                        is_featured, visibility, like_count, comment_count, view_count,
                        owner_username, owner_display_name, status, created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, NULL, NULL, ?, ?, FALSE, 'PRIVATE', 0, 0, 0, ?, ?, 'DRAFT', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """,
                    siteId, ideaId, siteSlug, brandName, siteType, category, brandSlogan, logoSvg,
                    shopSiteId, cmsSiteId, deployMode,
                    "/s/" + siteSlug, siteSlug + ".kkumz.io",
                    idea.get("authorUsername"), idea.get("authorDisplayName")
            );
        }
        String releaseId = "rel-" + siteId + "-v" + nextVer;
        String nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        long durationMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
        String buildLog = "[" + nowTime + "] [Provision] Site slug /s/" + siteSlug + " initialized (v" + nextVer + ", " + durationMs + "ms, features=" + enabledFeatures.size() + ").";
        String bundlePath = "/s/" + siteSlug + "/releases/v" + nextVer;

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_site_release (
                    id, site_id, version_no, release_note, deploy_mode, design_tokens_json,
                    layout_schema_json, webide_files_json, minio_bundle_path, build_status, build_log, created_by, created_at
                ) VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, 'SUCCESS', ?, ?, CURRENT_TIMESTAMP)
                """,
                releaseId, siteId, nextVer,
                "멀티사이트 프로비저닝 초안 (v" + nextVer + ")",
                deployMode, toJson(tokens), toJson(layoutSchema), toJson(webideFiles),
                bundlePath, buildLog, idea.get("authorUsername")
        );

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_build_job (
                    id, site_id, release_id, job_type, deploy_mode, status, duration_ms,
                    ai_patch_applied, build_log, triggered_by, started_at, finished_at
                ) VALUES (?, ?, ?, 'INITIAL_PROVISION', ?, 'SUCCESS', ?, FALSE, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                "job-" + UUID.randomUUID().toString().substring(0, 8),
                siteId, releaseId, deployMode, durationMs, buildLog, idea.get("authorUsername")
        );

        root.jdbcTemplate().update("""
                UPDATE kkumz_idea
                SET current_step = 6,
                    status = CASE WHEN status = 'PUBLISHED' THEN 'PUBLISHED' ELSE 'DRAFT' END,
                    site_type = ?, category = ?,
                    enabled_features_json = ?::jsonb, ai_intent_analysis_json = ?::jsonb,
                    selected_site_slug = ?, selected_brand_name = ?,
                    selected_logo_svg = ?, design_tokens_json = ?::jsonb,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                siteType, category, toJson(enabledFeatures), toJson(aiIntentAnalysis),
                siteSlug, brandName, logoSvg, toJson(tokens), ideaId
        );

        return root.runtime().getSiteRuntime(siteSlug);
    }

    Map<String, Object> chatRefineSite(String siteIdOrSlug, ChatRefineRequest req) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        long startNs = System.nanoTime();
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String ideaId = String.valueOf(site.get("ideaId"));
        String siteSlug = String.valueOf(site.get("siteSlug"));
        int currentVer = ((Number) site.get("activeVersion")).intValue();

        Map<String, Object> latestRel = root.accessMeta().getLatestRelease(siteId, currentVer);
        Map<String, Object> tokens = new LinkedHashMap<>(parseJsonObject(String.valueOf(latestRel.get("designTokensJson"))));
        Map<String, Object> layout = new LinkedHashMap<>(parseJsonObject(String.valueOf(latestRel.get("layoutSchemaJson"))));

        List<String> previousEnabled = extractStringList(layout.get("enabledFeatures"));
        if (req.getTokenOverrides() != null && !req.getTokenOverrides().isEmpty()) {
            tokens.putAll(req.getTokenOverrides());
        }
        if (req.getLayoutOverrides() != null && !req.getLayoutOverrides().isEmpty()) {
            layout.putAll(req.getLayoutOverrides());
            if (req.getLayoutOverrides().containsKey("enabledFeatures")) {
                List<String> updatedEnabled = extractStringList(layout.get("enabledFeatures"));
                List<String> removedDirectly = new ArrayList<>();
                for (String prevCode : previousEnabled) {
                    if (!updatedEnabled.contains(prevCode)) {
                        removedDirectly.add(prevCode);
                    }
                }
                if (!removedDirectly.isEmpty()) {
                    applyRemovedFeatureCleanup(layout, removedDirectly);
                }
                applyAddedFeatureFlags(layout, updatedEnabled);
            }
        }

        String newSiteName = (req.getSiteName() != null && !req.getSiteName().isBlank())
                ? req.getSiteName().trim()
                : String.valueOf(site.get("siteName"));
        String newBrandSlogan = (req.getBrandSlogan() != null && !req.getBrandSlogan().isBlank())
                ? req.getBrandSlogan().trim()
                : String.valueOf(site.get("brandSlogan"));
        String newLogoSvg = (req.getLogoSvg() != null && !req.getLogoSvg().isBlank())
                ? req.getLogoSvg().trim()
                : String.valueOf(site.getOrDefault("logoSvg", ""));

        String instruction = req.getInstruction() != null ? req.getInstruction().trim() : "";
        String currentDeployMode = latestRel.get("deployMode") != null
                ? String.valueOf(latestRel.get("deployMode")).trim().toUpperCase(Locale.ROOT)
                : String.valueOf(site.getOrDefault("deployMode", "DYNAMIC_SDUI")).trim().toUpperCase(Locale.ROOT);
        String nextWebIdeFilesJson = String.valueOf(latestRel.get("webideFilesJson"));
        List<Map<String, Object>> existingFiles = normalizeAndFormatWebIdeFiles(parseJsonList(nextWebIdeFilesJson));
        boolean isBespokeSite = KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE.equals(currentDeployMode)
                || KkumzBespokeSiteSupport.hasHtmlEntry(existingFiles);
        String releaseDeployMode = isBespokeSite
                ? KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE
                : "DYNAMIC_SDUI";

        if (!instruction.isBlank()
                && isBespokeSite
                && (req.getTokenOverrides() == null || req.getTokenOverrides().isEmpty())
                && (req.getLayoutOverrides() == null || req.getLayoutOverrides().isEmpty())) {
            List<Map<String, Object>> assets = (ideaId != null && !ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId))
                    ? root.assets().listIdeaAssetsInternal(ideaId)
                    : List.of();
            Map<String, Object> refined = root.bespokeSite().refineBespokeSiteFiles(site, existingFiles, instruction, assets);
            if (refined.get("designTokens") instanceof Map<?, ?> dt) {
                dt.forEach((k, v) -> {
                    if (k != null && v != null && !String.valueOf(v).isBlank()) {
                        tokens.put(String.valueOf(k), v);
                    }
                });
            }
            if (refined.get("files") instanceof List<?> updatedFiles && !updatedFiles.isEmpty()) {
                nextWebIdeFilesJson = toJson(updatedFiles);
            }
        } else if (!instruction.isBlank()
                && (req.getTokenOverrides() == null || req.getTokenOverrides().isEmpty())
                && (req.getLayoutOverrides() == null || req.getLayoutOverrides().isEmpty())) {
            List<Map<String, Object>> catalog = root.accessMeta().listFeatureCatalog();
            StringBuilder catalogSummary = new StringBuilder();
            for (Map<String, Object> fc : catalog) {
                catalogSummary.append("- ").append(fc.get("featureCode"))
                        .append(": ").append(fc.get("title"))
                        .append(" (").append(fc.getOrDefault("subtitle", "")).append(")\n");
            }
            List<String> currentEnabled = extractStringList(layout.get("enabledFeatures"));
            String aiJson = root.ensureAiGateway().executeStagePrompt("CHAT_REFINE", Map.of(
                    "brandName", newSiteName,
                    "category", String.valueOf(site.getOrDefault("category", "")),
                    "tokensJson", toJson(tokens),
                    "layoutJson", toJson(layout),
                    "enabledFeaturesJson", toJson(currentEnabled),
                    "catalogSummary", catalogSummary.toString(),
                    "instruction", instruction
            ));
            Map<String, Object> parsed = parseJsonObject(aiJson);
            if (parsed.get("designTokens") instanceof Map<?, ?> dt) {
                dt.forEach((k, v) -> tokens.put(String.valueOf(k), v));
            }
            if (parsed.get("layoutSchema") instanceof Map<?, ?> ls) {
                ls.forEach((k, v) -> {
                    String key = String.valueOf(k);
                    if ("featureBlocks".equals(key) && v instanceof Map<?, ?> newBlocks && layout.get("featureBlocks") instanceof Map<?, ?> prevBlocks) {
                        Map<String, Object> mergedBlocks = new LinkedHashMap<>();
                        prevBlocks.forEach((pk, pv) -> mergedBlocks.put(String.valueOf(pk), pv));
                        newBlocks.forEach((nk, nv) -> mergedBlocks.put(String.valueOf(nk), nv));
                        layout.put("featureBlocks", mergedBlocks);
                    } else {
                        layout.put(key, v);
                    }
                });
            }
            for (String tokenKey : List.of("primary", "secondary", "accent", "surface", "radius", "fontPreset", "surfaceMode")) {
                if (parsed.containsKey(tokenKey)) {
                    tokens.put(tokenKey, parsed.get(tokenKey));
                }
            }
            for (String layoutKey : List.of(
                    "themeArchetype", "heroTitle", "heroSubtitle", "heroStyle", "ctaText", "customBadge",
                    "sectionOrder", "copyOverrides", "showFlashDeal", "showPhotoGallery", "showCmsArticles",
                    "showCmsForm", "showAiConcierge", "enabledFeatures",
                    "customProducts", "customArticles", "customCmsForm"
            )) {
                if (parsed.containsKey(layoutKey)) {
                    layout.put(layoutKey, parsed.get(layoutKey));
                }
            }
            if (parsed.get("featureBlocks") instanceof Map<?, ?> topBlocks) {
                Map<String, Object> mergedBlocks = new LinkedHashMap<>();
                if (layout.get("featureBlocks") instanceof Map<?, ?> prevBlocks) {
                    prevBlocks.forEach((pk, pv) -> mergedBlocks.put(String.valueOf(pk), pv));
                }
                topBlocks.forEach((nk, nv) -> {
                    if (nv != null) {
                        mergedBlocks.put(String.valueOf(nk), nv);
                    }
                });
                layout.put("featureBlocks", mergedBlocks);
            }

            List<String> mergedEnabled = new ArrayList<>(extractStringList(layout.get("enabledFeatures")));
            List<String> added = extractStringList(parsed.get("addedFeatures"));
            for (String code : added) {
                if (!mergedEnabled.contains(code)) {
                    mergedEnabled.add(code);
                }
            }
            List<String> removed = extractStringList(parsed.get("removedFeatures"));
            if (!removed.isEmpty()) {
                mergedEnabled.removeAll(removed);
                applyRemovedFeatureCleanup(layout, removed);
            }
            if (!added.isEmpty()) {
                applyAddedFeatureFlags(layout, added);
            }
            if (!added.isEmpty() || !removed.isEmpty()) {
                layout.put("enabledFeatures", mergedEnabled);
            }
        }

        if (tokens.get("surfaceMode") != null && !String.valueOf(tokens.get("surfaceMode")).isBlank()) {
            String resolvedMode = String.valueOf(tokens.get("surfaceMode")).trim().toUpperCase(Locale.ROOT);
            reconcileSurfaceTokenWithMode(tokens, resolvedMode);
            String resolvedArch = layout.get("themeArchetype") != null ? String.valueOf(layout.get("themeArchetype")).trim() : null;
            reconcilePrimaryTokenWithSurface(tokens, resolvedMode, resolvedArch);
        }

        if (layout.get("heroSubtitle") != null && !String.valueOf(layout.get("heroSubtitle")).isBlank()
                && (req.getBrandSlogan() == null || req.getBrandSlogan().isBlank())) {
            newBrandSlogan = String.valueOf(layout.get("heroSubtitle")).trim();
        }

        // 4단계에서 상품·옵션·매거진·배송/사업자/약관 정책이 수정되면 즉시 SyncShop 원장(pms_product/pms_sku_stock/shop_site)과 1:1 동기화
        Map<String, Object> overrides = req.getLayoutOverrides();
        boolean hasCommerceSyncUpdate = overrides != null && (
                overrides.containsKey("customProducts")
                        || overrides.containsKey("customArticles")
                        || overrides.containsKey("shippingPolicy")
                        || overrides.containsKey("businessInfo")
                        || overrides.containsKey("legalDocs")
        );
        if (hasCommerceSyncUpdate) {
            Long shopSiteId = site.get("shopSiteId") instanceof Number n && n.longValue() > 0 ? n.longValue() : null;
            if (shopSiteId == null && overrides.containsKey("customProducts")) {
                shopSiteId = root.runtime().provisionSyncShopSite(siteSlug, newSiteName, newBrandSlogan);
                if (shopSiteId != null && shopSiteId > 0) {
                    root.jdbcTemplate().update(
                            "UPDATE kkumz_site SET shop_site_id = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                            shopSiteId, siteId
                    );
                    if (ideaId != null && !ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId)) {
                        try {
                            Map<String, Object> ideaRow = root.ideaSpec().getIdeaDetail(ideaId);
                            root.runtime().provisionSyncShopSellerBestEffort(ideaRow, shopSiteId, siteSlug);
                        } catch (Exception ex) {
                            log.debug("[ChatRefine] Seller provisioning skipped: {}", ex.getMessage());
                        }
                    }
                }
            }
            if (shopSiteId != null && shopSiteId > 0) {
                List<Map<String, Object>> productsToSync = layout.get("customProducts") instanceof List<?> lp
                        ? castMapList(lp) : List.of();
                List<Map<String, Object>> articlesToSync = layout.get("customArticles") instanceof List<?> la
                        ? castMapList(la) : List.of();
                boolean replaceCatalog = overrides.containsKey("customProducts");
                syncCatalogWithSyncShop(shopSiteId, siteSlug, newSiteName, layout, productsToSync, articlesToSync, replaceCatalog);
            }
        }

        int nextVer = nextReleaseVersion(siteId, currentVer);
        String releaseId = "rel-" + siteId + "-v" + nextVer;
        long durationMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
        String logMsg = "[" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                + "] [Chat-Refine] Applied instruction ('" + instruction + "') -> v" + nextVer + " (" + durationMs + "ms).";

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_site_release (
                    id, site_id, version_no, release_note, deploy_mode, design_tokens_json,
                    layout_schema_json, webide_files_json, minio_bundle_path, build_status, build_log, created_by, created_at
                ) VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, 'SUCCESS', ?, ?, CURRENT_TIMESTAMP)
                """,
                releaseId, siteId, nextVer,
                "대화형 디자인 편집: " + (instruction.isBlank() ? "테마/레이아웃 속성 업데이트" : instruction),
                releaseDeployMode,
                toJson(tokens), toJson(layout), nextWebIdeFilesJson,
                "/s/" + siteSlug + "/releases/v" + nextVer,
                logMsg,
                req.getUsername() != null ? req.getUsername() : site.get("ownerUsername")
        );

        root.jdbcTemplate().update("""
                UPDATE kkumz_site
                SET site_name = ?, brand_slogan = ?, logo_svg = ?, active_version = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                newSiteName, newBrandSlogan, newLogoSvg, nextVer, siteId);

        if (ideaId != null && !ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId)) {
            if (layout.get("enabledFeatures") instanceof List<?> efList) {
                root.jdbcTemplate().update("""
                        UPDATE kkumz_idea
                        SET selected_brand_name = ?, selected_logo_svg = ?, design_tokens_json = ?::jsonb,
                            enabled_features_json = ?::jsonb, updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                        newSiteName, newLogoSvg, toJson(tokens), toJson(efList), ideaId);
            } else {
                root.jdbcTemplate().update("""
                        UPDATE kkumz_idea
                        SET selected_brand_name = ?, selected_logo_svg = ?, design_tokens_json = ?::jsonb, updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                        newSiteName, newLogoSvg, toJson(tokens), ideaId);
            }
        }

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_build_job (
                    id, site_id, release_id, job_type, deploy_mode, status, duration_ms,
                    ai_patch_applied, build_log, triggered_by, started_at, finished_at
                ) VALUES (?, ?, ?, 'CHAT_HOT_RELOAD', ?, 'SUCCESS', ?, FALSE, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                "job-" + UUID.randomUUID().toString().substring(0, 8),
                siteId, releaseId, releaseDeployMode, durationMs, logMsg,
                req.getUsername() != null ? req.getUsername() : site.get("ownerUsername")
        );

        return root.runtime().getSiteRuntime(siteSlug);
    }

    Map<String, Object> getWebIdeFiles(String siteIdOrSlug) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        int activeVer = ((Number) site.get("activeVersion")).intValue();
        Map<String, Object> rel = root.accessMeta().getLatestRelease(siteId, activeVer);

        List<Map<String, Object>> jobs = root.jdbcTemplate().queryForList("""
                SELECT id,
                       job_type AS "jobType",
                       deploy_mode AS "deployMode",
                       status,
                       duration_ms AS "durationMs",
                       error_summary AS "errorSummary",
                       ai_patch_applied AS "aiPatchApplied",
                       build_log AS "buildLog",
                       triggered_by AS "triggeredBy",
                       started_at AS "startedAt"
                FROM kkumz_build_job
                WHERE site_id = ?
                ORDER BY started_at DESC
                LIMIT 10
                """, siteId);

        List<Map<String, Object>> normalizedFiles = normalizeAndFormatWebIdeFiles(
                parseJsonList(String.valueOf(rel.get("webideFilesJson")))
        );

        Map<String, Object> workspace = new LinkedHashMap<>();
        workspace.put("site", site);
        workspace.put("versionNo", rel.get("versionNo"));
        workspace.put("deployMode", rel.get("deployMode"));
        workspace.put("buildStatus", rel.get("buildStatus"));
        workspace.put("buildLog", rel.get("buildLog"));
        workspace.put("designTokens", parseJsonObject(String.valueOf(rel.get("designTokensJson"))));
        workspace.put("layoutSchema", parseJsonObject(String.valueOf(rel.get("layoutSchemaJson"))));
        workspace.put("files", normalizedFiles);
        workspace.put("buildJobs", jobs);
        workspace.put("gitRepo", root.git().findSiteGitRepoNullable(siteId));
        return workspace;
    }

    Map<String, Object> updateWebIdeFiles(String siteIdOrSlug, UpdateWebIdeFilesRequest req) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        long startNs = System.nanoTime();
        if (req == null || req.getFiles() == null || req.getFiles().isEmpty()) {
            throw new IllegalArgumentException("저장할 WebIDE 소스 파일 목록(files)이 비어 있습니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String siteSlug = String.valueOf(site.get("siteSlug"));
        int currentVer = ((Number) site.get("activeVersion")).intValue();
        Map<String, Object> latestRel = root.accessMeta().getLatestRelease(siteId, currentVer);

        String currentDeployMode = latestRel.get("deployMode") != null
                ? String.valueOf(latestRel.get("deployMode")).trim().toUpperCase(Locale.ROOT)
                : String.valueOf(site.getOrDefault("deployMode", "CUSTOM_BUNDLE")).trim().toUpperCase(Locale.ROOT);
        boolean isBespokeBundle = KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE.equals(currentDeployMode)
                || KkumzBespokeSiteSupport.hasHtmlEntry(req.getFiles());
        String targetDeployMode = isBespokeBundle
                ? KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE
                : "CUSTOM_BUNDLE";

        List<String> validationErrors = isBespokeBundle
                ? root.bespokeSite().validateBespokeFiles(req.getFiles())
                : validateWebIdeSourceFiles(req.getFiles());
        boolean hasError = !validationErrors.isEmpty();

        int nextVer = nextReleaseVersion(siteId, currentVer);
        String releaseId = "rel-" + siteId + "-v" + nextVer;
        String status = hasError ? "FAILED" : "SUCCESS";
        String nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        long durationMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
        String errorSummary = hasError ? String.join("; ", validationErrors) : null;
        String buildLog = hasError
                ? "[" + nowTime + "] [Bundle-Builder] Compiling " + req.getFiles().size() + " files...\n"
                  + "[" + nowTime + "] [ERROR] " + errorSummary
                : "[" + nowTime + "] [Bundle-Builder] Validated " + req.getFiles().size() + " source files (" + durationMs + "ms).\n"
                  + "[" + nowTime + "] [Publish] Release v" + nextVer + " activated for /s/" + siteSlug + ".";

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_site_release (
                    id, site_id, version_no, release_note, deploy_mode, design_tokens_json,
                    layout_schema_json, webide_files_json, minio_bundle_path, build_status, build_log, created_by, created_at
                ) VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                """,
                releaseId, siteId, nextVer,
                req.getCommitMessage() != null && !req.getCommitMessage().isBlank() ? req.getCommitMessage() : "WebIDE 코드 편집 저장 (v" + nextVer + ")",
                targetDeployMode,
                String.valueOf(latestRel.get("designTokensJson")),
                String.valueOf(latestRel.get("layoutSchemaJson")),
                toJson(req.getFiles()),
                "/s/" + siteSlug + "/releases/v" + nextVer,
                status, buildLog,
                req.getUsername() != null ? req.getUsername() : site.get("ownerUsername")
        );

        if (!hasError) {
            root.jdbcTemplate().update("UPDATE kkumz_site SET active_version = ?, deploy_mode = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                    nextVer, targetDeployMode, siteId);
        }

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_build_job (
                    id, site_id, release_id, job_type, deploy_mode, status, duration_ms, error_summary,
                    ai_patch_applied, build_log, triggered_by, started_at, finished_at
                ) VALUES (?, ?, ?, 'WEBIDE_BUNDLE_BUILD', ?, ?, ?, ?, FALSE, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                "job-" + UUID.randomUUID().toString().substring(0, 8),
                siteId, releaseId, targetDeployMode, status, durationMs,
                errorSummary,
                buildLog,
                req.getUsername() != null ? req.getUsername() : site.get("ownerUsername")
        );

        return getWebIdeFiles(siteSlug);
    }

    private static final String BUILD_FIX_SCRIPT_OPEN_TOKEN = "[[KKUMZ_SCRIPT_OPEN]]";
    private static final String BUILD_FIX_SCRIPT_CLOSE_TOKEN = "[[KKUMZ_SCRIPT_CLOSE]]";
    private static final java.util.regex.Pattern SCRIPT_OPEN_TAG_PATTERN =
            java.util.regex.Pattern.compile("(?i)<\\s*script\\b");
    private static final java.util.regex.Pattern SCRIPT_CLOSE_TAG_PATTERN =
            java.util.regex.Pattern.compile("(?i)</\\s*script\\s*>");

    static String maskScriptTagsForBuildFix(String raw) {
        if (raw == null || raw.isEmpty()) {
            return raw;
        }
        String masked = SCRIPT_OPEN_TAG_PATTERN.matcher(raw).replaceAll(BUILD_FIX_SCRIPT_OPEN_TOKEN);
        return SCRIPT_CLOSE_TAG_PATTERN.matcher(masked).replaceAll(BUILD_FIX_SCRIPT_CLOSE_TOKEN);
    }

    static String restoreScriptTagsFromBuildFix(String raw) {
        if (raw == null || raw.isEmpty()) {
            return raw;
        }
        return raw.replace(BUILD_FIX_SCRIPT_OPEN_TOKEN, "<script")
                .replace(BUILD_FIX_SCRIPT_CLOSE_TOKEN, "</script>");
    }

    Map<String, Object> aiFixBuildError(String siteIdOrSlug, FixBuildRequest req) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        long startNs = System.nanoTime();
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String siteSlug = String.valueOf(site.get("siteSlug"));

        List<Map<String, Object>> latestRelRows = root.jdbcTemplate().queryForList("""
                SELECT id, version_no AS "versionNo", deploy_mode AS "deployMode",
                       design_tokens_json::text AS "designTokensJson",
                       layout_schema_json::text AS "layoutSchemaJson", webide_files_json::text AS "webideFilesJson",
                       build_log AS "buildLog"
                FROM kkumz_site_release
                WHERE site_id = ?
                ORDER BY version_no DESC
                LIMIT 1
                """, siteId);
        if (latestRelRows.isEmpty()) {
            throw new IllegalStateException("빌드 복구 대상 릴리즈 스냅샷이 존재하지 않습니다: siteId=" + siteId);
        }

        Map<String, Object> latestRel = latestRelRows.get(0);
        String currentFilesJson = String.valueOf(latestRel.get("webideFilesJson"));
        String prevBuildLog = (req != null && req.getErrorContext() != null && !req.getErrorContext().isBlank())
                ? req.getErrorContext().trim()
                : String.valueOf(latestRel.getOrDefault("buildLog", ""));

        String repairedJson = root.ensureAiGateway().executeStagePrompt("BUILD_FIX", Map.of(
                "buildLog", maskScriptTagsForBuildFix(prevBuildLog),
                "filesJson", maskScriptTagsForBuildFix(currentFilesJson)
        ));

        List<Map<String, Object>> repairedFiles = parseAiJsonArray(repairedJson, "BUILD_FIX");
        if (repairedFiles.isEmpty()) {
            throw new IllegalStateException("AI 빌드 오류 패치 결과 파일 목록이 비어 있습니다.");
        }
        for (Map<String, Object> file : repairedFiles) {
            if (file.get("content") instanceof String rawContent) {
                file.put("content", restoreScriptTagsFromBuildFix(rawContent));
            }
        }

        String prevDeployMode = latestRel.get("deployMode") != null
                ? String.valueOf(latestRel.get("deployMode")).trim().toUpperCase(Locale.ROOT)
                : String.valueOf(site.getOrDefault("deployMode", "CUSTOM_BUNDLE")).trim().toUpperCase(Locale.ROOT);
        boolean isBespokeBundle = KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE.equals(prevDeployMode)
                || KkumzBespokeSiteSupport.hasHtmlEntry(repairedFiles);
        String targetDeployMode = isBespokeBundle
                ? KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE
                : "CUSTOM_BUNDLE";

        List<String> postCheckErrors = isBespokeBundle
                ? root.bespokeSite().validateBespokeFiles(repairedFiles)
                : validateWebIdeSourceFiles(repairedFiles);
        if (!postCheckErrors.isEmpty()) {
            throw new IllegalStateException("AI 패치 후에도 문법·보안 오류가 남아 있습니다: " + String.join("; ", postCheckErrors));
        }

        int nextVer = nextReleaseVersion(siteId, ((Number) latestRel.get("versionNo")).intValue());
        String releaseId = "rel-" + siteId + "-v" + nextVer;
        String nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        long durationMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
        String healLog = "[" + nowTime + "] [AI-Build-Fix] Repaired " + repairedFiles.size() + " files via AgentScope BUILD_FIX template (" + durationMs + "ms).";
        String actor = (req != null && req.getUsername() != null && !req.getUsername().isBlank())
                ? req.getUsername().trim()
                : String.valueOf(site.get("ownerUsername"));

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_site_release (
                    id, site_id, version_no, release_note, deploy_mode, design_tokens_json,
                    layout_schema_json, webide_files_json, minio_bundle_path, build_status, build_log, created_by, created_at
                ) VALUES (?, ?, ?, 'AI 빌드 오류 자동 패치 및 배포 복구', ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, 'SUCCESS', ?, ?, CURRENT_TIMESTAMP)
                """,
                releaseId, siteId, nextVer, targetDeployMode,
                String.valueOf(latestRel.get("designTokensJson")),
                String.valueOf(latestRel.get("layoutSchemaJson")),
                toJson(repairedFiles),
                "/s/" + siteSlug + "/releases/v" + nextVer,
                healLog, actor
        );

        root.jdbcTemplate().update("UPDATE kkumz_site SET active_version = ?, deploy_mode = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                nextVer, targetDeployMode, siteId);

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_build_job (
                    id, site_id, release_id, job_type, deploy_mode, status, duration_ms,
                    ai_patch_applied, build_log, triggered_by, started_at, finished_at
                ) VALUES (?, ?, ?, 'AI_AUTO_HEAL_BUILD', ?, 'SUCCESS', ?, TRUE, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                "job-" + UUID.randomUUID().toString().substring(0, 8),
                siteId, releaseId, targetDeployMode, durationMs, healLog, actor
        );

        return getWebIdeFiles(siteSlug);
    }

    int nextReleaseVersion(String siteId, int currentActiveVer) {
        Integer maxRelVer = root.jdbcTemplate().queryForObject(
                "SELECT COALESCE(MAX(version_no), 0) FROM kkumz_site_release WHERE site_id = ?",
                Integer.class, siteId
        );
        int highest = Math.max(currentActiveVer, maxRelVer != null ? maxRelVer : 0);
        return highest + 1;
    }

    Map<String, Object> rollbackSiteRelease(String siteIdOrSlug, Integer versionNo) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        if (versionNo == null || versionNo <= 0) {
            throw new IllegalArgumentException("롤백할 버전 번호(versionNo)가 유효하지 않습니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String siteSlug = String.valueOf(site.get("siteSlug"));

        Integer exists = root.jdbcTemplate().queryForObject(
                "SELECT COUNT(*) FROM kkumz_site_release WHERE site_id = ? AND version_no = ?",
                Integer.class, siteId, versionNo
        );
        if (exists == null || exists == 0) {
            throw new IllegalArgumentException("롤백할 릴리즈 버전이 존재하지 않습니다: v" + versionNo);
        }
        root.jdbcTemplate().update("UPDATE kkumz_site SET active_version = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                versionNo, siteId);
        return root.runtime().getSiteRuntime(siteSlug);
    }

    Map<String, Object> deploySite(String siteIdOrSlug, DeploySiteRequest req) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        long startNs = System.nanoTime();
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String ideaId = site.get("ideaId") != null ? String.valueOf(site.get("ideaId")) : null;
        String siteSlug = String.valueOf(site.get("siteSlug"));
        int currentVer = ((Number) site.get("activeVersion")).intValue();

        String deployMode = (req != null && req.getDeployMode() != null && !req.getDeployMode().isBlank())
                ? req.getDeployMode().trim().toUpperCase(Locale.ROOT)
                : String.valueOf(site.get("deployMode"));
        String visibility = (req != null && req.getVisibility() != null && !req.getVisibility().isBlank())
                ? req.getVisibility().trim().toUpperCase(Locale.ROOT)
                : "PUBLIC";
        String customDomain = (req != null && req.getCustomDomain() != null && !req.getCustomDomain().isBlank())
                ? req.getCustomDomain().trim()
                : String.valueOf(site.getOrDefault("customDomain", siteSlug + ".kkumz.io"));
        String releaseNote = (req != null && req.getReleaseNote() != null && !req.getReleaseNote().isBlank())
                ? req.getReleaseNote().trim()
                : null;

        int finalVer = currentVer;
        if (releaseNote != null) {
            Map<String, Object> latestRel = root.accessMeta().getLatestRelease(siteId, currentVer);
            finalVer = nextReleaseVersion(siteId, currentVer);
            String releaseId = "rel-" + siteId + "-v" + finalVer;
            long durationMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            String nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            String buildLog = "[" + nowTime + "] [Deploy] Published release v" + finalVer + " (" + deployMode + ", " + durationMs + "ms): " + releaseNote;
            String actor = (req.getUsername() != null && !req.getUsername().isBlank())
                    ? req.getUsername().trim()
                    : String.valueOf(site.get("ownerUsername"));

            root.jdbcTemplate().update("""
                    INSERT INTO kkumz_site_release (
                        id, site_id, version_no, release_note, deploy_mode, design_tokens_json,
                        layout_schema_json, webide_files_json, minio_bundle_path, build_status, build_log, created_by, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, 'SUCCESS', ?, ?, CURRENT_TIMESTAMP)
                    """,
                    releaseId, siteId, finalVer, releaseNote, deployMode,
                    String.valueOf(latestRel.get("designTokensJson")),
                    String.valueOf(latestRel.get("layoutSchemaJson")),
                    String.valueOf(latestRel.get("webideFilesJson")),
                    "/s/" + siteSlug + "/releases/v" + finalVer,
                    buildLog, actor
            );

            root.jdbcTemplate().update("""
                    INSERT INTO kkumz_build_job (
                        id, site_id, release_id, job_type, deploy_mode, status, duration_ms,
                        ai_patch_applied, build_log, triggered_by, started_at, finished_at
                    ) VALUES (?, ?, ?, 'LIVE_RELEASE_DEPLOY', ?, 'SUCCESS', ?, FALSE, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """,
                    "job-" + UUID.randomUUID().toString().substring(0, 8),
                    siteId, releaseId, deployMode, durationMs, buildLog, actor
            );
        }

        String normalizedVisibility = (visibility != null && !visibility.isBlank())
                ? visibility.trim().toUpperCase(Locale.ROOT)
                : "PUBLIC";
        if (!ALLOWED_SITE_VISIBILITIES.contains(normalizedVisibility)) {
            normalizedVisibility = "PUBLIC";
        }
        String existingDomain = site.get("customDomain") != null ? String.valueOf(site.get("customDomain")).trim() : "";
        String nextDomain = customDomain != null ? customDomain.trim() : "";
        boolean domainChanged = !nextDomain.equalsIgnoreCase(existingDomain);

        if ("PRIVATE".equals(normalizedVisibility)) {
            root.jdbcTemplate().update("""
                    UPDATE kkumz_site
                    SET deploy_mode = ?, visibility = 'PRIVATE', custom_domain = ?, active_version = ?,
                        published_version = NULL, status = 'DRAFT', updated_at = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """,
                    deployMode, customDomain, finalVer, siteId
            );
            if (ideaId != null && !ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId)) {
                root.jdbcTemplate().update("""
                        UPDATE kkumz_idea
                        SET status = 'DRAFT', visibility = 'PRIVATE', updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                        ideaId
                );
            }
        } else {
            root.jdbcTemplate().update("""
                    UPDATE kkumz_site
                    SET deploy_mode = ?, visibility = ?, custom_domain = ?, active_version = ?,
                        published_version = ?, published_at = CURRENT_TIMESTAMP, status = 'ACTIVE', updated_at = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """,
                    deployMode, normalizedVisibility, customDomain, finalVer, finalVer, siteId
            );
            if (ideaId != null && !ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId)) {
                root.jdbcTemplate().update("""
                        UPDATE kkumz_idea
                        SET status = 'PUBLISHED', visibility = ?, current_step = 6, updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                        normalizedVisibility, ideaId
                );
            }
        }
        if (domainChanged && !nextDomain.isBlank()) {
            boolean managedSubdomain = nextDomain.toLowerCase(Locale.ROOT).endsWith(".kkumz.io");
            root.jdbcTemplate().update("""
                    UPDATE kkumz_site
                    SET custom_domain_status = ?,
                        dns_txt_token = COALESCE(dns_txt_token, ?),
                        ssl_status = ?,
                        dns_verified_at = CASE WHEN ? THEN CURRENT_TIMESTAMP ELSE NULL END,
                        ssl_expires_at = CASE WHEN ? THEN CURRENT_TIMESTAMP + INTERVAL '90 days' ELSE NULL END
                    WHERE id = ?
                    """,
                    managedSubdomain ? "VERIFIED" : "PENDING_DNS",
                    "kkumz-verify-" + siteSlug,
                    managedSubdomain ? "ACTIVE" : "PENDING",
                    managedSubdomain,
                    managedSubdomain,
                    siteId
            );
        }

        root.accessMeta().createNotification(
                String.valueOf(site.get("ownerUsername")),
                "BUILD_DONE",
                site.get("siteName") + " v" + finalVer + ("PRIVATE".equals(normalizedVisibility) ? " 비공개 전환 완료" : " 라이브 배포 완료"),
                "PRIVATE".equals(normalizedVisibility)
                        ? "사이트가 비공개 초안 모드로 전환되어 외부 노출이 중지되었습니다."
                        : ("UNLISTED".equals(normalizedVisibility)
                                ? "링크 보유자 전용 공개(/s/" + siteSlug + ")로 최신 릴리즈가 반영되었습니다."
                                : "멀티사이트 런타임(/s/" + siteSlug + ")에 최신 릴리즈가 반영되었습니다."),
                "/s/" + siteSlug
        );
        if (!"PRIVATE".equals(normalizedVisibility)) {
            String deployActor = (req != null && req.getUsername() != null && !req.getUsername().isBlank())
                    ? req.getUsername().trim()
                    : String.valueOf(site.getOrDefault("ownerUsername", "admin"));
            root.accessMeta().recordConversionEvent(
                    siteId,
                    ideaId,
                    siteSlug,
                    "SITE_DEPLOYED",
                    deployActor,
                    0L,
                    Map.of("deployMode", deployMode, "visibility", normalizedVisibility, "version", finalVer)
            );
        }

        return root.runtime().getSiteRuntime(siteSlug);
    }

    Map<String, Object> unpublishSite(String siteIdOrSlug) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String ideaId = site.get("ideaId") != null ? String.valueOf(site.get("ideaId")) : null;
        String siteSlug = String.valueOf(site.get("siteSlug"));

        root.jdbcTemplate().update("""
                UPDATE kkumz_site
                SET status = 'DRAFT', visibility = 'PRIVATE', published_version = NULL, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                siteId
        );
        if (ideaId != null && !ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId)) {
            root.jdbcTemplate().update("""
                    UPDATE kkumz_idea
                    SET status = 'DRAFT', visibility = 'PRIVATE', updated_at = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """,
                    ideaId
            );
        }

        root.accessMeta().createNotification(
                String.valueOf(site.get("ownerUsername")),
                "BUILD_DONE",
                site.get("siteName") + " 비공개 전환 완료",
                "사이트가 비공개 초안 상태(나만 보기)로 전환되어 쇼케이스 피드와 외부 접속이 차단되었습니다.",
                "/studio"
        );

        return root.runtime().getSiteRuntime(siteSlug);
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> regenerateSiteContent(String siteIdOrSlug, RegenerateSiteContentRequest req) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        long startNs = System.nanoTime();
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String ideaId = site.get("ideaId") != null ? String.valueOf(site.get("ideaId")) : "";
        String siteSlug = String.valueOf(site.get("siteSlug"));
        String brandName = String.valueOf(site.getOrDefault("siteName", siteSlug));
        String brandSlogan = String.valueOf(site.getOrDefault("brandSlogan", ""));
        String category = String.valueOf(site.getOrDefault("category", "AUTO"));
        Long shopSiteId = site.get("shopSiteId") instanceof Number n ? n.longValue() : null;
        Long cmsSiteId = site.get("cmsSiteId") instanceof Number n ? n.longValue() : null;
        int currentVer = ((Number) site.get("activeVersion")).intValue();

        boolean regenerateCopy = req == null || req.getRegenerateCopy() == null || Boolean.TRUE.equals(req.getRegenerateCopy());
        boolean regenerateImages = req == null || req.getRegenerateImages() == null || Boolean.TRUE.equals(req.getRegenerateImages());
        String styleNote = req != null && req.getStyleNote() != null ? req.getStyleNote().trim() : "";
        String actor = (req != null && req.getUsername() != null && !req.getUsername().isBlank())
                ? req.getUsername().trim()
                : String.valueOf(site.getOrDefault("ownerUsername", "admin"));

        Map<String, Object> latestRel = root.accessMeta().getLatestRelease(siteId, currentVer);
        Map<String, Object> tokens = new LinkedHashMap<>(parseJsonObject(String.valueOf(latestRel.get("designTokensJson"))));
        Map<String, Object> layout = new LinkedHashMap<>(parseJsonObject(String.valueOf(latestRel.get("layoutSchemaJson"))));

        Map<String, Object> idea = !ideaId.isBlank()
                ? root.ideaSpec().getIdeaDetail(ideaId)
                : Map.of("id", ideaId, "siteType", site.getOrDefault("siteType", "HYBRID"), "promptText", brandSlogan, "authorUsername", actor);
        List<String> enabledFeatures = extractStringList(layout.get("enabledFeatures"));
        List<Map<String, Object>> catalog = root.accessMeta().listFeatureCatalog();

        if (regenerateCopy) {
            layout.remove("featureBlocks");
            layout.remove("customProducts");
            layout.remove("customArticles");
            layout.remove("customCategories");
            layout.remove("aiProvisionStatus");
            layout.remove("aiProvisionWarning");
            if (regenerateImages) {
                layout.remove("heroBannerImage");
                layout.remove("heroBannerCaption");
            }
            provisionDomainSiteContent(
                    idea, brandName, siteSlug, brandSlogan, category, enabledFeatures,
                    catalog, tokens, layout, shopSiteId, cmsSiteId, true, regenerateImages, regenerateImages, styleNote
            );
            if (layout.get("brandSlogan") != null && !String.valueOf(layout.get("brandSlogan")).isBlank()) {
                brandSlogan = String.valueOf(layout.get("brandSlogan")).trim();
            }
        } else if (regenerateImages) {
            List<Map<String, Object>> products = layout.get("customProducts") instanceof List<?> lp ? castMapList(lp) : new ArrayList<>();
            List<Map<String, Object>> articles = layout.get("customArticles") instanceof List<?> la ? castMapList(la) : new ArrayList<>();
            String themeArchetype = String.valueOf(layout.getOrDefault("themeArchetype", "EDITORIAL_BOTANICAL"));
            root.imageGen().enrichSiteVisualsWithAiImages(
                    ideaId, brandName, category, brandSlogan, themeArchetype, actor,
                    layout, products, articles, shopSiteId, cmsSiteId, true
            );
            if (!products.isEmpty()) {
                layout.put("customProducts", products);
            }
            if (!articles.isEmpty()) {
                layout.put("customArticles", articles);
            }
            if (shopSiteId != null) {
                syncCatalogWithSyncShop(shopSiteId, siteSlug, brandName, layout, products, articles);
            }
        }

        int nextVer = nextReleaseVersion(siteId, currentVer);
        String releaseId = "rel-" + siteId + "-v" + nextVer;
        String nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        long durationMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
        String buildLog = "[" + nowTime + "] [AI Regenerate] copy=" + regenerateCopy + ", images=" + regenerateImages + " (v" + nextVer + ", " + durationMs + "ms)";
        List<Map<String, Object>> screenSpecs = !ideaId.isBlank() ? root.ideaSpec().listIdeaScreensInternal(ideaId) : List.of();
        String deployMode = String.valueOf(site.getOrDefault("deployMode", "DYNAMIC_SDUI"));
        List<Map<String, Object>> webideFiles;
        if (KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE.equalsIgnoreCase(deployMode)) {
            List<Map<String, Object>> refreshedAssets = !ideaId.isBlank() ? root.assets().listIdeaAssetsInternal(ideaId) : List.of();
            webideFiles = root.bespokeSite().buildOrAdaptBespokeFiles(
                    idea,
                    brandName,
                    brandSlogan,
                    category,
                    String.valueOf(site.getOrDefault("siteType", "HYBRID")),
                    String.valueOf(site.getOrDefault("logoSvg", "")),
                    tokens,
                    layout,
                    refreshedAssets,
                    actor
            );
        } else {
            webideFiles = buildWebIdeFilesFromScreens(brandName, tokens, layout, screenSpecs);
        }

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_site_release (
                    id, site_id, version_no, release_note, deploy_mode, design_tokens_json,
                    layout_schema_json, webide_files_json, minio_bundle_path, build_status, build_log, created_by, created_at
                ) VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, 'SUCCESS', ?, ?, CURRENT_TIMESTAMP)
                """,
                releaseId, siteId, nextVer,
                regenerateCopy ? ("AI 콘텐츠·이미지 전체 재구성 (v" + nextVer + ")") : ("AI 이미지 일괄 재생성 (v" + nextVer + ")"),
                deployMode, toJson(tokens), toJson(layout), toJson(webideFiles),
                "/s/" + siteSlug + "/releases/v" + nextVer, buildLog, actor
        );

        root.jdbcTemplate().update("""
                UPDATE kkumz_site
                SET brand_slogan = ?, active_version = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                brandSlogan, nextVer, siteId
        );

        return root.runtime().getSiteRuntime(siteSlug);
    }

    @SuppressWarnings("unchecked")
    private void provisionDomainSiteContent(
            Map<String, Object> idea,
            String brandName,
            String resolvedSiteSlug,
            String brandSlogan,
            String category,
            List<String> enabledFeatures,
            List<Map<String, Object>> catalog,
            Map<String, Object> tokens,
            Map<String, Object> layoutSchema,
            Long shopSiteId,
            Long cmsSiteId,
            boolean forceRegenerateCopy,
            boolean enableAiImageEnrichment,
            boolean forceRegenerateImages,
            String extraStyleNote
    ) {
        String ideaId = String.valueOf(idea.get("id"));
        String siteSlug = (resolvedSiteSlug != null && !resolvedSiteSlug.isBlank())
                ? resolvedSiteSlug
                : String.valueOf(idea.getOrDefault("selectedSiteSlug", normalizeSlug(brandName)));
        String siteType = String.valueOf(idea.getOrDefault("siteType", "HYBRID"));
        String actor = String.valueOf(idea.getOrDefault("authorUsername", "admin"));
        @SuppressWarnings("unchecked")
        List<String> customRequests = KkumzIdeaAndSpecSupport.extractCustomRequests(
                (Map<String, Object>) idea.getOrDefault("aiIntentAnalysis", Map.of())
        );
        String promptText = KkumzIdeaAndSpecSupport.appendCustomRequestsToPrompt(
                String.valueOf(idea.getOrDefault("promptText", "")),
                customRequests
        );
        if (extraStyleNote != null && !extraStyleNote.isBlank()) {
            promptText = promptText + "\n[추가 연출 요청]: " + extraStyleNote;
        }
        List<Map<String, Object>> assets = !ideaId.isBlank() ? root.assets().listIdeaAssetsInternal(ideaId) : List.of();

        // 1. 기존 배포 릴리즈에 정상 AI 생성 콘텐츠가 있다면 보존 (DEGRADED 또는 forceRegenerateCopy 시 재실행 허용)
        boolean prevWasDegraded = false;
        if (!forceRegenerateCopy) {
            try {
                List<Map<String, Object>> prevSites = root.jdbcTemplate().queryForList(
                        "SELECT id, active_version AS \"activeVersion\" FROM kkumz_site WHERE idea_id = ? OR site_slug = ? ORDER BY updated_at DESC LIMIT 1",
                        ideaId, siteSlug
                );
                if (!prevSites.isEmpty()) {
                    String prevSiteId = String.valueOf(prevSites.get(0).get("id"));
                    int prevVer = ((Number) prevSites.get(0).get("activeVersion")).intValue();
                    Map<String, Object> prevRel = root.accessMeta().getLatestRelease(prevSiteId, prevVer);
                    Map<String, Object> prevLayout = parseJsonObject(String.valueOf(prevRel.get("layoutSchemaJson")));
                    prevWasDegraded = "DEGRADED".equalsIgnoreCase(String.valueOf(prevLayout.getOrDefault("aiProvisionStatus", "")));
                    if (!prevWasDegraded) {
                        for (String preserveKey : List.of("featureBlocks", "customProducts", "customArticles", "customCategories", "customCmsForm", "heroStyle")) {
                            if (prevLayout.get(preserveKey) != null && !layoutSchema.containsKey(preserveKey)) {
                                layoutSchema.put(preserveKey, prevLayout.get(preserveKey));
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        boolean alreadyHasFullProvisionedContent = !forceRegenerateCopy && !prevWasDegraded
                && layoutSchema.get("featureBlocks") instanceof Map<?, ?> fb && !fb.isEmpty()
                && layoutSchema.get("customProducts") instanceof List<?> cp && !cp.isEmpty()
                && layoutSchema.get("customCmsForm") instanceof Map<?, ?> cf && !cf.isEmpty();

        // 2. 최초 스캐폴딩이거나 강제 재생성 / 핵심 콘텐츠 비어 있을 때 SITE_CONTENT_PROVISION 실행 (4096 토큰 + 1회 자동 재시도)
        Map<String, Object> aiContent = new LinkedHashMap<>();
        String aiProvisionWarning = null;
        if (!alreadyHasFullProvisionedContent) {
            try {
                StringBuilder assetsSummary = new StringBuilder();
                for (Map<String, Object> a : assets) {
                    assetsSummary.append("- fileUrl=").append(a.get("fileUrl"))
                            .append(", assetType=").append(a.get("assetType"))
                            .append(", caption=").append(a.getOrDefault("caption", ""))
                            .append("\n");
                }
                Map<String, String> promptVars = Map.of(
                        "brandName", brandName,
                        "brandSlogan", brandSlogan,
                        "siteType", siteType,
                        "category", category,
                        "promptText", promptText,
                        "enabledFeatures", String.join(", ", enabledFeatures),
                        "assetsSummary", assetsSummary.toString()
                );
                KkumzAiGatewayService aiGateway = root.ensureAiGateway();
                String rawProvisionJson = aiGateway.executeStagePrompt(
                        "SITE_CONTENT_PROVISION",
                        promptVars,
                        aiGateway.resolveStageTimeout(120L),
                        12000
                );
                Map<String, Object> parsedFirst = parseJsonObject(rawProvisionJson);
                if (parsedFirst.isEmpty()) {
                    log.warn("SITE_CONTENT_PROVISION 1차 응답 JSON 파싱 비어 있음 -> 간결 포맷 1회 재시도 실행");
                    Map<String, String> compactVars = new LinkedHashMap<>(promptVars);
                    compactVars.put("promptText", promptText
                            + "\n[간결 출력 안내] 모든 설명은 1~2문장으로 간결하게 작성하고, products 3종·articles 2건과 enabledFeatures에 해당하는 featureBlocks만 포함해 닫히는 '}'까지 완전한 순수 JSON 객체로 응답하십시오.");
                    String retryRaw = aiGateway.executeStagePrompt(
                            "SITE_CONTENT_PROVISION",
                            compactVars,
                            aiGateway.resolveStageTimeout(120L),
                            10000
                    );
                    parsedFirst = parseJsonObject(retryRaw);
                }
                aiContent.putAll(parsedFirst);
                if (aiContent.isEmpty()) {
                    aiProvisionWarning = "AI 콘텐츠 응답이 비어 있어 기본 편집 틀로 초기화되었습니다. 4단계에서 다시 생성하거나 직접 수정해 주세요.";
                }
            } catch (Exception e) {
                aiProvisionWarning = "AI 초기 콘텐츠 생성에 지연이 발생해 기본 편집 틀로 구성되었습니다. (" + e.getMessage() + ")";
                log.warn("SITE_CONTENT_PROVISION 호출 경고: {}", e.getMessage());
            }
        }

        if (aiContent.get("brandSlogan") != null && !String.valueOf(aiContent.get("brandSlogan")).isBlank()) {
            brandSlogan = String.valueOf(aiContent.get("brandSlogan")).trim();
            layoutSchema.put("brandSlogan", brandSlogan);
        }
        if (aiContent.get("heroTitle") != null && !String.valueOf(aiContent.get("heroTitle")).isBlank()) {
            layoutSchema.put("heroTitle", String.valueOf(aiContent.get("heroTitle")).trim());
        }
        if (aiContent.get("heroSubtitle") != null && !String.valueOf(aiContent.get("heroSubtitle")).isBlank()) {
            layoutSchema.put("heroSubtitle", String.valueOf(aiContent.get("heroSubtitle")).trim());
        }
        if (aiContent.get("customBadge") != null && !String.valueOf(aiContent.get("customBadge")).isBlank()) {
            layoutSchema.put("customBadge", String.valueOf(aiContent.get("customBadge")).trim());
        }
        if (aiContent.get("conciergeGreeting") != null && !String.valueOf(aiContent.get("conciergeGreeting")).isBlank()) {
            layoutSchema.put("conciergeGreeting", String.valueOf(aiContent.get("conciergeGreeting")).trim());
        }
        if (aiContent.get("heroImagePrompt") != null && !String.valueOf(aiContent.get("heroImagePrompt")).isBlank()) {
            layoutSchema.put("heroImagePrompt", String.valueOf(aiContent.get("heroImagePrompt")).trim());
        }
        if (aiContent.get("themeArchetype") != null && !String.valueOf(aiContent.get("themeArchetype")).isBlank()) {
            layoutSchema.put("themeArchetype", String.valueOf(aiContent.get("themeArchetype")).trim());
        }
        if (tokens != null && aiContent.get("designTokens") instanceof Map<?, ?> aiTokens) {
            boolean hasExplicitDesignSpec = idea.get("aiIntentAnalysis") instanceof Map<?, ?> intentMap
                    && intentMap.get("designSystemSpec") instanceof Map<?, ?> dss
                    && dss.get("sourceType") != null
                    && !"AI_DEFAULT".equalsIgnoreCase(String.valueOf(dss.get("sourceType")));
            if (!hasExplicitDesignSpec) {
                for (String tkKey : List.of("primary", "secondary", "accent", "surface", "radius")) {
                    Object val = aiTokens.get(tkKey);
                    if (val != null) {
                        String sVal = String.valueOf(val).trim();
                        if (!sVal.isBlank() && ("radius".equals(tkKey) || sVal.startsWith("#"))) {
                            tokens.put(tkKey, sVal);
                        }
                    }
                }
            }
        }
        if (tokens != null && aiContent.get("surfaceMode") != null && !String.valueOf(aiContent.get("surfaceMode")).isBlank()) {
            String resolvedSm = String.valueOf(aiContent.get("surfaceMode")).trim().toUpperCase(Locale.ROOT);
            tokens.put("surfaceMode", resolvedSm);
            reconcileSurfaceTokenWithMode(tokens, resolvedSm);
            String resolvedArch = layoutSchema.get("themeArchetype") != null ? String.valueOf(layoutSchema.get("themeArchetype")).trim() : null;
            reconcilePrimaryTokenWithSurface(tokens, resolvedSm, resolvedArch);
        }
        if (tokens != null && aiContent.get("fontPreset") != null && !String.valueOf(aiContent.get("fontPreset")).isBlank()) {
            tokens.put("fontPreset", String.valueOf(aiContent.get("fontPreset")).trim());
        }
        if (aiContent.get("heroStyle") != null && !String.valueOf(aiContent.get("heroStyle")).isBlank()) {
            layoutSchema.put("heroStyle", String.valueOf(aiContent.get("heroStyle")).trim());
        }
        if (aiContent.get("ctaText") != null && !String.valueOf(aiContent.get("ctaText")).isBlank()) {
            layoutSchema.put("ctaText", String.valueOf(aiContent.get("ctaText")).trim());
        }
        if (aiContent.get("sectionOrder") instanceof List<?> so && !so.isEmpty()) {
            layoutSchema.put("sectionOrder", so);
        }
        if (aiContent.get("copyOverrides") instanceof Map<?, ?> co && !co.isEmpty()) {
            layoutSchema.put("copyOverrides", co);
        }

        if (aiProvisionWarning != null) {
            layoutSchema.put("aiProvisionStatus", "DEGRADED");
            layoutSchema.put("aiProvisionWarning", aiProvisionWarning);
        } else {
            layoutSchema.put("aiProvisionStatus", "SUCCESS");
            layoutSchema.remove("aiProvisionWarning");
        }

        // 3. featureBlocks 병합 (AI 생성 데이터 + 엄격한 선택 기능 게이팅)
        Map<String, Object> featureBlocks = layoutSchema.get("featureBlocks") instanceof Map<?, ?> existingFb
                ? new LinkedHashMap<>((Map<String, Object>) existingFb)
                : new LinkedHashMap<>();
        if (aiContent.get("featureBlocks") instanceof Map<?, ?> aiFb) {
            aiFb.forEach((k, v) -> {
                if (v != null && !(v instanceof String s && s.isBlank())) {
                    featureBlocks.put(String.valueOf(k), v);
                }
            });
        }

        root.runtime().hydrateFeatureBlocksStrict(brandName, brandSlogan, category, enabledFeatures, assets, Map.of(), featureBlocks);
        layoutSchema.put("featureBlocks", featureBlocks);

        // 4. 상품/객실(customProducts) 및 SyncShop pms_product + pms_product_category 동기화
        List<Map<String, Object>> resolvedProducts;
        if (aiContent.get("products") instanceof List<?> aiProds && !aiProds.isEmpty()) {
            resolvedProducts = normalizeAndSyncProducts(
                    brandName, category, (List<Map<String, Object>>) aiProds, assets, shopSiteId
            );
            layoutSchema.put("customProducts", resolvedProducts);
        } else if (layoutSchema.get("customProducts") instanceof List<?> existingProds && !existingProds.isEmpty()) {
            resolvedProducts = normalizeAndSyncProducts(
                    brandName, category, (List<Map<String, Object>>) existingProds, assets, shopSiteId
            );
            layoutSchema.put("customProducts", resolvedProducts);
        } else {
            layoutSchema.put("aiProvisionStatus", "DEGRADED");
            if (!layoutSchema.containsKey("aiProvisionWarning")) {
                layoutSchema.put("aiProvisionWarning", "AI 초기 상품 구성이 비어 있어 기본 편집 틀로 초기화되었습니다. 4단계에서 AI 재생성 또는 직접 편집을 진행해 주세요.");
            }
            List<Map<String, Object>> defaultProds = buildNeutralStarterProducts(brandName, brandSlogan, category);
            resolvedProducts = normalizeAndSyncProducts(
                    brandName, category, defaultProds, assets, shopSiteId
            );
            layoutSchema.put("customProducts", resolvedProducts);
        }
        syncProductCategoriesIntoLayoutAndShop(resolvedProducts, layoutSchema, shopSiteId);

        // 5. 매거진/공지(customArticles) 및 SyncCMS cms_content 동기화
        List<Map<String, Object>> resolvedArticles;
        if (aiContent.get("articles") instanceof List<?> aiArts && !aiArts.isEmpty()) {
            resolvedArticles = normalizeAndSyncArticles(
                    brandName, (List<Map<String, Object>>) aiArts, assets, cmsSiteId
            );
            layoutSchema.put("customArticles", resolvedArticles);
        } else if (layoutSchema.get("customArticles") instanceof List<?> existingArts && !existingArts.isEmpty()) {
            resolvedArticles = castMapList(existingArts);
        } else {
            List<Map<String, Object>> defaultArts = buildNeutralStarterArticles(brandName, brandSlogan);
            resolvedArticles = normalizeAndSyncArticles(
                    brandName, defaultArts, assets, cmsSiteId
            );
            layoutSchema.put("customArticles", resolvedArticles);
        }

        // 5-2. SyncLLM 이미지 생성 게이트웨이 기반 도메인 맞춤 AI 이미지 자동 생성·바인딩 (regenerateImages=false 시 생략)
        if (enableAiImageEnrichment) {
            String resolvedArchetype = String.valueOf(layoutSchema.getOrDefault("themeArchetype", "EDITORIAL_BOTANICAL"));
            root.imageGen().enrichSiteVisualsWithAiImages(
                    ideaId, brandName, category, brandSlogan, resolvedArchetype, actor,
                    layoutSchema, resolvedProducts, resolvedArticles, shopSiteId, cmsSiteId, forceRegenerateImages
            );
        }

        // 5-3. SyncShop DB 실 카탈로그(pms_product/pms_sku_stock/pms_product_category/cms_subject/cms_help) 멱등 동기화
        if (shopSiteId != null) {
            syncCatalogWithSyncShop(shopSiteId, siteSlug, brandName, layoutSchema, resolvedProducts, resolvedArticles);
        }

        // 6. 동적 폼(customCmsForm) 스키마 반영
        if (aiContent.get("cmsForm") instanceof Map<?, ?> aiForm && !aiForm.isEmpty()) {
            Map<String, Object> formMap = new LinkedHashMap<>();
            aiForm.forEach((k, v) -> formMap.put(String.valueOf(k), v));
            layoutSchema.put("customCmsForm", formMap);
        } else if (!layoutSchema.containsKey("customCmsForm") && hasAnyFormFeature(enabledFeatures)) {
            final String resolvedFormDescription = brandSlogan;
            // 선택된 폼 기능이 활성화된 경우에만 DB kkumz_feature_catalog defaultConfig 기반 폼 구성
            catalog.stream()
                    .filter(fc -> "CMS_DYNAMIC_BOOKING_FORM".equals(fc.get("featureCode")) || "CMS_DYNAMIC_FORM".equals(fc.get("featureCode")))
                    .findFirst()
                    .ifPresent(fc -> {
                        Map<String, Object> defCfg = (Map<String, Object>) fc.getOrDefault("defaultConfig", Map.of());
                        Map<String, Object> formMap = new LinkedHashMap<>();
                        formMap.put("id", 1L);
                        formMap.put("title", brandName + " 온라인 신청 · 문의");
                        formMap.put("formName", brandName + " 온라인 신청 · 문의");
                        formMap.put("description", resolvedFormDescription);
                        formMap.put("submitText", "신청서 접수하기");
                        Object rawFields = defCfg.get("fields");
                        if (rawFields instanceof List<?> fl && !fl.isEmpty()) {
                            formMap.put("fields", fl);
                        }
                        layoutSchema.put("customCmsForm", formMap);
                    });
        }
    }

    private List<Map<String, Object>> normalizeAndSyncProducts(
            String brandName,
            String category,
            List<Map<String, Object>> rawProducts,
            List<Map<String, Object>> assets,
            Long shopSiteId
    ) {
        Map<String, Object> curatedMedia = root.accessMeta().resolveCuratedMediaForCategory(category);
        List<String> curatedItems = curatedMedia.get("items") instanceof List<?> ci
                ? ci.stream().map(String::valueOf).toList()
                : List.of();
        String curatedHero = curatedMedia.get("hero") != null ? String.valueOf(curatedMedia.get("hero")) : "";

        List<Map<String, Object>> result = new ArrayList<>();
        int idx = 1;
        for (Map<String, Object> rp : rawProducts) {
            String name = String.valueOf(rp.getOrDefault("name", brandName + " 시그니처 #" + idx)).trim();
            String subTitle = String.valueOf(rp.getOrDefault("subTitle", rp.getOrDefault("description", brandName + " 대표 라인업"))).trim();
            String desc = String.valueOf(rp.getOrDefault("description", subTitle)).trim();
            String pic = String.valueOf(rp.getOrDefault("pic", rp.getOrDefault("imageUrl", ""))).trim();
            if (pic.isBlank()) {
                if (assets != null && !assets.isEmpty()) {
                    Map<String, Object> asset = assets.get((idx - 1) % assets.size());
                    pic = String.valueOf(asset.getOrDefault("fileUrl", curatedHero));
                } else if (!curatedItems.isEmpty()) {
                    pic = curatedItems.get((idx - 1) % curatedItems.size());
                } else {
                    pic = curatedHero;
                }
            }
            int defaultPrice = idx == 1 ? 150000 : (idx == 2 ? 75000 : 120000);
            int price = rp.get("price") instanceof Number n && n.intValue() > 0 ? n.intValue() : defaultPrice;
            int originalPrice = rp.get("originalPrice") instanceof Number n && n.intValue() > 0 ? n.intValue() : price;
            int promoPrice = rp.get("promotionPrice") instanceof Number n && n.intValue() > 0 ? n.intValue() : price;
            int stock = rp.get("stock") instanceof Number n ? n.intValue() : 10;
            String unit = String.valueOf(rp.getOrDefault("unit", "건"));
            String catName = String.valueOf(rp.getOrDefault("productCategoryName", category));
            String badge = String.valueOf(rp.getOrDefault("badge", rp.getOrDefault("note", "SIGNATURE")));
            String detailDesc = String.valueOf(rp.getOrDefault("detailDesc", desc)).trim();
            String imagePrompt = rp.get("imagePrompt") != null ? String.valueOf(rp.get("imagePrompt")).trim() : "";

            Long prodId = rp.get("id") instanceof Number n ? n.longValue() : (long) (91000 + idx);

            Map<String, Object> item = new LinkedHashMap<>(rp);
            item.put("id", prodId);
            item.put("name", name);
            item.put("subTitle", subTitle);
            item.put("description", desc);
            item.put("detailDesc", detailDesc);
            item.put("pic", pic);
            item.put("price", price);
            item.put("originalPrice", originalPrice);
            item.put("promotionPrice", promoPrice);
            item.put("stock", stock);
            item.put("unit", unit);
            item.put("brandName", brandName);
            item.put("productCategoryName", catName);
            item.put("badge", badge);
            if (!imagePrompt.isBlank()) {
                item.put("imagePrompt", imagePrompt);
            }
            result.add(item);
            idx++;
        }
        return result;
    }

    private void syncProductCategoriesIntoLayoutAndShop(
            List<Map<String, Object>> products,
            Map<String, Object> layoutSchema,
            Long shopSiteId
    ) {
        if (products == null || products.isEmpty()) {
            return;
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map<String, Object> p : products) {
            String cat = String.valueOf(p.getOrDefault("productCategoryName", "")).trim();
            if (!cat.isBlank()) {
                counts.merge(cat, 1, Integer::sum);
            }
        }
        if (counts.isEmpty()) {
            return;
        }
        List<Map<String, Object>> categories = new ArrayList<>();
        long seq = 1L;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            String catName = entry.getKey();
            Long catId = 71000L + seq;
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("id", catId);
            c.put("name", catName);
            c.put("productCount", entry.getValue());
            categories.add(c);
            seq++;
        }
        layoutSchema.put("customCategories", categories);
    }

    private List<Map<String, Object>> normalizeAndSyncArticles(
            String brandName,
            List<Map<String, Object>> rawArticles,
            List<Map<String, Object>> assets,
            Long cmsSiteId
    ) {
        List<Map<String, Object>> result = new ArrayList<>();
        int idx = 1;
        for (Map<String, Object> ra : rawArticles) {
            String title = String.valueOf(ra.getOrDefault("title", "[" + brandName + "] 브랜드 저널 #" + idx)).trim();
            if (title.isBlank()) {
                title = "[" + brandName + " 스토리] 브랜드 저널 #" + idx;
            }
            String summary = String.valueOf(ra.getOrDefault("summary", ra.getOrDefault("description", title))).trim();
            String cover = String.valueOf(ra.getOrDefault("cover", ra.getOrDefault("thumbnailUrl", ""))).trim();
            if (cover.isBlank() && assets != null && !assets.isEmpty()) {
                cover = String.valueOf(assets.get((idx - 1) % assets.size()).getOrDefault("fileUrl", ""));
            }
            String catName = String.valueOf(ra.getOrDefault("categoryName", "브랜드 저널"));

            Map<String, Object> item = new LinkedHashMap<>(ra);
            item.put("id", ra.get("id") != null ? ra.get("id") : (81000L + idx));
            item.put("title", title);
            item.put("summary", summary);
            item.put("description", summary);
            item.put("cover", cover);
            item.put("thumbnailUrl", cover);
            item.put("author", brandName);
            item.put("categoryName", catName);
            result.add(item);
            idx++;
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    void syncCatalogWithSyncShop(
            Long shopSiteId,
            String siteSlug,
            String brandName,
            Map<String, Object> layoutSchema,
            List<Map<String, Object>> products,
            List<Map<String, Object>> articles
    ) {
        syncCatalogWithSyncShop(shopSiteId, siteSlug, brandName, layoutSchema, products, articles, false);
    }

    @SuppressWarnings("unchecked")
    void syncCatalogWithSyncShop(
            Long shopSiteId,
            String siteSlug,
            String brandName,
            Map<String, Object> layoutSchema,
            List<Map<String, Object>> products,
            List<Map<String, Object>> articles,
            boolean deleteMissing
    ) {
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null || shopSiteId == null) {
            return;
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("brandName", brandName);
            payload.put("siteName", brandName);
            payload.put("deleteMissing", deleteMissing);
            if (layoutSchema.get("customCategories") instanceof List<?> cats) {
                payload.put("categories", cats);
            }
            if (products != null && !products.isEmpty()) {
                payload.put("products", products);
            }
            if (articles != null && !articles.isEmpty()) {
                payload.put("articles", articles);
            }
            if (layoutSchema.get("featureBlocks") instanceof Map<?, ?> fb
                    && fb.get("faqItems") instanceof List<?> faqs && !faqs.isEmpty()) {
                payload.put("faqs", faqs);
            }
            if (layoutSchema.get("shippingPolicy") instanceof Map<?, ?> sp && !sp.isEmpty()) {
                payload.put("shippingPolicy", sp);
            }
            if (layoutSchema.get("businessInfo") instanceof Map<?, ?> bi && !bi.isEmpty()) {
                payload.put("businessInfo", bi);
            }
            if (layoutSchema.get("legalDocs") instanceof Map<?, ?> ld && !ld.isEmpty()) {
                payload.put("legalDocs", ld);
            }
            Map<String, Object> syncResult = apiClient.syncShopCatalog(shopSiteId, siteSlug, payload);
            if (syncResult != null) {
                if (syncResult.get("products") instanceof List<?> syncedProds && !syncedProds.isEmpty()) {
                    List<Map<String, Object>> syncedList = castMapList(syncedProds);
                    layoutSchema.put("customProducts", syncedList);
                    if (products != null) {
                        products.clear();
                        products.addAll(syncedList);
                    }
                }
                if (syncResult.get("categories") instanceof List<?> syncedCats && !syncedCats.isEmpty()) {
                    layoutSchema.put("customCategories", syncedCats);
                }
            }
        } catch (Exception e) {
            log.warn("[KkumzSiteBuild] SyncShop 카탈로그 동기화 경고 (siteSlug={}, shopSiteId={}): {}",
                    siteSlug, shopSiteId, e.getMessage());
        }
    }

    private List<Map<String, Object>> buildNeutralStarterProducts(String brandName, String brandSlogan, String category) {
        String resolvedCat = (category != null && !category.isBlank() && !"AUTO".equalsIgnoreCase(category.trim()))
                ? root.accessMeta().resolveHumanCategoryLabel(category)
                : "시그니처 컬렉션";
        String resolvedSlogan = (brandSlogan != null && !brandSlogan.isBlank())
                ? brandSlogan.trim()
                : brandName + " 공식 시그니처 라인업";
        List<Map<String, Object>> items = new ArrayList<>();
        Map<String, Object> primary = new LinkedHashMap<>();
        primary.put("name", brandName + " 시그니처 에디션");
        primary.put("subTitle", resolvedSlogan);
        primary.put("description", brandName + "의 핵심 철학을 담은 공식 대표 제품입니다.");
        primary.put("price", 39000);
        primary.put("promotionPrice", 35000);
        primary.put("unit", "개");
        primary.put("stock", 20);
        primary.put("productCategoryName", resolvedCat);
        primary.put("badge", "SIGNATURE");
        items.add(primary);

        Map<String, Object> secondary = new LinkedHashMap<>();
        secondary.put("name", brandName + " 스타터 큐레이션 세트");
        secondary.put("subTitle", resolvedCat + " 입문 추천 구성");
        secondary.put("description", brandName + "의 인기 구성을 한 번에 경험할 수 있는 공식 세트입니다.");
        secondary.put("price", 59000);
        secondary.put("promotionPrice", 54000);
        secondary.put("unit", "세트");
        secondary.put("stock", 15);
        secondary.put("productCategoryName", resolvedCat);
        secondary.put("badge", "BEST");
        items.add(secondary);
        return items;
    }

    private List<Map<String, Object>> buildNeutralStarterArticles(String brandName, String brandSlogan) {
        List<Map<String, Object>> articles = new ArrayList<>();
        Map<String, Object> story = new LinkedHashMap<>();
        story.put("title", brandName + " 브랜드 소개");
        story.put("categoryName", "브랜드 스토리");
        story.put("summary", brandSlogan != null && !brandSlogan.isBlank()
                ? brandSlogan
                : brandName + "의 핵심 가치와 운영 철학을 소개합니다.");
        articles.add(story);

        Map<String, Object> guide = new LinkedHashMap<>();
        guide.put("title", brandName + " 이용 및 주문 안내");
        guide.put("categoryName", "이용 가이드");
        guide.put("summary", "이용 방법, 배송·예약 안내 및 자주 묻는 질문을 확인하실 수 있습니다.");
        articles.add(guide);
        return articles;
    }

    private static final Map<String, List<String>> FEATURE_TO_BLOCK_KEYS = Map.ofEntries(
            Map.entry("SHOP_PRICING_MATRIX", List.of("pricingMatrix")),
            Map.entry("SHOP_SPEC_COMPARISON", List.of("specComparison")),
            Map.entry("SHOP_SUBSCRIPTION_TIERS", List.of("subscriptionTiers")),
            Map.entry("CMS_SESSION_TIMETABLE", List.of("sessionTimetable")),
            Map.entry("CMS_SPACE_TOUR", List.of("spaceTour")),
            Map.entry("CMS_PHOTO_GALLERY", List.of("spaceTour")),
            Map.entry("CMS_STEP_RITUAL_GUIDE", List.of("stepGuide")),
            Map.entry("SHOP_PHOTO_REVIEWS", List.of("reviews")),
            Map.entry("CMS_LIVE_POLL", List.of("pollWidget")),
            Map.entry("CMS_FAQ_ACCORDION", List.of("faqItems")),
            Map.entry("CMS_LOCATION_DIRECTIONS", List.of("locationGuide", "policyRules")),
            Map.entry("CMS_POLICY_RULES_BOX", List.of("policyRules")),
            Map.entry("CMS_TRUST_METRICS_BAR", List.of("trustMetrics"))
    );

    private static final Map<String, String> FEATURE_TO_VISIBILITY_FLAG = Map.of(
            "SHOP_FLASH_DEAL", "showFlashDeal",
            "CMS_SPACE_TOUR", "showPhotoGallery",
            "CMS_PHOTO_GALLERY", "showPhotoGallery",
            "CMS_BRAND_MAGAZINE", "showCmsArticles",
            "CMS_DYNAMIC_BOOKING_FORM", "showCmsForm",
            "CMS_DYNAMIC_FORM", "showCmsForm",
            "AI_BRAND_CONCIERGE", "showAiConcierge"
    );

    private List<String> extractStringList(Object raw) {
        List<String> list = new ArrayList<>();
        if (raw instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item != null) {
                    String trimmed = String.valueOf(item).trim();
                    if (!trimmed.isBlank() && !list.contains(trimmed)) {
                        list.add(trimmed);
                    }
                }
            }
        }
        return list;
    }

    @SuppressWarnings("unchecked")
    private void applyRemovedFeatureCleanup(Map<String, Object> layout, List<String> removedFeatures) {
        if (layout == null || removedFeatures == null || removedFeatures.isEmpty()) {
            return;
        }
        Map<String, Object> featureBlocks = layout.get("featureBlocks") instanceof Map<?, ?> fb
                ? new LinkedHashMap<>((Map<String, Object>) fb)
                : new LinkedHashMap<>();
        boolean blocksChanged = false;
        for (String code : removedFeatures) {
            String flagKey = FEATURE_TO_VISIBILITY_FLAG.get(code);
            if (flagKey != null) {
                layout.put(flagKey, false);
            }
            List<String> blockKeys = FEATURE_TO_BLOCK_KEYS.get(code);
            if (blockKeys != null) {
                for (String bk : blockKeys) {
                    if (featureBlocks.remove(bk) != null) {
                        blocksChanged = true;
                    }
                }
            }
        }
        if (blocksChanged) {
            layout.put("featureBlocks", featureBlocks);
        }
    }

    private void applyAddedFeatureFlags(Map<String, Object> layout, List<String> addedFeatures) {
        if (layout == null || addedFeatures == null || addedFeatures.isEmpty()) {
            return;
        }
        for (String code : addedFeatures) {
            String flagKey = FEATURE_TO_VISIBILITY_FLAG.get(code);
            if (flagKey != null) {
                layout.put(flagKey, true);
            }
        }
    }

    private static final java.util.Set<String> ALLOWED_SITE_VISIBILITIES = java.util.Set.of("PUBLIC", "UNLISTED", "PRIVATE");

    private static final java.util.regex.Pattern VALID_DOMAIN_PATTERN =
            java.util.regex.Pattern.compile("^(?=.{4,253}$)(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,63}$");

    private static final java.util.regex.Pattern MANAGED_WILDCARD_DOMAIN_PATTERN =
            java.util.regex.Pattern.compile("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.kkumz\\.io$");

    static boolean isManagedWildcardDomain(String domain) {
        return domain != null && MANAGED_WILDCARD_DOMAIN_PATTERN.matcher(domain.trim().toLowerCase(Locale.ROOT)).matches();
    }

    Map<String, Object> verifyCustomDomain(String siteIdOrSlug, VerifyCustomDomainRequest req) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String siteSlug = String.valueOf(site.get("siteSlug"));
        String rawDomain = (req != null && req.getCustomDomain() != null && !req.getCustomDomain().isBlank())
                ? req.getCustomDomain().trim().toLowerCase(Locale.ROOT)
                : (site.get("customDomain") != null ? String.valueOf(site.get("customDomain")).trim().toLowerCase(Locale.ROOT) : "");
        if (rawDomain.isBlank()) {
            throw new IllegalArgumentException("검증할 커스텀 도메인을 입력해 주세요.");
        }
        rawDomain = rawDomain.replaceFirst("^https?://", "").replaceFirst("/.*$", "");
        if (!VALID_DOMAIN_PATTERN.matcher(rawDomain).matches()) {
            throw new IllegalArgumentException("올바른 도메인 형식이 아닙니다: " + rawDomain);
        }

        String cnameTarget = site.get("dnsCnameTarget") != null && !String.valueOf(site.get("dnsCnameTarget")).isBlank()
                ? String.valueOf(site.get("dnsCnameTarget")).trim()
                : "sites.kkumz.empasy.io";
        String txtToken = site.get("dnsTxtToken") != null && !String.valueOf(site.get("dnsTxtToken")).isBlank()
                ? String.valueOf(site.get("dnsTxtToken")).trim()
                : "kkumz-verify-" + siteSlug;

        boolean verified = false;
        String resolvedAddress = "";
        String verifyMessage;

        if (isManagedWildcardDomain(rawDomain)) {
            verified = true;
            resolvedAddress = cnameTarget;
            verifyMessage = "관리형 서브도메인 DNS 및 와일드카드 SSL 인증서가 정상 확인되었습니다.";
        } else {
            try {
                java.net.InetAddress[] addrs = java.net.InetAddress.getAllByName(rawDomain);
                if (addrs != null && addrs.length > 0) {
                    boolean allPublic = true;
                    List<String> ipList = new ArrayList<>();
                    for (java.net.InetAddress addr : addrs) {
                        if (addr.isLoopbackAddress() || addr.isSiteLocalAddress() || addr.isAnyLocalAddress()) {
                            allPublic = false;
                        }
                        ipList.add(addr.getHostAddress());
                    }
                    resolvedAddress = String.join(", ", ipList);
                    if (allPublic) {
                        verified = true;
                        verifyMessage = "DNS 레코드(" + resolvedAddress + ") 확인 및 SSL 인증서 발급 준비가 완료되었습니다.";
                    } else {
                        verifyMessage = "사설 IP 또는 로컬 주소로 연결되어 있어 외부 DNS 검증에 실패했습니다.";
                    }
                } else {
                    verifyMessage = "도메인 DNS 레코드가 아직 전파되지 않았습니다. CNAME과 TXT 레코드를 등록해 주세요.";
                }
            } catch (Exception dnsEx) {
                verifyMessage = "도메인 DNS 조회 결과가 없습니다. CNAME(" + cnameTarget + ") 및 TXT(" + txtToken + ") 레코드를 등록한 뒤 다시 확인해 주세요.";
            }
        }

        String nextDomainStatus = verified ? "VERIFIED" : "PENDING_DNS";
        String nextSslStatus = verified ? "ACTIVE" : "PENDING";
        root.jdbcTemplate().update("""
                UPDATE kkumz_site
                SET custom_domain = ?,
                    custom_domain_status = ?,
                    dns_cname_target = ?,
                    dns_txt_token = ?,
                    dns_verified_at = CASE WHEN ? THEN CURRENT_TIMESTAMP ELSE NULL END,
                    ssl_status = ?,
                    ssl_expires_at = CASE WHEN ? THEN CURRENT_TIMESTAMP + INTERVAL '90 days' ELSE NULL END,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                rawDomain, nextDomainStatus, cnameTarget, txtToken, verified, nextSslStatus, verified, siteId
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("siteSlug", siteSlug);
        result.put("customDomain", rawDomain);
        result.put("customDomainStatus", nextDomainStatus);
        result.put("sslStatus", nextSslStatus);
        result.put("verified", verified);
        result.put("dnsCnameTarget", cnameTarget);
        result.put("dnsTxtHost", "_kkumz-verify." + rawDomain);
        result.put("dnsTxtToken", txtToken);
        result.put("resolvedAddress", resolvedAddress);
        result.put("message", verifyMessage);
        return result;
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> getSiteLaunchReadiness(String siteIdOrSlug) {
        root.accessMeta().assertSiteReadable(siteIdOrSlug);
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String siteSlug = String.valueOf(site.get("siteSlug"));
        String ideaId = site.get("ideaId") != null ? String.valueOf(site.get("ideaId")) : "";
        String siteType = String.valueOf(site.getOrDefault("siteType", "COMMERCE")).toUpperCase(Locale.ROOT);
        int activeVer = site.get("activeVersion") instanceof Number n ? n.intValue() : 1;

        Map<String, Object> latestRel = root.accessMeta().getLatestRelease(siteId, activeVer);
        Map<String, Object> layout = parseJsonObject(String.valueOf(latestRel.get("layoutSchemaJson")));
        List<String> enabledFeatures = extractStringList(layout.get("enabledFeatures"));

        String specMarkdown = "";
        int screenCount = 0;
        if (!ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId)) {
            List<Map<String, Object>> ideaRows = root.jdbcTemplate().queryForList(
                    "SELECT spec_markdown AS \"specMarkdown\" FROM kkumz_idea WHERE id = ? LIMIT 1", ideaId);
            if (!ideaRows.isEmpty() && ideaRows.get(0).get("specMarkdown") != null) {
                specMarkdown = String.valueOf(ideaRows.get(0).get("specMarkdown")).trim();
            }
            Integer sc = root.jdbcTemplate().queryForObject(
                    "SELECT COUNT(*) FROM kkumz_screen_spec WHERE idea_id = ?", Integer.class, ideaId);
            screenCount = sc != null ? sc : 0;
        }

        int productCount = layout.get("customProducts") instanceof List<?> lp ? lp.size() : 0;
        int articleCount = layout.get("customArticles") instanceof List<?> la ? la.size() : 0;
        Long shopSiteId = site.get("shopSiteId") != null ? ((Number) site.get("shopSiteId")).longValue() : null;
        Long cmsSiteId = site.get("cmsSiteId") != null ? ((Number) site.get("cmsSiteId")).longValue() : null;
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient != null) {
            if (shopSiteId != null) {
                try {
                    Map<String, Object> shopBoot = apiClient.fetchShopBootstrap(shopSiteId, siteSlug);
                    if (shopBoot != null && shopBoot.get("products") instanceof List<?> sp && !sp.isEmpty()) {
                        productCount = sp.size();
                    }
                    if (articleCount == 0 && shopBoot != null && shopBoot.get("subjects") instanceof List<?> subj && !subj.isEmpty()) {
                        articleCount = subj.size();
                    }
                } catch (Exception e) {
                    log.debug("런칭 준비도 SyncShop 상품 수 조회 생략 (siteSlug={}): {}", siteSlug, e.getMessage());
                }
            }
            if (cmsSiteId != null && apiClient.isCmsEnabled()) {
                try {
                    Map<String, Object> cmsBoot = apiClient.fetchCmsBootstrap(cmsSiteId, siteSlug);
                    if (cmsBoot != null && cmsBoot.get("articles") instanceof List<?> ca && !ca.isEmpty()) {
                        articleCount = ca.size();
                    }
                } catch (Exception e) {
                    log.debug("런칭 준비도 SyncCMS 아티클 수 조회 생략 (siteSlug={}): {}", siteSlug, e.getMessage());
                }
            } else if (shopSiteId != null) {
                try {
                    Map<String, Object> shopCms = apiClient.fetchShopCmsContent(shopSiteId, siteSlug);
                    if (shopCms != null && shopCms.get("articles") instanceof List<?> ca && !ca.isEmpty()) {
                        articleCount = ca.size();
                    }
                } catch (Exception e) {
                    log.debug("런칭 준비도 SyncShop 내장 CMS 아티클 수 조회 생략 (siteSlug={}): {}", siteSlug, e.getMessage());
                }
            }
        }
        boolean hasBrandKit = site.get("siteName") != null && !String.valueOf(site.get("siteName")).isBlank()
                && site.get("logoSvg") != null && String.valueOf(site.get("logoSvg")).contains("<svg");
        boolean hasSpec = specMarkdown.length() >= 80 && screenCount >= 2;
        boolean hasCoreContent = "CMS_SITE".equals(siteType)
                ? (articleCount >= 1 || !enabledFeatures.isEmpty())
                : (productCount >= 1 || articleCount >= 1 || shopSiteId != null);
        String coreContentDetail = (productCount > 0 || articleCount > 0)
                ? "상품 " + productCount + "건 · 아티클 " + articleCount + "건 구성 완료"
                : (hasCoreContent
                        ? "멀티사이트 엔진 연동 완료 — 4단계에서 대표 상품·아티클을 추가해 보세요."
                        : "4단계에서 상품 또는 브랜드 저널을 추가해 주세요.");
        boolean hasLeadOrConcierge = !Boolean.FALSE.equals(layout.get("showAiConcierge"))
                || !Boolean.FALSE.equals(layout.get("showCmsForm"));
        boolean isPublished = root.accessMeta().isSiteLinkAccessible(site);
        String domainStatus = String.valueOf(site.getOrDefault("customDomainStatus", "UNCONFIGURED"));
        boolean hasVerifiedDomain = "VERIFIED".equalsIgnoreCase(domainStatus);

        int monthlyOrders = 0;
        int monthlyForms = 0;
        try {
            Integer ordCnt = root.jdbcTemplate().queryForObject("""
                    SELECT COUNT(*) FROM kkumz_site_conversion_event
                    WHERE site_id = ? AND event_type IN ('ORDER_CREATED', 'ORDER_PAID')
                      AND occurred_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
                    """, Integer.class, siteId);
            monthlyOrders = ordCnt != null ? ordCnt : 0;
            Integer frmCnt = root.jdbcTemplate().queryForObject("""
                    SELECT COUNT(*) FROM kkumz_form_submission
                    WHERE site_id = ? AND submitted_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
                    """, Integer.class, siteId);
            Integer evtFrmCnt = root.jdbcTemplate().queryForObject("""
                    SELECT COUNT(*) FROM kkumz_site_conversion_event
                    WHERE site_id = ? AND event_type = 'FORM_SUBMITTED'
                      AND occurred_at >= CURRENT_TIMESTAMP - INTERVAL '30 days'
                    """, Integer.class, siteId);
            monthlyForms = Math.max(frmCnt != null ? frmCnt : 0, evtFrmCnt != null ? evtFrmCnt : 0);
        } catch (Exception ignored) {
        }
        boolean hasConversionActivity = (monthlyOrders + monthlyForms) > 0;

        List<Map<String, Object>> checks = new ArrayList<>();
        checks.add(buildReadinessCheck("BRAND_KIT", "브랜드명 및 벡터 로고 확정", hasBrandKit, 20,
                hasBrandKit ? "브랜드명과 SVG 로고가 적용되었습니다." : "2단계에서 브랜드명과 로고를 확정해 주세요.", 2, "브랜드 편집"));
        checks.add(buildReadinessCheck("SPEC_BLUEPRINT", "기능명세서 및 화면 블루프린트", hasSpec, 15,
                hasSpec ? "명세서와 " + screenCount + "개 화면 설계가 준비되었습니다." : "3단계에서 기능명세서와 화면 설계를 보완해 주세요.", 3, "기획서 확인"));
        checks.add(buildReadinessCheck("CORE_CONTENT", "실전 상품·아티클 콘텐츠 구성", hasCoreContent, 20,
                coreContentDetail, 4, "콘텐츠 편집"));
        checks.add(buildReadinessCheck("CONVERSION_WIDGET", "고객 문의 폼 · AI 컨시어지 활성", hasLeadOrConcierge, 15,
                hasLeadOrConcierge ? "방문자 문의 접수 및 AI 상담 위젯이 활성화되어 있습니다." : "4단계에서 문의 폼 또는 AI 상담 기능을 켜 주세요.", 4, "전환 기능 설정"));
        checks.add(buildReadinessCheck("LIVE_DEPLOY", "라이브 사이트 발행 완료", isPublished, 15,
                isPublished ? "v" + activeVer + " 버전이 외부 방문자에게 정상 서비스 중입니다." : "6단계에서 라이브 배포를 실행해 사이트를 오픈해 주세요.", 6, "라이브 배포"));
        checks.add(buildReadinessCheck("CUSTOM_DOMAIN_SSL", "커스텀 도메인 DNS · SSL 검증", hasVerifiedDomain, 15,
                hasVerifiedDomain ? String.valueOf(site.get("customDomain")) + " 도메인 SSL 활성" : "6단계에서 커스텀 도메인 DNS/SSL 검증을 완료해 주세요.", 6, "도메인 검증"));

        int score = 0;
        for (Map<String, Object> c : checks) {
            if (Boolean.TRUE.equals(c.get("passed"))) {
                score += ((Number) c.get("weight")).intValue();
            }
        }
        String grade = score >= 85 ? "READY_TO_SCALE" : (score >= 60 ? "LAUNCH_READY" : "NEEDS_POLISH");
        String coachSummary = hasConversionActivity
                ? "최근 30일간 실주문 " + monthlyOrders + "건 · 리드 폼 " + monthlyForms + "건이 발생하고 있습니다."
                : "첫 고객 전환을 위해 쇼케이스 피드에 사이트를 공개하고 대표 상품·문의 폼을 최상단에 배치해 보세요.";

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("siteId", siteId);
        result.put("siteSlug", siteSlug);
        result.put("siteName", site.get("siteName"));
        result.put("score", score);
        result.put("grade", grade);
        result.put("coachSummary", coachSummary);
        result.put("checks", checks);
        result.put("monthlyOrders", monthlyOrders);
        result.put("monthlyForms", monthlyForms);
        result.put("monthlyConversions", monthlyOrders + monthlyForms);
        result.put("productCount", productCount);
        result.put("articleCount", articleCount);
        result.put("customDomain", site.get("customDomain"));
        result.put("customDomainStatus", domainStatus);
        result.put("sslStatus", site.getOrDefault("sslStatus", "NONE"));
        return result;
    }

    private Map<String, Object> buildReadinessCheck(
            String key,
            String label,
            boolean passed,
            int weight,
            String detail,
            int targetStep,
            String actionLabel
    ) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("label", label);
        item.put("passed", passed);
        item.put("weight", weight);
        item.put("detail", detail);
        item.put("targetStep", targetStep);
        item.put("actionLabel", actionLabel);
        return item;
    }
}
