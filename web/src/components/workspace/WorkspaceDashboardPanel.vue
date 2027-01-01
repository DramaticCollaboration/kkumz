<template>
  <div class="workspace-page">
    <header class="ws-header">
      <div>
        <span class="ws-kicker">MY CREATOR WORKSPACE</span>
        <h1>
          {{ isAuthenticated ? `${kkumzAuth.user?.realname || kkumzAuth.user?.username}님의 브랜드 워크스페이스` : '내 브랜드 & 프로젝트 워크스페이스' }}
        </h1>
        <p>본인이 생성했거나 협업 팀원으로 합류한 AI 브랜드 아이디어, 배포된 라이브 사이트, 팀빌딩 지원 현황을 관리합니다.</p>
      </div>
      <button type="button" class="primary-btn" @click="goNewStudio">
        + 새 브랜드 스튜디오 열기
      </button>
    </header>

    <section v-if="!isAuthenticated" class="auth-gate-card">
      <div class="auth-gate-badge">OWNERSHIP WORKSPACE</div>
      <h2>로그인이 필요한 개인 창작 워크스페이스입니다</h2>
      <p>
        꿈즈에서는 본인이 만든 브랜드 아이디어와 사이트만 안전하게 수정·배포할 수 있습니다.
        로그인하거나 새 계정을 가입하여 나만의 프로젝트를 관리해 보세요.
      </p>
      <div class="auth-gate-actions">
        <button
          type="button"
          class="primary-btn"
          @click="openAuthModal('login', () => loadWorkspace(), '내 워크스페이스를 열려면 로그인해 주세요.')"
        >
          로그인하기
        </button>
        <button
          type="button"
          class="secondary-btn"
          @click="openAuthModal('register', () => loadWorkspace(), '새 메이커 계정을 가입하고 첫 사이트를 만들어 보세요.')"
        >
          회원가입
        </button>
      </div>
    </section>

    <template v-else>
      <section class="kpi-row">
        <div class="kpi-card">
          <span class="kpi-label">내 아이디어·협업 프로젝트</span>
          <strong class="kpi-value">{{ ideas.length }}건</strong>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">내 라이브 배포 사이트</span>
          <strong class="kpi-value">{{ publishedSitesCount }}개 <small class="kpi-sub">(초안 {{ draftSitesCount }}개)</small></strong>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">최근 30일 실주문·문의</span>
          <strong class="kpi-value">{{ workspaceSummary.totalMonthlyConversions ?? 0 }}건 <small class="kpi-sub">(평균 준비도 {{ workspaceSummary.avgReadinessScore ?? 0 }}점)</small></strong>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">대기 중인 팀 지원자</span>
          <strong class="kpi-value">{{ pendingApplicants.length }}명</strong>
        </div>
      </section>

      <section
        v-if="workspaceNotice"
        class="mb-4 rounded-xl border px-4 py-3 text-xs font-semibold flex items-center justify-between"
        :class="workspaceNoticeType === 'error' ? 'border-red-200 bg-red-50 text-red-700' : 'border-emerald-200 bg-emerald-50 text-emerald-700'"
        data-testid="ws-notice-banner"
      >
        <span>{{ workspaceNotice }}</span>
        <button type="button" class="underline font-bold" @click="workspaceNotice = ''">닫기</button>
      </section>

      <section v-if="ssoErrorMessage" class="mb-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-xs font-medium text-red-700 flex items-center justify-between">
        <span>{{ ssoErrorMessage }}</span>
        <button type="button" class="underline font-bold" @click="ssoErrorMessage = ''">닫기</button>
      </section>

      <section class="ws-section">
        <div class="section-head">
          <h2>내 아이디어 & 브랜드 프로젝트 ({{ ideas.length }})</h2>
        </div>

        <div v-if="ideas.length === 0" class="empty-ws-box">
          <h3>아직 생성한 브랜드 아이디어가 없습니다</h3>
          <p>아이디어 한 줄로 브랜드 네이밍, 로고, 기획서, 라이브 사이트를 즉시 만들어 보세요.</p>
          <button type="button" class="primary-btn" @click="router.push('/studio')">
            + 첫 브랜드 아이디어 만들기
          </button>
        </div>

        <div v-else class="idea-grid">
          <article v-for="idea in ideas" :key="idea.id" class="idea-card">
            <div class="idea-top">
              <div class="idea-badges">
                <span class="type-tag">{{ formatSiteTypeLabel(idea.siteType) }}</span>
                <span class="owner-tag whitespace-nowrap shrink-0">{{ idea.isOwner ? '소유자' : '협업 팀원' }}</span>
                <span
                  v-if="resolvePublishState(idea) === 'PUBLIC'"
                  class="publish-badge published"
                  data-testid="ws-badge-published"
                >
                  배포 완료 · 전체 공개
                </span>
                <span
                  v-else-if="resolvePublishState(idea) === 'UNLISTED'"
                  class="publish-badge unlisted"
                  data-testid="ws-badge-unlisted"
                >
                  배포 완료 · 일부 공개
                </span>
                <span
                  v-else
                  class="publish-badge draft"
                  data-testid="ws-badge-draft"
                >
                  작성 중 · 비공개
                </span>
              </div>
              <span class="step-tag">진행 단계: {{ idea.currentStep }} / 6단계</span>
            </div>
            <div
              v-if="idea.selectedLogoSvg"
              class="logo-box rounded-xl px-2.5 py-1.5 inline-flex items-center border"
              :style="resolveLogoBackdropStyle(idea.selectedLogoSvg, idea.designTokens?.surface)"
              v-html="sanitizeSvg(idea.selectedLogoSvg)"
            ></div>
            <h3>{{ idea.selectedBrandName || idea.title }}</h3>
            <p class="prompt-preview">{{ idea.promptText }}</p>

            <div class="idea-meta">
              <span>소유자: {{ idea.authorDisplayName }}</span>
              <span v-if="idea.deployedUrl" class="live-url">{{ idea.deployedUrl }}</span>
            </div>

            <div
              v-if="resolveSiteMetric(idea)"
              class="ws-metric-strip"
              data-testid="ws-site-readiness-strip"
            >
              <span
                class="ws-readiness-pill"
                :class="Number(resolveSiteMetric(idea)?.readinessScore || 0) >= 85 ? 'ready' : 'warn'"
              >
                런칭 준비도 {{ resolveSiteMetric(idea)?.readinessScore ?? 0 }}점
              </span>
              <span class="ws-conv-meta">
                30일 주문 {{ resolveSiteMetric(idea)?.monthlyOrderCount ?? 0 }} · 문의 {{ resolveSiteMetric(idea)?.monthlyFormCount ?? 0 }}
              </span>
            </div>

            <div class="idea-actions">
              <button
                type="button"
                class="btn-studio"
                @click="router.push({ name: 'StudioView', params: { ideaId: idea.id } })"
              >
                AI 스튜디오 편집
              </button>
              <button
                v-if="resolveIdeaSiteSlug(idea)"
                type="button"
                class="btn-live"
                :data-testid="isIdeaPublished(idea) ? 'ws-btn-live-site' : 'ws-btn-preview-site'"
                @click="openLiveSiteInNewTab(resolveIdeaSiteSlug(idea))"
              >
                {{ isIdeaPublished(idea) ? '라이브 사이트 ↗' : '미리보기 ↗' }}
              </button>
              <button
                v-if="resolveIdeaSiteSlug(idea) && isCommerceSite(idea)"
                type="button"
                class="btn-live"
                :disabled="openingSsoSlug === resolveIdeaSiteSlug(idea)"
                data-testid="ws-btn-shop-admin-sso"
                @click="openShopAdminConsole(resolveIdeaSiteSlug(idea))"
              >
                {{ openingSsoSlug === resolveIdeaSiteSlug(idea) ? '연결 중...' : '스토어 운영 콘솔' }}
              </button>
              <button
                v-if="resolveIdeaSiteSlug(idea)"
                type="button"
                class="btn-live"
                data-testid="ws-btn-copy-link"
                @click="copyLiveSiteUrl(resolveIdeaSiteSlug(idea))"
              >
                {{ copiedSlug === resolveIdeaSiteSlug(idea) ? '링크 복사됨' : '링크 복사' }}
              </button>
              <button
                v-if="resolveIdeaSiteSlug(idea)"
                type="button"
                class="btn-live"
                data-testid="ws-btn-form-inbox"
                @click="openFormSubmissions(resolveIdeaSiteSlug(idea), String(idea.selectedBrandName || idea.title || ''))"
              >
                문의 접수함{{ Number(resolveSiteMetric(idea)?.monthlyFormCount || 0) > 0 ? ` (${resolveSiteMetric(idea)?.monthlyFormCount})` : '' }}
              </button>
              <button
                v-if="resolveIdeaSiteSlug(idea)"
                type="button"
                class="btn-live"
                data-testid="ws-btn-lounge"
                @click="router.push({ name: 'ProjectLoungeView', params: { siteSlug: resolveIdeaSiteSlug(idea) } })"
              >
                팀빌딩 라운지
              </button>
            </div>
          </article>
        </div>
      </section>

      <section v-if="pendingApplicants.length > 0" class="ws-section">
        <div class="section-head">
          <h2>내 프로젝트 합류 대기 지원자 ({{ pendingApplicants.length }})</h2>
        </div>
        <div class="applicant-list">
          <div v-for="app in pendingApplicants" :key="app.id" class="applicant-card">
            <div class="applicant-info">
              <div class="applicant-head">
                <strong>{{ app.displayName || app.username }}</strong>
                <span class="role-pill">{{ formatPositionRoleLabel(app.positionRole || app.memberRole) }}</span>
                <span class="site-pill">{{ app.siteName }}</span>
              </div>
              <p class="applicant-pitch">{{ app.applicationMessage || '프로젝트 합류를 신청했습니다.' }}</p>
            </div>
            <div class="applicant-actions">
              <select
                :value="getApplicantRole(app)"
                class="ws-role-select"
                aria-label="승인 시 부여할 역할"
                @change="setApplicantRole(String(app.id || ''), ($event.target as HTMLSelectElement).value)"
              >
                <option value="EDITOR">편집자</option>
                <option value="DEVELOPER">개발자</option>
                <option value="MD">커머스 MD</option>
                <option value="VIEWER">열람자</option>
              </select>
              <button
                type="button"
                class="ws-approve-btn"
                :disabled="processingApplicantId === String(app.id || '')"
                data-testid="ws-btn-approve-applicant"
                @click="handleApplicantDecision(app, 'ACTIVE')"
              >
                승인
              </button>
              <button
                type="button"
                class="ws-reject-btn"
                :disabled="processingApplicantId === String(app.id || '')"
                data-testid="ws-btn-reject-applicant"
                @click="handleApplicantDecision(app, 'REJECTED')"
              >
                거절
              </button>
              <button
                type="button"
                class="btn-live"
                @click="router.push({ name: 'ProjectLoungeView', params: { siteSlug: app.siteSlug } })"
              >
                라운지 보기
              </button>
            </div>
          </div>
        </div>
      </section>

      <CreatorTemplatesSection />
    </template>

    <div
      v-if="inboxModalOpen"
      class="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4"
      @click.self="inboxModalOpen = false"
    >
      <div class="w-full max-w-2xl max-h-[85vh] overflow-y-auto bg-white rounded-2xl border border-slate-200 shadow-2xl p-6 space-y-4">
        <div class="flex items-center justify-between border-b border-slate-100 pb-3">
          <div>
            <strong class="text-base font-bold text-slate-900">{{ inboxSiteTitle }} 문의 접수함</strong>
            <p class="text-xs text-slate-500 mt-0.5">방문객이 스토어프론트 폼으로 제출한 문의 내역입니다.</p>
          </div>
          <button
            type="button"
            class="px-3 py-1.5 rounded-lg border border-slate-200 text-xs font-bold text-slate-700"
            @click="inboxModalOpen = false"
          >
            닫기
          </button>
        </div>
        <div v-if="loadingInbox" class="py-10 text-center text-xs text-slate-500">문의 내역을 불러오는 중입니다...</div>
        <div v-else-if="formSubmissions.length === 0" class="py-10 text-center text-xs text-slate-500">
          접수된 문의가 없습니다.
        </div>
        <div v-else class="space-y-3">
          <div
            v-for="sub in formSubmissions"
            :key="sub.id"
            class="p-4 rounded-xl border border-slate-200 bg-slate-50 space-y-1.5 text-xs"
          >
            <div class="flex items-center justify-between">
              <strong class="text-slate-900">{{ sub.applicantName }} ({{ sub.phone || '-' }})</strong>
              <span class="text-slate-500">{{ sub.createdAt }}</span>
            </div>
            <div v-if="sub.optionValue" class="text-indigo-700 font-semibold">{{ sub.optionValue }}</div>
            <p class="text-slate-700 whitespace-pre-line">{{ sub.message }}</p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { KkumzEntity } from '@/types/kkumz';
