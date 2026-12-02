import { defHttp } from '/@/utils/http/axios';

export interface KkumzWorkspaceItem {
  id: string;
  workspace_key: string;
  title: string;
  brand_name: string;
  site_type: string;
  owner_user: string;
  persona_markdown: string;
  design_tokens_json: string;
  sections_spec_json: string;
  visibility: string;
  parent_workspace_id?: string;
  fork_count: number;
  version_no: number;
  update_time?: string;
}

export interface KkumzWorkspaceShareItem {
  id: string;
  workspace_id: string;
  grantee_type: string;
  grantee_id: string;
  permission: string;
  granted_by: string;
  create_time?: string;
}

export const getKkumzWorkspaces = (params?: { ownerUser?: string; siteType?: string; query?: string }) =>
  defHttp.get<KkumzWorkspaceItem[]>({ url: '/api/v1/kkumz/workspaces', params });

export const saveKkumzWorkspace = (data: Record<string, unknown>) =>
  defHttp.post<KkumzWorkspaceItem>({ url: '/api/v1/kkumz/workspaces', data });

export const getKkumzWorkspaceShares = (workspaceId: string) =>
  defHttp.get<KkumzWorkspaceShareItem[]>({ url: `/api/v1/kkumz/workspaces/${workspaceId}/shares` });

export const shareKkumzWorkspace = (workspaceId: string, data: Record<string, unknown>) =>
  defHttp.post<KkumzWorkspaceShareItem>({ url: `/api/v1/kkumz/workspaces/${workspaceId}/shares`, data });

export const revokeKkumzWorkspaceShare = (aclId: string) =>
  defHttp.delete<string>({ url: `/api/v1/kkumz/workspaces/shares/${aclId}` });

export const forkKkumzWorkspace = (workspaceId: string, data: Record<string, unknown>) =>
  defHttp.post<KkumzWorkspaceItem>({ url: `/api/v1/kkumz/workspaces/${workspaceId}/fork`, data });
