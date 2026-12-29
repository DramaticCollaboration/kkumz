package com.empasy.sync.kkumz.domain;

import io.agentscope.core.model.Model;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
class KkumzAiGatewayForbiddenWordsTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private ObjectProvider<Model> agentScopeModelProvider;

    private KkumzAiGatewayService gatewayService;

    @BeforeEach
    void setUp() {
        gatewayService = new KkumzAiGatewayService(jdbcTemplate, new ObjectMapper(), agentScopeModelProvider);
    }

    @Test
    @DisplayName("내부 구조화 컨텍스트(designSystemSpec/null 포함)는 NAMING 금지어 검사에서 오탐되지 않는다")
    void structuredIntakeContextWithDesignSystemSpecPassesNamingValidation() {
        List<String> legacySeedForbiddenWords = List.of(
                "admin", "root", "system", "kkumz-official", "test", "null", "illegal", "casino"
        );
        Map<String, String> namingVars = new LinkedHashMap<>();
        namingVars.put("title", "한강 러닝 크루 공식 커뮤니티");
        namingVars.put("promptText", "주말 야간 러닝 크루 홍보 및 굿즈 쇼핑몰, design system 참고");
        namingVars.put("intakeContext", "{\"brandPolicy\":\"GENERATE_ORIGINAL\",\"designSystemSpec\":{\"primary\":\"#111\"},\"explicitBrandName\":null}");
        namingVars.put("siteType", "HYBRID");
        namingVars.put("category", "AUTO");
        namingVars.put("keywordHint", "running ecosystem contest");

        gatewayService.validateVariablesAgainstForbiddenWords(namingVars, legacySeedForbiddenWords);
        assertFalse(KkumzBrandKitSupport.isReservedSiteSlug("hangang-run-crew"));
        assertEquals("hangang-run-crew", KkumzBrandKitSupport.ensureNonReservedSlug("hangang-run-crew"));
    }

    @Test
    @DisplayName("예약된 시스템 슬러그(admin/system/null)는 슬러그 경계에서 감지되고 안전하게 접미사 보정된다")
    void reservedSlugsAreDetectedAndSanitizedAtSlugBoundary() {
        assertTrue(KkumzBrandKitSupport.isReservedSiteSlug("system"));
        assertTrue(KkumzBrandKitSupport.isReservedSiteSlug("admin"));
        assertTrue(KkumzBrandKitSupport.isReservedSiteSlug("kkumz-official"));
        assertEquals("system-brand", KkumzBrandKitSupport.ensureNonReservedSlug("system"));
        assertEquals("admin-brand", KkumzBrandKitSupport.ensureNonReservedSlug("admin"));
    }

    @Test
    @DisplayName("실제 유해 금지어(illegal/casino)는 사용자 입력에서 정확히 차단된다")
    void unsafeForbiddenWordsStillRejectedInUserInput() {
        List<String> forbiddenWords = List.of("admin", "system", "illegal", "casino");
        Map<String, String> namingVars = Map.of(
                "title", "테스트 사이트",
                "promptText", "온라인 casino 홍보 사이트 만들어줘"
        );

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> gatewayService.validateVariablesAgainstForbiddenWords(namingVars, forbiddenWords)
        );
        assertTrue(ex.getMessage().contains("casino"));
    }

    @Test
    @DisplayName("ASCII 금지어는 단어 경계로 매칭되어 description/typescript 등은 허용하고 독립 script와 javascript:는 차단한다")
    void asciiWordBoundaryPreventsSubstringFalsePositiveWhileBlockingXssTokens() {
        List<String> svgForbidden = List.of("script", "onload", "onerror", "javascript:");

        gatewayService.validateAgainstForbiddenWords("TypeScript description text", svgForbidden);

        IllegalArgumentException scriptEx = assertThrows(
                IllegalArgumentException.class,
                () -> gatewayService.validateAgainstForbiddenWords("<script>alert(1)</script>", svgForbidden)
        );
        assertTrue(scriptEx.getMessage().contains("script"));

        IllegalArgumentException jsProtoEx = assertThrows(
                IllegalArgumentException.class,
                () -> gatewayService.validateAgainstForbiddenWords("href=javascript:void(0)", svgForbidden)
        );
        assertTrue(jsProtoEx.getMessage().contains("javascript:"));
    }
}