import { computed, onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import CreatorTemplatesSection from '@/components/CreatorTemplatesSection.vue';
import { sanitizeSvg } from '@/utils/sanitizeHtml';
import { resolveLogoBackdropStyle } from '@/utils/colorContrast';
import {
  kkumzApi,
  kkumzAuth,
  isAuthenticated,
  openAuthModal,
  formatSiteTypeLabel,
  formatPositionRoleLabel,
} from '@/api/kkumzApi';

const router = useRouter();
const ideas = ref<KkumzEntity[]>([]);
const mySites = ref<KkumzEntity[]>([]);
const pendingApplicants = ref<KkumzEntity[]>([]);
const workspaceSummary = ref<KkumzEntity>({});
const applicantRoles = ref<Record<string, string>>({});
const processingApplicantId = ref('');
const workspaceNotice = ref('');
const workspaceNoticeType = ref<'success' | 'error'>('success');
const openingSsoSlug = ref('');
const copiedSlug = ref('');
const ssoErrorMessage = ref('');
const inboxModalOpen = ref(false);
const inboxSiteTitle = ref('');
const loadingInbox = ref(false);
const formSubmissions = ref<KkumzEntity[]>([]);

function isCommerceSite(idea: KkumzEntity): boolean {
  const t = String(idea?.siteType || '').toUpperCase();
  const linkedSite = resolveIdeaSite(idea);
  return Boolean(linkedSite?.shopSiteId) || t === 'COMMERCE' || t === 'HYBRID';
}

async function openShopAdminConsole(slug: string) {
  if (!slug || openingSsoSlug.value) return;
  openingSsoSlug.value = slug;
  ssoErrorMessage.value = '';
  try {
    const res = await kkumzApi.createShopAdminSso(slug);
    const redirectUrl = String(res?.redirectUrl || '').trim();
    if (!redirectUrl) {
      ssoErrorMessage.value = '스토어 운영 콘솔 연결 URL을 발급하지 못했습니다. 사이트 스캐폴딩 상태를 확인해 주세요.';
      return;
    }
    window.open(redirectUrl, '_blank', 'noopener,noreferrer');
  } catch (err) {
    ssoErrorMessage.value = err instanceof Error ? err.message : '스토어 운영 콘솔(SSO) 연결에 실패했습니다.';
  } finally {
    openingSsoSlug.value = '';
  }
}

async function openFormSubmissions(slug: string, title: string) {
  inboxSiteTitle.value = title || slug;
  inboxModalOpen.value = true;
  loadingInbox.value = true;
  try {
    formSubmissions.value = (await kkumzApi.listSiteFormSubmissions(slug)) || [];
  } catch {
    formSubmissions.value = [];
  } finally {
    loadingInbox.value = false;
  }
}

function goNewStudio() {
  if (!isAuthenticated.value) {
    openAuthModal('login', () => router.push('/studio?new=1'), '새 브랜드 스튜디오를 시작하려면 먼저 로그인해 주세요.');
    return;
  }
  router.push('/studio?new=1');
}

function openLiveSiteInNewTab(slug: string) {
  if (!slug) return;
  const url = router.resolve({ name: 'LiveSiteRendererView', params: { siteSlug: slug } }).href;
  window.open(url, '_blank', 'noopener,noreferrer');
}

async function copyLiveSiteUrl(slug: string) {
  if (!slug) return;
  const rel = router.resolve({ name: 'LiveSiteRendererView', params: { siteSlug: slug } }).href;
  const fullUrl = `${window.location.origin}${rel}`;
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(fullUrl);
    }
    copiedSlug.value = slug;
    setTimeout(() => {
      if (copiedSlug.value === slug) copiedSlug.value = '';
    }, 2000);
  } catch {
    workspaceNoticeType.value = 'success';
    workspaceNotice.value = `공유 링크: ${fullUrl}`;
  }
}

