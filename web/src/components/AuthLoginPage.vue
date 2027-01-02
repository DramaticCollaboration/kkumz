<template>
  <section class="kkumz-login-page">
    <div class="kkumz-login-card">
      <div class="login-brand-head">
        <span class="login-kicker">KKUMZ CREATOR STUDIO</span>
        <h1>꿈즈 스튜디오 로그인</h1>
        <p>내 브랜드 워크스페이스와 AI 멀티사이트 스튜디오를 이용하려면 로그인해 주세요.</p>
      </div>

      <div v-if="errorMsg" class="login-error-alert" role="alert">
        {{ errorMsg }}
      </div>

      <form class="login-form" @submit.prevent="submitLogin">
        <label class="login-field">
          <span>아이디</span>
          <input
            v-model="form.username"
            name="username"
            type="text"
            autocomplete="username"
            placeholder="아이디를 입력해 주세요"
            required
          />
        </label>

        <label class="login-field">
          <span>비밀번호</span>
          <input
            v-model="form.password"
            name="password"
            type="password"
            autocomplete="current-password"
            placeholder="비밀번호를 입력해 주세요"
            required
          />
        </label>

        <div v-if="captchaEnabled" class="login-field">
          <span>보안문자</span>
          <div class="login-captcha-row">
            <input
              v-model="form.captcha"
              name="captcha"
              type="text"
              autocomplete="off"
              placeholder="보안문자를 입력해 주세요"
              required
            />
            <div
              class="login-captcha-img-box"
              role="img"
              tabindex="0"
              aria-label="보안문자 이미지 새로고침"
              @click="refreshCaptcha"
              @keydown.enter.prevent="refreshCaptcha"
            >
              <img v-if="captchaImage" :src="captchaImage" alt="보안문자" class="login-captcha-img" />
              <span v-else class="login-captcha-loading">불러오는 중</span>
            </div>
          </div>
        </div>

        <button type="submit" class="login-submit-btn" :disabled="submitting">
          {{ submitting ? '로그인 중...' : '로그인' }}
        </button>
      </form>

      <div class="login-footer-links">
        <router-link to="/feed" class="login-back-link">쇼케이스 피드로 돌아가기</router-link>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { extractErrorMessage } from '@/types/kkumz';
import { isAuthenticated, kkumzApi } from '@/api/kkumzApi';

const route = useRoute();
const router = useRouter();

const form = ref({
  username: '',
  password: '',
  captcha: '',
});
const submitting = ref(false);
const errorMsg = ref('');
const captchaEnabled = ref(false);
const captchaCheckKey = ref('');
const captchaImage = ref('');

async function loadLoginPolicy() {
  try {
    const cfg = await kkumzApi.getLoginConfig();
    captchaEnabled.value = Boolean(cfg?.captchaEnabled);
    if (captchaEnabled.value) {
      await refreshCaptcha();
    }
  } catch {
    captchaEnabled.value = false;
  }
}

async function refreshCaptcha() {
  captchaCheckKey.value = String(Date.now());
  try {
    captchaImage.value = await kkumzApi.getCaptchaImage(captchaCheckKey.value);
  } catch {
    captchaImage.value = '';
  }
}

function resolveRedirectTarget(): string {
  const raw = typeof route.query.redirect === 'string' ? route.query.redirect.trim() : '';
  if (raw.startsWith('/') && !raw.startsWith('//') && raw !== '/login') {
    return raw;
  }
  return '/workspace';
}

async function submitLogin() {
  errorMsg.value = '';
  if (!form.value.username.trim() || !form.value.password) {
    errorMsg.value = '아이디와 비밀번호를 입력해 주세요.';
    return;
  }
  if (captchaEnabled.value && !form.value.captcha.trim()) {
    errorMsg.value = '보안문자를 입력해 주세요.';
    return;
  }
  submitting.value = true;
  try {
    await kkumzApi.login({
      username: form.value.username.trim(),
      password: form.value.password,
      captcha: captchaEnabled.value ? form.value.captcha.trim() : undefined,
      checkKey: captchaEnabled.value ? captchaCheckKey.value : undefined,
    });
    await router.replace(resolveRedirectTarget());
  } catch (err: unknown) {
    errorMsg.value = extractErrorMessage(err, '로그인에 실패했습니다. 계정 정보를 확인해 주세요.');
    if (captchaEnabled.value) {
      form.value.captcha = '';
      await refreshCaptcha();
    }
  } finally {
    submitting.value = false;
  }
}

onMounted(async () => {
  if (isAuthenticated.value) {
    await router.replace(resolveRedirectTarget());
    return;
  }
  await loadLoginPolicy();
});
</script>

<style scoped>
.kkumz-login-page {
  min-height: 70vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 16px;
}
.kkumz-login-card {
  width: 100%;
  max-width: 440px;
  background: var(--kkumz-surface, #ffffff);
  border: 1px solid var(--kkumz-border, #e2e8f0);
  border-radius: 20px;
  padding: 32px 28px;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.08);
}
.login-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: #4f46e5;
  background: rgba(79, 70, 229, 0.12);
  padding: 3px 10px;
  border-radius: 999px;
  margin-bottom: 10px;
}
.login-brand-head h1 {
  margin: 0;
  font-size: 22px;
  font-weight: 900;
  color: var(--kkumz-text, #0f172a);
}
.login-brand-head p {
  margin: 8px 0 20px;
  font-size: 13px;
  line-height: 1.55;
  color: var(--kkumz-muted, #64748b);
}
.login-error-alert {
  margin-bottom: 14px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
  font-size: 12px;
  font-weight: 700;
}
.login-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.login-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.login-field span {
  font-size: 12px;
  font-weight: 800;
  color: var(--kkumz-text, #334155);
}
.login-field input {
  padding: 11px 13px;
  border-radius: 10px;
  border: 1px solid var(--kkumz-border, #cbd5e1);
  background: var(--kkumz-surface, #ffffff);
  color: var(--kkumz-text, #0f172a);
  font-size: 14px;
  outline: none;
}
.login-field input:focus {
  border-color: #4f46e5;
}
.login-captcha-row {
  display: grid;
  grid-template-columns: 1fr 124px;
  gap: 8px;
  align-items: center;
}
.login-captcha-img-box {
  height: 42px;
  border-radius: 10px;
  border: 1px solid var(--kkumz-border, #cbd5e1);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  overflow: hidden;
  background: #f8fafc;
}
.login-captcha-img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}
.login-captcha-loading {
  font-size: 11px;
  color: #64748b;
}
.login-submit-btn {
  margin-top: 6px;
  padding: 12px 16px;
  border-radius: 11px;
  border: none;
  background-color: #4f46e5;
  background-image: linear-gradient(135deg, #4f46e5, #6366f1);
  color: #ffffff;
  font-size: 14px;
  font-weight: 800;
  cursor: pointer;
}
.login-submit-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
.login-footer-links {
  margin-top: 18px;
  text-align: center;
}
.login-back-link {
  font-size: 12px;
  font-weight: 700;
  color: var(--kkumz-muted, #64748b);
}
.login-back-link:hover {
  color: #4f46e5;
}
</style>
