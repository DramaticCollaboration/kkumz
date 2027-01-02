<template>
  <PageWrapper dense contentFullHeight :contentBackground="false">
    <div class="space-y-4">
      <!-- 1. 핵심 KPI 요약 카드 6종 -->
      <div class="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-3.5">
        <Card
          size="small"
          :loading="loading"
          class="!rounded-xl shadow-xs hover:shadow-md transition-shadow cursor-pointer border-slate-200/80 dark:border-slate-700/80"
          @click="go('/studio/ideas')"
        >
          <div class="flex items-start justify-between">
            <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.k81421d37') }}</div>
            <div class="w-7 h-7 rounded-lg bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 flex items-center justify-center">
              <Icon icon="ant-design:bulb-outlined" :size="16" />
            </div>
          </div>
          <div class="text-2xl font-extrabold text-slate-900 dark:text-slate-100 mt-1.5 tabular-nums">
            {{ kpi.totalIdeas }}{{ t('appUi.kd202b4d7') }}
          </div>
          <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-1 flex items-center justify-between gap-1">
            <span>{{ t('appUi.kf9344d9d') }} {{ kpi.publishedIdeas }}{{ t('appUi.kd202b4d7') }}</span>
            <span class="text-slate-400">{{ t('appUi.kf57ae64f') }} {{ kpi.specCount }}{{ t('appUi.k593f8a81') }}</span>
          </div>
        </Card>

        <Card
          size="small"
          :loading="loading"
          class="!rounded-xl shadow-xs hover:shadow-md transition-shadow cursor-pointer border-slate-200/80 dark:border-slate-700/80"
          @click="go('/deployment/sites')"
        >
          <div class="flex items-start justify-between">
            <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.k43010a10') }}</div>
            <div class="w-7 h-7 rounded-lg bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 flex items-center justify-center">
              <Icon icon="ant-design:global-outlined" :size="16" />
            </div>
          </div>
          <div class="text-2xl font-extrabold text-slate-900 dark:text-slate-100 mt-1.5 tabular-nums">
            {{ kpi.activeSites }} / {{ kpi.totalSites }}{{ t('appUi.k11600c9a') }}
          </div>
          <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-1 flex items-center justify-between gap-1">
            <span>{{ t('appUi.k72d116b0') }} {{ kpi.totalViews.toLocaleString() }}{{ t('appUi.k2fc05c02') }}</span>
            <span class="text-slate-400">{{ t('appUi.k224a2886') }} {{ kpi.totalLikes.toLocaleString() }}{{ t('appUi.k11600c9a') }}</span>
          </div>
        </Card>

        <Card
          size="small"
          :loading="loading"
          class="!rounded-xl shadow-xs hover:shadow-md transition-shadow cursor-pointer border-slate-200/80 dark:border-slate-700/80"
          @click="go('/deployment/builds')"
        >
          <div class="flex items-start justify-between">
            <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.kzDashFirstBuildRate') }}</div>
            <div class="w-7 h-7 rounded-lg bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 flex items-center justify-center">
              <Icon icon="ant-design:code-outlined" :size="16" />
            </div>
          </div>
          <div class="text-2xl font-extrabold text-slate-900 dark:text-slate-100 mt-1.5 tabular-nums">
            {{ kpi.buildSuccessRate }}%
          </div>
          <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-1 flex items-center justify-between gap-1 whitespace-nowrap">
            <span>{{ t('appUi.k23b64411') }} {{ kpi.successBuilds }}/{{ kpi.totalBuilds }}{{ t('appUi.k2fc05c02') }}</span>
            <span class="text-emerald-700 dark:text-emerald-400 font-semibold">{{ t('appUi.kzDashFinalRate', { p0: kpi.finalBuildSuccessRate }) }}</span>
          </div>
        </Card>

        <Card
          size="small"
          :loading="loading"
          class="!rounded-xl shadow-xs hover:shadow-md transition-shadow cursor-pointer border-slate-200/80 dark:border-slate-700/80"
          @click="go('/community/projects')"
        >
          <div class="flex items-start justify-between">
            <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.ka2ca4690') }}</div>
            <div class="w-7 h-7 rounded-lg bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 flex items-center justify-center">
              <Icon icon="ant-design:team-outlined" :size="16" />
            </div>
          </div>
          <div class="text-2xl font-extrabold text-slate-900 dark:text-slate-100 mt-1.5 tabular-nums">
            {{ kpi.openRecruits }}{{ t('appUi.k11600c9a') }}
          </div>
          <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-1 flex items-center justify-between gap-1">
            <span>{{ t('appUi.kf1886487') }} {{ kpi.activeTeamMembers }}{{ t('appUi.k5a62fd50') }}</span>
            <span class="text-slate-400">{{ t('appUi.k8155dc46') }} {{ kpi.pendingApplicants }}{{ t('appUi.k5a62fd50') }}</span>
          </div>
        </Card>

        <Card
          size="small"
          :loading="loading"
          class="!rounded-xl shadow-xs hover:shadow-md transition-shadow cursor-pointer border-slate-200/80 dark:border-slate-700/80"
          @click="go('/studio/prompts')"
        >
          <div class="flex items-start justify-between">
            <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.kdcdfb154') }}</div>
            <div class="w-7 h-7 rounded-lg bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 flex items-center justify-center">
              <Icon icon="ant-design:thunderbolt-outlined" :size="16" />
            </div>
          </div>
          <div class="text-2xl font-extrabold text-slate-900 dark:text-slate-100 mt-1.5 tabular-nums">
            {{ kpi.totalAiPromptCalls.toLocaleString() }}{{ t('appUi.kd202b4d7') }}
          </div>
          <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-1 flex flex-wrap items-center gap-x-1.5 gap-y-0.5 leading-snug">
            <span>{{ t('appUi.kc03dab82') }} {{ kpi.namingCount }}</span>
            <span>·</span>
            <span>{{ t('appUi.kzDashLogoLabel') }} {{ kpi.logoCount }}</span>
            <span>·</span>
            <span>{{ t('appUi.k86f31e80') }} {{ kpi.specCount }}</span>
            <span>·</span>
            <span>{{ t('appUi.kzDashPatchLabel') }} {{ kpi.aiHealedBuilds }}</span>
          </div>
        </Card>

        <Card
          size="small"
          :loading="loading"
          class="!rounded-xl shadow-xs hover:shadow-md transition-shadow cursor-pointer border-slate-200/80 dark:border-slate-700/80"
          @click="go('/community/moderation')"
        >
          <div class="flex items-start justify-between">
            <div class="text-xs text-slate-500 dark:text-slate-400 font-semibold">{{ t('appUi.k8bc10015') }}</div>
            <div
              class="w-7 h-7 rounded-lg flex items-center justify-center"
              :class="kpi.pendingReports > 0 ? 'bg-rose-50 dark:bg-rose-950/60 text-rose-600 dark:text-rose-400' : 'bg-slate-100 dark:bg-slate-800 text-slate-500 dark:text-slate-300'"
            >
              <Icon icon="ant-design:safety-certificate-outlined" :size="16" />
            </div>
          </div>
          <div
            class="text-2xl font-extrabold mt-1.5 tabular-nums"
            :class="kpi.pendingReports > 0 ? 'text-rose-600 dark:text-rose-400' : 'text-slate-700 dark:text-slate-200'"
          >
            {{ kpi.pendingReports }}{{ t('appUi.kd202b4d7') }}
          </div>
          <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-1 flex items-center justify-between gap-1">
            <span>{{ t('appUi.k620e6a6f') }} {{ kpi.totalReports }}{{ t('appUi.kd202b4d7') }}</span>
            <span :class="kpi.overduePendingReports > 0 || kpi.pendingReports > 0 ? 'text-rose-700 dark:text-rose-400 font-semibold' : 'text-slate-500 dark:text-slate-400'">
              {{ kpi.overduePendingReports > 0 ? t('appUi.kzDashSlaOverdueCount', { p0: kpi.overduePendingReports }) : kpi.pendingReports > 0 ? t('appUi.k348477d0') : t('appUi.k98b3a353') }}
            </span>
          </div>
        </Card>
      </div>

      <!-- 1-B. 5대 핵심 정량 KPI 목표 달성 현황 (풀폭 12컬럼) -->
      <Card :title="t('appUi.kzDashBenchmarkTitle')" size="small" :loading="loading" class="!rounded-xl shadow-xs">
        <div class="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 xl:grid-cols-5 gap-3.5 py-1">
          <div
            v-for="item in benchmarkKpis"
            :key="item.key"
            class="p-3.5 rounded-xl border bg-slate-50/70 dark:bg-slate-800/70 flex flex-col justify-between gap-2 cursor-pointer hover:border-indigo-300 dark:hover:border-indigo-500 transition-colors"
            :class="item.met ? 'border-emerald-200/80 dark:border-emerald-800/70' : 'border-amber-200/90 dark:border-amber-700/70'"
            @click="go(item.route)"
          >
            <div class="flex items-center justify-between gap-2">
              <span class="text-xs font-bold text-slate-700 dark:text-slate-200 whitespace-nowrap">{{ item.label }}</span>
              <Tag :color="item.met ? 'success' : 'warning'" class="!m-0 !text-[10px] !px-1.5 shrink-0">
                {{ item.met ? t('appUi.kzDashMet') : t('appUi.kzDashNeedsImprove') }}
              </Tag>
            </div>
            <div class="text-2xl font-extrabold text-slate-900 dark:text-slate-100 tabular-nums">{{ item.displayValue }}</div>
            <Progress
              :percent="item.progressPercent"
              :show-info="false"
              :stroke-color="item.met ? '#10b981' : '#f59e0b'"
              size="small"
            />
            <div class="text-[11px] text-slate-500 dark:text-slate-400 flex flex-wrap items-center justify-between gap-x-2 gap-y-0.5 min-w-0">
              <span class="whitespace-nowrap">{{ t('appUi.kzDashTargetPrefix') }} {{ item.targetLabel }}</span>
              <span class="text-slate-500 dark:text-slate-400 truncate max-w-full" :title="item.subText">{{ item.subText }}</span>
            </div>
          </div>
        </div>
      </Card>

      <!-- 2. 스튜디오 6단계 전환 퍼널 & 사이트 유형별 분포 -->
      <div class="grid grid-cols-1 lg:grid-cols-12 gap-4">
        <Card :title="t('appUi.kzDashFunnelTitle')" size="small" :loading="loading" class="lg:col-span-6 !rounded-xl shadow-xs">
          <div class="space-y-2.5 py-1">
            <div v-for="stepItem in studioFunnelItems" :key="stepItem.step" class="space-y-0.5">
              <div class="flex items-center justify-between text-xs">
                <span class="font-semibold text-slate-700 dark:text-slate-200">{{ t('appUi.kzDashStepLabel', { p0: stepItem.step, p1: stepItem.label }) }}</span>
                <span class="font-mono font-bold text-slate-800 dark:text-slate-100">{{ t('appUi.kzDashCountRate', { p0: stepItem.count, p1: stepItem.rate }) }}</span>
              </div>
              <Progress
                :percent="Math.min(100, Math.round(stepItem.rate))"
                :show-info="false"
                stroke-color="#4f46e5"
                size="small"
              />
            </div>
            <div v-if="!studioFunnelItems.length" class="py-6 text-center text-xs text-slate-400">
              {{ t('appUi.kzDashNoFunnelData') }}
            </div>
          </div>
        </Card>

        <Card :title="t('appUi.k5296b333')" size="small" :loading="loading" class="lg:col-span-6 !rounded-xl shadow-xs">
          <div class="space-y-3.5 py-1">
            <div v-for="item in siteTypeItems" :key="item.siteType" class="space-y-1">
              <div class="flex items-center justify-between text-xs">
                <div class="flex items-center gap-1.5">
                  <span class="w-2 h-2 rounded-full" :style="{ backgroundColor: getSiteTypeColor(item.siteType) }"></span>
                  <span class="font-semibold text-slate-700 dark:text-slate-200">{{ formatSiteType(item.siteType) }}</span>
                </div>
                <div class="flex items-center gap-2">
                  <span class="text-[11px] text-slate-400 font-mono">
                    {{ t('appUi.k72d116b0') }} {{ (item.totalViews || 0).toLocaleString() }}
                  </span>
                  <span class="text-slate-700 dark:text-slate-200 font-bold font-mono tabular-nums">
                    {{ item.count }}{{ t('appUi.k6b89e930') }}{{ calcPercent(item.count, Number(summary.totalSites || 1)) }}%)
                  </span>
                </div>
              </div>
              <Progress
                :percent="calcPercent(item.count, Number(summary.totalSites || 1))"
                :show-info="false"
                :stroke-color="getSiteTypeColor(item.siteType)"
                size="small"
              />
            </div>

            <div v-if="!siteTypeItems.length" class="py-6 text-center text-xs text-slate-400">
              {{ t('appUi.kedeee123') }}
            </div>

            <div v-if="deployModeItems.length" class="pt-2 border-t border-slate-100 dark:border-slate-700/70">
              <div class="text-[11px] font-semibold text-slate-500 dark:text-slate-400 mb-2">{{ t('appUi.ke66f43af') }}</div>
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-2">
                <div
                  v-for="mode in deployModeItems"
                  :key="mode.deployMode"
                  class="px-2.5 py-2 rounded-lg bg-slate-50 dark:bg-slate-800/80 border border-slate-200/70 dark:border-slate-700 flex items-center justify-between"
                >
                  <span class="text-xs font-medium text-slate-700 dark:text-slate-200">{{ formatDeployMode(mode.deployMode) }}</span>
                  <span class="text-xs font-bold font-mono text-slate-900 dark:text-slate-100">{{ mode.count }}{{ t('appUi.k11600c9a') }}</span>
                </div>
              </div>
            </div>

            <Divider class="!my-2.5" />
            <div class="flex flex-wrap gap-1.5">
              <a-button type="primary" size="small" @click="go('/studio/ideas')">{{ t('appUi.kdf4dd5ce') }}</a-button>
              <a-button size="small" @click="go('/deployment/sites')">{{ t('appUi.k924f4f05') }}</a-button>
              <a-button size="small" @click="go('/deployment/builds')">{{ t('appUi.k811cbeae') }}</a-button>
              <a-button size="small" @click="go('/community/moderation')">{{ t('appUi.k552ec5a5') }}</a-button>
            </div>
          </div>
        </Card>
      </div>

      <!-- 3. 최근 빌드 파이프라인 & 최근 모더레이션 신고 큐 -->
      <div class="grid grid-cols-1 lg:grid-cols-12 gap-4">
        <Card :title="t('appUi.k60692508')" size="small" :loading="loading" class="lg:col-span-6 !rounded-xl shadow-xs">
          <template #extra>
            <a-button type="link" size="small" class="!px-0" @click="go('/deployment/builds')">{{ t('appUi.k00d809f7') }}</a-button>
          </template>
          <div v-if="buildItems.length" class="divide-y divide-slate-100 dark:divide-slate-700/70">
            <div
              v-for="job in buildItems"
              :key="job.id"
              class="py-2.5 flex items-center justify-between gap-2 hover:bg-slate-50/70 dark:hover:bg-slate-800/60 px-1 rounded transition-colors"
            >
              <div class="min-w-0 flex-1">
                <div class="flex items-center gap-1.5 flex-wrap">
                  <Tag :color="job.status === 'SUCCESS' ? 'green' : job.status === 'FAILED' ? 'red' : 'blue'" class="!m-0">
                    {{ formatBuildStatus(job.status) }}
                  </Tag>
                  <span class="text-xs font-bold text-slate-800 dark:text-slate-100 truncate">{{ job.siteName || job.siteSlug }}</span>
                  <span class="text-[11px] font-mono text-slate-700 dark:text-slate-300 font-semibold">v{{ job.versionNo || 1 }}</span>
                  <Tag v-if="job.aiPatchApplied" color="default" class="!m-0 !text-[10px]">{{ t('appUi.k1380f27e') }}</Tag>
                </div>
                <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-1 flex items-center gap-1.5 truncate">
                  <span>{{ formatJobType(job.jobType) }}</span>
                  <span>·</span>
                  <span>{{ formatDeployMode(job.deployMode) }}</span>
                  <span>·</span>
                  <span class="font-mono">{{ (job.durationMs || 0).toLocaleString() }}ms</span>
                </div>
              </div>
              <div class="text-right shrink-0">
                <div class="text-[11px] font-mono text-slate-400">{{ formatShortTime(job.startedAt) }}</div>
                <div class="text-[10px] text-slate-400 mt-0.5">@{{ job.triggeredBy || 'admin' }}</div>
              </div>
            </div>
          </div>
          <div v-else class="py-10 text-center text-xs text-slate-400">
            {{ t('appUi.k90cc4e33') }}
          </div>
        </Card>

        <Card :title="t('appUi.ke10285f4')" size="small" :loading="loading" class="lg:col-span-6 !rounded-xl shadow-xs">
          <template #extra>
            <a-button type="link" size="small" class="!px-0" @click="go('/community/moderation')">{{ t('appUi.kdee3973d') }}</a-button>
          </template>
          <div v-if="reportItems.length" class="divide-y divide-slate-100 dark:divide-slate-700/70">
            <div
              v-for="rep in reportItems"
              :key="rep.id"
              class="py-2.5 flex items-center justify-between gap-2 hover:bg-slate-50/70 dark:hover:bg-slate-800/60 px-1 rounded transition-colors"
            >
              <div class="min-w-0 flex-1">
                <div class="flex items-center gap-1.5 flex-wrap">
                  <Tag
                    :color="rep.status === 'PENDING' ? 'orange' : rep.status === 'RESOLVED' ? 'green' : 'default'"
                    class="!m-0"
                  >
                    {{ formatReportStatus(rep.status) }}
                  </Tag>
                  <span class="text-xs font-bold text-slate-800 dark:text-slate-100 truncate">{{ rep.siteName || rep.targetId }}</span>
                  <Tag color="default" class="!m-0">{{ formatReasonCategory(rep.reasonCategory) }}</Tag>
                </div>
                <div class="text-[11px] text-slate-500 dark:text-slate-400 mt-1 truncate">
                  {{ rep.reasonDetail }}
                </div>
                <div class="text-[10px] text-slate-400 mt-0.5 flex items-center gap-2">
                  <span>{{ t('appUi.k786f654d') }} {{ formatTargetType(rep.targetType) }}</span>
                  <span>·</span>
                  <span>{{ t('appUi.k0b47f7d6') }}{{ rep.reporterUsername }}</span>
                </div>
              </div>
              <a-button type="link" size="small" class="shrink-0 !px-1" @click="go('/community/moderation')">
                {{ t('appUi.k7e8360b9') }}
              </a-button>
            </div>
          </div>
          <div v-else class="py-10 text-center text-xs text-slate-400">
            {{ t('appUi.kafcf5f65') }}
          </div>
        </Card>
      </div>
    </div>
  </PageWrapper>