function resolveIdeaSite(idea: KkumzEntity): KkumzEntity | null {
  if (!idea) return null;
  if (idea.site && idea.site.siteSlug) return idea.site;
  if (Array.isArray(idea.deployedSites) && idea.deployedSites.length > 0) {
    return idea.deployedSites[0];
  }
  return null;
}

function resolveIdeaSiteSlug(idea: KkumzEntity): string {
  const site = resolveIdeaSite(idea);
  return site?.siteSlug || idea?.selectedSiteSlug || '';
}

function resolvePublishState(idea: KkumzEntity): 'PUBLIC' | 'UNLISTED' | 'DRAFT' {
  const site = resolveIdeaSite(idea);
  const vis = String(site?.visibility || idea?.visibility || '').toUpperCase();
  const hasPublishedVer =
    site &&
    String(site.status || '').toUpperCase() === 'ACTIVE' &&
    site.publishedVersion !== null &&
    site.publishedVersion !== undefined &&
    Number(site.publishedVersion) > 0;
  if (hasPublishedVer || Boolean(site?.isPublished)) {
    if (vis === 'UNLISTED') return 'UNLISTED';
    if (vis === 'PRIVATE') return 'DRAFT';
    return 'PUBLIC';
  }
  if (String(idea?.status || '').toUpperCase() === 'PUBLISHED') {
    if (vis === 'UNLISTED') return 'UNLISTED';
    if (vis === 'PUBLIC') return 'PUBLIC';
  }
  return 'DRAFT';
}

