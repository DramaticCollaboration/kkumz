package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.security.CanonicalPathValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static com.empasy.sync.kkumz.domain.KkumzJsonAndTextUtils.*;

/**
 * Kkumz 맞춤형 반응형 HTML/CSS/JS 사이트 생성, 직접 업로드 HTML/CSS/ZIP 변환 및
 * 대화형 코드 수정·자가 검증을 담당하는 AI 에이전트 협력 컴포넌트입니다.
 *
 * <p>하드코딩된 레이아웃 분기 없이 AgentScope AI 에이전트(BESPOKE_CODE_BUILDER,
 * HTML_IMPORT_ADAPTER, BESPOKE_CHAT_REFINE)가 디자인 명세·시안 이미지·업로드 코드를
 * 해석해 완성 코드를 생성하고 {@code window.KkumzRuntime} 실전 백엔드 브릿지를 자동 연결합니다.</p>
 */
@Slf4j
@RequiredArgsConstructor
class KkumzBespokeSiteSupport {

    static final String DEPLOY_MODE_BESPOKE = "BESPOKE_CODE_RUNTIME";

    private static final int MAX_ZIP_ENTRIES = 80;
    private static final int MAX_SOURCE_CHARS = 48_000;
    private static final int MAX_ZIP_TEXT_BYTES = 512 * 1024;
    private static final int MAX_ZIP_IMAGE_BYTES = 10 * 1024 * 1024;
    private static final int MAX_ZIP_TOTAL_BYTES = 24 * 1024 * 1024;
    private static final Set<String> TEXT_SOURCE_EXTS = Set.of("html", "htm", "css", "js");
    private static final Set<String> IMAGE_EXTS = Set.of("png", "jpg", "jpeg", "webp", "gif", "svg", "avif");
    private static final List<String> SKIPPED_ZIP_PREFIXES = List.of("/", "__MACOSX/");
    private static final List<String> UNSAFE_ZIP_TOKENS = List.of("..", ":");
    private static final List<String> FORBIDDEN_RUNTIME_PATTERNS = List.of(
            "document.cookie",
            "window.parent.localStorage",
            "window.top.localStorage",
            "window.parent.sessionStorage",
            "window.top.sessionStorage",
            "parent.localStorage",
            "top.localStorage",
            "window.parent.document",
            "window.top.document",
            "parent.location",
            "top.location",
            "eval("
    );

    static boolean hasHtmlEntry(List<Map<String, Object>> files) {
        if (files == null || files.isEmpty()) {
            return false;
        }
        return files.stream().anyMatch(f -> {
            String path = String.valueOf(f.getOrDefault("path", "")).trim().toLowerCase(Locale.ROOT);
            return path.endsWith(".html") || path.endsWith(".htm");
        });
    }

    private final KkumzService root;

    /**
     * AI Intake 계획과 업로드 자산을 바탕으로 맞춤형 HTML/CSS/JS 멀티파일 번들을 생성하거나
     * 업로드된 HTML/CSS/ZIP 디자인을 보존·정제·연동합니다.
     */
    List<Map<String, Object>> buildOrAdaptBespokeFiles(
            Map<String, Object> idea,
            String brandName,
            String brandSlogan,
            String category,
            String siteType,
            String logoSvg,
            Map<String, Object> tokens,
            Map<String, Object> layoutSchema,
            List<Map<String, Object>> assets,
            String actor
    ) {
        String ideaId = String.valueOf(idea.getOrDefault("id", ""));
        String promptText = String.valueOf(idea.getOrDefault("promptText", ""));
        @SuppressWarnings("unchecked")
        Map<String, Object> intakePlan = (Map<String, Object>) idea.getOrDefault("aiIntentAnalysis", Map.of());

        List<Map<String, Object>> htmlTemplateAssets = collectHtmlTemplateAssets(assets);
        List<Map<String, Object>> generatedFiles;
        if (!htmlTemplateAssets.isEmpty()) {
            generatedFiles = adaptUploadedHtmlTemplates(ideaId, brandName, promptText, htmlTemplateAssets, assets, actor);
        } else {
            generatedFiles = generateBespokeCodeBundle(
                    ideaId, brandName, brandSlogan, category, siteType, logoSvg, promptText, intakePlan, tokens, layoutSchema, assets
            );
        }

        return validateAndSelfHealBespokeFiles(ideaId, generatedFiles);
    }

