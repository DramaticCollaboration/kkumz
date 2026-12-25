<template>
  <div :class="prefixCls">
    <BasicTable @register="registerTable" :rowSelection="rowSelection">
      <template #tableTitle>
        <a-button type="primary" preIcon="ant-design:plus-outlined" @click="onAdd">{{ t('appUi.k1ac11e9b') }}</a-button>
        <a-button type="default" preIcon="ant-design:export-outlined" @click="onExportXls"> Export</a-button>
        <j-upload-button type="default" preIcon="ant-design:import-outlined" @click="onImportXls">Import</j-upload-button>
        <a-dropdown v-if="showBatchBtn">
          <template #overlay>
            <a-menu>
              <a-menu-item key="1" @click="onDeleteBatch">
                <Icon icon="ant-design:delete-outlined"></Icon>
                <span>{{ t('appUi.kfc81e222') }}</span>
              </a-menu-item>
            </a-menu>
          </template>
          <a-button>
            <span>{{ t('appUi.k39eb4aed') }}</span>
            <Icon icon="mdi:chevron-down"></Icon>
          </a-button>
        </a-dropdown>
      </template>

      <template #action="{ record }">
        <TableAction :actions="getTableAction(record)" :dropDownActions="getDropDownAction(record)" />
      </template>
    </BasicTable>
    <TemplateModal @register="registerModal" @success="reload" />
    <TemplateTestModal @register="registerTestModal" />
  </div>
</template>

<script lang="ts" setup name="system-message">
  import { unref, computed, toRaw } from 'vue';
  import { ActionItem, BasicTable, TableAction } from '/@/components/Table';
  import { useModal } from '/@/components/Modal';
  import { useListPage } from '/@/hooks/system/useListPage';
  import TemplateModal from './template/TemplateModal.vue';
  import TemplateTestModal from './template/TemplateTestModal.vue';
  import { Api, saveOrUpdate, list, deleteBatch } from './template/template.api';
  import { columns, searchFormSchema } from './template/template.data';
  import { useMessage } from '/@/hooks/web/useMessage';
  import { useI18n } from '/@/hooks/web/useI18n';
  const { t } = useI18n();
  const { createMessage } = useMessage();

  const { prefixCls, onExportXls, onImportXls, tableContext } = useListPage({
    designScope: 'message-template',
    tableProps: {
      title: t('appUi.k83448f1d'),
      api: list,
      columns: columns,
      formConfig: {
        schemas: searchFormSchema,
      },
    },
    exportConfig: {
      url: Api.exportXls,
      name: t('appUi.k415c6ab4'),
    },
    importConfig: {
      url: Api.importXls,
      success: () => reload(),
    },
  });

  const [registerTable, { reload, setLoading }, { rowSelection, selectedRowKeys, selectedRows }] = tableContext;
  const [registerModal, { openModal }] = useModal();
  const [registerTestModal, testModal] = useModal();
  const showBatchBtn = computed(() => selectedRowKeys.value.length > 0);

  function onAdd() {
    openModal(true, {
      title: t('appUi.k588093c6'),
      isUpdate: false,
      showFooter: true,
      record: {},
    });
  }

  function onEdit(record) {
    if (record.useStatus === '1') {
      createMessage.warning(t('appUi.kdb418fae'));
      return;
    }
    openModal(true, {
      title: t('appUi.kb19722ff'),
      isUpdate: true,
      record: record,
      showFooter: true,
    });
  }

  function onDelete(record) {
    if (record) {
      if (record.useStatus == '1') {
        createMessage.warning(t('appUi.k98c72335'));
        return;
      }
      doDeleteDepart([record.id], false);
    }
  }

  async function doDeleteDepart(idListRef, confirm = true) {
    const idList = unref(idListRef);
    if (idList.length > 0) {
      try {
        setLoading(true);
        await deleteBatch({ ids: idList.join(',') }, confirm);
        await reload();
      } finally {
        setLoading(false);
      }
    }
  }

  async function onDeleteBatch() {
    const arr = toRaw(selectedRows.value);
    const temp = arr.filter((item) => item.useStatus == '1');
    if (temp.length > 0) {
      createMessage.warning(t('appUi.kd75517a9'));
      return;
    }
    await doDeleteDepart(selectedRowKeys);
    selectedRowKeys.value = [];
  }

  function onSendTest(record) {
    testModal.openModal(true, { record });
  }

  function getTableAction(record): ActionItem[] {
    return [
      { label: t('appUi.kd482e14b'), onClick: onEdit.bind(null, record) },
      {
        label: t('appUi.k37bca7fa'),
        ifShow: record.useStatus !== '1',
        popConfirm: {
          title: t('appUi.k37bca7fa'),
          confirm: handleUse.bind(null, record),
        },
      },
      {
        label: t('appUi.k9cb606b2'),
        ifShow: record.useStatus === '1',
        popConfirm: {
          title: t('appUi.k9cb606b2'),
          confirm: handleNotUse.bind(null, record),
        },
      },
      {
        label: t('appUi.kfc81e222'),
        color: 'error',
        popConfirm: {
          title: t('appUi.k5da9b401'),
          confirm: onDelete.bind(null, record),
        },
      },
    ];
  }

  function getDropDownAction(record): ActionItem[] {
    return [
      { label: t('appUi.k468266d6'), onClick: handleDetail.bind(null, record) },
      { label: t('appUi.kb0465814'), onClick: onSendTest.bind(null, record) },
    ];
  }

  async function handleUse(record) {
    const param = { id: record.id, useStatus: '1' };
    await saveOrUpdate(param, true);
    await reload();
  }

  async function handleNotUse(record) {
    const param = { id: record.id, useStatus: '0' };
    await saveOrUpdate(param, true);
    await reload();
  }

  function handleDetail(record) {
    openModal(true, {
      title: t('appUi.k18505cd1'),
      isUpdate: true,
      showFooter: false,
      record: record,
    });
  }
</script>

<style lang="less">
  @import './template/index';
</style>
