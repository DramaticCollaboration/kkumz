<template>
  <div v-if="kkumzAuth.authModalOpen" class="auth-modal-backdrop" @click.self="closeAuthModal">
    <div class="auth-modal-card">
      <div class="auth-modal-top">
        <div>
          <span class="auth-brand-pill">꿈즈 Kkumz 계정 인증</span>
          <h3>{{ kkumzAuth.authModalTab === 'login' ? '메이커 로그인' : '신규 메이커 회원가입' }}</h3>
          <p class="auth-sub">
            {{
              kkumzAuth.authModalHint ||
              '본인이 만든 브랜드 사이트만 안전하게 수정·배포하고 팀원을 모집할 수 있습니다.'
            }}
          </p>
        </div>
        <button type="button" class="auth-close-btn" @click="closeAuthModal">닫기</button>
      </div>

      <div class="auth-tabs">
        <button
          type="button"
          :class="{ active: kkumzAuth.authModalTab === 'login' }"
          @click="switchAuthTab('login')"
        >
          로그인
        </button>
        <button
          type="button"
          :class="{ active: kkumzAuth.authModalTab === 'register' }"
          @click="switchAuthTab('register')"
        >
          회원가입
        </button>
      </div>

      <div v-if="authError" class="auth-error-banner">{{ authError }}</div>

      <!-- 로그인 탭 -->
      <form v-if="kkumzAuth.authModalTab === 'login'" class="auth-form" @submit.prevent="submitLogin">
        <label class="auth-field">
          <span>아이디</span>
          <input
            v-model="loginForm.username"
            type="text"
            placeholder="예: soyeon.jeju"
            autocomplete="username"
            required
          />
        </label>
        <label class="auth-field">
          <span>비밀번호</span>
          <input
            ref="loginPasswordInput"
            v-model="loginForm.password"
            type="password"
            placeholder="비밀번호 입력"
            autocomplete="current-password"
            required
          />
        </label>

        <!-- 보안 캡차 (서버 AuthCaptchaPolicy 정책 연동) -->
        <div v-if="captchaEnabled" class="auth-captcha-box">
          <div class="auth-captcha-head">
            <span>보안문자 확인</span>
            <span class="auth-captcha-refresh" role="button" tabindex="0" @click="refreshCaptcha" @keydown.enter="refreshCaptcha">
              새 이미지
            </span>
          </div>
          <div class="auth-captcha-row">
            <input
              v-model="loginForm.captcha"
              name="captcha"
              type="text"
              placeholder="보안문자 입력"
              autocomplete="off"
              :required="captchaEnabled"
            />
            <div class="auth-captcha-img-wrap" title="보안문자 갱신" @click="refreshCaptcha">
              <img v-if="captchaImage" :src="captchaImage" alt="보안문자" class="auth-captcha-img" />
              <span v-else class="auth-captcha-loading">불러오는 중</span>
            </div>
          </div>
        </div>

        <button type="submit" class="auth-submit-btn" :disabled="authSubmitting">
          {{ authSubmitting ? '인증 중...' : '로그인' }}
        </button>

        <div v-if="isDemoMode" class="quick-demo-box">
          <div class="quick-demo-head">
            <strong>체험 계정으로 둘러보기</strong>
            <span>클릭 시 샘플 브랜드 체험 계정 선택</span>
          </div>
          <div class="quick-demo-grid">
            <button
              v-for="acc in demoAccounts"
              :key="acc.username"
              type="button"
              class="quick-demo-item"
              :disabled="authSubmitting"
              @click="quickLoginAs(acc.username)"
            >
              <div class="qd-top">
                <strong>{{ acc.realname }}</strong>
                <span class="qd-role">{{ acc.badge }}</span>
              </div>
              <div class="qd-brand">{{ acc.brandName }}</div>
              <code class="qd-user">@{{ acc.username }}</code>
            </button>
          </div>
        </div>
      </form>

      <!-- 회원가입 탭 -->
      <form v-else class="auth-form" @submit.prevent="submitRegister">
        <div class="auth-form-row">
          <label class="auth-field">
            <span>아이디 (영문·숫자 3~32자) *</span>
            <input
              v-model="registerForm.username"
              type="text"
              placeholder="예: maker.seoul"
              autocomplete="username"
              required
            />
          </label>
          <label class="auth-field">
            <span>이름 / 메이커 활동명 *</span>
            <input
              v-model="registerForm.realname"
              type="text"
              placeholder="예: 이서윤 대표"
              autocomplete="name"
              required
            />
          </label>
        </div>

        <div class="auth-form-row">
          <label class="auth-field">
            <span>비밀번호 (4자 이상) *</span>
            <input
              v-model="registerForm.password"
              type="password"
              placeholder="비밀번호 입력"
              autocomplete="new-password"
              required
            />
          </label>
          <label class="auth-field">
            <span>이메일</span>
            <input
              v-model="registerForm.email"
              type="email"
              placeholder="예: maker@example.com"
              autocomplete="email"
            />
          </label>
        </div>

        <div class="auth-field">
          <span>활동 역할 선택</span>
          <div class="role-select-grid">
            <button
              type="button"
              class="role-option-btn"
              :class="{ active: registerForm.roleCode === 'ROLE_CREATOR' }"
              @click="registerForm.roleCode = 'ROLE_CREATOR'"
            >
              <strong>브랜드 메이커</strong>
              <span>아이디어로 브랜드 사이트 생성 · 운영</span>
            </button>
            <button
              type="button"
              class="role-option-btn"
              :class="{ active: registerForm.roleCode === 'ROLE_DEVELOPER' }"
              @click="registerForm.roleCode = 'ROLE_DEVELOPER'"
            >
              <strong>프론트엔드 개발자</strong>
              <span>팀 합류 · 맞춤 디자인·코드 고도화</span>
            </button>
          </div>
        </div>

        <button type="submit" class="auth-submit-btn" :disabled="authSubmitting">
          {{ authSubmitting ? '가입 처리 중...' : '회원가입 및 바로 시작하기' }}
        </button>
      </form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { extractErrorMessage } from '@/types/kkumz';
