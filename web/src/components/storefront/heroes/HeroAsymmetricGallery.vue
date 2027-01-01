<template>
  <section
    class="w-full relative overflow-hidden border-b"
    :style="{
      backgroundColor: 'var(--sf-bg)',
      borderColor: 'var(--sf-border-strong)',
    }"
    data-hero-archetype="ASYMMETRIC_GALLERY"
  >
    <div class="max-w-7xl mx-auto px-5 sm:px-6 md:px-10 pt-10 md:pt-14 pb-12 md:pb-16 space-y-8 md:space-y-10">
      <div
        class="pb-7 md:pb-9 border-b grid grid-cols-1 lg:grid-cols-12 gap-6 items-end"
        :style="{ borderColor: 'var(--sf-border-strong)' }"
      >
        <div class="lg:col-span-8 space-y-4">
          <div class="flex items-center gap-3 text-[11px] font-semibold uppercase tracking-[0.22em]" :style="{ color: theme.isDark ? theme.accentColor : theme.primaryColor }">
            <span class="w-8 h-[1px]" :style="{ backgroundColor: 'currentColor' }"></span>
            <span>{{ customBadge || categoryLabel || brandName }}</span>
          </div>
          <h1
            class="sf-heading text-3xl sm:text-5xl lg:text-[3.5rem] font-bold tracking-tight break-keep"
            :style="{ color: 'var(--sf-ink)', lineHeight: '1.16' }"
          >
            {{ heroTitle }}
          </h1>
        </div>

        <div class="lg:col-span-4 space-y-5">
          <p
            class="text-xs sm:text-sm leading-[1.85] break-keep"
            :style="{ color: 'var(--sf-ink-soft)' }"
          >
            {{ heroSubtitle }}
          </p>
          <div class="flex flex-wrap items-center gap-3">
            <a
              :href="primaryCtaHref"
              class="px-6 py-3 text-xs sm:text-sm font-bold sf-btn-primary inline-flex items-center gap-2"
            >
              <span>{{ primaryCtaText }}</span>
              <svg class="w-4 h-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                <path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14m-6-6 6 6-6 6" />
              </svg>
            </a>
            <a
              v-if="secondaryCtaHref && secondaryCtaText"
              :href="secondaryCtaHref"
              class="px-5 py-3 text-xs sm:text-sm font-semibold sf-btn-outline inline-flex items-center"
            >
              {{ secondaryCtaText }}
            </a>
          </div>
        </div>
      </div>

      <div class="grid grid-cols-1 lg:grid-cols-12 gap-6 md:gap-8 items-stretch">
        <div
          class="lg:col-span-8 overflow-hidden border aspect-[16/10] sm:aspect-[16/9]"
          :style="{
            borderColor: 'var(--sf-border-strong)',
            borderRadius: 'var(--sf-radius)',
            backgroundColor: 'var(--sf-card-alt)',
          }"
        >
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

        <aside
          class="lg:col-span-4 p-6 md:p-7 border flex flex-col justify-between gap-6"
          :style="{
            backgroundColor: 'var(--sf-card)',
            borderColor: 'var(--sf-border-strong)',
            borderRadius: 'var(--sf-radius)',
          }"
        >
          <div class="space-y-3">
            <div class="text-[10px] font-bold uppercase tracking-[0.22em]" :style="{ color: 'var(--sf-ink-muted)' }">
              CURATORIAL EDITION
            </div>
            <h2 class="sf-heading text-xl font-bold break-keep" :style="{ color: 'var(--sf-ink)' }">
              {{ heroBannerCaption?.title || brandName }}
            </h2>
            <p class="text-xs leading-relaxed break-keep" :style="{ color: 'var(--sf-ink-soft)' }">
              {{ heroBannerCaption?.sub || categoryLabel }}
            </p>
          </div>

          <div
            v-if="featuredMetrics.length"
            class="space-y-3 pt-4 border-t"
            :style="{ borderColor: 'var(--sf-border)' }"
          >
            <div
              v-for="(tm, idx) in featuredMetrics"
              :key="idx"
              class="flex items-baseline justify-between gap-3 py-1.5 border-b last:border-b-0"
              :style="{ borderColor: 'var(--sf-border)' }"
            >
              <span class="text-[11px] font-medium" :style="{ color: 'var(--sf-ink-muted)' }">
                {{ tm.label }}
              </span>
              <span class="sf-heading text-base font-bold shrink-0" :style="{ color: theme.primaryColor }">
                {{ tm.value }}
              </span>
            </div>
          </div>

          <div
            class="pt-4 border-t flex items-center justify-between text-[11px]"
            :style="{ borderColor: 'var(--sf-border)', color: 'var(--sf-ink-muted)' }"
          >
            <span class="uppercase tracking-[0.18em]">{{ brandName }}</span>
            <span :style="{ color: theme.accentColor }">ARCHIVE 01</span>
          </div>
        </aside>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import BrandImage from '../BrandImage.vue';
import type { ResolvedThemeSpec } from '../storefrontTypes';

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

const featuredMetrics = computed(() => (props.trustMetrics || []).slice(0, 3));
</script>
