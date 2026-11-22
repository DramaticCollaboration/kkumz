import { createApp } from 'vue';
import { createPinia } from 'pinia';
import App from './App.vue';
import router from './router';
import './style.css';

function showGlobalRecoveryNotice(message: string): void {
  if (typeof document === 'undefined') return;
  if (document.getElementById('kkumz-global-error-toast')) return;
  const el = document.createElement('div');
  el.id = 'kkumz-global-error-toast';
  el.setAttribute('role', 'alert');
  el.style.cssText =
    'position:fixed;left:16px;right:16px;bottom:20px;max-width:460px;margin:0 auto;z-index:99999;background:#0f172a;color:#f8fafc;padding:12px 16px;border-radius:10px;font-size:13px;display:flex;align-items:center;justify-content:space-between;gap:12px;box-shadow:0 12px 32px rgba(15,23,42,0.28);';
  const span = document.createElement('span');
  span.textContent = message;
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.textContent = '새로고침';
  btn.style.cssText =
    'padding:5px 10px;border-radius:6px;border:1px solid #475569;background:#1e293b;color:#fff;font-size:12px;font-weight:700;cursor:pointer;white-space:nowrap;';
  btn.addEventListener('click', () => window.location.reload());
  el.appendChild(span);
  el.appendChild(btn);
  document.body.appendChild(el);
  window.setTimeout(() => el.remove(), 8000);
}

const app = createApp(App);

app.config.errorHandler = (err, _instance, info) => {
  console.error('[Kkumz Web Error]', info, err);
  showGlobalRecoveryNotice('화면을 처리하는 중 일시적인 오류가 발생했습니다. 새로고침 후 다시 시도해 주세요.');
};

app.use(createPinia());
app.use(router);
app.mount('#app');
