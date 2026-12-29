<template>
  <div class="sandboxed-custom-site-shell" data-testid="sandboxed-custom-site-root">
    <div v-if="bridgeFeedback" class="bridge-feedback-bar" :class="bridgeFeedback.type" role="status">
      <span>{{ bridgeFeedback.text }}</span>
      <button type="button" class="bridge-feedback-close" @click="bridgeFeedback = null">닫기</button>
    </div>

    <iframe
      ref="sandboxIframeRef"
      title="Kkumz 맞춤형 반응형 사이트 샌드박스 런타임"
      class="sandboxed-site-iframe"
      sandbox="allow-scripts allow-forms allow-popups"
      referrerpolicy="no-referrer"
      :srcdoc="assembledSrcDoc"
      :style="iframeInlineStyle"
    ></iframe>

    <BuyerAuthModal
      v-if="!previewMode"
      :open="buyerAuthOpen"
      :site-slug="String(runtime?.siteSlug || '')"
      :shop-site-id="runtime?.shopSiteId"
      :brand-name="String(runtime?.brandName || runtime?.siteName || '')"
      :theme="resolvedTheme"
      @close="handleAuthModalClosed"
      @authenticated="handleBuyerAuthenticated"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { kkumzApi, shopBuyerApi } from '@/api/kkumzApi';
import { extractErrorMessage, type KkumzEntity, type KkumzRecord } from '@/types/kkumz';
import BuyerAuthModal from './modals/BuyerAuthModal.vue';
import { resolveThemeSpec } from './storefrontTypes';
import {
  KKUMZ_BRIDGE_CHANNEL,
  KKUMZ_BRIDGE_REPLY_CHANNEL,
  assembleSandboxedHtmlDocument,
  extractWebIdeFiles,
  generateBridgeNonce,
} from './kkumzRuntimeBridge';

interface BespokeCartEntry {
  productId: number;
  skuId?: number;
  name: string;
  unitPrice: number;
  quantity: number;
  selectedOption?: string;
  pic?: string;
}

const props = defineProps<{
  runtime: KkumzEntity;
  previewMode?: boolean;
  iframeStyle?: Record<string, string>;
}>();

const emit = defineEmits<{
  (e: 'form-submitted', result: KkumzEntity): void;
  (e: 'order-created', result: KkumzEntity): void;
}>();

const sandboxIframeRef = ref<HTMLIFrameElement | null>(null);
const bridgeFeedback = ref<{ type: 'success' | 'error'; text: string } | null>(null);
const bridgeNonce = ref<string>(generateBridgeNonce());
const buyerAuthOpen = ref(false);
const pendingAuthRequestId = ref<string | null>(null);
const resolvedTheme = computed(() => resolveThemeSpec(props.runtime));

const assembledSrcDoc = computed(() => {
  const files = extractWebIdeFiles(props.runtime);
  return assembleSandboxedHtmlDocument(props.runtime, files, undefined, bridgeNonce.value);
});

const iframeInlineStyle = computed<Record<string, string>>(() => {
  if (props.iframeStyle && Object.keys(props.iframeStyle).length > 0) {
    return props.iframeStyle;
  }
  return {
    width: '100%',
    minHeight: '100vh',
    height: '100%',
  };
});

function cartStorageKey(slug: string): string {
  return `kkumz_bespoke_cart_${slug}`;
}

