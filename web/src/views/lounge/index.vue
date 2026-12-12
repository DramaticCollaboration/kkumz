<template>
  <section class="kkumz-route-shell kkumz-lounge-route" :data-route-ready="ready ? '1' : '0'">
    <ProjectLoungePanel />
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import ProjectLoungePanel from '@/components/lounge/ProjectLoungePanel.vue';

const ready = ref(false);

onMounted(() => {
  document.title = '꿈즈 Kkumz — 팀빌딩 라운지';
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
.kkumz-lounge-route {
  background: transparent;
  color: var(--kkumz-text, #0f172a);
}
</style>