import { computed, reactive, ref, watch } from 'vue';
import { closeAuthModal, kkumzApi, kkumzAuth } from '@/api/kkumzApi';

const emit = defineEmits<{
  (e: 'authenticated'): void;
}>();

const isDemoMode = computed(() => import.meta.env.VITE_ENABLE_DEMO_LOGIN === 'true');
const loginPasswordInput = ref<HTMLInputElement | null>(null);
const authSubmitting = ref(false);
const authError = ref('');

const captchaEnabled = ref(true);
const captchaImage = ref('');
const captchaCheckKey = ref<number | null>(null);

const loginForm = reactive({
  username: '',
  password: '',
  captcha: '',
});

const registerForm = reactive({
  username: '',
  password: '',
  realname: '',
  email: '',
  phone: '',
  roleCode: 'ROLE_CREATOR',
});

const demoAccounts = [
  {
    username: 'soyeon.jeju',
    realname: '한소연 대표',
    badge: '체험',
    brandName: '말차 아뜰리에 제주',
  },
  {
    username: 'minjun.maker',
    realname: '박민준 메이커',
    badge: '체험',
    brandName: '데스크 오빗',
  },
  {
    username: 'jihoon.run',
    realname: '정지훈 크루장',
    badge: '체험',
    brandName: '서울 나이트 런 클럽',
  },
  {
    username: 'hajun.roast',
    realname: '최하준 헤드로스터',
    badge: '체험',
    brandName: '빈 크로니클 서울',
  },
];

async function refreshCaptcha() {
  loginForm.captcha = '';
  const key = Date.now();
  captchaCheckKey.value = key;
  try {
    const img = await kkumzApi.getCaptchaImage(key);
    captchaImage.value = typeof img === 'string' && img.startsWith('data:image/') ? img : '';
  } catch {
    captchaImage.value = '';
  }
}

