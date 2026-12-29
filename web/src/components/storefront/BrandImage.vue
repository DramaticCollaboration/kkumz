<template>
  <div
    class="brand-img-shell relative overflow-hidden w-full h-full select-none"
    :class="containerClass"
    :style="shellStyle"
  >
    <div
      v-if="src && !hasError && !loaded"
      class="absolute inset-0 z-0 animate-pulse"
      :style="{ backgroundColor: isDark ? 'rgba(255,255,255,0.06)' : 'rgba(15,23,42,0.06)' }"
    ></div>

    <img
      v-if="src && !hasError"
      ref="imgRef"
      :src="src"
      :alt="alt || brandName || ''"
      :loading="eager ? 'eager' : 'lazy'"
      :fetchpriority="eager ? 'high' : 'auto'"
      decoding="async"
      class="relative z-10 w-full h-full object-cover"
      :class="[imgClass]"
      @load="onLoad"
      @error="onError"
    />

    <div
      v-else
      class="w-full h-full flex flex-col items-center justify-center p-6 text-center relative overflow-hidden"
      :style="fallbackStyle"
    >
      <div
        class="pointer-events-none absolute inset-4 rounded-xl border"
        :style="{ borderColor: 'rgba(255,255,255,0.16)' }"
      ></div>
      <div
        class="relative z-10 w-14 h-14 rounded-2xl flex items-center justify-center sf-heading font-extrabold text-lg tracking-tight mb-3 border shadow-md backdrop-blur-sm"
        :style="{
          backgroundColor: 'rgba(255,255,255,0.14)',
          borderColor: 'rgba(255,255,255,0.28)',
          color: '#ffffff',
        }"
      >
        {{ monogram }}
      </div>
      <span class="relative z-10 text-xs font-bold text-white/95 tracking-wide line-clamp-2 max-w-[16rem]">
        {{ fallbackCaption }}
      </span>
      <span class="relative z-10 mt-1 text-[10px] uppercase tracking-[0.2em] text-white/60">
        VISUAL STUDIO
      </span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted, nextTick } from 'vue';

const props = withDefaults(
  defineProps<{
    src?: string | null;
    alt?: string;
    brandName?: string;
    primaryColor?: string;
    secondaryColor?: string;
    isDark?: boolean;
    eager?: boolean;
    containerClass?: string;
    imgClass?: string;
  }>(),
  {
    src: '',
    alt: '',
    brandName: 'BRAND',
    primaryColor: '#14532d',
    secondaryColor: '#0f172a',
    isDark: false,
    eager: false,
    containerClass: '',
    imgClass: '',
  },
);

const imgRef = ref<HTMLImageElement | null>(null);
const hasError = ref(false);
const loaded = ref(false);

function syncLoadedState() {
  const el = imgRef.value;
  if (!el || !props.src) return;
  if (el.complete) {
    if (el.naturalWidth > 0) {
      loaded.value = true;
      hasError.value = false;
    } else {
      hasError.value = true;
      loaded.value = true;
    }
  }
}

watch(
  () => props.src,
  () => {
    hasError.value = false;
    loaded.value = false;
    nextTick(syncLoadedState);
  },
);

onMounted(() => {
  syncLoadedState();
});

function onLoad() {
  loaded.value = true;
}

function onError() {
  hasError.value = true;
  loaded.value = true;
}

const monogram = computed(() => {
  const source = (props.brandName || props.alt || 'K').trim();
  return source.slice(0, 2).toUpperCase();
});

const fallbackCaption = computed(() => {
  return props.alt || props.brandName || 'Official Brand Visual';
});

const shellStyle = computed(() => ({
  backgroundColor: props.isDark ? '#18181b' : '#e2e8f0',
}));

const fallbackStyle = computed(() => ({
  background: `radial-gradient(circle at 22% 18%, rgba(255,255,255,0.18) 0%, transparent 45%), linear-gradient(135deg, ${props.primaryColor || '#14532d'} 0%, ${props.secondaryColor || '#1c1917'} 100%)`,
}));
</script>
