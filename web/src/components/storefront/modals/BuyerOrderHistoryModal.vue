<template>
  <div
    v-if="open"
    class="fixed inset-0 z-50 bg-black/65 backdrop-blur-sm flex items-center justify-center p-4"
    data-testid="sf-buyer-orders-modal"
    @click.self="emit('close')"
  >
    <div
      class="w-full max-w-2xl max-h-[88vh] overflow-y-auto shadow-2xl border"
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
        <div>
          <span
            class="sf-kicker block text-[10px] font-bold uppercase tracking-widest"
            :style="{ color: theme.primaryColor }"
          >
            ORDER TRACKING
          </span>
          <strong class="sf-heading text-base font-bold">주문 · 배송 조회</strong>
        </div>
        <button
          type="button"
          class="px-3 py-1.5 text-xs font-bold sf-btn-outline"
          @click="emit('close')"
        >
          닫기
        </button>
      </div>

      <div class="p-6 space-y-5">
        <div class="grid grid-cols-3 gap-2 p-1 rounded-lg" :style="{ backgroundColor: 'var(--sf-card-alt)' }">
          <button
            type="button"
            class="py-2 text-xs font-bold rounded-md transition"
            :style="tabStyle(activeTab === 'guest')"
            @click="activeTab = 'guest'"
          >
            비회원 주문조회
          </button>
          <button
            type="button"
            class="py-2 text-xs font-bold rounded-md transition"
            :style="tabStyle(activeTab === 'member')"
            @click="switchToMemberTab"
          >
            회원 주문내역
          </button>
          <button
            type="button"
            class="py-2 text-xs font-bold rounded-md transition"
            :style="tabStyle(activeTab === 'cs')"
            @click="switchToCsTab"
          >
            교환 · 1:1 문의
          </button>
        </div>

        <div
          v-if="errorMessage"
          class="p-3 rounded-lg text-xs font-semibold border"
          style="background: #fef2f2; border-color: #fecaca; color: #b91c1c"
        >
          {{ errorMessage }}
        </div>
        <div
          v-if="successMessage"
          class="p-3 rounded-lg text-xs font-semibold border"
          style="background: #ecfdf5; border-color: #a7f3d0; color: #047857"
        >
          {{ successMessage }}
        </div>

        <!-- 비회원 주문 조회 -->
        <div v-if="activeTab === 'guest'" class="space-y-4">
          <form class="grid grid-cols-1 sm:grid-cols-3 gap-3" @submit.prevent="handleGuestLookup">
            <input
              v-model="guestForm.orderSn"
              type="text"
              required
              placeholder="주문번호 입력"
              class="px-3.5 py-2.5 text-xs border focus:outline-none"
              :style="inputStyle"
            />
            <input
              v-model="guestForm.receiverPhone"
              type="tel"
              required
              placeholder="수령인 연락처"
              class="px-3.5 py-2.5 text-xs border focus:outline-none"
              :style="inputStyle"
            />
            <button
              type="submit"
              class="py-2.5 text-xs font-bold sf-btn-primary disabled:opacity-50"
              :disabled="loadingGuest"
            >
              {{ loadingGuest ? '조회 중...' : '주문 조회' }}
            </button>
          </form>

          <div v-if="guestOrder" class="sf-card-alt p-5 space-y-3 text-xs">
            <div class="flex flex-wrap items-center justify-between gap-2 pb-3 border-b" :style="{ borderColor: 'var(--sf-border)' }">
              <strong class="sf-mono text-sm">주문번호 {{ guestOrder.orderSn }}</strong>
              <span
                class="px-2.5 py-0.5 rounded-full text-[11px] font-bold text-white"
                :style="{ backgroundColor: theme.primaryColor }"
              >
                {{ formatOrderStatus(guestOrder.status) }}
              </span>
            </div>
            <div class="grid grid-cols-2 gap-2">
              <div><span class="opacity-70">수령인:</span> <strong>{{ guestOrder.receiverName }}</strong></div>
              <div><span class="opacity-70">결제금액:</span> <strong>{{ formatKrw(guestOrder.payAmount) }}</strong></div>
              <div v-if="guestOrder.deliveryCompany" class="col-span-2">
                <span class="opacity-70">배송정보:</span> {{ guestOrder.deliveryCompany }} ({{ guestOrder.deliverySn || '송장 등록 대기' }})
              </div>
            </div>
            <div v-if="Array.isArray(guestOrder.items) && guestOrder.items.length" class="pt-2 border-t space-y-1.5" :style="{ borderColor: 'var(--sf-border)' }">
              <div v-for="(item, idx) in guestOrder.items" :key="idx" class="flex justify-between">
                <span>{{ item.productName }} x {{ item.productQuantity }}</span>
                <span class="sf-mono">{{ formatKrw(Number(item.productPrice || 0) * Number(item.productQuantity || 1)) }}</span>
              </div>
            </div>
          </div>
        </div>

        <!-- 회원 주문 내역 -->
        <div v-else-if="activeTab === 'member'" class="space-y-4">
          <div v-if="!buyerProfile" class="py-10 text-center space-y-3">
            <p class="text-xs font-semibold" :style="{ color: 'var(--sf-ink-soft)' }">
              회원 주문내역 확인 및 취소·반품·교환 신청은 스토어 회원 로그인 후 이용 가능합니다.
            </p>
            <button
              type="button"
              class="px-5 py-2.5 text-xs font-bold sf-btn-primary"
              @click="emit('open-auth')"
            >
              스토어 회원 로그인
            </button>
          </div>
          <div v-else-if="loadingMember" class="py-10 text-center text-xs opacity-70">
            주문내역을 불러오고 있습니다...
          </div>
          <div v-else-if="memberOrders.length === 0" class="py-10 text-center text-xs opacity-70">
            주문 내역이 없습니다.
          </div>
          <div v-else class="space-y-3">
            <div v-for="ord in memberOrders" :key="ord.id" class="sf-card-alt p-4 space-y-2.5 text-xs">
              <div class="flex flex-wrap items-center justify-between gap-2">
                <strong class="sf-mono">{{ ord.orderSn }}</strong>
                <span
                  class="px-2 py-0.5 rounded-full text-[11px] font-bold text-white"
                  :style="{ backgroundColor: theme.primaryColor }"
                >
                  {{ formatOrderStatus(ord.status) }}
                </span>
              </div>
              <div class="flex flex-wrap items-center justify-between gap-2 opacity-85">
                <span>결제금액: <strong>{{ formatKrw(ord.payAmount) }}</strong></span>
                <span v-if="ord.deliverySn">{{ ord.deliveryCompany }} · {{ ord.deliverySn }}</span>
              </div>
              <div class="flex flex-wrap gap-2 pt-1">
                <button
                  v-if="Number(ord.status) === 0"
                  type="button"
                  class="px-3 py-1.5 text-[11px] font-bold sf-btn-outline"
                  @click="handleCancelOrder(ord)"
                >
                  주문 취소
                </button>
                <button
                  v-if="Number(ord.status) === 1 || Number(ord.status) === 2 || Number(ord.status) === 3"
                  type="button"
                  class="px-3 py-1.5 text-[11px] font-bold sf-btn-outline"
                  @click="handleApplyReturn(ord)"
                >
                  반품 · 환불 신청
                </button>
                <button
                  v-if="Number(ord.status) === 2 || Number(ord.status) === 3"
                  type="button"
                  class="px-3 py-1.5 text-[11px] font-bold sf-btn-outline"
                  @click="handleApplyExchange(ord)"
                >
                  상품 교환 신청
                </button>
              </div>
            </div>
          </div>
        </div>

        <!-- 교환 내역 & 1:1 고객문의 -->
        <div v-else class="space-y-5 text-xs">
          <form class="sf-card-alt p-4 space-y-2.5" @submit.prevent="handleCreateCsInquiry">
            <strong class="block font-bold">1:1 고객 문의 등록</strong>
            <input
              v-model="csForm.title"
              type="text"
              required
              placeholder="문의 제목 (예: 배송 일정 확인 요청)"
              class="w-full px-3 py-2 border text-xs focus:outline-none"
              :style="inputStyle"
            />
            <input
              v-model="csForm.orderSn"
              type="text"
              placeholder="관련 주문번호 (선택)"
              class="w-full px-3 py-2 border text-xs focus:outline-none"
              :style="inputStyle"
            />
            <textarea
              v-model="csForm.content"
              rows="3"
              required
              placeholder="문의하실 내용을 자세히 적어 주세요."
              class="w-full px-3 py-2 border text-xs focus:outline-none"
              :style="inputStyle"
            ></textarea>
            <button type="submit" class="px-4 py-2 text-xs font-bold sf-btn-primary">
              1:1 문의 접수
            </button>
          </form>

          <div v-if="buyerProfile && myExchanges.length > 0" class="space-y-2">
            <strong class="block font-bold">내 교환 신청 현황</strong>
            <div v-for="ex in myExchanges" :key="ex.id" class="sf-card-alt p-3 space-y-1">
              <div class="flex items-center justify-between">
                <strong class="sf-mono">{{ ex.orderSn }} · {{ ex.productName }}</strong>
                <span class="font-bold">{{ formatExchangeStatus(ex.status) }}</span>
              </div>
              <p class="opacity-80">사유: {{ ex.reason }}</p>
              <p v-if="ex.reshipTrackingSn" class="opacity-80">
                재발송 송장: {{ ex.reshipTrackingCompany }} {{ ex.reshipTrackingSn }}
              </p>
            </div>
          </div>

          <div v-if="buyerProfile && myInquiries.length > 0" class="space-y-2">
            <strong class="block font-bold">내 1:1 문의 내역</strong>
            <div v-for="iq in myInquiries" :key="iq.id" class="sf-card-alt p-3 space-y-1.5">
              <div class="flex items-center justify-between">
                <strong>{{ iq.title }}</strong>
                <span>{{ Number(iq.status) === 1 ? '답변완료' : '답변대기' }}</span>
              </div>
              <p class="opacity-80">{{ iq.content }}</p>
              <div v-if="iq.answerContent" class="p-2 rounded border-l-2" :style="{ borderColor: theme.primaryColor }">
                <strong class="block">판매자 답변</strong>
                <p>{{ iq.answerContent }}</p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue';
