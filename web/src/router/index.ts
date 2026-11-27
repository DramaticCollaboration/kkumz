import { createRouter, createWebHistory } from 'vue-router';
import {
  clearPendingRoutePath,
  getPendingRoutePath,
  isChunkLoadError,
  recoverFromChunkError,
  setPendingRoutePath,
  showGlobalRecoveryNotice,
} from './chunkRecovery';

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      redirect: '/feed',
    },
    {
      path: '/feed',
      name: 'FeedView',
      component: () => import('@/views/FeedView.vue'),
      meta: { layout: 'community', title: '쇼케이스 피드' },
    },
    {
      path: '/lounge/:siteSlug?',
      name: 'ProjectLoungeView',
      component: () => import('@/views/ProjectLoungeView.vue'),
      meta: { layout: 'community', title: '팀빌딩 라운지' },
    },
    {
      path: '/workspace',
      name: 'WorkspaceView',
      component: () => import('@/views/WorkspaceView.vue'),
      meta: { layout: 'community', title: '내 워크스페이스' },
    },
    {
      path: '/studio/:ideaId?',
      name: 'StudioView',
      component: () => import('@/views/StudioView.vue'),
      meta: { layout: 'studio', title: 'AI 브랜드·사이트 스튜디오' },
    },
    {
      path: '/s/:siteSlug',
      name: 'LiveSiteRendererView',
      component: () => import('@/views/LiveSiteRendererView.vue'),
      meta: { layout: 'live', title: '라이브 멀티사이트' },
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'NotFoundView',
      component: () => import('@/views/NotFoundView.vue'),
      meta: { layout: 'community', title: '페이지를 찾을 수 없습니다' },
    },
  ],
});

router.beforeEach((to) => {
  setPendingRoutePath(to.fullPath);
});

router.afterEach(() => {
  clearPendingRoutePath();
});

router.onError((error, to) => {
  if (!isChunkLoadError(error)) {
    return;
  }
  const targetPath = to?.fullPath || getPendingRoutePath();
  const recovered = recoverFromChunkError({ targetPath });
  if (!recovered) {
    showGlobalRecoveryNotice('새 버전이 배포되어 화면을 다시 불러와야 합니다. 새로고침해 주세요.');
  }
});

export default router;
