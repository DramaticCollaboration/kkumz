package com.empasy.sync.kkumz;

import com.empasy.sync.core.prompt.dto.SysPromptDTO;
import com.empasy.sync.core.prompt.service.SystemPromptHolder;
import com.empasy.sync.kkumz.common.LlmGatewayException;
import com.empasy.sync.kkumz.domain.KkumzAiGatewayService;
import com.empasy.sync.kkumz.domain.KkumzAiGatewayService.GeneratedImageResult;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class KkumzImageGenerationTest {

    private HttpServer mockGateway;
    private KkumzAiGatewayService gatewayService;
    private String baseUrl;

    @BeforeEach
    void setUp() throws IOException {
        mockGateway = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockGateway.start();
        baseUrl = "http://127.0.0.1:" + mockGateway.getAddress().getPort() + "/v1";

        gatewayService = new KkumzAiGatewayService(mock(JdbcTemplate.class), new ObjectMapper(), null);
        ReflectionTestUtils.setField(gatewayService, "llmBaseUrl", baseUrl);
        ReflectionTestUtils.setField(gatewayService, "llmApiKey", "sk-kkumz-unit-test-key");
        ReflectionTestUtils.setField(gatewayService, "defaultImageModelName", "gemini-2.5-flash-image");
    }

    @AfterEach
    void tearDown() {
        SystemPromptHolder.clearBuiltInCatalog();
        if (mockGateway != null) {
            mockGateway.stop(0);
        }
    }

    @Test
    @DisplayName("SyncLLM /v1/images/generations b64_json 응답을 디코딩하여 GeneratedImageResult를 반환해야 함")
    void testGenerateImageFromBase64Response() {
        byte[] samplePng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        String encoded = Base64.getEncoder().encodeToString(samplePng);
        AtomicReference<String> capturedAuth = new AtomicReference<>();
        AtomicReference<String> capturedBody = new AtomicReference<>();

        mockGateway.createContext("/v1/images/generations", exchange -> {
            capturedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String resp = "{\"created\":1732630000,\"model\":\"gemini-2.5-flash-image\",\"data\":[{\"b64_json\":\""
                    + encoded + "\",\"mime_type\":\"image/png\",\"revised_prompt\":\"Hanwoo sirloin editorial shot\"}]}";
            byte[] bytes = resp.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        GeneratedImageResult result = gatewayService.generateImage(
                "Premium Korean Hanwoo sirloin steak on ceramic platter",
                "1344x768",
                null
        );

        assertEquals("Bearer sk-kkumz-unit-test-key", capturedAuth.get());
        assertTrue(capturedBody.get().contains("\"model\":\"gemini-2.5-flash-image\""));
        assertTrue(capturedBody.get().contains("\"size\":\"1344x768\""));
        assertArrayEquals(samplePng, result.getBytes());
        assertEquals("image/png", result.getMimeType());
        assertEquals("gemini-2.5-flash-image", result.getModel());
        assertEquals("Hanwoo sirloin editorial shot", result.getRevisedPrompt());
    }

    @Test
    @DisplayName("SyncLLM /v1/images/generations URL 응답 수신 시 원격 이미지를 다운로드하여 바이트 배열을 반환해야 함")
    void testGenerateImageFromUrlResponse() {
        byte[] sampleJpg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        String imageDownloadUrl = "http://127.0.0.1:" + mockGateway.getAddress().getPort() + "/cdn/hanwoo.jpg";

        mockGateway.createContext("/cdn/hanwoo.jpg", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "image/jpeg");
            exchange.sendResponseHeaders(200, sampleJpg.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(sampleJpg);
            }
        });

        mockGateway.createContext("/v1/images/generations", exchange -> {
            String resp = "{\"created\":1732630000,\"model\":\"qwen-image-plus\",\"data\":[{\"url\":\""
                    + imageDownloadUrl + "\"}]}";
            byte[] bytes = resp.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        GeneratedImageResult result = gatewayService.generateImage(
                "Hanwoo brisket gift box",
                "1024x768",
                "qwen-image-plus"
        );

        assertArrayEquals(sampleJpg, result.getBytes());
        assertEquals("image/jpeg", result.getMimeType());
        assertEquals("qwen-image-plus", result.getModel());
    }

    @Test
    @DisplayName("빈 프롬프트 또는 게이트웨이 502 응답 시 Fail-Fast 예외를 발생시켜야 함")
    void testGenerateImageFailFastValidation() {
        assertThrows(IllegalArgumentException.class, () -> gatewayService.generateImage("   ", "1024x768", null));

        mockGateway.createContext("/v1/images/generations", exchange -> {
            byte[] bytes = "{\"error\":{\"message\":\"upstream unavailable\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(502, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        LlmGatewayException ex = assertThrows(LlmGatewayException.class,
                () -> gatewayService.generateImage("Hanwoo steak", "1024x768", null));
        assertTrue(ex.getMessage().contains("HTTP 502"));
    }

    @Test
    @DisplayName("비주얼 프롬프트는 sys_prompt_template(SystemPromptHolder)에서 로드되며 미등록 시 Fail-Fast 예외를 발생시켜야 함")
    void testVisualPromptTemplatesLoadedFromSystemPromptHolderWithFailFast() {
        SystemPromptHolder.registerBuiltIn(SysPromptDTO.builder()
                .promptCode("KKUMZ_VISUAL_HERO_PROMPT")
                .category("VISUAL_PROMPT")
                .status("ACTIVE")
                .systemPrompt("Hero prompt system")
                .userPromptTemplate("{{promptCore}}. {{moodDirective}}, 16:9 no watermark.")
                .build());

        var rendered = gatewayService.renderPromptByCode(
                "KKUMZ_VISUAL_HERO_PROMPT",
                Map.of("promptCore", "Jeju Matcha Atelier", "moodDirective", "warm studio lighting")
        );
        assertEquals("Jeju Matcha Atelier. warm studio lighting, 16:9 no watermark.", rendered.getRenderedUserPrompt());

        assertThrows(IllegalStateException.class, () -> gatewayService.renderPromptByCode(
                "KKUMZ_VISUAL_MISSING_PROMPT",
                Map.of("promptCore", "Test")
        ));
    }
}
