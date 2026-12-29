<template>
  <div class="min-h-screen w-full flex flex-col">
    <div
      v-if="loading"
      class="min-h-screen flex flex-col items-center justify-center gap-3 bg-white text-slate-400"
    >
      <div class="w-9 h-9 rounded-full border-3 border-slate-200 border-t-slate-800 animate-spin"></div>
      <p class="text-sm font-bold text-slate-500">공식 브랜드 스토어를 불러오는 중입니다...</p>
    </div>

    <div
      v-else-if="accessBlocked"
      class="min-h-screen flex items-center justify-center p-6 bg-slate-950 text-white"
      data-testid="live-site-access-blocked"
    >
      <div
        class="max-w-lg w-full rounded-3xl bg-slate-900 border border-slate-800 p-8 md:p-10 text-center space-y-5 shadow-2xl"
      >
        <span
          class="inline-block px-3.5 py-1 rounded-full bg-amber-500/15 text-amber-300 border border-amber-400/30 text-xs font-extrabold tracking-wide"
        >
          {{ errorStatusCode === 404 ? 'SITE NOT FOUND · HTTP 404' : errorStatusCode >= 500 ? 'SERVICE UNAVAILABLE · HTTP ' + errorStatusCode : 'PRIVATE DRAFT ISOLATION · HTTP 403' }}
        </span>
        <h1 class="text-2xl font-extrabold text-white">
          {{
            errorStatusCode === 404
              ? '요청하신 브랜드 사이트를 찾을 수 없습니다'
              : errorStatusCode >= 500
                ? '사이트를 불러오는 중 일시적인 오류가 발생했습니다'
                : '아직 배포되지 않았거나 비공개 상태인 사이트입니다'
          }}
        </h1>
        <p class="text-sm text-slate-300 leading-relaxed">
          <template v-if="errorStatusCode === 404">
            요청하신 <code class="px-2 py-0.5 rounded bg-slate-800 text-amber-200 font-mono">/s/{{ currentSlug }}</code>
            경로에 등록된 사이트가 없습니다. 주소를 다시 확인하거나 쇼케이스 피드에서 공개 사이트를 둘러보세요.
          </template>
          <template v-else-if="errorStatusCode >= 500">
            일시적인 서버 통신 지연으로 <code class="px-2 py-0.5 rounded bg-slate-800 text-amber-200 font-mono">/s/{{ currentSlug }}</code>
            정보를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.
          </template>
          <template v-else>
            요청하신 <code class="px-2 py-0.5 rounded bg-slate-800 text-amber-200 font-mono">/s/{{ currentSlug }}</code>
            사이트는 현재 소유자가 제작 중인 초안이거나 비공개 상태로 전환되어 있습니다.<br />
            소유자가 스튜디오에서 사이트 배포를 완료한 이후에만 외부 방문자가 열람할 수 있습니다.
          </template>
        </p>
        <div class="pt-2 flex flex-wrap items-center justify-center gap-3">
          <button
            v-if="errorStatusCode >= 500"
            type="button"
            class="px-5 py-3 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-extrabold transition"
            @click="loadRuntime"
          >
            다시 시도
          </button>
          <button
            type="button"
            class="px-5 py-3 rounded-xl bg-indigo-600 hover:bg-indigo-500 text-white text-xs font-extrabold transition"
            data-testid="blocked-go-feed-btn"
            @click="router.push('/feed')"
          >
            쇼케이스 피드로 이동
          </button>
          <button
            type="button"
            class="px-5 py-3 rounded-xl bg-slate-800 hover:bg-slate-700 border border-slate-700 text-slate-100 text-xs font-extrabold transition"
            data-testid="blocked-login-owner-btn"
            @click="openAuthModal('login', () => loadRuntime(), '이 사이트의 소유자 또는 협업 팀원 계정으로 로그인해 주세요.')"
          >
            소유자 계정으로 로그인
          </button>
        </div>
      </div>
    </div>

    <template v-else-if="runtime">
      <div
        v-if="!runtime.isPublished || runtime.hasUnpublishedChanges"
        class="w-full py-2.5 px-4 bg-amber-950 text-amber-100 border-b border-amber-700/60 text-xs"
        data-testid="owner-preview-banner"
      >
        <div class="max-w-7xl mx-auto flex flex-wrap items-center justify-between gap-3">
          <div class="flex flex-wrap items-center gap-2">
            <span class="px-2.5 py-0.5 rounded-full bg-amber-400 text-slate-950 font-extrabold text-[11px]">
              {{
                !runtime.isPublished
                  ? '비공개 초안 (나만 보기)'
                  : `미배포 수정본 프리뷰 (작업 v${runtime.activeVersion})`
              }}
            </span>
            <span class="font-semibold">
              현재 나만 볼 수 있는 미리보기 상태입니다. 다른 사용자에게 공개하려면 스튜디오에서 배포를 완료해 주세요.
            </span>
          </div>
          <button
            type="button"
            class="px-3.5 py-1.5 rounded-lg bg-amber-400 hover:bg-amber-300 text-slate-950 font-extrabold text-xs transition shrink-0"
            data-testid="owner-preview-deploy-btn"
            @click="goStudioDeploy"
          >
            ← 스튜디오에서 편집 · 공개하기
          </button>
        </div>
      </div>

      <div
        v-else-if="runtime.canEdit && showOwnerQuickBar"
        class="w-full py-2 px-4 bg-slate-900/95 text-slate-100 border-b border-slate-800 text-xs"
        data-testid="owner-live-quickbar"
      >
        <div class="max-w-7xl mx-auto flex flex-wrap items-center justify-between gap-2">
          <div class="flex flex-wrap items-center gap-2">
            <span class="px-2 py-0.5 rounded-full bg-emerald-500/20 text-emerald-300 border border-emerald-400/30 font-extrabold text-[11px]">
              라이브 운영 중 v{{ runtime.publishedVersion || runtime.activeVersion }}
            </span>
            <button
              type="button"
              class="px-2.5 py-1 rounded-lg bg-white/10 hover:bg-white/20 text-slate-100 font-bold transition"
              @click="router.push('/feed')"
            >
              ← 꿈즈 쇼케이스
            </button>
            <button
              type="button"
              class="px-2.5 py-1 rounded-lg bg-white/10 hover:bg-white/20 text-slate-100 font-bold transition"
              @click="router.push('/workspace')"
            >
              내 워크스페이스
            </button>
          </div>
          <div class="flex flex-wrap items-center gap-2">
            <button
              type="button"
              class="px-3 py-1 rounded-lg bg-indigo-600 hover:bg-indigo-500 text-white font-extrabold transition"
              data-testid="owner-live-edit-btn"
              @click="goStudioDeploy"
            >
              스튜디오에서 편집
            </button>
            <button
              type="button"
              class="px-3 py-1 rounded-lg bg-white/10 hover:bg-white/20 text-slate-100 font-bold transition"
              data-testid="owner-live-lounge-btn"
              @click="router.push({ name: 'ProjectLoungeView', params: { siteSlug: currentSlug } })"
            >
              팀빌딩 라운지
            </button>
            <button
              type="button"
              class="px-2 py-1 text-slate-400 hover:text-white font-semibold"
              aria-label="운영 바 숨기기"
              @click="showOwnerQuickBar = false"
            >
              숨기기
            </button>
          </div>
        </div>
      </div>

      <SandboxedCustomSiteFrame
        v-if="bespokeMode"
        :runtime="runtime"
        :preview-mode="false"
        @form-submitted="loadRuntime"
        @order-created="loadRuntime"
      />
      <StorefrontRenderer
        v-else
        :runtime="runtime"
        :preview-mode="false"
        :placing-order="placingOrder"
        :order-result="orderResult"
        :submitting-form="submittingForm"
        :form-submit-result="formSubmitResult"
        :concierge-messages="conciergeMessages"
        :asking-concierge="askingConcierge"
        @checkout="handleCheckout"
        @dismiss-order-result="orderResult = null"
        @submit-form="handleSubmitForm"
        @vote-poll="handleVotePoll"
        @ask-concierge="handleAskConcierge"
      />

      <!-- 꿈즈 생태계 순환 크레딧 바 (방문자·크리에이터 복귀 동선 보장) -->
      <div
        class="w-full py-3 px-4 bg-slate-950 text-slate-300 border-t border-slate-800 text-xs"
        data-testid="kkumz-ecosystem-footer-bar"
      >
        <div class="max-w-7xl mx-auto flex flex-wrap items-center justify-between gap-3">
          <span class="font-semibold text-slate-400">
            이 브랜드 사이트는 <strong class="text-white">꿈즈 Kkumz</strong> AI 브랜드 스튜디오로 제작되었습니다.
          </span>
          <div class="flex flex-wrap items-center gap-3">
            <button
              type="button"
              class="text-slate-200 hover:text-white font-bold underline-offset-4 hover:underline"
              @click="router.push('/feed')"
            >
              쇼케이스 둘러보기
            </button>
            <button
              type="button"
              class="text-slate-200 hover:text-white font-bold underline-offset-4 hover:underline"
              @click="router.push({ name: 'ProjectLoungeView', params: { siteSlug: currentSlug } })"
            >
              팀빌딩 라운지
            </button>
            <button
              type="button"
              class="px-3 py-1 rounded-full bg-indigo-600 hover:bg-indigo-500 text-white font-extrabold transition"
              @click="router.push('/studio?new=1')"
            >
              나도 1분 만에 사이트 만들기 →
            </button>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { extractErrorMessage, type KkumzEntity, type KkumzRecord } from '@/types/kkumz';
