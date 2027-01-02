<template>
  <div class="feed-page">
    <!-- 히어로: 깨끗하고 세련된 모던 AI 스튜디오 랜딩 (v0 / Perplexity 스타일) -->
    <section class="hero-section">
      <!-- 배경 소프트 바이올렛 글로우 -->
      <div class="hero-glow"></div>

      <div class="hero-inner">
        <!-- 1. 미니 뱃지 -->
        <div class="hero-badge">
          <span class="badge-dot"></span>
          <span class="badge-title">AI 브랜드·멀티사이트 스튜디오</span>
          <span class="badge-divider">·</span>
          <span class="badge-sub">네이밍 · 로고 · 기획서 · 라이브 웹</span>
        </div>

        <!-- 2. 명확하고 날카로운 가치 제안 헤드라인 -->
        <h1 class="hero-heading">
          아이디어 한 줄로 완성하는<br />
          <span class="gradient-text">나만의 라이브 브랜드 사이트</span>
        </h1>
        <p class="hero-desc">
          브랜드 네이밍부터 고해상도 로고, 서비스 기획서, 실제 동작하는 커머스·웹사이트까지 AI가 단 1분 만에 완성합니다.
        </p>

        <!-- 3. 고도화된 프롬프트 카드 (인풋 + 타입 칩 + CTA 일체형) -->
        <div class="prompt-card">
          <textarea
            v-model="quickPrompt"
            class="prompt-textarea"
            rows="3"
            placeholder="어떤 브랜드나 서비스를 만들고 싶으신가요? (예: 제주 서귀포 첫물 유기농 말차와 수제 백자 다완을 판매하는 프리미엄 다도 스토어)"
            @keydown.enter.exact.prevent="startStudioWithPrompt(false)"
          ></textarea>

          <div class="prompt-bottom-bar">
            <!-- 사이트 타입 칩 셀렉터 -->
            <div class="type-chips">
              <button
                v-for="opt in siteTypeOptions"
                :key="opt.value"
                type="button"
                class="type-chip-btn"
                :class="{ active: quickSiteType === opt.value }"
                @click="quickSiteType = opt.value"
              >
                {{ opt.label }}
              </button>
            </div>

            <!-- 메인 CTA 버튼 그룹 (이지 스튜디오 이동 + 1분 자동 완성 패스트트랙) -->
            <div class="prompt-cta-group">
              <button
                class="fasttrack-cta-btn"
                type="button"
                data-testid="feed-fasttrack-btn"
                :disabled="creating"
                @click="startStudioWithPrompt(true)"
              >
                <svg class="fast-svg" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
                  <path fill-rule="evenodd" d="M11.3 1.046A1 1 0 0112 2v5h4a1 1 0 01.82 1.573l-7 10A1 1 0 018 18v-5H4a1 1 0 01-.82-1.573l7-10a1 1 0 011.12-.38z" clip-rule="evenodd" />
                </svg>
                <span>{{ creating ? '자동 완성 준비 중...' : '1분 자동 완성으로 바로 보기' }}</span>
              </button>
              <button
                class="create-cta-btn"
                type="button"
                data-testid="feed-studio-btn"
                :disabled="creating"
                @click="startStudioWithPrompt(false)"
              >
                <span v-if="creating" class="btn-spinner"></span>
                <span>{{ creating ? '스튜디오 준비 중...' : 'AI 스튜디오에서 만들기' }}</span>
                <span class="arrow">→</span>
              </button>
            </div>
          </div>
        </div>

        <div v-if="promptError" class="prompt-error-alert" role="alert">
          <span>{{ promptError }}</span>
          <button type="button" class="prompt-error-close" @click="promptError = ''">닫기</button>
        </div>

        <!-- 4. 정제된 추천 키워드 태그 -->
        <div v-if="presetKeywords.length > 0" class="sample-keywords">
          <span class="sample-label">추천 키워드:</span>
          <div class="sample-list">
            <button
              v-for="preset in presetKeywords"
              :key="preset.code"
              type="button"
              class="sample-pill"
              @click="applySample(preset.siteType || '', preset.prompt || '')"
            >
              # {{ preset.title || preset.label }}
            </button>
          </div>
        </div>
      </div>
    </section>

    <!-- 쇼케이스 탐색 툴바 (2단 분리 및 반응형 정렬 개선) -->
    <section class="filter-section">
      <div class="filter-top-row">
        <!-- 카테고리 탭 -->
        <div class="filter-tabs">
          <button
            v-for="tab in filterTabs"
            :key="tab.value"
            type="button"
            class="tab-btn"
            :class="{ active: selectedSiteType === tab.value }"
            @click="selectSiteTypeFilter(tab.value)"
          >
            {{ tab.label }}
          </button>
        </div>

        <!-- 우측 컨트롤 그룹 -->
        <div class="filter-controls-group">
          <!-- 포지션 필터 -->
          <div class="select-wrapper">
            <select v-model="selectedRecruitRole" class="custom-select" @change="loadFeed">
              <option value="ALL">전체 모집 포지션</option>
              <option value="FRONTEND">프론트엔드 개발</option>
              <option value="BACKEND">백엔드 개발</option>
              <option value="DESIGNER">브랜드·프로덕트 디자이너</option>
              <option value="MARKETER">그로스 마케터</option>
              <option value="MD">커머스 상품 MD</option>
              <option value="PLANNER">서비스 기획·PM</option>
              <option value="CO_FOUNDER">공동창업자</option>
            </select>
          </div>

          <!-- 정렬 세그먼트 -->
          <div class="sort-segment">
            <button
              type="button"
              class="sort-btn"
              :class="{ active: sortBy === 'POPULAR' }"
              @click="changeSort('POPULAR')"
            >
              인기순
            </button>
            <button
              type="button"
              class="sort-btn"
              :class="{ active: sortBy === 'LATEST' }"
              @click="changeSort('LATEST')"
            >
              최신순
            </button>
          </div>

          <!-- 검색창 -->
          <div class="search-box">
            <svg class="search-icon" viewBox="0 0 20 20" fill="currentColor">
              <path fill-rule="evenodd" d="M9 3.5a5.5 5.5 0 100 11 5.5 5.5 0 000-11zM2 9a7 7 0 1112.452 4.391l3.328 3.329a.75.75 0 11-1.06 1.06l-3.329-3.328A7 7 0 012 9z" clip-rule="evenodd" />
            </svg>
            <input
              v-model="keyword"
              type="text"
              class="search-input"
              placeholder="브랜드명, 슬로건 검색..."
              autocomplete="off"
              @keyup.enter="loadFeed"
            />
            <button v-if="keyword" type="button" class="search-clear-btn" @click="clearKeyword">닫기</button>
          </div>
        </div>
      </div>
    </section>

    <!-- 쇼케이스 그리드 (다이어트된 깔끔한 카드) -->
    <section v-if="loading" class="loading-state">
      <div class="loading-spinner"></div>
      <p>창업가들의 생생한 브랜드 쇼케이스를 불러오는 중입니다...</p>
    </section>

    <section v-else-if="feedItems.length === 0" class="empty-state">
      <h3>발견된 쇼케이스가 없습니다</h3>
      <p>새로운 아이디어로 첫 번째 브랜드 쇼케이스의 주인공이 되어보세요.</p>
      <button class="empty-cta" type="button" @click="router.push('/studio')">
        새 아이디어 만들기
      </button>
    </section>

    <section v-else class="showcase-grid">
      <article v-for="item in feedItems" :key="item.id" class="showcase-card">
        <div
          class="card-banner cursor-pointer"
          :class="{
            'is-dark-banner': isDarkColor(item.designTokens?.surface) || Boolean(item.heroBannerImage),
            'has-hero-thumb': Boolean(item.heroBannerImage),
          }"
          :style="{
            background: item.designTokens?.surface || '#f8fafc',
            borderBottomColor: isDarkColor(item.designTokens?.surface)
              ? 'rgba(255, 255, 255, 0.12)'
              : (item.designTokens?.primary || '#1e293b') + '15',
          }"
          title="라이브 사이트 열기"
          @click="openLiveSite(item)"
        >
          <img
            v-if="item.heroBannerImage"
            :src="item.heroBannerImage"
            :alt="item.siteName"
            class="banner-hero-bg"
            loading="eager"
          />
          <div v-if="item.heroBannerImage" class="banner-hero-scrim"></div>
          <div class="banner-top">
            <div class="badge-row">
              <span class="type-pill" :class="item.siteType?.toLowerCase()">
                {{ formatSiteTypeLabel(item.siteType) }}
              </span>
              <span v-if="item.canEdit" class="my-site-pill">
                {{ item.isOwner ? '내 사이트' : '팀 프로젝트' }}
              </span>
              <span v-if="item.isFeatured" class="featured-pill">
                <svg class="inline-icon" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
                  <path d="M9.049 2.927c.3-.921 1.603-.921 1.902 0l1.07 3.292a1 1 0 00.95.69h3.462c.969 0 1.371 1.24.588 1.81l-2.8 2.034a1 1 0 00-.364 1.118l1.07 3.292c.3.921-.755 1.688-1.54 1.118l-2.8-2.034a1 1 0 00-1.175 0l-2.8 2.034c-.784.57-1.838-.197-1.539-1.118l1.07-3.292a1 1 0 00-.364-1.118L2.98 8.72c-.783-.57-.38-1.81.588-1.81h3.461a1 1 0 00.951-.69l1.07-3.292z" />
                </svg>
                추천 쇼케이스
              </span>
            </div>
            <div class="capability-pills">
              <span
                v-for="cap in resolveVisitorCapabilities(item)"
                :key="cap"
                class="deploy-pill"
              >
                {{ cap }}
              </span>
            </div>
          </div>
          <div
            class="logo-preview rounded-xl px-3 py-1.5 inline-flex items-center border"
            :style="resolveLogoBackdropStyle(item.logoSvg, item.designTokens?.surface)"
            v-html="sanitizeSvg(item.logoSvg)"
          ></div>
        </div>

        <div class="card-body">
          <div class="title-row">
            <h2 class="cursor-pointer hover:text-indigo-600 transition-colors" @click="openLiveSite(item)">
              {{ item.siteName }}
            </h2>
          </div>
          <p class="slogan">{{ item.brandSlogan }}</p>

          <div class="tag-row">
            <span v-for="tag in (item.tags || []).slice(0, 4)" :key="tag" class="tag-chip">#{{ tag }}</span>
          </div>

          <!-- 모집 중인 포지션 요약 (팀빌딩 연동 강화) -->
          <div v-if="item.openRecruits && item.openRecruits.length > 0" class="recruit-summary" @click="openLounge(item)">
            <div class="recruit-summary-head">
              <span class="recruit-dot"></span>
              <strong>팀원 모집 중 ({{ item.openRecruits.length }})</strong>
              <span class="recruit-more">지원하기 →</span>
            </div>
            <div class="recruit-chips">
              <span v-for="rec in item.openRecruits.slice(0, 3)" :key="rec.id" class="role-chip">
                {{ formatPositionRoleLabel(rec.positionRole) }} ({{ rec.recruitedCount }}/{{ rec.headcount }})
              </span>
            </div>
          </div>
        </div>

        <div class="card-footer">
          <div class="metrics">
            <button type="button" class="like-btn" @click="handleLike(item)">
              <svg class="like-icon-svg" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
                <path fill-rule="evenodd" d="M3.172 5.172a4 4 0 015.656 0L10 6.343l1.172-1.171a4 4 0 115.656 5.656L10 17.657l-6.828-6.829a4 4 0 010-5.656z" clip-rule="evenodd" />
              </svg>
              <span>{{ item.likeCount }}</span>
            </button>
            <button type="button" class="comment-btn" @click="openCommentModal(item)">
              댓글 {{ item.commentCount }}
            </button>
            <button
              type="button"
              class="comment-btn"
              data-testid="feed-share-btn"
              @click="handleShareSite(item)"
            >
              {{ copiedSlug === item.siteSlug ? '링크 복사됨' : '공유' }}
            </button>
            <span class="view-stat">조회 {{ item.viewCount }}</span>
          </div>

          <div class="card-actions">
            <button v-if="item.canEdit" type="button" class="btn-outline" @click="openStudio(item)">
              스튜디오 편집
            </button>
            <button type="button" class="btn-solid" @click="openLiveSite(item)">
              라이브 사이트 →
            </button>
          </div>
        </div>
      </article>
    </section>

    <!-- 댓글 & 피드백 모달 -->
    <div v-if="activeSiteForComments" class="modal-backdrop" @click.self="activeSiteForComments = null">
      <div class="modal-panel">
        <div class="modal-header">
          <div>
            <h3>{{ activeSiteForComments.siteName }} — 커뮤니티 응원 & 피드백</h3>
            <p class="modal-sub">{{ activeSiteForComments.brandSlogan }}</p>
          </div>
          <button type="button" class="close-btn" @click="activeSiteForComments = null">닫기</button>
        </div>

        <div class="comment-list">
          <div v-for="cmt in comments" :key="cmt.id" class="comment-item">
            <div class="comment-meta">
              <strong>{{ cmt.displayName }}</strong>
              <span class="role-badge">{{ cmt.authorRoleBadge }}</span>
            </div>
            <p>{{ cmt.content }}</p>
          </div>
          <div v-if="comments.length === 0" class="empty-comment">첫 응원 댓글을 남겨보세요!</div>
        </div>

        <div class="comment-form">
          <input
            v-model="newCommentAuthor"
            type="text"
            placeholder="작성자 닉네임"
            autocomplete="nickname"
            style="max-width: 140px"
          />
          <input
            v-model="newCommentText"
            type="text"
            placeholder="브랜드 피드백이나 응원 메시지를 남겨주세요..."
            autocomplete="off"
            @keyup.enter="submitComment"
          />
          <button type="button" @click="submitComment">등록</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { extractErrorMessage, type KkumzEntity, type KkumzRecord } from '@/types/kkumz';
import { onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import { isChunkLoadError } from '@/router/chunkRecovery';
import { sanitizeSvg } from '@/utils/sanitizeHtml';
import { isDarkColor, resolveLogoBackdropStyle } from '@/utils/colorContrast';
import {
  kkumzApi,
  kkumzAuth,
  isAuthenticated,
  openAuthModal,
  formatSiteTypeLabel,
  formatPositionRoleLabel,
} from '@/api/kkumzApi';

const featureLabelMap = ref<Record<string, string>>({});

function resolveVisitorCapabilities(item: KkumzEntity): string[] {
  const features = Array.isArray(item?.enabledFeatures) ? item.enabledFeatures : [];
  const labels: string[] = [];
  for (const code of features) {
    const label = featureLabelMap.value[String(code)];
    if (label && !labels.includes(label)) {
      labels.push(label);
    }
    if (labels.length >= 2) break;
  }
  if (labels.length === 0) {
    return [formatSiteTypeLabel(item?.siteType)];
  }
  return labels;
}

const router = useRouter();

const siteTypeOptions = [
  { value: 'COMMERCE', label: '온라인 쇼핑몰·예약 사이트' },
  { value: 'CMS_SITE', label: '브랜드·홍보 홈페이지' },
  { value: 'HYBRID', label: '홍보 + 쇼핑 복합 사이트' },
];

const filterTabs = [
  { value: 'ALL', label: '전체 쇼케이스' },
  { value: 'COMMERCE', label: '온라인 쇼핑몰·예약 사이트' },
  { value: 'CMS_SITE', label: '브랜드·홍보 홈페이지' },
  { value: 'HYBRID', label: '홍보 + 쇼핑 복합 사이트' },
];

const feedItems = ref<KkumzEntity[]>([]);
const presetKeywords = ref<KkumzEntity[]>([]);
const loading = ref(false);
const creating = ref(false);
const promptError = ref('');

const quickSiteType = ref('COMMERCE');
const quickPrompt = ref('');

const selectedSiteType = ref('ALL');
const selectedRecruitRole = ref('ALL');
const sortBy = ref('POPULAR');
const keyword = ref('');

const activeSiteForComments = ref<any | null>(null);
const comments = ref<KkumzEntity[]>([]);
const newCommentAuthor = ref('');
const newCommentText = ref('');

async function loadStudioPresets() {
  try {
    const meta = await kkumzApi.getStudioMetadata();
    presetKeywords.value = meta?.starterPresets || [];
    const catalog = Array.isArray(meta?.featureCatalog) ? meta.featureCatalog : [];
    const nextMap: Record<string, string> = {};
    for (const entry of catalog) {
      const code = String(entry?.featureCode || '').trim();
      const name = String(entry?.title || entry?.featureName || '').trim();
      if (code && name) {
        nextMap[code] = name;
      }
    }
    featureLabelMap.value = nextMap;
  } catch {
    presetKeywords.value = [];
  }
}

async function loadFeed() {
  loading.value = true;
  try {
    feedItems.value =
      (await kkumzApi.getCommunityFeed({
        siteType: selectedSiteType.value,
        recruitRole: selectedRecruitRole.value,
        sortBy: sortBy.value,
        keyword: keyword.value,
      })) || [];
  } finally {
    loading.value = false;
  }
}

function selectSiteTypeFilter(type: string) {
  selectedSiteType.value = type;
  loadFeed();
}

function changeSort(sort: string) {
  sortBy.value = sort;
  loadFeed();
}

function clearKeyword() {
  keyword.value = '';
  loadFeed();
}

function applySample(siteType: string, prompt: string) {
  quickSiteType.value = siteType;
  quickPrompt.value = prompt;
}

async function startStudioWithPrompt(fastTrack = false) {
  promptError.value = '';
  if (!isAuthenticated.value) {
    openAuthModal(
      'login',
      () => startStudioWithPrompt(fastTrack),
      quickPrompt.value.trim()
        ? '입력하신 아이디어로 나만의 사이트를 생성하려면 로그인 또는 회원가입이 필요합니다.'
        : '새 브랜드 아이디어를 시작하려면 로그인 또는 회원가입이 필요합니다.',
    );
    return;
  }
  if (!quickPrompt.value.trim()) {
    try {
      const nextQuery: Record<string, string> = {};
      if (quickSiteType.value) {
        nextQuery.siteType = quickSiteType.value;
      }
      if (fastTrack) {
        nextQuery.fastTrack = '1';
      }
      await router.push({
        name: 'StudioRootView',
        query: Object.keys(nextQuery).length > 0 ? nextQuery : undefined,
      });
    } catch (err: unknown) {
      if (!isChunkLoadError(err)) {
        promptError.value = extractErrorMessage(
          err,
          '스튜디오 화면을 여는 중 오류가 발생했습니다. 새로고침 후 다시 시도해 주세요.',
        );
      }
    }
    return;
  }
  creating.value = true;
  try {
    const trimmedPrompt = quickPrompt.value.trim();
    const created = await kkumzApi.createIdea({
      title: trimmedPrompt.slice(0, 40),
      promptText: trimmedPrompt,
      siteType: quickSiteType.value,
      visibility: 'PUBLIC',
    });
    if (created?.id) {
      await router.push({
        name: 'StudioView',
        params: { ideaId: String(created.id) },
        query: fastTrack ? { fastTrack: '1' } : undefined,
      });
    } else {
      await router.push({
        name: 'StudioRootView',
        query: fastTrack ? { fastTrack: '1' } : undefined,
      });
    }
  } catch (err: unknown) {
    if (isChunkLoadError(err) || kkumzAuth.authModalOpen) {
      return;
    }
    promptError.value = extractErrorMessage(
      err,
      '스튜디오를 준비하는 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.',
    );
  } finally {
    creating.value = false;
  }
}

async function handleLike(item: KkumzEntity) {
  if (!isAuthenticated.value) {
    openAuthModal(
      'login',
      () => handleLike(item),
      '브랜드 쇼케이스에 응원 좋아요를 남기려면 먼저 로그인해 주세요.',
    );
    return;
  }
  const res = await kkumzApi.toggleSiteLike(String(item.id || ""), kkumzAuth.user?.username || '');
  item.likeCount = res.likeCount;
}

const copiedSlug = ref('');
async function handleShareSite(item: KkumzEntity) {
  const slug = String(item.siteSlug || '');
  if (!slug) return;
  const shareUrl = `${window.location.origin}/s/${slug}`;
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(shareUrl);
    }
  } catch {
    // ignore clipboard fallback
  }
  copiedSlug.value = slug;
  setTimeout(() => {
    if (copiedSlug.value === slug) copiedSlug.value = '';
  }, 2200);
}