    /**
     * BESPOKE_CODE_RUNTIME 사이트의 소스 파일(index.html, styles.css, app.js)을
     * 사용자 자연어 지시에 따라 AI 에이전트로 직접 패치합니다.
     */
    Map<String, Object> refineBespokeSiteFiles(
            Map<String, Object> site,
            List<Map<String, Object>> currentFiles,
            String instruction,
            List<Map<String, Object>> assets
    ) {
        String brandName = String.valueOf(site.getOrDefault("siteName", ""));
        String category = String.valueOf(site.getOrDefault("category", ""));
        List<Map<String, Object>> availableImages = buildAvailableImageCatalog(assets, Map.of());

        KkumzAiGatewayService gateway = root.ensureAiGateway();
        String raw = gateway.executeStagePrompt(
                "BESPOKE_CHAT_REFINE",
                Map.of(
                        "brandName", brandName,
                        "category", category,
                        "filesJson", toJson(currentFiles),
                        "availableImagesJson", toJson(availableImages),
                        "instruction", instruction
                ),
                gateway.resolveStageTimeout(120L),
                16384
        );
        Map<String, Object> parsed = parseJsonObject(raw);
        List<Map<String, Object>> updatedFiles = parsed.get("files") instanceof List<?> rawList
                ? castMapList(rawList)
                : List.of();
        if (updatedFiles.isEmpty()) {
            throw new IllegalStateException("AI 맞춤 코드 수정 에이전트가 유효한 파일 목록을 반환하지 않았습니다.");
        }
        List<Map<String, Object>> verifiedFiles = validateAndSelfHealBespokeFiles(
                String.valueOf(site.getOrDefault("ideaId", "")),
                updatedFiles
        );

        Map<String, Object> outcome = new LinkedHashMap<>();
        outcome.put("summary", String.valueOf(parsed.getOrDefault("summary", instruction)));
        outcome.put("designTokens", parsed.get("designTokens") instanceof Map<?, ?> dt ? dt : Map.of());
        outcome.put("files", verifiedFiles);
        return outcome;
    }

    /**
     * 커스텀 HTML/CSS/JS 번들이 보안 정책과 기본 구조 요건을 충족하는지 검증합니다.
     */
    List<String> validateBespokeFiles(List<Map<String, Object>> files) {
        List<String> errors = new ArrayList<>();
        if (files == null || files.isEmpty()) {
            errors.add("생성된 웹 파일 목록이 비어 있습니다.");
            return errors;
        }
        boolean hasHtml = false;
        for (Map<String, Object> file : files) {
            String path = String.valueOf(file.getOrDefault("path", "")).trim();
            String content = String.valueOf(file.getOrDefault("content", ""));
            if (path.isBlank() || content.isBlank()) {
                errors.add("경로 또는 본문이 비어 있는 파일이 포함되어 있습니다: " + path);
                continue;
            }
            String lowerPath = path.toLowerCase(Locale.ROOT);
            if (lowerPath.endsWith(".html") || lowerPath.endsWith(".htm")) {
                hasHtml = true;
            }
            String lowerContent = content.toLowerCase(Locale.ROOT);
            for (String forbidden : FORBIDDEN_RUNTIME_PATTERNS) {
                if (lowerContent.contains(forbidden.toLowerCase(Locale.ROOT))) {
                    errors.add(path + ": 보안 정책상 금지된 호스트 접근 구문이 포함되어 있습니다 (" + forbidden + ").");
                }
            }
        }
        if (!hasHtml) {
            errors.add("실행 진입점 HTML 파일(index.html)이 누락되었습니다.");
        }
        errors.addAll(validateWebIdeSourceFiles(files));
        return errors;
    }

