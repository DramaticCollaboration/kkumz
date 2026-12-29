<template>
  <div
    v-if="open && docType"
    class="fixed inset-0 z-50 bg-black/65 backdrop-blur-sm flex items-center justify-center p-4"
    data-testid="sf-legal-doc-modal"
    @click.self="emit('close')"
  >
    <div
      class="w-full max-w-2xl max-h-[85vh] overflow-y-auto shadow-2xl border"
      :style="{
        backgroundColor: 'var(--sf-card)',
        borderColor: 'var(--sf-border)',
        color: 'var(--sf-ink)',
        borderRadius: 'var(--sf-radius-lg)',
      }"
    >
      <div
        class="sticky top-0 z-10 px-6 py-4 flex items-center justify-between border-b backdrop-blur-md"
        :style="{ backgroundColor: 'var(--sf-header-bg)', borderColor: 'var(--sf-border)' }"
      >
        <strong class="sf-heading text-base font-bold">{{ titleText }}</strong>
        <button
          type="button"
          class="px-3 py-1.5 text-xs font-bold sf-btn-outline"
          @click="emit('close')"
        >
          닫기
        </button>
      </div>
      <div class="p-6 text-xs sm:text-sm leading-relaxed whitespace-pre-line space-y-4">
        <p>{{ contentText }}</p>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue';

export type LegalDocType = 'terms' | 'privacy' | 'refund';

const props = defineProps<{
  open: boolean;
  docType: LegalDocType | null;
  brandName: string;
  legalDocs?: Record<string, any> | null;
  businessInfo?: Record<string, any> | null;
}>();

const emit = defineEmits<{
  (e: 'close'): void;
}>();

const TITLE_BY_TYPE: Record<LegalDocType, string> = {
  terms: '이용약관',
  privacy: '개인정보처리방침',
  refund: '청약철회 및 환불 안내',
};

const titleText = computed(() => (props.docType ? TITLE_BY_TYPE[props.docType] : '법적 고지'));

const contentText = computed(() => {
  const docs = props.legalDocs || {};
  const biz = props.businessInfo || {};
  const merchantName = String(biz.companyName || props.brandName || '판매자');
  if (props.docType === 'terms') {
    return (
      String(docs.termsOfService || docs.terms || '').trim() ||
      `${merchantName} 전자상거래 이용약관은 전자상거래 등에서의 소비자보호에 관한 법률 및 관련 법령을 준수합니다. 상품 주문·결제·배송·청약철회에 관한 세부 기준은 판매자 고지 정책을 따릅니다.`
    );
  }
  if (props.docType === 'privacy') {
    return (
      String(docs.privacyPolicy || docs.privacy || '').trim() ||
      `${merchantName}은 주문 처리, 상품 배송, 고객 상담 및 법령상 의무 이행을 위해 최소한의 개인정보(성명, 연락처, 배송지 주소)를 수집·이용하며 목적 달성 후 지체 없이 파기합니다.`
    );
  }
  return (
    String(docs.refundPolicy || docs.withdrawalNotice || docs.refund || '').trim() ||
    `소비자는 재화 등을 공급받은 날부터 7일 이내에 청약철회 및 교환·반품을 요청할 수 있습니다. 표시·광고 내용과 다르거나 계약 내용과 다르게 이행된 경우 공급받은 날부터 3개월 이내 또는 사실을 안 날부터 30일 이내에 청약철회가 가능합니다.`
  );
});
</script>
