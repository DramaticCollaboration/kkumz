<template>
  <BasicModal
    v-bind="$attrs"
    :title="t('harness.kkumzWorkspace.shareTitle')"
    :width="660"
    :showOkBtn="false"
    @register="registerModal"
  >
    <div class="p-3 space-y-4">
      <div class="flex items-end gap-2">
        <div class="flex-1">
          <BasicForm @register="registerForm" />
        </div>
        <a-button type="primary" :loading="submitting" @click="handleGrant">
          {{ t('harness.kkumzWorkspace.grantBtn') }}
        </a-button>
      </div>

      <BasicTable @register="registerTable">
        <template #action="{ record }">
          <TableAction
            :actions="[
              {
                label: t('harness.kkumzWorkspace.revokeBtn'),
                color: 'error',
                popConfirm: {
                  title: t('harness.kkumzWorkspace.confirmDelete'),
                  confirm: () => handleRevoke(record.id),
                },
              },
            ]"
          />
        </template>
      </BasicTable>
    </div>
  </BasicModal>
</template>

<script setup lang="ts">
import { ref } from 'vue';
import { BasicModal, useModalInner } from '/@/components/Modal';
import { BasicForm, useForm, type FormSchema } from '/@/components/Form';
import { BasicTable, useTable, TableAction, type BasicColumn } from '/@/components/Table';
import { useMessage } from '/@/hooks/web/useMessage';
import { useI18n } from '/@/hooks/web/useI18n';
import {
  getKkumzWorkspaceShares,
  revokeKkumzWorkspaceShare,
  shareKkumzWorkspace,
  type KkumzWorkspaceItem,
} from '/@/api/workspaces.api';

const emit = defineEmits(['success', 'register']);
const { t } = useI18n();
const { createMessage } = useMessage();
const workspaceId = ref('');
const submitting = ref(false);

const schemas: FormSchema[] = [
  {
    field: 'granteeType',
    label: t('harness.kkumzWorkspace.granteeType'),
    component: 'JDictSelectTag',
    defaultValue: 'USER',
    required: true,
    colProps: { span: 8 },
    componentProps: { dictCode: 'kkumz_workspace_grantee_type', stringToNumber: false },
  },
  { field: 'granteeId', label: t('harness.kkumzWorkspace.granteeId'), component: 'Input', required: true, colProps: { span: 8 } },
  {
    field: 'permission',
    label: t('harness.kkumzWorkspace.permission'),
    component: 'JDictSelectTag',
    defaultValue: 'FORK',
    required: true,
    colProps: { span: 8 },
    componentProps: { dictCode: 'kkumz_workspace_permission', stringToNumber: false },
  },
];

const columns: BasicColumn[] = [
  { title: t('harness.kkumzWorkspace.granteeType'), dataIndex: 'grantee_type', key: 'grantee_type', width: 110 },
  { title: t('harness.kkumzWorkspace.granteeId'), dataIndex: 'grantee_id', key: 'grantee_id', width: 160 },
  { title: t('harness.kkumzWorkspace.permission'), dataIndex: 'permission', key: 'permission', width: 110 },
];

const [registerForm, { resetFields, validate }] = useForm({
  labelWidth: 90,
  schemas,
  showActionButtonGroup: false,
});

const [registerTable, { reload }] = useTable({
  api: async () => {
    if (!workspaceId.value) return [];
    const list = await getKkumzWorkspaceShares(workspaceId.value);
    return Array.isArray(list) ? list : [];
  },
  columns,
  rowKey: 'id',
  bordered: true,
  showIndexColumn: false,
  pagination: false,
  immediate: false,
  actionColumn: {
    width: 90,
    title: t('harness.kkumzWorkspace.actions'),
    dataIndex: 'action',
    slots: { customRender: 'action' },
  },
});

const [registerModal] = useModalInner(async (data?: { record?: KkumzWorkspaceItem }) => {
  await resetFields();
  workspaceId.value = data?.record?.id || '';
  await reload();
});

async function handleGrant() {
  const values = await validate();
  submitting.value = true;
  try {
    await shareKkumzWorkspace(workspaceId.value, values);
    createMessage.success(t('harness.kkumzWorkspace.saveSuccess'));
    await resetFields();
    await reload();
    emit('success');
  } finally {
    submitting.value = false;
  }
}

async function handleRevoke(aclId: string) {
  await revokeKkumzWorkspaceShare(aclId);
  createMessage.success(t('harness.kkumzWorkspace.deleteSuccess'));
  await reload();
  emit('success');
}
</script>