function readCart(slug: string): BespokeCartEntry[] {
  try {
    const raw = localStorage.getItem(cartStorageKey(slug));
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function writeCart(slug: string, items: BespokeCartEntry[]): BespokeCartEntry[] {
  try {
    localStorage.setItem(cartStorageKey(slug), JSON.stringify(items));
  } catch {
    // ignore quota errors
  }
  return items;
}

function showBridgeNotice(type: 'success' | 'error', text: string) {
  bridgeFeedback.value = { type, text };
  setTimeout(() => {
    if (bridgeFeedback.value?.text === text) {
      bridgeFeedback.value = null;
    }
  }, 4500);
}

function sendBridgeReply(requestId: string, ok: boolean, data?: unknown, error?: string) {
  const targetWindow = sandboxIframeRef.value?.contentWindow;
  if (!targetWindow) return;
  targetWindow.postMessage(
    {
      channel: KKUMZ_BRIDGE_REPLY_CHANNEL,
      nonce: bridgeNonce.value,
      requestId,
      ok,
      data,
      error,
    },
    '*',
  );
}

function handleAuthModalClosed() {
  buyerAuthOpen.value = false;
  if (pendingAuthRequestId.value) {
    sendBridgeReply(pendingAuthRequestId.value, true, { authenticated: false, profile: null });
    pendingAuthRequestId.value = null;
  }
}

function handleBuyerAuthenticated(profile: KkumzEntity) {
  buyerAuthOpen.value = false;
  if (pendingAuthRequestId.value) {
    sendBridgeReply(pendingAuthRequestId.value, true, { authenticated: true, profile });
    pendingAuthRequestId.value = null;
  }
}

async function handleCartAction(slug: string, action: string, payload: KkumzRecord): Promise<unknown> {
  const items = readCart(slug);
  if (action === 'CART_GET') {
    return { items, count: items.reduce((s, it) => s + Number(it.quantity || 1), 0) };
  }
  if (action === 'CART_CLEAR') {
    writeCart(slug, []);
    return { items: [], count: 0 };
  }
  const productId = Number(payload.productId || 0);
  const selectedOption = payload.selectedOption ? String(payload.selectedOption) : undefined;
  if (action === 'CART_ADD') {
    if (productId <= 0) throw new Error('유효한 상품 ID가 필요합니다.');
    const qty = Math.max(1, Number(payload.quantity || 1));
    const idx = items.findIndex((it) => it.productId === productId && (it.selectedOption || '') === (selectedOption || ''));
    if (idx >= 0) {
      items[idx].quantity += qty;
    } else {
      items.push({
        productId,
        skuId: payload.skuId ? Number(payload.skuId) : undefined,
        name: String(payload.name || `상품 #${productId}`),
        unitPrice: Number(payload.unitPrice || payload.price || 0),
        quantity: qty,
        selectedOption,
        pic: payload.pic ? String(payload.pic) : undefined,
      });
    }
    writeCart(slug, items);
    return { items, count: items.reduce((s, it) => s + Number(it.quantity || 1), 0) };
  }
  if (action === 'CART_UPDATE') {
    const qty = Math.max(1, Number(payload.quantity || 1));
    const idx = items.findIndex((it) => it.productId === productId && (it.selectedOption || '') === (selectedOption || ''));
    if (idx >= 0) {
      items[idx].quantity = qty;
      writeCart(slug, items);
    }
    return { items, count: items.reduce((s, it) => s + Number(it.quantity || 1), 0) };
  }
  if (action === 'CART_REMOVE') {
    const filtered = items.filter((it) => !(it.productId === productId && (it.selectedOption || '') === (selectedOption || '')));
    writeCart(slug, filtered);
    return { items: filtered, count: filtered.reduce((s, it) => s + Number(it.quantity || 1), 0) };
  }
  throw new Error(`지원하지 않는 장바구니 액션입니다: ${action}`);
}

async function handleBridgeMessage(event: MessageEvent) {
  const iframeWin = sandboxIframeRef.value?.contentWindow;
  if (!iframeWin || event.source !== iframeWin) return;
  if (event.origin !== 'null' && event.origin !== window.location.origin) return;
  const msg = event.data as {
    channel?: string;
    nonce?: string;
    requestId?: string;
    action?: string;
    payload?: KkumzRecord;
  };
  if (!msg || msg.channel !== KKUMZ_BRIDGE_CHANNEL || !msg.requestId || !msg.action) {
    return;
  }
  if (msg.nonce !== bridgeNonce.value) {
    return;
  }

  const slug = String(props.runtime?.siteSlug || '');
  if (!slug) {
    sendBridgeReply(msg.requestId, false, undefined, '사이트 슬러그 정보를 찾을 수 없습니다.');
    return;
  }

  const payload = msg.payload || {};
  try {
    if (msg.action.startsWith('CART_')) {
      const cartRes = await handleCartAction(slug, msg.action, payload);
      sendBridgeReply(msg.requestId, true, cartRes);
      return;
    }

    if (msg.action === 'AUTH_GET_PROFILE') {
      if (!shopBuyerApi.getToken(slug)) {
        sendBridgeReply(msg.requestId, true, { authenticated: false, profile: null });
        return;
      }
      const profile = await shopBuyerApi.getProfile(slug, props.runtime?.shopSiteId);
      sendBridgeReply(msg.requestId, true, { authenticated: Boolean(profile), profile });
      return;
    }

    if (msg.action === 'AUTH_OPEN_LOGIN') {
      if (props.previewMode) {
        sendBridgeReply(msg.requestId, true, { authenticated: false, previewOnly: true });
        return;
      }
      pendingAuthRequestId.value = msg.requestId;
      buyerAuthOpen.value = true;
      return;
    }

    if (msg.action === 'AUTH_LOGOUT') {
      shopBuyerApi.clearToken(slug);
      sendBridgeReply(msg.requestId, true, { authenticated: false });
      return;
    }

    if (msg.action === 'ORDERS_LIST_MINE') {
      const shopSiteId = props.runtime?.shopSiteId ? Number(props.runtime.shopSiteId) : undefined;
      const listRes = await shopBuyerApi.listOrders(slug, shopSiteId);
      sendBridgeReply(msg.requestId, true, listRes);
      return;
    }

    if (msg.action === 'PRODUCT_REVIEWS') {
      const pid = Number(payload.productId || 0);
      if (pid > 0 && !props.previewMode) {
        const shopSiteId = props.runtime?.shopSiteId ? Number(props.runtime.shopSiteId) : undefined;
        const liveReviews = await shopBuyerApi.listProductReviews(slug, shopSiteId, pid);
        sendBridgeReply(msg.requestId, true, liveReviews);
        return;
      }
      const reviews = Array.isArray(props.runtime?.reviews)
        ? (props.runtime.reviews as KkumzEntity[]).filter((r) => !pid || Number(r.productId) === pid)
        : [];
      sendBridgeReply(msg.requestId, true, reviews);
      return;
    }

    if (msg.action === 'SUBMIT_FORM') {
      if (props.previewMode) {
        const previewRes = {
          previewOnly: true,
          message: '미리보기 모드입니다. 사이트 배포 후 방문객 문의가 실제 백엔드에 저장됩니다.',
        };
        sendBridgeReply(msg.requestId, true, previewRes);
        showBridgeNotice('success', previewRes.message);
        return;
      }
      const applicantName = String(payload.applicantName || payload.name || '').trim();
      const phone = String(payload.phone || payload.contact || payload.email || '').trim();
      const optionValue = String(payload.optionValue || payload.projectType || payload.category || '').trim();
      const messageText = String(payload.message || payload.inquiry || payload.content || '').trim();
      const extraFields =
        payload.extraFields && typeof payload.extraFields === 'object'
          ? (payload.extraFields as KkumzRecord)
          : (payload as KkumzRecord);

      const res = await kkumzApi.submitCmsForm(slug, {
        applicantName: applicantName || '웹사이트 방문자',
        phone: phone || '-',
        optionValue,
        message: messageText,
        extraFields,
      });
      sendBridgeReply(msg.requestId, true, res);
      emit('form-submitted', res);
      showBridgeNotice('success', '문의·신청 내용이 정상적으로 접수되었습니다.');
      return;
    }

    if (msg.action === 'CREATE_ORDER') {
      if (props.previewMode) {
        const previewRes = {
          previewOnly: true,
          message: '미리보기 모드입니다. 사이트 배포 후 실제 주문 접수가 활성화됩니다.',
        };
        sendBridgeReply(msg.requestId, true, previewRes);
        showBridgeNotice('success', previewRes.message);
        return;
      }
      const items = Array.isArray(payload.items)
        ? (payload.items as Array<Record<string, unknown>>).map((it) => ({
            productId: Number(it.productId || 0),
            skuId: it.skuId ? Number(it.skuId) : undefined,
            quantity: Number(it.quantity || 1),
            selectedOption: it.selectedOption ? String(it.selectedOption) : undefined,
          }))
        : undefined;
      const res = await kkumzApi.createCommerceOrder(slug, {
        productId: payload.productId ? Number(payload.productId) : undefined,
        skuId: payload.skuId ? Number(payload.skuId) : undefined,
        quantity: payload.quantity ? Number(payload.quantity) : undefined,
        items,
        receiverName: String(payload.receiverName || '').trim(),
        receiverPhone: String(payload.receiverPhone || '').trim(),
        receiverPostCode: payload.receiverPostCode ? String(payload.receiverPostCode).trim() : undefined,
        receiverAddress: String(payload.receiverAddress || '').trim(),
        couponCode: payload.couponCode ? String(payload.couponCode).trim() : undefined,
        note: payload.note ? String(payload.note) : undefined,
        discountAmount: payload.discountAmount ? Number(payload.discountAmount) : undefined,
        agreedTerms: payload.agreedTerms !== false,
        idempotencyKey: payload.idempotencyKey ? String(payload.idempotencyKey) : undefined,
      });
      if (items && items.length > 0) {
        writeCart(slug, []);
      }
      sendBridgeReply(msg.requestId, true, res);
      emit('order-created', res);
      showBridgeNotice('success', '주문이 정상적으로 생성되었습니다.');
      return;
    }

    if (msg.action === 'CONFIRM_PAYMENT') {
      const res = await kkumzApi.confirmCommerceOrderPayment(slug, {
        paymentKey: String(payload.paymentKey || '').trim(),
        orderSn: String(payload.orderSn || '').trim(),
      });
      sendBridgeReply(msg.requestId, true, res);
      showBridgeNotice('success', '결제 승인이 완료되었습니다.');
      return;
    }

    if (msg.action === 'LOOKUP_ORDER') {
      const res = await kkumzApi.lookupGuestCommerceOrder(slug, {
        orderSn: String(payload.orderSn || '').trim(),
        receiverPhone: payload.receiverPhone ? String(payload.receiverPhone).trim() : undefined,
        guestAccessToken: payload.guestAccessToken ? String(payload.guestAccessToken).trim() : undefined,
      });
      sendBridgeReply(msg.requestId, true, res);
      return;
    }

    if (msg.action === 'SEARCH_PRODUCTS') {
      const res = await kkumzApi.searchCommerceProducts(slug, {
        keyword: payload.keyword ? String(payload.keyword) : undefined,
        categoryId: payload.categoryId ? Number(payload.categoryId) : undefined,
        minPrice: payload.minPrice !== undefined ? Number(payload.minPrice) : undefined,
        maxPrice: payload.maxPrice !== undefined ? Number(payload.maxPrice) : undefined,
        inStockOnly: Boolean(payload.inStockOnly),
        sort: payload.sort !== undefined ? Number(payload.sort) : undefined,
        pageNum: payload.pageNum ? Number(payload.pageNum) : 1,
        pageSize: payload.pageSize ? Number(payload.pageSize) : 20,
      });
      sendBridgeReply(msg.requestId, true, res);
      return;
    }

    if (msg.action === 'VOTE_POLL') {
      const res = await kkumzApi.voteSitePoll(slug, {
        pollKey: payload.pollKey ? String(payload.pollKey) : 'default',
        optionIndex: Number(payload.optionIndex ?? 0),
        optionLabel: payload.optionLabel ? String(payload.optionLabel) : undefined,
      });
      sendBridgeReply(msg.requestId, true, res);
      return;
    }

    if (msg.action === 'ASK_CONCIERGE') {
      const question = String(payload.question || '').trim();
      if (!question) {
        sendBridgeReply(msg.requestId, false, undefined, '질문 내용을 입력해 주세요.');
        return;
      }
      const res = await kkumzApi.askSiteConcierge(slug, question);
      sendBridgeReply(msg.requestId, true, res);
      return;
    }

    sendBridgeReply(msg.requestId, false, undefined, `지원하지 않는 런타임 브릿지 요청입니다: ${msg.action}`);
  } catch (err: unknown) {
    const errMsg = extractErrorMessage(err, '요청을 처리하는 중 오류가 발생했습니다.');
    sendBridgeReply(msg.requestId, false, undefined, errMsg);
    showBridgeNotice('error', errMsg);
  }
}

onMounted(() => {
  window.addEventListener('message', handleBridgeMessage);
});

onBeforeUnmount(() => {
  window.removeEventListener('message', handleBridgeMessage);
});
</script>

<style scoped>
.sandboxed-custom-site-shell {
  position: relative;
  width: 100%;
  height: 100%;
  min-height: 100%;
  background: #ffffff;
}

.sandboxed-site-iframe {
  display: block;
  width: 100%;
  border: none;
  background: #ffffff;
}

.bridge-feedback-bar {
  position: fixed;
  right: 20px;
  bottom: 20px;
  z-index: 60;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 16px;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 600;
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.2);
}

.bridge-feedback-bar.success {
  background: #14532d;
  color: #f8fafc;
}

.bridge-feedback-bar.error {
  background: #991b1b;
  color: #fef2f2;
}

.bridge-feedback-close {
  border: none;
  background: rgba(255, 255, 255, 0.18);
  color: inherit;
  padding: 3px 9px;
  border-radius: 6px;
  font-size: 12px;
  cursor: pointer;
}
</style>
