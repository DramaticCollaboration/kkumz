<template>
  <section class="kkumz-route-shell kkumz-studio-route" :data-route-ready="ready ? '1' : '0'">
    <StudioWorkbench />
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import StudioWorkbench from '@/components/studio/StudioWorkbench.vue';

const ready = ref(false);

onMounted(() => {
  document.title = '꿈즈 Kkumz — AI 브랜드·사이트 스튜디오';
  ready.value = true;
});
</script>

<style scoped>
.kkumz-route-shell {
  width: 100%;
  min-height: 80vh;
  display: flex;
  flex-direction: column;
}
.kkumz-studio-route {
  background: var(--kkumz-bg, #f8fafc);
  color: var(--kkumz-text, #0f172a);
}
</style>