async function openCommentModal(item: KkumzEntity) {
  activeSiteForComments.value = item;
  if (kkumzAuth.user?.realname || kkumzAuth.user?.username) {
    newCommentAuthor.value = kkumzAuth.user.realname || kkumzAuth.user.username || '';
  }
  comments.value = (await kkumzApi.listSiteComments(String(item.id || ""))) || [];
}

async function submitComment() {
  if (!activeSiteForComments.value || !newCommentText.value.trim()) return;
  if (!isAuthenticated.value) {
    openAuthModal(
      'login',
      () => submitComment(),
      '커뮤니티 응원 댓글을 작성하려면 먼저 로그인해 주세요.',
    );
    return;
  }
  const displayAuthor =
    newCommentAuthor.value.trim() || kkumzAuth.user?.realname || kkumzAuth.user?.username || '메이커';
  comments.value = await kkumzApi.addSiteComment(activeSiteForComments.value.id, {
    username: kkumzAuth.user?.username || displayAuthor,
    displayName: displayAuthor,
    authorRoleBadge: '메이커 멤버',
    content: newCommentText.value.trim(),
  });
  activeSiteForComments.value.commentCount = comments.value.length;
  newCommentText.value = '';
}

function openStudio(item: KkumzEntity) {
  if (!item.canEdit) {
    return;
  }
  if (item.ideaId) {
    router.push({ name: 'StudioView', params: { ideaId: String(item.ideaId) } });
  } else {
    router.push({ name: 'StudioRootView' });
  }
}

