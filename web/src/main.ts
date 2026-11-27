import { createApp } from 'vue';
import { createPinia } from 'pinia';
import App from './App.vue';
import router from './router';
import {
  getPendingRoutePath,
  isChunkLoadError,
  recoverFromChunkError,
  showGlobalRecoveryNotice,
} from './router/chunkRecovery';
import './style.css';

if (typeof window !== 'undefined') {
  window.addEventListener('vite:preloadError', (event) => {
    const recovered = recoverFromChunkError({ targetPath: getPendingRoutePath() });
    if (recovered) {
      event.preventDefault();
      return;
    }
    showGlobalRecoveryNotice('새 버전이 배포되어 화면을 다시 불러와야 합니다. 새로고침해 주세요.');
  });
}

const app = createApp(App);

app.config.errorHandler = (err, _instance, info) => {
  console.error('[Kkumz Web Error]', info, err);
  if (isChunkLoadError(err) && recoverFromChunkError({ targetPath: getPendingRoutePath() })) {
    return;
  }
  showGlobalRecoveryNotice('화면을 처리하는 중 일시적인 오류가 발생했습니다. 새로고침 후 다시 시도해 주세요.');
};

app.use(createPinia());
app.use(router);
app.mount('#app');
