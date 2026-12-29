<template>
  <header class="studio-topbar">
    <div class="topbar-primary-row">
      <div class="topbar-left">
        <button
          type="button"
          class="back-btn"
          title="쇼케이스로 나가기"
          aria-label="쇼케이스로 나가기"
          :disabled="busy"
          @click="emit('go-feed')"
        >
          <span class="back-arrow">←</span>
          <span class="back-label-desktop">쇼케이스</span>
        </button>
        <button
          type="button"
          class="back-btn topbar-ws-btn"
          title="내 워크스페이스"
          aria-label="내 워크스페이스"
          data-testid="topbar-go-workspace-btn"
          :disabled="busy"
          @click="emit('go-workspace')"
        >
          <span class="back-label-desktop">내 워크스페이스</span>
          <span class="mode-label-mobile">보관함</span>
        </button>
        <div class="divider"></div>
        <div class="project-selector">
          <span class="selector-label">작업 프로젝트</span>
          <select :value="selectedIdeaId" :disabled="busy" aria-label="작업 프로젝트 선택" @change="onSelectChange">
            <option value="">+ 새 브랜드 아이디어 만들기</option>
            <option
              v-if="selectedIdeaId && !ideas.some((i) => i.id === selectedIdeaId)"
              :value="selectedIdeaId"
            >
              {{ siteRuntime?.siteName || activeSiteSlug || selectedIdeaId }} · {{ formatSiteTypeLabel(siteRuntime?.siteType) }}
            </option>
            <option v-for="item in ideas" :key="item.id" :value="item.id">
              {{ item.selectedBrandName || item.title }} · {{ formatSiteTypeLabel(item.siteType) }}
            </option>
          </select>
        </div>
      </div>

      <div class="studio-mode-switch" data-testid="studio-mode-toggle" role="group" aria-label="스튜디오 작업 모드 전환">
        <button
          type="button"
          class="mode-switch-btn"
          data-testid="mode-easy-btn"
          :class="{ active: easyMode }"
          @click="emit('set-mode', true)"
        >
          <span class="mode-label-desktop">이지 모드</span>
          <span class="mode-label-mobile">이지</span>
        </button>
        <button
          type="button"
          class="mode-switch-btn"
          data-testid="mode-pro-btn"
          :class="{ active: !easyMode }"
          @click="emit('set-mode', false)"
        >
          <span class="mode-label-desktop">전문가 모드</span>
          <span class="mode-label-mobile">전문가</span>
        </button>
      </div>
    </div>

    <div v-if="selectedIdeaId && (activeSiteSlug || siteRuntime)" class="topbar-right topbar-status-group">
      <span v-if="activeSiteSlug" class="slug-pill">
        {{ siteRuntime ? '내 사이트 주소:' : '예정 주소:' }} /s/{{ activeSiteSlug }}
      </span>
      <span
        v-if="siteRuntime && !siteRuntime.isPublished"
        class="publish-status-pill draft"
        data-testid="studio-status-draft-badge"
      >
        비공개 초안
      </span>
      <span
        v-else-if="siteRuntime && siteRuntime.isPublished"
        class="publish-status-pill published"
        data-testid="studio-status-published-badge"
      >
        배포 완료 (v{{ siteRuntime.publishedVersion || siteRuntime.activeVersion }})
      </span>
      <span
        v-if="siteRuntime && siteRuntime.isPublished && siteRuntime.hasUnpublishedChanges"
        class="publish-status-pill unpublished-diff"
        data-testid="studio-status-unpublished-diff-badge"
      >
        미배포 수정본 있음 (작업 v{{ siteRuntime.activeVersion }})
      </span>
      <button
        v-if="siteRuntime && activeSiteSlug && activeStep !== 4"
        type="button"
        class="live-btn"
        data-testid="studio-open-site-btn"
        :disabled="busy"
        @click="emit('open-live-site', activeSiteSlug)"
      >
        {{ siteRuntime.isPublished ? '라이브 사이트 열기 ↗' : '새 탭 미리보기 ↗' }}
      </button>
    </div>
  </header>
</template>

<script setup lang="ts">
import type { KkumzEntity } from '@/types/kkumz';
import { formatSiteTypeLabel } from './studioFormatters';

defineProps<{
  busy: boolean;
  selectedIdeaId: string;
  ideas: KkumzEntity[];
  easyMode: boolean;
  activeStep?: number;
  activeSiteSlug: string;
  siteRuntime: KkumzEntity | null;
}>();

const emit = defineEmits<{
  (e: 'go-feed'): void;
  (e: 'go-workspace'): void;
  (e: 'select-idea', ideaId: string): void;
  (e: 'set-mode', isEasy: boolean): void;
  (e: 'open-live-site', siteSlug: string): void;
}>();

function onSelectChange(event: Event) {
  const target = event.target as HTMLSelectElement;
  emit('select-idea', target.value);
}
</script>

<style scoped src="./studio-view.css"></style>