function openLounge(item: KkumzEntity) {
  router.push({ name: 'ProjectLoungeView', params: { siteSlug: item.siteSlug } });
}

function openLiveSite(item: KkumzEntity) {
  const url = router.resolve({ name: 'LiveSiteRendererView', params: { siteSlug: item.siteSlug } }).href;
  window.open(url, '_blank', 'noopener,noreferrer');
}

watch(
  () => kkumzAuth.user?.username,
  () => {
    loadFeed();
  },
);

onMounted(() => {
  loadStudioPresets();
  loadFeed();
});
</script>

<style scoped>
.feed-page {
  display: flex;
  flex-direction: column;
  gap: 36px;
  width: 100%;
  max-width: 1280px;
  min-width: 0;
  margin: 0 auto;
  padding: 0 16px 64px;
}

/* ============================================================
   1. HERO SECTION (모던 라이트 & 바이올렛 글로우)
   ============================================================ */
.hero-section {
  position: relative;
  width: 100%;
  max-width: 100%;
  min-width: 0;
  padding: 56px 20px 48px;
  text-align: center;
  overflow: hidden;
  border-radius: 28px;
  background: linear-gradient(180deg, #ffffff 0%, #fcfaff 100%);
  border: 1px solid rgba(226, 232, 240, 0.8);
  box-shadow: 0 10px 30px -10px rgba(99, 102, 241, 0.07);
}

.hero-glow {
  position: absolute;
  top: -80px;
  left: 50%;
  transform: translateX(-50%);
  width: 680px;
  height: 320px;
  background: radial-gradient(circle, rgba(99, 102, 241, 0.15) 0%, rgba(168, 85, 247, 0.08) 50%, transparent 75%);
  filter: blur(48px);
  pointer-events: none;
  z-index: 0;
}

.hero-inner {
  position: relative;
  z-index: 1;
  max-width: 820px;
  margin: 0 auto;
}

/* 미니 뱃지 */
.hero-badge {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 14px;
  border-radius: 9999px;
  background: #f5f3ff;
  border: 1px solid #ede9fe;
  font-size: 12px;
  margin-bottom: 20px;
}
.badge-dot {
  width: 7px;
  height: 7px;
  flex-shrink: 0;
  border-radius: 50%;
  background: #6366f1;
  animation: pulseDot 2s infinite ease-in-out;
}
@keyframes pulseDot {
  0%, 100% { opacity: 1; transform: scale(1); }
  50% { opacity: 0.4; transform: scale(0.85); }
}
.badge-title {
  color: #4f46e5;
  font-weight: 700;
  white-space: nowrap;
}
.badge-divider {
  color: #cbd5e1;
  flex-shrink: 0;
}
.badge-sub {
  color: #475569;
  font-weight: 500;
}

/* 헤드라인 & 서브카피 */
.hero-heading {
  font-size: 38px;
  line-height: 1.28;
  font-weight: 900;
  color: #0f172a;
  letter-spacing: -0.025em;
  word-break: keep-all;
  text-wrap: balance;
  margin: 0 0 14px;
}
.gradient-text {
  background: linear-gradient(135deg, #4f46e5 0%, #7c3aed 50%, #db2777 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
}
.hero-desc {
  font-size: 15px;
  line-height: 1.65;
  color: #64748b;
  word-break: keep-all;
  max-width: 640px;
  margin: 0 auto 32px;
}

/* 프롬프트 인풋 카드 */
.prompt-card {
  background: #ffffff;
  border-radius: 20px;
  border: 1.5px solid #e2e8f0;
  box-shadow: 0 16px 36px -8px rgba(15, 23, 42, 0.08), 0 0 0 1px rgba(99, 102, 241, 0.04);
  padding: 16px 18px 14px;
  text-align: left;
  transition: all 0.2s ease;
}
.prompt-card:focus-within {
  border-color: #6366f1;
  box-shadow: 0 20px 40px -10px rgba(99, 102, 241, 0.16), 0 0 0 4px rgba(99, 102, 241, 0.12);
}
.prompt-textarea {
  width: 100%;
  border: none;
  background: transparent;
  outline: none;
  font-size: 15px;
  line-height: 1.55;
  color: #0f172a;
  resize: none;
  overflow-y: auto;
  scrollbar-width: none;
  font-family: inherit;
}
.prompt-textarea::-webkit-scrollbar {
  display: none;
}
.prompt-textarea::placeholder {
  color: #94a3b8;
}

/* 프롬프트 카드 하단 바 */
.prompt-bottom-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 12px;
  margin-top: 8px;
  border-top: 1px solid #f1f5f9;
  flex-wrap: wrap;
}

.type-chips {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.type-chip-btn {
  padding: 6px 12px;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  color: #475569;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s ease;
}
.type-chip-btn:hover {
  background: #f1f5f9;
  color: #1e293b;
}
.type-chip-btn.active {
  background: #0f172a;
  border-color: #0f172a;
  color: #ffffff;
}

.prompt-cta-group {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.fasttrack-cta-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 10px 16px;
  border-radius: 12px;
  border: 1.5px solid #c7d2fe;
  background: #eef2ff;
  color: #3730a3;
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
  transition: all 0.18s ease;
}
.fasttrack-cta-btn:hover:not(:disabled) {
  background: #e0e7ff;
  border-color: #6366f1;
  transform: translateY(-1px);
}
.fasttrack-cta-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}
.fast-svg {
  width: 15px;
  height: 15px;
  flex-shrink: 0;
}
.inline-icon {
  width: 12px;
  height: 12px;
  display: inline-block;
  vertical-align: -2px;
  margin-right: 2px;
}
.like-icon-svg {
  width: 13px;
  height: 13px;
  color: #ef4444;
  flex-shrink: 0;
}

.create-cta-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 10px 20px;
  border-radius: 12px;
  border: none;
  background-color: #4f46e5;
  background-image: linear-gradient(135deg, #4f46e5 0%, #6366f1 100%);
  color: #ffffff;
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
  box-shadow: 0 4px 14px rgba(79, 70, 229, 0.3);
  transition: all 0.18s ease;
}
.create-cta-btn:hover:not(:disabled) {
  background-color: #4338ca;
  background-image: linear-gradient(135deg, #4338ca 0%, #4f46e5 100%);
  box-shadow: 0 6px 18px rgba(79, 70, 229, 0.4);
  transform: translateY(-1px);
}
.create-cta-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}
.btn-icon {
  font-size: 13px;
}
.arrow {
  font-size: 14px;
  transition: transform 0.15s ease;
}
.create-cta-btn:hover:not(:disabled) .arrow {
  transform: translateX(2px);
}
.btn-spinner {
  width: 14px;
  height: 14px;
  border: 2px solid rgba(255, 255, 255, 0.3);
  border-top-color: #ffffff;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}

.prompt-error-alert {
  margin-top: 12px;
  padding: 10px 14px;
  border-radius: 12px;
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  font-size: 13px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  text-align: left;
}
.prompt-error-close {
  border: 1px solid #fca5a5;
  background: #ffffff;
  color: #991b1b;
  border-radius: 8px;
  padding: 4px 10px;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
}

/* 추천 키워드 태그 */
.sample-keywords {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  margin-top: 18px;
  flex-wrap: wrap;
}
.sample-label {
  font-size: 12px;
  font-weight: 600;
  color: #475569;
}
.sample-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.sample-pill {
  border: 1px solid #e2e8f0;
  background: #ffffff;
  color: #475569;
  font-size: 12px;
  padding: 5px 12px;
  border-radius: 9999px;
  cursor: pointer;
  transition: all 0.15s ease;
}
.sample-pill:hover {
  border-color: #cbd5e1;
  background: #f8fafc;
  color: #4f46e5;
}

/* ============================================================
   2. FILTER & TOOLBAR SECTION (정돈된 2단 반응형)
   ============================================================ */
.filter-section {
  width: 100%;
  max-width: 100%;
  min-width: 0;
  background: #ffffff;
  border-radius: 18px;
  border: 1px solid #e2e8f0;
  padding: 12px 16px;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.03);
}

.filter-top-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  min-width: 0;
  max-width: 100%;
}

