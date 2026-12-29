import { createRouter, createWebHistory } from 'vue-router';
import { isAuthenticated } from '@/api/kkumzApi';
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
      path: '/login',
      name: 'LoginView',
      component: () => import('@/components/AuthLoginPage.vue'),
      meta: { layout: 'community', title: '로그인' },
    },
    {
      path: '/feed',
      name: 'FeedView',
      component: () => import('@/views/feed/index.vue'),
      meta: { layout: 'community', title: '쇼케이스 피드' },
    },
    {
      path: '/workspace',
      name: 'WorkspaceView',
      component: () => import('@/views/workspace/index.vue'),
      meta: { layout: 'community', title: '내 워크스페이스', requiresAuth: true },
    },
    {
      path: '/lounge',
      name: 'ProjectLoungeRootView',
      component: () => import('@/views/lounge/index.vue'),
      meta: { layout: 'community', title: '팀빌딩 라운지' },
    },
    {
      path: '/lounge/:siteSlug',
      name: 'ProjectLoungeView',
      component: () => import('@/views/lounge/index.vue'),
      meta: { layout: 'community', title: '팀빌딩 라운지' },
    },
    {
      path: '/studio',
      name: 'StudioRootView',
      component: () => import('@/views/studio/index.vue'),
      meta: { layout: 'studio', title: 'AI 브랜드·사이트 스튜디오', requiresAuth: true },
    },
    {
      path: '/studio/:ideaId',
      name: 'StudioView',
      component: () => import('@/views/studio/index.vue'),
      meta: { layout: 'studio', title: 'AI 브랜드·사이트 스튜디오', requiresAuth: true },
    },
    {
      path: '/live',
      name: 'LiveSiteShowcaseView',
      component: () => import('@/views/live/index.vue'),
      meta: { layout: 'live', title: '라이브 멀티사이트' },
    },
    {
      path: '/s/:siteSlug',
      name: 'LiveSiteRendererView',
      component: () => import('@/views/live/index.vue'),
      meta: { layout: 'live', title: '라이브 멀티사이트', subPage: 'home' },
    },
    {
      path: '/s/:siteSlug/products/:productId',
      name: 'LiveSiteProductDetailView',
      component: () => import('@/views/live/index.vue'),
      meta: { layout: 'live', title: '상품 상세', subPage: 'product' },
    },
    {
      path: '/s/:siteSlug/search',
      name: 'LiveSiteSearchView',
      component: () => import('@/views/live/index.vue'),
      meta: { layout: 'live', title: '상품 검색', subPage: 'search' },
    },
    {
      path: '/s/:siteSlug/cart',
      name: 'LiveSiteCartView',
      component: () => import('@/views/live/index.vue'),
      meta: { layout: 'live', title: '장바구니', subPage: 'cart' },
    },
    {
      path: '/s/:siteSlug/checkout',
      name: 'LiveSiteCheckoutView',
      component: () => import('@/views/live/index.vue'),
      meta: { layout: 'live', title: '주문·결제', subPage: 'checkout' },
    },
    {
      path: '/s/:siteSlug/mypage',
      name: 'LiveSiteMyPageView',
      component: () => import('@/views/live/index.vue'),
      meta: { layout: 'live', title: '마이페이지', subPage: 'mypage' },
    },
    {
      path: '/s/:siteSlug/legal/:docType',
      name: 'LiveSiteLegalView',
      component: () => import('@/views/live/index.vue'),
      meta: { layout: 'live', title: '약관 및 정책', subPage: 'legal' },
    },
    {
      path: '/s/:siteSlug/checkout/success',
      name: 'LiveSiteCheckoutSuccessView',
      component: () => import('@/views/live/CheckoutCallbackView.vue'),
      meta: { layout: 'live', title: '결제 승인 완료' },
    },
    {
      path: '/s/:siteSlug/checkout/fail',
      name: 'LiveSiteCheckoutFailView',
      component: () => import('@/views/live/CheckoutCallbackView.vue'),
      meta: { layout: 'live', title: '결제 실패' },
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'NotFoundView',
      component: () => import('@/components/NotFoundView.vue'),
      meta: { layout: 'community', title: '페이지를 찾을 수 없습니다' },
    },
  ],
});

router.beforeEach((to) => {
  setPendingRoutePath(to.fullPath);
  if (to.meta?.requiresAuth && !isAuthenticated.value) {
    return {
      path: '/login',
      query: { redirect: to.fullPath },
    };
  }
  return true;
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
