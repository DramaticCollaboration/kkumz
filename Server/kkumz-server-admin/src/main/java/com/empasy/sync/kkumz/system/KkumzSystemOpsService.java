package com.empasy.sync.kkumz.system;

import com.empasy.sync.core.i18n.I18nJsonResolver;
import com.empasy.sync.core.i18n.SyncLocaleContext;
import com.empasy.sync.kkumz.system.KkumzSystemOpsDTO.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Kkumz 시스템 운영 확장 서비스
 * (기본 홈 라우트, 조직 부서 트리 및 부서 권한, 알림 템플릿, 작업 감사 로그, 화면 도움말 마스터)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkumzSystemOpsService {

    private static final Map<Integer, String> OPERATE_TYPE_LABELS = Map.of(
            1, "조회",
            2, "등록",
            3, "수정",
            4, "삭제",
            5, "가져오기",
            6, "내보내기"
    );

    private static final Map<String, String> CLIENT_TYPE_LABELS = Map.of(
            "WEB", "PC 웹",
            "APP", "모바일 앱",
            "API", "외부 API"
    );

    private static final Map<Integer, String> OPERATE_TYPE_LABELS_EN = Map.of(
            1, "Query",
            2, "Create",
            3, "Update",
            4, "Delete",
            5, "Import",
            6, "Export"
    );

    private static final Map<String, String> CLIENT_TYPE_LABELS_EN = Map.of(
            "WEB", "Web Browser",
            "APP", "Mobile App",
            "API", "External API"
    );

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public Map<String, Object> queryDefIndex() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, role_code, url, component, is_route, priority, status " +
                "FROM sys_role_index WHERE status = '1' ORDER BY priority ASC, create_time ASC LIMIT 1"
        );
        if (!rows.isEmpty()) {
            Map<String, Object> row = rows.get(0);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", row.get("id"));
            result.put("roleCode", row.get("role_code"));
            result.put("url", row.get("url"));
            result.put("component", row.get("component"));
            result.put("isRoute", Boolean.TRUE.equals(row.get("is_route")));
            result.put("priority", row.get("priority"));
            result.put("status", row.get("status"));
            return result;
        }
        List<Map<String, Object>> permRows = jdbcTemplate.queryForList(
                "SELECT url, component, is_route FROM sys_permission " +
                "WHERE del_flag = 0 AND menu_type = 1 ORDER BY sort_no ASC LIMIT 1"
        );
        if (permRows.isEmpty()) {
            throw new IllegalStateException("기본 홈 라우트(sys_role_index 또는 sys_permission)가 DB에 등록되어 있지 않습니다.");
        }
        Map<String, Object> fallback = permRows.get(0);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("roleCode", "DEF_INDEX_ALL");
        result.put("url", fallback.get("url"));
        result.put("component", fallback.get("component"));
        result.put("isRoute", Boolean.TRUE.equals(fallback.get("is_route")));
        result.put("status", "1");
        return result;
    }

    @Transactional
    public Map<String, Object> updateDefIndex(String url, String component, Boolean isRoute) {
        if (url == null || url.isBlank() || component == null || component.isBlank()) {
            throw new IllegalArgumentException("기본 홈 URL과 컴포넌트 경로는 필수입니다.");
        }
        boolean routeFlag = isRoute == null || isRoute;
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role_index WHERE role_code = 'DEF_INDEX_ALL'",
                Integer.class
        );
        if (exists != null && exists > 0) {
            jdbcTemplate.update(
                    "UPDATE sys_role_index SET url = ?, component = ?, is_route = ?, update_by = 'admin', update_time = CURRENT_TIMESTAMP " +
                    "WHERE role_code = 'DEF_INDEX_ALL'",
                    url.trim(), component.trim(), routeFlag
            );
        } else {
            jdbcTemplate.update(
                    "INSERT INTO sys_role_index (id, role_code, url, component, is_route, priority, status, create_by) " +
                    "VALUES (?, 'DEF_INDEX_ALL', ?, ?, ?, 1, '1', 'admin')",
                    "ridx-" + UUID.randomUUID().toString().substring(0, 8),
                    url.trim(), component.trim(), routeFlag
            );
        }
        return queryDefIndex();
    }

    public Map<String, Object> queryRoleIndexByCode(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, role_code, url, component, is_route, priority, status " +
                "FROM sys_role_index WHERE role_code = ? LIMIT 1",
                roleCode.trim()
        );
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", row.get("id"));
        res.put("roleCode", row.get("role_code"));
        res.put("url", row.get("url"));
        res.put("component", row.get("component"));
        boolean isRoute = Boolean.TRUE.equals(row.get("is_route"));
        res.put("isRoute", isRoute);
        res.put("route", isRoute);
        res.put("priority", row.get("priority"));
        res.put("status", row.get("status"));
        return res;
    }

    @Transactional
    public Map<String, Object> saveRoleIndex(SaveRoleIndexRequest req, boolean isUpdate) {
        if (req == null || req.getRoleCode() == null || req.getRoleCode().isBlank()) {
            throw new IllegalArgumentException("역할 코드(roleCode)는 필수입니다.");
        }
        if (req.getUrl() == null || req.getUrl().isBlank() || req.getComponent() == null || req.getComponent().isBlank()) {
            throw new IllegalArgumentException("홈 URL과 컴포넌트 경로는 필수입니다.");
        }
        String roleCode = req.getRoleCode().trim();
        boolean routeFlag = req.getRoute() != null ? req.getRoute() : (req.getIsRoute() == null || req.getIsRoute());
        int priority = req.getPriority() != null ? req.getPriority() : 1;
        String status = (req.getStatus() != null && !req.getStatus().isBlank()) ? req.getStatus().trim() : "1";

        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role_index WHERE role_code = ?",
                Integer.class, roleCode
        );
        if ((exists != null && exists > 0) || isUpdate) {
            jdbcTemplate.update(
                    "UPDATE sys_role_index SET url = ?, component = ?, is_route = ?, priority = ?, status = ?, update_by = 'admin', update_time = CURRENT_TIMESTAMP WHERE role_code = ?",
                    req.getUrl().trim(), req.getComponent().trim(), routeFlag, priority, status, roleCode
            );
        } else {
            jdbcTemplate.update(
                    "INSERT INTO sys_role_index (id, role_code, url, component, is_route, priority, status, create_by) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, 'admin')",
                    "ridx-" + UUID.randomUUID().toString().substring(0, 8),
                    roleCode, req.getUrl().trim(), req.getComponent().trim(), routeFlag, priority, status
            );
        }
        return queryRoleIndexByCode(roleCode);
    }

    public List<Map<String, Object>> queryDepartTreeList() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT d.*, (SELECT COUNT(*) FROM sys_depart c WHERE c.parent_id = d.id AND c.del_flag = 0) AS child_count " +
                "FROM sys_depart d WHERE d.del_flag = 0 ORDER BY d.depart_order ASC, d.create_time ASC"
        );
        Map<String, Map<String, Object>> nodeMap = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> node = mapDepartNode(row);
            node.put("children", new ArrayList<Map<String, Object>>());
            nodeMap.put(String.valueOf(node.get("id")), node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> node : nodeMap.values()) {
            Object parentObj = node.get("parentId");
            String pid = parentObj != null ? String.valueOf(parentObj).trim() : "";
            if (!pid.isBlank() && nodeMap.containsKey(pid)) {
                Map<String, Object> parent = nodeMap.get(pid);
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                children.add(node);
                parent.put("isLeaf", false);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    public byte[] exportDepartsCsv() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, parent_id, depart_name, depart_name_en, org_code, org_category, depart_order, status " +
                "FROM sys_depart WHERE del_flag = 0 ORDER BY depart_order ASC, create_time ASC"
        );
        List<List<Object>> csvRows = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            csvRows.add(List.of(
                    r.get("id") != null ? r.get("id") : "",
                    r.get("parent_id") != null ? r.get("parent_id") : "",
                    r.get("depart_name") != null ? r.get("depart_name") : "",
                    r.get("depart_name_en") != null ? r.get("depart_name_en") : "",
                    r.get("org_code") != null ? r.get("org_code") : "",
                    r.get("org_category") != null ? r.get("org_category") : "",
                    r.get("depart_order") != null ? r.get("depart_order") : 0,
                    r.get("status") != null ? r.get("status") : "1"
            ));
        }
        return KkumzSystemService.toCsvBytes(
                List.of("id", "parentId", "departName", "departNameEn", "orgCode", "orgCategory", "departOrder", "status"),
                csvRows
        );
    }

    public Map<String, Object> queryDepartDataRule(String functionId, String departId) {
        List<Map<String, Object>> rules = jdbcTemplate.queryForList(
                "SELECT id, permission_id AS \"permissionId\", rule_name AS \"ruleName\", rule_column AS \"ruleColumn\", " +
                "rule_conditions AS \"ruleConditions\", rule_value AS \"ruleValue\", status " +
                "FROM sys_permission_data_rule WHERE permission_id = ? AND status = '1' ORDER BY create_time ASC",
                functionId
        );
        List<String> checkedRows = jdbcTemplate.queryForList(
                "SELECT COALESCE(data_rule_ids, '') FROM sys_depart_permission WHERE depart_id = ? AND permission_id = ? LIMIT 1",
                String.class, departId, functionId
        );
        String drChecked = checkedRows.isEmpty() ? "" : checkedRows.get(0);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("datarule", rules);
        res.put("drChecked", drChecked);
        return res;
    }

    @Transactional
    public void saveDepartDataRule(String departId, String permissionId, String dataRuleIds) {
        if (departId == null || departId.isBlank() || permissionId == null || permissionId.isBlank()) {
            throw new IllegalArgumentException("부서 식별자(departId)와 권한 식별자(permissionId)는 필수입니다.");
        }
        int updated = jdbcTemplate.update(
                "UPDATE sys_depart_permission SET data_rule_ids = ? WHERE depart_id = ? AND permission_id = ?",
                dataRuleIds != null ? dataRuleIds.trim() : "", departId.trim(), permissionId.trim()
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    "INSERT INTO sys_depart_permission (id, depart_id, permission_id, data_rule_ids) VALUES (?, ?, ?, ?)",
                    "sdp-" + UUID.randomUUID().toString().substring(0, 12),
                    departId.trim(), permissionId.trim(), dataRuleIds != null ? dataRuleIds.trim() : ""
            );
        }
    }

    public List<Map<String, Object>> queryDepartTreeSync(String pid, String ids) {
        List<Map<String, Object>> rows;
        if (ids != null && !ids.isBlank()) {
            List<String> idList = Arrays.stream(ids.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
            if (idList.isEmpty()) {
                return Collections.emptyList();
            }
            String placeholders = String.join(",", Collections.nCopies(idList.size(), "?"));
            rows = jdbcTemplate.queryForList(
                    "SELECT d.*, (SELECT COUNT(*) FROM sys_depart c WHERE c.parent_id = d.id AND c.del_flag = 0) AS child_count " +
                    "FROM sys_depart d WHERE d.del_flag = 0 AND d.id IN (" + placeholders + ") ORDER BY d.depart_order ASC, d.create_time ASC",
                    idList.toArray()
            );
        } else if (pid != null && !pid.isBlank()) {
            rows = jdbcTemplate.queryForList(
                    "SELECT d.*, (SELECT COUNT(*) FROM sys_depart c WHERE c.parent_id = d.id AND c.del_flag = 0) AS child_count " +
                    "FROM sys_depart d WHERE d.del_flag = 0 AND d.parent_id = ? ORDER BY d.depart_order ASC, d.create_time ASC",
                    pid.trim()
            );
        } else {
            rows = jdbcTemplate.queryForList(
                    "SELECT d.*, (SELECT COUNT(*) FROM sys_depart c WHERE c.parent_id = d.id AND c.del_flag = 0) AS child_count " +
                    "FROM sys_depart d WHERE d.del_flag = 0 AND (d.parent_id IS NULL OR d.parent_id = '') ORDER BY d.depart_order ASC, d.create_time ASC"
            );
        }
        return rows.stream().map(this::mapDepartNode).toList();
    }

    public List<Map<String, Object>> searchDepartsByKeywords(String keyWord) {
        String kw = keyWord == null ? "" : keyWord.trim();
        if (kw.isEmpty()) {
            return queryDepartTreeSync(null, null);
        }
        String pattern = "%" + kw.toLowerCase() + "%";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT d.*, (SELECT COUNT(*) FROM sys_depart c WHERE c.parent_id = d.id AND c.del_flag = 0) AS child_count " +
                "FROM sys_depart d WHERE d.del_flag = 0 AND (LOWER(d.depart_name) LIKE ? OR LOWER(d.org_code) LIKE ?) " +
                "ORDER BY d.depart_order ASC, d.create_time ASC",
                pattern, pattern
        );
        return rows.stream().map(this::mapDepartNode).toList();
    }

    @Transactional
    public Map<String, Object> saveDepart(SaveDepartRequest req, boolean isUpdate) {
        if (req == null || req.getDepartName() == null || req.getDepartName().isBlank()) {
            throw new IllegalArgumentException("부서명은 필수입니다.");
        }
        String departId = (req.getId() != null && !req.getId().isBlank())
                ? req.getId().trim()
                : "dept-" + UUID.randomUUID().toString().substring(0, 8);
        String parentId = (req.getParentId() != null && !req.getParentId().isBlank()) ? req.getParentId().trim() : null;
        String orgCategory = (req.getOrgCategory() != null && !req.getOrgCategory().isBlank()) ? req.getOrgCategory().trim() : (parentId == null ? "1" : "2");
        String orgType = (req.getOrgType() != null && !req.getOrgType().isBlank()) ? req.getOrgType().trim() : orgCategory;
        String orgCode = (req.getOrgCode() != null && !req.getOrgCode().isBlank())
                ? req.getOrgCode().trim()
                : "ORG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        int order = req.getDepartOrder() != null ? req.getDepartOrder() : 0;
        String status = (req.getStatus() != null && !req.getStatus().isBlank()) ? req.getStatus().trim() : "1";

        if (isUpdate) {
            jdbcTemplate.update(
                    "UPDATE sys_depart SET parent_id = ?, depart_name = ?, depart_name_en = ?, depart_order = ?, " +
                    "description = ?, org_category = ?, org_type = ?, org_code = ?, mobile = ?, fax = ?, address = ?, memo = ?, " +
                    "status = ?, update_by = 'admin', update_time = CURRENT_TIMESTAMP WHERE id = ?",
                    parentId, req.getDepartName().trim(), req.getDepartNameEn(), order,
                    req.getDescription(), orgCategory, orgType, orgCode, req.getMobile(), req.getFax(),
                    req.getAddress(), req.getMemo(), status, departId
            );
        } else {
            jdbcTemplate.update(
                    "INSERT INTO sys_depart (id, parent_id, depart_name, depart_name_en, depart_order, description, " +
                    "org_category, org_type, org_code, mobile, fax, address, memo, status, del_flag, create_by) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 'admin')",
                    departId, parentId, req.getDepartName().trim(), req.getDepartNameEn(), order,
                    req.getDescription(), orgCategory, orgType, orgCode, req.getMobile(), req.getFax(),
                    req.getAddress(), req.getMemo(), status
            );
        }
        return Map.of("id", departId, "departName", req.getDepartName().trim(), "orgCode", orgCode);
    }

    @Transactional
    public void deleteDepart(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        jdbcTemplate.update("UPDATE sys_depart SET del_flag = 1, update_time = CURRENT_TIMESTAMP WHERE id = ? OR parent_id = ?", id.trim(), id.trim());
    }

    @Transactional
    public void deleteDepartBatch(String ids) {
        if (ids == null || ids.isBlank()) {
            return;
        }
        for (String id : ids.split(",")) {
            if (!id.trim().isEmpty()) {
                deleteDepart(id.trim());
            }
        }
    }

    public Map<String, Object> queryPermissionTreeList() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, parent_id, name, name_i18n, icon, menu_type, rule_flag, sort_no " +
                "FROM sys_permission WHERE del_flag = 0 ORDER BY sort_no ASC, id ASC"
        );
        Map<String, Map<String, Object>> nodeMap = new LinkedHashMap<>();
        List<String> allIds = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String id = String.valueOf(row.get("id"));
            String nameI18n = row.get("name_i18n") != null ? row.get("name_i18n").toString() : null;
            String baseName = row.get("name") != null ? row.get("name").toString() : id;
            String localizedTitle = I18nJsonResolver.resolveCurrent(nameI18n, baseName);
            allIds.add(id);
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", id);
            node.put("key", id);
            node.put("value", id);
            node.put("title", localizedTitle);
            node.put("slotTitle", localizedTitle);
            node.put("nameI18n", nameI18n);
            node.put("parentId", row.get("parent_id"));
            node.put("icon", row.get("icon"));
            node.put("ruleFlag", row.get("rule_flag"));
            node.put("isLeaf", true);
            node.put("children", new ArrayList<Map<String, Object>>());
            nodeMap.put(id, node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> node : nodeMap.values()) {
            Object parentObj = node.get("parentId");
            String parentId = parentObj != null ? String.valueOf(parentObj) : "";
            if (!parentId.isBlank() && nodeMap.containsKey(parentId)) {
                Map<String, Object> parent = nodeMap.get(parentId);
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                children.add(node);
                parent.put("isLeaf", false);
            } else {
                roots.add(node);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("treeList", roots);
        result.put("ids", allIds);
        return result;
    }

    public List<String> queryDepartPermission(String departId) {
        if (departId == null || departId.isBlank()) {
            return Collections.emptyList();
        }
        return jdbcTemplate.queryForList(
                "SELECT permission_id FROM sys_depart_permission WHERE depart_id = ?",
                String.class,
                departId.trim()
        );
    }

    @Transactional
    public void saveDepartPermission(SaveDepartPermissionRequest req) {
        if (req == null || req.getDepartId() == null || req.getDepartId().isBlank()) {
            throw new IllegalArgumentException("부서 식별자(departId)는 필수입니다.");
        }
        String departId = req.getDepartId().trim();
        jdbcTemplate.update("DELETE FROM sys_depart_permission WHERE depart_id = ?", departId);
        if (req.getPermissionIds() != null && !req.getPermissionIds().isBlank()) {
            for (String permId : req.getPermissionIds().split(",")) {
                String trimmed = permId.trim();
                if (!trimmed.isEmpty()) {
                    jdbcTemplate.update(
                            "INSERT INTO sys_depart_permission (id, depart_id, permission_id) VALUES (?, ?, ?)",
                            "sdp-" + UUID.randomUUID().toString().substring(0, 12),
                            departId,
                            trimmed
                    );
                }
            }
        }
    }

    public Map<String, Object> listMessageTemplates(String templateName, String templateCode, String templateType, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, template_name, template_code, template_type, template_content, template_test_json, use_status, create_by, create_time, update_time " +
                "FROM sys_message_template WHERE 1=1"
        );
        List<Object> params = new ArrayList<>();
        if (templateName != null && !templateName.isBlank()) {
            sql.append(" AND LOWER(template_name) LIKE ?");
            params.add("%" + stripWildcards(templateName).toLowerCase() + "%");
        }
        if (templateCode != null && !templateCode.isBlank()) {
            sql.append(" AND LOWER(template_code) LIKE ?");
            params.add("%" + stripWildcards(templateCode).toLowerCase() + "%");
        }
        if (templateType != null && !templateType.isBlank()) {
            sql.append(" AND template_type = ?");
            params.add(templateType.trim());
        }
        sql.append(" ORDER BY create_time DESC, id ASC");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString(), params.toArray());
        List<Map<String, Object>> mapped = rows.stream().map(row -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.get("id"));
            item.put("templateName", row.get("template_name"));
            item.put("templateCode", row.get("template_code"));
            item.put("templateType", row.get("template_type"));
            item.put("templateContent", row.get("template_content"));
            item.put("templateTestJson", row.get("template_test_json"));
            item.put("useStatus", row.get("use_status"));
            item.put("createBy", row.get("create_by"));
            item.put("createTime", formatTimestamp(row.get("create_time")));
            item.put("updateTime", formatTimestamp(row.get("update_time")));
            return item;
        }).toList();
        return toPageResult(mapped, pageNo, pageSize);
    }

    @Transactional
    public Map<String, Object> saveMessageTemplate(SaveMessageTemplateRequest req, boolean isUpdate) {
        if (req == null) {
            throw new IllegalArgumentException("템플릿 요청 본문은 필수입니다.");
        }
        String id = (req.getId() != null && !req.getId().isBlank())
                ? req.getId().trim()
                : "msgtpl-" + UUID.randomUUID().toString().substring(0, 8);

        if (isUpdate) {
            List<Map<String, Object>> existingRows = jdbcTemplate.queryForList(
                    "SELECT id, template_name, template_code, template_type, template_content, template_test_json, use_status " +
                    "FROM sys_message_template WHERE id = ? LIMIT 1",
                    id
            );
            if (!existingRows.isEmpty()) {
                Map<String, Object> cur = existingRows.get(0);
                String code = (req.getTemplateCode() != null && !req.getTemplateCode().isBlank())
                        ? req.getTemplateCode().trim()
                        : String.valueOf(cur.get("template_code"));
                String name = (req.getTemplateName() != null && !req.getTemplateName().isBlank())
                        ? req.getTemplateName().trim()
                        : String.valueOf(cur.get("template_name"));
                String type = (req.getTemplateType() != null && !req.getTemplateType().isBlank())
                        ? req.getTemplateType().trim()
                        : String.valueOf(cur.get("template_type"));
                String content = req.getTemplateContent() != null
                        ? req.getTemplateContent()
                        : (cur.get("template_content") != null ? String.valueOf(cur.get("template_content")) : "");
                String testJson = req.getTemplateTestJson() != null
                        ? req.getTemplateTestJson()
                        : (cur.get("template_test_json") != null ? String.valueOf(cur.get("template_test_json")) : null);
                String useStatus = (req.getUseStatus() != null && !req.getUseStatus().isBlank())
                        ? req.getUseStatus().trim()
                        : String.valueOf(cur.get("use_status"));
                jdbcTemplate.update(
                        "UPDATE sys_message_template SET template_name = ?, template_code = ?, template_type = ?, " +
                        "template_content = ?, template_test_json = ?, use_status = ?, update_by = 'admin', update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        name, code, type, content, testJson, useStatus, id
                );
                return Map.of("id", id, "templateCode", code, "useStatus", useStatus);
            }
        }

        if (req.getTemplateCode() == null || req.getTemplateCode().isBlank()) {
            throw new IllegalArgumentException("템플릿 코드는 필수입니다.");
        }
        if (req.getTemplateName() == null || req.getTemplateName().isBlank()) {
            throw new IllegalArgumentException("템플릿 제목은 필수입니다.");
        }
        String type = (req.getTemplateType() != null && !req.getTemplateType().isBlank()) ? req.getTemplateType().trim() : "4";
        String content = req.getTemplateContent() != null ? req.getTemplateContent() : "";
        String useStatus = (req.getUseStatus() != null && !req.getUseStatus().isBlank()) ? req.getUseStatus().trim() : "0";

        jdbcTemplate.update(
                "INSERT INTO sys_message_template (id, template_name, template_code, template_type, template_content, template_test_json, use_status, create_by) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, 'admin')",
                id, req.getTemplateName().trim(), req.getTemplateCode().trim(), type,
                content, req.getTemplateTestJson(), useStatus
        );
        return Map.of("id", id, "templateCode", req.getTemplateCode().trim());
    }

    public byte[] exportMessageTemplatesCsv(String templateName, String templateCode, String templateType) {
        Map<String, Object> page = listMessageTemplates(templateName, templateCode, templateType, 1, 10000);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.getOrDefault("records", List.of());
        List<List<Object>> csvRows = new ArrayList<>();
        for (Map<String, Object> r : records) {
            csvRows.add(List.of(
                    r.get("id") != null ? r.get("id") : "",
                    r.get("templateCode") != null ? r.get("templateCode") : "",
                    r.get("templateName") != null ? r.get("templateName") : "",
                    r.get("templateType") != null ? r.get("templateType") : "",
                    r.get("useStatus") != null ? r.get("useStatus") : "",
                    r.get("templateContent") != null ? r.get("templateContent") : ""
            ));
        }
        return KkumzSystemService.toCsvBytes(
                List.of("id", "templateCode", "templateName", "templateType", "useStatus", "templateContent"),
                csvRows
        );
    }

    @Transactional
    public void deleteMessageTemplate(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        jdbcTemplate.update("DELETE FROM sys_message_template WHERE id = ?", id.trim());
    }

    @Transactional
    public void deleteMessageTemplateBatch(String ids) {
        if (ids == null || ids.isBlank()) {
            return;
        }
        for (String id : ids.split(",")) {
            if (!id.trim().isEmpty()) {
                deleteMessageTemplate(id.trim());
            }
        }
    }

    @Transactional
    public Map<String, Object> sendTestMessage(SendMessageTestRequest req) {
        if (req == null || req.getTemplateCode() == null || req.getTemplateCode().isBlank()) {
            throw new IllegalArgumentException("발송할 템플릿 코드가 필요합니다.");
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, template_name, template_content FROM sys_message_template WHERE template_code = ?",
                req.getTemplateCode().trim()
        );
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("등록되지 않은 메시지 템플릿 코드입니다: " + req.getTemplateCode());
        }
        String actorUsername = resolveCurrentUsernameFromRequest();
        String actorUserId = resolveUserIdByUsername(actorUsername);
        String clientIp = resolveClientIpFromRequest();
        String receiver = (req.getReceiver() != null && !req.getReceiver().isBlank())
                ? req.getReceiver().trim()
                : actorUsername;
        String logId = "log-" + UUID.randomUUID().toString().substring(0, 10);
        jdbcTemplate.update(
                "INSERT INTO sys_log (id, log_type, log_content, operate_type, userid, username, ip, method, request_url, request_param, client_type, cost_time) " +
                "VALUES (?, 2, ?, 2, ?, ?, ?, 'POST', '/api/v1/kkumz/sys/message/sysMessageTemplate/sendMsg', ?, 'WEB', 12)",
                logId,
                "알림 템플릿 테스트 발송: " + req.getTemplateCode().trim() + " -> " + receiver,
                actorUserId,
                actorUsername,
                clientIp,
                req.getTestData() != null ? req.getTestData() : "{}"
        );
        return Map.of("logId", logId, "templateCode", req.getTemplateCode().trim(), "receiver", receiver);
    }

    private String resolveCurrentUsernameFromRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            String xToken = request.getHeader("X-Access-Token");
            String authHeader = request.getHeader("Authorization");
            String paramToken = request.getParameter("token");
            String primaryToken = (xToken != null && !xToken.isBlank()) ? xToken : paramToken;
            String extracted = KkumzSystemService.extractUsernameFromToken(primaryToken, authHeader);
            if (extracted != null && !extracted.isBlank()) {
                return extracted.trim();
            }
        }
        return "";
    }

    private String resolveUserIdByUsername(String username) {
        if (username == null || username.isBlank()) {
            return "";
        }
        try {
            List<Map<String, Object>> users = jdbcTemplate.queryForList(
                    "SELECT id FROM sys_user WHERE LOWER(username) = LOWER(?) AND del_flag = 0 LIMIT 1",
                    username
            );
            if (!users.isEmpty() && users.get(0).get("id") != null) {
                return String.valueOf(users.get(0).get("id"));
            }
        } catch (Exception e) {
            log.debug("Failed to resolve userId for username={}: {}", username, e.getMessage());
        }
        return "";
    }

    private String resolveClientIpFromRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                String first = forwarded.split(",")[0].trim();
                if (!first.isBlank()) {
                    return first;
                }
            }
            String realIp = request.getHeader("X-Real-IP");
            if (realIp != null && !realIp.isBlank()) {
                return realIp.trim();
            }
            String remoteAddr = request.getRemoteAddr();
            if (remoteAddr != null && !remoteAddr.isBlank()) {
                return remoteAddr.trim();
            }
        }
        return "";
    }

    public Map<String, Object> listLogs(
            Integer logType,
            String keyWord,
            Integer operateType,
            String createTimeBegin,
            String createTimeEnd,
            int pageNo,
            int pageSize
    ) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, log_type, log_content, operate_type, userid, username, ip, method, request_url, request_param, client_type, cost_time, create_time " +
                "FROM sys_log WHERE 1=1"
        );
        List<Object> params = new ArrayList<>();
        if (logType != null) {
            sql.append(" AND log_type = ?");
            params.add(logType);
        }
        if (operateType != null) {
            sql.append(" AND operate_type = ?");
            params.add(operateType);
        }
        if (keyWord != null && !keyWord.isBlank()) {
            String pattern = "%" + stripWildcards(keyWord).toLowerCase() + "%";
            sql.append(" AND (LOWER(log_content) LIKE ? OR LOWER(COALESCE(username, '')) LIKE ? OR LOWER(COALESCE(request_url, '')) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (createTimeBegin != null && !createTimeBegin.isBlank()) {
            String trimmedBegin = createTimeBegin.trim();
            String boundBegin = trimmedBegin.length() == 10 ? trimmedBegin + " 00:00:00" : trimmedBegin;
            sql.append(" AND create_time >= CAST(? AS TIMESTAMP WITH TIME ZONE)");
            params.add(boundBegin);
        }
        if (createTimeEnd != null && !createTimeEnd.isBlank()) {
            String trimmedEnd = createTimeEnd.trim();
            String boundEnd = trimmedEnd.length() == 10 ? trimmedEnd + " 23:59:59.999" : trimmedEnd;
            sql.append(" AND create_time <= CAST(? AS TIMESTAMP WITH TIME ZONE)");
            params.add(boundEnd);
        }
        sql.append(" ORDER BY create_time DESC, id DESC");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString(), params.toArray());
        List<Map<String, Object>> mapped = rows.stream().map(row -> {
            Integer opType = row.get("operate_type") instanceof Number n ? n.intValue() : null;
            String clientType = row.get("client_type") != null ? String.valueOf(row.get("client_type")) : "WEB";
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.get("id"));
            item.put("logType", row.get("log_type"));
            item.put("logContent", row.get("log_content"));
            boolean isEnglish = SyncLocaleContext.isEnglish();
            Map<Integer, String> opLabels = isEnglish ? OPERATE_TYPE_LABELS_EN : OPERATE_TYPE_LABELS;
            Map<String, String> clientLabels = isEnglish ? CLIENT_TYPE_LABELS_EN : CLIENT_TYPE_LABELS;
            item.put("operateType", opType);
            item.put("operateType_dictText", opType != null ? opLabels.getOrDefault(opType, String.valueOf(opType)) : "");
            item.put("userid", row.get("userid"));
            item.put("username", row.get("username"));
            item.put("ip", row.get("ip"));
            item.put("method", row.get("method"));
            item.put("requestUrl", row.get("request_url"));
            item.put("requestParam", row.get("request_param"));
            item.put("clientType", clientType);
            item.put("clientType_dictText", clientLabels.getOrDefault(clientType, clientType));
            item.put("costTime", row.get("cost_time"));
            item.put("createTime", formatTimestamp(row.get("create_time")));
            return item;
        }).toList();
        return toPageResult(mapped, pageNo, pageSize);
    }

    public Map<String, Object> getHelpGuide(String appCode, String path, String routeName) {
        String resolvedApp = (appCode != null && !appCode.isBlank()) ? appCode.trim() : "KKUMZ";
        String currentLocale = SyncLocaleContext.currentLocaleTag();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM sys_page_help WHERE del_flag = 0 AND app_code = ? AND (page_key = ? OR route_name = ?) " +
                "ORDER BY CASE WHEN locale = ? THEN 0 WHEN locale = 'ko-KR' THEN 1 ELSE 2 END, sort_order ASC LIMIT 1",
                resolvedApp, path != null ? path.trim() : "", routeName != null ? routeName.trim() : "", currentLocale
        );
        if (rows.isEmpty()) {
            return null;
        }
        return mapPageHelp(rows.get(0));
    }

    public List<Map<String, Object>> listPageHelp(String appCode, String category, String keyword, String status) {
        StringBuilder sql = new StringBuilder("SELECT * FROM sys_page_help WHERE del_flag = 0");
        List<Object> params = new ArrayList<>();
        if (appCode != null && !appCode.isBlank()) {
            sql.append(" AND app_code = ?");
            params.add(appCode.trim());
        }
        if (category != null && !category.isBlank()) {
            sql.append(" AND LOWER(category) LIKE ?");
            params.add("%" + category.trim().toLowerCase() + "%");
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND status = ?");
            params.add(status.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(title) LIKE ? OR LOWER(page_key) LIKE ? OR LOWER(summary) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        sql.append(" ORDER BY CASE WHEN help_type = 'SYSTEM' THEN 0 ELSE 1 END, sort_order ASC, update_time DESC");
        return jdbcTemplate.queryForList(sql.toString(), params.toArray())
                .stream()
                .map(this::mapPageHelp)
                .toList();
    }

    public Map<String, Object> getHelpById(String id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM sys_page_help WHERE id = ? AND del_flag = 0",
                id
        );
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("도움말 항목을 찾을 수 없습니다: " + id);
        }
        return mapPageHelp(rows.get(0));
    }

    @Transactional
    public Map<String, Object> savePageHelp(SavePageHelpRequest req) {
        if (req == null || req.getPageKey() == null || req.getPageKey().isBlank()) {
            throw new IllegalArgumentException("화면 경로(pageKey)는 필수입니다.");
        }
        if (req.getTitle() == null || req.getTitle().isBlank()) {
            throw new IllegalArgumentException("도움말 제목(title)은 필수입니다.");
        }
        String id = (req.getId() != null && !req.getId().isBlank())
                ? req.getId().trim()
                : "help_kkumz_" + UUID.randomUUID().toString().substring(0, 8);
        String appCode = (req.getAppCode() != null && !req.getAppCode().isBlank()) ? req.getAppCode().trim() : "KKUMZ";
        String helpType = (req.getHelpType() != null && "SYSTEM".equalsIgnoreCase(req.getHelpType().trim()))
                ? "SYSTEM"
                : "SCREEN";
        String category = (req.getCategory() != null && !req.getCategory().isBlank()) ? req.getCategory().trim() : "시스템 관리";
        String summary = req.getSummary() != null ? req.getSummary() : "";
        String overview = req.getOverview() != null ? req.getOverview() : "";
        String status = (req.getStatus() != null && !req.getStatus().isBlank()) ? req.getStatus().trim() : "ACTIVE";
        int sortOrder = req.getSortOrder() != null ? req.getSortOrder() : 0;

        String featuresJson = toJsonText(req.getFeaturesJson(), req.getFeatures(), "[]");
        String lineageJson = toJsonText(req.getLineageJson(), req.getLineage(), "{}");
        String formulasJson = toJsonText(req.getFormulasJson(), req.getFormulas(), "[]");
        String stepsJson = toJsonText(req.getStepsJson(), req.getSteps(), "[]");
        String relatedJson = toJsonText(req.getRelatedScreensJson(), req.getRelatedScreens(), "[]");
        String tipsJson = toJsonText(req.getTipsJson(), req.getTips(), "[]");
        String warningsJson = toJsonText(req.getWarningsJson(), req.getWarnings(), "[]");
        String faqJson = toJsonText(req.getFaqJson(), req.getFaq(), "[]");

        Integer exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_page_help WHERE id = ?", Integer.class, id);
        if (exists != null && exists > 0) {
            jdbcTemplate.update(
                    "UPDATE sys_page_help SET app_code = ?, help_type = ?, page_key = ?, route_name = ?, title = ?, category = ?, icon = ?, " +
                    "summary = ?, overview = ?, features_json = CAST(? AS jsonb), lineage_json = CAST(? AS jsonb), " +
                    "formulas_json = CAST(? AS jsonb), steps_json = CAST(? AS jsonb), related_screens_json = CAST(? AS jsonb), " +
                    "tips_json = CAST(? AS jsonb), warnings_json = CAST(? AS jsonb), faq_json = CAST(? AS jsonb), " +
                    "ai_prompt_hint = ?, status = ?, sort_order = ?, del_flag = 0, update_by = 'admin', update_time = CURRENT_TIMESTAMP WHERE id = ?",
                    appCode, helpType, req.getPageKey().trim(), req.getRouteName(), req.getTitle().trim(), category, req.getIcon(),
                    summary, overview, featuresJson, lineageJson, formulasJson, stepsJson, relatedJson,
                    tipsJson, warningsJson, faqJson, req.getAiPromptHint(), status, sortOrder, id
            );
        } else {
            jdbcTemplate.update(
                    "INSERT INTO sys_page_help (id, app_code, help_type, page_key, route_name, title, category, icon, summary, overview, " +
                    "features_json, lineage_json, formulas_json, steps_json, related_screens_json, tips_json, warnings_json, faq_json, " +
                    "ai_prompt_hint, status, sort_order, del_flag, create_by) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb), " +
                    "CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb), ?, ?, ?, 0, 'admin')",
                    id, appCode, helpType, req.getPageKey().trim(), req.getRouteName(), req.getTitle().trim(), category, req.getIcon(),
                    summary, overview, featuresJson, lineageJson, formulasJson, stepsJson, relatedJson,
                    tipsJson, warningsJson, faqJson, req.getAiPromptHint(), status, sortOrder
            );
        }
        return getHelpById(id);
    }

    @Transactional
    public void deletePageHelp(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        jdbcTemplate.update("UPDATE sys_page_help SET del_flag = 1, update_time = CURRENT_TIMESTAMP WHERE id = ?", id.trim());
    }

    @Transactional
    public void deletePageHelpBatch(String ids) {
        if (ids == null || ids.isBlank()) {
            return;
        }
        for (String id : ids.split(",")) {
            if (!id.trim().isEmpty()) {
                deletePageHelp(id.trim());
            }
        }
    }

    private Map<String, Object> mapDepartNode(Map<String, Object> row) {
        String id = String.valueOf(row.get("id"));
        String name = String.valueOf(row.get("depart_name"));
        String nameEn = row.get("depart_name_en") != null ? String.valueOf(row.get("depart_name_en")) : null;
        String displayTitle = (SyncLocaleContext.isEnglish() && nameEn != null && !nameEn.isBlank()) ? nameEn : name;
        long childCount = row.get("child_count") instanceof Number n ? n.longValue() : 0L;
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("id", id);
        node.put("key", id);
        node.put("value", id);
        node.put("title", displayTitle);
        node.put("departName", displayTitle);
        node.put("departNameEn", nameEn);
        node.put("parentId", row.get("parent_id"));
        node.put("orgCode", row.get("org_code"));
        node.put("orgCategory", row.get("org_category"));
        node.put("orgType", row.get("org_type"));
        node.put("departOrder", row.get("depart_order"));
        node.put("description", row.get("description"));
        node.put("mobile", row.get("mobile"));
        node.put("fax", row.get("fax"));
        node.put("address", row.get("address"));
        node.put("memo", row.get("memo"));
        node.put("status", row.get("status"));
        node.put("isLeaf", childCount == 0L);
        return node;
    }

    private Map<String, Object> mapPageHelp(Map<String, Object> row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", row.get("id"));
        item.put("appCode", row.get("app_code"));
        Object rawHelpType = row.get("help_type");
        item.put("helpType", rawHelpType != null && "SYSTEM".equalsIgnoreCase(rawHelpType.toString().trim()) ? "SYSTEM" : "SCREEN");
        item.put("pageKey", row.get("page_key"));
        item.put("routeName", row.get("route_name"));
        item.put("title", row.get("title"));
        item.put("category", row.get("category"));
        item.put("icon", row.get("icon"));
        item.put("summary", row.get("summary"));
        item.put("overview", row.get("overview"));

        String featuresStr = asJsonString(row.get("features_json"), "[]");
        String lineageStr = asJsonString(row.get("lineage_json"), "{}");
        String formulasStr = asJsonString(row.get("formulas_json"), "[]");
        String stepsStr = asJsonString(row.get("steps_json"), "[]");
        String relatedStr = asJsonString(row.get("related_screens_json"), "[]");
        String tipsStr = asJsonString(row.get("tips_json"), "[]");
        String warningsStr = asJsonString(row.get("warnings_json"), "[]");
        String faqStr = asJsonString(row.get("faq_json"), "[]");

        item.put("featuresJson", featuresStr);
        item.put("lineageJson", lineageStr);
        item.put("formulasJson", formulasStr);
        item.put("stepsJson", stepsStr);
        item.put("relatedScreensJson", relatedStr);
        item.put("tipsJson", tipsStr);
        item.put("warningsJson", warningsStr);
        item.put("faqJson", faqStr);

        item.put("features", parseJsonObject(featuresStr, Collections.emptyList()));
        item.put("lineage", parseJsonObject(lineageStr, Collections.emptyMap()));
        item.put("formulas", parseJsonObject(formulasStr, Collections.emptyList()));
        item.put("steps", parseJsonObject(stepsStr, Collections.emptyList()));
        item.put("relatedScreens", parseJsonObject(relatedStr, Collections.emptyList()));
        item.put("tips", parseJsonObject(tipsStr, Collections.emptyList()));
        item.put("warnings", parseJsonObject(warningsStr, Collections.emptyList()));
        item.put("faq", parseJsonObject(faqStr, Collections.emptyList()));

        item.put("aiPromptHint", row.get("ai_prompt_hint"));
        item.put("status", row.get("status"));
        item.put("sortOrder", row.get("sort_order"));
        item.put("updateTime", formatTimestamp(row.get("update_time")));
        return item;
    }

    private String toJsonText(String rawJson, Object structured, String defaultVal) {
        if (rawJson != null && !rawJson.isBlank()) {
            return rawJson.trim();
        }
        if (structured != null) {
            try {
                return objectMapper.writeValueAsString(structured);
            } catch (Exception e) {
                throw new IllegalArgumentException("JSON 직렬화에 실패했습니다: " + e.getMessage(), e);
            }
        }
        return defaultVal;
    }

    private String asJsonString(Object val, String defaultVal) {
        if (val == null) {
            return defaultVal;
        }
        String text = val.toString();
        return text.isBlank() ? defaultVal : text;
    }

    private Object parseJsonObject(String json, Object defaultVal) {
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            log.warn("sys_page_help JSON 파싱 경고: {}", e.getMessage());
            return defaultVal;
        }
    }

    private String stripWildcards(String input) {
        return input.replace("*", "").trim();
    }

    private String formatTimestamp(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof Timestamp ts) {
            return ts.toLocalDateTime().toString().replace('T', ' ');
        }
        if (val instanceof OffsetDateTime odt) {
            return odt.toLocalDateTime().toString().replace('T', ' ');
        }
        return val.toString();
    }

    private Map<String, Object> toPageResult(List<Map<String, Object>> allRecords, int pageNo, int pageSize) {
        int safePageNo = Math.max(1, pageNo);
        int safePageSize = Math.max(1, pageSize);
        int total = allRecords != null ? allRecords.size() : 0;
        int fromIndex = (safePageNo - 1) * safePageSize;
        List<Map<String, Object>> pagedRecords = (allRecords == null || fromIndex >= total)
                ? Collections.emptyList()
                : allRecords.subList(fromIndex, Math.min(fromIndex + safePageSize, total));
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("records", pagedRecords);
        page.put("items", pagedRecords);
        page.put("total", total);
        page.put("current", safePageNo);
        page.put("size", safePageSize);
        return page;
    }
}
