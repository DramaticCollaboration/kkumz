<template>
  <BasicModal
    v-bind="$attrs"
    @register="registerModal"
    :title="t('appUi.k96bef73f')"
    :width="640"
    @ok="handleSubmit"
  >
    <div class="p-4 space-y-4">
      <div
        v-if="currentRecord"
        class="p-3 rounded-xl bg-slate-50 dark:bg-slate-800/80 border border-slate-200 dark:border-slate-700 text-xs space-y-1.5"
      >
        <div class="flex flex-wrap items-center justify-between gap-2">
          <span class="font-bold text-slate-800 dark:text-slate-100">{{ t('appUi.kzModSlaElapsed', { p0: Number(currentRecord.elapsedHours ?? 0).toFixed(1) }) }}</span>
          <Tag :color="currentRecord.slaOverdue ? 'error' : 'processing'" class="!m-0">
            {{ currentRecord.slaOverdue ? t('appUi.kzModSlaOver24h') : t('appUi.kzModSlaRemainingHours', { p0: Math.max(0, Number(currentRecord.remainingSlaHours ?? 24)).toFixed(1) }) }}
          </Tag>
        </div>
        <div v-if="currentRecord.aiTriage" class="pt-1.5 border-t border-slate-200/80 dark:border-slate-700 space-y-1">
          <div class="flex flex-wrap items-center gap-2">
            <span class="font-bold text-indigo-700 dark:text-indigo-300">{{ t('appUi.kzModAiTriageAdvice') }}</span>
            <Tag color="warning" class="!m-0">{{ formatSeverityLabel(currentRecord.aiTriage.severity) }}</Tag>
            <Tag color="blue" class="!m-0">{{ t('appUi.kzModAiRecommended', { p0: formatRecommendedAction(currentRecord.aiTriage.recommendedAction) }) }}</Tag>
            <span v-if="currentRecord.aiTriage.confidence != null" class="text-slate-600 dark:text-slate-300">
              {{ t('appUi.kzModAiConfidence', { p0: Math.round(Number(currentRecord.aiTriage.confidence) * 100) }) }}
            </span>
          </div>
          <p v-if="currentRecord.aiTriage.rationale" class="text-slate-600 dark:text-slate-300 m-0 leading-relaxed">
            {{ currentRecord.aiTriage.rationale }}
          </p>
        </div>
      </div>

      <BasicForm @register="registerForm" />
    </div>
  </BasicModal>
</template>

<script lang="ts" setup>
  import { ref, onMounted } from 'vue';
  import { Tag } from 'ant-design-vue';
  import { BasicModal, useModalInner } from '/@/components/Modal';
  import { BasicForm, useForm } from '/@/components/Form';
  import { initDictOptions } from '/@/utils/dict';
  import { resolveModerationReport } from '/@/api/kkumz';
  import { useUserStore } from '/@/store/modules/user';
  import { useI18n } from '/@/hooks/web/useI18n';
  const { t } = useI18n();

  const emit = defineEmits(['success', 'register']);
  const userStore = useUserStore();
  const reportId = ref('');
  const currentRecord = ref<Recordable | null>(null);
  const severityDictMap = ref<Record<string, string>>({});
  const actionDictMap = ref<Record<string, string>>({});

  async function loadTriageDicts() {
    try {
      const [sevItems, actItems] = await Promise.all([
        initDictOptions('kkumz_triage_severity'),
        initDictOptions('kkumz_triage_action'),
      ]);
      if (Array.isArray(sevItems)) {
        const next: Record<string, string> = {};
        for (const it of sevItems) {
          const val = String(it.value || it.itemValue || '').toUpperCase();
          const txt = String(it.text || it.label || it.itemText || val);
          if (val) next[val] = txt;
        }
        severityDictMap.value = next;
      }
      if (Array.isArray(actItems)) {
        const next: Record<string, string> = {};
        for (const it of actItems) {
          const val = String(it.value || it.itemValue || '').toUpperCase();
          const txt = String(it.text || it.label || it.itemText || val);
          if (val) next[val] = txt;
        }
        actionDictMap.value = next;
      }
    } catch {
      // ignore dictionary load fallback
    }
  }

  onMounted(() => {
    loadTriageDicts();
  });

  function formatSeverityLabel(sev?: string) {
    const key = String(sev || '').toUpperCase();
    return severityDictMap.value[key] || sev || '-';
  }

  function formatRecommendedAction(act?: string) {
    const key = String(act || '').toUpperCase();
    return actionDictMap.value[key] || act || '-';
  }

  const [registerForm, { resetFields, setFieldsValue, validate }] = useForm({
    labelWidth: 120,
    showActionButtonGroup: false,
    schemas: [
      {
        field: 'siteName',
        label: t('appUi.k32e52cff'),
        component: 'Input',
        dynamicDisabled: true,
        colProps: { span: 12 },
      },
      {
        field: 'reasonCategory',
        label: t('appUi.k02848934'),
        component: 'Input',
        dynamicDisabled: true,
        colProps: { span: 12 },
      },
      {
        field: 'reasonDetail',
        label: t('appUi.kfe5807da'),
        component: 'InputTextArea',
        dynamicDisabled: true,
        componentProps: { rows: 2 },
        colProps: { span: 24 },
      },
      {
        field: 'status',
        label: t('appUi.k2bb9a21b'),
        component: 'JDictSelectTag',
        required: true,
        defaultValue: 'RESOLVED',
        componentProps: {
          dictCode: 'kkumz_moderation_status',
          showChooseOption: false,
        },
        colProps: { span: 12 },
      },
      {
        field: 'suspendSite',
        label: t('appUi.k4baa960e'),
        component: 'Switch',
        defaultValue: false,
        colProps: { span: 12 },
      },
      {
        field: 'actionTaken',
        label: t('appUi.k0bc9e520'),
        component: 'InputTextArea',
        required: true,
        componentProps: { rows: 3, placeholder: t('appUi.k13bc8746') },
        colProps: { span: 24 },
      },
    ],
  });

  const [registerModal, { setModalProps, closeModal }] = useModalInner((data) => {
    resetFields();
    if (data?.record) {
      currentRecord.value = data.record;
      reportId.value = data.record.id;
      setFieldsValue({
        siteName: data.record.siteName || data.record.siteSlug,
        reasonCategory: data.record.reasonCategoryLabel || data.record.reasonCategory,
        reasonDetail: data.record.reasonDetail,
        status: data.record.status === 'PENDING' ? 'RESOLVED' : data.record.status,
        actionTaken: data.record.actionTaken || '',
        suspendSite: false,
      });
    } else {
      currentRecord.value = null;
    }
  });

  async function handleSubmit() {
    const values = await validate();
    setModalProps({ confirmLoading: true });
    try {
      await resolveModerationReport(reportId.value, {
        status: values.status,
        actionTaken: values.actionTaken,
        suspendSite: !!values.suspendSite,
        moderatorUsername: userStore.getUserInfo?.username || '',
      });
      closeModal();
      emit('success');
    } finally {
      setModalProps({ confirmLoading: false });
    }
  }
</script>
