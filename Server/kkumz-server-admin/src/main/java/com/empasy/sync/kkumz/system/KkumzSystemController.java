package com.empasy.sync.kkumz.system;

import com.empasy.sync.core.i18n.SyncLocaleConstants;
import com.empasy.sync.core.i18n.SyncMessageResolver;
import com.empasy.sync.kkumz.common.Result;
import com.empasy.sync.kkumz.config.AuthCaptchaPolicy;
import com.empasy.sync.kkumz.system.KkumzSystemDTO.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Kkumz 시스템 인증, 동적 권한 메뉴 인가(/api/v1/kkumz/sys/permission/getUserPermissionByToken),
 * 사용자·역할·메뉴·공통코드 관리 컨트롤러 (단일 Canonical URL 표준)
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/kkumz/sys")
@RequiredArgsConstructor
public class KkumzSystemController {

    private final KkumzSystemService systemService;
    private final AuthCaptchaPolicy authCaptchaPolicy;
    private final KkumzCaptchaService captchaService;

    @GetMapping("/login/config")
    public Result<LoginConfigVO> getLoginConfig() {
        return Result.OK(LoginConfigVO.builder()
                .captchaEnabled(authCaptchaPolicy.isCaptchaEnabled())
                .build());
    }

    @GetMapping("/randomImage/{key}")
    public Result<String> randomImage(@PathVariable("key") String key) {
        return Result.OK(captchaService.generateCaptchaImage(key));
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody(required = false) LoginRequest request) {
        log.info("Kkumz Admin/Web 로그인 요청: username={}", request != null ? request.getUsername() : "admin");
        return Result.OK(systemService.login(request));
    }

    @PostMapping("/register")
    public Result<Map<String, Object>> register(@RequestBody RegisterRequest request) {
        log.info("Kkumz Web 셀프 회원가입 요청: username={}, roleCode={}",
                request != null ? request.getUsername() : null,
                request != null ? request.getRoleCode() : null);
        return Result.OK(SyncMessageResolver.localized("회원가입이 완료되었습니다.", "Registration completed successfully."),
                systemService.register(request));
    }

    @GetMapping("/logout")
    public Result<String> logout(
            @RequestHeader(value = "X-Access-Token", required = false) String xAccessToken,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        systemService.logout(xAccessToken, authorization);
        return Result.OK("");
    }

    @GetMapping("/user/getUserInfo")
    public Result<Map<String, Object>> getUserInfo(
            @RequestHeader(value = "X-Access-Token", required = false) String xAccessToken,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        return Result.OK(systemService.getUserInfo(resolveUsername(xAccessToken, authorization)));
    }

    @PutMapping("/user/locale")
    public Result<Map<String, Object>> updateUserLocale(
            @RequestBody(required = false) Map<String, Object> body,
            @RequestHeader(value = "X-Access-Token", required = false) String xAccessToken,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        String resolvedUsername = resolveUsername(xAccessToken, authorization);
        Object locObj = body != null ? body.get("locale") : null;
        String rawLocale = locObj != null ? String.valueOf(locObj) : null;
        Map<String, Object> updated = systemService.updateUserLocale(resolvedUsername, rawLocale);
        String normalized = String.valueOf(updated.get("preferredLocale"));
        Locale targetLocale = SyncLocaleConstants.toLocale(normalized);
        return Result.OK(SyncMessageResolver.resolve("user.locale.updated", targetLocale), updated);
    }

    @PutMapping("/user/updatePassword")
    public Result<String> updateOwnPassword(
            @RequestBody(required = false) Map<String, Object> body,
            @RequestParam(required = false) String oldpassword,
            @RequestParam(required = false) String password,
            @RequestHeader(value = "X-Access-Token", required = false) String xAccessToken,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        String resolvedUsername = resolveUsername(xAccessToken, authorization);
        String oldPw = (body != null && body.get("oldpassword") != null) ? String.valueOf(body.get("oldpassword")) : oldpassword;
        String newPw = (body != null && body.get("password") != null) ? String.valueOf(body.get("password")) : password;
        systemService.updateOwnPassword(resolvedUsername, oldPw, newPw);
        return Result.OK(SyncMessageResolver.resolve("common.update.success"), null);
    }

