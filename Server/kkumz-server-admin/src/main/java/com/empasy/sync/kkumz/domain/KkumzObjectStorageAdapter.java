package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.security.CanonicalPathValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Kkumz 업로드 자산 스토리지 어댑터 (로컬 디스크 및 S3/MinIO AWS SigV4 호환 객체 스토리지 이원 지원).
 *
 * <p>단일 노드 로컬 개발은 {@code kkumz.storage.mode=local}을 사용하고,
 * 멀티 파드 K8s/Docker 클러스터에서는 {@code kkumz.storage.mode=s3}로 전환해
 * 모든 인스턴스가 MinIO/S3 버킷을 단일 원천으로 공유합니다.</p>
 */
@Slf4j
@Component
public class KkumzObjectStorageAdapter {

    private static final DateTimeFormatter AMZ_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final DateTimeFormatter DATE_STAMP_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Value("${kkumz.storage.mode:local}")
    private String storageMode;

    @Value("${kkumz.storage.s3.endpoint:}")
    private String s3Endpoint;

    @Value("${kkumz.storage.s3.bucket:kkumz-assets}")
    private String s3Bucket;

    @Value("${kkumz.storage.s3.region:us-east-1}")
    private String s3Region;

    @Value("${kkumz.storage.s3.access-key:}")
    private String s3AccessKey;

    @Value("${kkumz.storage.s3.secret-key:}")
    private String s3SecretKey;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    public boolean isS3Mode() {
        return "s3".equalsIgnoreCase(storageMode)
                && s3Endpoint != null && !s3Endpoint.isBlank()
                && s3AccessKey != null && !s3AccessKey.isBlank()
                && s3SecretKey != null && !s3SecretKey.isBlank();
    }

    void configureS3(String endpoint, String bucket, String accessKey, String secretKey) {
        this.storageMode = "s3";
        this.s3Endpoint = endpoint;
        this.s3Bucket = bucket;
        this.s3AccessKey = accessKey;
        this.s3SecretKey = secretKey;
    }

    private static final java.util.regex.Pattern SAFE_OBJECT_KEY = java.util.regex.Pattern.compile("^[a-zA-Z0-9._-]{1,200}$");

