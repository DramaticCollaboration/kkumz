<template>
  <div class="preview-stage">
    <div class="preview-stage-toolbar">
      <div class="preview-toolbar-left">
        <code class="preview-url-chip">/s/{{ siteRuntime.siteSlug }}</code>
        <span v-if="bespokeMode" class="preview-click-tip-inline">
          AI 맞춤 디자인 · HTML 보안 샌드박스 런타임 실행 중 (좌측 대화형 편집·5단계 WebIDE에서 코드 수정 가능)
        </span>
        <span v-else class="preview-click-tip-inline">
          영역을 클릭하면 좌측 편집기가 해당 탭으로 자동 전환됩니다.
        </span>
      </div>

      <div class="preview-toolbar-right">
        <div class="viewport-btns" role="group" aria-label="프리뷰 해상도 전환">
          <button
            type="button"
            :class="{ active: viewportMode === 'DESKTOP' }"
            @click="emit('update:viewport-mode', 'DESKTOP')"
          >
            PC
          </button>
          <button
            type="button"
            :class="{ active: viewportMode === 'TABLET' }"
            @click="emit('update:viewport-mode', 'TABLET')"
          >
            태블릿
          </button>
          <button
            type="button"
            :class="{ active: viewportMode === 'MOBILE' }"
            @click="emit('update:viewport-mode', 'MOBILE')"
          >
            모바일
          </button>
        </div>
        <span class="preview-scale-pill" :title="`렌더링 뷰포트 ${virtualViewportWidth}px (${scalePercent}%)`">
          {{ virtualViewportWidth }}px · {{ scalePercent }}%
        </span>
        <button
          type="button"
          class="preview-open-tab-btn"
          data-testid="step4-copy-link-btn"
          title="내 사이트 공개 주소 복사"
          @click="copyPreviewSiteUrl"
        >
          {{ copiedPreviewLink ? '링크 복사됨' : '링크 복사' }}
        </button>
        <button
          type="button"
          class="preview-open-tab-btn"
          data-testid="step4-open-new-tab-btn"
          title="새 브라우저 탭에서 전체 화면으로 열기"
          @click="emit('open-live-site', siteRuntime.siteSlug || '')"
        >
          새 탭 미리보기 ↗
        </button>
      </div>
    </div>

    <div ref="viewportHostRef" class="preview-viewport-host">
      <div
        class="preview-frame unified-storefront-frame"
        :class="viewportMode.toLowerCase()"
        :style="frameShellStyle"
      >
        <SandboxedCustomSiteFrame
          v-if="bespokeMode"
          :runtime="livePreviewRuntime"
          :preview-mode="true"
          :iframe-style="iframeStyle"
        />
        <template v-else>
          <iframe
            ref="previewIframeRef"
            title="실시간 배포 사이트 WYSIWYG 프리뷰"
            class="preview-iframe"
            :srcdoc="PREVIEW_IFRAME_SRCDOC"
            :style="iframeStyle"
            @load="onIframeLoad"
          ></iframe>

          <Teleport v-if="iframeMountTarget" :to="iframeMountTarget">
            <StorefrontRenderer
              :runtime="livePreviewRuntime"
              :preview-mode="true"
              @focus-tab="(tab) => emit('focus-tab', tab)"
            />
          </Teleport>
        </template>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { KkumzEntity } from '@/types/kkumz';
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import StorefrontRenderer from '@/components/storefront/StorefrontRenderer.vue';
import SandboxedCustomSiteFrame from '@/components/storefront/SandboxedCustomSiteFrame.vue';
import { isBespokeRuntime } from '@/components/storefront/kkumzRuntimeBridge';
import { renderLogoWithBrand } from './studioFormatters';

const PREVIEW_IFRAME_SRCDOC = `<!DOCTYPE html>
<html lang="ko">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <style data-kkumz-preview-reset="true">
    html, body {
      margin: 0;
      padding: 0;
      width: 100%;
      min-height: 100%;
      overflow-x: hidden;
      background: #ffffff;
    }
    #kkumz-preview-mount {
      width: 100%;
      min-height: 100%;
    }
  </style>
</head>
<body>
  <div id="kkumz-preview-mount"></div>
</body>
</html>`;