import { kkumzApi, shopBuyerApi } from '@/api/kkumzApi';
import { extractErrorMessage, type KkumzEntity } from '@/types/kkumz';
import { formatKrw, type ResolvedThemeSpec } from '../storefrontTypes';

const props = defineProps<{
  open: boolean;
  siteSlug: string;
  shopSiteId?: number | string | null;
  buyerProfile: KkumzEntity | null;
  theme: ResolvedThemeSpec;
}>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'open-auth'): void;
}>();

const activeTab = ref<'guest' | 'member' | 'cs'>('guest');
const loadingGuest = ref(false);
const loadingMember = ref(false);
const errorMessage = ref('');
const successMessage = ref('');
const guestOrder = ref<KkumzEntity | null>(null);
const memberOrders = ref<KkumzEntity[]>([]);
const myExchanges = ref<KkumzEntity[]>([]);
const myInquiries = ref<KkumzEntity[]>([]);
const guestForm = reactive({ orderSn: '', receiverPhone: '' });
const csForm = reactive({ title: '', orderSn: '', content: '' });

const EXCHANGE_STATUS_MAP: Record<number, string> = {
  0: '교환 대기',
  1: '수거 승인',
  2: '재발송 중',
  3: '교환 완료',
  4: '교환 반려',
};

function formatExchangeStatus(status: unknown): string {
  return EXCHANGE_STATUS_MAP[Number(status)] || `상태 ${status ?? '-'}`;
}