    @GetMapping("/permission/getUserPermissionByToken")
    public Result<Map<String, Object>> getUserPermissionByToken(
            @RequestHeader(value = "X-Access-Token", required = false) String xAccessToken,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        return Result.OK(systemService.getUserPermissionByToken(resolveUsername(xAccessToken, authorization)));
    }

    private String resolveUsername(String xAccessToken, String authorization) {
        String extracted = KkumzSystemService.extractUsernameFromToken(xAccessToken, authorization);
        if (extracted != null && !extracted.isBlank() && !systemService.isSessionRevoked(xAccessToken, authorization)) {
            return extracted;
        }
        throw new SecurityException("[401] " + SyncMessageResolver.resolve("auth.login.required"));
    }

    @GetMapping("/user/list")
    public Result<Map<String, Object>> listUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return Result.OK(systemService.listUsers(keyword, status, pageNo, pageSize));
    }

    @PostMapping("/user")
    public Result<Map<String, Object>> createUser(@RequestBody SaveUserRequest request) {
        return Result.OK(SyncMessageResolver.resolve("common.save.success"), systemService.saveUser(request));
    }

    @PutMapping("/user")
    public Result<Map<String, Object>> updateUser(@RequestBody SaveUserRequest request) {
        return Result.OK(SyncMessageResolver.resolve("common.update.success"), systemService.saveUser(request));
    }

    @DeleteMapping("/user/{id}")
    public Result<String> deleteUser(@PathVariable String id) {
        systemService.deleteUser(id);
        return Result.OK(SyncMessageResolver.resolve("common.delete.success"), null);
    }

    @GetMapping("/user/exportXls")
    public ResponseEntity<byte[]> exportUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status
    ) {
        return csvResponse("users.csv", systemService.exportUsersCsv(keyword, status));
    }

    @GetMapping("/user/recycleBin")
    public Result<Map<String, Object>> listUserRecycleBin(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return Result.OK(systemService.listUserRecycleBin(pageNo, pageSize));
    }

    @PutMapping("/user/putRecycleBin")
    public Result<String> putUserRecycleBin(@RequestBody RecycleBinRequest request) {
        systemService.restoreUsersFromRecycleBin(request != null ? request.getUserIds() : null);
        return Result.OK(SyncMessageResolver.resolve("common.update.success"), null);
    }

    @DeleteMapping("/user/deleteRecycleBin")
    public Result<String> deleteUserRecycleBin(@RequestParam String userIds) {
        systemService.deleteUsersPermanently(userIds);
        return Result.OK(SyncMessageResolver.resolve("common.delete.success"), null);
    }

    @PutMapping("/user/frozenBatch")
    public Result<String> frozenUserBatch(@RequestBody FrozenBatchRequest request) {
        systemService.frozenUsersBatch(
                request != null ? request.getIds() : null,
                request != null ? request.getStatus() : null
        );
        return Result.OK(SyncMessageResolver.resolve("common.update.success"), null);
    }

    @PutMapping("/user/changePassword")
    public Result<String> changeUserPassword(@RequestBody ChangePasswordRequest request) {
        systemService.changeUserPassword(
                request != null ? request.getUsername() : null,
                request != null ? request.getPassword() : null
        );
        return Result.OK(SyncMessageResolver.resolve("common.update.success"), null);
    }

    @GetMapping("/user/userRoleList")
    public Result<Map<String, Object>> listUsersByRole(
            @RequestParam String roleId,
            @RequestParam(required = false) String username,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return Result.OK(systemService.listUsersByRole(roleId, username, pageNo, pageSize));
    }

    @PostMapping("/user/addSysUserRole")
    public Result<String> addSysUserRole(@RequestBody AddUserRoleRequest request) {
        systemService.addUsersToRole(
                request != null ? request.getRoleId() : null,
                request != null ? request.getUserIdList() : null
        );
        return Result.OK(SyncMessageResolver.resolve("common.save.success"), null);
    }

    @DeleteMapping("/user/deleteUserRole")
    public Result<String> deleteUserRole(@RequestParam String roleId, @RequestParam String userId) {
        systemService.deleteUserRole(roleId, userId);
        return Result.OK(SyncMessageResolver.resolve("common.delete.success"), null);
    }

    @DeleteMapping("/user/deleteUserRoleBatch")
    public Result<String> deleteUserRoleBatch(@RequestParam String roleId, @RequestParam String userIds) {
        systemService.deleteUserRoleBatch(roleId, userIds);
        return Result.OK(SyncMessageResolver.resolve("common.delete.success"), null);
    }

    @GetMapping("/user/userDepartList")
    public Result<List<Map<String, Object>>> listUserDeparts(@RequestParam(required = false) String userId) {
        return Result.OK(systemService.listUserDeparts(userId));
    }

    @GetMapping("/role/list")
    public Result<Map<String, Object>> listRoles(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return Result.OK(systemService.listRoles(keyword, pageNo, pageSize));
    }

    @PostMapping("/role")
    public Result<Map<String, Object>> createRole(@RequestBody SaveRoleRequest request) {
        return Result.OK(SyncMessageResolver.resolve("common.save.success"), systemService.saveRole(request));
    }

    @PutMapping("/role")
    public Result<Map<String, Object>> updateRole(@RequestBody SaveRoleRequest request) {
        return Result.OK(SyncMessageResolver.resolve("common.update.success"), systemService.saveRole(request));
    }

    @DeleteMapping("/role/{id}")
    public Result<String> deleteRole(@PathVariable String id) {
        systemService.deleteRole(id);
        return Result.OK(SyncMessageResolver.resolve("common.delete.success"), null);
    }

    @GetMapping("/role/exportXls")
    public ResponseEntity<byte[]> exportRoles(@RequestParam(required = false) String keyword) {
        return csvResponse("roles.csv", systemService.exportRolesCsv(keyword));
    }

    @GetMapping("/role/datarule/{functionId}/{roleId}")
    public Result<Map<String, Object>> queryRoleDataRule(
            @PathVariable String functionId,
            @PathVariable String roleId
    ) {
        return Result.OK(systemService.queryRoleDataRule(functionId, roleId));
    }

    @PostMapping("/role/datarule")
    public Result<String> saveRoleDataRule(@RequestBody SaveRoleDataRuleRequest request) {
        systemService.saveRoleDataRule(
                request != null ? request.getRoleId() : null,
                request != null ? request.getPermissionId() : null,
                request != null ? request.getDataRuleIds() : null
        );
        return Result.OK(SyncMessageResolver.resolve("common.save.success"), null);
    }

    @GetMapping("/permission/list")
    public Result<List<Map<String, Object>>> listPermissions() {
        return Result.OK(systemService.listPermissions());
    }

    @PostMapping("/permission")
    public Result<Map<String, Object>> createPermission(@RequestBody SavePermissionRequest request) {
        return Result.OK(SyncMessageResolver.resolve("common.save.success"), systemService.savePermission(request));
    }

    @PutMapping("/permission")
    public Result<Map<String, Object>> updatePermission(@RequestBody SavePermissionRequest request) {
        return Result.OK(SyncMessageResolver.resolve("common.update.success"), systemService.savePermission(request));
    }

    @DeleteMapping("/permission/{id}")
    public Result<String> deletePermission(@PathVariable String id) {
        systemService.deletePermission(id);
        return Result.OK(SyncMessageResolver.resolve("common.delete.success"), null);
    }

    @GetMapping("/permission/queryPermissionRule")
    public Result<List<Map<String, Object>>> queryPermissionRules(
            @RequestParam(required = false) String permissionId,
            @RequestParam(required = false) String ruleName,
            @RequestParam(required = false) String ruleValue
    ) {
        return Result.OK(systemService.listPermissionDataRules(permissionId, ruleName, ruleValue));
    }

    @PostMapping("/permission/addPermissionRule")
    public Result<Map<String, Object>> addPermissionRule(@RequestBody SaveDataRuleRequest request) {
        return Result.OK(SyncMessageResolver.resolve("common.save.success"), systemService.savePermissionDataRule(request, false));
    }

    @PostMapping("/permission/editPermissionRule")
    public Result<Map<String, Object>> editPermissionRule(@RequestBody SaveDataRuleRequest request) {
        return Result.OK(SyncMessageResolver.resolve("common.update.success"), systemService.savePermissionDataRule(request, true));
    }

    @DeleteMapping("/permission/deletePermissionRule")
    public Result<String> deletePermissionRule(@RequestParam String id) {
        systemService.deletePermissionDataRule(id);
        return Result.OK(SyncMessageResolver.resolve("common.delete.success"), null);
    }

    private ResponseEntity<byte[]> csvResponse(String filename, byte[] body) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(body);
    }
}