.filter-tabs {
  display: flex;
  gap: 6px;
  min-width: 0;
  max-width: 100%;
  overflow-x: auto;
  scrollbar-width: none;
}
.filter-tabs::-webkit-scrollbar {
  display: none;
}
.tab-btn {
  padding: 8px 14px;
  border-radius: 10px;
  border: 1px solid transparent;
  background: transparent;
  color: #64748b;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.15s ease;
}
.tab-btn:hover {
  background: #f8fafc;
  color: #1e293b;
}
.tab-btn.active {
  background: #f1f5f9;
  color: #0f172a;
  font-weight: 700;
}

.filter-controls-group {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

/* 포지션 드롭다운 */
.select-wrapper {
  position: relative;
}
.custom-select {
  background-color: #f8fafc;
  background-image: none;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  min-height: 40px;
  padding: 8px 12px;
  font-size: 13px;
  font-weight: 500;
  color: #334155;
  cursor: pointer;
  outline: none;
}
.custom-select:focus {
  border-color: #6366f1;
}

/* 정렬 세그먼트 */
.sort-segment {
  display: flex;
  background: #f1f5f9;
  padding: 3px;
  border-radius: 10px;
}
.sort-btn {
  border: none;
  background: transparent;
  padding: 5px 12px;
  border-radius: 7px;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  cursor: pointer;
  transition: all 0.12s ease;
}
.sort-btn.active {
  background: #ffffff;
  color: #0f172a;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.08);
}

/* 인라인 검색창 */
.search-box {
  position: relative;
  display: flex;
  align-items: center;
}
.search-icon {
  position: absolute;
  left: 10px;
  width: 15px;
  height: 15px;
  color: #94a3b8;
  pointer-events: none;
}
.search-input {
  width: 190px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 7px 28px 7px 32px;
  font-size: 12px;
  color: #1e293b;
  outline: none;
  transition: all 0.2s ease;
}
.search-input:focus {
  width: 230px;
  background: #ffffff;
  border-color: #6366f1;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.1);
}
.search-clear-btn {
  position: absolute;
  right: 8px;
  border: none;
  background: transparent;
  color: #94a3b8;
  cursor: pointer;
  font-size: 11px;
}

/* ============================================================
   3. SHOWCASE GRID & CARDS
   ============================================================ */
.loading-state,
.empty-state {
  text-align: center;
  padding: 64px 20px;
  background: #ffffff;
  border-radius: 20px;
  border: 1px solid #e2e8f0;
}
.loading-spinner {
  width: 32px;
  height: 32px;
  margin: 0 auto 16px;
  border: 3px solid #e2e8f0;
  border-top-color: #6366f1;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
.empty-icon {
  font-size: 40px;
  margin-bottom: 12px;
}
.empty-state h3 {
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
  margin: 0 0 6px;
}
.empty-state p {
  color: #64748b;
  font-size: 14px;
  margin: 0 0 20px;
}
.empty-cta {
  padding: 10px 22px;
  border-radius: 10px;
  border: none;
  background: #0f172a;
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.showcase-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(520px, 1fr));
  gap: 24px;
}

.showcase-card {
  background: #ffffff;
  border-radius: 20px;
  border: 1px solid #e2e8f0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
}
.showcase-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 16px 36px -6px rgba(15, 23, 42, 0.08), 0 4px 12px rgba(15, 23, 42, 0.03);
  border-color: #cbd5e1;
}

