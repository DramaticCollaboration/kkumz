<template>
  <div v-if="canViewBuilds" class="px-3 flex items-center cursor-pointer" @click="togglePopover">
    <a-popover v-model:open="visible" :title="t('appUi.k3f192e3b')" trigger="click" placement="bottomRight">
      <template #content>
        <div class="w-80 p-2">
          <!-- 백그라운드 비동기 작업 진행률 및 상태 렌더링 -->
          <div v-if="tasks.length === 0" class="text-center text-gray-500 py-4">
            {{ t('appUi.k879bfcca') }}
          </div>
          <div v-else>
            <div v-for="task in tasks" :key="task.id" class="mb-4 last:mb-0">
              <div class="flex justify-between text-xs mb-1">
                <span class="font-bold truncate" style="max-width: 200px">{{ task.name }}</span>
                <span :class="task.status === 'ERROR' ? 'text-red-500' : 'text-blue-500'">{{ task.progress }}%</span>
              </div>
              <a-progress 
                :percent="task.progress" 
                :status="task.status === 'ERROR' ? 'exception' : (task.progress === 100 ? 'success' : 'active')" 
                size="small" 
                :showInfo="false" 
              />
              <div class="text-xs text-gray-400 mt-1 truncate">{{ task.description }}</div>
            </div>
          </div>
        </div>
      </template>
      
      <a-badge :count="activeTasksCount" dot>
        <Icon icon="ant-design:cloud-sync-outlined" :class="{ 'animate-spin': activeTasksCount > 0 }" />
      </a-badge>
    </a-popover>
  </div>
</template>

<script setup lang="ts">
  import { ref, computed } from 'vue';
  import { Icon } from '/@/components/Icon';
  import { usePolling } from '/@/hooks/web/usePolling';
  import { usePermissionStore } from '/@/store/modules/permission';
  import { defHttp } from '/@/utils/http/axios';
  import { useI18n } from '/@/hooks/web/useI18n';

  const { t } = useI18n();
  const permissionStore = usePermissionStore();

  const canViewBuilds = computed(() => {
    const menus = permissionStore.getBackMenuList || [];
    const checkList = (items: any[]): boolean =>
      items.some(
        (m) =>
          String(m?.path || '').includes('/deployment/builds') ||
          (Array.isArray(m?.children) && checkList(m.children)),
      );
    return checkList(menus);
  });

  const visible = ref(false);
  const tasks = ref<any[]>([]);

  const activeTasksCount = computed(() => {
    return tasks.value.filter(t => t.progress < 100 && t.status !== 'ERROR').length;
  });

  const togglePopover = () => {
    visible.value = !visible.value;
  };

  // 백그라운드 활성 태스크 주기적 갱신
  const fetchTasks = async () => {
    if (!canViewBuilds.value) {
      tasks.value = [];
      return;
    }
    try {
      const res = await defHttp.get<any>({ url: '/api/v1/kkumz/admin/builds' }, { isPolling: true, errorMessageMode: 'none' });
      const records = Array.isArray(res) ? res : (res?.records || []);
      tasks.value = records.slice(0, 5).map((b: any) => ({
        id: b.id,
        name: `${b.siteName || b.siteSlug} (v${b.versionNo || 1})`,
        progress: b.buildStatus === 'SUCCESS' ? 100 : (b.buildStatus === 'FAILED' ? 100 : 60),
        status: b.buildStatus === 'FAILED' ? 'ERROR' : 'SUCCESS',
        description: b.commitMessage || b.buildMode || t('appUi.kf08d5fd5'),
      }));
    } catch (e) {
      tasks.value = [];
    }
  };

  usePolling(fetchTasks, 30000); // Poll every 30 seconds
</script>
