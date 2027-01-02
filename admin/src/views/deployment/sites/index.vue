<template>
  <PageWrapper dense contentFullHeight :contentBackground="false">
    <BasicTable @register="registerTable">
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'logoSvg'">
          <div
            class="w-24 h-9 rounded border flex items-center justify-center p-1 overflow-hidden mx-auto"
            :class="svgNeedsDarkBackdrop(record.logoSvg) ? 'bg-slate-900 border-slate-700' : 'bg-slate-50 border-slate-200'"
            v-html="sanitizeSvgMarkup(record.logoSvg)"
          ></div>
        </template>
        <template v-else-if="column.key === 'siteSlug'">
          <span class="font-mono text-xs font-bold text-slate-700 dark:text-slate-200">/s/{{ record.siteSlug }}</span>
        </template>
        <template v-else-if="column.key === 'siteType'">
          <Tag>
            {{ record.siteType === 'COMMERCE' ? t('appUi.kfe990b2f') : record.siteType === 'HYBRID' ? t('appUi.k55479f2f') : t('appUi.k59d1dd90') }}
          </Tag>
        </template>
        <template v-else-if="column.key === 'deployMode'">
          <Tag>
            {{ resolveDeployModeLabel(record.deployMode) }} v{{ record.activeVersion }}
          </Tag>
        </template>
        <template v-else-if="column.key === 'customDomain'">
          <div v-if="record.customDomain" class="flex items-center justify-center gap-1 flex-wrap">
            <span class="font-mono text-xs text-slate-700 dark:text-slate-200">{{ record.customDomain }}</span>
            <Tag :color="record.sslStatus === 'ACTIVE' ? 'success' : 'warning'" class="!m-0 !text-[10px]">
              {{ record.sslStatus === 'ACTIVE' ? t('appUi.kzSiteSslActive') : t('appUi.kzSiteDnsPending') }}
            </Tag>
          </div>
          <span v-else class="text-xs text-slate-500 dark:text-slate-400">{{ t('appUi.kzSiteNotConfigured') }}</span>
        </template>
        <template v-else-if="column.key === 'status'">
          <Tag :color="record.status === 'ACTIVE' ? 'success' : 'error'">
            {{ record.status === 'ACTIVE' ? t('appUi.kf567a95a') : t('appUi.k340d4e47') }}
          </Tag>
        </template>
      </template>
      <template #action="{ record }">
        <TableAction
          :actions="[
            {
              label: t('appUi.kzSiteVerifyDomain'),
              icon: 'ant-design:safety-outlined',
              ifShow: () => Boolean(record.customDomain),
              onClick: handleVerifyDomain.bind(null, record),
            },
            {
              label: record.status === 'ACTIVE' ? t('appUi.k825c8915') : t('appUi.k105ee254'),
              icon: record.status === 'ACTIVE' ? 'ant-design:stop-outlined' : 'ant-design:check-circle-outlined',
              color: record.status === 'ACTIVE' ? 'warning' : 'success',
              popConfirm: {
                title: record.status === 'ACTIVE' ? t('appUi.k89d3814a') : t('appUi.k2e5ef435'),
                confirm: handleToggleStatus.bind(null, record),
              },
            },
            {
              label: t('appUi.k31fa871d'),
              icon: 'ant-design:rollback-outlined',
              ifShow: () => record.activeVersion > 1,
              popConfirm: {
                title: t('appUi.k9c88f568'),
                confirm: handleRollback.bind(null, record),
              },
            },
          ]"
        />
      </template>
    </BasicTable>
  </PageWrapper>
</template>

