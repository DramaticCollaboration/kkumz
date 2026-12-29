<template>
  <aside class="studio-sidebar" :class="{ compact }">
    <div class="sidebar-top-stack">
      <div class="sidebar-collapse-row">
        <span v-if="!compact" class="sidebar-mode-pill" :class="{ pro: !easyMode }">
          {{ easyMode ? '3단계 이지 모드' : '6단계 전문가 모드' }}
        </span>
        <button
          type="button"
          class="sidebar-compact-btn"
          :title="compact ? '단계 메뉴 펼치기' : '단계 메뉴 접기 (프리뷰 넓게 보기)'"
          @click="emit('toggle-compact')"
        >
          {{ compact ? '»' : '« 접기' }}
        </button>
      </div>

      <div class="sidebar-brand" v-if="currentIdea && !compact">
        <div
          v-if="previewLogoSvg"
          class="mini-logo"
          :style="resolveLogoBackdropStyle(previewLogoSvg, brandSurfaceColor)"
          v-html="sanitizeSvg(previewLogoSvg)"
        ></div>
        <div class="mini-meta">
          <strong>{{ previewBrandName }}</strong>
          <span>{{ formatSiteTypeLabel(siteType || currentIdea.siteType) }}</span>
        </div>
      </div>

      <nav class="vertical-stepper">
        <button
          v-for="step in displayedSteps"
          :key="step.no"
          type="button"
          class="step-nav-btn"
          :data-testid="`step-nav-btn-${step.no}`"
          :title="`${step.title} — ${step.desc}`"
          :disabled="busy"
          :class="{
            active: isStepNavActive(step.no),
            done: (currentIdea?.currentStep || 1) > step.no,
            'is-disabled': busy,
          }"
          @click="emit('go-step', step.no)"
        >
          <span class="step-index">{{ step.displayNo }}</span>
          <div v-if="!compact" class="step-labels">
            <div class="step-title-row">
              <strong class="step-title-desktop">{{ step.title }}</strong>
              <strong class="step-title-mobile">{{ step.shortTitle }}</strong>
              <span v-if="step.optional" class="opt-badge">선택</span>
            </div>
            <small>{{ step.desc }}</small>
          </div>
        </button>
      </nav>
    </div>

    <div v-if="!compact" class="sidebar-footer">
      <button
        type="button"
        class="sidebar-mode-toggle-btn"
        @click="emit('set-mode', !easyMode)"
      >
        {{ easyMode ? '기획서 · 코드 · 고급 배포 보기' : '3단계 이지 모드로 돌아가기' }}
      </button>
      <p class="sidebar-tip">
        모든 변경 내역은 자동 저장되며 언제든 이전 상태로 되돌릴 수 있습니다.
      </p>
    </div>
  </aside>
</template>

<script setup lang="ts">
import type { KkumzEntity } from '@/types/kkumz';
import { sanitizeSvg } from '@/utils/sanitizeHtml';
import { resolveLogoBackdropStyle } from '@/utils/colorContrast';
import { formatSiteTypeLabel, type StudioStepMeta } from './studioFormatters';

const props = defineProps<{
  currentIdea: KkumzEntity | null;
  previewLogoSvg: string;
  previewBrandName: string;
  brandSurfaceColor?: string;
  siteType: string;
  easyMode: boolean;
  displayedSteps: StudioStepMeta[];
  activeStep: number;
  busy: boolean;
  compact?: boolean;
}>();

const emit = defineEmits<{
  (e: 'go-step', stepNo: number): void;
  (e: 'set-mode', isEasy: boolean): void;
  (e: 'toggle-compact'): void;
}>();

function isStepNavActive(stepNo: number): boolean {
  if (!props.easyMode) return props.activeStep === stepNo;
  if (
    stepNo === 4 &&
    (props.activeStep === 3 || props.activeStep === 4 || props.activeStep === 5 || props.activeStep === 6)
  ) {
    return true;
  }
  return props.activeStep === stepNo;
}
</script>

<style scoped src="./studio-view.css"></style>
