package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.common.config.SystemConfigHolder;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 외부 레퍼런스 URL에서 공개 HTML/CSS 구조 신호를 안전하게 수집하는 인프라 전용 컴포넌트입니다.
 *
 * <p>비즈니스 업종·의도 판단을 코드에 하드코딩하지 않고 순수 메타·내비게이션·스타일 토큰 원시 신호만 반환하며,
 * 모든 해석과 전략 수립은 상위 AgentScope AI 에이전트에 위임합니다.
 * 사설망·루프백·링크로컬(클라우드 메타데이터)·리다이렉트 SSRF 공격을 차단합니다.</p>
 */
@Slf4j
class KkumzReferenceUrlFetcher {

    private static final int MAX_REDIRECTS = 3;
    private static final int MAX_BODY_BYTES = 2 * 1024 * 1024;
    private static final int MAX_CSS_FETCH_COUNT = 2;
    private static final int MAX_CSS_BYTES = 256 * 1024;
    private static final Duration FETCH_TIMEOUT = Duration.ofSeconds(7);
    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");
    private static final Set<Integer> REDIRECT_STATUSES = Set.of(301, 302, 303, 307, 308);
    private static final Set<Integer> BLOCKED_STATUSES = Set.of(401, 403, 429);
    private static final List<String> RESTRICTED_HOST_SUFFIXES = List.of(".localhost", ".local", ".internal", ".corp");

