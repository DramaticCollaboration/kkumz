<template>
  <PageWrapper dense contentFullHeight :contentBackground="false">
    <div class="space-y-3">
      <div class="grid grid-cols-1 sm:grid-cols-4 gap-3">
        <Card size="small" class="!rounded-xl border-slate-200/80 dark:border-slate-700/80">
          <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.kzModAvgHoursTitle') }}</div>
          <div class="text-xl font-extrabold mt-1 tabular-nums" :class="slaSummary.avgHours <= 24 ? 'text-emerald-700 dark:text-emerald-400' : 'text-rose-700 dark:text-rose-400'">
            {{ t('appUi.kzModHoursUnit', { p0: slaSummary.avgHours }) }}
          </div>
          <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">{{ t('appUi.kzModTarget24h') }}</div>
        </Card>
        <Card size="small" class="!rounded-xl border-slate-200/80 dark:border-slate-700/80">
          <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.kzModPendingTitle') }}</div>
          <div class="text-xl font-extrabold mt-1 tabular-nums text-amber-700 dark:text-amber-400">{{ t('appUi.kzModCountUnit', { p0: slaSummary.pendingCount }) }}</div>
          <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">{{ t('appUi.kzModTotalCount', { p0: slaSummary.totalCount }) }}</div>
        </Card>
        <Card size="small" class="!rounded-xl border-slate-200/80 dark:border-slate-700/80">
          <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.kzModOverdueTitle') }}</div>
          <div class="text-xl font-extrabold mt-1 tabular-nums" :class="slaSummary.overdueCount > 0 ? 'text-rose-700 dark:text-rose-400' : 'text-emerald-700 dark:text-emerald-400'">
            {{ t('appUi.kzModCountUnit', { p0: slaSummary.overdueCount }) }}
          </div>
          <div class="text-[11px]" :class="slaSummary.overdueCount > 0 ? 'text-rose-700 dark:text-rose-400 font-semibold' : 'text-slate-500 dark:text-slate-400'">
            {{ slaSummary.overdueCount > 0 ? t('appUi.k348477d0') : t('appUi.kzModSlaHealthy') }}
          </div>
        </Card>
        <Card size="small" class="!rounded-xl border-slate-200/80 dark:border-slate-700/80">
          <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.kzModComplianceTitle') }}</div>
          <div class="text-xl font-extrabold mt-1 tabular-nums text-slate-900 dark:text-slate-100">{{ slaSummary.complianceRate }}%</div>
          <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">{{ t('appUi.kzModComplianceDesc') }}</div>
        </Card>
      </div>

      <BasicTable @register="registerTable">
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'reasonCategory'">
            <Tag color="default">{{ formatReasonCategory(record.reasonCategory) }}</Tag>
          </template>
          <template v-else-if="column.key === 'slaStatus'">
            <Tag :color="getSlaTagColor(record.slaStatus)">
              {{ formatSlaBadge(record) }}
            </Tag>
          </template>
          <template v-else-if="column.key === 'aiTriage'">
            <Tag v-if="record.aiTriage?.severity" :color="getSeverityColor(record.aiTriage.severity)">
              {{ formatSeverityLabel(record.aiTriage.severity) }}
            </Tag>
            <span v-else class="text-xs text-slate-500 dark:text-slate-400">{{ t('appUi.kzModTriagePending') }}</span>
          </template>
          <template v-else-if="column.key === 'status'">
            <Tag :color="record.status === 'PENDING' ? 'warning' : record.status === 'RESOLVED' ? 'success' : 'default'">
              {{ record.status === 'PENDING' ? t('appUi.k5270f81b') : record.status === 'RESOLVED' ? t('appUi.k18dd1c90') : t('appUi.kd747407a') }}
            </Tag>
          </template>
        </template>
        <template #action="{ record }">
          <TableAction
            :actions="[
              {
                label: t('appUi.k330fe5b5'),
                icon: 'ant-design:audit-outlined',
                onClick: handleResolve.bind(null, record),
              },
            ]"
          />
        </template>
      </BasicTable>
    </div>
    <ModerationResolveModal @register="registerModal" @success="handleResolved" />
  </PageWrapper>
</template>

