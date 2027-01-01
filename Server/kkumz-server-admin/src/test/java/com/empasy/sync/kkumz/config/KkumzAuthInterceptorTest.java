package com.empasy.sync.kkumz.config;

import com.empasy.sync.kkumz.system.KkumzSystemService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KkumzAuthInterceptorTest {

    @Mock
    private KkumzSystemService systemService;

    private KkumzAuthInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new KkumzAuthInterceptor(systemService);
    }

    @Test
    @DisplayName("공개 피드 및 메타데이터 조회는 GET과 HEAD 모두 인증 없이 허용한다")
    void publicReadEndpointsAllowGetAndHeadWithoutToken() throws Exception {
        for (String method : new String[]{"GET", "HEAD"}) {
            for (String uri : new String[]{"/api/v1/kkumz/feed", "/api/v1/kkumz/studio/metadata"}) {
                MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
                MockHttpServletResponse response = new MockHttpServletResponse();

                boolean allowed = interceptor.preHandle(request, response, new Object());

                assertTrue(allowed, () -> method + " " + uri + " should be allowed publicly");
                assertEquals(200, response.getStatus());
            }
        }
    }

    @Test
    @DisplayName("인증이 필요한 아이디어 생성과 사용자 정보 조회는 토큰 없이 401을 반환한다")
    void protectedEndpointsRejectAnonymousRequestsWith401() throws Exception {
        MockHttpServletRequest createIdeaReq = new MockHttpServletRequest("POST", "/api/v1/kkumz/ideas");
        MockHttpServletResponse createIdeaRes = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(createIdeaReq, createIdeaRes, new Object()));
        assertEquals(401, createIdeaRes.getStatus());
        assertTrue(createIdeaRes.getContentAsString().contains("\"code\":401"));

        MockHttpServletRequest userInfoReq = new MockHttpServletRequest("GET", "/api/v1/kkumz/sys/user/getUserInfo");
        MockHttpServletResponse userInfoRes = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(userInfoReq, userInfoRes, new Object()));
        assertEquals(401, userInfoRes.getStatus());
        assertTrue(userInfoRes.getContentAsString().contains("\"code\":401"));
    }

    @Test
    @DisplayName("로그아웃으로 Redis 세션이 폐기된 토큰 재사용은 401을 반환한다")
    void revokedSessionTokenIsRejectedWith401() throws Exception {
        String token = KkumzSystemService.issueSignedToken("admin", java.util.List.of("ROLE_ADMIN"));
        when(systemService.isSessionRevoked(token, null)).thenReturn(true);

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/kkumz/sys/user/getUserInfo");
        req.addHeader("X-Access-Token", token);
        MockHttpServletResponse res = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(req, res, new Object()));
        assertEquals(401, res.getStatus());
        assertTrue(res.getContentAsString().contains("\"code\":401"));
    }

    @Test
    @DisplayName("모더레이터 역할은 신고 심사 경로 및 대시보드·프로젝트 조회에 접근 가능하나 일반 관리자 경로는 403 차단된다")
    void moderatorCanAccessModerationAndAssignedReadRoutesOnly() throws Exception {
        String modToken = KkumzSystemService.issueSignedToken("moderator.kim", java.util.List.of("ROLE_MODERATOR"));
        when(systemService.isSessionRevoked(modToken, null)).thenReturn(false);
        when(systemService.isModeratorOrAdminUser("moderator.kim")).thenReturn(true);
        when(systemService.isAdminUser("moderator.kim")).thenReturn(false);

        MockHttpServletRequest modReq = new MockHttpServletRequest("PUT", "/api/v1/kkumz/admin/moderation/reports/rep-1/resolve");
        modReq.addHeader("X-Access-Token", modToken);
        MockHttpServletResponse modRes = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(modReq, modRes, new Object()));

        MockHttpServletRequest projReq = new MockHttpServletRequest("GET", "/api/v1/kkumz/admin/projects");
        projReq.addHeader("X-Access-Token", modToken);
        MockHttpServletResponse projRes = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(projReq, projRes, new Object()));

        MockHttpServletRequest dashReq = new MockHttpServletRequest("GET", "/api/v1/kkumz/admin/dashboard/summary");
        dashReq.addHeader("X-Access-Token", modToken);
        MockHttpServletResponse dashRes = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(dashReq, dashRes, new Object()));

        MockHttpServletRequest adminReq = new MockHttpServletRequest("GET", "/api/v1/kkumz/admin/api-keys");
        adminReq.addHeader("X-Access-Token", modToken);
        MockHttpServletResponse adminRes = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(adminReq, adminRes, new Object()));
        assertEquals(403, adminRes.getStatus());
    }
}