    public void store(Path localDir, String storedName, byte[] bytes, String contentType) throws IOException {
        if (isS3Mode()) {
            String safeKey = validateSafeObjectKey(storedName);
            ensureBucketExists();
            HttpResponse<byte[]> resp = sendSignedS3Request("PUT", safeKey, bytes, contentType);
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IOException("S3/MinIO 객체 저장 실패 (HTTP " + resp.statusCode() + ")");
            }
            return;
        }
        Files.createDirectories(localDir);
        Path targetPath = CanonicalPathValidator.resolveSafePath(localDir, storedName);
        Files.write(targetPath, bytes);
    }

    public Optional<byte[]> load(Path localDir, String storedName) throws IOException {
        if (isS3Mode()) {
            String safeKey = validateSafeObjectKey(storedName);
            HttpResponse<byte[]> resp = sendSignedS3Request("GET", safeKey, new byte[0], null);
            if (resp.statusCode() == 404) {
                return Optional.empty();
            }
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IOException("S3/MinIO 객체 조회 실패 (HTTP " + resp.statusCode() + ")");
            }
            return Optional.of(resp.body());
        }
        Path filePath = CanonicalPathValidator.resolveSafePath(localDir, storedName);
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            return Optional.empty();
        }
        return Optional.of(Files.readAllBytes(filePath));
    }

    public void delete(Path localDir, String storedName) throws IOException {
        if (isS3Mode()) {
            String safeKey = validateSafeObjectKey(storedName);
            HttpResponse<byte[]> resp = sendSignedS3Request("DELETE", safeKey, new byte[0], null);
            if (resp.statusCode() >= 400 && resp.statusCode() != 404) {
                log.warn("[KkumzObjectStorage] S3/MinIO 삭제 경고 (key={}, HTTP {})", safeKey, resp.statusCode());
            }
            return;
        }
        Path targetPath = CanonicalPathValidator.resolveSafePath(localDir, storedName);
        Files.deleteIfExists(targetPath);
    }

    private String validateSafeObjectKey(String storedName) {
        if (storedName == null) {
            throw new SecurityException("유효하지 않은 객체 키입니다.");
        }
        String trimmed = storedName.trim();
        if (trimmed.isEmpty() || trimmed.contains("..") || !SAFE_OBJECT_KEY.matcher(trimmed).matches()) {
            throw new SecurityException("경로 이탈이 의심되는 S3 객체 키가 차단되었습니다: " + storedName);
        }
        return trimmed;
    }

    private void ensureBucketExists() {
        try {
            HttpResponse<byte[]> head = sendSignedS3Request("HEAD", "", new byte[0], null);
            if (head.statusCode() == 404) {
                sendSignedS3Request("PUT", "", new byte[0], null);
            }
        } catch (Exception e) {
            log.debug("[KkumzObjectStorage] Bucket pre-check skipped: {}", e.getMessage());
        }
    }

    private HttpResponse<byte[]> sendSignedS3Request(String method, String objectKey, byte[] body, String contentType)
            throws IOException {
        try {
            String cleanEndpoint = s3Endpoint.replaceAll("/+$", "");
            URI baseUri = URI.create(cleanEndpoint);
            String hostHeader = baseUri.getPort() > 0 ? baseUri.getHost() + ":" + baseUri.getPort() : baseUri.getHost();
            String encodedKey = (objectKey == null || objectKey.isBlank())
                    ? ""
                    : "/" + uriEncodeRfc3986(objectKey.trim());
            String canonicalUri = "/" + s3Bucket + encodedKey;
            URI targetUri = URI.create(cleanEndpoint + canonicalUri);

            ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
            String amzDate = now.format(AMZ_DATE_FMT);
            String dateStamp = now.format(DATE_STAMP_FMT);
            String payloadHash = sha256Hex(body != null ? body : new byte[0]);

            String canonicalHeaders = "host:" + hostHeader + "\n"
                    + "x-amz-content-sha256:" + payloadHash + "\n"
                    + "x-amz-date:" + amzDate + "\n";
            String signedHeaders = "host;x-amz-content-sha256;x-amz-date";
            String canonicalRequest = method + "\n" + canonicalUri + "\n\n" + canonicalHeaders + "\n" + signedHeaders + "\n" + payloadHash;

            String credentialScope = dateStamp + "/" + s3Region + "/s3/aws4_request";
            String stringToSign = "AWS4-HMAC-SHA256\n" + amzDate + "\n" + credentialScope + "\n"
                    + sha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8));
            byte[] signingKey = deriveSigningKey(s3SecretKey, dateStamp, s3Region, "s3");
            String signature = HexFormat.of().formatHex(hmacSha256(signingKey, stringToSign));
            String authHeader = "AWS4-HMAC-SHA256 Credential=" + s3AccessKey + "/" + credentialScope
                    + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature;

            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(targetUri)
                    .timeout(Duration.ofSeconds(15))
                    .header("x-amz-date", amzDate)
                    .header("x-amz-content-sha256", payloadHash)
                    .header("Authorization", authHeader);
            if (contentType != null && !contentType.isBlank()) {
                reqBuilder.header("Content-Type", contentType);
            }
            HttpRequest.BodyPublisher publisher = (body != null && body.length > 0)
                    ? HttpRequest.BodyPublishers.ofByteArray(body)
                    : HttpRequest.BodyPublishers.noBody();
            reqBuilder.method(method, publisher);
            return httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IOException("S3/MinIO 요청이 중단되었습니다.", ie);
        } catch (Exception e) {
            throw new IOException("S3/MinIO 서명 요청 실패: " + e.getMessage(), e);
        }
    }

    private byte[] deriveSigningKey(String secret, String dateStamp, String region, String service) throws Exception {
        byte[] kDate = hmacSha256(("AWS4" + secret).getBytes(StandardCharsets.UTF_8), dateStamp);
        byte[] kRegion = hmacSha256(kDate, region);
        byte[] kService = hmacSha256(kRegion, service);
        return hmacSha256(kService, "aws4_request");
    }

    private byte[] hmacSha256(byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }

    private String uriEncodeRfc3986(String segment) {
        return URLEncoder.encode(segment, StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("*", "%2A")
                .replace("%7E", "~");
    }

    private String sha256Hex(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(md.digest(data));
    }
}
