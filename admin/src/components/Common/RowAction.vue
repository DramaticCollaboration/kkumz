<script setup lang="ts">
import { computed } from 'vue';
import { Icon } from '/@/components/Icon';
import { PopConfirmButton } from '/@/components/Button';
import { useI18n } from '/@/hooks/web/useI18n';

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    showEdit?: boolean;
    showDelete?: boolean;
    confirmDelete?: boolean;
    deleteConfirmTitle?: string;
    editText?: string;
    deleteText?: string;
    editIcon?: string;
    deleteIcon?: string;
  }>(),
  {
    showEdit: true,
    showDelete: true,
    confirmDelete: true,
    deleteConfirmTitle: '',
    editText: '',
    deleteText: '',
  },
);

const emit = defineEmits<{
  (e: 'edit'): void;
  (e: 'delete'): void;
}>();

const resolvedEditText = computed(() => props.editText || t('common.saveText'));
const resolvedDeleteText = computed(() => props.deleteText || t('common.delText'));
const resolvedConfirmTitle = computed(() => props.deleteConfirmTitle || t('common.delText'));
</script>

<template>
  <div class="inline-flex items-center gap-1.5 text-xs">
    <slot name="before"></slot>

    <button
      v-if="showEdit"
      type="button"
      class="btn-row-action edit"
      @click="emit('edit')"
    >
      <Icon v-if="editIcon" :icon="editIcon" :size="13" />
      <span>{{ resolvedEditText }}</span>
    </button>

    <span v-if="showEdit && showDelete" class="text-slate-300 select-none">|</span>

    <slot name="middle"></slot>

    <PopConfirmButton
      v-if="showDelete && confirmDelete"
      type="link"
      size="small"
      danger
      class="btn-row-action delete !p-0 !h-auto"
      :title="resolvedConfirmTitle"
      :ok-text="t('common.okText')"
      :cancel-text="t('common.cancelText')"
      ok-type="danger"
      @confirm="emit('delete')"
    >
      <Icon v-if="deleteIcon" :icon="deleteIcon" :size="13" />
      <span>{{ resolvedDeleteText }}</span>
    </PopConfirmButton>
    <button
      v-else-if="showDelete"
      type="button"
      class="btn-row-action delete"
      @click="emit('delete')"
    >
      <Icon v-if="deleteIcon" :icon="deleteIcon" :size="13" />
      <span>{{ resolvedDeleteText }}</span>
    </button>

    <slot name="after"></slot>
  </div>
</template>
