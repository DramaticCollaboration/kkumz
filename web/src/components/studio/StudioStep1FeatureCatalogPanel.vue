<template>
  <div
    class="feature-catalog-panel"
    data-testid="feature-catalog-panel"
  >
    <div class="feature-catalog-head">
      <div>
        <div class="feature-head-title-row">
          <span class="step-kicker">원하는 기능 추가 · 조정</span>
          <span class="feature-stat-pill active">선택 {{ enabledFeatures.length }}개</span>
          <span
            v-if="customFeatureRequests.length > 0"
            class="feature-stat-pill custom"
          >
            직접 요청 {{ customFeatureRequests.length }}개
          </span>
        </div>
        <h3>내 사이트에 넣고 싶은 기능 자유롭게 추가하기</h3>
        <p>
          원하는 기능을 말로 바로 적어 넣거나, 아래 기본 구성을 눌러 간편하게 켜고 끌 수 있어요.
        </p>
      </div>
      <div class="feature-head-actions">
        <button
          v-if="recommendedFeatureCodes.length > 0"
          type="button"
          class="secondary-btn"
          :disabled="busy"
          @click="emit('select-recommended')"
        >
          AI 추천 구성으로 맞추기
        </button>
        <button
          v-if="selectedIdeaId"
          type="button"
          class="secondary-btn"
          :disabled="busy"
          @click="emit('save-features')"
        >
          변경 내용 저장
        </button>
      </div>
    </div>

    <div class="feature-prompt-bar">
      <div class="feature-search-input-wrap">
        <span class="search-icon-label">기능 직접 추가</span>
        <input
          :value="featureSearchQuery"
          type="text"
          data-testid="feature-search-input"
          class="feature-search-input"
          placeholder="원하는 기능을 편하게 적어보세요. 예: 요금표, 포트폴리오 갤러리, 견적 문의, 카톡 상담"
          @input="(e: Event) => emit('update:featureSearchQuery', (e.target as HTMLInputElement).value)"
          @keydown.enter.prevent="submitCustomRequest"
        />
        <button
          v-if="featureSearchQuery"
          type="button"
          class="clear-search-btn"
          @click="emit('update:featureSearchQuery', '')"
        >
          지우기
        </button>
      </div>
      <button
        type="button"
        class="feature-add-prompt-btn"
        data-testid="feature-add-prompt-btn"
        :disabled="busy || !featureSearchQuery.trim()"
        @click="submitCustomRequest"
      >
        + 사이트에 담기
      </button>
    </div>

    <div
      v-if="customFeatureRequests.length > 0"
      class="custom-feature-request-strip"
      data-testid="custom-feature-requests"
    >
      <div class="custom-request-head">
        <strong>내가 직접 적은 기능 요청</strong>
        <span>AI가 사이트를 만들 때 화면 구성과 내용에 함께 반영해요</span>
      </div>
      <div class="custom-request-chip-row">
        <span
          v-for="reqText in customFeatureRequests"
          :key="reqText"
          class="custom-request-chip"
        >
          {{ reqText }}
          <button
            type="button"
            class="custom-request-del-btn"
            :aria-label="`${reqText} 삭제`"
            @click="emit('remove-custom-request', reqText)"
          >
            ×
          </button>
        </span>
      </div>
    </div>

    <div class="feature-category-tabs">
      <button
        type="button"
        class="feat-cat-tab"
        :class="{ active: activeFeatureCategoryTab === 'ALL' }"
        @click="emit('update:activeFeatureCategoryTab', 'ALL')"
      >
        전체 · {{ featureCatalog.length }}
      </button>
      <button
        v-if="recommendedFeatureCodes.length > 0"
        type="button"
        class="feat-cat-tab recommended"
        :class="{ active: activeFeatureCategoryTab === 'RECOMMENDED' }"
        @click="emit('update:activeFeatureCategoryTab', 'RECOMMENDED')"
      >
        AI 추천 · {{ recommendedFeatureCodes.length }}
      </button>
      <button
        type="button"
        class="feat-cat-tab selected"
        :class="{ active: activeFeatureCategoryTab === 'SELECTED' }"
        @click="emit('update:activeFeatureCategoryTab', 'SELECTED')"
      >
        선택됨 · {{ enabledFeatures.length }}
      </button>
      <button
        v-for="cat in featureCategories"
        :key="cat.code"
        type="button"
        class="feat-cat-tab"
        :class="{ active: activeFeatureCategoryTab === cat.code }"
        @click="emit('update:activeFeatureCategoryTab', cat.code)"
      >
        {{ cat.label }} · {{ countFeaturesByCategory(cat.code) }}
      </button>
    </div>

    <div v-if="filteredFeatureCatalog.length > 0" class="feature-compact-grid">
      <button
        v-for="feat in filteredFeatureCatalog"
        :key="feat.featureCode"
        type="button"
        class="feature-compact-card"
        :data-feature-code="feat.featureCode"
        :class="{
          selected: isFeatureEnabled(String(feat.featureCode || '')),
          recommended: isFeatureRecommended(String(feat.featureCode || '')),
        }"
        @click="emit('toggle-feature', String(feat.featureCode || ''))"
      >
        <div class="feat-compact-top">
          <div class="feat-compact-title-wrap">
            <strong class="feat-compact-title">{{ feat.title }}</strong>
            <span
              v-if="isFeatureRecommended(String(feat.featureCode || ''))"
              class="feat-ai-rec-badge"
            >
              AI 추천
            </span>
          </div>
          <span
            class="feat-toggle-pill"
            :class="{ on: isFeatureEnabled(String(feat.featureCode || '')) }"
          >
            {{ isFeatureEnabled(String(feat.featureCode || '')) ? '포함됨' : '+ 넣기' }}
          </span>
        </div>

        <p class="feat-compact-sub">{{ feat.subtitle }}</p>

        <p
          v-if="resolveCleanReason(String(feat.featureCode || ''), String(feat.subtitle || ''))"
          class="feat-compact-reason"
        >
          {{ resolveCleanReason(String(feat.featureCode || ''), String(feat.subtitle || '')) }}
        </p>
      </button>
    </div>

    <div v-else class="feature-empty-box">
      <template v-if="featureSearchQuery.trim()">
        <strong>'{{ featureSearchQuery.trim() }}' 기능을 직접 요청으로 담을 수 있어요</strong>
        <p>
          기본 목록에 없는 기능도 괜찮아요. 아래 버튼을 누르면 AI가 내 사이트 구성과 내용에 맞춰 알아서 반영해 드립니다.
        </p>
        <div class="feature-empty-actions">
          <button
            type="button"
            class="feature-add-prompt-btn"
            @click="submitCustomRequest"
          >
            + '{{ featureSearchQuery.trim() }}' 요청에 추가하기
          </button>
          <button
            type="button"
            class="secondary-btn"
            @click="resetFilters"
          >
            기본 구성 전체 보기
          </button>
        </div>
      </template>
      <template v-else>
        <strong>선택된 분류에 표시할 구성이 아직 없어요.</strong>
        <p>전체 탭을 눌러 기본 구성을 살펴보거나, 위 입력창에 원하는 기능을 직접 적어 추가해 보세요.</p>
        <button
          type="button"
          class="secondary-btn"
          @click="resetFilters"
        >
          기본 구성 전체 보기
        </button>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { KkumzEntity } from '@/types/kkumz';