async function loadLoginConfig() {
  try {
    const config = await kkumzApi.getLoginConfig();
    if (config && typeof config.captchaEnabled === 'boolean') {
      captchaEnabled.value = config.captchaEnabled;
    } else {
      captchaEnabled.value = true;
    }
  } catch {
    captchaEnabled.value = true;
  }
  if (captchaEnabled.value) {
    await refreshCaptcha();
  } else {
    captchaImage.value = '';
    captchaCheckKey.value = null;
    loginForm.captcha = '';
  }
}

function switchAuthTab(tab: 'login' | 'register') {
  authError.value = '';
  kkumzAuth.authModalTab = tab;
  if (tab === 'login') {
    void loadLoginConfig();
  }
}

async function completeAuthFlow() {
  const cb = kkumzAuth.onAuthSuccess;
  closeAuthModal();
  emit('authenticated');
  if (cb) {
    await cb();
  }
}

async function submitLogin() {
  authError.value = '';
  authSubmitting.value = true;
  try {
    await kkumzApi.login({
      username: loginForm.username.trim(),
      password: loginForm.password,
      captcha: captchaEnabled.value ? loginForm.captcha.trim() : undefined,
      checkKey: captchaEnabled.value ? captchaCheckKey.value : undefined,
    });
    loginForm.password = '';
    loginForm.captcha = '';
    await completeAuthFlow();
  } catch (e: unknown) {
    authError.value = extractErrorMessage(e, '로그인에 실패했습니다.');
    if (captchaEnabled.value) {
      await refreshCaptcha();
    }
  } finally {
    authSubmitting.value = false;
  }
}

async function quickLoginAs(username: string) {
  const demoPw = (import.meta.env.VITE_DEMO_USER_PW as string) || '';
  loginForm.username = username;
  if (demoPw && !captchaEnabled.value) {
    loginForm.password = demoPw;
    await submitLogin();
  } else {
    loginPasswordInput.value?.focus();
  }
}

async function submitRegister() {
  authError.value = '';
  authSubmitting.value = true;
  try {
    await kkumzApi.register({
      username: registerForm.username.trim(),
      password: registerForm.password,
      realname: registerForm.realname.trim(),
      email: registerForm.email.trim() || undefined,
      phone: registerForm.phone.trim() || undefined,
      roleCode: registerForm.roleCode,
    });
    registerForm.password = '';
    await completeAuthFlow();
  } catch (e: unknown) {
    authError.value = extractErrorMessage(e, '회원가입 처리 중 오류가 발생했습니다.');
  } finally {
    authSubmitting.value = false;
  }
}

watch(
  () => kkumzAuth.authModalOpen,
  (isOpen) => {
    if (isOpen) {
      authError.value = '';
      if (kkumzAuth.authModalTab === 'login') {
        void loadLoginConfig();
      }
    }
  },
  { immediate: true },
);
</script>

<style scoped>
.auth-modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 999;
  background: rgba(15, 23, 42, 0.56);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}
