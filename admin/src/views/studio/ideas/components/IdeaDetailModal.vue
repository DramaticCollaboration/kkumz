<template>
  <BasicModal
    v-bind="$attrs"
    @register="registerModal"
    :title="t('appUi.k2ff72fd1')"
    :width="820"
    :showOkBtn="false"
    :cancelText="t('appUi.k94b7dba1')"
  >
    <div v-if="detail" class="p-2 space-y-4">
      <div class="p-4 rounded-xl bg-slate-50 dark:bg-slate-800/80 border border-slate-200 dark:border-slate-700 flex items-center justify-between gap-4">
        <div class="flex items-center gap-4">
          <div class="w-28 h-12 rounded-lg bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-700 flex items-center justify-center p-1 overflow-hidden" v-html="sanitizedLogoSvg"></div>
          <div>
            <div class="flex items-center gap-2">
              <Tag color="default">{{ detail.siteType }}</Tag>
              <Tag color="success">v{{ detail.currentVersionNo || detail.currentStep || 1 }}</Tag>
              <span class="text-xs font-mono text-slate-500 dark:text-slate-400">/s/{{ detail.selectedSiteSlug || detail.siteSlug }}</span>
            </div>
            <div class="text-base font-bold text-slate-900 dark:text-slate-100 mt-1">{{ detail.selectedBrandName || detail.title }}</div>
            <div class="text-xs text-slate-500 dark:text-slate-400">{{ t('appUi.kfea38bc7') }} {{ detail.authorDisplayName }} (@{{ detail.authorUsername }})</div>
          </div>
        </div>
      </div>

      <div>
        <div class="text-xs font-bold text-slate-700 dark:text-slate-200 mb-1">{{ t('appUi.k3cc16ebe') }}</div>
        <div class="p-3 rounded-lg bg-slate-50 dark:bg-slate-800/80 border border-slate-200 dark:border-slate-700 text-xs text-slate-700 dark:text-slate-200">
          {{ detail.promptText }}
        </div>
      </div>

      <div>
        <div class="text-xs font-bold text-slate-700 dark:text-slate-200 mb-1">{{ t('appUi.kd6cbaa9e') }}</div>
        <pre class="p-3 rounded-lg bg-slate-900 text-slate-100 text-xs whitespace-pre-wrap font-mono max-h-60 overflow-y-auto">{{ detail.specMarkdown }}</pre>
      </div>

      <div v-if="detail.screens?.length">
        <div class="text-xs font-bold text-slate-700 dark:text-slate-200 mb-2">{{ t('appUi.kc1b72bf1') }}{{ detail.screens.length }}{{ t('appUi.k3c593db6') }}</div>
        <div class="grid grid-cols-1 md:grid-cols-2 gap-2">
          <div v-for="sc in detail.screens" :key="sc.id || sc.screenCode" class="p-2.5 rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800/90 text-xs">
            <div class="font-bold text-slate-800 dark:text-slate-100">{{ sc.screenName }} <span class="font-mono text-slate-700 dark:text-slate-300">({{ sc.routePath }})</span></div>
            <div class="text-slate-500 dark:text-slate-400 mt-0.5">{{ sc.description }}</div>
          </div>
        </div>
      </div>
    </div>
  </BasicModal>
</template>

<script lang="ts" setup>
  import { computed, ref } from 'vue';
  import xss from 'xss';
  import { Tag } from 'ant-design-vue';
  import { BasicModal, useModalInner } from '/@/components/Modal';
  import { getAdminIdeaDetail } from '/@/api/kkumz';
  import { useI18n } from '/@/hooks/web/useI18n';
  const { t } = useI18n();

  const detail = ref<Recordable | null>(null);
  const SVG_XSS_OPTIONS = {
    whiteList: {
      svg: ['viewbox', 'viewBox', 'xmlns', 'width', 'height', 'fill', 'class', 'style'],
      g: ['fill', 'stroke', 'stroke-width', 'transform', 'opacity'],
      path: ['d', 'fill', 'stroke', 'stroke-width', 'stroke-linecap', 'stroke-linejoin', 'opacity'],
      circle: ['cx', 'cy', 'r', 'fill', 'stroke', 'stroke-width', 'opacity'],
      rect: ['x', 'y', 'width', 'height', 'rx', 'ry', 'fill', 'stroke', 'stroke-width', 'opacity'],
      line: ['x1', 'y1', 'x2', 'y2', 'stroke', 'stroke-width'],
      polygon: ['points', 'fill', 'stroke', 'stroke-width'],
      polyline: ['points', 'fill', 'stroke', 'stroke-width'],
      defs: [],
      lineargradient: ['id', 'x1', 'y1', 'x2', 'y2', 'gradientunits', 'gradientUnits'],
      stop: ['offset', 'stop-color', 'stop-opacity'],
      text: ['x', 'y', 'fill', 'font-size', 'font-weight', 'font-family', 'text-anchor'],
    },
    stripIgnoreTag: true,
    stripIgnoreTagBody: ['script', 'style'],
  };
  const sanitizedLogoSvg = computed(() =>
    xss(String(detail.value?.selectedLogoSvg || detail.value?.logoSvg || ''), SVG_XSS_OPTIONS),
  );

  const [registerModal, { setModalProps }] = useModalInner(async (data) => {
    setModalProps({ loading: true });
    try {
      detail.value = await getAdminIdeaDetail(data.record.id);
    } finally {
      setModalProps({ loading: false });
    }
  });
</script>
