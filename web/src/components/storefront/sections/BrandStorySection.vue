<template>
  <section
    v-if="brandStory && (brandStory.headline || brandStory.summary)"
    id="section-story"
    class="scroll-mt-24"
    data-testid="sdui-brand-story"
  >
    <div
      class="sf-card p-8 md:p-12 lg:p-14 relative overflow-hidden"
      :style="{
        backgroundColor: 'var(--sf-card)',
        borderColor: 'var(--sf-border-strong)',
      }"
    >
      <div
        class="pointer-events-none absolute -right-24 -top-24 w-72 h-72 rounded-full blur-3xl opacity-15"
        :style="{ background: `radial-gradient(circle, ${theme.primaryColor} 0%, transparent 70%)` }"
      ></div>

      <div class="grid grid-cols-1 lg:grid-cols-12 gap-10 lg:gap-12 items-start relative z-10">
        <div class="lg:col-span-5 space-y-5">
          <div class="flex items-center gap-3">
            <span
              class="inline-block w-7 h-[1.5px]"
              :style="{ backgroundColor: theme.isDark ? theme.accentColor : theme.primaryColor }"
            ></span>
            <span
              class="sf-kicker text-xs font-bold uppercase tracking-[0.18em]"
              :style="{ color: theme.isDark ? theme.accentColor : theme.secondaryColor }"
            >
              {{ brandStory.kicker || 'OUR PHILOSOPHY' }}
            </span>
          </div>

          <h2
            class="sf-heading text-2xl sm:text-3xl font-bold leading-[1.3] tracking-tight"
            :style="{ color: 'var(--sf-ink)' }"
          >
            {{ brandStory.headline || `${brandName} 브랜드 철학` }}
          </h2>

          <p
            v-if="brandStory.summary"
            class="text-sm sm:text-[15px] leading-[1.85]"
            :style="{ color: 'var(--sf-ink-soft)' }"
          >
            {{ brandStory.summary }}
          </p>
        </div>

        <div
          v-if="highlights.length"
          class="lg:col-span-7 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4"
        >
          <article
            v-for="(item, idx) in highlights"
            :key="idx"
            class="p-5 border flex flex-col justify-between space-y-3 transition duration-200 hover:-translate-y-0.5"
            :style="{
              backgroundColor: 'var(--sf-card-alt)',
              borderColor: 'var(--sf-border)',
              borderRadius: 'var(--sf-radius)',
            }"
          >
            <span
              class="sf-mono text-xs font-extrabold tracking-widest"
              :style="{ color: theme.isDark ? theme.accentColor : theme.primaryColor }"
            >
              {{ String(idx + 1).padStart(2, '0') }}
            </span>
            <div class="space-y-1.5">
              <h3 class="sf-heading text-sm font-bold leading-snug" :style="{ color: 'var(--sf-ink)' }">
                {{ item.title }}
              </h3>
              <p class="text-xs leading-relaxed" :style="{ color: 'var(--sf-ink-soft)' }">
                {{ item.desc }}
              </p>
            </div>
          </article>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import type { ResolvedThemeSpec } from '../storefrontTypes';

const props = defineProps<{
  brandName: string;
  brandStory: Record<string, any> | null;
  theme: ResolvedThemeSpec;
}>();

const highlights = computed<Array<{ title: string; desc: string }>>(() => {
  const raw = props.brandStory?.highlights;
  if (!Array.isArray(raw)) return [];
  return raw
    .filter((item) => item && typeof item === 'object' && (item.title || item.desc))
    .slice(0, 3)
    .map((item) => ({
      title: String(item.title || ''),
      desc: String(item.desc || ''),
    }));
});
</script>
