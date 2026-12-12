<template>
  <div>
    <BasicTable @register="registerTable">
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'status'">
          <Tag :color="record.status === 'SUCCESS' ? 'success' : record.status === 'FAILED' ? 'error' : 'processing'">
            {{ record.status }}
          </Tag>
        </template>
        <template v-else-if="column.key === 'jobType'">
          <Tag>{{ record.jobType }}</Tag>
        </template>
      </template>
      <template #action="{ record }">
        <TableAction
          :actions="[
            {
              label: t('appUi.kb1640e60'),
              icon: 'ant-design:code-outlined',
              onClick: handleOpenLog.bind(null, record),
            },
            {
              label: t('appUi.k83862f6d'),
              icon: 'ant-design:robot-outlined',
              ifShow: () => record.status === 'FAILED',
              popConfirm: {
                title: t('appUi.k83862f6d'),
                confirm: handleAiFix.bind(null, record),
              },
            },
          ]"
        />
      </template>
    </BasicTable>
    <BuildLogModal @register="registerLogModal" />
  </div>
</template>

<script lang="ts" setup>
  import { Tag } from 'ant-design-vue';
  import { BasicTable, useTable, TableAction } from '/@/components/Table';
  import { useModal } from '/@/components/Modal';
  import { useMessage } from '/@/hooks/web/useMessage';
  import { getAdminBuildList, triggerAdminAiFixBuild } from '/@/api/kkumz';
  import BuildLogModal from './components/BuildLogModal.vue';
  import { useI18n } from '/@/hooks/web/useI18n';
  const { t } = useI18n();

  const { createMessage } = useMessage();
  const [registerLogModal, { openModal: openLogModal }] = useModal();

  const [registerTable, { reload }] = useTable({
    title: t('appUi.ke7e9ecc9'),
    api: getAdminBuildList,
    rowKey: 'id',
    useSearchForm: true,
    showTableSetting: true,
    showIndexColumn: false,
    bordered: true,
    formConfig: {
      labelWidth: 90,
      schemas: [
        {
          field: 'status',
          label: t('appUi.k2ed6100c'),
          component: 'JDictSelectTag',
          componentProps: {
            dictCode: 'kkumz_build_status',
            placeholder: t('appUi.k934dd25e'),
          },
          colProps: { span: 8 },
        },
      ],
    },
    columns: [
      { title: t('appUi.ka87af073'), dataIndex: 'id', width: 125 },
      { title: t('appUi.ke4171b02'), dataIndex: 'siteName', width: 145 },
      { title: t('appUi.k6b6d08bf'), dataIndex: 'siteSlug', width: 135 },
      { title: t('appUi.k593f8a81'), dataIndex: 'versionNo', width: 65 },
      { title: t('appUi.k05bb91f8'), dataIndex: 'jobType', key: 'jobType', width: 145 },
      { title: t('appUi.k2926977b'), dataIndex: 'status', key: 'status', width: 95 },
      { title: t('appUi.k6eceb048'), dataIndex: 'durationMs', width: 110, defaultHidden: true },
      { title: t('appUi.k87bc82e6'), dataIndex: 'errorSummary', width: 215, ellipsis: true },
      { title: t('appUi.k87ff2218'), dataIndex: 'startedAt', width: 160, defaultHidden: true },
    ],
    actionColumn: {
      width: 195,
      title: t('appUi.kc29fba5a'),
      dataIndex: 'action',
      slots: { customRender: 'action' },
      fixed: 'right',
    },
  });

  function handleOpenLog(record: Recordable) {
    openLogModal(true, { record });
  }

  async function handleAiFix(record: Recordable) {
    await triggerAdminAiFixBuild(record.siteSlug, record.errorSummary);
    createMessage.success(t('appUi.kb91d5b97'));
    reload();
  }
</script>
