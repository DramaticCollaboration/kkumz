<template>
  <BasicModal
    v-bind="$attrs"
    @register="registerModal"
    :title="isUpdate ? t('appUi.ka07ab67e') : t('appUi.k3257be71')"
    width="980px"
    @ok="handleSubmit"
  >
    <div class="p-4">
      <BasicForm @register="registerForm">
        <template #variablesEditor>
          <div class="w-full">
            <div class="flex justify-between items-center mb-2">
              <span class="font-semibold text-xs text-gray-700">
                {{ t('appUi.k282d17c8') }}{{ variables.length }})
              </span>
              <a-space>
                <a-button size="small" @click="handleExtractVariables">
                  {{ t('appUi.k5f019c74') }}
                </a-button>
                <a-button
                  size="small"
                  type="dashed"
                  @click="
                    variables.push({
                      name: '',
                      label: '',
                      required: true,
                      sampleValue: '',
                    })
                  "
                >
                  {{ t('appUi.k7fff032a') }}
                </a-button>
              </a-space>
            </div>
            <div class="variable-list">
              <div v-for="(v, idx) in variables" :key="idx" class="variable-row">
                <a-input
                  v-model:value="v.name"
                  :placeholder="t('appUi.k9fbc906f')"
                  class="font-mono text-xs"
                  style="width: 26%"
                />
                <a-input
                  v-model:value="v.label"
                  :placeholder="t('appUi.kd382d62a')"
                  style="width: 24%"
                />
                <a-input
                  v-model:value="v.sampleValue"
                  :placeholder="t('appUi.k0b99e62e')"
                  style="flex: 1"
                />
                <a-checkbox v-model:checked="v.required">{{ t('appUi.k5b4a45c2') }}</a-checkbox>
                <a-button danger type="text" size="small" @click="variables.splice(idx, 1)">
                  {{ t('appUi.kfc81e222') }}
                </a-button>
              </div>
            </div>
          </div>
        </template>
      </BasicForm>
    </div>
  </BasicModal>
</template>