.card-banner {
  padding: 20px 24px;
  border-bottom: 1px solid #e2e8f0;
  position: relative;
  overflow: hidden;
}
.card-banner.has-hero-thumb {
  min-height: 156px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.banner-hero-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  z-index: 0;
  transition: transform 0.35s ease;
}
.showcase-card:hover .banner-hero-bg {
  transform: scale(1.03);
}
.banner-hero-scrim {
  position: absolute;
  inset: 0;
  z-index: 1;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.52) 0%, rgba(15, 23, 42, 0.18) 52%, rgba(15, 23, 42, 0.58) 100%);
}
.banner-top {
  position: relative;
  z-index: 2;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 14px;
}
.capability-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  align-items: center;
}
.badge-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}
.type-pill {
  padding: 4px 10px;
  border-radius: 9999px;
  font-size: 11px;
  font-weight: 800;
  white-space: nowrap;
  flex-shrink: 0;
}
.type-pill.commerce {
  background: #dcfce7;
  color: #15803d;
}
.type-pill.cms_site {
  background: #ffedd5;
  color: #c2410c;
}
.type-pill.hybrid {
  background: #ede9fe;
  color: #6d28d9;
}
.featured-pill {
  background: #fef3c7;
  color: #92400e;
  padding: 4px 9px;
  border-radius: 9999px;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
  flex-shrink: 0;
}
.my-site-pill {
  background: #4f46e5;
  color: #ffffff;
  padding: 4px 10px;
  border-radius: 9999px;
  font-size: 11px;
  font-weight: 800;
  white-space: nowrap;
  flex-shrink: 0;
}
.deploy-pill {
  font-size: 11px;
  font-weight: 600;
  color: #64748b;
  background: rgba(255, 255, 255, 0.9);
  padding: 4px 10px;
  border-radius: 9999px;
  border: 1px solid rgba(226, 232, 240, 0.6);
  white-space: nowrap;
  flex-shrink: 0;
}
.card-banner.is-dark-banner .deploy-pill {
  background: rgba(15, 23, 42, 0.78);
  color: #f1f5f9;
  border-color: rgba(255, 255, 255, 0.24);
}
.logo-preview {
  position: relative;
  z-index: 2;
  height: 44px;
  display: inline-flex;
  align-items: center;
  align-self: flex-start;
}
.logo-preview :deep(svg) {
  height: 42px;
  width: auto;
}