.auth-modal-card {
  width: 100%;
  max-width: 520px;
  max-height: 92vh;
  overflow-y: auto;
  background: #fff;
  border-radius: 22px;
  border: 1px solid #e2e8f0;
  box-shadow: 0 24px 64px rgba(15, 23, 42, 0.24);
  padding: 26px;
}
.auth-modal-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}
.auth-brand-pill {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  color: #4f46e5;
  background: #eef2ff;
  padding: 3px 9px;
  border-radius: 999px;
  margin-bottom: 6px;
}
.auth-modal-top h3 {
  margin: 0;
  font-size: 20px;
  font-weight: 900;
  color: #0f172a;
}
.auth-sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: #64748b;
  line-height: 1.5;
}
.auth-close-btn {
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  color: #475569;
  border-radius: 8px;
  padding: 6px 12px;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
  flex-shrink: 0;
  cursor: pointer;
}
.auth-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
  background: #f1f5f9;
  padding: 4px;
  border-radius: 12px;
  margin: 18px 0 16px;
}
.auth-tabs button {
  padding: 9px 12px;
  border: none;
  border-radius: 9px;
  background: transparent;
  font-size: 13px;
  font-weight: 800;
  color: #64748b;
  cursor: pointer;
}
.auth-tabs button.active {
  background: #fff;
  color: #4f46e5;
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.08);
}
.auth-error-banner {
  margin-bottom: 14px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  font-size: 12px;
  font-weight: 700;
}
.auth-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.auth-form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.auth-field {
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.auth-field span {
  font-size: 12px;
  font-weight: 800;
  color: #334155;
}
.auth-field input {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid #cbd5e1;
  font-size: 13px;
  outline: none;
}
.auth-field input:focus {
  border-color: #4f46e5;
}
.auth-captcha-box {
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.auth-captcha-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 11px;
  font-weight: 700;
  color: #475569;
}
.auth-captcha-refresh {
  color: #4f46e5;
  cursor: pointer;
}
.auth-captcha-refresh:hover {
  text-decoration: underline;
}
.auth-captcha-row {
  display: grid;
  grid-template-columns: 1fr 130px;
  gap: 8px;
  align-items: center;
}
.auth-captcha-row input {
  padding: 9px 12px;
  border-radius: 10px;
  border: 1px solid #cbd5e1;
  font-size: 13px;
  outline: none;
  background: #fff;
}
.auth-captcha-img-wrap {
  height: 40px;
  border-radius: 10px;
  border: 1px solid #cbd5e1;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  overflow: hidden;
}
.auth-captcha-img {
  height: 100%;
  object-fit: contain;
}
.auth-captcha-loading {
  font-size: 11px;
  color: #94a3b8;
}
.role-select-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.role-option-btn {
  text-align: left;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.role-option-btn strong {
  font-size: 13px;
  color: #0f172a;
}
.role-option-btn span {
  font-size: 11px;
  font-weight: 500;
  color: #64748b;
}
.role-option-btn.active {
  border-color: #4f46e5;
  background: #eef2ff;
}
.auth-submit-btn {
  margin-top: 4px;
  padding: 12px 16px;
  border-radius: 11px;
  border: none;
  background: linear-gradient(135deg, #4f46e5, #6366f1);
  color: #fff;
  font-size: 14px;
  font-weight: 800;
  cursor: pointer;
}
.auth-submit-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
.quick-demo-box {
  margin-top: 8px;
  padding-top: 14px;
  border-top: 1px dashed #e2e8f0;
}
.quick-demo-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.quick-demo-head strong {
  font-size: 12px;
  color: #0f172a;
}
.quick-demo-head span {
  font-size: 11px;
  color: #64748b;
}
.quick-demo-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.quick-demo-item {
  text-align: left;
  padding: 9px 11px;
  border-radius: 10px;
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  cursor: pointer;
  transition: all 0.15s ease;
}
.quick-demo-item:hover {
  border-color: #6366f1;
  background: #eef2ff;
}
.qd-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.qd-top strong {
  font-size: 12px;
  color: #0f172a;
}
.qd-role {
  font-size: 10px;
  font-weight: 800;
  color: #4f46e5;
  background: #e0e7ff;
  padding: 1px 6px;
  border-radius: 999px;
}
.qd-brand {
  font-size: 11px;
  color: #334155;
  font-weight: 700;
  margin-top: 3px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.qd-user {
  display: block;
  margin-top: 2px;
  font-size: 10px;
  color: #64748b;
}
@media (max-width: 768px) {
  .auth-modal-card {
    padding: 20px 16px;
  }
  .auth-form-row,
  .quick-demo-grid,
  .role-select-grid {
    grid-template-columns: 1fr;
  }
}
</style>