const ORDER_STATUS_MAP: Record<number, string> = {
  0: '결제 대기',
  1: '배송 준비중',
  2: '배송중',
  3: '배송 완료',
  4: '주문 취소',
  5: '무효 주문',
};

function formatOrderStatus(status: unknown): string {
  const num = Number(status);
  return ORDER_STATUS_MAP[num] || `상태 ${status ?? '-'}`;
}

const inputStyle = computed(() => ({
  backgroundColor: 'var(--sf-card-alt)',
  borderColor: 'var(--sf-border-strong)',
  color: 'var(--sf-ink)',
  borderRadius: props.theme.radius,
}));

function tabStyle(active: boolean) {
  return active
    ? { backgroundColor: props.theme.primaryColor, color: '#ffffff' }
    : { backgroundColor: 'transparent', color: 'var(--sf-ink-soft)' };
}

async function handleGuestLookup() {
  errorMessage.value = '';
  successMessage.value = '';
  loadingGuest.value = true;
  try {
    guestOrder.value = await kkumzApi.lookupGuestCommerceOrder(props.siteSlug, {
      orderSn: guestForm.orderSn.trim(),
      receiverPhone: guestForm.receiverPhone.trim(),
    });
  } catch (err) {
    guestOrder.value = null;
    errorMessage.value = extractErrorMessage(err, '일치하는 주문 정보를 찾을 수 없습니다.');
  } finally {
    loadingGuest.value = false;
  }
}

