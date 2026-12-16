<script setup lang="ts">
import { computed } from 'vue';
import { Icon } from '/@/components/Icon';
import { useI18n } from '/@/hooks/web/useI18n';

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    selectedCount?: number;
    showCreate?: boolean;
    showDelete?: boolean;
    createText?: string;
    deleteText?: string;
    createIcon?: string;
    deleteIcon?: string;
  }>(),
  {
    selectedCount: 0,
    showCreate: true,
    showDelete: true,
    createText: '',
    deleteText: '',
    createIcon: 'ant-design:plus-outlined',
    deleteIcon: 'ant-design:delete-outlined',
  },
);

const emit = defineEmits<{
  (e: 'create'): void;
  (e: 'delete'): void;
}>();

const hasSelected = computed(() => (props.selectedCount ?? 0) > 0);
const resolvedCreateText = computed(() => props.createText || t('common.saveText'));
const resolvedDeleteText = computed(() => props.deleteText || t('common.delText'));
</script>

<template>
  <div class="table-toolbar-wrapper">
    <div class="toolbar-left">
      <a-button v-if="showCreate" type="primary" @click="emit('create')">
        <Icon :icon="createIcon" :size="14" />
        <span>{{ resolvedCreateText }}</span>
      </a-button>

      <slot name="extra-actions"></slot>

      <a-button
        v-if="showDelete"
        class="btn-soft-danger"
        :disabled="!hasSelected"
        @click="emit('delete')"
      >
        <Icon :icon="deleteIcon" :size="14" />
        <span>{{ resolvedDeleteText }}<template v-if="hasSelected"> ({{ selectedCount }})</template></span>
      </a-button>
    </div>

    <div class="toolbar-right">
      <slot name="extra-tools"></slot>
    </div>
  </div>
</template>
