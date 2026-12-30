<template>
  <section class="ws-section creator-templates-section">
    <div class="section-head">
      <h2>공유 AI 브랜드 템플릿 워크스페이스 ({{ templates.length }})</h2>
    </div>

    <div v-if="statusNotice" class="template-notice">
      {{ statusNotice }}
    </div>

    <div v-if="templates.length === 0" class="empty-ws-box">
      <p>공유되거나 Fork 가능한 크리에이터 브랜드 템플릿 워크스페이스가 아직 없습니다.</p>
    </div>

    <div v-else class="idea-grid">
      <article v-for="tpl in templates" :key="tpl.id" class="idea-card">
        <div class="idea-top">
          <div class="idea-badges">
            <span class="type-tag">{{ formatSiteTypeLabel(tpl.site_type || 'BRAND_SITE') }}</span>
            <span class="owner-tag">{{ formatVisibilityLabel(tpl.visibility) }}</span>
          </div>
          <span class="step-tag">Fork {{ tpl.fork_count ?? 0 }}회 · v{{ tpl.version_no ?? 1 }}</span>
        </div>

        <h3 class="tpl-title">{{ tpl.title }}</h3>
        <p class="tpl-brand">{{ tpl.brand_name }} · by {{ tpl.owner_user }}</p>

        <div class="tpl-actions">
          <button
            type="button"
            class="primary-btn"
            :disabled="busyId === tpl.id"
            @click="handleForkTemplate(tpl)"
          >
            내 워크스페이스로 Fork 복제
          </button>
        </div>
      </article>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import type { KkumzEntity } from '@/types/kkumz';
import { formatSiteTypeLabel, kkumzApi, kkumzAuth } from '@/api/kkumzApi';

const VISIBILITY_LABELS: Record<string, string> = {
  PUBLIC: '전체 공개',
  TEAM: '팀 공개',
  PRIVATE: '비공개',
};

function formatVisibilityLabel(raw?: unknown): string {
  const key = String(raw || 'TEAM').trim().toUpperCase();
  return VISIBILITY_LABELS[key] || '팀 공개';
}

const templates = ref<KkumzEntity[]>([]);
const busyId = ref('');
const statusNotice = ref('');

async function loadTemplates() {
  try {
    const list = await kkumzApi.listCreatorWorkspaces();
    templates.value = Array.isArray(list) ? list : [];
  } catch {
    templates.value = [];
  }
}

async function handleForkTemplate(tpl: KkumzEntity) {
  const actor = String(kkumzAuth.user?.username || 'creator');
  busyId.value = String(tpl.id);
  statusNotice.value = '';
  try {
    await kkumzApi.forkCreatorWorkspace(String(tpl.id), {
      newTitle: `${tpl.title} (Fork)`,
      newBrandName: String(tpl.brand_name || tpl.title),
      forkedBy: actor,
    });
    statusNotice.value = `'${tpl.title}' 템플릿이 내 워크스페이스로 복제되었습니다.`;
    await loadTemplates();
  } catch (err) {
    statusNotice.value = err instanceof Error ? err.message : '템플릿 Fork 복제에 실패했습니다.';
  } finally {
    busyId.value = '';
  }
}

onMounted(() => {
  void loadTemplates();
});
</script>

<style scoped>
.creator-templates-section {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 20px;
  padding: 24px;
}
.section-head h2 {
  margin: 0 0 18px;
  font-size: 18px;
}
.idea-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(340px, 100%), 1fr));
  gap: 18px;
}
.idea-card {
  border: 1px solid #e2e8f0;
  border-radius: 16px;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.idea-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 12px;
}
.idea-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}
.type-tag {
  background: #eef2ff;
  color: #4f46e5;
  padding: 4px 10px;
  border-radius: 999px;
  font-weight: 700;
}
.owner-tag {
  background: #f1f5f9;
  color: #334155;
  padding: 4px 10px;
  border-radius: 999px;
  font-weight: 700;
}
.step-tag {
  color: #64748b;
  font-weight: 700;
}
.primary-btn {
  padding: 10px 16px;
  border-radius: 10px;
  border: none;
  background: #4f46e5;
  color: #ffffff;
  font-weight: 700;
  font-size: 13px;
  cursor: pointer;
}
.empty-ws-box {
  text-align: center;
  padding: 28px 16px;
  border: 1px dashed #cbd5e1;
  border-radius: 14px;
  background: #f8fafc;
}
.template-notice {
  margin-bottom: 12px;
  padding: 10px 14px;
  border-radius: 10px;
  background: #ecfdf5;
  color: #065f46;
  font-size: 13px;
  font-weight: 600;
}
.tpl-title {
  margin: 4px 0 2px;
  font-size: 16px;
  font-weight: 700;
}
.tpl-brand {
  margin: 0 0 8px;
  font-size: 13px;
  color: #64748b;
}
.tpl-actions {
  display: flex;
  gap: 8px;
}
@media (max-width: 768px) {
  .creator-templates-section {
    padding: 18px 14px;
  }
  .idea-grid {
    grid-template-columns: 1fr;
  }
}
</style>
