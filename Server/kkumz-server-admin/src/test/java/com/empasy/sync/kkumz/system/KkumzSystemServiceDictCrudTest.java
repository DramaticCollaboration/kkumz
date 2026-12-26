package com.empasy.sync.kkumz.system;

import com.empasy.sync.kkumz.config.AuthCaptchaPolicy;
import com.empasy.sync.kkumz.system.KkumzSystemDTO.SaveDictItemRequest;
import com.empasy.sync.kkumz.system.KkumzSystemDTO.SaveDictRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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

    @Test
    void saveDict_mergesDictNameI18nWhenUpdatingPlainDictName() {
        when(jdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM sys_dict WHERE id = ?"), eq(Integer.class), eq("dict_001")))
                .thenReturn(1);

        SaveDictRequest req = new SaveDictRequest();
        req.setId("dict_001");
        req.setDictCode("order_status");
        req.setDictName("주문 상태 V2");
        req.setDescription("updated");

        Map<String, Object> result = service.saveDict(req);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> argsCaptor = ArgumentCaptor.forClass(Object.class);
        verify(jdbcTemplate).update(sqlCaptor.capture(), argsCaptor.capture(), any(), any(), any(), any());
        assertThat(sqlCaptor.getValue()).contains("COALESCE(dict_name_i18n, '{}'::jsonb) || CAST(? AS jsonb)");
        assertThat(result.get("dictNameI18n").toString()).contains("주문 상태 V2");
    }

    @Test
    void saveDictItem_mergesItemTextI18nWhenUpdatingPlainItemText() {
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
        verify(jdbcTemplate).update(sqlCaptor.capture(), eq("승인 완료"), anyString(), eq("APPROVED"), eq("updated item"), eq(1), eq(1), eq("ditem_001"));
        assertThat(sqlCaptor.getValue()).contains("COALESCE(item_text_i18n, '{}'::jsonb) || CAST(? AS jsonb)");
        assertThat(result.get("itemTextI18n").toString()).contains("승인 완료");
    }
}