function isIdeaPublished(idea: KkumzEntity): boolean {
  return resolvePublishState(idea) !== 'DRAFT';
}

const publishedSitesCount = computed(
  () => mySites.value.filter((s: KkumzEntity) => Boolean(s.isPublished)).length,
);
const draftSitesCount = computed(
  () => mySites.value.filter((s: KkumzEntity) => !s.isPublished).length,
);
const totalLikesCount = computed(() => mySites.value.reduce((acc, s) => acc + (s.likeCount || 0), 0));

let workspaceLoading = false;

function resolveSiteMetric(idea: KkumzEntity): KkumzEntity | null {
  const slug = resolveIdeaSiteSlug(idea);
  const metrics = workspaceSummary.value?.siteMetrics as Record<string, KkumzEntity> | undefined;
  if (!slug || !metrics || !metrics[slug]) return null;
  return metrics[slug];
}

function getApplicantRole(app: KkumzEntity): string {
  const id = String(app.id || '');
  if (id && applicantRoles.value[id]) return applicantRoles.value[id];
  const preset = String(app.memberRole || '').toUpperCase();
  if (['EDITOR', 'DEVELOPER', 'MD', 'VIEWER'].includes(preset)) return preset;
  return 'EDITOR';
}

function setApplicantRole(id: string, role: string) {
  if (!id) return;
  applicantRoles.value = { ...applicantRoles.value, [id]: role };
}

