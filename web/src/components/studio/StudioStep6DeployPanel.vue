<template>
  <div
    class="canvas-panel"
    :class="{ 'is-busy-locked': busy }"
    :inert="busy || undefined"
  >
    <div class="panel-header">
      <div>
        <span class="step-kicker">STEP 06 · HYBRID BUILD &amp; LIVE RELEASE</span>
        <h2>빌드 &amp; 라이브 사이트 무중단 배포</h2>
        <p>배포 전 최종 구성을 점검하고 공개 범위·커스텀 도메인·릴리즈 노트를 설정해 라이브 사이트로 즉시 발행하세요.</p>
      </div>
      <div class="header-btns" v-if="siteRuntime">
        <button
          type="button"
          class="secondary-btn"
          data-testid="step6-go-lounge-btn"
          :disabled="busy"
          @click="router.push({ name: 'ProjectLoungeView', params: { siteSlug: siteRuntime.siteSlug || '' } })"
        >
          팀빌딩 라운지
        </button>
        <button
          v-if="siteRuntime.shopSiteId"
          type="button"
          class="secondary-btn"
          data-testid="step6-shop-admin-sso-btn"
          :disabled="busy"
          @click="emit('open-shop-admin')"
        >
          SyncShop 운영 콘솔 ↗
        </button>
        <button
          type="button"
          class="primary-btn"
          @click="emit('open-live-site', siteRuntime.siteSlug || '')"
        >
          {{
            siteRuntime.isPublished
              ? `라이브 사이트 바로가기 /s/${siteRuntime.siteSlug} ↗`
              : `내 사이트 미리보기 /s/${siteRuntime.siteSlug} ↗`
          }}
        </button>
      </div>
    </div>

    <div v-if="siteRuntime" class="preflight-summary-bar">
      <div class="preflight-left">
        <div
          v-if="siteRuntime.logoSvg"
          class="preflight-logo"
          :style="resolveLogoBackdropStyle(siteRuntime.logoSvg, siteRuntime.designTokens?.surface)"
          v-html="sanitizeSvg(renderLogoWithBrand(siteRuntime.logoSvg, siteRuntime.siteName, previewBrandName))"
        ></div>
        <div class="preflight-meta">
          <strong>
            {{ siteRuntime.siteName }} <code>/s/{{ siteRuntime.siteSlug }}</code>
            <span
              class="step6-status-pill"
              :class="siteRuntime.isPublished ? 'published' : 'draft'"
              data-testid="step6-publish-status-badge"
            >
              {{
                siteRuntime.isPublished
                  ? (siteRuntime.visibility === 'UNLISTED'
                    ? `일부 공개 배포됨 v${siteRuntime.publishedVersion || siteRuntime.activeVersion}`
                    : `전체 공개 배포됨 v${siteRuntime.publishedVersion || siteRuntime.activeVersion}`)
                  : '비공개 초안'
              }}
            </span>
          </strong>
          <span>
            {{ formatSiteTypeLabel(siteRuntime.siteType) }}
            · 상품 {{ previewProductsCount }}종
            · 매거진 {{ previewArticlesCount }}건
            · 갤러리 {{ previewGalleryCount }}장
            · 첨부문서 {{ previewDocsCount }}건
          </span>
        </div>
      </div>
      <div class="preflight-actions">
        <button type="button" class="secondary-btn" @click="emit('go-step', 2)">2단계 브랜드·로고 수정</button>
        <button type="button" class="secondary-btn" @click="emit('go-step', 3)">3단계 기획서·화면 수정</button>
        <button type="button" class="secondary-btn" @click="emit('go-step', 4)">4단계 비주얼·상품 수정</button>
      </div>
    </div>

    <div class="deploy-grid" v-if="siteRuntime">
      <div class="deploy-box">
        <h3>배포 방식 및 운영 설정</h3>

        <div class="step6-lifecycle-card" :class="siteRuntime.isPublished ? 'published' : 'draft'">
          <div class="lifecycle-card-main">
            <strong>
              {{
                siteRuntime.isPublished
                  ? (siteRuntime.visibility === 'UNLISTED'
                    ? `현재 상태: 일부 공개 배포됨 · 배포 버전 v${siteRuntime.publishedVersion || siteRuntime.activeVersion}`
                    : `현재 상태: 전체 공개 배포됨 · 배포 버전 v${siteRuntime.publishedVersion || siteRuntime.activeVersion}`)
                  : `현재 상태: 비공개 초안 · 작업 버전 v${siteRuntime.activeVersion}`
              }}
            </strong>
            <p v-if="!siteRuntime.isPublished">
              나만 볼 수 있는 사이트 초안이 생성되었습니다. 아래 새 릴리즈 버전 빌드 및 라이브 배포 실행을 누르면 쇼케이스 피드와 다른 사용자에게 공개됩니다.
            </p>
            <p v-else-if="siteRuntime.hasUnpublishedChanges">
              현재 타 사용자에게는 배포 버전 v{{ siteRuntime.publishedVersion }}이 노출되며, 작업 버전 v{{ siteRuntime.activeVersion }}에 미배포 수정본이 있습니다. 재배포를 실행하면 최신 작업본이 공개 반영됩니다.
            </p>
            <p v-else>
              최신 작업 버전 v{{ siteRuntime.activeVersion }}이 쇼케이스 피드 및 라이브 주소 /s/{{ siteRuntime.siteSlug }}에 정상 공개되어 있습니다.
            </p>
          </div>
          <button
            v-if="siteRuntime.isPublished || siteRuntime.visibility === 'PUBLIC' || siteRuntime.visibility === 'UNLISTED'"
            type="button"
            class="secondary-btn shrink-0 whitespace-nowrap"
            data-testid="unpublish-site-btn"
            :disabled="busy"
            @click="emit('unpublish')"
          >
            비공개로 전환
          </button>
        </div>

        <div class="track-cards">
          <div
            class="track-card"
            :class="{ selected: deployForm.deployMode === 'DYNAMIC_SDUI' }"
            @click="deployForm.deployMode = 'DYNAMIC_SDUI'"
          >
            <strong>1초 즉시 오픈</strong>
            <p>별도 빌드 대기 없이 컬러 토큰, 배너 문구, 상품·매거진·예약폼 구성을 1초 만에 라이브 사이트에 즉시 반영합니다.</p>
          </div>
          <div
            class="track-card"
            :class="{ selected: deployForm.deployMode === 'BESPOKE_CODE_RUNTIME' }"
            @click="deployForm.deployMode = 'BESPOKE_CODE_RUNTIME'"
          >
            <strong>AI 맞춤 HTML 런타임</strong>
            <p>상세 디자인 명세, 디자인 시안 이미지 또는 직접 업로드한 HTML/CSS/ZIP 디자인을 보안 샌드박스 런타임과 실전 백엔드 브릿지로 즉시 서비스합니다.</p>
          </div>
          <div
            class="track-card"
            :class="{ selected: deployForm.deployMode === 'CUSTOM_BUNDLE' }"
            @click="deployForm.deployMode = 'CUSTOM_BUNDLE'"
          >
            <strong>개발자 코드 맞춤 배포</strong>
            <p>5단계 WebIDE에서 직접 수정한 코드를 번들로 배포합니다.</p>
          </div>
        </div>

        <div class="step1-meta-grid">
          <div class="field-group">
            <label>쇼케이스 피드 공개 범위</label>
            <select v-model="deployForm.visibility" class="step1-select">
              <option value="PUBLIC">전체 공개 · 쇼케이스 피드 노출</option>
              <option value="UNLISTED">일부 공개 · 링크 보유자만 접속</option>
              <option value="PRIVATE">비공개 · 소유자 전용 초안</option>
            </select>
          </div>
          <div class="field-group">
            <label>연결할 커스텀 도메인</label>
            <div class="flex items-center gap-2">
              <input
                v-model="deployForm.customDomain"
                type="text"
                class="flex-1"
                placeholder="예: www.naetga-stay.kr"
              />
              <button
                type="button"
                class="secondary-btn shrink-0 whitespace-nowrap"
                data-testid="step6-verify-domain-btn"
                :disabled="busy || verifyingDomain || !deployForm.customDomain.trim()"
                @click="handleVerifyDomain"
              >
                {{ verifyingDomain ? '검증 중...' : 'DNS · SSL 검증' }}
              </button>
            </div>
          </div>
        </div>

        <div
          v-if="domainCheckResult || siteRuntime.customDomain"
          class="p-3.5 rounded-xl border text-xs space-y-1.5"
          :class="
            (domainCheckResult?.verified || siteRuntime.sslStatus === 'ACTIVE')
              ? 'bg-emerald-50/70 border-emerald-200 text-emerald-900'
              : 'bg-amber-50/70 border-amber-200 text-amber-900'
          "
          data-testid="step6-domain-status-card"
        >
          <div class="flex flex-wrap items-center justify-between gap-2">
            <strong class="font-bold">
              커스텀 도메인: {{ domainCheckResult?.customDomain || siteRuntime.customDomain }}
            </strong>
            <span class="px-2 py-0.5 rounded-full text-[11px] font-bold bg-white border">
              {{
                (domainCheckResult?.verified || siteRuntime.sslStatus === 'ACTIVE')
                  ? 'DNS 검증 완료 · SSL 활성'
                  : 'DNS 전파 대기 · SSL 준비중'
              }}
            </span>
          </div>
          <p class="m-0 leading-relaxed">
            {{
              domainCheckResult?.message ||
              `CNAME 대상: ${siteRuntime.dnsCnameTarget || 'sites.kkumz.empasy.io'} · TXT 토큰: ${siteRuntime.dnsTxtToken || `kkumz-verify-${siteRuntime.siteSlug}`}`
            }}
          </p>
        </div>

        <div class="field-group">
          <label>릴리즈 노트</label>
          <input
            v-model="deployForm.releaseNote"
            type="text"
            placeholder="예: 2026 시즌 메인 배너 카피 및 시그니처 상품 카탈로그 업데이트"
          />
        </div>

        <button
          type="button"
          class="primary-btn full"
          data-testid="step6-deploy-submit-btn"
          :disabled="busy"
          @click="emit('deploy')"
        >
          {{
            busy
              ? '배포 실행 중...'
              : siteRuntime.isPublished && siteRuntime.hasUnpublishedChanges
                ? `미배포 수정본 v${siteRuntime.activeVersion} 라이브 재배포 실행`
                : '새 릴리즈 버전 빌드 및 라이브 배포 실행'
          }}
        </button>
      </div>

      <div class="release-history-box space-y-5">
        <div
          v-if="readiness"
          class="p-4 rounded-2xl bg-slate-50 border border-slate-200 space-y-3"
          data-testid="step6-readiness-coach"
        >
          <div class="flex items-center justify-between gap-2">
            <div>
              <strong class="text-sm font-extrabold text-slate-900">런칭 준비도 진단 · 전환 코치</strong>
              <p class="text-[11px] text-slate-500 m-0 mt-0.5">{{ readiness.coachSummary }}</p>
            </div>
            <div class="text-right shrink-0">
              <div class="text-2xl font-black text-indigo-600 tabular-nums">{{ readiness.score }}점</div>
              <div class="text-[10px] font-bold text-slate-500">
                30일 주문 {{ readiness.monthlyOrders || 0 }} · 리드 {{ readiness.monthlyForms || 0 }}
              </div>
            </div>
          </div>
          <div class="w-full h-2 rounded-full bg-slate-200 overflow-hidden">
            <div
              class="h-full rounded-full transition-all"
              :class="Number(readiness.score) >= 85 ? 'bg-emerald-500' : 'bg-indigo-600'"
              :style="{ width: `${Math.min(100, Number(readiness.score || 0))}%` }"
            ></div>
          </div>
          <div class="space-y-1.5">
            <div
              v-for="chk in readiness.checks || []"
              :key="chk.key"
              class="flex items-center justify-between gap-2 px-2.5 py-1.5 rounded-lg bg-white border border-slate-200/80 text-xs"
            >
              <div class="min-w-0">
                <div class="flex items-center gap-1.5">
                  <span
                    class="w-2 h-2 rounded-full shrink-0"
                    :class="chk.passed ? 'bg-emerald-500' : 'bg-amber-400'"
                  ></span>
                  <span class="font-bold text-slate-800 truncate">{{ chk.label }}</span>
                </div>
                <div class="text-[11px] text-slate-500 truncate pl-3.5">{{ chk.detail }}</div>
              </div>
              <button
                v-if="!chk.passed && chk.targetStep && chk.targetStep !== 6"
                type="button"
                class="px-2.5 py-1 rounded-lg bg-indigo-50 text-indigo-700 font-bold text-[11px] shrink-0 whitespace-nowrap hover:bg-indigo-100"
                @click="emit('go-step', chk.targetStep)"
              >
                {{ chk.actionLabel || '보완' }}
              </button>
              <span
                v-else-if="chk.passed"
                class="text-[11px] font-bold text-emerald-600 shrink-0 whitespace-nowrap"
              >
                완료
              </span>
            </div>
          </div>
        </div>

        <div>
          <h3>배포 버전 히스토리 &amp; 원클릭 롤백</h3>
        <div class="rel-list">
          <div v-for="rel in siteRuntime.releases || []" :key="rel.id" class="rel-item">
            <div class="rel-top">
              <strong>v{{ rel.versionNo }} · {{ formatDeployModeLabel(rel.deployMode) }}</strong>
              <div class="rel-badges">
                <span
                  v-if="siteRuntime.isPublished && rel.versionNo === siteRuntime.publishedVersion"
                  class="active-rel-badge"
                >
                  배포 공개본
                </span>
                <span
                  v-if="rel.versionNo === siteRuntime.activeVersion"
                  class="active-rel-badge working"
                >
                  현재 작업본
                </span>
                <button
                  v-if="rel.versionNo !== siteRuntime.activeVersion"
                  type="button"
                  class="rollback-btn"
                  @click="rel.versionNo !== undefined && emit('rollback-release', rel.versionNo)"
                >
                  이 버전으로 롤백
                </button>
              </div>
            </div>
            <p>{{ rel.releaseNote }}</p>
          </div>
        </div>
        </div>
      </div>
    </div>
    <div v-else class="empty-step-box">
      <strong>오픈할 내 사이트 화면 정보가 아직 준비되지 않았습니다.</strong>
      <p>먼저 내 사이트 화면 자동 제작을 실행하면 즉시 오픈 및 버전 롤백 기능을 사용할 수 있습니다.</p>
      <button type="button" class="primary-btn" :disabled="busy" @click="emit('provision-step4')">
        {{ busy ? '사이트 화면 제작 중...' : '내 사이트 화면 자동 제작 실행' }}
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import type { KkumzEntity } from '@/types/kkumz';
import { formatDeployModeLabel, kkumzApi } from '@/api/kkumzApi';
import { sanitizeSvg } from '@/utils/sanitizeHtml';
import { resolveLogoBackdropStyle } from '@/utils/colorContrast';
import { formatSiteTypeLabel, renderLogoWithBrand } from './studioFormatters';