const props = defineProps<{
  viewportMode: 'DESKTOP' | 'TABLET' | 'MOBILE';
  visualForm: Record<string, any>;
  siteRuntime: KkumzEntity;
  previewBrandName: string;
  previewHeroStyle: Record<string, string>;
  previewProducts: KkumzEntity[];
  previewCategories: KkumzEntity[];
  previewGalleryImages: KkumzEntity[];
  previewArticles: KkumzEntity[];
  previewDownloadableDocs: KkumzEntity[];
  previewFeatureBlocks: Record<string, any>;
  editableCmsForm: {
    title: string;
    description: string;
    submitText: string;
    conciergeGreeting: string;
  };
}>();

const emit = defineEmits<{
  (e: 'focus-tab', tab: 'AI_CHAT' | 'VISUAL_THEME' | 'CATALOG_EDIT' | 'FORM_EDIT' | 'STORE_POLICY'): void;
  (e: 'update:viewport-mode', mode: 'DESKTOP' | 'TABLET' | 'MOBILE'): void;
  (e: 'open-live-site', siteSlug: string): void;
}>();

const viewportHostRef = ref<HTMLElement | null>(null);
const previewIframeRef = ref<HTMLIFrameElement | null>(null);
const iframeMountTarget = ref<HTMLElement | null>(null);
const hostWidth = ref(0);
const hostHeight = ref(720);
const copiedPreviewLink = ref(false);

async function copyPreviewSiteUrl() {
  if (typeof window === 'undefined') return;
  const slug = String(props.siteRuntime?.siteSlug || '');
  if (!slug) return;
  const url = `${window.location.origin}/s/${slug}`;
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(url);
    }
    copiedPreviewLink.value = true;
    setTimeout(() => {
      copiedPreviewLink.value = false;
    }, 2000);
  } catch {
    copiedPreviewLink.value = false;
  }
}

let resizeObserver: ResizeObserver | null = null;
let headObserver: MutationObserver | null = null;

const virtualViewportWidth = computed(() => {
  if (props.viewportMode === 'MOBILE') return 390;
  if (props.viewportMode === 'TABLET') return 768;
  return Math.max(1280, Math.round(hostWidth.value || 1280));
});

const previewScale = computed(() => {
  const available = hostWidth.value;
  const target = virtualViewportWidth.value;
  if (!available || available <= 0 || !target) return 1;
  return Math.min(1, available / target);
});

const scalePercent = computed(() => Math.round(previewScale.value * 100));

const displayHeightPx = computed(() => {
  const measured = hostHeight.value;
  return Math.max(580, Math.min(820, measured || 720));
});

const frameShellStyle = computed<Record<string, string>>(() => {
  const scaledW = Math.round(virtualViewportWidth.value * previewScale.value);
  return {
    width: `${scaledW}px`,
    height: `${displayHeightPx.value}px`,
  };
});

const iframeStyle = computed<Record<string, string>>(() => {
  const scale = previewScale.value;
  const logicalH = Math.ceil(displayHeightPx.value / Math.max(scale, 0.25));
  return {
    width: `${virtualViewportWidth.value}px`,
    height: `${logicalH}px`,
    transform: `scale(${scale})`,
    transformOrigin: 'top left',
  };
});

function syncHeadStylesIntoIframe(iframeDoc: Document) {
  const targetHead = iframeDoc.head;
  if (!targetHead) return;

  const existingLinkHrefs = new Set<string>();
  targetHead.querySelectorAll('link[data-kkumz-synced-style="true"]').forEach((node) => {
    const href = (node as HTMLLinkElement).href;
    if (href) existingLinkHrefs.add(href);
  });

  const currentDocLinkHrefs = new Set<string>();
  document.head.querySelectorAll('link[rel="stylesheet"], link[rel="preconnect"]').forEach((node) => {
    const srcLink = node as HTMLLinkElement;
    if (!srcLink.href) return;
    currentDocLinkHrefs.add(srcLink.href);
    if (!existingLinkHrefs.has(srcLink.href)) {
      const clone = iframeDoc.createElement('link');
      clone.rel = srcLink.rel;
      clone.href = srcLink.href;
      if (srcLink.crossOrigin) {
        clone.crossOrigin = srcLink.crossOrigin;
      }
      clone.setAttribute('data-kkumz-synced-style', 'true');
      targetHead.appendChild(clone);
    }
  });

  targetHead.querySelectorAll('link[data-kkumz-synced-style="true"]').forEach((node) => {
    const href = (node as HTMLLinkElement).href;
    if (href && !currentDocLinkHrefs.has(href)) {
      node.remove();
    }
  });

  targetHead.querySelectorAll('style[data-kkumz-synced-style="true"]').forEach((node) => node.remove());
  document.head.querySelectorAll('style').forEach((node) => {
    const clone = iframeDoc.createElement('style');
    clone.textContent = node.textContent || '';
    clone.setAttribute('data-kkumz-synced-style', 'true');
    targetHead.appendChild(clone);
  });
}