<script lang="ts" setup>
  import { ref, onMounted } from 'vue';
  import { Card, Tag } from 'ant-design-vue';
  import { PageWrapper } from '/@/components/Page';
  import { BasicTable, useTable, TableAction } from '/@/components/Table';
  import { useModal } from '/@/components/Modal';
  import { initDictOptions } from '/@/utils/dict';
  import { getAdminModerationList, getDashboardSummary } from '/@/api/kkumz';
  import ModerationResolveModal from './components/ModerationResolveModal.vue';
  import { useI18n } from '/@/hooks/web/useI18n';
  const { t } = useI18n();

  const [registerModal, { openModal }] = useModal();
  const reasonDictMap = ref<Record<string, string>>({});
  const severityDictMap = ref<Record<string, string>>({});
  const slaSummary = ref({
    avgHours: 0,
    pendingCount: 0,
    totalCount: 0,
    overdueCount: 0,
    complianceRate: 100,
  });

  const SEVERITY_COLORS: Record<string, string> = {
    CRITICAL: 'error',
    HIGH: 'volcano',
    MEDIUM: 'warning',
    LOW: 'default',
  };

  const SLA_COLORS: Record<string, string> = {
    BREACHED: 'error',
    AT_RISK: 'warning',
    ON_TRACK: 'processing',
    COMPLETED_ON_TIME: 'success',
    COMPLETED_LATE: 'default',
  };

  function formatReasonCategory(code?: string) {
    const key = String(code || '').toUpperCase();
    return reasonDictMap.value[key] || code || '-';
  }

  function getSeverityColor(sev?: string) {
    return SEVERITY_COLORS[String(sev || '').toUpperCase()] || 'default';
  }

  function formatSeverityLabel(sev?: string) {
    const key = String(sev || '').toUpperCase();
    return severityDictMap.value[key] || sev || '-';
  }

  function getSlaTagColor(slaStatus?: string) {
    return SLA_COLORS[String(slaStatus || '').toUpperCase()] || 'default';
  }

  function formatSlaBadge(record: Recordable) {
    const status = String(record.slaStatus || '').toUpperCase();
    const elapsed = Number(record.elapsedHours ?? 0);
    const remaining = Number(record.remainingSlaHours ?? 24);
    if (status === 'BREACHED') return t('appUi.kzModSlaBreached', { p0: Math.abs(remaining).toFixed(1) });
    if (status === 'AT_RISK') return t('appUi.kzModSlaAtRisk', { p0: Math.max(0, remaining).toFixed(1) });
    if (status === 'ON_TRACK') return t('appUi.kzModSlaOnTrack', { p0: Math.max(0, remaining).toFixed(1) });
    if (status === 'COMPLETED_ON_TIME') return t('appUi.kzModSlaOnTime', { p0: elapsed.toFixed(1) });
    if (status === 'COMPLETED_LATE') return t('appUi.kzModSlaLate', { p0: elapsed.toFixed(1) });
    return `${elapsed.toFixed(1)}h`;
  }

  async function loadMetadata() {
    try {
      const [dictItems, severityItems, s] = await Promise.all([
        initDictOptions('kkumz_report_reason'),
        initDictOptions('kkumz_triage_severity'),
        getDashboardSummary(),
      ]);
      if (Array.isArray(dictItems)) {
        const next: Record<string, string> = {};
        for (const it of dictItems) {
          const val = String(it.value || it.itemValue || '').toUpperCase();
          const txt = String(it.text || it.label || it.itemText || val);
          if (val) next[val] = txt;
        }
        reasonDictMap.value = next;
      }
      if (Array.isArray(severityItems)) {
        const nextSev: Record<string, string> = {};
        for (const it of severityItems) {
          const val = String(it.value || it.itemValue || '').toUpperCase();
          const txt = String(it.text || it.label || it.itemText || val);
          if (val) nextSev[val] = txt;
        }
        severityDictMap.value = nextSev;
      }
      if (s) {
        slaSummary.value = {
          avgHours: Number(s.avgModerationSlaHours ?? 0),
          pendingCount: Number(s.pendingReports ?? 0),
          totalCount: Number(s.totalReports ?? 0),
          overdueCount: Number(s.overduePendingReports ?? 0),
          complianceRate: Number(s.slaComplianceRate ?? 100),
        };
      }
    } catch {
      // ignore metadata fallback error
    }
  }

  const [registerTable, { reload }] = useTable({
    title: t('appUi.k6e0bbb84'),
    api: getAdminModerationList,
    rowKey: 'id',
    useSearchForm: true,
    showTableSetting: true,
    showIndexColumn: false,
    bordered: true,
    scroll: { x: 1020 },
    formConfig: {
      labelWidth: 90,
      schemas: [
        {
          field: 'status',
          label: t('appUi.kf845e3fb'),
          component: 'JDictSelectTag',
          componentProps: {
            dictCode: 'kkumz_moderation_status',
            placeholder: t('appUi.k934dd25e'),
          },
          colProps: { span: 8 },
        },
      ],
    },
    columns: [
      { title: t('appUi.kb8bb19d8'), dataIndex: 'id', width: 105, ellipsis: true },
      { title: t('appUi.k55e1d4c0'), dataIndex: 'siteName', width: 115, ellipsis: true },
      { title: t('appUi.k40c5662e'), dataIndex: 'siteSlug', width: 110, defaultHidden: true },
      { title: t('appUi.k95baa4f6'), dataIndex: 'reasonCategory', key: 'reasonCategory', width: 120 },
      { title: t('appUi.kbcd6a5b7'), dataIndex: 'reasonDetail', width: 185, ellipsis: true },
      { title: t('appUi.kzModSlaTimerCol'), dataIndex: 'slaStatus', key: 'slaStatus', width: 102 },
      { title: t('appUi.kzModAiTriageCol'), dataIndex: 'aiTriage', key: 'aiTriage', width: 84 },
      { title: t('appUi.k4f5f63a0'), dataIndex: 'reporterUsername', width: 105, ellipsis: true },
      { title: t('appUi.k2926977b'), dataIndex: 'status', key: 'status', width: 92 },
      { title: t('appUi.k9240fc60'), dataIndex: 'actionTaken', width: 180, defaultHidden: true },
      { title: t('appUi.kefe20c17'), dataIndex: 'createdAt', width: 150, defaultHidden: true },
    ],
    actionColumn: {
      width: 105,
      title: t('appUi.k7e8360b9'),
      dataIndex: 'action',
      slots: { customRender: 'action' },
      fixed: 'right',
    },
  });

  function handleResolve(record: Recordable) {
    openModal(true, {
      record: {
        ...record,
        reasonCategoryLabel: formatReasonCategory(record.reasonCategory),
      },
    });
  }

  function handleResolved() {
    reload();
    loadMetadata();
  }

  onMounted(() => {
    loadMetadata();
  });
</script>