const router = useRouter();

const props = defineProps<{
  busy: boolean;
  siteRuntime: KkumzEntity | null;
  previewBrandName: string;
  previewProductsCount: number;
  previewArticlesCount: number;
  previewGalleryCount: number;
  previewDocsCount: number;
  deployForm: {
    deployMode: string;
    releaseNote: string;
    visibility: string;
    customDomain: string;
  };
}>();

const emit = defineEmits<{
  (e: 'open-live-site', siteSlug: string): void;
  (e: 'open-shop-admin'): void;
  (e: 'go-step', stepNo: number): void;
  (e: 'unpublish'): void;
  (e: 'deploy'): void;
  (e: 'rollback-release', versionNo: number): void;
  (e: 'provision-step4'): void;
}>();

interface ReadinessCheckItem {
  key: string;
  label: string;
  passed: boolean;
  weight?: number;
  detail: string;
  targetStep?: number;
  actionLabel?: string;
}

interface LaunchReadinessResult {
  score: number;
  grade?: string;
  coachSummary?: string;
  monthlyOrders?: number;
  monthlyForms?: number;
  checks?: ReadinessCheckItem[];
}

const readiness = ref<LaunchReadinessResult | null>(null);
const verifyingDomain = ref(false);
const domainCheckResult = ref<KkumzEntity | null>(null);

async function loadReadiness() {
  const slug = props.siteRuntime?.siteSlug;
  if (!slug) return;
  try {
    readiness.value = (await kkumzApi.getSiteLaunchReadiness(String(slug))) as unknown as LaunchReadinessResult;
  } catch {
    readiness.value = null;
  }
}

async function handleVerifyDomain() {
  const slug = props.siteRuntime?.siteSlug;
  const domain = props.deployForm.customDomain?.trim();
  if (!slug || !domain) return;
  verifyingDomain.value = true;
  try {
    domainCheckResult.value = await kkumzApi.verifyCustomDomain(String(slug), domain);
    await loadReadiness();
  } catch (err: any) {
    domainCheckResult.value = {
      customDomain: domain,
      verified: false,
      message: err?.response?.data?.message || err?.message || '도메인 검증 중 오류가 발생했습니다.',
    };
  } finally {
    verifyingDomain.value = false;
  }
}

watch(
  () => [props.siteRuntime?.siteSlug, props.siteRuntime?.activeVersion, props.siteRuntime?.publishedVersion],
  () => {
    loadReadiness();
  },
);

onMounted(() => {
  loadReadiness();
});
</script>

<style scoped src="./studio-view.css"></style>