.card-body {
  padding: 22px 24px;
  flex: 1;
}
.title-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.title-row h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 800;
  color: #0f172a;
  letter-spacing: -0.01em;
}
.slug-badge {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 11px;
  background: #f1f5f9;
  color: #4f46e5;
  padding: 3px 8px;
  border-radius: 6px;
  font-weight: 700;
}
.slogan {
  color: #475569;
  font-size: 14px;
  line-height: 1.55;
  margin: 0 0 14px;
}
.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 16px;
}
.tag-chip {
  font-size: 11px;
  padding: 3px 9px;
  border-radius: 9999px;
  background: #f8fafc;
  color: #64748b;
  border: 1px solid #e2e8f0;
}

.recruit-summary {
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 12px 14px;
  cursor: pointer;
  transition: all 0.15s ease;
}
.recruit-summary:hover {
  border-color: #c7d2fe;
  background: #f5f7ff;
}
.recruit-summary-head {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  margin-bottom: 8px;
}
.recruit-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #10b981;
}
.recruit-more {
  margin-left: auto;
  color: #4f46e5;
  font-weight: 700;
}
.recruit-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.role-chip {
  font-size: 11px;
  font-weight: 700;
  padding: 3px 9px;
  border-radius: 6px;
  background: #eef2ff;
  color: #4338ca;
}

