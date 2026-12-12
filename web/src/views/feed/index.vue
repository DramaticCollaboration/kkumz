<template>
  <section class="kkumz-route-shell kkumz-feed-route" :data-route-ready="ready ? '1' : '0'">
    <FeedShowcasePanel />
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import FeedShowcasePanel from '@/components/feed/FeedShowcasePanel.vue';

const ready = ref(false);

onMounted(() => {
  document.title = '꿈즈 Kkumz — AI 브랜드 스튜디오 & 쇼케이스 피드';
  ready.value = true;
});
</script>

<style scoped>
.kkumz-route-shell {
  width: 100%;
  min-height: 60vh;
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.kkumz-feed-route {
  background: transparent;
  color: var(--kkumz-text, #0f172a);
}
</style>
