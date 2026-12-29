<template>
  <div
    v-if="open"
    class="fixed inset-0 z-50 bg-black/65 backdrop-blur-sm flex items-center justify-center p-4"
    data-testid="sf-buyer-auth-modal"
    @click.self="emit('close')"
  >
    <div
      class="w-full max-w-md shadow-2xl border overflow-hidden"
      :style="{
        backgroundColor: 'var(--sf-card)',
        borderColor: 'var(--sf-border)',
        color: 'var(--sf-ink)',
        borderRadius: 'var(--sf-radius-lg)',
      }"
    >
      <div
        class="px-6 py-4 flex items-center justify-between border-b"
        :style="{ borderColor: 'var(--sf-border)' }"
      >
        <div>
          <span
            class="sf-kicker block text-[10px] font-bold uppercase tracking-widest"
            :style="{ color: theme.primaryColor }"
          >
            CUSTOMER ACCOUNT
          </span>
          <strong class="sf-heading text-base font-bold">{{ brandName }} 회원 서비스</strong>
        </div>
        <button
          type="button"
          class="px-3 py-1 text-xs font-bold sf-btn-outline"
          @click="emit('close')"
        >
          닫기
        </button>
      </div>

      <div class="p-6 space-y-5">
        <div class="grid grid-cols-2 gap-2 p-1 rounded-lg" :style="{ backgroundColor: 'var(--sf-card-alt)' }">
          <button
            type="button"
            class="py-2 text-xs font-bold rounded-md transition"
            :style="tabBtnStyle(mode === 'login')"
            @click="mode = 'login'; errorMessage = ''"
          >
            로그인
          </button>
          <button
            type="button"
            class="py-2 text-xs font-bold rounded-md transition"
            :style="tabBtnStyle(mode === 'register')"
            @click="mode = 'register'; errorMessage = ''"
          >
            회원가입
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
          v-if="infoMessage"
          class="p-3 rounded-lg text-xs font-semibold border"
          style="background: #ecfdf5; border-color: #a7f3d0; color: #047857"
        >
          {{ infoMessage }}
        </div>

        <form v-if="mode === 'login'" class="space-y-3.5" @submit.prevent="handleLogin">
          <div>
            <label class="block text-xs font-bold mb-1">아이디</label>
            <input
              v-model="loginForm.username"
              type="text"
              required
              autocomplete="username"
              placeholder="회원 아이디 입력"
              class="w-full px-3.5 py-2.5 text-xs border focus:outline-none"
              :style="inputStyle"
            />
          </div>
          <div>
            <label class="block text-xs font-bold mb-1">비밀번호</label>
            <input
              v-model="loginForm.password"
              type="password"
              required
              autocomplete="current-password"
              placeholder="비밀번호 입력"
              class="w-full px-3.5 py-2.5 text-xs border focus:outline-none"
              :style="inputStyle"
            />
          </div>
          <button
            type="submit"
            class="w-full py-3 text-xs sm:text-sm font-bold sf-btn-primary disabled:opacity-50"
            :disabled="submitting"
          >
            {{ submitting ? '로그인 중...' : '스토어 회원 로그인' }}
          </button>
        </form>

        <form v-else class="space-y-3.5" @submit.prevent="handleRegister">
          <div>
            <label class="block text-xs font-bold mb-1">아이디 *</label>
            <input
              v-model="regForm.username"
              type="text"
              required
              placeholder="영문·숫자 조합 아이디"
              class="w-full px-3.5 py-2.5 text-xs border focus:outline-none"
              :style="inputStyle"
            />
          </div>
          <div>
            <label class="block text-xs font-bold mb-1">비밀번호 (6자 이상) *</label>
            <input
              v-model="regForm.password"
              type="password"
              required
              minlength="6"
              placeholder="비밀번호 입력"
              class="w-full px-3.5 py-2.5 text-xs border focus:outline-none"
              :style="inputStyle"
            />
          </div>
          <div>
            <label class="block text-xs font-bold mb-1">휴대폰 번호 *</label>
            <div class="flex gap-2">
              <input
                v-model="regForm.telephone"
                type="tel"
                required
                placeholder="숫자만 입력"
                class="flex-1 px-3.5 py-2.5 text-xs border focus:outline-none"
                :style="inputStyle"
              />
              <button
                type="button"
                class="px-3 py-2 text-xs font-bold sf-btn-outline shrink-0"
                :disabled="requestingCode || !regForm.telephone.trim()"
                @click="handleRequestCode"
              >
                {{ requestingCode ? '발송 중' : '인증요청' }}
              </button>
            </div>
          </div>
          <div>
            <label class="block text-xs font-bold mb-1">인증번호 *</label>
            <input
              v-model="regForm.authCode"
              type="text"
              required
              placeholder="수신한 6자리 인증번호"
              class="w-full px-3.5 py-2.5 text-xs border focus:outline-none"
              :style="inputStyle"
            />
          </div>
          <button
            type="submit"
            class="w-full py-3 text-xs sm:text-sm font-bold sf-btn-primary disabled:opacity-50"
            :disabled="submitting"
          >
            {{ submitting ? '가입 처리 중...' : '회원가입 완료' }}
          </button>
        </form>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue';
