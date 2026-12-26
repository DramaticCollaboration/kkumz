package com.empasy.sync.kkumz.system;

import com.empasy.sync.kkumz.config.AuthCaptchaPolicy;
import com.empasy.sync.kkumz.system.KkumzSystemDTO.SaveDictItemRequest;
import com.empasy.sync.kkumz.system.KkumzSystemDTO.SaveDictRequest;
import com.empasy.sync.kkumz.system.KkumzSystemDTO.SavePermissionRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KkumzSystemServiceDictCrudTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private AuthCaptchaPolicy authCaptchaPolicy;

    @Mock
    private KkumzCaptchaService captchaService;

    private KkumzSystemService service;

    @BeforeEach
    void setUp() {
        service = new KkumzSystemService(jdbcTemplate, authCaptchaPolicy, captchaService, Optional.empty());
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void saveDict_mergesActiveLocaleDictNameI18nWhenUpdatingPlainDictName() {
        LocaleContextHolder.setLocale(Locale.US);
        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM sys_dict WHERE id = ?"), eq(Integer.class), eq("dict_001")))
                .thenReturn(1);

        SaveDictRequest req = new SaveDictRequest();
        req.setId("dict_001");
        req.setDictCode("order_status");
        req.setDictName("Order Status V2");
        req.setDescription("updated");

        Map<String, Object> result = service.saveDict(req);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> i18nCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(
                sqlCaptor.capture(),
                eq("Order Status V2"),
                i18nCaptor.capture(),
                eq("order_status"),
                eq("updated"),
                eq("dict_001")
        );
        assertThat(sqlCaptor.getValue()).contains("COALESCE(dict_name_i18n, '{}'::jsonb) || CAST(? AS jsonb)");
        assertThat(i18nCaptor.getValue()).contains("\"en-US\":\"Order Status V2\"");
        assertThat(result.get("dictNameI18n")).isEqualTo(i18nCaptor.getValue());
    }

    @Test
    void saveDictItem_mergesItemTextI18nAndRejectsBlankItemText() {
        SaveDictItemRequest blankReq = new SaveDictItemRequest();
        blankReq.setDictId("dict_001");
        blankReq.setItemText("   ");
        assertThatThrownBy(() -> service.saveDictItem(blankReq))
                .isInstanceOf(IllegalArgumentException.class);

        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM sys_dict_item WHERE id = ?"), eq(Integer.class), eq("ditem_001")))
                .thenReturn(1);

        SaveDictItemRequest req = new SaveDictItemRequest();
        req.setId("ditem_001");
        req.setDictId("dict_001");
        req.setItemText("승인 완료");
        req.setItemValue("APPROVED");
        req.setDescription("updated item");

        Map<String, Object> result = service.saveDictItem(req);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> i18nCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(
                sqlCaptor.capture(),
                eq("승인 완료"),
                i18nCaptor.capture(),
                eq("APPROVED"),
                eq("updated item"),
                eq(1),
                eq(1),
                eq("ditem_001")
        );
        assertThat(sqlCaptor.getValue()).contains("COALESCE(item_text_i18n, '{}'::jsonb) || CAST(? AS jsonb)");
        assertThat(i18nCaptor.getValue()).contains("\"ko-KR\":\"승인 완료\"");
        assertThat(result.get("itemTextI18n")).isEqualTo(i18nCaptor.getValue());
    }

    @Test
    void savePermission_mergesNameI18nWhenExplicitI18nIsBlank() {
        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM sys_permission WHERE id = ?"), eq(Integer.class), eq("perm-kkumz-01")))
                .thenReturn(1);

        SavePermissionRequest req = new SavePermissionRequest();
        req.setId("perm-kkumz-01");
        req.setName("메뉴 V2");
        req.setNameI18n("   ");
        req.setDescriptionI18n("");
        req.setUrl("/system/dict");
        req.setComponent("system/dict/index");

        Map<String, Object> result = service.savePermission(req);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> i18nCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(
                sqlCaptor.capture(),
                eq(null),
                eq("메뉴 V2"),
                i18nCaptor.capture(),
                eq("/system/dict"),
                eq("system/dict/index"),
                eq(null),
                eq(null),
                eq(1),
                eq(null),
                eq(10.0),
                eq(null),
                eq(true),
                eq(true),
                eq(false),
                eq(1),
                eq("perm-kkumz-01")
        );
        assertThat(sqlCaptor.getValue()).contains("COALESCE(name_i18n, '{}'::jsonb) || CAST(? AS jsonb)");
        assertThat(sqlCaptor.getValue()).doesNotContain("description_i18n = CAST");
        assertThat(i18nCaptor.getValue()).contains("\"ko-KR\":\"메뉴 V2\"");
        assertThat(result.get("nameI18n")).isEqualTo(i18nCaptor.getValue());
    }
}
