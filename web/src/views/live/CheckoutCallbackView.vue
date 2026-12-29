<template>
  <div class="min-h-screen flex items-center justify-center bg-slate-50 px-4 py-12">
    <div class="max-w-lg w-full bg-white border border-slate-200 rounded-2xl shadow-lg p-8 space-y-6">
      <div v-if="processing" class="text-center space-y-3 py-6">
        <div class="w-10 h-10 mx-auto rounded-full border-3 border-slate-200 border-t-indigo-600 animate-spin"></div>
        <h1 class="text-lg font-bold text-slate-900">결제 승인 결과를 확인하고 있습니다</h1>
        <p class="text-xs text-slate-500">창을 닫지 말고 잠시만 기다려 주세요.</p>
      </div>

      <div v-else-if="confirmed" class="space-y-4">
        <span class="inline-block px-3 py-1 rounded-full bg-emerald-100 text-emerald-700 text-xs font-bold">
          결제 완료
        </span>
        <h1 class="text-2xl font-extrabold text-slate-900">주문이 정상적으로 결제되었습니다</h1>
        <div class="bg-slate-50 border border-slate-200 rounded-xl p-4 space-y-2 text-xs text-slate-700">
          <div class="flex justify-between">
            <span class="text-slate-500">주문번호</span>
            <strong class="font-mono">{{ orderSn }}</strong>
          </div>
          <div v-if="confirmedData?.payAmount !== undefined" class="flex justify-between">
            <span class="text-slate-500">결제금액</span>
            <strong>{{ Number(confirmedData.payAmount).toLocaleString() }}원</strong>
          </div>
          <div v-if="confirmedData?.method || confirmedData?.paymentMethod" class="flex justify-between">
            <span class="text-slate-500">결제수단</span>
            <strong>{{ confirmedData.method || confirmedData.paymentMethod }}</strong>
          </div>
        </div>
        <button
          type="button"
          class="w-full py-3 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-sm font-bold transition"
          @click="goStorefront"
        >
          스토어로 돌아가기
        </button>
      </div>

      <div v-else class="space-y-4">
        <span class="inline-block px-3 py-1 rounded-full bg-rose-100 text-rose-700 text-xs font-bold">
          결제 실패 · 취소
        </span>
        <h1 class="text-2xl font-extrabold text-slate-900">결제가 완료되지 않았습니다</h1>
        <p class="text-sm text-slate-600 leading-relaxed">
          {{ errorMessage || '결제 승인 과정에서 오류가 발생했거나 사용자가 결제를 취소했습니다.' }}
        </p>
        <div v-if="orderSn" class="text-xs text-slate-500 font-mono">
          주문번호: {{ orderSn }}
        </div>
        <button
          type="button"
          class="w-full py-3 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-sm font-bold transition"
          @click="goStorefront"
        >
          스토어로 돌아가기
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { kkumzApi } from '@/api/kkumzApi';
import { extractErrorMessage, type KkumzEntity } from '@/types/kkumz';

const route = useRoute();
const router = useRouter();

const siteSlug = String(route.params.siteSlug || '');
const isFailRoute = route.path.endsWith('/checkout/fail');
const orderSn = ref(String(route.query.orderId || route.query.orderSn || ''));
const paymentKey = String(route.query.paymentKey || '');

const processing = ref(!isFailRoute);
const confirmed = ref(false);
const confirmedData = ref<KkumzEntity | null>(null);
const errorMessage = ref(String(route.query.message || ''));

function goStorefront() {
  if (siteSlug) {
    router.replace({ name: 'LiveSiteRendererView', params: { siteSlug } });
  } else {
    router.replace('/feed');
  }
}

onMounted(async () => {
  if (isFailRoute) {
    processing.value = false;
    confirmed.value = false;
    return;
  }
  if (!siteSlug || !paymentKey || !orderSn.value) {
    processing.value = false;
    confirmed.value = false;
    errorMessage.value = '결제 승인에 필요한 주문번호 또는 결제 키가 누락되었습니다.';
    return;
  }
  try {
    const res = await kkumzApi.confirmCommerceOrderPayment(siteSlug, {
      paymentKey,
      orderSn: orderSn.value,
    });
    confirmedData.value = res;
    confirmed.value = true;
    try {
      window.localStorage.removeItem(`kkumz_cart_${siteSlug}`);
    } catch {
      // ignore storage clear error
    }
  } catch (err) {
    confirmed.value = false;
    errorMessage.value = extractErrorMessage(err, 'PG 결제 최종 승인 확인에 실패했습니다.');
  } finally {
    processing.value = false;
  }
});
</script>