const props = defineProps<{
  featureCatalog: KkumzEntity[];
  featureCategories: Array<{ code: string; label: string; desc?: string }>;
  filteredFeatureCatalog: KkumzEntity[];
  recommendedFeatureCodes: string[];
  enabledFeatures: string[];
  customFeatureRequests: string[];
  aiFeatureReasons: Record<string, string>;
  featureSearchQuery: string;
  activeFeatureCategoryTab: string;
  busy: boolean;
  selectedIdeaId: string;
}>();

const emit = defineEmits<{
  (e: 'update:featureSearchQuery', val: string): void;
  (e: 'update:activeFeatureCategoryTab', val: string): void;
  (e: 'select-recommended'): void;
  (e: 'save-features'): void;
  (e: 'toggle-feature', code: string): void;
  (e: 'add-custom-request', text: string): void;
  (e: 'remove-custom-request', text: string): void;
}>();

const SYSTEM_CODE_PATTERN = /\b(HYBRID|COMMERCE|CMS_SITE|SYNC_SHOP|SYNC_CMS|AI_CORE)\b/i;

function countFeaturesByCategory(catCode: string): number {
  return props.featureCatalog.filter((f: KkumzEntity) => f.categoryCode === catCode).length;
}

function isFeatureEnabled(code: string): boolean {
  return props.enabledFeatures.includes(code);
}

function isFeatureRecommended(code: string): boolean {
  return props.recommendedFeatureCodes.includes(code);
}

function resolveCleanReason(code: string, subtitle: string): string {
  const raw = String(props.aiFeatureReasons[code] || '').trim();
  if (!raw || raw === subtitle.trim()) return '';
  if (SYSTEM_CODE_PATTERN.test(raw)) return '';
  return raw;
}

function submitCustomRequest() {
  const trimmed = props.featureSearchQuery.trim();
  if (!trimmed || props.busy) return;
  emit('add-custom-request', trimmed);
  emit('update:featureSearchQuery', '');
}

function resetFilters() {
  emit('update:featureSearchQuery', '');
  emit('update:activeFeatureCategoryTab', 'ALL');
}
</script>

<style scoped src="./studio-view.css"></style>
