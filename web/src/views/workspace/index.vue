<template>
  <section class="kkumz-route-shell kkumz-workspace-route" :data-route-ready="ready ? '1' : '0'">
    <WorkspaceDashboardPanel />
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import WorkspaceDashboardPanel from '@/components/workspace/WorkspaceDashboardPanel.vue';

const ready = ref(false);

onMounted(() => {
  document.title = '꿈즈 Kkumz — 내 브랜드 워크스페이스';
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
.kkumz-workspace-route {
  background: transparent;
  color: var(--kkumz-text, #0f172a);
}
</style>