import { shopBuyerApi } from '@/api/kkumzApi';
import { extractErrorMessage, type KkumzEntity } from '@/types/kkumz';
import type { ResolvedThemeSpec } from '../storefrontTypes';

const props = defineProps<{
  open: boolean;
  siteSlug: string;
  shopSiteId?: number | string | null;
  brandName: string;
  theme: ResolvedThemeSpec;
}>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'authenticated', profile: KkumzEntity): void;
}>();

const mode = ref<'login' | 'register'>('login');
const submitting = ref(false);
const requestingCode = ref(false);
const errorMessage = ref('');
const infoMessage = ref('');

const loginForm = reactive({ username: '', password: '' });
const regForm = reactive({ username: '', password: '', telephone: '', authCode: '' });

const inputStyle = computed(() => ({
  backgroundColor: 'var(--sf-card-alt)',
  borderColor: 'var(--sf-border-strong)',
  color: 'var(--sf-ink)',
  borderRadius: props.theme.radius,
}));

function tabBtnStyle(active: boolean) {
  return active
    ? { backgroundColor: props.theme.primaryColor, color: '#ffffff' }
    : { backgroundColor: 'transparent', color: 'var(--sf-ink-soft)' };
}

async function handleLogin() {
  errorMessage.value = '';
  infoMessage.value = '';
  submitting.value = true;
  try {
    await shopBuyerApi.login(props.siteSlug, props.shopSiteId, loginForm.username.trim(), loginForm.password);
    const profile = await shopBuyerApi.getProfile(props.siteSlug, props.shopSiteId);
    emit('authenticated', profile);
    emit('close');
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '로그인 정보를 확인해 주세요.');
  } finally {
    submitting.value = false;
  }
}

async function handleRequestCode() {
  errorMessage.value = '';
  infoMessage.value = '';
  requestingCode.value = true;
  try {
    await shopBuyerApi.requestAuthCode(props.siteSlug, props.shopSiteId, regForm.telephone.trim());
    infoMessage.value = '인증번호가 발송되었습니다. 수신된 번호를 입력해 주세요.';
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '인증번호 발송에 실패했습니다.');
  } finally {
    requestingCode.value = false;
  }
}

async function handleRegister() {
  errorMessage.value = '';
  infoMessage.value = '';
  submitting.value = true;
  try {
    await shopBuyerApi.register(props.siteSlug, props.shopSiteId, {
      username: regForm.username.trim(),
      password: regForm.password,
      telephone: regForm.telephone.trim(),
      authCode: regForm.authCode.trim(),
    });
    infoMessage.value = '회원가입이 완료되었습니다. 가입한 계정으로 로그인해 주세요.';
    loginForm.username = regForm.username.trim();
    loginForm.password = '';
    mode.value = 'login';
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '회원가입 처리 중 오류가 발생했습니다.');
  } finally {
    submitting.value = false;
  }
}
</script>