    private List<Map<String, Object>> generateBespokeCodeBundle(
            String ideaId,
            String brandName,
            String brandSlogan,
            String category,
            String siteType,
            String logoSvg,
            String promptText,
            Map<String, Object> intakePlan,
            Map<String, Object> tokens,
            Map<String, Object> layoutSchema,
            List<Map<String, Object>> assets
    ) {
        List<Map<String, Object>> availableImages = buildAvailableImageCatalog(assets, layoutSchema);
        Map<String, Object> seedData = new LinkedHashMap<>();
        seedData.put("designTokens", tokens);
        seedData.put("products", layoutSchema.getOrDefault("customProducts", List.of()));
        seedData.put("articles", layoutSchema.getOrDefault("customArticles", List.of()));
        seedData.put("cmsForm", layoutSchema.getOrDefault("customCmsForm", Map.of()));
        seedData.put("featureBlocks", layoutSchema.getOrDefault("featureBlocks", Map.of()));
        seedData.put("shippingPolicy", layoutSchema.getOrDefault("shippingPolicy", Map.of()));
        seedData.put("businessInfo", layoutSchema.getOrDefault("businessInfo", Map.of()));
        seedData.put("legalDocs", layoutSchema.getOrDefault("legalDocs", Map.of()));

        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("brandName", brandName);
        variables.put("brandSlogan", brandSlogan != null ? brandSlogan : "");
        variables.put("category", category != null ? category : "");
        variables.put("siteType", siteType != null ? siteType : "HYBRID");
        variables.put("logoSvg", logoSvg != null ? logoSvg : "");
        variables.put("promptText", (promptText != null ? promptText : "")
                + "\n[런타임 연동 및 간결성 제약] 커머스 상품 목록·장바구니·주문·결제·배송비·사업자정보는 window.KkumzCommerce (products.list, cart.add, checkout.start, legal.getBusinessInfo)와 동적 연동하고, 응답 JSON이 토큰 한도로 절단되지 않도록 index.html(120줄 이내), styles.css(140줄 이내), app.js(120줄 이내) 3개 파일만 간결하고 완결된 단일 JSON 배열로 반환하십시오.");
        variables.put("intakePlanJson", toJson(intakePlan));
        variables.put("availableImagesJson", toJson(availableImages));
        variables.put("seedDataJson", toJson(seedData));

        KkumzAiGatewayService gateway = root.ensureAiGateway();
        List<Map<String, Object>> files;
        try {
            String raw = gateway.executeStagePrompt(
                    "BESPOKE_CODE_BUILDER",
                    variables,
                    gateway.resolveStageTimeout(75L),
                    12000
            );
            files = parseAiJsonArray(raw, "BESPOKE_CODE_BUILDER");
        } catch (IllegalStateException firstErr) {
            log.warn("[KkumzBespokeSiteSupport] 1차 코드 번들 생성 실패(잘림/지연 등) -> 초간결 완결형 2차 재시도 (ideaId={}): {}",
                    ideaId, firstErr.getMessage());
            Map<String, String> compactVars = new LinkedHashMap<>(variables);
            compactVars.put("promptText", (promptText != null ? promptText : "")
                    + "\n[필수 제약] 이전 출력이 중간 절단되었거나 지연되었습니다. 각 파일(index.html 80줄 이내, styles.css 90줄 이내, app.js 80줄 이내)을 핵심 섹션과 window.KkumzRuntime/KkumzCommerce 연동 위주로 초간결하게 작성하여 반드시 닫히는 ']'까지 완전한 단일 JSON 배열로 끝맺으십시오.");
            String retryRaw = gateway.executeStagePrompt(
                    "BESPOKE_CODE_BUILDER",
                    compactVars,
                    gateway.resolveStageTimeout(60L),
                    10000
            );
            files = parseAiJsonArray(retryRaw, "BESPOKE_CODE_BUILDER");
        }
        if (files.isEmpty()) {
            throw new IllegalStateException("AI 맞춤 코드 빌더(BESPOKE_CODE_BUILDER)가 파일을 생성하지 못했습니다.");
        }
        return normalizeAndFormatWebIdeFiles(files);
    }

