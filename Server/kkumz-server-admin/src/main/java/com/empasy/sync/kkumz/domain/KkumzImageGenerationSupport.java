package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.security.CanonicalPathValidator;
import com.empasy.sync.kkumz.domain.KkumzAiGatewayService.GeneratedImageResult;
import com.empasy.sync.kkumz.domain.KkumzDTO.GenerateSiteImageRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.empasy.sync.kkumz.domain.KkumzJsonAndTextUtils.*;

/**
 * Kkumz 멀티사이트 도메인 맞춤 AI 이미지 생성·저장·바인딩 전담 협력 컴포넌트입니다.
 *
 * <p>SyncLLM 게이트웨이({@code /v1/images/generations})를 통해 브랜드·업종·상품에 1:1 부합하는
 * 히어로 배너, 상품 대표 이미지, 매거진 커버를 생성하고 로컬 스토리지 및 {@code kkumz_idea_asset} 테이블에
 * 영속화한 뒤 SyncShop({@code pms_product}, {@code sms_home_advertise})과 SyncCMS({@code cms_content}, {@code cms_banner})에 자동 반영합니다.</p>
 */
@Slf4j
@RequiredArgsConstructor
class KkumzImageGenerationSupport {

    private static final int MAX_AI_PRODUCT_IMAGES = 4;
    private static final int MAX_AI_ARTICLE_IMAGES = 2;
    private static final long BATCH_WAIT_SECONDS = 90L;

