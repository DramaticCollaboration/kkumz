<template>
  <section
    class="w-full relative overflow-hidden border-b-2"
    :style="{ backgroundColor: 'var(--sf-bg)', borderColor: 'var(--sf-ink)' }"
    data-hero-archetype="KINETIC_POSTER"
  >
    <div
      class="w-full py-2.5 px-6 border-b-2 text-xs font-extrabold uppercase tracking-[0.14em]"
      :style="{
        backgroundColor: theme.primaryColor,
        color: theme.primaryInkColor,
        borderColor: 'var(--sf-ink)',
      }"
    >
      <div class="max-w-7xl mx-auto flex flex-wrap items-center justify-between gap-2">
        <span>{{ brandName }} · {{ categoryLabel }}</span>
        <span>{{ customBadge || heroBannerCaption?.title || 'ACTIVE COMMUNITY' }}</span>
      </div>
    </div>

    <div class="max-w-7xl mx-auto px-6 md:px-10 py-12 md:py-16 space-y-10">
      <div class="space-y-5">
        <h1
          class="sf-heading text-4xl sm:text-5xl lg:text-[4rem] font-black tracking-tight max-w-5xl"
          :style="{ color: 'var(--sf-ink)', lineHeight: '1.12' }"
        >
          {{ heroTitle }}
        </h1>
      </div>

      <div class="grid grid-cols-1 lg:grid-cols-12 gap-8 items-end">
        <div class="lg:col-span-5 space-y-6 order-2 lg:order-1">
          <p
            class="text-sm sm:text-base font-medium leading-[1.8]"
            :style="{ color: 'var(--sf-ink-soft)' }"
          >
            {{ heroSubtitle }}
          </p>

          <div class="flex flex-wrap gap-3">
            <a
              :href="primaryCtaHref"
              class="px-7 py-3.5 text-xs sm:text-sm font-black sf-btn-primary inline-flex items-center gap-2"
            >
              <span>{{ primaryCtaText }}</span>
              <svg class="w-4 h-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true">
                <path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14m-6-6 6 6-6 6" />
              </svg>
            </a>
            <a
              v-if="secondaryCtaHref && secondaryCtaText"
              :href="secondaryCtaHref"
              class="px-6 py-3.5 text-xs sm:text-sm font-extrabold border-2 transition inline-flex items-center"
              :style="{
                borderColor: 'var(--sf-ink)',
                color: 'var(--sf-ink)',
                borderRadius: 'var(--sf-radius)',
              }"
            >
              {{ secondaryCtaText }}
            </a>
          </div>

          <div
            v-if="trustMetrics.length"
            class="grid grid-cols-2 sm:grid-cols-3 gap-3 pt-2"
          >
            <div
              v-for="(tm, idx) in trustMetrics.slice(0, 3)"
              :key="idx"
              class="p-3.5 border-2 space-y-0.5"
              :style="{
                backgroundColor: 'var(--sf-card-alt)',
                borderColor: 'var(--sf-ink)',
                borderRadius: 'var(--sf-radius)',
              }"
            >
              <div class="text-[10px] font-extrabold uppercase tracking-wider" :style="{ color: 'var(--sf-ink-muted)' }">
                {{ tm.label }}
              </div>
              <div class="sf-heading text-xl font-black" :style="{ color: theme.primaryColor }">
                {{ tm.value }}
              </div>
            </div>
          </div>
        </div>

        <div class="lg:col-span-7 order-1 lg:order-2">
          <div
            class="overflow-hidden border-2"
            :style="{
              borderColor: 'var(--sf-ink)',
              borderRadius: 'var(--sf-radius-lg)',
              boxShadow: `8px 8px 0 ${theme.primaryColor}`,
            }"
          >
            <div class="aspect-[16/10] w-full overflow-hidden">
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
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import BrandImage from '../BrandImage.vue';
import type { ResolvedThemeSpec } from '../storefrontTypes';

defineProps<{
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
</script>
