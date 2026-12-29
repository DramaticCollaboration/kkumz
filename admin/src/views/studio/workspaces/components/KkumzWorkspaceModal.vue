<template>
  <BasicModal
    v-bind="$attrs"
    :title="t('harness.kkumzWorkspace.modalTitle')"
    :width="700"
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
import { saveKkumzWorkspace, type KkumzWorkspaceItem } from '/@/api/workspaces.api';
import { useUserStore } from '/@/store/modules/user';

const emit = defineEmits(['success', 'register']);
const { t } = useI18n();
const { createMessage } = useMessage();
const userStore = useUserStore();
const editId = ref<string | undefined>(undefined);

const schemas: FormSchema[] = [
  { field: 'workspaceKey', label: t('harness.kkumzWorkspace.key'), component: 'Input', required: true, colProps: { span: 12 } },
  { field: 'title', label: t('harness.kkumzWorkspace.title'), component: 'Input', required: true, colProps: { span: 12 } },
  { field: 'brandName', label: t('harness.kkumzWorkspace.brandName'), component: 'Input', required: true, colProps: { span: 8 } },
  { field: 'siteType', label: t('harness.kkumzWorkspace.siteType'), component: 'Input', defaultValue: 'COMMERCE', colProps: { span: 8 } },
  { field: 'visibility', label: t('harness.kkumzWorkspace.visibility'), component: 'Input', defaultValue: 'PUBLIC', colProps: { span: 8 } },
  { field: 'designTokensJson', label: t('harness.kkumzWorkspace.designTokensJson'), component: 'Input', defaultValue: '{}', colProps: { span: 12 } },
  { field: 'sectionsSpecJson', label: t('harness.kkumzWorkspace.sectionsSpecJson'), component: 'Input', defaultValue: '[]', colProps: { span: 12 } },
  { field: 'personaMarkdown', label: t('harness.kkumzWorkspace.personaMarkdown'), component: 'InputTextArea', required: true, colProps: { span: 24 }, componentProps: { rows: 5 } },
];

const [registerForm, { resetFields, setFieldsValue, validate }] = useForm({
  labelWidth: 125,
  schemas,
  showActionButtonGroup: false,
});

const [registerModal, { setModalProps, closeModal }] = useModalInner(async (data?: { isUpdate?: boolean; record?: KkumzWorkspaceItem }) => {
  await resetFields();
  editId.value = data?.isUpdate ? data?.record?.id : undefined;
  if (data?.isUpdate && data?.record) {
    await setFieldsValue({
      workspaceKey: data.record.workspace_key,
      title: data.record.title,
      brandName: data.record.brand_name,
      siteType: data.record.site_type,
      visibility: data.record.visibility,
      designTokensJson: data.record.design_tokens_json,
      sectionsSpecJson: data.record.sections_spec_json,
      personaMarkdown: data.record.persona_markdown,
    });
  }
  setModalProps({ confirmLoading: false });
});

async function handleSubmit() {
  const values = await validate();
  setModalProps({ confirmLoading: true });
  try {
    const currentUsername = userStore.getUserInfo?.username || undefined;
    await saveKkumzWorkspace({ ...values, id: editId.value, ownerUser: currentUsername });
    createMessage.success(t('harness.kkumzWorkspace.saveSuccess'));
    closeModal();
    emit('success');
  } finally {
    setModalProps({ confirmLoading: false });
  }
}
</script>
