package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.security.CanonicalPathValidator;
import com.empasy.sync.kkumz.domain.KkumzDTO.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;
import static com.empasy.sync.kkumz.domain.KkumzJsonAndTextUtils.*;

/**
 * Kkumz 업로드 미디어·로고·문서 자산 관리, 텍스트 추출 및 사이트 프로비저닝 자산 바인딩을 담당하는 협력 컴포넌트입니다.
 */
@Slf4j
@RequiredArgsConstructor
class KkumzAssetSupport {

    private static final Set<String> ALLOWED_UPLOAD_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "webp", "gif", "svg", "avif",
            "pdf", "txt", "md", "csv", "json", "docx", "xlsx", "pptx",
            "html", "htm", "css", "js", "zip"
    );

    private static final Set<String> FORBIDDEN_ARCHIVE_EXTENSIONS = Set.of(
            "exe", "sh", "bat", "cmd", "com", "msi", "dll", "so", "dylib",
            "ps1", "vbs", "jsp", "jspx", "php", "phtml", "asp", "aspx", "cgi", "jar", "class"
    );

    private static final int MAX_ZIP_ENTRY_COUNT = 500;

    private static final java.util.regex.Pattern ZIP_SLIP_PATH_PATTERN =
            java.util.regex.Pattern.compile("(^/|\\x00|:|(^|/)\\.\\.(/|$))");

    private final KkumzService root;

    static void validateUploadExtension(String origName, String ext) {
        String normalizedExt = ext != null ? ext.trim().toLowerCase(Locale.ROOT) : "";
        if (normalizedExt.isEmpty() || !ALLOWED_UPLOAD_EXTENSIONS.contains(normalizedExt)) {
            throw new IllegalArgumentException("보안 정책상 허용되지 않는 파일 형식입니다: " + (origName != null ? origName : normalizedExt));
        }
    }

    static void validateUploadedZipArchive(byte[] bytes, String origName) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("업로드된 ZIP 압축 파일이 비어 있습니다: " + origName);
        }
        int entryCount = 0;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > MAX_ZIP_ENTRY_COUNT) {
                    throw new IllegalArgumentException("압축 파일 내 항목 수가 허용 한도(" + MAX_ZIP_ENTRY_COUNT + "개)를 초과했습니다.");
                }
                String entryName = entry.getName();
                if (entryName == null || entryName.isBlank()) {
                    continue;
                }
                String normalizedPath = entryName.replace('\\', '/');
                if (ZIP_SLIP_PATH_PATTERN.matcher(normalizedPath).find()) {
                    throw new IllegalArgumentException("허용되지 않는 경로 탐색(Zip-Slip) 항목이 포함된 압축 파일입니다: " + entryName);
                }
                if (!entry.isDirectory()) {
                    String innerExt = extractExtension(normalizedPath);
                    if (!innerExt.isEmpty() && FORBIDDEN_ARCHIVE_EXTENSIONS.contains(innerExt)) {
                        throw new IllegalArgumentException("압축 파일 내에 실행 가능하거나 금지된 파일이 포함되어 있습니다: " + entryName);
                    }
                }
                zis.closeEntry();
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (IOException e) {
            throw new IllegalArgumentException("유효한 ZIP 압축 파일이 아닙니다: " + origName, e);
        }
    }

    static byte[] sanitizeUploadedSvgBytes(byte[] rawBytes) {
        if (rawBytes == null || rawBytes.length == 0) {
            return rawBytes;
        }
        String rawSvg = new String(rawBytes, StandardCharsets.UTF_8);
        String sanitized = sanitizeSvgMarkup(rawSvg);
        return sanitized.getBytes(StandardCharsets.UTF_8);
    }

    List<Map<String, Object>> listIdeaAssets(String ideaId) {
        root.accessMeta().assertIdeaReadable(ideaId);
        return listIdeaAssetsInternal(ideaId);
    }

    List<Map<String, Object>> listIdeaAssetsInternal(String ideaId) {
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id,
                       idea_id AS "ideaId",
                       asset_type AS "assetType",
                       original_name AS "originalName",
                       stored_name AS "storedName",
                       file_url AS "fileUrl",
                       mime_type AS "mimeType",
                       file_size AS "fileSize",
                       caption,
                       extracted_text AS "extractedText",
                       sort_no AS "sortNo",
                       uploaded_by AS "uploadedBy",
                       created_at AS "createdAt"
                FROM kkumz_idea_asset
                WHERE idea_id = ?
                ORDER BY sort_no ASC, created_at ASC
                """, ideaId);
        for (Map<String, Object> row : rows) {
            String mime = String.valueOf(row.getOrDefault("mimeType", "")).toLowerCase(Locale.ROOT);
            String orig = String.valueOf(row.getOrDefault("originalName", "")).toLowerCase(Locale.ROOT);
            boolean isImg = mime.startsWith("image/")
                    || orig.matches(".*\\.(jpg|jpeg|png|webp|gif|svg|avif)$");
            row.put("isImage", isImg);
            String ext = extractExtension(orig);
            row.put("fileExt", ext);
            String fUrl = String.valueOf(row.getOrDefault("fileUrl", ""));
            row.put("downloadUrl", fUrl.isBlank() ? "" : (fUrl + "?download=true"));
        }
        return rows;
    }

    Map<String, Object> uploadIdeaAssets(
            String ideaId,
            List<MultipartFile> files,
            MultipartFile singleFile,
            String assetType,
            String caption,
            Boolean applyToPrompt,
            String uploadedBy
    ) {
        root.accessMeta().assertIdeaEditable(ideaId);
        Map<String, Object> idea = root.ideaSpec().getIdeaDetail(ideaId);
        List<MultipartFile> allFiles = new ArrayList<>();
        if (files != null) {
            for (MultipartFile f : files) {
                if (f != null && !f.isEmpty()) {
                    allFiles.add(f);
                }
            }
        }
        if (singleFile != null && !singleFile.isEmpty()) {
            allFiles.add(singleFile);
        }
        if (allFiles.isEmpty()) {
            throw new IllegalArgumentException("업로드할 파일이 선택되지 않았습니다.");
        }

        Path uploadRoot = resolveUploadDir();
        try {
            Files.createDirectories(uploadRoot);
        } catch (IOException e) {
            throw new IllegalStateException("업로드 저장소 디렉터리를 생성할 수 없습니다: " + e.getMessage(), e);
        }

        Integer currentMaxSort = root.jdbcTemplate().queryForObject(
                "SELECT COALESCE(MAX(sort_no), 0) FROM kkumz_idea_asset WHERE idea_id = ?",
                Integer.class, ideaId
        );
        int sortSeq = (currentMaxSort != null ? currentMaxSort : 0);
        String actor = (uploadedBy != null && !uploadedBy.isBlank())
                ? uploadedBy.trim()
                : String.valueOf(idea.getOrDefault("authorUsername", "admin"));

        List<String> extractedSnippets = new ArrayList<>();
        List<Map<String, Object>> uploadedAssets = new ArrayList<>();

        for (MultipartFile mf : allFiles) {
            sortSeq++;
            String origName = mf.getOriginalFilename() != null && !mf.getOriginalFilename().isBlank()
                    ? Paths.get(mf.getOriginalFilename()).getFileName().toString()
                    : "asset-" + sortSeq;
            String ext = extractExtension(origName);
            validateUploadExtension(origName, ext);
            String mimeType = resolveMimeType(mf.getContentType(), ext);
            String assetId = "ast-" + UUID.randomUUID().toString().substring(0, 8);
            String storedName = ideaId + "-" + assetId + (ext.isEmpty() ? "" : "." + ext);

            byte[] bytes;
            try {
                bytes = mf.getBytes();
                if ("zip".equalsIgnoreCase(ext)) {
                    validateUploadedZipArchive(bytes, origName);
                } else if ("svg".equalsIgnoreCase(ext)) {
                    bytes = sanitizeUploadedSvgBytes(bytes);
                }
                KkumzObjectStorageAdapter storage = root.objectStorage();
                if (storage != null) {
                    storage.store(uploadRoot, storedName, bytes, mimeType);
                } else {
                    Path targetPath = CanonicalPathValidator.resolveSafePath(uploadRoot, storedName);
                    Files.write(targetPath, bytes);
                }
            } catch (IllegalArgumentException e) {
                throw e;
            } catch (IOException e) {
                throw new IllegalStateException("파일 저장 중 오류가 발생했습니다 (" + origName + "): " + e.getMessage(), e);
            }

            AssetClassificationResult classification = resolveAssetTypeViaAiOrFormat(assetType, origName, ext, mimeType, caption, bytes, idea);
            String resolvedType = classification.assetType();

            String prefix = root.storagePublicPrefix() != null && !root.storagePublicPrefix().isBlank()
                    ? root.storagePublicPrefix().replaceAll("/+$", "")
                    : "/api/v1/kkumz/assets/files";
            String fileUrl = prefix + "/" + storedName;
            String resolvedCaption = (caption != null && !caption.isBlank())
                    ? caption.trim()
                    : (classification.caption() != null && !classification.caption().isBlank()
                    ? classification.caption()
                    : stripExtension(origName));

            String extractedText = null;
            if ("HTML_TEMPLATE".equalsIgnoreCase(resolvedType)) {
                extractedText = "HTML/CSS/ZIP 디자인 원본 파일 보존됨 (" + origName + ", " + bytes.length + " bytes)";
            } else if ("DOC".equalsIgnoreCase(resolvedType) || isTextOrDocumentFile(ext, mimeType)) {
                extractedText = extractDocumentText(bytes, ext, mimeType);
                if (extractedText != null && !extractedText.isBlank()) {
                    extractedSnippets.add("[" + origName + "]\n" + extractedText);
                }
            }

            root.jdbcTemplate().update("""
                    INSERT INTO kkumz_idea_asset (
                        id, idea_id, asset_type, original_name, stored_name, file_url,
                        mime_type, file_size, caption, extracted_text, sort_no, uploaded_by, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                    """,
                    assetId, ideaId, resolvedType, origName, storedName, fileUrl,
                    mimeType, (long) bytes.length, resolvedCaption, extractedText, sortSeq, actor
            );

            if ("LOGO".equalsIgnoreCase(resolvedType)) {
                registerUploadedLogoCandidate(ideaId, resolvedCaption, fileUrl, bytes, ext, mimeType);
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", assetId);
            item.put("ideaId", ideaId);
            item.put("assetType", resolvedType);
            item.put("originalName", origName);
            item.put("storedName", storedName);
            item.put("fileUrl", fileUrl);
            item.put("downloadUrl", fileUrl + "?download=true");
            item.put("fileExt", ext);
            item.put("mimeType", mimeType);
            item.put("fileSize", (long) bytes.length);
            item.put("caption", resolvedCaption);
            item.put("extractedText", extractedText);
            item.put("sortNo", sortSeq);
            uploadedAssets.add(item);
        }

        if (Boolean.TRUE.equals(applyToPrompt) && !extractedSnippets.isEmpty()) {
            appendExtractedTextToIdeaPrompt(ideaId, String.join("\n\n", extractedSnippets));
        }

        syncIdeaAssetsToDeployedSiteIfPresent(ideaId);

        Map<String, Object> detail = root.ideaSpec().getIdeaDetail(ideaId);
        detail.put("uploadedAssets", uploadedAssets);
        return detail;
    }

    Map<String, Object> updateIdeaAsset(String ideaId, String assetId, UpdateIdeaAssetRequest req) {
        root.accessMeta().assertIdeaEditable(ideaId);
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id, original_name AS "originalName", stored_name AS "storedName",
                       file_url AS "fileUrl", mime_type AS "mimeType", caption, asset_type AS "assetType"
                FROM kkumz_idea_asset
                WHERE id = ? AND idea_id = ?
                """, assetId, ideaId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("수정할 업로드 자산을 찾을 수 없습니다: " + assetId);
        }
        Map<String, Object> existing = rows.get(0);
        String newType = (req != null && req.getAssetType() != null && !req.getAssetType().isBlank())
                ? req.getAssetType().trim().toUpperCase(Locale.ROOT)
                : String.valueOf(existing.get("assetType"));
        String newCaption = (req != null && req.getCaption() != null)
                ? req.getCaption().trim()
                : String.valueOf(existing.getOrDefault("caption", ""));

        if (req != null && req.getSortNo() != null) {
            root.jdbcTemplate().update("""
                    UPDATE kkumz_idea_asset
                    SET asset_type = ?, caption = ?, sort_no = ?
                    WHERE id = ? AND idea_id = ?
                    """, newType, newCaption, req.getSortNo(), assetId, ideaId);
        } else {
            root.jdbcTemplate().update("""
                    UPDATE kkumz_idea_asset
                    SET asset_type = ?, caption = ?
                    WHERE id = ? AND idea_id = ?
                    """, newType, newCaption, assetId, ideaId);
        }

        if ("LOGO".equalsIgnoreCase(newType)) {
            String storedName = String.valueOf(existing.get("storedName"));
            String origName = String.valueOf(existing.get("originalName"));
            String fileUrl = String.valueOf(existing.get("fileUrl"));
            String mimeType = String.valueOf(existing.get("mimeType"));
            byte[] bytes = new byte[0];
            try {
                KkumzObjectStorageAdapter storage = root.objectStorage();
                if (storage != null) {
                    bytes = storage.load(resolveUploadDir(), storedName).orElse(new byte[0]);
                } else {
                    Path p = CanonicalPathValidator.resolveSafePath(resolveUploadDir(), storedName);
                    if (Files.exists(p)) {
                        bytes = Files.readAllBytes(p);
                    }
                }
            } catch (IOException ignored) {
            }
            registerUploadedLogoCandidate(ideaId, newCaption.isBlank() ? stripExtension(origName) : newCaption,
                    fileUrl, bytes, extractExtension(origName), mimeType);
        }

        syncIdeaAssetsToDeployedSiteIfPresent(ideaId);
        return root.ideaSpec().getIdeaDetail(ideaId);
    }

    Map<String, Object> deleteIdeaAsset(String ideaId, String assetId) {
        root.accessMeta().assertIdeaEditable(ideaId);
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList(
                "SELECT stored_name AS \"storedName\" FROM kkumz_idea_asset WHERE id = ? AND idea_id = ?",
                assetId, ideaId
        );
        if (!rows.isEmpty()) {
            String storedName = String.valueOf(rows.get(0).get("storedName"));
            try {
                KkumzObjectStorageAdapter storage = root.objectStorage();
                if (storage != null) {
                    storage.delete(resolveUploadDir(), storedName);
                } else {
                    Files.deleteIfExists(resolveUploadDir().resolve(storedName));
                }
            } catch (IOException e) {
                log.warn("저장 파일 삭제 경고 ({}): {}", storedName, e.getMessage());
            }
        }
        root.jdbcTemplate().update("DELETE FROM kkumz_idea_asset WHERE id = ? AND idea_id = ?", assetId, ideaId);
        syncIdeaAssetsToDeployedSiteIfPresent(ideaId);
        return root.ideaSpec().getIdeaDetail(ideaId);
    }

    Map<String, Object> applyAssetToPrompt(String ideaId, String assetId) {
        root.accessMeta().assertIdeaEditable(ideaId);
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT original_name AS "originalName", caption, extracted_text AS "extractedText"
                FROM kkumz_idea_asset
                WHERE id = ? AND idea_id = ?
                """, assetId, ideaId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("대상 자산을 찾을 수 없습니다: " + assetId);
        }
        Map<String, Object> asset = rows.get(0);
        String origName = String.valueOf(asset.get("originalName"));
        String extracted = asset.get("extractedText") != null ? String.valueOf(asset.get("extractedText")).trim() : "";
        String caption = asset.get("caption") != null ? String.valueOf(asset.get("caption")).trim() : "";
        String snippet = !extracted.isBlank()
                ? "[첨부자료: " + origName + "]\n" + extracted
                : "[첨부자료: " + origName + "] " + caption;
        appendExtractedTextToIdeaPrompt(ideaId, snippet);
        return root.ideaSpec().getIdeaDetail(ideaId);
    }

    Map<String, Object> uploadCustomBrandLogo(String ideaId, MultipartFile file, String styleName) {
        root.accessMeta().assertIdeaEditable(ideaId);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("업로드할 로고 파일이 비어 있습니다.");
        }
        String label = (styleName != null && !styleName.isBlank()) ? styleName.trim() : null;
        return uploadIdeaAssets(ideaId, List.of(file), null, "LOGO", label, false, null);
    }

    StoredAssetPayload loadStoredAssetFile(String storedName) {
        if (storedName == null || storedName.isBlank()) {
            throw new IllegalArgumentException("유효하지 않은 파일 식별자입니다.");
        }
        byte[] bytes;
        try {
            KkumzObjectStorageAdapter storage = root.objectStorage();
            if (storage != null) {
                bytes = storage.load(resolveUploadDir(), storedName.trim())
                        .orElseThrow(() -> new IllegalArgumentException("요청한 업로드 파일이 존재하지 않습니다: " + storedName));
            } else {
                Path filePath = CanonicalPathValidator.resolveSafePath(resolveUploadDir(), storedName.trim());
                if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                    throw new IllegalArgumentException("요청한 업로드 파일이 존재하지 않습니다: " + storedName);
                }
                bytes = Files.readAllBytes(filePath);
            }
            List<Map<String, Object>> meta = root.jdbcTemplate().queryForList(
                    "SELECT original_name AS \"originalName\", mime_type AS \"mimeType\" FROM kkumz_idea_asset WHERE stored_name = ? LIMIT 1",
                    storedName
            );
            String origName = !meta.isEmpty() && meta.get(0).get("originalName") != null
                    ? String.valueOf(meta.get(0).get("originalName"))
                    : storedName;
            String mimeType = !meta.isEmpty() && meta.get(0).get("mimeType") != null
                    ? String.valueOf(meta.get(0).get("mimeType"))
                    : resolveMimeType(null, extractExtension(storedName));
            return StoredAssetPayload.builder()
                    .bytes(bytes)
                    .mimeType(mimeType)
                    .originalName(origName)
                    .build();
        } catch (SecurityException se) {
            throw new IllegalArgumentException("유효하지 않은 파일 경로입니다.");
        } catch (IOException e) {
            throw new IllegalStateException("업로드 파일을 읽는 중 오류가 발생했습니다: " + e.getMessage(), e);
        }
    }

    Path resolveUploadDir() {
        String configured = (root.storageUploadDir() != null && !root.storageUploadDir().isBlank())
                ? root.storageUploadDir().trim()
                : "uploads/kkumz";
        return Paths.get(configured).toAbsolutePath().normalize();
    }

    private void appendExtractedTextToIdeaPrompt(String ideaId, String snippet) {
        if (snippet == null || snippet.isBlank()) {
            return;
        }
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList(
                "SELECT prompt_text AS \"promptText\" FROM kkumz_idea WHERE id = ?",
                ideaId
        );
        if (rows.isEmpty()) {
            return;
        }
        String currentPrompt = rows.get(0).get("promptText") != null ? String.valueOf(rows.get(0).get("promptText")).trim() : "";
        if (currentPrompt.contains(snippet.trim())) {
            return;
        }
        String updated = currentPrompt.isEmpty()
                ? snippet.trim()
                : currentPrompt + "\n\n[업로드 자료 참고 내용]\n" + snippet.trim();
        root.jdbcTemplate().update(
                "UPDATE kkumz_idea SET prompt_text = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                updated, ideaId
        );
    }

    private void registerUploadedLogoCandidate(
            String ideaId,
            String label,
            String fileUrl,
            byte[] bytes,
            String ext,
            String mimeType
    ) {
        String svgCode;
        if ("svg".equalsIgnoreCase(ext) && bytes != null && bytes.length > 0) {
            String rawSvg = new String(bytes, StandardCharsets.UTF_8).trim();
            int svgIdx = rawSvg.indexOf("<svg");
            svgCode = sanitizeSvgMarkup(svgIdx >= 0 ? rawSvg.substring(svgIdx) : rawSvg);
        } else {
            svgCode = "<svg viewBox=\"0 0 185 40\" xmlns=\"http://www.w3.org/2000/svg\">"
                    + "<image href=\"" + escapeXml(fileUrl) + "\" x=\"0\" y=\"0\" width=\"185\" height=\"40\" preserveAspectRatio=\"xMinYMid meet\"/>"
                    + "</svg>";
        }

        List<Map<String, Object>> existingLogos = root.jdbcTemplate().queryForList(
                """
                SELECT COALESCE(
                         (SELECT l.color_palette_json::text FROM kkumz_logo_suggestion l WHERE l.idea_id = i.id ORDER BY l.is_selected DESC, l.created_at ASC LIMIT 1),
                         NULLIF(i.design_tokens_json::text, '{}'),
                         (SELECT l2.color_palette_json::text FROM kkumz_logo_suggestion l2 ORDER BY l2.is_selected DESC, l2.created_at ASC LIMIT 1),
                         '{}'
                       ) AS "palette",
                       COALESCE(
                         (SELECT l.typography_json::text FROM kkumz_logo_suggestion l WHERE l.idea_id = i.id ORDER BY l.is_selected DESC, l.created_at ASC LIMIT 1),
                         (SELECT l2.typography_json::text FROM kkumz_logo_suggestion l2 ORDER BY l2.is_selected DESC, l2.created_at ASC LIMIT 1),
                         '{}'
                       ) AS "typo"
                FROM kkumz_idea i
                WHERE i.id = ?
                """,
                ideaId
        );
        String paletteJson = !existingLogos.isEmpty() && existingLogos.get(0).get("palette") != null
                ? String.valueOf(existingLogos.get(0).get("palette"))
                : "{}";
        String typoJson = !existingLogos.isEmpty() && existingLogos.get(0).get("typo") != null
                ? String.valueOf(existingLogos.get(0).get("typo"))
                : "{}";

        root.jdbcTemplate().update("UPDATE kkumz_logo_suggestion SET is_selected = FALSE WHERE idea_id = ?", ideaId);
        String logoId = "logo-up-" + UUID.randomUUID().toString().substring(0, 8);
        String styleName = (label != null && !label.isBlank()) ? "업로드 로고 · " + label : "업로드 보유 로고";

        root.jdbcTemplate().update("""
                INSERT INTO kkumz_logo_suggestion (
                    id, idea_id, style_name, svg_code, color_palette_json, typography_json, tags_json, is_selected, created_at
                ) VALUES (?, ?, ?, ?, ?::jsonb, ?::jsonb, '["보유로고","직접업로드"]'::jsonb, TRUE, CURRENT_TIMESTAMP)
                """,
                logoId, ideaId, styleName, svgCode, paletteJson, typoJson
        );

        root.jdbcTemplate().update("""
                UPDATE kkumz_idea
                SET selected_logo_svg = ?,
                    design_tokens_json = CASE
                        WHEN design_tokens_json = '{}'::jsonb THEN ?::jsonb
                        ELSE design_tokens_json
                    END,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                svgCode, paletteJson, ideaId
        );
    }

    String buildPromptWithAssetContext(String basePrompt, List<Map<String, Object>> assets) {
        if (assets == null || assets.isEmpty()) {
            return basePrompt;
        }
        StringBuilder sb = new StringBuilder(basePrompt != null ? basePrompt : "");
        List<String> mediaCaptions = new ArrayList<>();
        List<String> docTexts = new ArrayList<>();
        for (Map<String, Object> a : assets) {
            String type = String.valueOf(a.getOrDefault("assetType", ""));
            String cap = a.get("caption") != null ? String.valueOf(a.get("caption")).trim() : "";
            String orig = String.valueOf(a.getOrDefault("originalName", ""));
            String extText = a.get("extractedText") != null ? String.valueOf(a.get("extractedText")).trim() : "";
            if (!extText.isBlank()) {
                docTexts.add("- " + orig + ": " + (extText.length() > 800 ? extText.substring(0, 800) : extText));
            } else if (!cap.isBlank()) {
                mediaCaptions.add("- [" + type + "] " + cap + " (" + orig + ")");
            }
        }
        if (!mediaCaptions.isEmpty()) {
            sb.append("\n\n[업로드된 미디어 자산 목록]\n").append(String.join("\n", mediaCaptions));
        }
        if (!docTexts.isEmpty()) {
            sb.append("\n\n[업로드된 참고 문서 텍스트]\n").append(String.join("\n", docTexts));
        }
        return sb.toString();
    }

    void applyUploadedAssetsToSiteProvisioning(
            String ideaId,
            String brandName,
            Map<String, Object> layoutSchema,
            Long shopSiteId,
            Long cmsSiteId
    ) {
        List<Map<String, Object>> assets = listIdeaAssetsInternal(ideaId);
        if (assets.isEmpty()) {
            return;
        }

        Map<String, Object> heroAsset = null;
        List<Map<String, Object>> productAssets = new ArrayList<>();
        List<Map<String, Object>> articleAssets = new ArrayList<>();
        List<Map<String, Object>> galleryAssets = new ArrayList<>();
        List<Map<String, Object>> docAssets = new ArrayList<>();

        for (Map<String, Object> a : assets) {
            String type = String.valueOf(a.getOrDefault("assetType", "GALLERY")).toUpperCase(Locale.ROOT);
            boolean isImage = Boolean.TRUE.equals(a.get("isImage"));
            switch (type) {
                case "HERO" -> {
                    if (heroAsset == null && isImage) {
                        heroAsset = a;
                    }
                    if (isImage) {
                        galleryAssets.add(a);
                    }
                }
                case "PRODUCT" -> {
                    if (isImage) {
                        productAssets.add(a);
                        galleryAssets.add(a);
                    }
                }
                case "ARTICLE" -> {
                    if (isImage) {
                        articleAssets.add(a);
                        galleryAssets.add(a);
                    }
                }
                case "GALLERY" -> {
                    if (isImage) {
                        galleryAssets.add(a);
                    }
                }
                case "DOC" -> docAssets.add(a);
                case "DESIGN_MOCKUP", "HTML_TEMPLATE", "LOGO" -> {
                    // 디자인 시안·HTML 원본·로고는 일반 포토 갤러리나 히어로 사진으로 오배치하지 않음
                }
                default -> {
                    if (isImage) {
                        galleryAssets.add(a);
                    }
                }
            }
        }

        if (heroAsset == null && !galleryAssets.isEmpty()) {
            heroAsset = galleryAssets.get(0);
        }

        if (heroAsset != null) {
            String heroUrl = String.valueOf(heroAsset.get("fileUrl"));
            String heroCap = heroAsset.get("caption") != null ? String.valueOf(heroAsset.get("caption")) : brandName;
            layoutSchema.put("heroBannerImage", heroUrl);
            layoutSchema.put("heroBannerCaption", Map.of(
                    "title", heroCap,
                    "sub", String.valueOf(heroAsset.getOrDefault("originalName", ""))
            ));
        }

        if (!galleryAssets.isEmpty()) {
            List<Map<String, Object>> galleryList = new ArrayList<>();
            for (Map<String, Object> g : galleryAssets) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", g.get("id"));
                item.put("fileUrl", g.get("fileUrl"));
                item.put("url", g.get("fileUrl"));
                item.put("originalName", g.get("originalName"));
                item.put("caption", g.get("caption") != null ? g.get("caption") : g.get("originalName"));
                item.put("assetType", g.get("assetType"));
                galleryList.add(item);
            }
            layoutSchema.put("galleryImages", galleryList);
            layoutSchema.put("showPhotoGallery", true);
        }

        if (!docAssets.isEmpty()) {
            List<Map<String, Object>> docList = new ArrayList<>();
            for (Map<String, Object> d : docAssets) {
                String fUrl = String.valueOf(d.get("fileUrl"));
                String origName = String.valueOf(d.getOrDefault("originalName", ""));
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", d.get("id"));
                item.put("fileUrl", fUrl);
                item.put("url", fUrl);
                item.put("downloadUrl", fUrl + (fUrl.contains("?") ? "&download=true" : "?download=true"));
                item.put("originalName", origName);
                item.put("name", origName);
                item.put("fileExt", extractExtension(origName));
                item.put("caption", d.get("caption") != null ? d.get("caption") : origName);
                item.put("fileSize", d.get("fileSize"));
                docList.add(item);
            }
            layoutSchema.put("downloadableDocs", docList);
        }

        if (!productAssets.isEmpty()) {
            List<Map<String, Object>> customProducts = new ArrayList<>();
            int idx = 1;
            for (Map<String, Object> pa : productAssets) {
                String prodName = pa.get("caption") != null && !String.valueOf(pa.get("caption")).isBlank()
                        ? String.valueOf(pa.get("caption"))
                        : stripExtension(String.valueOf(pa.get("originalName")));
                String picUrl = String.valueOf(pa.get("fileUrl"));
                Long prodId = (long) (90000 + idx);

                Map<String, Object> prodMap = new LinkedHashMap<>();
                prodMap.put("id", prodId);
                prodMap.put("name", prodName);
                prodMap.put("pic", picUrl);
                prodMap.put("price", 0);
                prodMap.put("promotionPrice", 0);
                prodMap.put("subTitle", prodName);
                prodMap.put("stock", 50);
                prodMap.put("unit", "건");
                prodMap.put("brandName", brandName);
                prodMap.put("productCategoryName", brandName);
                customProducts.add(prodMap);
                idx++;
            }
            layoutSchema.put("customProducts", customProducts);
        }

        if (!articleAssets.isEmpty()) {
            List<Map<String, Object>> customArticles = new ArrayList<>();
            int idx = 1;
            for (Map<String, Object> aa : articleAssets) {
                String artTitle = aa.get("caption") != null && !String.valueOf(aa.get("caption")).isBlank()
                        ? String.valueOf(aa.get("caption"))
                        : stripExtension(String.valueOf(aa.get("originalName")));
                String coverUrl = String.valueOf(aa.get("fileUrl"));
                Long artId = (long) (80000 + idx);

                Map<String, Object> artMap = new LinkedHashMap<>();
                artMap.put("id", artId);
                artMap.put("title", artTitle);
                artMap.put("description", artTitle);
                artMap.put("summary", artTitle);
                artMap.put("cover", coverUrl);
                artMap.put("thumbnailUrl", coverUrl);
                artMap.put("author", brandName);
                artMap.put("categoryName", brandName);
                customArticles.add(artMap);
                idx++;
            }
            layoutSchema.put("customArticles", customArticles);
        }
    }

    void syncIdeaAssetsToDeployedSiteIfPresent(String ideaId) {
        List<Map<String, Object>> sites = root.jdbcTemplate().queryForList(
                "SELECT id, site_name AS \"siteName\", active_version AS \"activeVersion\", shop_site_id AS \"shopSiteId\", cms_site_id AS \"cmsSiteId\" FROM kkumz_site WHERE idea_id = ? ORDER BY created_at DESC LIMIT 1",
                ideaId
        );
        if (sites.isEmpty()) {
            return;
        }
        Map<String, Object> site = sites.get(0);
        String siteId = String.valueOf(site.get("id"));
        String siteName = String.valueOf(site.get("siteName"));
        int activeVer = ((Number) site.get("activeVersion")).intValue();
        Long shopSiteId = site.get("shopSiteId") != null ? ((Number) site.get("shopSiteId")).longValue() : null;
        Long cmsSiteId = site.get("cmsSiteId") != null ? ((Number) site.get("cmsSiteId")).longValue() : null;

        Map<String, Object> latestRel = root.accessMeta().getLatestRelease(siteId, activeVer);
        Map<String, Object> layoutSchema = new LinkedHashMap<>(parseJsonObject(String.valueOf(latestRel.get("layoutSchemaJson"))));

        applyUploadedAssetsToSiteProvisioning(ideaId, siteName, layoutSchema, shopSiteId, cmsSiteId);

        root.jdbcTemplate().update(
                "UPDATE kkumz_site_release SET layout_schema_json = ?::jsonb WHERE id = ?",
                toJson(layoutSchema), latestRel.get("id")
        );
    }

    List<Map<String, Object>> resolveGalleryAssets(Map<String, Object> layoutSchema, List<Map<String, Object>> ideaAssets) {
        if (layoutSchema != null && layoutSchema.get("galleryImages") instanceof List<?> gl && !gl.isEmpty()) {
            List<Map<String, Object>> list = new ArrayList<>();
            for (Object o : gl) {
                if (o instanceof Map<?, ?> m) {
                    Map<String, Object> copy = new LinkedHashMap<>();
                    m.forEach((k, v) -> copy.put(String.valueOf(k), v));
                    if (!copy.containsKey("fileUrl") && copy.get("url") != null) {
                        copy.put("fileUrl", copy.get("url"));
                    }
                    if (!copy.containsKey("url") && copy.get("fileUrl") != null) {
                        copy.put("url", copy.get("fileUrl"));
                    }
                    list.add(copy);
                }
            }
            if (!list.isEmpty()) {
                return list;
            }
        }
        List<Map<String, Object>> fromAssets = new ArrayList<>();
        if (ideaAssets != null) {
            for (Map<String, Object> a : ideaAssets) {
                String type = String.valueOf(a.getOrDefault("assetType", ""));
                if (Boolean.TRUE.equals(a.get("isImage"))
                        && !"LOGO".equalsIgnoreCase(type)
                        && !"DESIGN_MOCKUP".equalsIgnoreCase(type)) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", a.get("id"));
                    item.put("fileUrl", a.get("fileUrl"));
                    item.put("url", a.get("fileUrl"));
                    item.put("originalName", a.get("originalName"));
                    item.put("caption", a.get("caption") != null ? a.get("caption") : a.get("originalName"));
                    item.put("assetType", type);
                    fromAssets.add(item);
                }
            }
        }
        return fromAssets;
    }

    List<Map<String, Object>> resolveDocumentAssets(Map<String, Object> layoutSchema, List<Map<String, Object>> ideaAssets) {
        if (layoutSchema != null && layoutSchema.get("downloadableDocs") instanceof List<?> dl && !dl.isEmpty()) {
            List<Map<String, Object>> list = new ArrayList<>();
            for (Object o : dl) {
                if (o instanceof Map<?, ?> m) {
                    Map<String, Object> copy = new LinkedHashMap<>();
                    m.forEach((k, v) -> copy.put(String.valueOf(k), v));
                    if (!copy.containsKey("fileUrl") && copy.get("url") != null) {
                        copy.put("fileUrl", copy.get("url"));
                    }
                    if (!copy.containsKey("originalName") && copy.get("name") != null) {
                        copy.put("originalName", copy.get("name"));
                    }
                    if (!copy.containsKey("downloadUrl") && copy.get("fileUrl") != null) {
                        String fUrl = String.valueOf(copy.get("fileUrl"));
                        copy.put("downloadUrl", fUrl + (fUrl.contains("?") ? "&download=true" : "?download=true"));
                    }
                    list.add(copy);
                }
            }
            if (!list.isEmpty()) {
                return list;
            }
        }
        List<Map<String, Object>> fromAssets = new ArrayList<>();
        if (ideaAssets != null) {
            for (Map<String, Object> a : ideaAssets) {
                if ("DOC".equalsIgnoreCase(String.valueOf(a.getOrDefault("assetType", "")))) {
                    String fUrl = String.valueOf(a.get("fileUrl"));
                    String origName = String.valueOf(a.getOrDefault("originalName", ""));
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", a.get("id"));
                    item.put("fileUrl", fUrl);
                    item.put("url", fUrl);
                    item.put("downloadUrl", fUrl + (fUrl.contains("?") ? "&download=true" : "?download=true"));
                    item.put("originalName", origName);
                    item.put("name", origName);
                    item.put("fileExt", extractExtension(origName));
                    item.put("caption", a.get("caption") != null ? a.get("caption") : origName);
                    item.put("fileSize", a.get("fileSize"));
                    fromAssets.add(item);
                }
            }
        }
        return fromAssets;
    }

    String buildConciergeQuestionWithContext(String question, String ideaId, Map<String, Object> runtime) {
        StringBuilder ctx = new StringBuilder();
        if (runtime != null) {
            appendConciergeRuntimeContext(ctx, runtime);
        }
        List<Map<String, Object>> assets = ideaId != null && !ideaId.isBlank()
                ? listIdeaAssetsInternal(ideaId)
                : List.of();
        for (Map<String, Object> a : assets) {
            if (a.get("extractedText") != null && !String.valueOf(a.get("extractedText")).isBlank()) {
                ctx.append("[참고문서 ").append(a.get("originalName")).append("] ")
                        .append(a.get("extractedText")).append("\n");
            }
        }
        if (ctx.isEmpty()) {
            return question;
        }
        String trimmedCtx = ctx.toString().trim();
        if (trimmedCtx.length() > 4800) {
            trimmedCtx = trimmedCtx.substring(0, 4800) + "...";
        }
        return question + "\n\n[실시간 브랜드·상품·운영 정보]\n" + trimmedCtx;
    }

    private static String mapStr(Map<?, ?> map, String key) {
        if (map == null || key == null) {
            return "";
        }
        Object v = map.get(key);
        return v != null ? String.valueOf(v).trim() : "";
    }

    private static String mapStr(Map<?, ?> map, String primaryKey, String fallbackKey) {
        String primary = mapStr(map, primaryKey);
        return !primary.isEmpty() ? primary : mapStr(map, fallbackKey);
    }

    static void appendConciergeRuntimeContext(StringBuilder ctx, Map<String, Object> runtime) {
        Object rawProducts = runtime.get("products");
        if (rawProducts instanceof List<?> products && !products.isEmpty()) {
            ctx.append("## 판매 상품 및 가격 목록 (총 ").append(products.size()).append("종)\n");
            int limit = Math.min(products.size(), 12);
            for (int i = 0; i < limit; i++) {
                if (!(products.get(i) instanceof Map<?, ?> p)) {
                    continue;
                }
                String name = mapStr(p, "name");
                if (name.isEmpty()) {
                    continue;
                }
                Object price = p.get("price");
                Object promo = p.get("promotionPrice");
                Object stock = p.get("stock");
                String cat = mapStr(p, "productCategoryName");
                String sub = mapStr(p, "subTitle");
                ctx.append("- ").append(name);
                if (!cat.isEmpty()) {
                    ctx.append(" [").append(cat).append("]");
                }
                if (promo instanceof Number pn && pn.longValue() > 0 && price instanceof Number pr && pr.longValue() > pn.longValue()) {
                    ctx.append(": 할인가 ").append(String.format("%,d", pn.longValue()))
                            .append("원 (정가 ").append(String.format("%,d", pr.longValue())).append("원)");
                } else if (price instanceof Number pr && pr.longValue() > 0) {
                    ctx.append(": ").append(String.format("%,d", pr.longValue())).append("원");
                }
                if (stock instanceof Number st) {
                    ctx.append(", 재고 ").append(st.longValue()).append("개");
                }
                if (!sub.isEmpty()) {
                    ctx.append(" — ").append(sub.length() > 100 ? sub.substring(0, 100) : sub);
                }
                ctx.append("\n");
            }
        }

        Object rawArticles = runtime.get("articles");
        if (rawArticles instanceof List<?> articles && !articles.isEmpty()) {
            ctx.append("## 브랜드 저널 및 안내 콘텐츠\n");
            int limit = Math.min(articles.size(), 6);
            for (int i = 0; i < limit; i++) {
                if (!(articles.get(i) instanceof Map<?, ?> art)) {
                    continue;
                }
                String title = mapStr(art, "title");
                String summary = mapStr(art, "summary", "description");
                if (!title.isEmpty()) {
                    ctx.append("- ").append(title);
                    if (!summary.isEmpty()) {
                        ctx.append(": ").append(summary.length() > 120 ? summary.substring(0, 120) : summary);
                    }
                    ctx.append("\n");
                }
            }
        }

        if (runtime.get("featureBlocks") instanceof Map<?, ?> fb) {
            if (fb.get("sessionTimetable") instanceof List<?> sessions && !sessions.isEmpty()) {
                ctx.append("## 정규 세션·일정 안내\n");
                for (Object o : sessions) {
                    if (o instanceof Map<?, ?> s) {
                        ctx.append("- ").append(mapStr(s, "day"))
                                .append(" ").append(mapStr(s, "time"))
                                .append(" ").append(mapStr(s, "title"))
                                .append(" (장소: ").append(mapStr(s, "location"))
                                .append(", 그룹: ").append(mapStr(s, "pace")).append(")\n");
                    }
                }
            }
            if (fb.get("subscriptionTiers") instanceof List<?> tiers && !tiers.isEmpty()) {
                ctx.append("## 정기 구독 요금제\n");
                for (Object o : tiers) {
                    if (o instanceof Map<?, ?> t) {
                        ctx.append("- ").append(mapStr(t, "name"))
                                .append(": ").append(mapStr(t, "price"))
                                .append(" (").append(mapStr(t, "cadence")).append(")\n");
                    }
                }
            }
            if (fb.get("pricingMatrix") instanceof Map<?, ?> pm && pm.get("rows") instanceof List<?> rows && !rows.isEmpty()) {
                ctx.append("## 요금표 안내\n");
                for (Object o : rows) {
                    if (o instanceof Map<?, ?> r) {
                        ctx.append("- ").append(mapStr(r, "item", "name"))
                                .append(": ").append(mapStr(r, "weekday", "price"))
                                .append(" / 주말 ").append(mapStr(r, "weekend")).append("\n");
                    }
                }
            }
            if (fb.get("faqItems") instanceof List<?> faqs && !faqs.isEmpty()) {
                ctx.append("## 자주 묻는 질문(FAQ)\n");
                int limit = Math.min(faqs.size(), 8);
                for (int i = 0; i < limit; i++) {
                    if (faqs.get(i) instanceof Map<?, ?> f) {
                        String q = mapStr(f, "q", "question");
                        String a = mapStr(f, "a", "answer");
                        if (!q.isEmpty()) {
                            ctx.append("- Q: ").append(q).append(" / A: ").append(a).append("\n");
                        }
                    }
                }
            }
            if (fb.get("locationGuide") instanceof Map<?, ?> loc && !loc.isEmpty()) {
                ctx.append("## 오시는 길 및 위치 안내\n");
                if (loc.get("address") != null) {
                    ctx.append("- 주소: ").append(loc.get("address")).append("\n");
                }
                if (loc.get("publicTransit") != null) {
                    ctx.append("- 대중교통: ").append(loc.get("publicTransit")).append("\n");
                }
                if (loc.get("parking") != null) {
                    ctx.append("- 주차: ").append(loc.get("parking")).append("\n");
                }
            }
            if (fb.get("policyRules") instanceof List<?> policies && !policies.isEmpty()) {
                ctx.append("## 배송·환불·이용 정책\n");
                for (Object o : policies) {
                    if (o instanceof Map<?, ?> p) {
                        ctx.append("- ").append(mapStr(p, "title")).append(": ").append(mapStr(p, "desc")).append("\n");
                    } else if (o != null && !String.valueOf(o).isBlank()) {
                        ctx.append("- ").append(o).append("\n");
                    }
                }
            }
        }
    }

    private static final java.util.Set<String> VALID_AI_IMAGE_ASSET_TYPES = java.util.Set.of(
            "DESIGN_MOCKUP", "LOGO", "HERO", "PRODUCT", "ARTICLE", "GALLERY"
    );

    private record AssetClassificationResult(String assetType, String caption) {}

    private AssetClassificationResult resolveAssetTypeViaAiOrFormat(
            String requestedType,
            String origName,
            String ext,
            String mimeType,
            String caption,
            byte[] bytes,
            Map<String, Object> idea
    ) {
        if (requestedType != null && !requestedType.isBlank() && !"AUTO".equalsIgnoreCase(requestedType.trim())) {
            return new AssetClassificationResult(requestedType.trim().toUpperCase(Locale.ROOT), null);
        }
        String formatDefault = classifyAssetTypeByMediaFormat(requestedType, ext, mimeType);
        if (!isRasterImageAsset(ext, mimeType) || "LOGO".equals(formatDefault) || "HTML_TEMPLATE".equals(formatDefault)) {
            return new AssetClassificationResult(formatDefault, null);
        }
        KkumzAiGatewayService aiGateway = root.ensureAiGateway();
        if (aiGateway == null || !aiGateway.isGatewayConfigured()) {
            return new AssetClassificationResult(formatDefault, null);
        }
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("originalName", origName != null ? origName : "");
        vars.put("mimeType", mimeType != null ? mimeType : "");
        vars.put("caption", caption != null ? caption : "");
        vars.put("ideaTitle", idea != null ? String.valueOf(idea.getOrDefault("title", "")) : "");
        vars.put("category", idea != null ? String.valueOf(idea.getOrDefault("category", "")) : "");

        String raw;
        if (bytes != null && bytes.length > 0) {
            raw = aiGateway.executeStagePromptWithImages(
                    "ASSET_CLASSIFY",
                    vars,
                    List.of(KkumzAiGatewayService.ImageInput.builder()
                            .bytes(bytes)
                            .mimeType(mimeType)
                            .label(origName)
                            .build()),
                    java.time.Duration.ofSeconds(45),
                    300
            );
        } else {
            raw = aiGateway.executeStagePrompt("ASSET_CLASSIFY", vars);
        }
        Map<String, Object> parsed = parseJsonObject(raw);
        String candidate = parsed.get("assetType") != null
                ? String.valueOf(parsed.get("assetType")).trim().toUpperCase(Locale.ROOT)
                : "";
        if (!VALID_AI_IMAGE_ASSET_TYPES.contains(candidate)) {
            throw new IllegalStateException("AI 자산 자동 분류 응답이 유효하지 않습니다: " + raw);
        }
        String aiCaption = parsed.get("caption") != null ? String.valueOf(parsed.get("caption")).trim() : null;
        return new AssetClassificationResult(candidate, aiCaption);
    }
}