    private List<Map<String, Object>> adaptUploadedHtmlTemplates(
            String ideaId,
            String brandName,
            String promptText,
            List<Map<String, Object>> htmlAssets,
            List<Map<String, Object>> allAssets,
            String actor
    ) {
        List<Map<String, Object>> sourceFiles = new ArrayList<>();
        Map<String, String> assetUrlMap = new LinkedHashMap<>();

        if (allAssets != null) {
            for (Map<String, Object> a : allAssets) {
                String origName = String.valueOf(a.getOrDefault("originalName", ""));
                String fileUrl = String.valueOf(a.getOrDefault("fileUrl", ""));
                if (!origName.isBlank() && !fileUrl.isBlank()) {
                    assetUrlMap.put(origName, fileUrl);
                }
            }
        }

        int totalChars = 0;
        for (Map<String, Object> asset : htmlAssets) {
            String storedName = String.valueOf(asset.getOrDefault("storedName", ""));
            String origName = String.valueOf(asset.getOrDefault("originalName", storedName));
            String ext = extractExtension(origName);
            if (storedName.isBlank()) {
                continue;
            }
            try {
                Path uploadDir = root.assets().resolveUploadDir();
                KkumzObjectStorageAdapter storage = root.objectStorage();
                byte[] bytes;
                if (storage != null) {
                    bytes = storage.load(uploadDir, storedName)
                            .orElseThrow(() -> new IOException("스토리지에서 업로드 파일을 찾을 수 없습니다: " + storedName));
                } else {
                    Path path = CanonicalPathValidator.resolveSafePath(uploadDir, storedName);
                    bytes = Files.readAllBytes(path);
                }
                if ("zip".equals(ext)) {
                    totalChars = extractZipSourcesAndImages(ideaId, bytes, sourceFiles, assetUrlMap, totalChars, actor);
                } else if (TEXT_SOURCE_EXTS.contains(ext) && totalChars < MAX_SOURCE_CHARS) {
                    String content = new String(bytes, StandardCharsets.UTF_8);
                    int allowed = Math.min(content.length(), MAX_SOURCE_CHARS - totalChars);
                    String slice = content.substring(0, allowed);
                    totalChars += slice.length();
                    sourceFiles.add(Map.of(
                            "path", origName,
                            "language", resolveLanguageByExt(ext),
                            "content", slice
                    ));
                }
            } catch (Exception e) {
                log.warn("[KkumzBespokeSiteSupport] 업로드 HTML 템플릿 읽기 실패 ({}): {}", origName, e.getMessage());
            }
        }

        if (sourceFiles.isEmpty()) {
            throw new IllegalStateException("업로드된 HTML/CSS/ZIP 자산에서 유효한 소스 파일을 읽지 못했습니다.");
        }

        KkumzAiGatewayService gateway = root.ensureAiGateway();
        String raw = gateway.executeStagePrompt(
                "HTML_IMPORT_ADAPTER",
                Map.of(
                        "brandName", brandName,
                        "promptText", promptText != null ? promptText : "",
                        "uploadedSourceFilesJson", toJson(sourceFiles),
                        "assetUrlMapJson", toJson(assetUrlMap)
                ),
                gateway.resolveStageTimeout(120L),
                16384
        );
        List<Map<String, Object>> adapted = parseAiJsonArray(raw, "HTML_IMPORT_ADAPTER");
        if (adapted.isEmpty()) {
            throw new IllegalStateException("AI HTML 임포트 어댑터(HTML_IMPORT_ADAPTER)가 결과 파일을 반환하지 않았습니다.");
        }
        return normalizeAndFormatWebIdeFiles(adapted);
    }

