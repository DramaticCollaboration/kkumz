<template>
  <BasicModal
    v-bind="$attrs"
    :title="t('harness.kkumzWorkspace.forkTitle')"
    :width="540"
    @register="registerModal"
    @ok="handleSubmit"
  >
    <div class="p-3">
      <BasicForm @register="registerForm" />
    </div>
  </BasicModal>
</template>

<script setup lang="ts">
import { ref } from 'vue';
import { BasicModal, useModalInner } from '/@/components/Modal';
import { BasicForm, useForm, type FormSchema } from '/@/components/Form';
import { useMessage } from '/@/hooks/web/useMessage';
import { useI18n } from '/@/hooks/web/useI18n';
import { forkKkumzWorkspace, type KkumzWorkspaceItem } from '/@/api/workspaces.api';

const emit = defineEmits(['success', 'register']);
const { t } = useI18n();
const { createMessage } = useMessage();
const sourceId = ref('');

const schemas: FormSchema[] = [
  { field: 'newTitle', label: t('harness.kkumzWorkspace.newTitle'), component: 'Input', required: true, colProps: { span: 24 } },
  { field: 'newBrandName', label: t('harness.kkumzWorkspace.newBrandName'), component: 'Input', required: true, colProps: { span: 24 } },
  { field: 'forkedBy', label: t('harness.kkumzWorkspace.forkedBy'), component: 'Input', defaultValue: 'creator', required: true, colProps: { span: 24 } },
];

const [registerForm, { resetFields, setFieldsValue, validate }] = useForm({
  labelWidth: 120,
  schemas,
  showActionButtonGroup: false,
});

const [registerModal, { setModalProps, closeModal }] = useModalInner(async (data?: { record?: KkumzWorkspaceItem }) => {
  await resetFields();
  sourceId.value = data?.record?.id || '';
  if (data?.record) {
    await setFieldsValue({
      newTitle: `${data.record.title} (Fork)`,
      newBrandName: data.record.brand_name,
      forkedBy: 'creator',
    });
  }
  setModalProps({ confirmLoading: false });
});

async function handleSubmit() {
  const values = await validate();
  setModalProps({ confirmLoading: true });
  try {
    await forkKkumzWorkspace(sourceId.value, values);
    createMessage.success(t('harness.kkumzWorkspace.actionSuccess'));
    closeModal();
    emit('success');
  } finally {
    setModalProps({ confirmLoading: false });
  }
}
</script>
