package com.empasy.sync.kkumz.domain;

import com.empasy.sync.kkumz.domain.KkumzDTO.CreateCommentRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KkumzCommentSecurityAndAdminVersionTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private KkumzService service;
    private KkumzCommunityAndAdminSupport support;

    @BeforeEach
    void setUp() {
        service = new KkumzService(jdbcTemplate, new ObjectMapper(), null, null, null, null);
        support = new KkumzCommunityAndAdminSupport(service);
    }

    @Test
    @DisplayName("XSS 스크립트 및 이벤트 핸들러가 포함된 댓글은 등록 전에 차단된다")
    void addSiteComment_rejectsXssPayloadsBeforePersistence() {
        CreateCommentRequest scriptReq = new CreateCommentRequest();
        scriptReq.setContent("<script>alert(document.cookie)</script>멋진 브랜드네요");

        IllegalArgumentException ex1 = assertThrows(
                IllegalArgumentException.class,
                () -> service.addSiteComment("site-kkumz-002", scriptReq)
        );
        assertTrue(ex1.getMessage().contains("스크립트"));

        CreateCommentRequest imgOnErrorReq = new CreateCommentRequest();
        imgOnErrorReq.setContent("<img src=x onerror=alert(1)>");

        IllegalArgumentException ex2 = assertThrows(
                IllegalArgumentException.class,
                () -> service.addSiteComment("site-kkumz-002", imgOnErrorReq)
        );
        assertTrue(ex2.getMessage().contains("스크립트"));

        verify(jdbcTemplate, never()).update(contains("INSERT INTO kkumz_feed_comment"), any(Object[].class));
    }

    @Test
    @DisplayName("동적 금지어 정책에 매칭되는 비속어·스팸 댓글은 차단되고 정상 텍스트는 통과한다")
    void sanitizeAndValidateCommentContent_blocksConfiguredBannedWordsAndAllowsSafeText() {
        String bannedCsv = "도박홍보,불법토토,욕설샘플";

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> support.sanitizeAndValidateCommentContent("여기 불법토토 링크 공유합니다", bannedCsv)
        );
        assertTrue(ex.getMessage().contains("금지어"));

        String clean = support.sanitizeAndValidateCommentContent("  제품 구성이 깔끔하고 배송 안내가 명확합니다!  ", bannedCsv);
        assertEquals("제품 구성이 깔끔하고 배송 안내가 명확합니다!", clean);
    }

    @Test
    @DisplayName("관리자 아이디어 목록은 kkumz_site와 조인하여 currentStep이 아닌 실제 배포 버전을 반환한다")
    void listAdminIdeas_returnsPublishedSiteVersionSeparateFromCurrentStep() {
        Map<String, Object> ideaRow = new LinkedHashMap<>();
        ideaRow.put("id", "idea-kkumz-002");
        ideaRow.put("title", "데스크 오빗");
        ideaRow.put("currentStep", 6);
        ideaRow.put("status", "PUBLISHED");
        ideaRow.put("activeVersion", 2);
        ideaRow.put("publishedVersion", 2);
        ideaRow.put("currentVersionNo", 2);

        when(jdbcTemplate.queryForList(contains("LEFT JOIN kkumz_site s ON s.idea_id = i.id"), any(Object[].class)))
                .thenReturn(List.of(ideaRow));

        List<Map<String, Object>> result = service.listAdminIdeas(null, null, null);
        assertEquals(1, result.size());
        assertEquals(6, result.get(0).get("currentStep"));
        assertEquals(2, result.get(0).get("publishedVersion"));
        assertEquals(2, result.get(0).get("currentVersionNo"));
        verify(jdbcTemplate).queryForList(anyString(), any(Object[].class));
    }
}