    private static final ExecutorService IMAGE_GEN_EXECUTOR = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "kkumz-ai-image-gen");
        t.setDaemon(true);
        return t;
    });

    private final KkumzService root;

    Map<String, Object> generateAndStoreAssetImage(
            String ideaId,
            String assetType,
            String caption,
            String visualPrompt,
            String size,
            String actor
    ) {
        GeneratedImageResult generated = root.ensureAiGateway().generateImage(visualPrompt, size, null);
        String ext = resolveExtensionFromMime(generated.getMimeType());
        String normalizedType = (assetType != null && !assetType.isBlank()) ? assetType.trim().toUpperCase(Locale.ROOT) : "GALLERY";
        String safeIdeaPrefix = (ideaId != null && !ideaId.isBlank()) ? ideaId.trim() : "site";
        String assetId = "ast-" + UUID.randomUUID().toString().substring(0, 8);
        String storedName = safeIdeaPrefix + "-" + assetId + "." + ext;
        String origName = "ai-" + normalizedType.toLowerCase(Locale.ROOT) + "-" + assetId.substring(4) + "." + ext;

        Path uploadRoot = root.assets().resolveUploadDir();
        try {
            Files.createDirectories(uploadRoot);
            Path targetPath = CanonicalPathValidator.resolveSafePath(uploadRoot, storedName);
            Files.write(targetPath, generated.getBytes());
        } catch (IOException e) {
            throw new IllegalStateException("AI 생성 이미지 파일 저장 실패: " + e.getMessage(), e);
        }

        String publicPrefix = root.storagePublicPrefix() != null ? root.storagePublicPrefix().replaceAll("/+$", "") : "/api/v1/kkumz/assets/files";
        String fileUrl = publicPrefix + "/" + storedName;
        String safeCaption = (caption != null && !caption.isBlank()) ? caption.trim() : origName;
        String safeActor = (actor != null && !actor.isBlank()) ? actor.trim() : "admin";

        if (ideaId != null && !ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId)) {
            try {
                Integer maxSort = root.jdbcTemplate().queryForObject(
                        "SELECT COALESCE(MAX(sort_no), 0) FROM kkumz_idea_asset WHERE idea_id = ?",
                        Integer.class, ideaId
                );
                int nextSort = (maxSort != null ? maxSort : 0) + 1;
                root.jdbcTemplate().update("""
                        INSERT INTO kkumz_idea_asset (
                            id, idea_id, asset_type, original_name, stored_name, file_url,
                            mime_type, file_size, caption, extracted_text, sort_no, uploaded_by, created_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, CURRENT_TIMESTAMP)
                        """,
                        assetId, ideaId, normalizedType, origName, storedName, fileUrl,
                        generated.getMimeType(), (long) generated.getBytes().length, safeCaption, nextSort, safeActor
                );
            } catch (Exception e) {
                log.debug("AI 이미지 자산 메타 DB 등록 생략: {}", e.getMessage());
            }
        }

        Map<String, Object> asset = new LinkedHashMap<>();
        asset.put("id", assetId);
        asset.put("assetType", normalizedType);
        asset.put("originalName", origName);
        asset.put("storedName", storedName);
        asset.put("fileUrl", fileUrl);
        asset.put("url", fileUrl);
        asset.put("mimeType", generated.getMimeType());
        asset.put("fileSize", (long) generated.getBytes().length);
        asset.put("caption", safeCaption);
        asset.put("model", generated.getModel());
        asset.put("isImage", true);
        return asset;
    }

    @SuppressWarnings("unchecked")
    void enrichSiteVisualsWithAiImages(
            String ideaId,
            String brandName,
            String category,
            String brandSlogan,
            String themeArchetype,
            String actor,
            Map<String, Object> layoutSchema,
            List<Map<String, Object>> products,
            List<Map<String, Object>> articles,
            Long shopSiteId,
            Long cmsSiteId,
            boolean forceRegenerate
    ) {
        if (!root.ensureAiGateway().isGatewayConfigured()) {
            log.debug("[KkumzImageGen] LLM 게이트웨이 미구성 상태이므로 자동 AI 이미지 생성을 건너뜁니다.");
            return;
        }

        List<CompletableFuture<Void>> tasks = new ArrayList<>();
        List<Map<String, Object>> generatedGallery = java.util.Collections.synchronizedList(new ArrayList<>());

        // 1. 히어로 메인 배너 이미지
        String currentHero = String.valueOf(layoutSchema.getOrDefault("heroBannerImage", "")).trim();
        boolean needsHero = forceRegenerate || currentHero.isBlank() || isMismatchedLegacyStudioPhoto(currentHero, category);
        if (needsHero) {
            String customHeroPrompt = String.valueOf(layoutSchema.getOrDefault("heroImagePrompt", "")).trim();
            String heroPrompt = buildHeroVisualPrompt(brandName, category, brandSlogan, themeArchetype, customHeroPrompt);
            tasks.add(CompletableFuture.runAsync(() -> {
                try {
                    Map<String, Object> asset = generateAndStoreAssetImage(
                            ideaId, "HERO", brandName + " 대표 비주얼", heroPrompt, "1344x768", actor
                    );
                    String heroUrl = String.valueOf(asset.get("fileUrl"));
                    layoutSchema.put("heroBannerImage", heroUrl);
                    layoutSchema.put("heroBannerCaption", Map.of(
                            "title", brandName,
                            "sub", brandSlogan != null ? brandSlogan : category
                    ));
                    syncShopHomeBanner(shopSiteId, brandName, heroUrl);
                    syncCmsHomeBanner(cmsSiteId, brandName, heroUrl);
                    generatedGallery.add(asset);
                } catch (Exception e) {
                    log.warn("[KkumzImageGen] 히어로 배너 AI 이미지 생성 생략 (brand={}): {}", brandName, e.getMessage());
                }
            }, IMAGE_GEN_EXECUTOR));
        }

        // 2. 대표 상품 이미지 (최대 4개)
        if (products != null && !products.isEmpty()) {
            int limit = Math.min(MAX_AI_PRODUCT_IMAGES, products.size());
            for (int i = 0; i < limit; i++) {
                Map<String, Object> prod = products.get(i);
                String curPic = String.valueOf(prod.getOrDefault("pic", "")).trim();
                boolean needsProdImg = forceRegenerate || curPic.isBlank() || isMismatchedLegacyStudioPhoto(curPic, category);
                if (!needsProdImg) {
                    continue;
                }
                String prodName = String.valueOf(prod.getOrDefault("name", brandName + " 시그니처"));
                String prodSub = String.valueOf(prod.getOrDefault("subTitle", ""));
                String itemPromptHint = String.valueOf(prod.getOrDefault("imagePrompt", "")).trim();
                String prodPrompt = buildProductVisualPrompt(brandName, category, prodName, prodSub, themeArchetype, itemPromptHint);
                tasks.add(CompletableFuture.runAsync(() -> {
                    try {
                        Map<String, Object> asset = generateAndStoreAssetImage(
                                ideaId, "PRODUCT", prodName, prodPrompt, "1024x768", actor
                        );
                        String imgUrl = String.valueOf(asset.get("fileUrl"));
                        prod.put("pic", imgUrl);
                        prod.put("imageUrl", imgUrl);
                        syncShopProductImage(shopSiteId, prod, imgUrl);
                        generatedGallery.add(asset);
                    } catch (Exception e) {
                        log.warn("[KkumzImageGen] 상품 AI 이미지 생성 생략 (item={}): {}", prodName, e.getMessage());
                    }
                }, IMAGE_GEN_EXECUTOR));
            }
        }

        // 3. 매거진 / 스토리 커버 이미지 (최대 2개)
        if (articles != null && !articles.isEmpty()) {
            int limit = Math.min(MAX_AI_ARTICLE_IMAGES, articles.size());
            for (int i = 0; i < limit; i++) {
                Map<String, Object> art = articles.get(i);
                String curCover = String.valueOf(art.getOrDefault("cover", "")).trim();
                boolean needsArtImg = forceRegenerate || curCover.isBlank() || isMismatchedLegacyStudioPhoto(curCover, category);
                if (!needsArtImg) {
                    continue;
                }
                String artTitle = String.valueOf(art.getOrDefault("title", brandName + " 스토리"));
                String artSummary = String.valueOf(art.getOrDefault("summary", ""));
                String artHint = String.valueOf(art.getOrDefault("imagePrompt", "")).trim();
                String artPrompt = buildArticleVisualPrompt(brandName, category, artTitle, artSummary, themeArchetype, artHint);
                tasks.add(CompletableFuture.runAsync(() -> {
                    try {
                        Map<String, Object> asset = generateAndStoreAssetImage(
                                ideaId, "ARTICLE", artTitle, artPrompt, "1344x768", actor
                        );
                        String imgUrl = String.valueOf(asset.get("fileUrl"));
                        art.put("cover", imgUrl);
                        art.put("thumbnailUrl", imgUrl);
                        syncCmsArticleCover(cmsSiteId, artTitle, imgUrl);
                    } catch (Exception e) {
                        log.warn("[KkumzImageGen] 매거진 커버 AI 이미지 생성 생략 (title={}): {}", artTitle, e.getMessage());
                    }
                }, IMAGE_GEN_EXECUTOR));
            }
        }

        if (tasks.isEmpty()) {
            return;
        }
        try {
            CompletableFuture.allOf(tasks.toArray(new CompletableFuture[0]))
                    .get(BATCH_WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            log.warn("[KkumzImageGen] AI 이미지 일괄 생성이 인터럽트되었습니다.");
        } catch (Exception e) {
            log.warn("[KkumzImageGen] 일부 AI 이미지 생성이 제한 시간 내 완료되지 않았습니다: {}", e.getMessage());
        }

        if (!generatedGallery.isEmpty()) {
            Object existingGalleryObj = layoutSchema.get("galleryImages");
            if (!(existingGalleryObj instanceof List<?> eg) || eg.isEmpty() || forceRegenerate) {
                layoutSchema.put("galleryImages", new ArrayList<>(generatedGallery));
            }
        }
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> generateSingleSiteImage(String siteIdOrSlug, GenerateSiteImageRequest req) {
        root.accessMeta().assertSiteEditable(siteIdOrSlug);
        if (req == null || req.getTargetType() == null || req.getTargetType().isBlank()) {
            throw new IllegalArgumentException("이미지 생성 대상(targetType: HERO, PRODUCT, ARTICLE)은 필수입니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteIdOrSlug);
        String siteId = String.valueOf(site.get("id"));
        String ideaId = site.get("ideaId") != null ? String.valueOf(site.get("ideaId")) : "";
        String siteSlug = String.valueOf(site.get("siteSlug"));
        String brandName = String.valueOf(site.getOrDefault("siteName", siteSlug));
        String brandSlogan = String.valueOf(site.getOrDefault("brandSlogan", ""));
        String category = String.valueOf(site.getOrDefault("category", ""));
        Long shopSiteId = site.get("shopSiteId") instanceof Number n ? n.longValue() : null;
        Long cmsSiteId = site.get("cmsSiteId") instanceof Number n ? n.longValue() : null;
        int currentVer = ((Number) site.get("activeVersion")).intValue();

        Map<String, Object> latestRel = root.accessMeta().getLatestRelease(siteId, currentVer);
        Map<String, Object> tokens = new LinkedHashMap<>(parseJsonObject(String.valueOf(latestRel.get("designTokensJson"))));
        Map<String, Object> layout = new LinkedHashMap<>(parseJsonObject(String.valueOf(latestRel.get("layoutSchemaJson"))));
        String themeArchetype = String.valueOf(layout.getOrDefault("themeArchetype", "EDITORIAL_BOTANICAL"));

        String targetType = req.getTargetType().trim().toUpperCase(Locale.ROOT);
        int targetIndex = req.getTargetIndex() != null && req.getTargetIndex() >= 0 ? req.getTargetIndex() : 0;
        String customPrompt = req.getPrompt() != null ? req.getPrompt().trim() : "";
        String actor = (req.getUsername() != null && !req.getUsername().isBlank())
                ? req.getUsername().trim()
                : String.valueOf(site.getOrDefault("ownerUsername", "admin"));

        String size = (req.getSize() != null && !req.getSize().isBlank())
                ? req.getSize().trim()
                : ("PRODUCT".equals(targetType) ? "1024x768" : "1344x768");

        String visualPrompt;
        String caption;
        Map<String, Object> targetProduct = null;
        Map<String, Object> targetArticle = null;

        if ("HERO".equals(targetType)) {
            caption = (req.getCaption() != null && !req.getCaption().isBlank()) ? req.getCaption().trim() : brandName + " 대표 배너";
            String hint = !customPrompt.isBlank() ? customPrompt : String.valueOf(layout.getOrDefault("heroImagePrompt", ""));
            visualPrompt = buildHeroVisualPrompt(brandName, category, brandSlogan, themeArchetype, hint);
        } else if ("PRODUCT".equals(targetType)) {
            List<Map<String, Object>> products = layout.get("customProducts") instanceof List<?> lp
                    ? castMapList(lp)
                    : new ArrayList<>();
            if (targetIndex < products.size()) {
                targetProduct = products.get(targetIndex);
            }
            String prodName = req.getItemName() != null && !req.getItemName().isBlank()
                    ? req.getItemName().trim()
                    : (targetProduct != null ? String.valueOf(targetProduct.getOrDefault("name", brandName)) : brandName);
            String prodSub = targetProduct != null ? String.valueOf(targetProduct.getOrDefault("subTitle", "")) : "";
            caption = (req.getCaption() != null && !req.getCaption().isBlank()) ? req.getCaption().trim() : prodName;
            String hint = !customPrompt.isBlank()
                    ? customPrompt
                    : (targetProduct != null ? String.valueOf(targetProduct.getOrDefault("imagePrompt", "")) : "");
            visualPrompt = buildProductVisualPrompt(brandName, category, prodName, prodSub, themeArchetype, hint);
            layout.put("customProducts", products);
        } else if ("ARTICLE".equals(targetType)) {
            List<Map<String, Object>> articles = layout.get("customArticles") instanceof List<?> la
                    ? castMapList(la)
                    : new ArrayList<>();
            if (targetIndex < articles.size()) {
                targetArticle = articles.get(targetIndex);
            }
            String artTitle = req.getItemName() != null && !req.getItemName().isBlank()
                    ? req.getItemName().trim()
                    : (targetArticle != null ? String.valueOf(targetArticle.getOrDefault("title", brandName + " 저널")) : brandName + " 저널");
            String artSummary = targetArticle != null ? String.valueOf(targetArticle.getOrDefault("summary", "")) : "";
            caption = (req.getCaption() != null && !req.getCaption().isBlank()) ? req.getCaption().trim() : artTitle;
            String hint = !customPrompt.isBlank()
                    ? customPrompt
                    : (targetArticle != null ? String.valueOf(targetArticle.getOrDefault("imagePrompt", "")) : "");
            visualPrompt = buildArticleVisualPrompt(brandName, category, artTitle, artSummary, themeArchetype, hint);
            layout.put("customArticles", articles);
        } else {
            throw new IllegalArgumentException("지원하지 않는 targetType입니다: " + targetType);
        }

        Map<String, Object> generatedAsset = generateAndStoreAssetImage(ideaId, targetType, caption, visualPrompt, size, actor);
        String fileUrl = String.valueOf(generatedAsset.get("fileUrl"));

        if ("HERO".equals(targetType)) {
            layout.put("heroBannerImage", fileUrl);
            layout.put("heroBannerCaption", Map.of("title", caption, "sub", brandSlogan));
            syncShopHomeBanner(shopSiteId, brandName, fileUrl);
            syncCmsHomeBanner(cmsSiteId, brandName, fileUrl);
        } else if ("PRODUCT".equals(targetType) && targetProduct != null) {
            targetProduct.put("pic", fileUrl);
            targetProduct.put("imageUrl", fileUrl);
            syncShopProductImage(shopSiteId, targetProduct, fileUrl);
        } else if ("ARTICLE".equals(targetType) && targetArticle != null) {
            targetArticle.put("cover", fileUrl);
            targetArticle.put("thumbnailUrl", fileUrl);
            syncCmsArticleCover(cmsSiteId, String.valueOf(targetArticle.getOrDefault("title", "")), fileUrl);
        }

        int nextVer = currentVer + 1;
        String releaseId = "rel-" + siteId + "-v" + nextVer;
        String nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String buildLog = "[" + nowTime + "] [AI Image] Generated " + targetType + " image (" + generatedAsset.get("model") + ") -> " + fileUrl;
        List<Map<String, Object>> screenSpecs = !ideaId.isBlank() ? root.ideaSpec().listIdeaScreensInternal(ideaId) : List.of();
        List<Map<String, Object>> webideFiles = buildWebIdeFilesFromScreens(brandName, tokens, layout, screenSpecs);
        String deployMode = String.valueOf(site.getOrDefault("deployMode", "DYNAMIC_SDUI"));

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_site_release (
                    id, site_id, version_no, release_note, deploy_mode, design_tokens_json,
                    layout_schema_json, webide_files_json, minio_bundle_path, build_status, build_log, created_by, created_at
                ) VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, 'SUCCESS', ?, ?, CURRENT_TIMESTAMP)
                """,
                releaseId, siteId, nextVer,
                "AI 이미지 생성 반영 (" + targetType + ", v" + nextVer + ")",
                deployMode, toJson(tokens), toJson(layout), toJson(webideFiles),
                "/s/" + siteSlug + "/releases/v" + nextVer, buildLog, actor
        );

        root.jdbcTemplate().update("""
                UPDATE kkumz_site
                SET active_version = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                nextVer, siteId
        );

        Map<String, Object> runtime = root.runtime().getSiteRuntime(siteSlug);
        runtime.put("generatedAsset", generatedAsset);
        return runtime;
    }

    String buildHeroVisualPrompt(
            String brandName,
            String category,
            String brandSlogan,
            String themeArchetype,
            String aiPromptHint
    ) {
        String mood = resolveMoodDirective(themeArchetype);
        if (aiPromptHint != null && !aiPromptHint.isBlank()) {
            return aiPromptHint.trim()
                    + ". " + mood
                    + ", wide horizontal 16:9 editorial hero banner composition, photorealistic commercial photography, no text, no letters, no watermark, no logos.";
        }
        String subject = (category != null && !category.isBlank()) ? category : brandName;
        String detail = (brandSlogan != null && !brandSlogan.isBlank()) ? (" — " + brandSlogan) : "";
        return "Photorealistic luxury editorial hero banner photograph for Korean brand '" + brandName
                + "' specializing in " + subject + detail
                + ". Showcase authentic hero products and signature craft atmosphere on a clean, refined tabletop or studio scene. "
                + mood
                + ", wide 16:9 composition, shallow depth of field, ultra-sharp commercial photography, strictly no text, no typography, no watermark, no logos.";
    }

    String buildProductVisualPrompt(
            String brandName,
            String category,
            String productName,
            String productSubTitle,
            String themeArchetype,
            String aiPromptHint
    ) {
        String mood = resolveMoodDirective(themeArchetype);
        if (aiPromptHint != null && !aiPromptHint.isBlank()) {
            return aiPromptHint.trim()
                    + ". " + mood
                    + ", centered 4:3 commercial studio product photography, ultra crisp lighting, no text, no price tags, no watermark.";
        }
        String subject = productName + (productSubTitle != null && !productSubTitle.isBlank() ? " (" + productSubTitle + ")" : "");
        return "Photorealistic commercial studio product photography of '" + subject
                + "' for a Korean " + (category != null && !category.isBlank() ? category : brandName)
                + " store. Styled artfully on natural ceramic, wood, or stone surface with appetizing natural studio lighting. "
                + mood
                + ", clean 4:3 framing, ultra detailed texture, strictly no text, no labels, no watermark.";
    }

    String buildArticleVisualPrompt(
            String brandName,
            String category,
            String title,
            String summary,
            String themeArchetype,
            String aiPromptHint
    ) {
        String mood = resolveMoodDirective(themeArchetype);
        if (aiPromptHint != null && !aiPromptHint.isBlank()) {
            return aiPromptHint.trim()
                    + ". " + mood
                    + ", editorial magazine 16:9 photography, natural storytelling light, no text, no watermark.";
        }
        return "Editorial lifestyle magazine photograph illustrating '" + title
                + "' for a Korean " + (category != null && !category.isBlank() ? category : brandName)
                + " brand (" + (summary != null ? summary : "") + "). "
                + mood
                + ", warm candid craft atmosphere, 16:9 horizontal framing, strictly no text, no watermark.";
    }

    private String resolveMoodDirective(String themeArchetype) {
        String arch = themeArchetype != null ? themeArchetype.trim().toUpperCase(Locale.ROOT) : "";
        return switch (arch) {
            case "DARK_TECH_SHOWCASE" -> "sleek obsidian dark studio lighting, precision matte anodized texture, subtle rim light";
            case "COMMUNITY_KINETIC" -> "bright energetic natural daylight, crisp modern editorial contrast, authentic motion";
            case "SCENIC_HOSPITALITY" -> "serene sunlit natural scenery, warm wood and stone textures, peaceful organic atmosphere";
            case "MAGAZINE_HYBRID" -> "warm Kinfolk-inspired daylight editorial styling, refined tactile linen and stoneware";
            default -> "warm gallery-grade natural studio lighting, refined tactile organic surfaces, high-end Korean D2C aesthetic";
        };
    }

    private boolean isMismatchedLegacyStudioPhoto(String url, String category) {
        if (url == null || !url.startsWith("/images/studio/")) {
            return false;
        }
        Map<String, Object> validCurated = root.accessMeta().resolveCuratedMediaForCategory(category);
        if (validCurated.isEmpty()) {
            return true;
        }
        String curatedHero = String.valueOf(validCurated.getOrDefault("hero", ""));
        if (url.equals(curatedHero)) {
            return false;
        }
        if (validCurated.get("items") instanceof List<?> items) {
            for (Object it : items) {
                if (url.equals(String.valueOf(it))) {
                    return false;
                }
            }
        }
        return true;
    }

    private String resolveExtensionFromMime(String mimeType) {
        String m = mimeType != null ? mimeType.toLowerCase(Locale.ROOT) : "";
        if (m.contains("jpeg") || m.contains("jpg")) {
            return "jpg";
        }
        if (m.contains("webp")) {
            return "webp";
        }
        return "png";
    }

    private void syncShopHomeBanner(Long shopSiteId, String brandName, String imageUrl) {
        if (shopSiteId == null || root.shopJdbcTemplate() == null || imageUrl == null || imageUrl.isBlank()) {
            return;
        }
        try {
            List<Map<String, Object>> existing = root.shopJdbcTemplate().queryForList(
                    "SELECT id FROM sms_home_advertise WHERE site_id = ? ORDER BY sort DESC, id ASC LIMIT 1",
                    shopSiteId
            );
            if (!existing.isEmpty()) {
                Long adId = ((Number) existing.get(0).get("id")).longValue();
                root.shopJdbcTemplate().update(
                        "UPDATE sms_home_advertise SET pic = ?, status = 1 WHERE id = ?",
                        imageUrl, adId
                );
            } else {
                root.shopJdbcTemplate().update("""
                        INSERT INTO sms_home_advertise (
                            site_id, name, type, pic, start_time, end_time, status, click_count, order_count, url, note, sort
                        ) VALUES (?, ?, 1, ?, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP + INTERVAL '365 days', 1, 0, 0, '#section-catalog', ?, 100)
                        """,
                        shopSiteId, brandName + " 대표 배너", imageUrl, brandName + " 공식 히어로 배너"
                );
            }
        } catch (Exception e) {
            log.debug("sms_home_advertise 히어로 배너 동기화 생략: {}", e.getMessage());
        }
    }

    private void syncCmsHomeBanner(Long cmsSiteId, String brandName, String imageUrl) {
        if (cmsSiteId == null || root.cmsJdbcTemplate() == null || imageUrl == null || imageUrl.isBlank()) {
            return;
        }
        try {
            List<Map<String, Object>> existing = root.cmsJdbcTemplate().queryForList(
                    "SELECT id FROM cms_banner WHERE site_id = ? ORDER BY sort_order ASC, id ASC LIMIT 1",
                    cmsSiteId.shortValue()
            );
            if (!existing.isEmpty()) {
                Long bId = ((Number) existing.get(0).get("id")).longValue();
                root.cmsJdbcTemplate().update(
                        "UPDATE cms_banner SET image_url = ?, status = 1 WHERE id = ?",
                        imageUrl, bId
                );
            }
        } catch (Exception e) {
            log.debug("cms_banner 히어로 배너 동기화 생략: {}", e.getMessage());
        }
    }

    private void syncShopProductImage(Long shopSiteId, Map<String, Object> prod, String imageUrl) {
        if (shopSiteId == null || root.shopJdbcTemplate() == null || prod == null || imageUrl == null || imageUrl.isBlank()) {
            return;
        }
        try {
            if (prod.get("id") instanceof Number idNum) {
                int updated = root.shopJdbcTemplate().update(
                        "UPDATE pms_product SET pic = ? WHERE id = ? AND site_id = ?",
                        imageUrl, idNum.longValue(), shopSiteId
                );
                if (updated > 0) {
                    return;
                }
            }
            String name = String.valueOf(prod.getOrDefault("name", "")).trim();
            if (!name.isBlank()) {
                root.shopJdbcTemplate().update(
                        "UPDATE pms_product SET pic = ? WHERE site_id = ? AND name = ?",
                        imageUrl, shopSiteId, name
                );
            }
        } catch (Exception e) {
            log.debug("pms_product 이미지 동기화 생략: {}", e.getMessage());
        }
    }

    private void syncCmsArticleCover(Long cmsSiteId, String title, String imageUrl) {
        if (cmsSiteId == null || root.cmsJdbcTemplate() == null || title == null || title.isBlank() || imageUrl == null || imageUrl.isBlank()) {
            return;
        }
        try {
            root.cmsJdbcTemplate().update(
                    "UPDATE cms_content SET cover = ? WHERE site_id = ? AND title = ?",
                    imageUrl, cmsSiteId.shortValue(), title
            );
        } catch (Exception e) {
            log.debug("cms_content 커버 이미지 동기화 생략: {}", e.getMessage());
        }
    }
}
