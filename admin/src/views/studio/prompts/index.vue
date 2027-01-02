<template>
  <PageWrapper dense contentFullHeight :contentBackground="false">
    <BasicTable @register="registerTable">
      <template #toolbar>
        <a-button type="primary" @click="handleCreate">{{ t('appUi.kceb6d3c6') }}</a-button>
      </template>
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'stageType'">
          <Tag>{{ formatStageType(record.stageType) }}</Tag>
        </template>
        <template v-else-if="column.key === 'modelName'">
          <Tag v-if="record.modelName" color="blue">{{ record.modelName }}</Tag>
          <Tag v-else color="default">{{ t('appUi.kzPromptDefaultModel') }}</Tag>
        </template>
        <template v-else-if="column.key === 'forbiddenWords'">
          <div class="flex flex-wrap gap-1">
            <Tag v-for="kw in record.forbiddenWords || []" :key="kw">{{ kw }}</Tag>
            <span v-if="!record.forbiddenWords?.length" class="text-xs text-slate-500 dark:text-slate-400">{{ t('appUi.kzPromptNone') }}</span>
          </div>
        </template>
        <template v-else-if="column.key === 'version'">
          <span class="font-mono text-xs font-semibold text-slate-700 dark:text-slate-200">v{{ record.version ?? 1 }}</span>
        </template>
        <template v-else-if="column.key === 'status'">
          <Tag :color="record.status === 'ACTIVE' ? 'success' : 'default'">
            {{ record.status === 'ACTIVE' ? t('appUi.k6a2123a3') : t('appUi.kfae2014b') }}
          </Tag>
        </template>
      </template>
      <template #action="{ record }">
        <TableAction
          :actions="[
            {
              label: t('appUi.kd482e14b'),
              icon: 'ant-design:edit-outlined',
              onClick: handleEdit.bind(null, record),
            },
            {
              label: t('appUi.kfc81e222'),
              icon: 'ant-design:delete-outlined',
              color: 'error',
              popConfirm: {
                title: t('appUi.kab691740'),
                confirm: handleDelete.bind(null, record),
              },
            },
          ]"
        />
      </template>
    </BasicTable>
    <PromptModal @register="registerModal" @success="reload" />
  </PageWrapper>
</template>

<script lang="ts" setup>
  import { ref, onMounted } from 'vue';
  import { Tag } from 'ant-design-vue';
  import { PageWrapper } from '/@/components/Page';
  import { BasicTable, useTable, TableAction } from '/@/components/Table';
  import { useModal } from '/@/components/Modal';
  import { useMessage } from '/@/hooks/web/useMessage';
  import { initDictOptions } from '/@/utils/dict';
  import { getAdminPromptList, deleteAdminPrompt } from '/@/api/kkumz';
  import PromptModal from './components/PromptModal.vue';
  import { useI18n } from '/@/hooks/web/useI18n';
  const { t } = useI18n();

  const { createMessage } = useMessage();
  const [registerModal, { openModal }] = useModal();
  const stageDictMap = ref<Record<string, string>>({});

  function formatStageType(stage?: string) {
    const key = String(stage || '').toUpperCase();
    return stageDictMap.value[key] || stage || '-';
  }

  onMounted(async () => {
    try {
      const items = await initDictOptions('kkumz_stage_type');
      if (Array.isArray(items)) {
        const next: Record<string, string> = {};
        for (const it of items) {
          const val = String(it.value || it.itemValue || '').toUpperCase();
          const txt = String(it.text || it.label || it.itemText || val);
          if (val) next[val] = txt;
        }
        stageDictMap.value = next;
      }
    } catch {
      // keep fallback
    }
  });

  const [registerTable, { reload }] = useTable({
    title: t('appUi.k55dd4d33'),
    api: getAdminPromptList,
    rowKey: 'id',
    useSearchForm: true,
    showTableSetting: true,
    showIndexColumn: false,
    bordered: true,
    scroll: { x: 1080 },
    formConfig: {
      labelWidth: 95,
      schemas: [
        {
          field: 'stageType',
          label: t('appUi.k5e5da1b7'),
          component: 'JDictSelectTag',
          componentProps: {
            dictCode: 'kkumz_stage_type',
            placeholder: t('appUi.k934dd25e'),
          },
          colProps: { span: 8 },
        },
      ],
    },
    columns: [
      { title: t('appUi.kc071d7b0'), dataIndex: 'templateCode', width: 165, ellipsis: true },
      { title: t('appUi.k0e685c7c'), dataIndex: 'stageType', key: 'stageType', width: 135 },
      { title: t('appUi.k513fec17'), dataIndex: 'templateName', width: 205, ellipsis: true },
      { title: t('appUi.k6866b6f6'), dataIndex: 'modelName', key: 'modelName', width: 120 },
      { title: t('appUi.k8ea3e128'), dataIndex: 'forbiddenWords', key: 'forbiddenWords', width: 175 },
      { title: t('appUi.k593f8a81'), dataIndex: 'version', key: 'version', width: 62 },
      { title: t('appUi.k2926977b'), dataIndex: 'status', key: 'status', width: 78 },
    ],
    actionColumn: {
      width: 135,
      title: t('appUi.kc29fba5a'),
      dataIndex: 'action',
      slots: { customRender: 'action' },
      fixed: 'right',
    },
  });

  function handleCreate() {
    openModal(true, { isUpdate: false });
  }

  function handleEdit(record: Recordable) {
    openModal(true, { isUpdate: true, record });
  }

  async function handleDelete(record: Recordable) {
    await deleteAdminPrompt(record.id);
    createMessage.success(t('appUi.k12515c11'));
    reload();
  }
</script>
