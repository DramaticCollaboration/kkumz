<template>
  <Teleport to="body">
    <div
      v-if="open && siteRuntime"
      class="publish-modal-backdrop"
      role="dialog"
      aria-modal="true"
      aria-labelledby="publish-modal-title"
      data-testid="studio-publish-modal"
      @click.self="!busy && emit('close')"
    >
      <div class="publish-modal-card">
        <div class="publish-modal-head">
          <div>
            <span class="publish-modal-kicker">라이브 공개</span>
            <h3 id="publish-modal-title">내 브랜드 사이트를 공개할까요?</h3>
          </div>
          <button
            type="button"
            class="publish-modal-close"
            aria-label="닫기"
            :disabled="busy"
            @click="emit('close')"
          >
            닫기
          </button>
        </div>

        <div class="publish-modal-body">
          <div class="publish-url-summary">
            <span class="publish-url-label">공개될 내 사이트 주소</span>
            <code class="publish-url-code">/s/{{ siteRuntime.siteSlug }}</code>
          </div>

          <div class="publish-field">
            <label>공개 범위 선택</label>
            <div class="visibility-options">
              <label
                class="visibility-card"
                :class="{ selected: deployForm.visibility === 'PUBLIC' }"
              >
                <input
                  v-model="deployForm.visibility"
                  type="radio"
                  value="PUBLIC"
                  name="publish-visibility"
                />
                <div>
                  <strong>전체 공개 · 쇼케이스 피드 노출</strong>
                  <p>꿈즈 쇼케이스에 소개되고 누구나 방문·주문·팀원 지원을 할 수 있습니다.</p>
                </div>
              </label>
              <label
                class="visibility-card"
                :class="{ selected: deployForm.visibility === 'UNLISTED' }"
              >
                <input
                  v-model="deployForm.visibility"
                  type="radio"
                  value="UNLISTED"
                  name="publish-visibility"
                />
                <div>
                  <strong>일부 공개 · 링크 보유자만 접속</strong>
                  <p>쇼케이스에는 노출되지 않으며, 주소를 공유한 사람만 열람할 수 있습니다.</p>
                </div>
              </label>
            </div>
          </div>

          <div class="publish-field">
            <label for="publish-release-note">오픈 메모 (선택)</label>
            <input
              id="publish-release-note"
              v-model="deployForm.releaseNote"
              type="text"
              placeholder="예: 첫 공식 오픈 · 대표 상품 및 브랜드 소개 반영"
            />
          </div>
        </div>

        <div class="publish-modal-footer">
          <button
            type="button"
            class="secondary-btn"
            :disabled="busy"
            @click="emit('close')"
          >
            조금 더 다듬기
          </button>
          <button
            type="button"
            class="primary-btn"
            data-testid="confirm-publish-modal-btn"
            :disabled="busy"
            @click="emit('confirm')"
          >
            {{ busy ? '공개 반영 중...' : '지금 바로 공개하기' }}
          </button>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue';
import type { KkumzEntity } from '@/types/kkumz';

const props = defineProps<{
  open: boolean;
  busy: boolean;
  siteRuntime: KkumzEntity | null;
  deployForm: {
    deployMode: string;
    releaseNote: string;
    visibility: string;
    customDomain: string;
  };
}>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'confirm'): void;
}>();

function onKeydown(e: KeyboardEvent) {
  if (e.key === 'Escape' && props.open && !props.busy) {
    emit('close');
  }
}

onMounted(() => {
  window.addEventListener('keydown', onKeydown);
});

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown);
});
</script>

<style scoped>
.publish-modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 1000;
  background: rgba(15, 23, 42, 0.62);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}

.publish-modal-card {
  width: 100%;
  max-width: 500px;
  background: #ffffff;
  color: #0f172a;
  border-radius: 20px;
  border: 1px solid #e2e8f0;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.24);
  overflow: hidden;
}

.publish-modal-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 20px 24px 14px;
  border-bottom: 1px solid #f1f5f9;
}

.publish-modal-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: #4f46e5;
  margin-bottom: 4px;
}

.publish-modal-head h3 {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
}

.publish-modal-close {
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  color: #475569;
  border-radius: 8px;
  padding: 4px 10px;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}

.publish-modal-body {
  padding: 18px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.publish-url-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 12px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}

.publish-url-label {
  font-size: 12px;
  font-weight: 700;
  color: #475569;
}

.publish-url-code {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 13px;
  font-weight: 800;
  color: #4f46e5;
}

.publish-field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.publish-field > label {
  font-size: 12px;
  font-weight: 800;
  color: #334155;
}

.publish-field input[type='text'] {
  width: 100%;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid #cbd5e1;
  font-size: 13px;
  color: #0f172a;
}

.visibility-options {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.visibility-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 12px;
  border: 1.5px solid #e2e8f0;
  background: #ffffff;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.visibility-card.selected {
  border-color: #4f46e5;
  background: #eef2ff;
}

.visibility-card input {
  margin-top: 3px;
}

.visibility-card strong {
  display: block;
  font-size: 13px;
  font-weight: 800;
  color: #0f172a;
}

.visibility-card p {
  margin: 3px 0 0;
  font-size: 12px;
  color: #475569;
  line-height: 1.45;
}

.publish-modal-footer {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  padding: 14px 24px 20px;
  border-top: 1px solid #f1f5f9;
}

.secondary-btn {
  padding: 9px 16px;
  border-radius: 10px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #334155;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.primary-btn {
  padding: 9px 18px;
  border-radius: 10px;
  border: none;
  background: #4f46e5;
  color: #ffffff;
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
}
.primary-btn:hover:not(:disabled) {
  background: #4338ca;
}
.primary-btn:disabled,
.secondary-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