    private int extractZipSourcesAndImages(
            String ideaId,
            byte[] zipBytes,
            List<Map<String, Object>> sourceFiles,
            Map<String, String> assetUrlMap,
            int currentChars,
            String actor
    ) throws IOException {
        int totalChars = currentChars;
        int totalExtractedBytes = 0;
        int count = 0;
        Path uploadRoot = root.assets().resolveUploadDir();
        Files.createDirectories(uploadRoot);
        String publicPrefix = root.storagePublicPrefix() != null && !root.storagePublicPrefix().isBlank()
                ? root.storagePublicPrefix().replaceAll("/+$", "")
                : "/api/v1/kkumz/assets/files";

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null && count < MAX_ZIP_ENTRIES && totalExtractedBytes < MAX_ZIP_TOTAL_BYTES) {
                if (entry.isDirectory()) {
                    continue;
                }
                String entryName = entry.getName().replace('\\', '/');
                if (isUnsafeZipEntry(entryName)) {
                    continue;
                }
                count++;
                String ext = extractExtension(entryName);
                int remainingBudget = MAX_ZIP_TOTAL_BYTES - totalExtractedBytes;
                if (TEXT_SOURCE_EXTS.contains(ext) && totalChars < MAX_SOURCE_CHARS) {
                    byte[] data = readBoundedBytes(zis, Math.min(MAX_ZIP_TEXT_BYTES, remainingBudget));
                    totalExtractedBytes += data.length;
                    String content = new String(data, StandardCharsets.UTF_8);
                    int allowed = Math.min(content.length(), MAX_SOURCE_CHARS - totalChars);
                    String slice = content.substring(0, allowed);
                    totalChars += slice.length();
                    sourceFiles.add(Map.of(
                            "path", entryName,
                            "language", resolveLanguageByExt(ext),
                            "content", slice
                    ));
                } else if (IMAGE_EXTS.contains(ext)) {
                    int entryLimit = Math.min(MAX_ZIP_IMAGE_BYTES, remainingBudget);
                    byte[] data = readBoundedBytes(zis, entryLimit + 1);
                    if (data.length == 0 || data.length > entryLimit) {
                        log.warn("[KkumzBespokeSite] ZIP 이미지 크기 제한 초과로 건너뜀: entry={}, bytes={}", entryName, data.length);
                        continue;
                    }
                    totalExtractedBytes += data.length;
                    String assetId = "ast-zip-" + UUID.randomUUID().toString().substring(0, 8);
                    String storedName = ideaId + "-" + assetId + "." + ext;
                    KkumzObjectStorageAdapter storage = root.objectStorage();
                    if (storage != null) {
                        storage.store(uploadRoot, storedName, data, resolveMimeType(null, ext));
                    } else {
                        Path safePath = CanonicalPathValidator.resolveSafePath(uploadRoot, storedName);
                        Files.write(safePath, data);
                    }
                    String fileUrl = publicPrefix + "/" + storedName;
                    assetUrlMap.put(entryName, fileUrl);
                    String baseName = entryName.contains("/") ? entryName.substring(entryName.lastIndexOf('/') + 1) : entryName;
                    assetUrlMap.putIfAbsent(baseName, fileUrl);
                    persistExtractedZipImageMeta(ideaId, assetId, baseName, storedName, fileUrl, ext, data.length, actor);
                }
            }
        }
        return totalChars;
    }

    private void persistExtractedZipImageMeta(
            String ideaId,
            String assetId,
            String origName,
            String storedName,
            String fileUrl,
            String ext,
            int fileSize,
            String actor
    ) {
        if (ideaId == null || ideaId.isBlank()) {
            return;
        }
        try {
            root.jdbcTemplate().update("""
                    INSERT INTO kkumz_idea_asset (
                        id, idea_id, asset_type, original_name, stored_name, file_url,
                        mime_type, file_size, caption, extracted_text, sort_no, uploaded_by, created_at
                    ) VALUES (?, ?, 'GALLERY', ?, ?, ?, ?, ?, ?, NULL, 99, ?, CURRENT_TIMESTAMP)
                    """,
                    assetId, ideaId, origName, storedName, fileUrl,
                    resolveMimeType(null, ext), (long) fileSize, stripExtension(origName),
                    actor != null && !actor.isBlank() ? actor : "admin"
            );
        } catch (Exception e) {
            log.debug("[KkumzBespokeSiteSupport] ZIP 추출 이미지 메타 등록 생략: {}", e.getMessage());
        }
    }

    private List<Map<String, Object>> validateAndSelfHealBespokeFiles(String ideaId, List<Map<String, Object>> files) {
        List<Map<String, Object>> sanitizedFiles = stripGatewayRedactionArtifacts(files);
        List<String> errors = validateBespokeFiles(sanitizedFiles);
        if (errors.isEmpty()) {
            return sanitizedFiles;
        }
        log.warn("[KkumzBespokeSiteSupport] 커스텀 코드 1차 검증 오류 감지 -> AI 자가치유 패치 시도 (ideaId={}): {}", ideaId, errors);
        KkumzAiGatewayService gateway = root.ensureAiGateway();
        String repairedRaw = gateway.executeStagePrompt(
                "BUILD_FIX",
                Map.of(
                        "buildLog", String.join("; ", errors),
                        "filesJson", toJson(sanitizedFiles)
                ),
                gateway.resolveStageTimeout(90L),
                16384
        );
        List<Map<String, Object>> repaired = stripGatewayRedactionArtifacts(parseAiJsonArray(repairedRaw, "BUILD_FIX"));
        List<String> postErrors = validateBespokeFiles(repaired);
        if (!postErrors.isEmpty()) {
            throw new IllegalStateException("맞춤 코드 검증 및 AI 자가치유에 실패했습니다: " + String.join("; ", postErrors));
        }
        return normalizeAndFormatWebIdeFiles(repaired);
    }

    private List<Map<String, Object>> stripGatewayRedactionArtifacts(List<Map<String, Object>> files) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> cleanedList = new ArrayList<>(files.size());
        for (Map<String, Object> file : files) {
            Map<String, Object> copy = new LinkedHashMap<>(file);
            if (copy.get("content") != null) {
                String cleaned = String.valueOf(copy.get("content"))
                        .replaceAll("(?i)\\[REDACTED_SCRIPT\\]", "");
                cleaned = stripExternalCdnReferences(cleaned);
                copy.put("content", cleaned);
            }
            cleanedList.add(copy);
        }
        return cleanedList;
    }

    /**
     * 폐쇄망(Air-Gap) 자립성을 보장하기 위해 외부 CDN 스타일시트·preconnect·스크립트·@import 참조를 제거합니다.
     */
    static String stripExternalCdnReferences(String source) {
        if (source == null || source.isBlank()) {
            return source;
        }
        return source
                .replaceAll("(?is)<link\\b[^>]*href\\s*=\\s*[\"'](?:https?:)?//[^\"']+[\"'][^>]*>", "")
                .replaceAll("(?is)<script\\b[^>]*src\\s*=\\s*[\"'](?:https?:)?//[^\"']+[\"'][^>]*>\\s*</script>", "")
                .replaceAll("(?is)@import\\s+(?:url\\()?\\s*[\"']?(?:https?:)?//[^;\"')]+[\"']?\\)?\\s*;?", "")
                .replaceAll("(?is)url\\(\\s*[\"']?(?:https?:)?//[^\"')]+[\"']?\\s*\\)", "none");
    }

    private List<Map<String, Object>> collectHtmlTemplateAssets(List<Map<String, Object>> assets) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (assets == null) {
            return list;
        }
        for (Map<String, Object> a : assets) {
            String type = String.valueOf(a.getOrDefault("assetType", "")).toUpperCase(Locale.ROOT);
            if ("HTML_TEMPLATE".equals(type)) {
                list.add(a);
            }
        }
        return list;
    }

    private List<Map<String, Object>> buildAvailableImageCatalog(
            List<Map<String, Object>> assets,
            Map<String, Object> layoutSchema
    ) {
        List<Map<String, Object>> images = new ArrayList<>();
        Set<String> seenUrls = new java.util.LinkedHashSet<>();
        if (assets != null) {
            for (Map<String, Object> a : assets) {
                String type = String.valueOf(a.getOrDefault("assetType", "")).toUpperCase(Locale.ROOT);
                String url = String.valueOf(a.getOrDefault("fileUrl", "")).trim();
                boolean isPhoto = Boolean.TRUE.equals(a.get("isImage"))
                        && !"DESIGN_MOCKUP".equals(type)
                        && !"LOGO".equals(type);
                if (isPhoto && !url.isBlank() && seenUrls.add(url)) {
                    images.add(Map.of(
                            "url", url,
                            "assetType", type,
                            "caption", String.valueOf(a.getOrDefault("caption", a.getOrDefault("originalName", "")))
                    ));
                }
            }
        }
        if (layoutSchema != null) {
            String heroUrl = String.valueOf(layoutSchema.getOrDefault("heroBannerImage", "")).trim();
            if (!heroUrl.isBlank() && seenUrls.add(heroUrl)) {
                images.add(Map.of("url", heroUrl, "assetType", "HERO", "caption", "대표 히어로 이미지"));
            }
            if (layoutSchema.get("customProducts") instanceof List<?> prods) {
                for (Object o : prods) {
                    if (o instanceof Map<?, ?> m) {
                        String pic = String.valueOf(m.get("pic") != null ? m.get("pic") : "").trim();
                        if (!pic.isBlank() && seenUrls.add(pic)) {
                            images.add(Map.of(
                                    "url", pic,
                                    "assetType", "PRODUCT",
                                    "caption", String.valueOf(m.get("name") != null ? m.get("name") : "작품/상품 이미지")
                            ));
                        }
                    }
                }
            }
            if (layoutSchema.get("customArticles") instanceof List<?> arts) {
                for (Object o : arts) {
                    if (o instanceof Map<?, ?> m) {
                        String cover = String.valueOf(m.get("cover") != null ? m.get("cover") : "").trim();
                        if (!cover.isBlank() && seenUrls.add(cover)) {
                            images.add(Map.of(
                                    "url", cover,
                                    "assetType", "ARTICLE",
                                    "caption", String.valueOf(m.get("title") != null ? m.get("title") : "에디토리얼 이미지")
                            ));
                        }
                    }
                }
            }
        }
        return images;
    }

    private boolean isUnsafeZipEntry(String name) {
        if (name == null || name.isBlank()) {
            return true;
        }
        if (UNSAFE_ZIP_TOKENS.stream().anyMatch(name::contains)) {
            return true;
        }
        return SKIPPED_ZIP_PREFIXES.stream().anyMatch(name::startsWith);
    }

    private byte[] readBoundedBytes(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int remaining = Math.max(0, maxBytes);
        int read;
        while (remaining > 0 && (read = in.read(buf, 0, Math.min(buf.length, remaining))) != -1) {
            out.write(buf, 0, read);
            remaining -= read;
        }
        return out.toByteArray();
    }

    private String resolveLanguageByExt(String ext) {
        return switch (ext) {
            case "css" -> "css";
            case "js" -> "javascript";
            default -> "html";
        };
    }
}
