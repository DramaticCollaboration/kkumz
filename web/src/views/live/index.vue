<template>
  <section
    class="kkumz-route-shell kkumz-live-route"
    :data-route-ready="ready ? '1' : '0'"
    :data-site-slug="activeSlug"
  >
    <LiveSiteRendererPanel />
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import LiveSiteRendererPanel from '@/components/storefront/LiveSiteRendererPanel.vue';

const route = useRoute();
const ready = ref(false);
const activeSlug = computed(() => String(route.params.siteSlug || 'default'));

onMounted(() => {
  if (!route.params.siteSlug) {
    document.title = '꿈즈 Kkumz — 라이브 멀티사이트 쇼케이스';
  }
  ready.value = true;
});
</script>

<style scoped>
.kkumz-route-shell {
  width: 100%;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
}
.kkumz-live-route {
  background: var(--kkumz-bg, #ffffff);
  color: var(--kkumz-text, #0f172a);
}
</style>