async function handleApplicantDecision(app: KkumzEntity, status: 'ACTIVE' | 'REJECTED') {
  const siteId = String(app.siteId || app.siteSlug || '');
  const memberId = String(app.id || '');
  if (!siteId || !memberId || processingApplicantId.value) return;
  processingApplicantId.value = memberId;
  workspaceNotice.value = '';
  try {
    const memberRole = status === 'ACTIVE' ? getApplicantRole(app) : undefined;
    await kkumzApi.updateTeamMemberStatus(siteId, memberId, { status, memberRole });
    workspaceNoticeType.value = 'success';
    workspaceNotice.value =
      status === 'ACTIVE'
        ? `${app.displayName || app.username}님의 합류를 승인하고 권한을 부여했습니다.`
        : `${app.displayName || app.username}님의 지원을 거절 처리했습니다.`;
    await loadWorkspace();
  } catch (err) {
    workspaceNoticeType.value = 'error';
    workspaceNotice.value = err instanceof Error ? err.message : '지원 심사 처리 중 오류가 발생했습니다.';
  } finally {
    processingApplicantId.value = '';
  }
}

async function loadWorkspace() {
  if (!isAuthenticated.value) {
    ideas.value = [];
    mySites.value = [];
    pendingApplicants.value = [];
    workspaceSummary.value = {};
    return;
  }
  if (workspaceLoading) return;
  workspaceLoading = true;
  try {
    const [fetchedIdeas, summary] = await Promise.all([
      kkumzApi.listIdeas({ mineOnly: true }).then((r) => r || []),
      kkumzApi.getWorkspaceSummary().catch((err): KkumzEntity => {
        workspaceNoticeType.value = 'error';
        workspaceNotice.value =
          err instanceof Error ? err.message : '워크스페이스 운영 요약을 불러오지 못했습니다.';
        return {};
      }),
    ]);
    ideas.value = fetchedIdeas;
    workspaceSummary.value = summary;

    const siteMap = new Map<string, KkumzEntity>();
    for (const idea of fetchedIdeas) {
      const sitesFromIdea =
        Array.isArray(idea.deployedSites) && idea.deployedSites.length > 0
          ? idea.deployedSites
          : idea.site
            ? [idea.site]
            : [];
      for (const s of sitesFromIdea) {
        if (s && s.siteSlug && !siteMap.has(s.siteSlug)) {
          const isPub =
            typeof s.isPublished === 'boolean'
              ? s.isPublished
              : String(s.status || '').toUpperCase() === 'ACTIVE' &&
                String(s.visibility || '').toUpperCase() === 'PUBLIC' &&
                s.publishedVersion !== null &&
                s.publishedVersion !== undefined &&
                Number(s.publishedVersion) > 0;
          siteMap.set(s.siteSlug, { ...s, isPublished: isPub });
        }
      }
    }
    mySites.value = Array.from(siteMap.values());
    pendingApplicants.value = Array.isArray(summary?.pendingApplicants) ? summary.pendingApplicants : [];
  } finally {
    workspaceLoading = false;
  }
}

