<template>
  <div
    class="canvas-panel"
    :class="{ 'is-busy-locked': busy }"
    :inert="busy || undefined"
  >
    <div class="panel-header">
      <div>
        <span class="step-kicker">STEP 02 · 이름 &amp; 로고 고르기</span>
        <h2>브랜드 이름과 로고를 순서대로 골라보세요</h2>
        <p>1단계에서 이름을 고르고, 2단계에서 로고·컬러를 선택한 뒤 다음으로 이동합니다.</p>
      </div>
    </div>

    <div class="step-subtabs-bar" role="tablist" aria-label="2단계 브랜드 선택" data-testid="step2-subtabs">
      <button
        type="button"
        role="tab"
        class="step-subtab-btn"
        data-testid="step2-tab-names"
        :aria-selected="step2Tab === 'NAMES'"
        :class="{ active: step2Tab === 'NAMES' }"
        @click="step2Tab = 'NAMES'"
      >
        <span class="subtab-num">1</span>
        <span>브랜드 이름 선택</span>
        <em class="subtab-badge">{{ generatingNames ? '생성 중' : `${nameSuggestions.length}종` }}</em>
      </button>
      <button
        type="button"
        role="tab"
        class="step-subtab-btn"
        data-testid="step2-tab-logos"
        :aria-selected="step2Tab === 'LOGOS'"
        :class="{ active: step2Tab === 'LOGOS' }"
        @click="step2Tab = 'LOGOS'"
      >
        <span class="subtab-num">2</span>
        <span>로고 &amp; 컬러 선택</span>
        <em class="subtab-badge">{{ generatingLogos ? '생성 중' : `${logoSuggestions.length}종` }}</em>
      </button>
    </div>

    <div
      class="brand-kit-preview"
      :class="{ 'is-dark-surface': isPreviewSurfaceDark }"
      :style="{
        background: previewSurfaceHex,
        borderColor: isPreviewSurfaceDark
          ? 'rgba(148, 163, 184, 0.35)'
          : (customBrandForm.colorPalette.primary || selectedLogoObj?.colorPalette?.primary || '#cbd5e1'),
      }"
    >
      <div class="kit-main-row">
        <div class="kit-left">
          <div class="kit-tag-row">
            <span class="kit-tag">내가 고른 브랜드 이름 &amp; 고화질 브랜드 로고 미리보기</span>
            <button
              type="button"
              class="kit-edit-toggle-btn"
              data-testid="toggle-brand-direct-editor-btn"
              @click="showBrandDirectEditor = !showBrandDirectEditor"
            >
              {{ showBrandDirectEditor ? '직접 편집 패널 접기 ▲' : '이름 · 내 사이트 인터넷 주소 · 컬러 · 로고 직접 수정 ▼' }}
            </button>
          </div>
          <div class="kit-brand-row">
            <div
              v-if="previewLogoSvg"
              class="kit-logo"
              :style="previewLogoBackdropStyle"
              v-html="sanitizeSvg(previewLogoSvg)"
            ></div>
            <div class="kit-info">
              <strong v-if="previewBrandName">{{ previewBrandName }}</strong>
              <strong v-else class="kit-pending-name">
                {{ generatingNames ? 'AI가 브랜드 이름을 짓고 있습니다...' : '아래에서 브랜드 이름을 선택하거나 직접 입력해 주세요' }}
              </strong>
              <span v-if="previewBrandName">
                {{ customBrandForm.pronunciation || selectedNameObj?.pronunciation || 'Brand Identity' }}
                · 내 사이트 인터넷 주소:
                <code>/s/{{ customBrandForm.siteSlug || selectedNameObj?.siteSlug || activeSiteSlug || 'pending' }}</code>
              </span>
              <span v-else>
                AI 에이전트가 레퍼런스·디자인 무드를 반영한 새로운 브랜드 이름과 사이트 주소를 준비합니다.
              </span>
              <p v-if="customBrandForm.brandStory || selectedNameObj?.brandStory" class="kit-story-line">
                {{ sanitizeBrandStoryText(customBrandForm.brandStory || selectedNameObj?.brandStory) }}
              </p>
            </div>
          </div>
        </div>
        <div class="kit-right">
          <div class="kit-swatches">
            <label class="kit-swatch editable-swatch" title="메인 컬러 변경">
              <input type="color" v-model="customBrandForm.colorPalette.primary" @input="emit('custom-palette-change')" />
              <i :style="{ background: customBrandForm.colorPalette.primary }"></i>
              <small>메인색: {{ customBrandForm.colorPalette.primary }}</small>
            </label>
            <label class="kit-swatch editable-swatch" title="보조 컬러 변경">
              <input type="color" v-model="customBrandForm.colorPalette.secondary" @input="emit('custom-palette-change')" />
              <i :style="{ background: customBrandForm.colorPalette.secondary }"></i>
              <small>보조색: {{ customBrandForm.colorPalette.secondary }}</small>
            </label>
            <label class="kit-swatch editable-swatch" title="포인트 컬러 변경">
              <input type="color" v-model="customBrandForm.colorPalette.accent" @input="emit('custom-palette-change')" />
              <i :style="{ background: customBrandForm.colorPalette.accent }"></i>
              <small>강조색: {{ customBrandForm.colorPalette.accent }}</small>
            </label>
            <label class="kit-swatch editable-swatch" title="배경 컬러 변경">
              <input type="color" v-model="customBrandForm.colorPalette.surface" @input="emit('custom-palette-change')" />
              <i :style="{ background: customBrandForm.colorPalette.surface }"></i>
              <small>배경색: {{ customBrandForm.colorPalette.surface }}</small>
            </label>
          </div>
          <button
            v-if="previewBrandName && step2Tab === 'NAMES'"
            type="button"
            class="kit-sample-btn kit-action-btn"
            data-testid="step2-preview-next-logos-btn"
            :style="previewCtaStyle"
            :disabled="busy"
            @click="step2Tab = 'LOGOS'"
          >
            다음: 로고 &amp; 컬러 선택 →
          </button>
          <button
            v-else-if="previewBrandName"
            type="button"
            class="kit-sample-btn kit-action-btn"
            data-testid="step2-preview-confirm-btn"
            :style="previewCtaStyle"
            :disabled="busy"
            @click="emit('confirm-brand')"
          >
            {{ easyMode ? '이 브랜드로 사이트 만들기 →' : '브랜드 확정 · 3단계 이동 →' }}
          </button>
        </div>
      </div>

      <div v-if="showBrandDirectEditor" class="brand-direct-editor">
        <div class="direct-editor-grid">
          <div class="mini-field">
            <label>브랜드 이름 직접 입력</label>
            <input
              v-model="customBrandForm.brandName"
              type="text"
              placeholder="예: 냇가식당, 청류민박, 공주여울스테이"
              @input="emit('custom-brand-name-input')"
            />
          </div>
          <div class="mini-field">
            <label>내 사이트 인터넷 주소</label>
            <div class="slug-input-group">
              <span class="slug-prefix">/s/</span>
              <input
                v-model="customBrandForm.siteSlug"
                type="text"
                placeholder="예: naet-ga-sik-dang"
                @input="emit('custom-slug-input')"
              />
            </div>
          </div>
          <div class="mini-field">
            <label>발음 표기 / 영문 부제목</label>
            <input
              v-model="customBrandForm.pronunciation"
              type="text"
              placeholder="예: 냇가식당 / naet-ga-sik-dang"
            />
          </div>
          <div class="mini-field">
            <label>버튼·카드 모서리 모양</label>
            <select v-model="customBrandForm.colorPalette.radius">
              <option value="6px">깔끔한 직각형 · 6px</option>
              <option value="12px">기본 라운드형 · 12px</option>
              <option value="16px">부드러운 라운드형 · 16px</option>
              <option value="24px">둥근 캡슐형 · 24px</option>
            </select>
          </div>
        </div>

        <div class="mini-field" style="margin-top: 8px">
          <label>브랜드 한 줄 소개 &amp; 슬로건</label>
          <input
            v-model="customBrandForm.brandStory"
            type="text"
            placeholder="브랜드의 철학과 공간의 매력을 한두 문장으로 입력해 주세요."
          />
        </div>

        <div class="svg-code-toggle-row">
          <button
            type="button"
            class="tiny-add-btn"
            @click="showSvgCodeEditor = !showSvgCodeEditor"
          >
            {{ showSvgCodeEditor ? '고화질 로고 코드 편집기 닫기 ▲' : '</> 고화질 브랜드 로고 코드 직접 편집 열기 ▼' }}
          </button>
          <span class="helper-caption">
            상단 색상 칩을 클릭해 색상을 바꾸거나, 직접 로고 코드를 수정할 수 있습니다.
          </span>
        </div>

        <div v-if="showSvgCodeEditor" class="svg-code-editor-box">
          <textarea
            v-model="customBrandForm.svgCode"
            rows="4"
            class="code-editor-mini"
            spellcheck="false"
            placeholder="<svg viewBox='0 0 320 90' xmlns='http://www.w3.org/2000/svg'>...</svg>"
          ></textarea>
        </div>
      </div>
    </div>

    <!-- 2-1: 브랜드 이름 선택 -->
    <div v-if="step2Tab === 'NAMES'" class="step-subtab-pane" data-testid="step2-pane-names">
      <div class="step-inline-toolbar">
        <div>
          <h3 class="sub-heading" style="margin: 0">
            마음에 드는 브랜드 이름을 골라보세요 · {{ generatingNames ? '8가지 생성 중...' : `${nameSuggestions.length}가지` }}
          </h3>
          <span class="helper-caption">이름을 선택하면 상단 미리보기와 모든 로고에 즉시 반영됩니다.</span>
        </div>
        <div class="step-inline-toolbar-actions">
          <select
            :value="namingTonePreference"
            class="tone-select"
            title="네이밍 톤앤매너 선택"
            @change="(e: Event) => emit('update:namingTonePreference', (e.target as HTMLInputElement).value)"
          >
            <option value="ALL">전체 조화형 톤</option>
            <option value="PURE_KOREAN">순우리말 · 자연 감성</option>
            <option value="HANJA_CLASSIC">단아한 한자 · 전통미</option>
            <option value="MODERN_EDITORIAL">모던 에디토리얼</option>
            <option value="GLOBAL_ENGLISH">글로벌 영문</option>
          </select>
          <input
            :value="keywordHint"
            type="text"
            class="hint-input"
            placeholder="네이밍 키워드 힌트"
            @input="(e: Event) => emit('update:keywordHint', (e.target as HTMLInputElement).value)"
          />
          <button type="button" class="secondary-btn" :disabled="busy" @click="emit('regenerate-names')">
            {{ busy ? '생성 중...' : '다른 이름 8가지 추천' }}
          </button>
        </div>
      </div>
      <div v-if="generatingNames" class="name-grid skeleton-grid" aria-busy="true">
        <div v-for="n in 8" :key="'name-skel-' + n" class="name-card skeleton-card">
          <div class="skel-row">
            <span class="skel-bar skel-pill"></span>
            <span class="skel-bar skel-pill-sm"></span>
          </div>
          <div class="skel-bar skel-title"></div>
          <div class="skel-bar skel-sub"></div>
          <div class="skel-bar skel-line"></div>
          <div class="skel-bar skel-line short"></div>
        </div>
      </div>
      <div v-else-if="nameSuggestions.length === 0" class="empty-step-box">
        <strong>아직 생성된 AI 브랜드 이름 후보가 없습니다.</strong>
        <p>아래 버튼을 눌러 AI가 추천하는 브랜드 이름 8가지를 받아보세요.</p>
        <button type="button" class="primary-btn" :disabled="busy" @click="emit('regenerate-names')">
          {{ busy ? 'AI 이름 생성 중...' : 'AI 브랜드 이름 8가지 추천받기' }}
        </button>
      </div>
      <div v-else class="name-grid">
        <div
          v-for="name in nameSuggestions"
          :key="name.id"
          class="name-card"
          :class="{ selected: selectedNameId === name.id }"
          @click="emit('select-name', name)"
        >
          <div class="name-top">
            <span class="score-pill">추천도 {{ name.score }}점</span>
            <span v-if="name.slugAvailable !== false" class="slug-ok">인터넷 주소 사용 가능</span>
            <span v-else class="px-2 py-0.5 rounded-full text-[11px] font-bold bg-rose-50 text-rose-700 border border-rose-200">
              이미 사용 중인 주소
            </span>
          </div>
          <h4>{{ name.brandName }}</h4>
          <div class="pronun">{{ name.pronunciation }} · /s/{{ name.siteSlug }}</div>
          <p>{{ sanitizeBrandStoryText(name.brandStory) }}</p>
        </div>
      </div>

      <div class="step-footer-bar">
        <div class="step-footer-left">
          <button type="button" class="secondary-btn" @click="showBrandDirectEditor = !showBrandDirectEditor">
            {{ showBrandDirectEditor ? '직접 수정 접기 ▲' : '이름 · 주소 직접 입력' }}
          </button>
        </div>
        <div class="step-footer-right">
          <button type="button" class="primary-btn" data-testid="step2-next-logos-btn" @click="step2Tab = 'LOGOS'">
            다음: 로고 &amp; 컬러 선택하기 →
          </button>
        </div>
      </div>
    </div>

    <!-- 2-2: 로고 & 컬러 선택 -->
    <div v-else class="step-subtab-pane" data-testid="step2-pane-logos">
      <div class="step-inline-toolbar">
        <div>
          <h3 class="sub-heading" style="margin: 0">
            어울리는 브랜드 로고 &amp; 색상 테마를 골라보세요 · {{
              generatingLogos || (generatingNames && logoSuggestions.length === 0)
                ? '6가지 생성 중...'
                : `${logoSuggestions.length}가지`
            }}
          </h3>
          <span class="helper-caption">선택한 브랜드 이름이 모든 로고에 자동 적용됩니다.</span>
        </div>
        <div class="step-inline-toolbar-actions">
          <input
            ref="logoInputRef"
            type="file"
            accept="image/*,.svg"
            class="hidden-file-input"
            @change="onLogoFileChange"
          />
          <button type="button" class="secondary-btn" :disabled="busy || assetUploading" @click="triggerLogoUpload">
            {{ assetUploading ? '업로드 중...' : '+ 내 로고 올리기' }}
          </button>
          <button type="button" class="secondary-btn" :disabled="busy" @click="emit('regenerate-logos')">
            {{ busy ? '생성 중...' : '다른 로고 6가지 추천' }}
          </button>
        </div>
      </div>

      <div
        v-if="generatingLogos || (generatingNames && logoSuggestions.length === 0)"
        class="logo-grid skeleton-grid"
        aria-busy="true"
      >
        <div v-for="n in 6" :key="'logo-skel-' + n" class="logo-card skeleton-card">
          <div class="svg-stage skel-stage">
            <span class="skel-stage-label">고화질 브랜드 로고 그리는 중...</span>
          </div>
          <div class="logo-meta">
            <div class="skel-bar skel-title"></div>
            <div class="skel-row">
              <span class="skel-bar skel-swatch"></span>
              <span class="skel-bar skel-swatch"></span>
              <span class="skel-bar skel-swatch"></span>
            </div>
          </div>
        </div>
      </div>
      <div v-else-if="logoSuggestions.length === 0" class="empty-step-box">
        <strong>아직 생성된 고화질 브랜드 로고 후보가 없습니다.</strong>
        <p>아래 버튼을 눌러 브랜드 색상 테마와 고화질 브랜드 로고 6가지를 만들어 보세요.</p>
        <button type="button" class="primary-btn" :disabled="busy" @click="emit('regenerate-logos')">
          {{ busy ? '고화질 로고 생성 중...' : '고화질 브랜드 로고 6가지 만들기' }}
        </button>
      </div>
      <div v-else class="logo-grid">
        <div
          v-for="logo in logoSuggestions"
          :key="logo.id"
          class="logo-card"
          :class="{ selected: selectedLogoId === logo.id }"
          @click="emit('select-logo', logo)"
        >
          <div
            class="svg-stage"
            :style="resolveLogoBackdropStyle(renderLogoWithBrand(logo.svgCode, undefined, previewBrandName), logo.colorPalette?.surface)"
          >
            <div class="svg-inner" v-html="sanitizeSvg(renderLogoWithBrand(logo.svgCode, undefined, previewBrandName))"></div>
          </div>
          <div class="logo-meta">
            <div class="logo-meta-top">
              <strong>{{ logo.styleName }}</strong>
              <span v-if="selectedLogoId === logo.id" class="selected-pill">선택됨</span>
            </div>
            <div class="swatches" v-if="logo.colorPalette">
              <span
                v-for="sw in getColorSwatches(logo.colorPalette)"
                :key="sw.key"
                class="swatch-item"
              >
                <i :style="{ background: sw.hex }"></i>
                {{ sw.hex }}
              </span>
            </div>
          </div>
        </div>
      </div>

      <div class="step-footer-bar">
        <div class="step-footer-left">
          <button type="button" class="secondary-btn" @click="step2Tab = 'NAMES'">← 이름 다시 고르기</button>
        </div>
        <div class="step-footer-right">
          <button
            type="button"
            class="primary-btn"
            data-testid="step2-confirm-brand-btn"
            :disabled="busy"
            @click="emit('confirm-brand')"
          >
            {{ easyMode ? '이 이름과 로고로 내 사이트 화면 만들기 →' : '브랜드 확정 및 3단계 이동 →' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { KkumzEntity } from '@/types/kkumz';
import { computed, ref } from 'vue';
import { sanitizeSvg } from '@/utils/sanitizeHtml';
import {
  isDarkColor,
  parseHexColor,
  resolveAccessibleButtonStyle,
  resolveLogoBackdropStyle,
} from '@/utils/colorContrast';
import { sanitizeBrandStoryText, renderLogoWithBrand } from './studioFormatters';

const props = defineProps<{
  busy: boolean;
  assetUploading: boolean;
  easyMode: boolean;
  namingTonePreference: string;
  keywordHint: string;
  customBrandForm: {
    brandName: string;
    siteSlug: string;
    pronunciation: string;
    brandStory: string;
    svgCode: string;
    colorPalette: Record<string, string>;
  };
  selectedNameObj: KkumzEntity | null;
  selectedLogoObj: KkumzEntity | null;
  previewLogoSvg: string;
  previewBrandName: string;
  activeSiteSlug: string;
  generatingNames: boolean;
  generatingLogos: boolean;
  nameSuggestions: KkumzEntity[];
  logoSuggestions: KkumzEntity[];
  selectedNameId: string;
  selectedLogoId: string;
}>();

const emit = defineEmits<{
  (e: 'update:namingTonePreference', val: string): void;
  (e: 'update:keywordHint', val: string): void;
  (e: 'regenerate-names'): void;
  (e: 'regenerate-logos'): void;
  (e: 'upload-logo', file: File): void;
  (e: 'confirm-brand'): void;
  (e: 'select-name', name: KkumzEntity): void;
  (e: 'select-logo', logo: KkumzEntity): void;
  (e: 'custom-palette-change'): void;
  (e: 'custom-brand-name-input'): void;
  (e: 'custom-slug-input'): void;
}>();

const step2Tab = ref<'NAMES' | 'LOGOS'>('NAMES');
const showBrandDirectEditor = ref(false);
const showSvgCodeEditor = ref(false);
const logoInputRef = ref<HTMLInputElement | null>(null);

const previewSurfaceHex = computed(
  () => props.customBrandForm.colorPalette.surface || props.selectedLogoObj?.colorPalette?.surface || '#f8fafc',
);
const isPreviewSurfaceDark = computed(() => isDarkColor(previewSurfaceHex.value));
const previewLogoBackdropStyle = computed(() =>
  resolveLogoBackdropStyle(props.previewLogoSvg, previewSurfaceHex.value),
);
const previewCtaStyle = computed(() =>
  resolveAccessibleButtonStyle(
    props.customBrandForm.colorPalette.primary || props.selectedLogoObj?.colorPalette?.primary,
    props.customBrandForm.colorPalette.accent || props.selectedLogoObj?.colorPalette?.accent,
    previewSurfaceHex.value,
    props.customBrandForm.colorPalette.radius || '12px',
  ),
);

function getColorSwatches(palette: Record<string, unknown> | undefined): Array<{ key: string; hex: string }> {
  if (!palette) return [];
  return Object.entries(palette)
    .filter(([key, val]) => key !== 'radius' && Boolean(parseHexColor(val)))
    .map(([key, val]) => ({ key, hex: String(val).trim() }));
}

function triggerLogoUpload() {
  logoInputRef.value?.click();
}

function onLogoFileChange(e: Event) {
  const input = e.target as HTMLInputElement;
  const file = input.files?.[0];
  input.value = '';
  if (file) {
    emit('upload-logo', file);
  }
}
</script>

<style scoped src="./studio-view.css"></style>