function attachIframeDocument() {
  const iframe = previewIframeRef.value;
  const iframeDoc = iframe?.contentDocument;
  if (!iframeDoc) return;
  const mountEl = iframeDoc.getElementById('kkumz-preview-mount');
  if (!mountEl) return;

  syncHeadStylesIntoIframe(iframeDoc);
  iframeMountTarget.value = mountEl;

  if (headObserver) {
    headObserver.disconnect();
  }
  headObserver = new MutationObserver(() => {
    const currentDoc = previewIframeRef.value?.contentDocument;
    if (currentDoc) {
      syncHeadStylesIntoIframe(currentDoc);
    }
  });
  headObserver.observe(document.head, {
    childList: true,
    subtree: true,
    characterData: true,
  });
}

function onIframeLoad() {
  attachIframeDocument();
}

function updateHostMetrics() {
  const el = viewportHostRef.value;
  if (!el) return;
  hostWidth.value = Math.max(0, el.clientWidth);
  const vpH = typeof window !== 'undefined' ? window.innerHeight : 900;
  hostHeight.value = Math.max(580, Math.min(820, Math.round(vpH * 0.76)));
}

onMounted(() => {
  updateHostMetrics();
  if (typeof ResizeObserver !== 'undefined' && viewportHostRef.value) {
    resizeObserver = new ResizeObserver(() => {
      updateHostMetrics();
    });
    resizeObserver.observe(viewportHostRef.value);
  }
  if (previewIframeRef.value?.contentDocument?.readyState === 'complete') {
    attachIframeDocument();
  }
});

onBeforeUnmount(() => {
  iframeMountTarget.value = null;
  if (resizeObserver) {
    resizeObserver.disconnect();
    resizeObserver = null;
  }
  if (headObserver) {
    headObserver.disconnect();
    headObserver = null;
  }
});

const bespokeMode = computed(() => isBespokeRuntime(livePreviewRuntime.value));