import { ref, computed, watch, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { kkumzApi, kkumzAuth, openAuthModal } from '@/api/kkumzApi';
import StorefrontRenderer from '@/components/storefront/StorefrontRenderer.vue';
import SandboxedCustomSiteFrame from '@/components/storefront/SandboxedCustomSiteFrame.vue';
import { isBespokeRuntime } from '@/components/storefront/kkumzRuntimeBridge';
import type { StorefrontCartItem } from '@/components/storefront/storefrontTypes';
import type { ConciergeMessage } from '@/components/storefront/modals/FloatingConciergeWidget.vue';

const route = useRoute();
const router = useRouter();

const resolvedFallbackSlug = ref('');
const currentSlug = computed(() => (route.params.siteSlug as string) || resolvedFallbackSlug.value || '');
const loading = ref(false);
const errorStatusCode = ref(0);
const runtime = ref<Record<string, any> | null>(null);
const bespokeMode = computed(() => isBespokeRuntime(runtime.value));
const accessBlocked = ref(false);
const showOwnerQuickBar = ref(true);

const placingOrder = ref(false);
const orderResult = ref<Record<string, any> | null>(null);

const submittingForm = ref(false);
const formSubmitResult = ref<Record<string, any> | null>(null);

const conciergeMessages = ref<ConciergeMessage[]>([]);
const askingConcierge = ref(false);

function normalizeRuntimePayload(raw: KkumzEntity | null | undefined): KkumzEntity | null {
  if (!raw) return null;
  const site = (raw.site || raw) as KkumzEntity;
  const rel = (raw.release || {}) as KkumzEntity;
  return {
    ...site,
    ...raw,
    layoutSchema: raw.layoutSchema || rel.layoutSchema || {},
    designTokens: raw.designTokens || rel.designTokens || {},
  };
}

async function loadRuntime() {
  if (!currentSlug.value) {
    try {
      const feed = await kkumzApi.getCommunityFeed({ sortBy: 'POPULAR' });
      const firstSlug = String(feed?.[0]?.siteSlug || '').trim();
      if (firstSlug) {
        resolvedFallbackSlug.value = firstSlug;
      }
    } catch {
      resolvedFallbackSlug.value = '';
    }
  }
  if (!currentSlug.value) return;
  loading.value = true;
  accessBlocked.value = false;
  errorStatusCode.value = 0;
  orderResult.value = null;
  formSubmitResult.value = null;
  conciergeMessages.value = [];
  try {
    const raw = await kkumzApi.getSiteRuntime(currentSlug.value);
    runtime.value = normalizeRuntimePayload(raw);
    if (runtime.value) {
      const titleName = runtime.value.brandName || runtime.value.siteName || currentSlug.value;
      document.title = `${titleName} — Official Brand Site`;
    }
  } catch (err: any) {
    runtime.value = null;
    const status = Number(err?.response?.status || err?.status || 0);
    errorStatusCode.value = status >= 400 ? status : 403;
    accessBlocked.value = true;
  } finally {
    loading.value = false;
  }
}

function goStudioDeploy() {
  if (runtime.value?.ideaId) {
    router.push({
      name: 'StudioView',
      params: { ideaId: runtime.value.ideaId },
      query: { step: '4' },
    });
  } else {
    router.push('/studio');
  }
}

async function loadTossPaymentsSdk(): Promise<any> {
  const win = window as any;
  if (typeof win.TossPayments === 'function') {
    return win.TossPayments;
  }
  await new Promise<void>((resolve, reject) => {
    const existing = document.querySelector('script[data-toss-sdk="v2"]') as HTMLScriptElement | null;
    if (existing) {
      existing.addEventListener('load', () => resolve(), { once: true });
      existing.addEventListener('error', () => reject(new Error('결제 모듈 로딩에 실패했습니다.')), { once: true });
      return;
    }
    const script = document.createElement('script');
    script.src = 'https://js.tosspayments.com/v2/standard';
    script.dataset.tossSdk = 'v2';
    script.async = true;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error('결제 모듈 로딩에 실패했습니다.'));
    document.head.appendChild(script);
  });
  return (window as any).TossPayments;
}

