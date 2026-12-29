package com.empasy.sync.kkumz.domain;

import com.empasy.sync.kkumz.config.KkumzAuthInterceptor;
import com.empasy.sync.kkumz.system.KkumzSystemService;
import io.agentscope.core.model.Model;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("P0-T3: Kkumz 단독 운영 보안 인가 및 멀티 프로바이더 LLM 어댑터 단위 테스트")
class KkumzStandaloneResilienceAndSecurityTest {

    @Test
    @DisplayName("KkumzAuthInterceptor는 /sys/prompt 비관리자 접근을 403 차단하고, 스토어프론트 구매자 API는 허용한다")
    void authInterceptorEnforcesAdminDefaultAndAllowsStorefrontBuyerFlow() throws Exception {
        KkumzSystemService systemService = mock(KkumzSystemService.class);
        when(systemService.isSessionRevoked(any(), any())).thenReturn(false);
        when(systemService.isAdminUser("maker_kim")).thenReturn(false);
        when(systemService.isAdminUser("ops_admin")).thenReturn(true);

        String creatorToken = KkumzSystemService.issueSignedToken("maker_kim", List.of("maker"));
        String adminToken = KkumzSystemService.issueSignedToken("ops_admin", List.of("admin"));

        KkumzAuthInterceptor interceptor = new KkumzAuthInterceptor(systemService);

        // 1. 미인증 /sys/prompt 차단 (401)
        MockHttpServletRequest unauthPromptReq = new MockHttpServletRequest("GET", "/api/v1/kkumz/sys/prompt");
        MockHttpServletResponse unauthPromptRes = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(unauthPromptReq, unauthPromptRes, new Object()));
        assertEquals(401, unauthPromptRes.getStatus());

        // 2. 쿼리 파라미터 ?token= 인증은 허용하지 않음 (401)
        MockHttpServletRequest queryTokenReq = new MockHttpServletRequest("GET", "/api/v1/kkumz/sys/prompt");
        queryTokenReq.setParameter("token", adminToken);
        MockHttpServletResponse queryTokenRes = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(queryTokenReq, queryTokenRes, new Object()));
        assertEquals(401, queryTokenRes.getStatus());

        // 3. 일반 크리에이터의 /sys/prompt 접근 차단 (403)
        MockHttpServletRequest creatorPromptReq = new MockHttpServletRequest("GET", "/api/v1/kkumz/sys/prompt");
        creatorPromptReq.addHeader("X-Access-Token", creatorToken);
        MockHttpServletResponse creatorPromptRes = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(creatorPromptReq, creatorPromptRes, new Object()));
        assertEquals(403, creatorPromptRes.getStatus());

        // 4. 관리자의 /sys/prompt 접근 허용
        MockHttpServletRequest adminPromptReq = new MockHttpServletRequest("GET", "/api/v1/kkumz/sys/prompt");
        adminPromptReq.addHeader("X-Access-Token", adminToken);
        MockHttpServletResponse adminPromptRes = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(adminPromptReq, adminPromptRes, new Object()));

        // 5. 스토어프론트 구매자 주문·결제승인·비회원조회·투표 API 공개 허용
        for (String buyerPath : new String[]{
                "/api/v1/kkumz/sites/roastery-shop/commerce/order",
                "/api/v1/kkumz/sites/roastery-shop/commerce/payment/toss/confirm",
                "/api/v1/kkumz/sites/roastery-shop/commerce/order/guest-lookup",
                "/api/v1/kkumz/sites/roastery-shop/polls/vote"
        }) {
            MockHttpServletRequest buyerReq = new MockHttpServletRequest("POST", buyerPath);
            MockHttpServletResponse buyerRes = new MockHttpServletResponse();
            assertTrue(interceptor.preHandle(buyerReq, buyerRes, new Object()), "Buyer endpoint must be permitted: " + buyerPath);
        }
    }

    @Test
    @DisplayName("KkumzAiGatewayService는 OpenAI/Gemini 프로바이더에서 enable_thinking을 제거하고 이미지 해상도를 정규화한다")
    @SuppressWarnings("unchecked")
    void aiGatewayMultiProviderCompatibility() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ObjectProvider<Model> modelProvider = mock(ObjectProvider.class);
        KkumzAiGatewayService gateway = new KkumzAiGatewayService(jdbc, new ObjectMapper(), modelProvider);

        ReflectionTestUtils.setField(gateway, "llmProvider", "openai");
        ReflectionTestUtils.setField(gateway, "llmBaseUrl", "https://api.openai.com/v1");
        assertFalse(gateway.shouldInjectDisableThinking("gpt-4o-mini"));
        assertEquals("1536x1024", gateway.normalizeImageSizeForProvider("1344x768", "gpt-image-1"));
        assertEquals("1792x1024", gateway.normalizeImageSizeForProvider("1344x768", "dall-e-3"));
        assertEquals("1024x1024", gateway.normalizeImageSizeForProvider("1024x768", "gpt-image-1"));

        ReflectionTestUtils.setField(gateway, "llmProvider", "gemini");
        ReflectionTestUtils.setField(gateway, "llmBaseUrl", "https://generativelanguage.googleapis.com/v1beta/openai");
        assertFalse(gateway.shouldInjectDisableThinking("gemini-2.5-flash"));

        ReflectionTestUtils.setField(gateway, "llmProvider", "syncllm");
        ReflectionTestUtils.setField(gateway, "llmBaseUrl", "http://sync-llm-gateway:8080/v1");
        assertTrue(gateway.shouldInjectDisableThinking("qwen3-32b"));
        assertTrue(gateway.shouldInjectDisableThinking("morph-glm53flash"));
        assertFalse(gateway.shouldInjectDisableThinking("gpt-4o"));
    }
}
