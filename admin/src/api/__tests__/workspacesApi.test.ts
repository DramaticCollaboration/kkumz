import { beforeEach, describe, expect, it, vi } from 'vitest';

const httpMocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  delete: vi.fn(),
}));

vi.mock('/@/utils/http/axios', () => ({
  defHttp: httpMocks,
}));

import {
  forkKkumzWorkspace,
  getKkumzWorkspaces,
  getKkumzWorkspaceShares,
  revokeKkumzWorkspaceShare,
  saveKkumzWorkspace,
  shareKkumzWorkspace,
} from '../workspaces.api';

describe('Kkumz Admin workspaces and ACL sharing API contracts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('calls canonical /api/v1/kkumz/workspaces CRUD, share, revoke, and fork endpoints', async () => {
    httpMocks.get.mockResolvedValue([]);
    httpMocks.post.mockResolvedValue({ id: 'ws-1' });
    httpMocks.delete.mockResolvedValue('acl-1');

    await getKkumzWorkspaces({ ownerUser: 'admin', siteType: 'PORTFOLIO' });
    expect(httpMocks.get).toHaveBeenLastCalledWith({
      url: '/api/v1/kkumz/workspaces',
      params: { ownerUser: 'admin', siteType: 'PORTFOLIO' },
    });

    await saveKkumzWorkspace({ title: 'Brand Studio', visibility: 'PRIVATE' });
    expect(httpMocks.post).toHaveBeenLastCalledWith({
      url: '/api/v1/kkumz/workspaces',
      data: { title: 'Brand Studio', visibility: 'PRIVATE' },
    });

    await getKkumzWorkspaceShares('ws-1');
    expect(httpMocks.get).toHaveBeenLastCalledWith({
      url: '/api/v1/kkumz/workspaces/ws-1/shares',
    });

    await shareKkumzWorkspace('ws-1', { granteeType: 'USER', granteeId: 'u-2', permission: 'EDIT' });
    expect(httpMocks.post).toHaveBeenLastCalledWith({
      url: '/api/v1/kkumz/workspaces/ws-1/shares',
      data: { granteeType: 'USER', granteeId: 'u-2', permission: 'EDIT' },
    });

    await revokeKkumzWorkspaceShare('acl-1');
    expect(httpMocks.delete).toHaveBeenLastCalledWith({
      url: '/api/v1/kkumz/workspaces/shares/acl-1',
    });

    await forkKkumzWorkspace('ws-1', { title: 'Forked Studio' });
    expect(httpMocks.post).toHaveBeenLastCalledWith({
      url: '/api/v1/kkumz/workspaces/ws-1/fork',
      data: { title: 'Forked Studio' },
    });
  });
});
