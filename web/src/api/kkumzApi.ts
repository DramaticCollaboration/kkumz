import axios, { type AxiosRequestConfig, type InternalAxiosRequestConfig } from 'axios';
import type { KkumzEntity, KkumzRecord } from '@/types/kkumz';
import { computed, reactive } from 'vue';
import { isJwtTokenExpired } from './jwtUtils';

export { isJwtTokenExpired };

interface KkumzRequestConfig extends AxiosRequestConfig {
  silentAuthCheck?: boolean;
}

interface KkumzInternalRequestConfig extends InternalAxiosRequestConfig {
  silentAuthCheck?: boolean;
}

const AI_TIMEOUT = 150000;
const TOKEN_STORAGE_KEY = 'kkumz_auth_token';
const USER_STORAGE_KEY = 'kkumz_auth_user';

function readStoredToken(): string {
  try {
    const token = localStorage.getItem(TOKEN_STORAGE_KEY) || '';
    if (token && isJwtTokenExpired(token)) {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      localStorage.removeItem(USER_STORAGE_KEY);
      return '';
    }
    return token;
  } catch {
    return '';
  }
}

function readStoredUser(): KkumzEntity | null {
  try {
    if (!readStoredToken()) {
      return null;
    }
    const raw = localStorage.getItem(USER_STORAGE_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export const kkumzAuth = reactive<{
  token: string;
  user: KkumzEntity | null;
  roles: KkumzRecord[];
  authModalOpen: boolean;
  authModalTab: 'login' | 'register';
  authModalHint: string;
  onAuthSuccess: (() => void | Promise<void>) | null;
}>({
  token: readStoredToken(),
  user: readStoredUser(),
  roles: readStoredUser()?.roles || [],
  authModalOpen: false,
  authModalTab: 'login',
  authModalHint: '',
  onAuthSuccess: null,
});

export const isAuthenticated = computed(() =>
  Boolean(kkumzAuth.token && kkumzAuth.user?.username),
);

export function setAuthSession(payload: {
  token: string;
  userInfo: KkumzEntity;
  roles?: KkumzRecord[];
}) {
  const roles = payload.roles || payload.userInfo?.roles || [];
  const mergedUser: KkumzEntity = { ...payload.userInfo, roles };
  kkumzAuth.token = payload.token;
  kkumzAuth.user = mergedUser;
  kkumzAuth.roles = roles;
  try {
    localStorage.setItem(TOKEN_STORAGE_KEY, payload.token);
    localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(mergedUser));
  } catch {
    // ignore storage quota errors
  }
}

export function clearAuthSession() {
  kkumzAuth.token = '';
  kkumzAuth.user = null;
  kkumzAuth.roles = [];
  try {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(USER_STORAGE_KEY);
  } catch {
    // ignore
  }
}

export function openAuthModal(
  tab: 'login' | 'register' = 'login',
  onSuccess?: () => unknown,
  hint = '',
) {
  kkumzAuth.authModalTab = tab;
  kkumzAuth.authModalHint = hint;
  kkumzAuth.onAuthSuccess = onSuccess ? () => { onSuccess(); } : null;
  kkumzAuth.authModalOpen = true;
}

export function closeAuthModal() {
  kkumzAuth.authModalOpen = false;
  kkumzAuth.authModalHint = '';
  kkumzAuth.onAuthSuccess = null;
}

export function formatUserRoleLabel(roles?: Array<Record<string, any>>): string {
  const firstCode = String(roles?.[0]?.roleCode || roles?.[0]?.id || '').toUpperCase();
  if (firstCode.includes('ADMIN')) return '총괄관리자';
  if (firstCode.includes('MODERATOR')) return '모더레이터';
  if (firstCode.includes('DEVELOPER')) return '개발자';
  return '메이커';
}

const http = axios.create({
  baseURL: '/api/v1/kkumz',
  timeout: 90000,
});

http.interceptors.request.use((config) => {
  const token = kkumzAuth.token || readStoredToken();
  if (token) {
    config.headers = config.headers || ({} as typeof config.headers);
    config.headers['X-Access-Token'] = token;
    config.headers['Authorization'] = `Bearer ${token}`;
  }
  return config;
});

http.interceptors.response.use(
  (response) => {
    const code = Number(response?.data?.code);
    const config = response?.config as KkumzInternalRequestConfig | undefined;
    const reqUrl = String(config?.url || '');
    if (code === 401 && !reqUrl.includes('/sys/login') && !reqUrl.includes('/sys/register')) {
      const hadToken = Boolean(kkumzAuth.token || readStoredToken());
      clearAuthSession();
      if (hadToken && !config?.silentAuthCheck && !kkumzAuth.authModalOpen) {
        openAuthModal('login', undefined, '로그인 세션이 만료되었습니다. 다시 로그인해 주세요.');
      }
      return Promise.reject(new Error(response?.data?.message || '인증이 만료되었습니다.'));
    }
    return response;
  },
  (error) => {
    const status = error?.response?.status;
    const config = error?.config as KkumzInternalRequestConfig | undefined;
    const reqUrl = String(config?.url || '');
    if (status === 401 && !reqUrl.includes('/sys/login') && !reqUrl.includes('/sys/register')) {
      const hadToken = Boolean(kkumzAuth.token || readStoredToken());
      clearAuthSession();
      if (hadToken && !config?.silentAuthCheck && !kkumzAuth.authModalOpen) {
        openAuthModal('login', undefined, '로그인 세션이 만료되었습니다. 다시 로그인해 주세요.');
      }
    }
    return Promise.reject(error);
  },
);

function unwrap<T = KkumzEntity>(res: { data?: Record<string, unknown> }): T {
  if (res?.data && typeof res.data === 'object') {
    if ('result' in res.data && res.data.result !== undefined) {
      return res.data.result as T;
    }
    if ('data' in res.data && res.data.data !== undefined) {
      return res.data.data as T;
    }
  }
  return res?.data as T;
}

/**
 * 사이트 유형 친근한 한국어 비즈니스 라벨 변환 (내부 코드 노출 차단)
 */
export function formatSiteTypeLabel(siteType?: string): string {
  switch ((siteType || '').toUpperCase()) {
    case 'COMMERCE':
      return '온라인 쇼핑몰';
    case 'CMS_SITE':
      return '브랜드·홍보 홈페이지';
    case 'HYBRID':
      return '홍보 + 쇼핑·예약 복합 사이트';
    default:
      return '브랜드 웹사이트';
  }
}

/**
 * 사이트 공개 방식 친근한 한국어 라벨 변환
 */
export function formatDeployModeLabel(deployMode?: string): string {
  const normalized = (deployMode || '').toUpperCase();
  if (normalized === 'BESPOKE_CODE_RUNTIME') {
    return 'AI 맞춤 디자인 · HTML 런타임';
  }
  if (normalized === 'CUSTOM_BUNDLE') {
    return '맞춤 코드 번들';
  }
  return '표준 런타임';
}

/**
 * 팀빌딩 포지션 한국어 라벨 변환
 */
export function formatPositionRoleLabel(role?: string): string {
  const map: Record<string, string> = {
    FRONTEND: '프론트엔드 개발',
    BACKEND: '백엔드 개발',
    DESIGNER: '브랜드·프로덕트 디자이너',
    MARKETER: '그로스 마케터',
    MD: '커머스 상품 MD',
    PLANNER: '서비스 기획·PM',
    CO_FOUNDER: '공동창업자',
  };
  return map[(role || '').toUpperCase()] || role || '팀원';
}

export const kkumzApi = {
  // 0-0. 인증 (로그인 정책 / 보안문자 / 로그인 / 셀프 회원가입 / 현재 사용자 조회 / 로그아웃)
  async getLoginConfig() {
    const res = await http.get('/sys/login/config');
    return unwrap<{ captchaEnabled: boolean }>(res);
  },
  async getCaptchaImage(checkKey: string | number) {
    const res = await http.get(`/sys/randomImage/${encodeURIComponent(String(checkKey))}`);
    return unwrap<string>(res);
  },
  async login(payload: {
    username: string;
    password: string;
    captcha?: string;
    checkKey?: string | number | null;
  }) {
    const res = await http.post('/sys/login', payload);
    const data = unwrap<KkumzEntity>(res);
    if (data?.token && data?.userInfo) {
      setAuthSession({ token: data.token, userInfo: data.userInfo, roles: data.roles });
    }
    return data;
  },
  async register(payload: {
    username: string;
    password: string;
    realname: string;
    email?: string;
    phone?: string;
    roleCode?: string;
  }) {
    const res = await http.post('/sys/register', payload);
    const data = unwrap<KkumzEntity>(res);
    if (data?.token && data?.userInfo) {
      setAuthSession({ token: data.token, userInfo: data.userInfo, roles: data.roles });
    }
    return data;
  },
  async fetchCurrentUser(options?: { silent?: boolean }) {
    const reqConfig: KkumzRequestConfig = options?.silent ? { silentAuthCheck: true } : {};
    const res = await http.get('/sys/user/getUserInfo', reqConfig);
    const data = unwrap<KkumzEntity>(res);
    const userInfo = data?.userInfo || data;
    if (userInfo?.username) {
      const roles = userInfo.roles || data?.roles || [];
      setAuthSession({
        token: kkumzAuth.token || readStoredToken(),
        userInfo,
        roles,
      });
    }
    return userInfo;
  },
  async logout() {
    try {
      await http.get('/sys/logout');
    } catch {
      // ignore
    }
    clearAuthSession();
  },

  // 0. 스튜디오 메타데이터 (레이아웃/컴포넌트 사전, 업로드 용도 사전 및 스타터 프리셋)
  async getStudioMetadata() {
    const res = await http.get('/studio/metadata');
    return unwrap<{
      layoutLabels: Record<string, string>;
      componentLabels: Record<string, string>;
      siteTypeLabels?: Record<string, string>;
      assetTypeLabels?: Record<string, string>;
      siteTypes?: Array<{
        code: string;
        badge: string;
        title: string;
        desc: string;
      }>;
      assetTypes?: Array<{
        code: string;
        label: string;
        description: string;
      }>;
      featureCatalog?: KkumzEntity[];
      featureCategories?: Array<{
        code: string;
        label: string;
        desc?: string;
      }>;
      heroStyles?: Array<{
        code: string;
        label: string;
        desc?: string;
      }>;
      themeArchetypes?: Array<{
        code: string;
        label: string;
        desc?: string;
      }>;
      fontPresets?: Array<{
        code: string;
        label: string;
        desc?: string;
      }>;
      categoryLabels?: Record<string, string>;
      starterPresets: Array<{
        code: string;
        label: string;
        siteType: string;
        category: string;
        prompt: string;
        tags: string[];
      }>;
    }>(res);
  },

  // 1. 아이디어 & 버전/화면설계
  async listIdeas(params?: { authorUsername?: string; siteType?: string; mineOnly?: boolean }) {
    const res = await http.get('/ideas', { params });
    return unwrap<KkumzEntity[]>(res);
  },
  async createIdea(payload: {
    title?: string;
    promptText: string;
    siteType: string;
    category?: string;
    tags?: string[];
    enabledFeatures?: string[];
    aiIntentAnalysis?: KkumzRecord;
    visibility?: string;
    authorUsername?: string;
    authorDisplayName?: string;
  }) {
    const res = await http.post('/ideas', payload);
    return unwrap<KkumzEntity>(res);
  },
  async getIdeaDetail(ideaId: string) {
    const res = await http.get(`/ideas/${encodeURIComponent(ideaId)}`);
    return unwrap<KkumzEntity>(res);
  },
  async analyzeIdeaIntent(
    ideaId: string,
    payload?: {
      title?: string;
      promptText?: string;
      category?: string;
      tags?: string[];
      applyExpandedPrompt?: boolean;
      applyRecommendedFeatures?: boolean;
      clarificationAnswers?: KkumzRecord;
      preferredRenderTrack?: string;
    },
  ) {
    const res = await http.post(
      `/ideas/${encodeURIComponent(ideaId)}/analyze-intent`,
      payload || {},
      { timeout: AI_TIMEOUT },
    );
    return unwrap<KkumzEntity>(res);
  },
  async updateIdeaFeatures(
    ideaId: string,
    payload: {
      title?: string;
      promptText?: string;
      enabledFeatures: string[];
      siteType?: string;
      category?: string;
      tags?: string[];
      aiIntentAnalysis?: KkumzRecord;
      syncScreens?: boolean;
    },
  ) {
    const res = await http.put(`/ideas/${encodeURIComponent(ideaId)}/features`, payload);
    return unwrap<KkumzEntity>(res);
  },
  async saveOrRollbackIdeaVersion(
    ideaId: string,
    payload: {
      title?: string;
      promptText?: string;
      specMarkdown?: string;
      screens?: KkumzEntity[];
      rollbackToVersionNo?: number;
      createdBy?: string;
    },
  ) {
    const res = await http.post(`/ideas/${encodeURIComponent(ideaId)}/versions`, payload);
    return unwrap<KkumzEntity>(res);
  },
  async listIdeaScreens(ideaId: string) {
    const res = await http.get(`/ideas/${encodeURIComponent(ideaId)}/screens`);
    return unwrap<KkumzEntity[]>(res);
  },
  async saveIdeaScreen(ideaId: string, payload: KkumzEntity) {
    const res = await http.post(`/ideas/${encodeURIComponent(ideaId)}/screens`, payload);
    return unwrap<KkumzEntity[]>(res);
  },
  async deleteIdeaScreen(ideaId: string, screenId: string) {
    const res = await http.delete(
      `/ideas/${encodeURIComponent(ideaId)}/screens/${encodeURIComponent(screenId)}`,
    );
    return unwrap<KkumzEntity[]>(res);
  },

  // 1-2. 아이디어·사이트 업로드 자산 (현장/상품 사진, 로고, 안내문·요금표 문서)
  async listIdeaAssets(ideaId: string) {
    const res = await http.get(`/ideas/${encodeURIComponent(ideaId)}/assets`);
    return unwrap<KkumzEntity[]>(res);
  },
  async uploadIdeaAssets(
    ideaId: string,
    files: File[],
    assetType?: string,
    caption?: string,
    applyToPrompt?: boolean,
    uploadedBy?: string,
  ) {
    const formData = new FormData();
    for (const f of files) {
      formData.append('files', f);
    }
    if (assetType) {
      formData.append('assetType', assetType);
    }
    if (caption) {
      formData.append('caption', caption);
    }
    if (applyToPrompt !== undefined) {
      formData.append('applyToPrompt', String(applyToPrompt));
    }
    if (uploadedBy) {
      formData.append('uploadedBy', uploadedBy);
    }
    const res = await http.post(`/ideas/${encodeURIComponent(ideaId)}/assets`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return unwrap<KkumzEntity>(res);
  },
  async updateIdeaAsset(
    ideaId: string,
    assetId: string,
    payload: { assetType?: string; caption?: string; sortNo?: number },
  ) {
    const res = await http.put(
      `/ideas/${encodeURIComponent(ideaId)}/assets/${encodeURIComponent(assetId)}`,
      payload,
    );
    return unwrap<KkumzEntity>(res);
  },
  async deleteIdeaAsset(ideaId: string, assetId: string) {
    const res = await http.delete(
      `/ideas/${encodeURIComponent(ideaId)}/assets/${encodeURIComponent(assetId)}`,
    );
    return unwrap<KkumzEntity>(res);
  },
  async applyAssetToPrompt(ideaId: string, assetId: string) {
    const res = await http.post(
      `/ideas/${encodeURIComponent(ideaId)}/assets/${encodeURIComponent(assetId)}/apply-prompt`,
    );
    return unwrap<KkumzEntity>(res);
  },
  async uploadCustomBrandLogo(ideaId: string, file: File, styleName?: string) {
    const formData = new FormData();
    formData.append('file', file);
    if (styleName) {
      formData.append('styleName', styleName);
    }
    const res = await http.post(`/ideas/${encodeURIComponent(ideaId)}/upload-logo`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return unwrap<KkumzEntity>(res);
  },

  // 2. AI 브랜드 네이밍 8종 & 벡터 SVG 로고 6종
  async generateNames(
    ideaId: string,
    payload?: { keywordHint?: string; toneStyle?: string; forceRegenerate?: boolean },
  ) {
    const res = await http.post(`/ideas/${encodeURIComponent(ideaId)}/generate/names`, payload || {}, {
      timeout: AI_TIMEOUT,
    });
    return unwrap<KkumzEntity>(res);
  },
  async generateLogos(
    ideaId: string,
    payload?: {
      brandName?: string;
      siteSlug?: string;
      stylePreference?: string;
      forceRegenerate?: boolean;
    },
  ) {
    const res = await http.post(`/ideas/${encodeURIComponent(ideaId)}/generate/logos`, payload || {}, {
      timeout: AI_TIMEOUT,
    });
    return unwrap<KkumzEntity>(res);
  },
  async selectBrand(
    ideaId: string,
    payload: {
      nameSuggestionId?: string;
      logoSuggestionId?: string;
      brandName?: string;
      siteSlug?: string;
      pronunciation?: string;
      brandStory?: string;
      logoSvg?: string;
      designTokens?: KkumzRecord;
    },
  ) {
    const res = await http.put(`/ideas/${encodeURIComponent(ideaId)}/select-brand`, payload);
    return unwrap<KkumzEntity>(res);
  },

  // 3. AI 마크다운 서비스 기획서
  async generateSpec(ideaId: string, forceRegenerate = false) {
    const res = await http.post(`/ideas/${encodeURIComponent(ideaId)}/generate/spec`, null, {
      params: { forceRegenerate },
      timeout: AI_TIMEOUT,
    });
    return unwrap<KkumzEntity>(res);
  },
  async updateSpec(
    ideaId: string,
    payload: {
      title?: string;
      promptText?: string;
      siteType?: string;
      category?: string;
      tags?: string[];
      enabledFeatures?: string[];
      aiIntentAnalysis?: KkumzRecord;
      visibility?: string;
      specMarkdown: string;
      screens?: KkumzEntity[];
      updatedBy?: string;
    },
  ) {
    const res = await http.put(`/ideas/${encodeURIComponent(ideaId)}/spec`, payload);
    return unwrap<KkumzEntity>(res);
  },

  // 4. 멀티사이트 스캐폴딩, 실시간 프리뷰 편집, AI 이미지/콘텐츠 재생성, WebIDE, 빌드 & 배포
  async scaffoldSite(ideaId: string, forceRegenerate = false) {
    const qs = forceRegenerate ? '?forceRegenerate=true' : '';
    const res = await http.post(`/ideas/${encodeURIComponent(ideaId)}/scaffold-site${qs}`, null, {
      timeout: AI_TIMEOUT,
    });
    return unwrap<KkumzEntity>(res);
  },
  async generateSiteImage(
    siteSlug: string,
    payload: {
      targetType: 'HERO' | 'PRODUCT' | 'ARTICLE';
      targetIndex?: number;
      itemName?: string;
      prompt?: string;
      caption?: string;
      size?: string;
      username?: string;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/generate-image`, payload, {
      timeout: AI_TIMEOUT,
    });
    return unwrap<KkumzEntity>(res);
  },
  async regenerateSiteContent(
    siteSlug: string,
    payload?: {
      regenerateCopy?: boolean;
      regenerateImages?: boolean;
      styleNote?: string;
      username?: string;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/regenerate-content`, payload || {}, {
      timeout: AI_TIMEOUT,
    });
    return unwrap<KkumzEntity>(res);
  },
  async chatRefineSite(
    siteSlug: string,
    payload: {
      instruction?: string;
      siteName?: string;
      brandSlogan?: string;
      logoSvg?: string;
      tokenOverrides?: KkumzRecord;
      layoutOverrides?: KkumzRecord;
      username?: string;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/chat-refine`, payload, {
      timeout: AI_TIMEOUT,
    });
    return unwrap<KkumzEntity>(res);
  },
  async getWebIdeFiles(siteSlug: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteSlug)}/webide/files`);
    return unwrap<KkumzEntity>(res);
  },
  async updateWebIdeFiles(
    siteSlug: string,
    payload: {
      files: Array<{ path: string; language: string; content: string }>;
      commitMessage?: string;
      username?: string;
    },
  ) {
    const res = await http.put(`/sites/${encodeURIComponent(siteSlug)}/webide/files`, payload);
    return unwrap<KkumzEntity>(res);
  },
  async aiFixBuildError(siteSlug: string, errorContext?: string, username?: string) {
    const res = await http.post(
      `/sites/${encodeURIComponent(siteSlug)}/ai-fix-build`,
      {
        errorContext: errorContext || 'Auto-detect compiler error',
        username,
      },
      { timeout: AI_TIMEOUT },
    );
    return unwrap<KkumzEntity>(res);
  },
  async deploySite(
    siteSlug: string,
    payload?: {
      deployMode?: string;
      releaseNote?: string;
      visibility?: string;
      customDomain?: string;
      username?: string;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/deploy`, payload || {});
    return unwrap<KkumzEntity>(res);
  },
  async unpublishSite(siteSlug: string) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/unpublish`, {});
    return unwrap<KkumzEntity>(res);
  },
  async rollbackSiteRelease(siteSlug: string, versionNo: number) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/rollback/${versionNo}`);
    return unwrap<KkumzEntity>(res);
  },
  async getSiteLaunchReadiness(siteSlug: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteSlug)}/readiness`);
    return unwrap<KkumzEntity>(res);
  },
  async verifyCustomDomain(siteSlug: string, customDomain?: string) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/domain/verify`, {
      customDomain,
    });
    return unwrap<KkumzEntity>(res);
  },

  // 4-2. GitHub 리포지토리 프로비저닝, Git 커밋/푸시 & 사용자 전용 배포 키 관리
  async getSiteGitRepo(siteSlug: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteSlug)}/git`);
    return unwrap<KkumzEntity>(res);
  },
  async provisionSiteGitRepo(
    siteSlug: string,
    payload?: {
      repoOwner?: string;
      repoName?: string;
      defaultBranch?: string;
      visibility?: string;
      githubPatToken?: string;
      includeFullViteScaffold?: boolean;
      username?: string;
    },
  ) {
    const res = await http.post(
      `/sites/${encodeURIComponent(siteSlug)}/git/provision`,
      payload || {},
    );
    return unwrap<KkumzEntity>(res);
  },
  async pushSiteToGitRepo(
    siteSlug: string,
    payload?: {
      commitMessage?: string;
      files?: Array<{ path: string; language: string; content: string }>;
      githubPatToken?: string;
      username?: string;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/git/push`, payload || {});
    return unwrap<KkumzEntity>(res);
  },
  async pullSiteFromGitRepo(
    siteSlug: string,
    payload?: {
      branch?: string;
      githubPatToken?: string;
      username?: string;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/git/pull`, payload || {});
    return unwrap<KkumzEntity>(res);
  },
  async rotateSiteGitKeys(
    siteSlug: string,
    payload?: {
      rotateSshKey?: boolean;
      rotateSiteApiKey?: boolean;
      githubPatToken?: string;
      username?: string;
    },
  ) {
    const res = await http.post(
      `/sites/${encodeURIComponent(siteSlug)}/git/rotate-keys`,
      payload || {},
    );
    return unwrap<KkumzEntity>(res);
  },
  async downloadSshKey(siteSlug: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteSlug)}/git/ssh-key/download`, {
      responseType: 'blob',
    });
    triggerBlobDownload(res.data, `${siteSlug}-deploy-key.pem`);
  },
  async downloadGitArchive(siteSlug: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteSlug)}/git/archive`, {
      responseType: 'blob',
    });
    triggerBlobDownload(res.data, `${siteSlug}-site-bundle.zip`);
  },

  // 5. 라이브 멀티사이트 런타임 & 실주문/결제/검색/투표/폼제출/AI컨시어지/SSO
  async getSiteRuntime(siteSlug: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteSlug)}/runtime`);
    return unwrap<KkumzEntity>(res);
  },
  async createCommerceOrder(
    siteSlug: string,
    payload: {
      productId?: number;
      skuId?: number;
      quantity?: number;
      items?: Array<{
        productId: number;
        skuId?: number;
        quantity: number;
        selectedOption?: string;
      }>;
      receiverName: string;
      receiverPhone: string;
      receiverPostCode?: string;
      receiverAddress: string;
      couponCode?: string;
      note?: string;
      discountAmount?: number;
      agreedTerms?: boolean;
      idempotencyKey?: string;
    },
  ) {
    const buyerToken = readBuyerToken(siteSlug);
    const headers: Record<string, string> = {};
    if (buyerToken) {
      headers['X-Buyer-Authorization'] = `Bearer ${buyerToken}`;
    }
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/commerce/order`, payload, { headers });
    return unwrap<KkumzEntity>(res);
  },
  async confirmCommerceOrderPayment(
    siteSlug: string,
    payload: { paymentKey: string; orderSn: string },
  ) {
    const res = await http.post(
      `/sites/${encodeURIComponent(siteSlug)}/commerce/payment/toss/confirm`,
      payload,
    );
    return unwrap<KkumzEntity>(res);
  },
  async searchCommerceProducts(
    siteSlug: string,
    params?: {
      keyword?: string;
      categoryId?: number;
      minPrice?: number;
      maxPrice?: number;
      inStockOnly?: boolean;
      sort?: number;
      pageNum?: number;
      pageSize?: number;
    },
  ) {
    const res = await http.get(`/sites/${encodeURIComponent(siteSlug)}/commerce/search`, {
      params,
    });
    return unwrap<KkumzEntity>(res);
  },
  async lookupGuestCommerceOrder(
    siteSlug: string,
    payload: { orderSn: string; receiverPhone?: string; guestAccessToken?: string },
  ) {
    const res = await http.post(
      `/sites/${encodeURIComponent(siteSlug)}/commerce/order/guest-lookup`,
      payload,
    );
    return unwrap<KkumzEntity>(res);
  },
  async voteSitePoll(
    siteSlug: string,
    payload: { pollKey?: string; optionIndex: number; optionLabel?: string },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/polls/vote`, payload);
    return unwrap<KkumzEntity>(res);
  },
  async listSiteFormSubmissions(siteSlug: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteSlug)}/form-submissions`);
    return unwrap<KkumzEntity[]>(res);
  },
  async getWorkspaceSummary() {
    const res = await http.get('/workspace/summary');
    return unwrap<KkumzEntity>(res);
  },
  async createShopAdminSso(siteSlug: string) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/shop-admin/sso`, {});
    return unwrap<KkumzEntity>(res);
  },
  async submitCmsForm(
    siteSlug: string,
    payload: {
      formId?: number;
      applicantName: string;
      phone: string;
      optionValue?: string;
      message?: string;
      extraFields?: KkumzRecord;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteSlug)}/cms/form-submit`, payload);
    return unwrap<KkumzEntity>(res);
  },
  async askSiteConcierge(siteSlug: string, question: string) {
    const res = await http.post(
      `/sites/${encodeURIComponent(siteSlug)}/concierge`,
      { question },
      { timeout: AI_TIMEOUT },
    );
    return unwrap<KkumzEntity>(res);
  },

  // 6. 쇼케이스 피드, 좋아요, 댓글, 팀빌딩, 알림
  async getCommunityFeed(params?: {
    siteType?: string;
    recruitRole?: string;
    sortBy?: string;
    keyword?: string;
  }) {
    const res = await http.get('/feed', { params });
    return unwrap<KkumzEntity[]>(res);
  },
  async toggleSiteLike(siteId: string, username: string) {
    const res = await http.post(`/sites/${encodeURIComponent(siteId)}/like`, { username });
    return unwrap<KkumzEntity>(res);
  },
  async listSiteComments(siteId: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteId)}/comments`);
    return unwrap<KkumzEntity[]>(res);
  },
  async addSiteComment(
    siteId: string,
    payload: { username?: string; displayName?: string; authorRoleBadge?: string; content: string },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteId)}/comments`, payload);
    return unwrap<KkumzEntity[]>(res);
  },
  async listSiteRecruits(siteId: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteId)}/recruits`);
    return unwrap<KkumzEntity[]>(res);
  },
  async createSiteRecruit(
    siteId: string,
    payload: {
      positionRole: string;
      title: string;
      description: string;
      requiredSkills: string[];
      headcount: number;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteId)}/recruits`, payload);
    return unwrap<KkumzEntity[]>(res);
  },
  async listSiteTeamMembers(siteId: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteId)}/members`);
    return unwrap<KkumzEntity[]>(res);
  },
  async applyToTeam(
    siteId: string,
    payload: {
      recruitId?: string;
      username?: string;
      displayName: string;
      positionRole: string;
      applicationMessage: string;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteId)}/team/apply`, payload);
    return unwrap<KkumzEntity[]>(res);
  },
  async inviteTeamMember(
    siteId: string,
    payload: {
      username: string;
      displayName: string;
      memberRole: string;
      positionRole: string;
      message?: string;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteId)}/team/invite`, payload);
    return unwrap<KkumzEntity[]>(res);
  },
  async updateTeamMemberStatus(
    siteId: string,
    memberId: string,
    payload: { status: string; memberRole?: string },
  ) {
    const res = await http.put(
      `/sites/${encodeURIComponent(siteId)}/team/members/${encodeURIComponent(memberId)}/status`,
      payload,
    );
    return unwrap<KkumzEntity[]>(res);
  },
  async getTeamRoleRecommendations(siteId: string) {
    const res = await http.get(`/sites/${encodeURIComponent(siteId)}/team/recommendations`);
    return unwrap<KkumzEntity[]>(res);
  },
  async reportContent(
    siteId: string,
    payload: {
      targetType?: string;
      targetId?: string;
      reporterUsername?: string;
      reasonCategory: string;
      reasonDetail: string;
    },
  ) {
    const res = await http.post(`/sites/${encodeURIComponent(siteId)}/report`, payload);
    return unwrap<KkumzEntity>(res);
  },
  async listNotifications(username?: string) {
    const res = await http.get('/notifications', { params: { username } });
    return unwrap<KkumzEntity[]>(res);
  },
  async markAllNotificationsRead(username?: string) {
    const res = await http.put('/notifications/read-all', null, { params: { username } });
    return unwrap<KkumzEntity>(res);
  },
  async listCreatorWorkspaces(params?: { ownerUser?: string; siteType?: string; query?: string }) {
    const res = await http.get('/workspaces', { params });
    return unwrap<KkumzEntity[]>(res);
  },
  async shareCreatorWorkspace(
    workspaceId: string,
    payload: { granteeType: string; granteeId: string; permission: 'RUN' | 'EDIT' | 'FORK'; grantedBy?: string },
  ) {
    const res = await http.post(`/workspaces/${encodeURIComponent(workspaceId)}/shares`, payload);
    return unwrap<KkumzEntity>(res);
  },
  async forkCreatorWorkspace(
    workspaceId: string,
    payload: { newTitle?: string; newBrandName?: string; forkedBy?: string },
  ) {
    const res = await http.post(`/workspaces/${encodeURIComponent(workspaceId)}/fork`, payload);
    return unwrap<KkumzEntity>(res);
  },
};

function triggerBlobDownload(blobData: BlobPart, filename: string) {
  const blob = blobData instanceof Blob ? blobData : new Blob([blobData]);
  const objectUrl = window.URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = objectUrl;
  anchor.download = filename;
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  window.URL.revokeObjectURL(objectUrl);
}

// =========================================================================
// 스토어프론트 구매자 전용 API (SyncShop Portal 직결 · Kkumz 크리에이터 세션과 완전 분리)
// =========================================================================
const shopPortalHttp = axios.create({
  baseURL: '/api/v1/shop/portal',
  timeout: 20000,
});

function buyerTokenStorageKey(siteSlug: string): string {
  return `kkumz_buyer_token_${siteSlug}`;
}

function readBuyerToken(siteSlug: string): string {
  if (typeof window === 'undefined' || !siteSlug) return '';
  return window.localStorage.getItem(buyerTokenStorageKey(siteSlug)) || '';
}

function saveBuyerToken(siteSlug: string, token: string) {
  if (typeof window === 'undefined' || !siteSlug) return;
  if (token) {
    window.localStorage.setItem(buyerTokenStorageKey(siteSlug), token);
  } else {
    window.localStorage.removeItem(buyerTokenStorageKey(siteSlug));
  }
}

function buildShopHeaders(siteSlug: string, shopSiteId?: number | string | null, includeAuth = true) {
  const headers: Record<string, string> = {};
  if (siteSlug) headers['X-Site-Slug'] = siteSlug;
  if (shopSiteId) headers['X-Site-Id'] = String(shopSiteId);
  if (includeAuth) {
    const token = readBuyerToken(siteSlug);
    if (token) {
      headers.Authorization = `Bearer ${token}`;
      headers['X-Access-Token'] = token;
    }
  }
  return headers;
}

function unwrapShop<T = any>(res: any): T {
  const body = res?.data;
  if (body && typeof body === 'object') {
    const code = Number(body.code);
    if (body.success === false || (Number.isFinite(code) && code !== 200 && code !== 0)) {
      throw new Error(body.message || '스토어 요청 처리 중 오류가 발생했습니다.');
    }
    if ('result' in body && body.result !== undefined) return body.result as T;
    if ('data' in body && body.data !== undefined) return body.data as T;
  }
  return body as T;
}

export const shopBuyerApi = {
  getToken: readBuyerToken,
  clearToken(siteSlug: string) {
    saveBuyerToken(siteSlug, '');
  },
  async login(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    username: string,
    password: string,
  ) {
    const form = new URLSearchParams();
    form.append('username', username);
    form.append('password', password);
    const res = await shopPortalHttp.post('/sso/login', form, {
      headers: {
        ...buildShopHeaders(siteSlug, shopSiteId, false),
        'Content-Type': 'application/x-www-form-urlencoded',
      },
    });
    const data = unwrapShop<{ token?: string }>(res);
    if (data?.token) {
      saveBuyerToken(siteSlug, data.token);
    }
    return data;
  },
  async register(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    payload: { username: string; password: string; telephone: string; authCode: string },
  ) {
    const form = new URLSearchParams();
    form.append('username', payload.username);
    form.append('password', payload.password);
    form.append('telephone', payload.telephone);
    form.append('authCode', payload.authCode);
    const res = await shopPortalHttp.post('/sso/register', form, {
      headers: {
        ...buildShopHeaders(siteSlug, shopSiteId, false),
        'Content-Type': 'application/x-www-form-urlencoded',
      },
    });
    return unwrapShop(res);
  },
  async requestAuthCode(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    telephone: string,
  ) {
    const res = await shopPortalHttp.get('/sso/getAuthCode', {
      params: { telephone },
      headers: buildShopHeaders(siteSlug, shopSiteId, false),
    });
    return unwrapShop(res);
  },
  async getProfile(siteSlug: string, shopSiteId?: number | string | null) {
    const res = await shopPortalHttp.get('/sso/info', {
      headers: buildShopHeaders(siteSlug, shopSiteId, true),
    });
    return unwrapShop<KkumzEntity>(res);
  },
  async listOrders(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    status = -1,
    pageNum = 1,
    pageSize = 20,
  ) {
    const res = await shopPortalHttp.get('/order/list', {
      params: { status, pageNum, pageSize },
      headers: buildShopHeaders(siteSlug, shopSiteId, true),
    });
    return unwrapShop<{ list?: KkumzEntity[]; records?: KkumzEntity[] }>(res);
  },
  async cancelOrder(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    orderId: number,
  ) {
    const form = new URLSearchParams();
    form.append('orderId', String(orderId));
    const res = await shopPortalHttp.post('/order/cancelUserOrder', form, {
      headers: {
        ...buildShopHeaders(siteSlug, shopSiteId, true),
        'Content-Type': 'application/x-www-form-urlencoded',
      },
    });
    return unwrapShop(res);
  },
  async applyReturn(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    payload: {
      orderId: number;
      productId: number;
      orderSn: string;
      returnName: string;
      returnPhone: string;
      reason: string;
      description?: string;
    },
  ) {
    const res = await shopPortalHttp.post('/returnApply/create', payload, {
      headers: buildShopHeaders(siteSlug, shopSiteId, true),
    });
    return unwrapShop(res);
  },
  async createExchange(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    payload: {
      orderId: number;
      productId: number;
      targetOption?: string;
      quantity?: number;
      reason: string;
      description?: string;
    },
  ) {
    const res = await shopPortalHttp.post('/exchange/create', payload, {
      headers: buildShopHeaders(siteSlug, shopSiteId, true),
    });
    return unwrapShop(res);
  },
  async listExchanges(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
  ) {
    const res = await shopPortalHttp.get('/exchange/list', {
      headers: buildShopHeaders(siteSlug, shopSiteId, true),
    });
    return unwrapShop<KkumzEntity[]>(res);
  },
  async listProductReviews(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    productId: number,
  ) {
    const res = await shopPortalHttp.get('/comment/list', {
      params: { productId },
      headers: buildShopHeaders(siteSlug, shopSiteId, false),
    });
    return unwrapShop<KkumzEntity[]>(res);
  },
  async createProductReview(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    payload: { productId: number; star: number; content: string; productAttribute?: string; pics?: string },
  ) {
    const res = await shopPortalHttp.post('/comment/create', payload, {
      headers: buildShopHeaders(siteSlug, shopSiteId, true),
    });
    return unwrapShop(res);
  },
  async listInquiries(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    params?: { inquiryType?: string; productId?: number; mineOnly?: boolean },
  ) {
    const res = await shopPortalHttp.get('/inquiry/list', {
      params,
      headers: buildShopHeaders(siteSlug, shopSiteId, Boolean(params?.mineOnly)),
    });
    return unwrapShop<KkumzEntity[]>(res);
  },
  async createInquiry(
    siteSlug: string,
    shopSiteId: number | string | null | undefined,
    payload: {
      inquiryType: 'CS_1ON1' | 'PRODUCT_QNA';
      productId?: number;
      orderSn?: string;
      authorName?: string;
      authorContact?: string;
      title: string;
      content: string;
      secret?: boolean;
    },
  ) {
    const res = await shopPortalHttp.post('/inquiry/create', payload, {
      headers: buildShopHeaders(siteSlug, shopSiteId, Boolean(readBuyerToken(siteSlug))),
    });
    return unwrapShop(res);
  },
};
