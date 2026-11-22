import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  error: vi.fn(),
  createErrorModal: vi.fn(),
  setToken: vi.fn(),
  setSessionTimeout: vi.fn(),
  logout: vi.fn().mockResolvedValue(undefined),
}));

vi.mock('/@/hooks/web/useMessage', () => ({
  useMessage: () => ({
    createMessage: { error: mocks.error },
    createErrorModal: mocks.createErrorModal,
  }),
}));

vi.mock('/@/hooks/web/useI18n', () => ({
  useI18n: () => ({
    t: (key: string) => key,
  }),
}));

vi.mock('/@/router', () => ({
  router: {
    currentRoute: { value: { path: '/dashboard', fullPath: '/dashboard' } },
    replace: vi.fn().mockResolvedValue(undefined),
  },
}));

vi.mock('/@/enums/pageEnum', () => ({
  PageEnum: {
    BASE_LOGIN: '/login',
  },
}));

vi.mock('/@/store/modules/user', () => ({
  useUserStoreWithOut: () => ({
    setToken: mocks.setToken,
    setSessionTimeout: mocks.setSessionTimeout,
    logout: mocks.logout,
  }),
}));

vi.mock('/@/settings/projectSetting', () => ({
  default: {
    sessionTimeoutProcessing: 0,
  },
}));

vi.mock('/@/enums/appEnum', () => ({
  SessionTimeoutProcessingEnum: {
    ROUTE_JUMP: 0,
    PAGE_COVERAGE: 1,
  },
}));

import { checkStatus, resetUnauthorizedGuard } from '../src/utils/http/axios/checkStatus';

describe('checkStatus HTTP error handling', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    resetUnauthorizedGuard();
  });

  it('does not force logout on HTTP 500 even when error message mentions token or login', () => {
    checkStatus(500, 'Upstream login token verification service error', 'message');

    expect(mocks.logout).not.toHaveBeenCalled();
    expect(mocks.setToken).not.toHaveBeenCalled();
    expect(mocks.error).toHaveBeenCalledWith({
      content: 'Upstream login token verification service error',
      key: 'global_error_message_status_500',
    });
  });

  it('clears token and deduplicates logout across concurrent HTTP 401 responses', () => {
    checkStatus(401, 'Session expired', 'message');
    checkStatus(401, 'Session expired', 'message');

    expect(mocks.setToken).toHaveBeenCalledWith(undefined);
    expect(mocks.logout).toHaveBeenCalledTimes(1);
    expect(mocks.logout).toHaveBeenCalledWith(true);
  });

  it('does not trigger logout redirect when HTTP 401 originates from login API', () => {
    checkStatus(401, 'Invalid credentials', 'message', true);

    expect(mocks.setToken).toHaveBeenCalledWith(undefined);
    expect(mocks.logout).not.toHaveBeenCalled();
    expect(mocks.error).toHaveBeenCalledWith({
      content: 'Invalid credentials',
      key: 'global_error_message_status_401',
    });
  });

  it('shows error modal when modal errorMessageMode is requested', () => {
    checkStatus(403, 'Access denied', 'modal');

    expect(mocks.createErrorModal).toHaveBeenCalledWith({
      title: 'sys.api.errorTip',
      content: 'Access denied',
    });
  });
});
