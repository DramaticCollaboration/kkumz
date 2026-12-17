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
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { kkumzApi } from '@/api/kkumzApi';
import { extractErrorMessage, type KkumzEntity, type KkumzRecord } from '@/types/kkumz';
import {
  KKUMZ_BRIDGE_CHANNEL,
  KKUMZ_BRIDGE_REPLY_CHANNEL,
  assembleSandboxedHtmlDocument,
  extractWebIdeFiles,
} from './kkumzRuntimeBridge';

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

const assembledSrcDoc = computed(() => {
  const files = extractWebIdeFiles(props.runtime);
  return assembleSandboxedHtmlDocument(props.runtime, files);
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
      requestId,
      ok,
      data,
      error,
    },
    '*',
  );
}

async function handleBridgeMessage(event: MessageEvent) {
  const iframeWin = sandboxIframeRef.value?.contentWindow;
  if (!iframeWin || event.source !== iframeWin) return;
  const msg = event.data as {
    channel?: string;
    requestId?: string;
    action?: string;
    payload?: KkumzRecord;
  };
  if (!msg || msg.channel !== KKUMZ_BRIDGE_CHANNEL || !msg.requestId || !msg.action) {
    return;
  }

  const slug = String(props.runtime?.siteSlug || '');
  if (!slug) {
    sendBridgeReply(msg.requestId, false, undefined, '사이트 슬러그 정보를 찾을 수 없습니다.');
    return;
  }

  const payload = msg.payload || {};
  try {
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
      const res = await kkumzApi.createCommerceOrder(slug, {
        productId: Number(payload.productId || 0),
        quantity: Number(payload.quantity || 1),
        receiverName: String(payload.receiverName || '').trim(),
        receiverPhone: String(payload.receiverPhone || '').trim(),
        receiverAddress: String(payload.receiverAddress || '').trim(),
        note: payload.note ? String(payload.note) : undefined,
        discountAmount: payload.discountAmount ? Number(payload.discountAmount) : undefined,
      });
      sendBridgeReply(msg.requestId, true, res);
      emit('order-created', res);
      showBridgeNotice('success', '주문이 정상적으로 생성되었습니다.');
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