</template>

<script lang="ts" setup>
  import { ref, computed, onMounted } from 'vue';
  import { Card, Tag, Progress, Divider } from 'ant-design-vue';
  import { PageWrapper } from '/@/components/Page';
  import { Icon } from '/@/components/Icon';
  import { useGo } from '/@/hooks/web/usePage';
  import { getDashboardSummary } from '/@/api/kkumz';
  import { useI18n } from '/@/hooks/web/useI18n';
  const { t } = useI18n();

  const go = useGo();
  const loading = ref(false);
  const summary = ref<Recordable>({});

  const siteTypeItems = computed(() => {
    const raw = summary.value?.siteTypeDistribution;
    if (Array.isArray(raw)) {
      return raw.map((item) => ({
        siteType: String(item.siteType || ''),
        count: Number(item.count || 0),
        totalViews: Number(item.totalViews || 0),
        totalLikes: Number(item.totalLikes || 0),
      }));
    }
    if (raw && typeof raw === 'object') {
      return Object.entries(raw).map(([key, val]) => ({
        siteType: String(key),
        count: Number(val || 0),
        totalViews: 0,
        totalLikes: 0,
      }));
    }
    return [];
  });

  const deployModeItems = computed(() => {
    const raw = summary.value?.deployModeDistribution;
    if (Array.isArray(raw)) {
      return raw.map((item) => ({
        deployMode: String(item.deployMode || ''),
        count: Number(item.count || 0),
      }));
    }
    return [];
  });

  const buildItems = computed(() => {
    const list = summary.value?.recentBuilds;
    return Array.isArray(list) ? list : [];
  });

  const reportItems = computed(() => {
    const list = summary.value?.recentReports;
    return Array.isArray(list) ? list : [];
  });

  const kpi = computed(() => {
    const s = summary.value || {};
    const sitesByTypeCount = siteTypeItems.value.reduce((acc, item) => acc + item.count, 0);
    const derivedViews = siteTypeItems.value.reduce((acc, item) => acc + item.totalViews, 0);
    const derivedLikes = siteTypeItems.value.reduce((acc, item) => acc + item.totalLikes, 0);
    const totalSites = Number(s.totalSites ?? sitesByTypeCount ?? 0);
    const activeSites = Number(s.activeSites ?? totalSites);
    const pendingReports = Number(s.pendingReports ?? 0);
    const totalReports = Number(s.totalReports ?? Math.max(pendingReports, reportItems.value.length));
    const namingCount = Number(s.namingCount ?? 0);
    const logoCount = Number(s.logoCount ?? 0);
    const specCount = Number(s.specCount ?? s.screenBlueprintCount ?? s.specVersionCount ?? 0);
    return {
      totalIdeas: Number(s.totalIdeas ?? 0),
      publishedIdeas: Number(s.publishedIdeas ?? activeSites),
      activeSites,
      totalSites,
      totalViews: Number(s.totalViews ?? derivedViews),
      totalLikes: Number(s.totalLikes ?? derivedLikes),
      buildSuccessRate: s.buildSuccessRate ?? 100,
      successBuilds: Number(s.successBuilds ?? 0),
      totalBuilds: Number(s.totalBuilds ?? 0),
      aiHealedBuilds: Number(s.aiHealedBuilds ?? 0),
      openRecruits: Number(s.openRecruits ?? 0),
      activeTeamMembers: Number(s.activeTeamMembers ?? 0),
      matchedActiveMembers: Number(s.matchedActiveMembers ?? 0),
      totalRecruits: Number(s.totalRecruits ?? 0),
      pendingApplicants: Number(s.pendingApplicants ?? 0),
      totalAiPromptCalls: Number(s.totalAiPromptCalls ?? namingCount + logoCount + specCount),
      namingCount,
      logoCount,
      specCount,
      pendingReports,
      overduePendingReports: Number(s.overduePendingReports ?? 0),
      totalReports,
      studioConversionRate: Number(s.studioConversionRate ?? 0),
      finalBuildSuccessRate: Number(s.finalBuildSuccessRate ?? s.buildSuccessRate ?? 100),
      multisiteActivityRate: Number(s.multisiteActivityRate ?? 0),
      monthlyActiveSites: Number(s.monthlyActiveSites ?? 0),
      monthlyOrderCount: Number(s.monthlyOrderCount ?? 0),
      monthlyFormCount: Number(s.monthlyFormCount ?? 0),
      teamMatchingRate: Number(s.teamMatchingRate ?? 0),
      avgModerationSlaHours: Number(s.avgModerationSlaHours ?? 0),
      slaComplianceRate: Number(s.slaComplianceRate ?? 100),
    };
  });

  const getFunnelStepLabel = (step: number): string => {
    const keyMap: Record<number, string> = {
      1: 'appUi.kzDashFunnelStep1',
      2: 'appUi.kzDashFunnelStep2',
      3: 'appUi.kzDashFunnelStep3',
      4: 'appUi.kzDashFunnelStep4',
      5: 'appUi.kzDashFunnelStep5',
      6: 'appUi.kzDashFunnelStep6',
    };
    return keyMap[step] ? t(keyMap[step]) : t('appUi.kzDashStepShort', { p0: step });
  };

  const studioFunnelItems = computed(() => {
    const raw = summary.value?.studioFunnel;
    if (!Array.isArray(raw)) return [];
    return raw.map((item) => {
      const step = Number(item.step || 1);
      return {
        step,
        label: getFunnelStepLabel(step),
        count: Number(item.count || 0),
        rate: Number(item.rate || 0),
      };
    });
  });

  const benchmarkKpis = computed(() => {
    const k = kpi.value;
    const slaMet = k.overduePendingReports === 0 && k.avgModerationSlaHours <= 24;
    const slaProgress = k.avgModerationSlaHours <= 0
      ? (k.overduePendingReports === 0 ? 100 : 20)
      : Math.max(0, Math.min(100, Math.round((24 / Math.max(k.avgModerationSlaHours, 1)) * 100)));
    return [
      {
        key: 'conversion',
        label: t('appUi.kzDashKpiConversion'),
        displayValue: `${k.studioConversionRate}%`,
        targetLabel: t('appUi.kzDashKpiConversionTarget'),
        subText: t('appUi.kzDashKpiConversionSub', { p0: k.publishedIdeas, p1: k.totalIdeas }),
        progressPercent: Math.min(100, Math.round((k.studioConversionRate / 65) * 100)),
        met: k.studioConversionRate >= 65,
        route: '/studio/ideas',
      },
      {
        key: 'build',
        label: t('appUi.kzDashKpiBuildStability'),
        displayValue: `${k.finalBuildSuccessRate}%`,
        targetLabel: t('appUi.kzDashKpiBuildTarget'),
        subText: t('appUi.kzDashKpiBuildSub', { p0: k.aiHealedBuilds }),
        progressPercent: Math.min(100, Math.round(k.finalBuildSuccessRate)),
        met: k.finalBuildSuccessRate >= 98,
        route: '/deployment/builds',
      },
      {
        key: 'activity',
        label: t('appUi.kzDashKpiActivity'),
        displayValue: `${k.multisiteActivityRate}%`,
        targetLabel: t('appUi.kzDashKpiActivityTarget'),
        subText: t('appUi.kzDashKpiActivitySub', { p0: k.monthlyOrderCount, p1: k.monthlyFormCount }),
        progressPercent: Math.min(100, Math.round((k.multisiteActivityRate / 50) * 100)),
        met: k.multisiteActivityRate >= 50,
        route: '/deployment/sites',
      },
      {
        key: 'matching',
        label: t('appUi.kzDashKpiMatching'),
        displayValue: t('appUi.kzDashKpiMatchingVal', { p0: k.teamMatchingRate }),
        targetLabel: t('appUi.kzDashKpiMatchingTarget'),
        subText: t('appUi.kzDashKpiMatchingSub', { p0: k.matchedActiveMembers, p1: k.totalRecruits }),
        progressPercent: Math.min(100, Math.round((k.teamMatchingRate / 1.5) * 100)),
        met: k.teamMatchingRate >= 1.5,
        route: '/community/projects',
      },
      {
        key: 'sla',
        label: t('appUi.kzDashKpiSla'),
        displayValue: t('appUi.kzDashKpiSlaVal', { p0: k.avgModerationSlaHours }),
        targetLabel: t('appUi.kzDashKpiSlaTarget'),
        subText: t('appUi.kzDashKpiSlaSub', { p0: k.slaComplianceRate }),
        progressPercent: slaProgress,
        met: slaMet,
        route: '/community/moderation',
      },
    ];
  });

  function formatSiteType(type: string) {
    switch (type) {
      case 'COMMERCE':
        return t('appUi.kfe990b2f');
      case 'CMS_SITE':
        return t('appUi.k59d1dd90');
      case 'HYBRID':
        return t('appUi.k28fc2433');
      default:
        return type;
    }
  }

  function getSiteTypeColor(type: string) {
    switch (type) {
      case 'COMMERCE':
        return '#0284c7';
      case 'CMS_SITE':
        return '#0d9488';
      case 'HYBRID':
        return '#475569';
      default:
        return '#64748b';
    }
  }

  function formatDeployMode(mode: string) {
    const normalized = String(mode || '').toUpperCase();
    const labels: Record<string, string> = {
      CUSTOM_BUNDLE: t('appUi.k8bb944fb'),
      DYNAMIC_SDUI: t('appUi.k2f258cb1'),
      BESPOKE_CODE_RUNTIME: t('appUi.kzDeployBespokeRuntime'),
    };
    return labels[normalized] || t('appUi.k2f258cb1');
  }

  function formatBuildStatus(status: string) {
    const normalized = String(status || '').toUpperCase();
    const labels: Record<string, string> = {
      SUCCESS: t('appUi.k23b64411'),
      FAILED: t('appUi.k732fe33a'),
    };
    return labels[normalized] || t('appUi.k0dae9079');
  }

  function formatJobType(jobType: string) {
    const normalized = String(jobType || '').toUpperCase();
    const labels: Record<string, string> = {
      WEBIDE_BUNDLE_BUILD: t('appUi.k0778ffe0'),
      CHAT_HOT_RELOAD: t('appUi.k1b709fa6'),
      INITIAL_PROVISION: t('appUi.kb2ef704f'),
      LIVE_RELEASE_DEPLOY: t('appUi.kzBuildJobLiveDeploy'),
      AI_AUTO_HEAL_BUILD: t('appUi.kzBuildJobAiAutoHeal'),
      GIT_PULL_SYNC: t('appUi.kzBuildJobGitSync'),
    };
    return labels[normalized] || t('appUi.kf56f8ff2');
  }

  function formatReportStatus(status: string) {
    switch (status) {
      case 'PENDING':
        return t('appUi.k5270f81b');
      case 'RESOLVED':
        return t('appUi.k18dd1c90');
      case 'DISMISSED':
        return t('appUi.kd747407a');
      default:
        return status;
    }
  }

  function formatReasonCategory(category: string) {
    switch (category) {
      case 'SPAM_PROMOTION':
        return t('appUi.k412f8054');
      case 'INFO_VERIFICATION':
        return t('appUi.kf949e62a');
      case 'COPYRIGHT_TRADEMARK':
        return t('appUi.ka5de8df6');
      default:
        return category;
    }
  }

  function formatTargetType(targetType: string) {
    switch (targetType) {
      case 'COMMENT':
        return t('appUi.k1cd70086');
      case 'RECRUIT':
        return t('appUi.kf5dfb8d0');
      case 'SITE':
        return t('appUi.kd57149b9');
      default:
        return targetType;
    }
  }

  function formatShortTime(raw?: string) {
    if (!raw) return '-';
    return String(raw).slice(5, 16).replace('T', ' ');
  }

  function calcPercent(val: number, total: number) {
    if (!total) return 0;
    return Math.round((Number(val || 0) * 100) / total);
  }

  async function loadSummary() {
    loading.value = true;
    try {
      summary.value = (await getDashboardSummary()) || {};
    } finally {
      loading.value = false;
    }
  }

  onMounted(() => {
    loadSummary();
  });
</script>