const livePreviewRuntime = computed<Record<string, any>>(() => {
  const base = props.siteRuntime || {};
  const vf = props.visualForm || {};
  const baseLayout = base.layoutSchema || {};
  const baseTokens = base.designTokens || {};
  const resolvedSiteName = vf.siteName || base.siteName || props.previewBrandName;
  const resolvedLogoSvg = renderLogoWithBrand(base.logoSvg, resolvedSiteName, props.previewBrandName);
  const existingForm = baseLayout.customCmsForm || base.cmsForm || base.cms?.forms?.[0] || null;
  const mergedForm = existingForm
    ? {
        ...existingForm,
        title: props.editableCmsForm.title || existingForm.title || existingForm.formName,
        formName: props.editableCmsForm.title || existingForm.formName || existingForm.title,
        description: props.editableCmsForm.description || existingForm.description,
        submitText: props.editableCmsForm.submitText || existingForm.submitText,
      }
    : null;

  return {
    ...base,
    siteName: resolvedSiteName,
    brandName: resolvedSiteName,
    brandSlogan: vf.brandSlogan || base.brandSlogan || base.tagline || '',
    tagline: vf.brandSlogan || base.tagline || base.brandSlogan || '',
    logoSvg: resolvedLogoSvg,
    themeArchetype: vf.themeArchetype || base.themeArchetype || baseLayout.themeArchetype,
    heroStyle: vf.heroStyle || base.heroStyle || baseLayout.heroStyle,
    surfaceMode: vf.surfaceMode || base.surfaceMode || baseTokens.surfaceMode,
    fontPreset: vf.fontPreset || base.fontPreset || baseTokens.fontPreset,
    products: props.previewProducts,
    categories: props.previewCategories,
    articles: props.previewArticles,
    galleryImages: props.previewGalleryImages,
    downloadableDocs: props.previewDownloadableDocs,
    featureBlocks: props.previewFeatureBlocks,
    cmsForm: mergedForm,
    designTokens: {
      ...baseTokens,
      primary: vf.primaryColor || baseTokens.primary,
      primaryColor: vf.primaryColor || baseTokens.primaryColor,
      secondary: vf.secondaryColor || baseTokens.secondary,
      secondaryColor: vf.secondaryColor || baseTokens.secondaryColor,
      accent: vf.accentColor || baseTokens.accent,
      accentColor: vf.accentColor || baseTokens.accentColor,
      surface: vf.surfaceColor || baseTokens.surface,
      surfaceColor: vf.surfaceColor || baseTokens.surfaceColor,
      radius: vf.radius || baseTokens.radius,
      surfaceMode: vf.surfaceMode || baseTokens.surfaceMode,
      fontPreset: vf.fontPreset || baseTokens.fontPreset,
    },
    layoutSchema: {
      ...baseLayout,
      themeArchetype: vf.themeArchetype || baseLayout.themeArchetype,
      heroStyle: vf.heroStyle || baseLayout.heroStyle,
      customBadge: vf.customBadge ?? baseLayout.customBadge,
      heroTitle: vf.heroTitle || baseLayout.heroTitle || resolvedSiteName,
      heroSubtitle: vf.heroSubtitle || baseLayout.heroSubtitle || vf.brandSlogan,
      ctaText: vf.ctaText || baseLayout.ctaText,
      primaryCta: vf.ctaText || baseLayout.primaryCta,
      heroBannerImage: vf.heroBannerImage ?? baseLayout.heroBannerImage,
      heroBannerCaption: vf.heroBannerCaption || baseLayout.heroBannerCaption,
      showFlashDeal: vf.showFlashDeal,
      showPhotoGallery: vf.showPhotoGallery,
      showCmsArticles: vf.showCmsArticles,
      showCmsForm: vf.showCmsForm,
      showAiConcierge: vf.showAiConcierge,
      conciergeGreeting: props.editableCmsForm.conciergeGreeting || baseLayout.conciergeGreeting,
      customCmsForm: mergedForm,
    },
  };
});
</script>

<style scoped src="./studio-view.css"></style>
<style scoped>
.preview-stage {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 12px;
  min-width: 0;
  padding: 14px;
}

.preview-stage-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 8px 12px;
  background: #ffffff;
  border: 1px solid #cbd5e1;
  border-radius: 12px;
}

.preview-toolbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex-wrap: wrap;
}

.preview-url-chip {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 11.5px;
  font-weight: 700;
  color: #3730a3;
  background: #eef2ff;
  border: 1px solid #c7d2fe;
  padding: 3px 9px;
  border-radius: 999px;
  white-space: nowrap;
}

.preview-click-tip-inline {
  font-size: 11.5px;
  font-weight: 600;
  color: #475569;
}

.preview-toolbar-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.preview-scale-pill {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 11px;
  font-weight: 700;
  color: #475569;
  background: #f1f5f9;
  padding: 4px 8px;
  border-radius: 7px;
  white-space: nowrap;
}

.preview-open-tab-btn {
  padding: 5px 10px;
  border-radius: 7px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #1e293b;
  font-size: 11px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
}

.preview-open-tab-btn:hover {
  border-color: #6366f1;
  color: #4338ca;
  background: #eef2ff;
}

.preview-viewport-host {
  width: 100%;
  min-width: 0;
  display: flex;
  justify-content: center;
  align-items: flex-start;
  overflow: hidden;
}

.unified-storefront-frame {
  position: relative;
  max-width: none;
  padding: 0;
  overflow: hidden;
  border-radius: 14px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  box-shadow: 0 14px 34px rgba(15, 23, 42, 0.12);
  flex-shrink: 0;
}

.unified-storefront-frame.mobile {
  border-radius: 24px;
  border: 6px solid #1e293b;
}

.unified-storefront-frame.tablet {
  border-radius: 18px;
  border: 4px solid #334155;
}

.preview-iframe {
  display: block;
  border: none;
  background: #ffffff;
}
</style>
