<template>
  <PageWrapper dense contentFullHeight :contentBackground="false">
    <BasicTable @register="registerTable">
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'logoSvg'">
          <div
            class="w-24 h-9 rounded border flex items-center justify-center p-1 overflow-hidden mx-auto"
            :class="svgNeedsDarkBackdrop(record.logoSvg) ? 'bg-slate-900 border-slate-700' : 'bg-slate-50 border-slate-200'"
            v-html="sanitizeSvgMarkup(record.logoSvg)"
          ></div>
        </template>
        <template v-else-if="column.key === 'siteType'">
          <Tag>
            {{ record.siteType === 'COMMERCE' ? t('appUi.kfe990b2f') : record.siteType === 'HYBRID' ? t('appUi.k55479f2f') : t('appUi.k59d1dd90') }}
          </Tag>
        </template>
        <template v-else-if="column.key === 'recruits'">
          <div class="flex flex-wrap gap-1">
            <Tag v-for="rec in record.openRecruits || []" :key="rec.id">
              {{ formatRecruitRole(rec.positionRole) }} ({{ rec.recruitedCount ?? rec.currentCount ?? 0 }}/{{ rec.headcount }})
            </Tag>
            <span v-if="!record.openRecruits?.length" class="text-xs text-slate-400">{{ t('appUi.k006b2b95') }}</span>
          </div>
        </template>
      </template>
    </BasicTable>
  </PageWrapper>
</template>

<script lang="ts" setup>
  import { ref, onMounted } from 'vue';
  import { Tag } from 'ant-design-vue';
  import { PageWrapper } from '/@/components/Page';
  import { BasicTable, useTable } from '/@/components/Table';
  import { initDictOptions } from '/@/utils/dict';
  import { getAdminProjectList } from '/@/api/kkumz';
  import { sanitizeSvgMarkup, svgNeedsDarkBackdrop } from '/@/utils/sanitizeHtml';
  import { useI18n } from '/@/hooks/web/useI18n';
  const { t } = useI18n();

  const roleDictMap = ref<Record<string, string>>({});

  function formatRecruitRole(role?: string) {
    const key = String(role || '').toUpperCase();
    return roleDictMap.value[key] || role || '-';
  }

  onMounted(async () => {
    try {
      const items = await initDictOptions('kkumz_recruit_role');
      if (Array.isArray(items)) {
        const next: Record<string, string> = {};
        for (const it of items) {
          const val = String(it.value || it.itemValue || '').toUpperCase();
          const txt = String(it.text || it.label || it.itemText || val);
          if (val) next[val] = txt;
        }
        roleDictMap.value = next;
      }
    } catch {
      // keep fallback
    }
  });

  const [registerTable] = useTable({
    title: t('appUi.k24455e49'),
    api: getAdminProjectList,
    rowKey: 'id',
    useSearchForm: true,
    showTableSetting: true,
    showIndexColumn: false,
    bordered: true,
    scroll: { x: 1080 },
    formConfig: {
      labelWidth: 90,
      schemas: [
        {
          field: 'keyword',
          label: t('appUi.kd64280cb'),
          component: 'Input',
          componentProps: { placeholder: t('appUi.kdf8a83ae') },
          colProps: { span: 8 },
        },
        {
          field: 'siteType',
          label: t('appUi.k73456d62'),
          component: 'JDictSelectTag',
          componentProps: {
            dictCode: 'kkumz_site_type',
            placeholder: t('appUi.k934dd25e'),
          },
          colProps: { span: 8 },
        },
      ],
    },
    columns: [
      { title: t('appUi.kd2ba3ac7'), dataIndex: 'logoSvg', key: 'logoSvg', width: 95 },
      { title: t('appUi.ke4171b02'), dataIndex: 'siteName', width: 125, ellipsis: true },
      { title: t('appUi.ke5fbbf15'), dataIndex: 'brandSlogan', width: 210, ellipsis: true },
      { title: t('appUi.k73456d62'), dataIndex: 'siteType', key: 'siteType', width: 125 },
      { title: t('appUi.k2d08c7fe'), dataIndex: 'openRecruits', key: 'recruits', width: 195 },
      { title: t('appUi.k224a2886'), dataIndex: 'likeCount', width: 68 },
      { title: t('appUi.kbf9193c0'), dataIndex: 'commentCount', width: 68 },
      { title: t('appUi.k274b7b80'), dataIndex: 'viewCount', width: 72 },
      { title: t('appUi.kd987beed'), dataIndex: 'ownerDisplayName', width: 105, ellipsis: true },
    ],
  });
</script>