.card-footer {
  padding: 14px 24px;
  border-top: 1px solid #f1f5f9;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  background: #fafafa;
}
.metrics {
  display: flex;
  align-items: center;
  gap: 8px;
}
.like-btn,
.comment-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 11px;
  min-height: 36px;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  white-space: nowrap;
  flex-shrink: 0;
  cursor: pointer;
  transition: all 0.12s ease;
}
.like-btn:hover,
.comment-btn:hover {
  background: #f8fafc;
  color: #0f172a;
}
.like-icon {
  color: #ef4444;
}
.view-stat {
  font-size: 11px;
  color: #94a3b8;
  margin-left: 2px;
  white-space: nowrap;
  flex-shrink: 0;
}

.card-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}
.btn-outline {
  padding: 8px 14px;
  border-radius: 10px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #334155;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
  cursor: pointer;
  transition: all 0.12s ease;
}
.btn-outline:hover {
  background: #f8fafc;
  border-color: #94a3b8;
}
.btn-solid {
  padding: 8px 16px;
  border-radius: 10px;
  border: none;
  background: #0f172a;
  color: #ffffff;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
  cursor: pointer;
  transition: all 0.12s ease;
}
.btn-solid:hover {
  background: #1e293b;
}

/* ============================================================
   4. COMMENT MODAL
   ============================================================ */
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.55);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
}
.modal-panel {
  background: #ffffff;
  width: 520px;
  max-width: 92vw;
  border-radius: 20px;
  padding: 24px;
  box-shadow: 0 24px 48px -12px rgba(15, 23, 42, 0.25);
}
.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
}
.modal-header h3 {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
}
.modal-sub {
  margin: 4px 0 0;
  font-size: 12px;
  color: #64748b;
}
.close-btn {
  border: none;
  background: #f1f5f9;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  cursor: pointer;
  color: #64748b;
}
.comment-list {
  max-height: 280px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 16px;
}
.comment-item {
  background: #f8fafc;
  padding: 12px;
  border-radius: 12px;
}
.comment-meta {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 4px;
}
.role-badge {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 9999px;
  background: #e0e7ff;
  color: #3730a3;
  font-weight: 600;
}
.comment-form {
  display: flex;
  gap: 8px;
}
.comment-form input {
  flex: 1;
  padding: 10px 14px;
  border-radius: 10px;
  border: 1px solid #cbd5e1;
  font-size: 13px;
  outline: none;
}
.comment-form input:focus {
  border-color: #6366f1;
}
.comment-form button {
  padding: 10px 18px;
  border-radius: 10px;
  border: none;
  background: #4f46e5;
  color: #ffffff;
  font-weight: 700;
  font-size: 13px;
  cursor: pointer;
}

/* ============================================================
   5. RESPONSIVE BREAKPOINTS
   ============================================================ */
@media (max-width: 768px) {
  .feed-page {
    padding: 0 4px 48px;
    gap: 20px;
  }
  .hero-section {
    padding: 24px 14px 24px;
    border-radius: 20px;
  }
  .hero-badge {
    max-width: 100%;
    padding: 6px 12px;
  }
  .badge-divider,
  .badge-sub {
    display: none;
  }
  .hero-heading {
    font-size: 24px;
  }
  .hero-desc {
    font-size: 13.5px;
    margin-bottom: 22px;
  }
  .type-chip-btn {
    min-height: 38px;
    padding: 6px 12px;
  }
  .showcase-grid {
    grid-template-columns: 1fr;
  }
  .prompt-bottom-bar {
    flex-direction: column;
    align-items: stretch;
  }
  .prompt-cta-group {
    width: 100%;
    flex-direction: column;
  }
  .fasttrack-cta-btn,
  .create-cta-btn {
    width: 100%;
    min-height: 44px;
    justify-content: center;
  }
  .filter-tabs {
    width: 100%;
    padding-right: 24px;
    -webkit-mask-image: linear-gradient(to right, #000 86%, transparent 100%);
    mask-image: linear-gradient(to right, #000 86%, transparent 100%);
  }
  .tab-btn {
    min-height: 40px;
  }
  .filter-controls-group {
    width: 100%;
    justify-content: space-between;
  }
  .sort-btn {
    min-height: 34px;
    padding: 6px 12px;
  }
  .search-box {
    width: 100%;
  }
  .search-input {
    width: 100%;
    min-height: 40px;
  }
  .search-input:focus {
    width: 100%;
  }
  .card-banner {
    padding: 16px 18px;
  }
  .card-body {
    padding: 18px;
  }
  .card-footer {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
    padding: 14px 18px;
  }
  .metrics {
    width: 100%;
    justify-content: flex-start;
  }
  .like-btn,
  .comment-btn {
    min-height: 40px;
  }
  .card-actions {
    width: 100%;
  }
  .card-actions .btn-outline,
  .card-actions .btn-solid {
    flex: 1;
    min-height: 44px;
    display: inline-flex;
    align-items: center;
    justify-content: center;
  }
}
</style>
