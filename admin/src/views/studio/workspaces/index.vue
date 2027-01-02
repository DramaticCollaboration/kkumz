<template>
  <PageWrapper dense contentFullHeight>
    <BasicTable @register="registerTable">
      <template #toolbar>
        <a-button type="primary" @click="openWorkspaceModal(true, { isUpdate: false })">
          {{ t('harness.kkumzWorkspace.createBtn') }}
        </a-button>
      </template>

      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'site_type'">
          <Tag>{{ formatSiteType(record.site_type) }}</Tag>
        </template>
        <template v-else-if="column.key === 'visibility'">
          <Tag :color="record.visibility === 'PUBLIC' ? 'success' : record.visibility === 'SHARED' ? 'processing' : 'default'">
            {{ formatVisibility(record.visibility) }}
          </Tag>
        </template>
        <template v-else-if="column.key === 'fork_count'">
          <Tag>{{ record.fork_count ?? 0 }}</Tag>
        </template>
        <template v-else-if="column.key === 'version_no'">
          <span class="font-mono text-xs font-semibold text-slate-700 dark:text-slate-200">v{{ record.version_no ?? 1 }}</span>
        </template>
      </template>

      <template #action="{ record }">
        <TableAction :actions="buildActions(record)" />
      </template>
    </BasicTable>

    <KkumzWorkspaceModal @register="registerWorkspaceModal" @success="reload" />
    <KkumzWorkspaceShareModal @register="registerShareModal" @success="reload" />
    <KkumzWorkspaceForkModal @register="registerForkModal" @success="reload" />
  </PageWrapper>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue';
import { Tag } from 'ant-design-vue';
import { PageWrapper } from '/@/components/Page';
import { BasicTable, useTable, TableAction, type ActionItem, type BasicColumn } from '/@/components/Table';
import { useModal } from '/@/components/Modal';
import { useI18n } from '/@/hooks/web/useI18n';
import { initDictOptions } from '/@/utils/dict';
import { getKkumzWorkspaces, type KkumzWorkspaceItem } from '/@/api/workspaces.api';
import KkumzWorkspaceModal from './components/KkumzWorkspaceModal.vue';
import KkumzWorkspaceShareModal from './components/KkumzWorkspaceShareModal.vue';
import KkumzWorkspaceForkModal from './components/KkumzWorkspaceForkModal.vue';

const { t } = useI18n();
const siteTypeDictMap = ref<Record<string, string>>({});

function formatSiteType(type?: string): string {
  const key = String(type || '').toUpperCase();
  if (siteTypeDictMap.value[key]) return siteTypeDictMap.value[key];
  return key === 'BRAND_STUDIO' ? t('appUi.kzWorkspaceBrandStudio') : type || '-';
}

function formatVisibility(vis?: string): string {
  const key = String(vis || '').toUpperCase();
  if (key === 'PUBLIC') return t('appUi.kzWorkspacePublic');
  if (key === 'SHARED') return t('appUi.kzWorkspaceShared');
  return t('appUi.kzWorkspacePrivate');
}

onMounted(async () => {
  try {
    const items = await initDictOptions('kkumz_site_type');
    if (Array.isArray(items)) {
      const next: Record<string, string> = {};
      for (const it of items) {
        const val = String(it.value || it.itemValue || '').toUpperCase();
        const txt = String(it.text || it.label || it.itemText || val);
        if (val) next[val] = txt;
      }
      siteTypeDictMap.value = next;
    }
  } catch {
    // keep fallback
  }
});

const columns: BasicColumn[] = [
  { title: t('harness.kkumzWorkspace.key'), dataIndex: 'workspace_key', key: 'workspace_key', width: 145, ellipsis: true },
  { title: t('harness.kkumzWorkspace.title'), dataIndex: 'title', key: 'title', width: 195, ellipsis: true },
  { title: t('harness.kkumzWorkspace.brandName'), dataIndex: 'brand_name', key: 'brand_name', width: 125, ellipsis: true },
  { title: t('harness.kkumzWorkspace.siteType'), dataIndex: 'site_type', key: 'site_type', width: 115 },
  { title: t('harness.kkumzWorkspace.ownerUser'), dataIndex: 'owner_user', key: 'owner_user', width: 90 },
  { title: t('harness.kkumzWorkspace.visibility'), dataIndex: 'visibility', key: 'visibility', width: 88 },
  { title: t('harness.kkumzWorkspace.forkCount'), dataIndex: 'fork_count', key: 'fork_count', width: 72 },
  { title: t('harness.kkumzWorkspace.versionNo'), dataIndex: 'version_no', key: 'version_no', width: 65 },
];

const [registerWorkspaceModal, { openModal: openWorkspaceModal }] = useModal();
const [registerShareModal, { openModal: openShareModal }] = useModal();
const [registerForkModal, { openModal: openForkModal }] = useModal();

const [registerTable, { reload }] = useTable({
  api: async (params) => {
    const list = await getKkumzWorkspaces({
      siteType: params?.siteType || undefined,
      query: params?.query || undefined,
    });
    return Array.isArray(list) ? list : [];
  },
  columns,
  rowKey: 'id',
  bordered: true,
  showIndexColumn: false,
  useSearchForm: true,
  scroll: { x: 1080 },
  formConfig: {
    labelWidth: 95,
    schemas: [
      {
        field: 'query',
        label: t('harness.kkumzWorkspace.title'),
        component: 'Input',
        colProps: { span: 8 },
        componentProps: { placeholder: t('harness.kkumzWorkspace.searchPlaceholder') },
      },
      {
        field: 'siteType',
        label: t('harness.kkumzWorkspace.siteType'),
        component: 'JDictSelectTag',
        colProps: { span: 7 },
        componentProps: {
          dictCode: 'kkumz_site_type',
          placeholder: t('appUi.k934dd25e'),
        },
      },
    ],
  },
  actionColumn: {
    width: 185,
    title: t('harness.kkumzWorkspace.actions'),
    dataIndex: 'action',
    slots: { customRender: 'action' },
    fixed: 'right',
  },
});

function buildActions(record: KkumzWorkspaceItem): ActionItem[] {
  return [
    { label: t('harness.kkumzWorkspace.editBtn'), onClick: () => openWorkspaceModal(true, { isUpdate: true, record }) },
    { label: t('harness.kkumzWorkspace.shareBtn'), onClick: () => openShareModal(true, { record }) },
    { label: t('harness.kkumzWorkspace.forkBtn'), onClick: () => openForkModal(true, { record }) },
  ];
}
</script>
