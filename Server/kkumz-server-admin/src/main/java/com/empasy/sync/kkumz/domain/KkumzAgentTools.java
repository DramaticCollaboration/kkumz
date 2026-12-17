package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.security.CanonicalPathValidator;
import com.empasy.sync.kkumz.domain.KkumzAiGatewayService.ImageInput;
import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static com.empasy.sync.kkumz.domain.KkumzJsonAndTextUtils.*;

/**
 * Kkumz AI 에이전트(AgentScope Toolkit)가 자율 판단에 따라 호출하는 원자적 도구 모음입니다.
 *
 * <p>도구 호출 여부와 해석 판단은 전적으로 AI 에이전트가 수행하며, 본 클래스는 안전한 I/O,
 * DB 조회, Vision 호출, HTML/ZIP 원본 읽기 등 순수 원자적 실행 기능만 제공합니다.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class KkumzAgentTools {

    private static final int MAX_HTML_PREVIEW_CHARS = 16_000;
    private static final int MAX_ZIP_ENTRIES = 60;
    private static final int MAX_ZIP_ENTRY_BYTES = 512 * 1024;
    private static final Set<String> SOURCE_EXTENSIONS = Set.of("html", "htm", "css", "js", "json", "svg");
    private static final Set<String> HTML_ARCHIVE_EXTENSIONS = Set.of("html", "htm", "css", "zip");
    private static final List<String> SKIPPED_ZIP_PREFIXES = List.of("/", "__MACOSX/");
    private static final List<String> UNSAFE_ZIP_TOKENS = List.of("..", ":");

    private final KkumzService root;
    private final KkumzReferenceUrlFetcher urlFetcher;
    private final String scopedIdeaId;
    private final String scopedPromptText;

    @Tool(
            name = "inspect_reference_url",
            description = "Inspects a public website URL safely (with SSRF defense) and returns raw HTML/CSS signals including page title, meta tags, navigation links, headings, detected hex colors, font families, form count, and body text excerpt. Returns explicit failure status (BLOCKED, TIMEOUT, SSRF_DENIED, UNREACHABLE) if inaccessible.",
            readOnly = true
    )
    public String inspectReferenceUrl(
            @ToolParam(name = "url", required = true, description = "Public website URL to inspect (e.g. https://example.com)") String url
    ) {
        Map<String, Object> signals = urlFetcher.fetchRawSignals(url);
        return toJson(signals);
    }

    @Tool(
            name = "inspect_uploaded_assets",
            description = "Lists all uploaded assets (images, design mockups, HTML/CSS/ZIP templates, documents) for the current idea with id, originalName, assetType, mimeType, fileUrl, caption, and excerpt.",
            readOnly = true
    )
    public String inspectUploadedAssets(
            @ToolParam(name = "ideaId", required = false, description = "Optional idea ID (must match current session idea)") String ideaId
    ) {
        if (ideaId != null && !ideaId.isBlank() && !ideaId.trim().equals(scopedIdeaId)) {
            log.warn("[KkumzAgentTools] 타 아이디어 자산 접근 차단: requested={}, scoped={}", ideaId, scopedIdeaId);
            return toJson(Map.of("status", "ACCESS_DENIED", "message", "현재 세션 아이디어 범위 외부의 자산에는 접근할 수 없습니다."));
        }
        List<Map<String, Object>> assets = root.assets().listIdeaAssetsInternal(scopedIdeaId);
        List<Map<String, Object>> summary = new ArrayList<>();
        for (Map<String, Object> a : assets) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", a.get("id"));
            row.put("assetType", a.get("assetType"));
            row.put("originalName", a.get("originalName"));
            row.put("fileExt", a.get("fileExt"));
            row.put("mimeType", a.get("mimeType"));
            row.put("fileUrl", a.get("fileUrl"));
            row.put("isImage", a.get("isImage"));
            row.put("caption", a.getOrDefault("caption", ""));
            String ext = String.valueOf(a.getOrDefault("fileExt", "")).toLowerCase(Locale.ROOT);
            row.put("isHtmlOrArchive", HTML_ARCHIVE_EXTENSIONS.contains(ext));
            String extText = a.get("extractedText") != null ? String.valueOf(a.get("extractedText")) : "";
            row.put("extractedTextExcerpt", extText.length() > 600 ? extText.substring(0, 600) : extText);
            summary.add(row);
        }
        return toJson(summary);
    }

    @Tool(
            name = "inspect_image_vision",
            description = "Visually inspects an uploaded image asset using multimodal Vision LLM to determine whether it is a website DESIGN_MOCKUP, LOGO, HERO, PRODUCT, ARTICLE, or GALLERY photo, and extracts color palette, typography, mood, and layout sections if it is a design mockup.",
            readOnly = true
    )
    public String inspectImageVision(
            @ToolParam(name = "assetId", required = true, description = "Uploaded image asset ID from inspect_uploaded_assets") String assetId
    ) {
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id, idea_id AS "ideaId", original_name AS "originalName", stored_name AS "storedName",
                       mime_type AS "mimeType", caption, asset_type AS "assetType"
                FROM kkumz_idea_asset
                WHERE id = ? AND idea_id = ?
                """, assetId, scopedIdeaId);
        if (rows.isEmpty()) {
            return toJson(Map.of("status", "NOT_FOUND", "assetId", assetId));
        }
        Map<String, Object> row = rows.get(0);
        String storedName = String.valueOf(row.get("storedName"));
        String origName = String.valueOf(row.getOrDefault("originalName", storedName));
        String mimeType = String.valueOf(row.getOrDefault("mimeType", "image/png"));
        String caption = String.valueOf(row.getOrDefault("caption", ""));
        try {
            Path filePath = CanonicalPathValidator.resolveSafePath(root.assets().resolveUploadDir(), storedName);
            byte[] bytes = Files.readAllBytes(filePath);
            if (bytes.length == 0) {
                return toJson(Map.of("status", "EMPTY_FILE", "assetId", assetId));
            }
            if ("image/svg+xml".equalsIgnoreCase(mimeType) || "svg".equalsIgnoreCase(extractExtension(origName))) {
                String svgSnippet = new String(bytes, StandardCharsets.UTF_8);
                return toJson(Map.of(
                        "status", "SUCCESS",
                        "assetId", assetId,
                        "imageRole", "LOGO",
                        "svgSnippet", svgSnippet.length() > 3000 ? svgSnippet.substring(0, 3000) : svgSnippet
                ));
            }
            KkumzAiGatewayService gateway = root.ensureAiGateway();
            String visionJson = gateway.executeStagePromptWithImages(
                    "VISION_DESIGN_ANALYZER",
                    Map.of(
                            "originalName", origName,
                            "caption", caption,
                            "promptText", scopedPromptText != null ? scopedPromptText : ""
                    ),
                    List.of(ImageInput.builder().bytes(bytes).mimeType(mimeType).label(origName).build()),
                    Duration.ofSeconds(60),
                    1600
            );
            Map<String, Object> parsed = parseJsonObject(visionJson);
            if (!parsed.isEmpty()) {
                parsed.put("status", "SUCCESS");
                parsed.put("assetId", assetId);
                return toJson(parsed);
            }
            return toJson(Map.of("status", "PARSE_ERROR", "assetId", assetId, "raw", visionJson));
        } catch (Exception e) {
            log.warn("[KkumzAgentTools] Vision 이미지 분석 실패 (assetId={}): {}", assetId, e.getMessage());
            return toJson(Map.of("status", "VISION_ERROR", "assetId", assetId, "error", e.getMessage()));
        }
    }

    @Tool(
            name = "inspect_html_archive",
            description = "Reads the preserved raw source code of an uploaded .html, .htm, .css, or .zip design template asset without stripping tags so the agent can analyze its layout, styling, forms, and asset links.",
            readOnly = true
    )
    public String inspectHtmlArchive(
            @ToolParam(name = "assetId", required = true, description = "Uploaded HTML/CSS/ZIP asset ID") String assetId
    ) {
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id, original_name AS "originalName", stored_name AS "storedName", mime_type AS "mimeType"
                FROM kkumz_idea_asset
                WHERE id = ? AND idea_id = ?
                """, assetId, scopedIdeaId);
        if (rows.isEmpty()) {
            return toJson(Map.of("status", "NOT_FOUND", "assetId", assetId));
        }
        Map<String, Object> row = rows.get(0);
        String storedName = String.valueOf(row.get("storedName"));
        String origName = String.valueOf(row.getOrDefault("originalName", storedName));
        String ext = extractExtension(origName);
        try {
            Path filePath = CanonicalPathValidator.resolveSafePath(root.assets().resolveUploadDir(), storedName);
            byte[] bytes = Files.readAllBytes(filePath);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("status", "SUCCESS");
            payload.put("assetId", assetId);
            payload.put("originalName", origName);
            payload.put("fileExt", ext);

            if ("zip".equals(ext)) {
                List<Map<String, Object>> sourceFiles = new ArrayList<>();
                List<String> binaryAssets = new ArrayList<>();
                int totalChars = 0;
                int entryCount = 0;
                try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
                    ZipEntry entry;
                    while ((entry = zis.getNextEntry()) != null && entryCount < MAX_ZIP_ENTRIES) {
                        if (entry.isDirectory()) {
                            continue;
                        }
                        String name = entry.getName().replace('\\', '/');
                        if (isUnsafeZipEntryName(name)) {
                            continue;
                        }
                        entryCount++;
                        String entryExt = extractExtension(name);
                        if (SOURCE_EXTENSIONS.contains(entryExt) && totalChars < MAX_HTML_PREVIEW_CHARS) {
                            byte[] entryBytes = readBoundedBytes(zis, MAX_ZIP_ENTRY_BYTES);
                            String content = new String(entryBytes, StandardCharsets.UTF_8);
                            int allowed = Math.min(content.length(), MAX_HTML_PREVIEW_CHARS - totalChars);
                            String slice = content.substring(0, allowed);
                            totalChars += slice.length();
                            sourceFiles.add(Map.of(
                                    "path", name,
                                    "ext", entryExt,
                                    "content", slice
                            ));
                        } else {
                            binaryAssets.add(name);
                        }
                    }
                }
                payload.put("sourceFiles", sourceFiles);
                payload.put("binaryAssets", binaryAssets);
                return toJson(payload);
            }

            String rawSource = new String(bytes, StandardCharsets.UTF_8);
            payload.put("rawSource", rawSource.length() > MAX_HTML_PREVIEW_CHARS
                    ? rawSource.substring(0, MAX_HTML_PREVIEW_CHARS)
                    : rawSource);
            return toJson(payload);
        } catch (Exception e) {
            log.warn("[KkumzAgentTools] HTML/ZIP 원본 읽기 실패 (assetId={}): {}", assetId, e.getMessage());
            return toJson(Map.of("status", "READ_ERROR", "assetId", assetId, "error", e.getMessage()));
        }
    }

    @Tool(
            name = "query_feature_catalog",
            description = "Queries active Kkumz feature catalog items from the database so the agent can select valid featureCode values.",
            readOnly = true
    )
    public String queryFeatureCatalog() {
        List<Map<String, Object>> catalog = root.accessMeta().listFeatureCatalog();
        List<Map<String, Object>> compact = new ArrayList<>();
        for (Map<String, Object> fc : catalog) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("featureCode", fc.get("featureCode"));
            row.put("engineCode", fc.get("engineCode"));
            row.put("categoryName", fc.get("categoryName"));
            row.put("title", fc.get("title"));
            row.put("subtitle", fc.getOrDefault("subtitle", ""));
            compact.add(row);
        }
        return toJson(compact);
    }

    @Tool(
            name = "check_brand_slugs",
            description = "Checks whether comma-separated candidate site slugs are available in the database.",
            readOnly = true
    )
    public String checkBrandSlugs(
            @ToolParam(name = "candidateSlugs", required = true, description = "Comma-separated kebab-case slug candidates") String candidateSlugs
    ) {
        Map<String, Boolean> availability = new LinkedHashMap<>();
        if (candidateSlugs != null && !candidateSlugs.isBlank()) {
            for (String raw : candidateSlugs.split(",")) {
                String normalized = normalizeSlug(raw.trim());
                Integer count = root.jdbcTemplate().queryForObject(
                        "SELECT COUNT(*) FROM kkumz_site WHERE site_slug = ? AND idea_id <> ?",
                        Integer.class, normalized, scopedIdeaId
                );
                availability.put(normalized, count == null || count == 0);
            }
        }
        return toJson(availability);
    }

    @Tool(
            name = "generate_domain_image",
            description = "Generates a high-resolution, tone-matched bespoke domain image via SyncLLM image gateway, stores it in Kkumz asset storage, and returns its real public fileUrl (/api/v1/kkumz/assets/files/...).",
            readOnly = false
    )
    public String generateDomainImage(
            @ToolParam(name = "assetType", required = true, description = "HERO, PRODUCT, ARTICLE, or GALLERY") String assetType,
            @ToolParam(name = "caption", required = true, description = "Short Korean caption describing the image") String caption,
            @ToolParam(name = "visualPrompt", required = true, description = "Detailed English photorealistic commercial photography prompt (no text, no watermark)") String visualPrompt,
            @ToolParam(name = "size", required = false, description = "Optional image dimensions such as 1344x768 or 1024x1024") String size
    ) {
        try {
            Map<String, Object> stored = root.imageGen().generateAndStoreAssetImage(
                    scopedIdeaId,
                    assetType,
                    caption,
                    visualPrompt,
                    (size != null && !size.isBlank()) ? size : "1024x768",
                    "ai-agent"
            );
            return toJson(stored);
        } catch (Exception e) {
            log.warn("[KkumzAgentTools] AI 이미지 생성 도구 실패: {}", e.getMessage());
            return toJson(Map.of("status", "IMAGE_GEN_ERROR", "error", e.getMessage()));
        }
    }

    private boolean isUnsafeZipEntryName(String name) {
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
        int remaining = maxBytes;
        int read;
        while (remaining > 0 && (read = in.read(buf, 0, Math.min(buf.length, remaining))) != -1) {
            out.write(buf, 0, read);
            remaining -= read;
        }
        return out.toByteArray();
    }
}
