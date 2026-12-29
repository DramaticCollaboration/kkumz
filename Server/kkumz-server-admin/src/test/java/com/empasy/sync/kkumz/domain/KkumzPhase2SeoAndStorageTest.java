package com.empasy.sync.kkumz.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class KkumzPhase2SeoAndStorageTest {

    @Test
    void localStorageStoresLoadsDeletesAndRejectsPathTraversal(@TempDir Path tempDir) throws Exception {
        KkumzObjectStorageAdapter adapter = new KkumzObjectStorageAdapter();
        assertFalse(adapter.isS3Mode());

        byte[] payload = "kkumz-asset-content".getBytes(StandardCharsets.UTF_8);
        adapter.store(tempDir, "logo-test.svg", payload, "image/svg+xml");

        Optional<byte[]> loaded = adapter.load(tempDir, "logo-test.svg");
        assertTrue(loaded.isPresent());
        assertArrayEquals(payload, loaded.get());

        assertThrows(SecurityException.class, () -> adapter.load(tempDir, "../../etc/passwd"));

        adapter.delete(tempDir, "logo-test.svg");
        assertTrue(adapter.load(tempDir, "logo-test.svg").isEmpty());
    }

    @Test
    void s3ModeRejectsPathTraversalAndSlashKeys(@TempDir Path tempDir) {
        KkumzObjectStorageAdapter adapter = new KkumzObjectStorageAdapter();
        adapter.configureS3("http://127.0.0.1:19012", "kkumz-assets", "test-ak", "test-sk");
        assertTrue(adapter.isS3Mode());

        assertThrows(SecurityException.class, () -> adapter.load(tempDir, "../other-bucket/secret.png"));
        assertThrows(SecurityException.class, () -> adapter.store(tempDir, "sub/dir.png", new byte[]{1}, "image/png"));
        assertThrows(SecurityException.class, () -> adapter.delete(tempDir, "a\\b.png"));
    }

    @Test
    void aiGatewaySanitizeModelNamePreventsLiteralNullModel() {
        KkumzAiGatewayService svc = new KkumzAiGatewayService(null, new tools.jackson.databind.ObjectMapper(), null);
        assertEquals("morph-glm53flash", svc.sanitizeModelName(null, "morph-glm53flash"));
        assertEquals("morph-glm53flash", svc.sanitizeModelName("null", "morph-glm53flash"));
        assertEquals("morph-glm53flash", svc.sanitizeModelName("  NULL  ", "morph-glm53flash"));
        assertEquals("gpt-4o-mini", svc.sanitizeModelName(" gpt-4o-mini ", "morph-glm53flash"));
    }

    @Test
    void syncServiceApiClientPrefersNonLoopbackAdminWebUrlOverSeededLocalhost() {
        SyncServiceApiClient client = new SyncServiceApiClient(null, new tools.jackson.databind.ObjectMapper());
        assertEquals(
                "https://shop-admin.empasy.io",
                client.resolveEffectiveBaseUrl("http://localhost:3300", "https://shop-admin.empasy.io/")
        );
        assertEquals(
                "https://custom-admin.example.com",
                client.resolveEffectiveBaseUrl("https://custom-admin.example.com/", "https://shop-admin.empasy.io")
        );
        assertEquals(
                "http://localhost:3300",
                client.resolveEffectiveBaseUrl("http://localhost:3300/", "http://localhost:3300")
        );
    }
}