async function loadMemberOrders() {
  if (!props.buyerProfile) return;
  errorMessage.value = '';
  loadingMember.value = true;
  try {
    const res = await shopBuyerApi.listOrders(props.siteSlug, props.shopSiteId);
    memberOrders.value = Array.isArray(res?.list)
      ? res.list
      : Array.isArray(res?.records)
        ? res.records
        : [];
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '회원 주문내역을 불러오지 못했습니다.');
  } finally {
    loadingMember.value = false;
  }
}

function switchToMemberTab() {
  activeTab.value = 'member';
  if (props.buyerProfile) {
    loadMemberOrders();
  }
}

async function loadCsData() {
  if (!props.buyerProfile) return;
  try {
    const [exList, iqList] = await Promise.all([
      shopBuyerApi.listExchanges(props.siteSlug, props.shopSiteId),
      shopBuyerApi.listInquiries(props.siteSlug, props.shopSiteId, { mineOnly: true }),
    ]);
    myExchanges.value = Array.isArray(exList) ? exList : [];
    myInquiries.value = Array.isArray(iqList) ? iqList : [];
  } catch {
    // ignore partial fetch error
  }
}

function switchToCsTab() {
  activeTab.value = 'cs';
  if (props.buyerProfile) {
    loadCsData();
  }
}

async function handleApplyExchange(ord: KkumzEntity) {
  const firstItem = Array.isArray(ord.orderItemList) && ord.orderItemList.length > 0 ? ord.orderItemList[0] : null;
  errorMessage.value = '';
  successMessage.value = '';
  try {
    await shopBuyerApi.createExchange(props.siteSlug, props.shopSiteId, {
      orderId: Number(ord.id),
      productId: Number(firstItem?.productId || 0),
      quantity: Number(firstItem?.productQuantity || 1),
      reason: '상품 옵션 변경 및 교환 요청',
      description: '스토어프론트 주문조회 화면에서 교환 신청',
    });
    successMessage.value = `주문(${ord.orderSn}) 교환 신청이 접수되었습니다.`;
    await loadCsData();
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '교환 신청 처리에 실패했습니다.');
  }
}

async function handleCreateCsInquiry() {
  if (!csForm.title.trim() || !csForm.content.trim()) return;
  errorMessage.value = '';
  successMessage.value = '';
  try {
    await shopBuyerApi.createInquiry(props.siteSlug, props.shopSiteId, {
      inquiryType: 'CS_1ON1',
      orderSn: csForm.orderSn.trim() || undefined,
      title: csForm.title.trim(),
      content: csForm.content.trim(),
    });
    csForm.title = '';
    csForm.orderSn = '';
    csForm.content = '';
    successMessage.value = '1:1 고객 문의가 정상적으로 접수되었습니다.';
    await loadCsData();
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '문의 접수에 실패했습니다.');
  }
}

async function handleCancelOrder(ord: KkumzEntity) {
  errorMessage.value = '';
  successMessage.value = '';
  try {
    await shopBuyerApi.cancelOrder(props.siteSlug, props.shopSiteId, Number(ord.id));
    successMessage.value = `주문(${ord.orderSn})이 취소되었습니다.`;
    await loadMemberOrders();
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '주문 취소 처리에 실패했습니다.');
  }
}

async function handleApplyReturn(ord: KkumzEntity) {
  const firstItem = Array.isArray(ord.orderItemList) && ord.orderItemList.length > 0 ? ord.orderItemList[0] : null;
  errorMessage.value = '';
  successMessage.value = '';
  try {
    await shopBuyerApi.applyReturn(props.siteSlug, props.shopSiteId, {
      orderId: Number(ord.id),
      productId: Number(firstItem?.productId || 0),
      orderSn: String(ord.orderSn || ''),
      returnName: String(ord.receiverName || props.buyerProfile?.nickname || '구매자'),
      returnPhone: String(ord.receiverPhone || props.buyerProfile?.phone || ''),
      reason: '고객 변심 및 반품 요청',
      description: '스토어프론트 주문조회 화면에서 반품 신청',
    });
    successMessage.value = `주문(${ord.orderSn}) 반품·환불 신청이 접수되었습니다.`;
    await loadMemberOrders();
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '반품 신청 처리에 실패했습니다.');
  }
}

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen && props.buyerProfile) {
      activeTab.value = 'member';
      loadMemberOrders();
    }
  },
);
</script>