<script lang="ts" setup>
  import { Tag } from 'ant-design-vue';
  import { PageWrapper } from '/@/components/Page';
  import { BasicTable, useTable, TableAction } from '/@/components/Table';
  import { useMessage } from '/@/hooks/web/useMessage';
  import { getAdminSiteList, updateAdminSiteStatus, rollbackAdminSiteRelease, verifyAdminSiteDomain } from '/@/api/kkumz';
  import { sanitizeSvgMarkup, svgNeedsDarkBackdrop } from '/@/utils/sanitizeHtml';
  import { useI18n } from '/@/hooks/web/useI18n';
  const { t } = useI18n();

  function resolveDeployModeLabel(mode?: string): string {
    const normalized = String(mode || '').toUpperCase();
    if (normalized === 'BESPOKE_CODE_RUNTIME') return t('appUi.kzDeployBespokeRuntime');
    if (normalized === 'CUSTOM_BUNDLE') return t('appUi.k8bb944fb');
    return t('appUi.k2f258cb1');
  }

  const { createMessage } = useMessage();

  const [registerTable, { reload }] = useTable({
    title: t('appUi.k21484471'),
    api: getAdminSiteList,
    rowKey: 'id',
    useSearchForm: true,
    showTableSetting: true,
    showIndexColumn: false,
    canResize: false,
    bordered: true,
    scroll: { x: 1280 },
    formConfig: {
      labelWidth: 90,
      schemas: [
        {
          field: 'keyword',
          label: t('appUi.kd64280cb'),
          component: 'Input',
          componentProps: { placeholder: t('appUi.k1b8f7ac0') },
          colProps: { span: 8 },
        },
        {
          field: 'status',
          label: t('appUi.k68d30371'),
          component: 'JDictSelectTag',
          componentProps: {
            dictCode: 'kkumz_site_status',
            placeholder: t('appUi.k934dd25e'),
          },
          colProps: { span: 8 },
        },
      ],
    },
    columns: [
      { title: t('appUi.kd2ba3ac7'), dataIndex: 'logoSvg', key: 'logoSvg', width: 105 },
      { title: t('appUi.ke4171b02'), dataIndex: 'siteName', width: 140, ellipsis: true },
      { title: t('appUi.k3b4a102e'), dataIndex: 'siteSlug', key: 'siteSlug', width: 185 },
      { title: t('appUi.kzSiteDomainSslCol'), dataIndex: 'customDomain', key: 'customDomain', width: 215 },
      { title: t('appUi.k73456d62'), dataIndex: 'siteType', key: 'siteType', width: 155 },
      { title: t('appUi.ka39b046b'), dataIndex: 'deployMode', key: 'deployMode', width: 165 },
      { title: t('appUi.k27b3430a'), dataIndex: 'ownerUsername', width: 100, defaultHidden: true },
      { title: t('appUi.k274b7b80'), dataIndex: 'viewCount', width: 85, defaultHidden: true },
      { title: t('appUi.k224a2886'), dataIndex: 'likeCount', width: 85, defaultHidden: true },
      { title: t('appUi.k2926977b'), dataIndex: 'status', key: 'status', width: 85 },
    ],
    actionColumn: {
      width: 235,
      title: t('appUi.kc29fba5a'),
      dataIndex: 'action',
      slots: { customRender: 'action' },
      fixed: 'right',
    },
  });

  async function handleVerifyDomain(record: Recordable) {
    const res = await verifyAdminSiteDomain(record.siteSlug, record.customDomain);
    if (res?.verified) {
      createMessage.success(res.message || t('appUi.kzSiteDomainVerifiedMsg'));
    } else {
      createMessage.warning(res?.message || t('appUi.kzSiteDnsPropagatingMsg'));
    }
    reload();
  }

  async function handleToggleStatus(record: Recordable) {
    const nextStatus = record.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    await updateAdminSiteStatus(record.id, { status: nextStatus });
    createMessage.success(t('appUi.k6fd4fec1', { p0: nextStatus }));
    reload();
  }

  async function handleRollback(record: Recordable) {
    const targetVersion = Math.max(1, Number(record.activeVersion || 2) - 1);
    await rollbackAdminSiteRelease(record.siteSlug, targetVersion);
    createMessage.success(t('appUi.kcf3d0419', { p0: record.siteName }));
    reload();
  }
</script>
