<template>
  <section
    class="w-full relative overflow-hidden border-b"
    :style="{ backgroundColor: 'var(--sf-bg)', borderColor: 'var(--sf-border)' }"
    data-hero-archetype="CENTERED_SPOTLIGHT"
  >
    <div
      class="pointer-events-none absolute inset-x-0 top-0 h-56"
      :style="{
        opacity: theme.isDark ? '0.2' : '0.07',
        background: `radial-gradient(ellipse 68% 90% at 50% 0%, ${theme.primaryColor}, transparent 74%)`,
      }"
    ></div>

    <div class="max-w-7xl mx-auto px-6 md:px-10 pt-14 md:pt-20 pb-14 md:pb-20 relative z-10 space-y-12">
      <div class="max-w-3xl mx-auto text-center space-y-6">
        <div class="inline-flex items-center gap-2 px-4 py-1.5 rounded-full border text-xs font-bold"
          :style="{
            backgroundColor: 'var(--sf-card)',
            borderColor: 'var(--sf-border-strong)',
            color: theme.isDark ? theme.accentColor : theme.primaryColor,
          }"
        >
          <span class="w-2 h-2 rounded-full shrink-0" :style="{ backgroundColor: theme.primaryColor }"></span>
          <span>{{ customBadge || categoryLabel || brandName }}</span>
        </div>

        <h1
          class="sf-heading text-3xl sm:text-5xl lg:text-[3.35rem] font-extrabold tracking-tight"
          :style="{ color: 'var(--sf-ink)', lineHeight: '1.2' }"
        >
          {{ heroTitle }}
        </h1>

        <p
          class="text-sm sm:text-base lg:text-lg leading-[1.8] max-w-2xl mx-auto"
          :style="{ color: 'var(--sf-ink-soft)' }"
        >
          {{ heroSubtitle }}
        </p>

        <div class="pt-2 flex flex-wrap items-center justify-center gap-3.5">
          <a
            :href="primaryCtaHref"
            class="px-8 py-3.5 text-xs sm:text-sm font-bold sf-btn-primary inline-flex items-center gap-2 shadow-md"
          >
            <span>{{ primaryCtaText }}</span>
            <svg class="w-4 h-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true">
              <path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14m-6-6 6 6-6 6" />
            </svg>
          </a>
          <a
            v-if="secondaryCtaHref && secondaryCtaText"
            :href="secondaryCtaHref"
            class="px-7 py-3.5 text-xs sm:text-sm font-bold sf-btn-outline inline-flex items-center"
          >
            {{ secondaryCtaText }}
          </a>
        </div>
      </div>

      <div
        class="max-w-5xl mx-auto overflow-hidden border shadow-xl"
        :style="{
          backgroundColor: 'var(--sf-card)',
          borderColor: 'var(--sf-border-strong)',
          borderRadius: 'var(--sf-radius-lg)',
        }"
      >
        <div
          class="px-5 py-3 border-b flex items-center justify-between text-xs"
          :style="{ borderColor: 'var(--sf-border)', backgroundColor: 'var(--sf-card-alt)' }"
        >
          <span class="font-bold" :style="{ color: 'var(--sf-ink)' }">
            {{ heroBannerCaption?.title || brandName }}
          </span>
          <span class="text-[11px]" :style="{ color: 'var(--sf-ink-muted)' }">
            {{ heroBannerCaption?.sub || categoryLabel }}
          </span>
        </div>
        <div class="aspect-[21/9] min-h-[220px] w-full overflow-hidden">
          <BrandImage
            :src="heroBannerImage"
            :alt="heroBannerCaption?.title || brandName"
            :brand-name="brandName"
            :primary-color="theme.primaryColor"
            :secondary-color="theme.secondaryColor"
            :is-dark="theme.isDark"
            eager
          />
        </div>
      </div>

      <div
        v-if="trustMetrics.length"
        class="max-w-5xl mx-auto grid gap-4"
        :class="metricsGridClass"
      >
        <div
          v-for="(tm, idx) in trustMetrics"
          :key="idx"
          class="sf-card p-5 text-center space-y-1"
        >
          <div class="text-[11px] font-semibold uppercase tracking-wider" :style="{ color: 'var(--sf-ink-muted)' }">
            {{ tm.label }}
          </div>
          <div class="sf-heading text-2xl font-extrabold" :style="{ color: theme.primaryColor }">
            {{ tm.value }}
          </div>
          <p v-if="tm.sub" class="text-xs leading-relaxed" :style="{ color: 'var(--sf-ink-soft)' }">
            {{ tm.sub }}
          </p>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import BrandImage from '../BrandImage.vue';
import { resolveGridColumnsClass, type ResolvedThemeSpec } from '../storefrontTypes';

const props = defineProps<{
  brandName: string;
  categoryLabel: string;
  customBadge?: string;
  heroTitle: string;
  heroSubtitle: string;
  heroBannerImage: string;
  heroBannerCaption: { title: string; sub: string } | null;
  primaryCtaText: string;
  primaryCtaHref: string;
  secondaryCtaText?: string;
  secondaryCtaHref?: string;
  trustMetrics: Array<Record<string, any>>;
  theme: ResolvedThemeSpec;
}>();

const metricsGridClass = computed(() => resolveGridColumnsClass(props.trustMetrics.length, 4));
</script>