    private static final Pattern TITLE_PATTERN = Pattern.compile("(?is)<title[^>]*>(.*?)</title>");
    private static final Pattern META_TAG_PATTERN = Pattern.compile("(?is)<meta\\s+([^>]+)>");
    private static final Pattern LINK_STYLESHEET_PATTERN = Pattern.compile("(?is)<link\\s+([^>]*rel\\s*=\\s*['\"]?stylesheet['\"]?[^>]*)>");
    private static final Pattern STYLE_BLOCK_PATTERN = Pattern.compile("(?is)<style[^>]*>(.*?)</style>");
    private static final Pattern NAV_HEADER_PATTERN = Pattern.compile("(?is)<(?:nav|header)\\b[^>]*>(.*?)</(?:nav|header)>");
    private static final Pattern ANCHOR_TEXT_PATTERN = Pattern.compile("(?is)<a\\b[^>]*>(.*?)</a>");
    private static final Pattern HEADING_PATTERN = Pattern.compile("(?is)<h[1-3]\\b[^>]*>(.*?)</h[1-3]>");
    private static final Pattern JSON_LD_PATTERN = Pattern.compile("(?is)<script\\b[^>]*type\\s*=\\s*['\"]application/ld\\+json['\"][^>]*>(.*?)</script>");
    private static final Pattern FORM_PATTERN = Pattern.compile("(?is)<form\\b[^>]*>");
    private static final Pattern INPUT_ATTR_PATTERN = Pattern.compile("(?is)<(?:input|textarea|select)\\b([^>]*)>");
    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{3})\\b");
    private static final Pattern FONT_FAMILY_PATTERN = Pattern.compile("(?i)font-family\\s*:\\s*([^;}{\\n\"']{2,100})");
    private static final Pattern ATTR_PATTERN = Pattern.compile("(?is)([a-zA-Z0-9_:-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'=<>`]+))");
    private static final Pattern CHARSET_PATTERN = Pattern.compile("(?i)charset\\s*=\\s*['\"]?([a-zA-Z0-9_-]+)");

    private final HttpClient httpClient;
    private final Supplier<String> crawlBaseUrlSupplier;
    private final Supplier<String> crawlInternalTokenSupplier;

    KkumzReferenceUrlFetcher() {
        this(
                () -> SystemConfigHolder.getValue("kkumz.integration.crawl.base-url", ""),
                () -> SystemConfigHolder.getValue("kkumz.integration.crawl.internal-token", "")
        );
    }

    KkumzReferenceUrlFetcher(Supplier<String> crawlBaseUrlSupplier, Supplier<String> crawlInternalTokenSupplier) {
        this.crawlBaseUrlSupplier = crawlBaseUrlSupplier != null
                ? crawlBaseUrlSupplier
                : () -> SystemConfigHolder.getValue("kkumz.integration.crawl.base-url", "");
        this.crawlInternalTokenSupplier = crawlInternalTokenSupplier != null
                ? crawlInternalTokenSupplier
                : () -> SystemConfigHolder.getValue("kkumz.integration.crawl.internal-token", "");
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    /**
     * 외부 URL을 SSRF 검증 후 안전하게 조회하고 원시 HTML/CSS 신호 맵을 반환합니다.
     * 실패 시 임의 데이터를 생성하지 않고 정확한 상태 코드와 사유를 반환합니다.
     */
    Map<String, Object> fetchRawSignals(String rawUrl) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("requestedUrl", rawUrl != null ? rawUrl.trim() : "");

        URI initialUri = normalizeAndParseUri(rawUrl);
        if (initialUri == null) {
            result.put("status", "INVALID_URL");
            result.put("errorDetail", "유효한 http 또는 https 웹사이트 주소 형식이 아닙니다.");
            return result;
        }

        String ssrfError = validatePublicUri(initialUri);
        if (ssrfError != null) {
            result.put("status", "SSRF_DENIED");
            result.put("errorDetail", ssrfError);
            return result;
        }

        Map<String, Object> crawlDelegated = tryFetchViaSyncCrawlMcp(initialUri.toString());
        if (crawlDelegated != null && !crawlDelegated.isEmpty()) {
            return crawlDelegated;
        }

        try {
            FetchOutcome outcome = executeGuardedGet(initialUri, MAX_BODY_BYTES);
            if (!"SUCCESS".equals(outcome.status())) {
                result.put("status", outcome.status());
                result.put("httpStatus", outcome.httpStatus());
                result.put("finalUrl", outcome.finalUrl());
                result.put("errorDetail", outcome.errorDetail());
                return result;
            }

            String html = decodeHtmlBytes(outcome.body(), outcome.contentType());
            result.put("status", "SUCCESS");
            result.put("httpStatus", outcome.httpStatus());
            result.put("finalUrl", outcome.finalUrl());
            result.put("contentType", outcome.contentType());
            extractHtmlAndCssSignals(html, URI.create(outcome.finalUrl()), result);
            return result;
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            log.warn("[KkumzReferenceUrlFetcher] 외부 URL 조회 실패 (url={}): {}", rawUrl, msg);
            result.put("status", "UNREACHABLE");
            result.put("errorDetail", msg);
            return result;
        }
    }

    /**
     * URL 구문을 검증하고 http/https 스킴 및 호스트를 정규화합니다.
     */
    URI normalizeAndParseUri(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return null;
        }
        String candidate = rawUrl.trim();
        if (!candidate.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) {
            candidate = "https://" + candidate;
        }
        try {
            URI uri = URI.create(candidate);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            if (!ALLOWED_SCHEMES.contains(scheme)) {
                return null;
            }
            if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isBlank()) {
                return null;
            }
            String host = uri.getHost();
            if (host == null || host.isBlank() || !host.contains(".")) {
                return null;
            }
            return uri;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 호스트명 및 DNS 해석 결과 모든 IP가 공인 인터넷 주소인지 검증합니다 (SSRF 차단).
     */
    String validatePublicUri(URI uri) {
        if (uri == null || uri.getHost() == null || uri.getHost().isBlank()) {
            return "호스트명이 비어 있습니다.";
        }
        String host = uri.getHost().trim().toLowerCase(Locale.ROOT);
        if (isBlockedHost(host)) {
            return "내부망 또는 로컬 호스트 주소는 보안 정책상 접근할 수 없습니다: " + host;
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses == null || addresses.length == 0) {
                return "호스트 DNS 주소를 확인할 수 없습니다: " + host;
            }
            for (InetAddress addr : addresses) {
                if (isPrivateOrRestrictedAddress(addr)) {
                    return "사설망·루프백·메타데이터 대역 주소는 보안 정책상 접근할 수 없습니다: " + host;
                }
            }
            return null;
        } catch (Exception e) {
            return "도메인 DNS 조회에 실패했습니다: " + host;
        }
    }

    private boolean isBlockedHost(String host) {
        if ("localhost".equals(host)) {
            return true;
        }
        return RESTRICTED_HOST_SUFFIXES.stream().anyMatch(host::endsWith);
    }

    boolean isPrivateOrRestrictedAddress(InetAddress addr) {
        if (addr == null) {
            return true;
        }
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = addr.getAddress();
        if (addr instanceof Inet4Address && bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            if (b0 == 0) {
                return true;
            }
            if (b0 == 100 && (b1 >= 64 && b1 <= 127)) {
                return true;
            }
            if (b0 == 169 && b1 == 254) {
                return true;
            }
            if (b0 == 198 && (b1 == 18 || b1 == 19)) {
                return true;
            }
        }
        if (addr instanceof Inet6Address && bytes.length == 16) {
            int b0 = bytes[0] & 0xFF;
            if ((b0 & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }

    private record FetchOutcome(String status, int httpStatus, String finalUrl, String contentType, byte[] body, String errorDetail) {}

    private FetchOutcome executeGuardedGet(URI startUri, int maxBytes) {
        URI current = startUri;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            String ssrfErr = validatePublicUri(current);
            if (ssrfErr != null) {
                return new FetchOutcome("SSRF_DENIED", 0, current.toString(), "", new byte[0], ssrfErr);
            }
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(current)
                        .timeout(FETCH_TIMEOUT)
                        .header("User-Agent", "KkumzReferenceInspector/1.0")
                        .header("Accept", "text/html,application/xhtml+xml,text/css;q=0.9,*/*;q=0.5")
                        .header("Accept-Language", "ko-KR,ko;q=0.9,en-US;q=0.8,en;q=0.7")
                        .GET()
                        .build();
                HttpResponse<InputStream> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream());
                int code = resp.statusCode();
                if (REDIRECT_STATUSES.contains(code)) {
                    String location = resp.headers().firstValue("Location").orElse("");
                    closeQuietly(resp.body());
                    if (location.isBlank()) {
                        return new FetchOutcome("UNREACHABLE", code, current.toString(), "", new byte[0], "리다이렉트 Location 헤더가 비어 있습니다.");
                    }
                    URI next = current.resolve(location.trim());
                    String scheme = next.getScheme() != null ? next.getScheme().toLowerCase(Locale.ROOT) : "";
                    if (!ALLOWED_SCHEMES.contains(scheme)) {
                        return new FetchOutcome("SSRF_DENIED", code, next.toString(), "", new byte[0], "허용되지 않은 리다이렉트 스킴입니다: " + scheme);
                    }
                    current = next;
                    continue;
                }
                byte[] bodyBytes = readBoundedBytes(resp.body(), maxBytes);
                String contentType = resp.headers().firstValue("Content-Type").orElse("");
                if (BLOCKED_STATUSES.contains(code)) {
                    return new FetchOutcome("BLOCKED", code, current.toString(), contentType, new byte[0],
                            "대상 사이트가 외부 자동 접근을 제한했습니다 (HTTP " + code + ").");
                }
                if (code < 200 || code >= 300) {
                    return new FetchOutcome("UNREACHABLE", code, current.toString(), contentType, new byte[0],
                            "대상 사이트 응답 오류 (HTTP " + code + ").");
                }
                return new FetchOutcome("SUCCESS", code, current.toString(), contentType, bodyBytes, null);
            } catch (java.net.http.HttpTimeoutException te) {
                return new FetchOutcome("TIMEOUT", 0, current.toString(), "", new byte[0],
                        "대상 사이트 응답 시간이 초과되었습니다.");
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                return new FetchOutcome("UNREACHABLE", 0, current.toString(), "", new byte[0], msg);
            }
        }
        return new FetchOutcome("UNREACHABLE", 0, current.toString(), "", new byte[0], "최대 리다이렉트 횟수를 초과했습니다.");
    }

    private Map<String, Object> tryFetchViaSyncCrawlMcp(String targetUrl) {
        String crawlBase = crawlBaseUrlSupplier.get();
        String crawlToken = crawlInternalTokenSupplier.get();
        if (crawlBase == null || crawlBase.isBlank() || crawlToken == null || crawlToken.isBlank()) {
            return null;
        }
        String endpoint = crawlBase.replaceAll("/+$", "") + "/api/v1/crawl/mcp-server/rpc";
        try {
            String rpcBody = KkumzJsonAndTextUtils.toJson(Map.of(
                    "jsonrpc", "2.0",
                    "id", "kkumz-ref-" + System.currentTimeMillis(),
                    "method", "tools/call",
                    "params", Map.of(
                            "name", "inspect_page",
                            "arguments", Map.of("url", targetUrl)
                    )
            ));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(4))
                    .header("Content-Type", "application/json")
                    .header("X-Agent-Internal-Token", crawlToken.trim())
                    .header("X-Source-Agent", "KKUMZ_STUDIO")
                    .POST(HttpRequest.BodyPublishers.ofString(rpcBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() >= 200 && resp.statusCode() < 300 && resp.body() != null && !resp.body().isBlank()) {
                Map<String, Object> parsed = KkumzJsonAndTextUtils.parseJsonObject(resp.body());
                if (parsed.get("result") instanceof Map<?, ?> resMap && !Boolean.TRUE.equals(resMap.get("isError"))) {
                    Object structured = resMap.get("structuredContent");
                    if (structured instanceof Map<?, ?> sc && Boolean.TRUE.equals(sc.get("success"))) {
                        Map<String, Object> delegated = new LinkedHashMap<>();
                        delegated.put("status", "SUCCESS");
                        delegated.put("source", "SYNC_CRAWL_MCP");
                        delegated.put("finalUrl", targetUrl);
                        delegated.put("crawlPayload", sc);
                        return delegated;
                    }
                }
            }
        } catch (Exception e) {
            log.debug("[KkumzReferenceUrlFetcher] SyncCrawl MCP 미연결/건너뜀 (직접 SSRF-safe 조회로 진행): {}", e.getMessage());
        }
        return null;
    }

    private void extractHtmlAndCssSignals(String html, URI baseUri, Map<String, Object> result) {
        if (html == null || html.isBlank()) {
            return;
        }
        result.put("pageTitle", extractFirstGroup(TITLE_PATTERN, html));

        Map<String, String> metaMap = new LinkedHashMap<>();
        Matcher metaMatcher = META_TAG_PATTERN.matcher(html);
        while (metaMatcher.find()) {
            Map<String, String> attrs = parseAttributes(metaMatcher.group(1));
            String key = attrs.getOrDefault("property", attrs.getOrDefault("name", "")).toLowerCase(Locale.ROOT);
            String val = attrs.getOrDefault("content", "").trim();
            if (!key.isBlank() && !val.isBlank()) {
                metaMap.putIfAbsent(key, val);
            }
        }
        result.put("metaDescription", metaMap.getOrDefault("description", ""));
        result.put("ogTitle", metaMap.getOrDefault("og:title", ""));
        result.put("ogDescription", metaMap.getOrDefault("og:description", ""));
        result.put("ogSiteName", metaMap.getOrDefault("og:site_name", ""));

        Set<String> navLinks = new LinkedHashSet<>();
        Matcher navMatcher = NAV_HEADER_PATTERN.matcher(html);
        while (navMatcher.find() && navLinks.size() < 20) {
            Matcher anchorMatcher = ANCHOR_TEXT_PATTERN.matcher(navMatcher.group(1));
            while (anchorMatcher.find() && navLinks.size() < 20) {
                String text = cleanInlineText(anchorMatcher.group(1));
                if (!text.isBlank() && text.length() <= 40) {
                    navLinks.add(text);
                }
            }
        }
        result.put("navLinks", new ArrayList<>(navLinks));

        Set<String> headings = new LinkedHashSet<>();
        Matcher hMatcher = HEADING_PATTERN.matcher(html);
        while (hMatcher.find() && headings.size() < 15) {
            String text = cleanInlineText(hMatcher.group(1));
            if (!text.isBlank() && text.length() <= 120) {
                headings.add(text);
            }
        }
        result.put("headings", new ArrayList<>(headings));

        List<String> jsonLdList = new ArrayList<>();
        Matcher ldMatcher = JSON_LD_PATTERN.matcher(html);
        while (ldMatcher.find() && jsonLdList.size() < 2) {
            String raw = ldMatcher.group(1).trim();
            if (!raw.isBlank()) {
                jsonLdList.add(raw.length() > 1200 ? raw.substring(0, 1200) : raw);
            }
        }
        result.put("jsonLdSnippets", jsonLdList);

        StringBuilder cssCorpus = new StringBuilder();
        Matcher styleMatcher = STYLE_BLOCK_PATTERN.matcher(html);
        while (styleMatcher.find() && cssCorpus.length() < 60_000) {
            cssCorpus.append(styleMatcher.group(1)).append('\n');
        }
        collectSameOriginStylesheets(html, baseUri, cssCorpus);

        Set<String> hexColors = new LinkedHashSet<>();
        Matcher hexMatcher = HEX_COLOR_PATTERN.matcher(cssCorpus.toString());
        while (hexMatcher.find() && hexColors.size() < 16) {
            hexColors.add(hexMatcher.group().toLowerCase(Locale.ROOT));
        }
        result.put("detectedHexColors", new ArrayList<>(hexColors));

        Set<String> fontFamilies = new LinkedHashSet<>();
        Matcher fontMatcher = FONT_FAMILY_PATTERN.matcher(cssCorpus.toString());
        while (fontMatcher.find() && fontFamilies.size() < 10) {
            String ff = fontMatcher.group(1).trim();
            if (!ff.isBlank()) {
                fontFamilies.add(ff);
            }
        }
        result.put("detectedFonts", new ArrayList<>(fontFamilies));

        int formCount = 0;
        Matcher formMatcher = FORM_PATTERN.matcher(html);
        while (formMatcher.find()) {
            formCount++;
        }
        result.put("formCount", formCount);

        Set<String> inputFields = new LinkedHashSet<>();
        Matcher inputMatcher = INPUT_ATTR_PATTERN.matcher(html);
        while (inputMatcher.find() && inputFields.size() < 10) {
            Map<String, String> attrs = parseAttributes(inputMatcher.group(1));
            String label = attrs.getOrDefault("placeholder", attrs.getOrDefault("aria-label", attrs.getOrDefault("name", ""))).trim();
            if (!label.isBlank() && label.length() <= 40) {
                inputFields.add(label);
            }
        }
        result.put("inputFieldLabels", new ArrayList<>(inputFields));

        String stripped = html.replaceAll("(?is)<script[^>]*>.*?</script>", " ")
                .replaceAll("(?is)<style[^>]*>.*?</style>", " ")
                .replaceAll("(?is)<[^>]+>", " ")
                .replaceAll("\\s+", " ")
                .trim();
        result.put("bodyTextExcerpt", stripped.length() > 2500 ? stripped.substring(0, 2500) : stripped);
    }

    private void collectSameOriginStylesheets(String html, URI baseUri, StringBuilder cssCorpus) {
        if (baseUri == null || baseUri.getHost() == null) {
            return;
        }
        int fetched = 0;
        Matcher linkMatcher = LINK_STYLESHEET_PATTERN.matcher(html);
        while (linkMatcher.find() && fetched < MAX_CSS_FETCH_COUNT) {
            Map<String, String> attrs = parseAttributes(linkMatcher.group(1));
            String href = attrs.getOrDefault("href", "").trim();
            if (href.isBlank() || href.startsWith("data:")) {
                continue;
            }
            try {
                URI cssUri = baseUri.resolve(href);
                String cssScheme = cssUri.getScheme() != null ? cssUri.getScheme().toLowerCase(Locale.ROOT) : "";
                if (!ALLOWED_SCHEMES.contains(cssScheme) || !baseUri.getHost().equalsIgnoreCase(cssUri.getHost())) {
                    continue;
                }
                FetchOutcome cssOutcome = executeGuardedGet(cssUri, MAX_CSS_BYTES);
                if ("SUCCESS".equals(cssOutcome.status()) && cssOutcome.body().length > 0) {
                    cssCorpus.append(new String(cssOutcome.body(), StandardCharsets.UTF_8)).append('\n');
                    fetched++;
                }
            } catch (Exception ignored) {
                // 외부 CSS 보조 수집 실패 시 HTML 인라인 스타일 결과 유지
            }
        }
    }

    private String extractFirstGroup(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? cleanInlineText(m.group(1)) : "";
    }

    private Map<String, String> parseAttributes(String rawAttrs) {
        Map<String, String> map = new LinkedHashMap<>();
        if (rawAttrs == null || rawAttrs.isBlank()) {
            return map;
        }
        Matcher m = ATTR_PATTERN.matcher(rawAttrs);
        while (m.find()) {
            String key = m.group(1).toLowerCase(Locale.ROOT);
            String val = m.group(2) != null ? m.group(2) : (m.group(3) != null ? m.group(3) : m.group(4));
            if (val != null) {
                map.put(key, val.trim());
            }
        }
        return map;
    }

    private String cleanInlineText(String htmlFragment) {
        if (htmlFragment == null) {
            return "";
        }
        return htmlFragment.replaceAll("(?is)<[^>]+>", " ")
                .replace("&amp;", "&")
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String decodeHtmlBytes(byte[] bytes, String contentType) {
        if (bytes == null || bytes.length == 0) {
            return "";
        }
        Charset charset = detectCharset(contentType);
        String decoded = new String(bytes, charset);
        if (StandardCharsets.UTF_8.equals(charset) && decoded.contains("\uFFFD")) {
            Matcher metaCharset = CHARSET_PATTERN.matcher(decoded.substring(0, Math.min(2048, decoded.length())));
            if (metaCharset.find()) {
                try {
                    Charset detected = Charset.forName(metaCharset.group(1).trim());
                    return new String(bytes, detected);
                } catch (Exception ignored) {
                    // UTF-8 유지
                }
            }
        }
        return decoded;
    }

    private Charset detectCharset(String contentType) {
        if (contentType != null) {
            Matcher m = CHARSET_PATTERN.matcher(contentType);
            if (m.find()) {
                try {
                    return Charset.forName(m.group(1).trim());
                } catch (Exception ignored) {
                    // UTF-8 기본 적용
                }
            }
        }
        return StandardCharsets.UTF_8;
    }

    private byte[] readBoundedBytes(InputStream is, int maxBytes) throws IOException {
        if (is == null) {
            return new byte[0];
        }
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = in.read(buf)) != -1) {
                int remaining = maxBytes - total;
                if (remaining <= 0) {
                    break;
                }
                int toWrite = Math.min(n, remaining);
                out.write(buf, 0, toWrite);
                total += toWrite;
            }
            return out.toByteArray();
        }
    }

    private void closeQuietly(InputStream is) {
        if (is != null) {
            try {
                is.close();
            } catch (IOException ignored) {
                // ignore
            }
        }
    }
}