async function handleCheckout(payload: {
  items: StorefrontCartItem[];
  couponCode?: string;
  discountAmount?: number;
  receiverName: string;
  receiverPhone: string;
  receiverPostCode?: string;
  receiverAddress: string;
  agreedTerms?: boolean;
}) {
  if (!payload.items.length || placingOrder.value) return;
  placingOrder.value = true;
  try {
    const idempotencyKey =
      typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
        ? crypto.randomUUID()
        : `ord-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;

    const lineItems = payload.items.map((item) => ({
      productId: Number(item.productId),
      skuId: item.skuId ? Number(item.skuId) : undefined,
      quantity: Math.max(1, Number(item.quantity || 1)),
      selectedOption: item.selectedOption || undefined,
    }));
    const itemNames = payload.items.map((item) =>
      item.selectedOption ? `${item.name} (${item.selectedOption})` : item.name,
    );
    const totalQty = lineItems.reduce((acc, it) => acc + it.quantity, 0);
    const orderName =
      itemNames.length > 1 ? `${itemNames[0]} 외 ${itemNames.length - 1}건` : itemNames[0];

    const res = await kkumzApi.createCommerceOrder(currentSlug.value, {
      items: lineItems,
      receiverName: payload.receiverName,
      receiverPhone: payload.receiverPhone,
      receiverPostCode: payload.receiverPostCode,
      receiverAddress: payload.receiverAddress,
      couponCode: payload.couponCode,
      discountAmount:
        payload.discountAmount && payload.discountAmount > 0 ? payload.discountAmount : undefined,
      agreedTerms: payload.agreedTerms !== false,
      idempotencyKey,
    });

    const tossClientKey = String(runtime.value?.tossClientKey || '').trim();
    const orderSn = String(res?.orderSn || '').trim();
    const payAmount = Number(res?.payAmount || 0);

    if (tossClientKey && orderSn && payAmount > 0 && !tossClientKey.startsWith('test_placeholder')) {
      const TossPayments = await loadTossPaymentsSdk();
      const tossPayments = TossPayments(tossClientKey);
      const payment = tossPayments.payment({ customerKey: `guest_${orderSn}` });
      const origin = window.location.origin;
      await payment.requestPayment({
        method: 'CARD',
        amount: { currency: 'KRW', value: Math.round(payAmount) },
        orderId: orderSn,
        orderName,
        customerName: payload.receiverName,
        customerMobilePhone: payload.receiverPhone.replace(/[^0-9]/g, ''),
        successUrl: `${origin}/s/${encodeURIComponent(currentSlug.value)}/checkout/success`,
        failUrl: `${origin}/s/${encodeURIComponent(currentSlug.value)}/checkout/fail`,
      });
      return;
    }

    orderResult.value = {
      ...res,
      productName: orderName,
      quantity: totalQty,
      payAmount,
      paymentStatusLabel: tossClientKey ? '결제 승인 대기' : '주문 접수 완료 (PG 결제 키 미설정)',
    };
    runtime.value = normalizeRuntimePayload(await kkumzApi.getSiteRuntime(currentSlug.value));
  } finally {
    placingOrder.value = false;
  }
}

async function handleVotePoll(payload: { pollKey: string; optionIndex: number; optionLabel: string }) {
  if (!currentSlug.value) return;
  try {
    const res = (await kkumzApi.voteSitePoll(currentSlug.value, payload)) as KkumzRecord;
    const nestedResults = res?.results as KkumzRecord | undefined;
    const updatedCounts = (nestedResults?.counts || res?.counts) as Record<string, number> | undefined;
    if (runtime.value && updatedCounts) {
      const existing = (runtime.value.pollResults || {}) as Record<string, Record<string, number>>;
      runtime.value = {
        ...runtime.value,
        pollResults: {
          ...existing,
          [payload.pollKey || 'default']: updatedCounts,
        },
      };
    }
  } catch {
    // ignore duplicate vote error
  }
}

async function handleSubmitForm(payload: {
  formId?: string | number;
  applicantName: string;
  phone: string;
  optionValue: string;
  message: string;
  extraFields: KkumzRecord;
}) {
  if (!payload.applicantName.trim() || submittingForm.value) return;
  submittingForm.value = true;
  try {
    formSubmitResult.value = await kkumzApi.submitCmsForm(currentSlug.value, {
      formId: payload.formId !== undefined ? Number(payload.formId) : undefined,
      applicantName: payload.applicantName,
      phone: payload.phone,
      optionValue: payload.optionValue,
      message: payload.message,
      extraFields: payload.extraFields,
    });
    runtime.value = normalizeRuntimePayload(await kkumzApi.getSiteRuntime(currentSlug.value));
  } finally {
    submittingForm.value = false;
  }
}

async function handleAskConcierge(question: string) {
  const clean = question.trim();
  if (!clean || askingConcierge.value) return;
  conciergeMessages.value.push({ role: 'user', text: clean });
  askingConcierge.value = true;
  try {
    const res = await kkumzApi.askSiteConcierge(currentSlug.value, clean);
    conciergeMessages.value.push({
      role: 'assistant',
      text: String(res?.answer || '응답을 받지 못했습니다.'),
    });
  } catch (err: unknown) {
    conciergeMessages.value.push({
      role: 'assistant',
      text: extractErrorMessage(err, '상담 응답 처리 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.'),
    });
  } finally {
    askingConcierge.value = false;
  }
}

watch(
  () => route.params.siteSlug,
  () => {
    loadRuntime();
  },
);

watch(
  () => kkumzAuth.user?.username,
  () => {
    loadRuntime();
  },
);

onMounted(() => {
  loadRuntime();
});
</script>