<script lang="ts" setup>
  import { ref, computed } from 'vue';
  import { BasicModal, useModalInner } from '/@/components/Modal';
  import { BasicForm, useForm, type FormSchema } from '/@/components/Form';
  import { useMessage } from '/@/hooks/web/useMessage';
  import {
    DEFAULT_APP_CODE,
    saveOrUpdatePrompt,
    SysPromptModel,
    SysPromptVariableItem,
  } from '../prompt.api';
  import { CATEGORY_OPTIONS, parseVariablesSchema } from '../prompt.data';
  import { useI18n } from '/@/hooks/web/useI18n';

  const { t } = useI18n();
  const emit = defineEmits(['success', 'register']);
  const { createMessage } = useMessage();

  const isUpdate = ref(false);
  const currentId = ref<string | undefined>(undefined);
  const currentAppCode = ref<string>(DEFAULT_APP_CODE);
  const variables = ref<SysPromptVariableItem[]>([]);

  const formSchemas = computed<FormSchema[]>(() => [
    {
      field: 'promptCode',
      label: t('appUi.k5bef10a7'),
      component: 'Input',
      required: true,
      colProps: { xs: 24, md: 9 },
      dynamicDisabled: () => isUpdate.value,
      componentProps: {
        placeholder: t('appUi.kd91342a8'),
      },
    },
    {
      field: 'promptName',
      label: t('appUi.kef80204d'),
      component: 'Input',
      required: true,
      colProps: { xs: 24, md: 9 },
      componentProps: {
        placeholder: t('appUi.k8b7d4af0'),
      },
    },
    {
      field: 'category',
      label: t('appUi.k8b1d74f0'),
      component: 'Select',
      required: true,
      defaultValue: 'AGENT',
      colProps: { xs: 24, md: 6 },
      componentProps: {
        options: CATEGORY_OPTIONS,
      },
    },
    {
      field: 'callerClass',
      label: t('appUi.kb52cee49'),
      component: 'Input',
      colProps: { xs: 24, md: 9 },
      componentProps: {
        placeholder: t('appUi.k416a5633'),
      },
    },
    {
      field: 'modelOverride',
      label: t('appUi.kfcd1b545'),
      component: 'Input',
      colProps: { xs: 24, md: 6 },
      componentProps: {
        placeholder: t('appUi.kbeeb044a'),
      },
    },
    {
      field: 'temperature',
      label: t('appUi.k2f90eb14'),
      component: 'InputNumber',
      defaultValue: 0.2,
      colProps: { xs: 24, md: 4 },
      componentProps: {
        min: 0,
        max: 2,
        step: 0.05,
        style: { width: '100%' },
      },
    },
    {
      field: 'status',
      label: t('appUi.k2926977b'),
      component: 'Select',
      defaultValue: 'ACTIVE',
      colProps: { xs: 24, md: 5 },
      componentProps: {
        options: [
          { label: t('appUi.k6a2123a3'), value: 'ACTIVE' },
          { label: t('appUi.kfae2014b'), value: 'INACTIVE' },
        ],
      },
    },
    {
      field: 'description',
      label: t('appUi.k3e794577'),
      component: 'Input',
      colProps: { span: 24 },
      componentProps: {
        placeholder: t('appUi.k14764bee'),
      },
    },
    {
      field: 'systemPrompt',
      label: t('appUi.k58301d13'),
      component: 'InputTextArea',
      required: true,
      colProps: { span: 24 },
      componentProps: {
        rows: 5,
        class: 'font-mono text-xs',
        placeholder: t('appUi.ke9f35cec'),
      },
    },
    {
      field: 'userPromptTemplate',
      label: t('appUi.kea6cdc93'),
      component: 'InputTextArea',
      required: true,
      colProps: { span: 24 },
      componentProps: {
        rows: 6,
        class: 'font-mono text-xs',
        placeholder: t('appUi.k8543df8b'),
      },
    },
    {
      field: 'variablesEditor',
      label: '',
      component: 'Input',
      slot: 'variablesEditor',
      colProps: { xs: 24, md: 14 },
    },
    {
      field: 'outputSchema',
      label: t('appUi.k05e3e2b3'),
      component: 'InputTextArea',
      colProps: { xs: 24, md: 10 },
      componentProps: {
        rows: 5,
        class: 'font-mono text-xs',
        placeholder: t('appUi.k5a1d8d54'),
      },
    },
    {
      field: 'changeReason',
      label: t('appUi.kb4f8f196'),
      component: 'Input',
      ifShow: () => isUpdate.value,
      colProps: { span: 24 },
      componentProps: {
        placeholder: t('appUi.k4f2f2264'),
      },
    },
  ]);

  const [registerForm, { resetFields, setFieldsValue, getFieldsValue, validate }] = useForm({
    layout: 'vertical',
    schemas: formSchemas,
    showActionButtonGroup: false,
    baseRowStyle: { margin: '0' },
  });

  const [registerModal, { setModalProps, closeModal }] = useModalInner(async (data) => {
    setModalProps({ confirmLoading: false });
    await resetFields();
    isUpdate.value = !!data?.isUpdate;
    const record: Partial<SysPromptModel> = data?.record || {};

    currentId.value = record.id;
    currentAppCode.value = record.appCode || DEFAULT_APP_CODE;
    variables.value = parseVariablesSchema(record.variablesSchema || record.variables);

    await setFieldsValue({
      promptCode: record.promptCode || '',
      promptName: record.promptName || '',
      category: record.category || 'AGENT',
      callerClass: record.callerClass || '',
      modelOverride: record.modelOverride || '',
      temperature: record.temperature ?? 0.2,
      status: record.status || 'ACTIVE',
      description: record.description || '',
      systemPrompt: record.systemPrompt || '',
      userPromptTemplate: record.userPromptTemplate || '',
      outputSchema: record.outputSchema || '',
      changeReason: '',
    });
  });

  function handleExtractVariables() {
    const values = getFieldsValue();
    const combined = `${values.systemPrompt || ''}\n${values.userPromptTemplate || ''}`;
    const regex = /\{\{\s*([a-zA-Z0-9_.-]+)\s*\}\}/g;
    const existingNames = new Set(variables.value.map((v) => v.name));
    let match: RegExpExecArray | null;
    let addedCount = 0;
    while ((match = regex.exec(combined)) !== null) {
      const varName = match[1];
      if (varName && !existingNames.has(varName)) {
        existingNames.add(varName);
        variables.value.push({
          name: varName,
          label: varName,
          required: true,
          sampleValue: '',
        });
        addedCount++;
      }
    }
    if (addedCount > 0) {
      createMessage.success(t('appUi.k04a09241', { p0: addedCount }));
    } else {
      createMessage.info(t('appUi.k950601c3'));
    }
  }

  async function handleSubmit() {
    const values = await validate();
    if (
      !String(values.promptCode || '').trim() ||
      !String(values.promptName || '').trim() ||
      !String(values.systemPrompt || '').trim() ||
      !String(values.userPromptTemplate || '').trim()
    ) {
      createMessage.warning(t('appUi.kee2f9efd'));
      return;
    }

    try {
      setModalProps({ confirmLoading: true });
      const cleanVars = variables.value.filter((v) => v.name && v.name.trim());
      const payload: SysPromptModel = {
        id: currentId.value,
        appCode: currentAppCode.value || DEFAULT_APP_CODE,
        promptCode: String(values.promptCode).trim(),
        promptName: String(values.promptName).trim(),
        category: values.category,
        callerClass: values.callerClass ? String(values.callerClass).trim() : undefined,
        systemPrompt: values.systemPrompt,
        userPromptTemplate: values.userPromptTemplate,
        variablesSchema: JSON.stringify(cleanVars),
        variables: cleanVars,
        outputSchema: values.outputSchema ? String(values.outputSchema).trim() : undefined,
        modelOverride: values.modelOverride ? String(values.modelOverride).trim() : undefined,
        temperature: values.temperature ?? 0.2,
        status: values.status || 'ACTIVE',
        description: values.description ? String(values.description).trim() : undefined,
        changeReason: values.changeReason ? String(values.changeReason).trim() : undefined,
      };

      await saveOrUpdatePrompt(payload);
      createMessage.success(t('appUi.k9bfc6b5b'));
      closeModal();
      emit('success');
    } finally {
      setModalProps({ confirmLoading: false });
    }
  }
</script>

<style lang="less" scoped>
  .variable-list {
    display: flex;
    flex-direction: column;
    gap: 8px;
    max-height: 165px;
    overflow-y: auto;
    padding: 8px;
    border: 1px solid #e5e7eb;
    border-radius: 4px;
    background: #fafafa;
  }

  .variable-row {
    display: flex;
    align-items: center;
    gap: 8px;
  }
</style>
