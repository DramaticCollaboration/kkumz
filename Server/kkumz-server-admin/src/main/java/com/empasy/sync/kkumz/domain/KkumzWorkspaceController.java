package com.empasy.sync.kkumz.domain;

import com.empasy.sync.kkumz.common.Result;
import com.empasy.sync.kkumz.domain.KkumzWorkspaceService.KkumzWorkspaceForkRequest;
import com.empasy.sync.kkumz.domain.KkumzWorkspaceService.KkumzWorkspaceSaveRequest;
import com.empasy.sync.kkumz.domain.KkumzWorkspaceService.KkumzWorkspaceShareRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * [AgentScope Builder / Kkumz 크리에이터 AI 브랜드·멀티사이트 템플릿 워크스페이스 공유(RUN/EDIT/FORK) REST API]
 * Canonical URL: {@code /api/v1/kkumz/workspaces}
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/kkumz/workspaces")
@Tag(name = "Kkumz Creator Workspace API", description = "AI 브랜드·멀티사이트 템플릿 워크스페이스 공유(RUN/EDIT/FORK) API")
@RequiredArgsConstructor
public class KkumzWorkspaceController {

    private final KkumzWorkspaceService workspaceService;

    @Operation(summary = "크리에이터 워크스페이스 템플릿 목록 조회")
    @GetMapping
    public Result<List<Map<String, Object>>> listWorkspaces(
            @RequestParam(required = false) String ownerUser,
            @RequestParam(required = false) String siteType,
            @RequestParam(required = false) String query
    ) {
        return Result.OK(workspaceService.listWorkspaces(ownerUser, siteType, query));
    }

    @Operation(summary = "크리에이터 워크스페이스 템플릿 생성·수정")
    @PostMapping
    public Result<Map<String, Object>> saveWorkspace(@RequestBody KkumzWorkspaceSaveRequest req) {
        return Result.OK(workspaceService.saveWorkspace(req));
    }

    @Operation(summary = "크리에이터 워크스페이스 공유 ACL 목록 조회")
    @GetMapping("/{workspaceId}/shares")
    public Result<List<Map<String, Object>>> listShares(@PathVariable("workspaceId") String workspaceId) {
        return Result.OK(workspaceService.listShares(workspaceId));
    }

    @Operation(summary = "크리에이터 워크스페이스 공유 권한 부여 (RUN/EDIT/FORK)")
    @PostMapping("/{workspaceId}/shares")
    public Result<Map<String, Object>> shareWorkspace(
            @PathVariable("workspaceId") String workspaceId,
            @RequestBody KkumzWorkspaceShareRequest req
    ) {
        return Result.OK(workspaceService.shareWorkspace(workspaceId, req));
    }

    @Operation(summary = "크리에이터 워크스페이스 공유 권한 회수")
    @DeleteMapping("/shares/{aclId}")
    public Result<String> revokeShare(@PathVariable("aclId") String aclId) {
        workspaceService.revokeShare(aclId);
        return Result.OK("공유 권한이 회수되었습니다.");
    }

    @Operation(summary = "크리에이터 템플릿 워크스페이스 Fork 복제")
    @PostMapping("/{workspaceId}/fork")
    public Result<Map<String, Object>> forkWorkspace(
            @PathVariable("workspaceId") String workspaceId,
            @RequestBody(required = false) KkumzWorkspaceForkRequest req
    ) {
        return Result.OK(workspaceService.forkWorkspace(workspaceId, req));
    }
}