watch(
  () => kkumzAuth.user?.username,
  () => {
    loadWorkspace();
  },
);

onMounted(() => {
  loadWorkspace();
});
</script>

<style scoped>
.workspace-page {
  display: flex;
  flex-direction: column;
  gap: 24px;
}
.ws-header {
  background: #fff;
  border: 1px solid #e2e8f0;
  border-radius: 20px;
  padding: 28px;
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}
.ws-kicker {
  font-size: 11px;
  font-weight: 800;
  color: #4f46e5;
  letter-spacing: 0.06em;
}
.ws-header h1 {
  margin: 6px 0 8px;
  font-size: 24px;
}
.ws-header p {
  margin: 0;
  color: #64748b;
  font-size: 14px;
}
.primary-btn {
  padding: 12px 20px;
  border-radius: 12px;
  border: none;
  background: #4f46e5;
  color: #fff;
  font-weight: 800;
  cursor: pointer;
  white-space: nowrap;
  flex-shrink: 0;
}
.kpi-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}
.kpi-card {
  background: #fff;
  border: 1px solid #e2e8f0;
  border-radius: 16px;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.kpi-label {
  font-size: 13px;
  color: #64748b;
}
.kpi-value {
  font-size: 26px;
  font-weight: 800;
  color: #0f172a;
}
.ws-section {
  background: #fff;
  border: 1px solid #e2e8f0;
  border-radius: 20px;
  padding: 24px;
}
.section-head h2 {
  margin: 0 0 18px;
  font-size: 18px;
}
.idea-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(340px, 100%), 1fr));
  gap: 18px;
}
.idea-card {
  border: 1px solid #e2e8f0;
  border-radius: 16px;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.idea-top {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  font-size: 12px;
}
.type-tag {
  background: #eef2ff;
  color: #4f46e5;
  padding: 4px 10px;
  border-radius: 999px;
  font-weight: 700;
  white-space: nowrap;
}
.step-tag {
  color: #64748b;
  font-weight: 700;
  white-space: nowrap;
}
.logo-box {
  height: 36px;
}
.logo-box :deep(svg) {
  height: 34px;
  width: auto;
}
.idea-card h3 {
  margin: 0;
  font-size: 18px;
}
.prompt-preview {
  margin: 0;
  font-size: 13px;
  color: #475569;
  line-height: 1.55;
}
.idea-meta {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #64748b;
}
.live-url {
  font-family: monospace;
  color: #4f46e5;
  font-weight: 700;
}
.idea-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: auto;
  padding-top: 4px;
}
.btn-studio {
  flex: 1 1 100%;
  padding: 10px 14px;
  border-radius: 10px;
  border: none;
  background: #4f46e5;
  color: #fff;
  font-weight: 700;
  font-size: 13px;
  cursor: pointer;
  white-space: nowrap;
}
.btn-live {
  flex: 1 1 calc(50% - 4px);
  min-width: 118px;
  padding: 9px 10px;
  border-radius: 10px;
  border: 1px solid #cbd5e1;
  background: #fff;
  color: #1e293b;
  font-weight: 700;
  font-size: 12.5px;
  cursor: pointer;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  text-align: center;
}
.auth-gate-card {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 20px;
  padding: 48px 28px;
  text-align: center;
  max-width: 640px;
  margin: 16px auto;
}
.auth-gate-badge {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 999px;
  background: #eef2ff;
  color: #4f46e5;
  font-size: 11px;
  font-weight: 800;
  margin-bottom: 12px;
}
.auth-gate-card h2 {
  margin: 0 0 10px;
  font-size: 22px;
  color: #0f172a;
}
.auth-gate-card p {
  margin: 0 auto 24px;
  max-width: 480px;
  font-size: 14px;
  color: #64748b;
  line-height: 1.6;
}
.auth-gate-actions {
  display: flex;
  justify-content: center;
  gap: 10px;
}
.secondary-btn {
  padding: 12px 20px;
  border-radius: 12px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #0f172a;
  font-weight: 800;
  cursor: pointer;
}
.idea-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}
.owner-tag {
  background: #f1f5f9;
  color: #334155;
  padding: 4px 10px;
  border-radius: 999px;
  font-weight: 700;
  white-space: nowrap;
}
.publish-badge {
  padding: 4px 10px;
  border-radius: 999px;
  font-weight: 800;
  font-size: 11px;
  white-space: nowrap;
}
.publish-badge.draft {
  background: #fef3c7;
  color: #92400e;
}
.publish-badge.published {
  background: #dcfce7;
  color: #166534;
}
.publish-badge.unlisted {
  background: #e0e7ff;
  color: #3730a3;
}
.kpi-sub {
  font-size: 13px;
  font-weight: 700;
  color: #64748b;
}
.empty-ws-box {
  text-align: center;
  padding: 40px 20px;
  border: 1px dashed #cbd5e1;
  border-radius: 16px;
  background: #f8fafc;
}
.empty-ws-box h3 {
  margin: 0 0 8px;
  font-size: 17px;
}
.empty-ws-box p {
  margin: 0 0 18px;
  font-size: 13px;
  color: #64748b;
}
.applicant-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.applicant-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  padding: 16px 20px;
  border: 1px solid #e2e8f0;
  border-radius: 14px;
  background: #f8fafc;
}
.applicant-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.role-pill {
  font-size: 11px;
  font-weight: 700;
  padding: 3px 8px;
  border-radius: 6px;
  background: #eef2ff;
  color: #4f46e5;
}
.site-pill {
  font-size: 11px;
  font-weight: 700;
  padding: 3px 8px;
  border-radius: 6px;
  background: #e2e8f0;
  color: #334155;
}
.applicant-pitch {
  margin: 0;
  font-size: 13px;
  color: #475569;
}
.ws-metric-strip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  font-size: 11.5px;
}
.ws-readiness-pill {
  padding: 2px 8px;
  border-radius: 999px;
  font-weight: 800;
  white-space: nowrap;
}
.ws-readiness-pill.ready {
  background: #dcfce7;
  color: #166534;
}
.ws-readiness-pill.warn {
  background: #fef3c7;
  color: #92400e;
}
.ws-conv-meta {
  color: #475569;
  font-weight: 700;
  white-space: nowrap;
}
.applicant-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}
.ws-role-select {
  padding: 6px 8px;
  border-radius: 8px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  font-size: 12px;
  font-weight: 700;
  color: #1e293b;
}
.ws-approve-btn {
  padding: 7px 12px;
  border-radius: 8px;
  border: none;
  background: #059669;
  color: #ffffff;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
  white-space: nowrap;
}
.ws-reject-btn {
  padding: 7px 12px;
  border-radius: 8px;
  border: 1px solid #cbd5e1;
  background: #f1f5f9;
  color: #334155;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
  white-space: nowrap;
}
@media (max-width: 900px) {
  .kpi-row {
    grid-template-columns: repeat(2, 1fr);
    gap: 12px;
  }
}
@media (max-width: 768px) {
  .ws-header {
    padding: 20px 16px;
  }
  .ws-header h1 {
    font-size: 20px;
  }
  .ws-section {
    padding: 18px 14px;
  }
  .idea-grid {
    grid-template-columns: 1fr;
  }
  .idea-top,
  .idea-meta,
  .applicant-card {
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
  }
  .idea-badges {
    flex-wrap: wrap;
  }
}
</style>
