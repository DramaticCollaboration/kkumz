<template>
  <section
    class="w-full relative overflow-hidden border-b"
    :style="{
      backgroundColor: 'var(--sf-bg)',
      borderColor: 'var(--sf-border)',
    }"
    data-hero-archetype="BENTO_COLLAGE"
  >
    <div
      class="pointer-events-none absolute -top-24 -right-24 w-96 h-96 rounded-full blur-3xl"
      :style="{
        backgroundColor: theme.accentColor,
        opacity: theme.isDark ? '0.16' : '0.14',
      }"
    ></div>
    <div
      class="pointer-events-none absolute -bottom-24 -left-16 w-80 h-80 rounded-full blur-3xl"
      :style="{
        backgroundColor: theme.primaryColor,
        opacity: theme.isDark ? '0.16' : '0.10',
      }"
    ></div>

    <div class="max-w-7xl mx-auto px-5 sm:px-6 md:px-10 py-6 md:py-14 relative z-10">
      <div class="grid grid-cols-1 lg:grid-cols-12 gap-5 lg:gap-8 items-stretch">
        <div
          class="order-2 lg:order-1 lg:col-span-6 p-6 sm:p-9 md:p-11 flex flex-col justify-between gap-6 border shadow-sm"
          :style="{
            backgroundColor: 'var(--sf-card)',
            borderColor: 'var(--sf-border-strong)',
            borderRadius: 'var(--sf-radius-lg)',
          }"
        >
          <div class="space-y-5">
            <div class="flex flex-wrap items-center gap-2">
              <span
                class="inline-flex items-center gap-2 px-4 py-1.5 rounded-full text-xs font-extrabold tracking-wide shadow-sm"
                :style="{
                  backgroundColor: theme.primaryColor,
                  color: theme.primaryInkColor,
                }"
              >
                <span class="w-1.5 h-1.5 rounded-full bg-current opacity-85"></span>
                <span>{{ customBadge || categoryLabel || brandName }}</span>
              </span>
              <span
                v-if="heroBannerCaption?.sub"
                class="px-3 py-1 rounded-full text-[11px] font-bold border"
                :style="{
                  backgroundColor: 'var(--sf-card-alt)',
                  borderColor: 'var(--sf-border)',
                  color: 'var(--sf-ink-soft)',
                }"
              >
                {{ heroBannerCaption.sub }}
              </span>
            </div>

            <h1
              class="sf-heading text-3xl sm:text-4xl lg:text-[2.95rem] font-black tracking-tight break-keep"
              :style="{ color: 'var(--sf-ink)', lineHeight: '1.16' }"
            >
              {{ heroTitle }}
            </h1>

            <p
              class="text-sm sm:text-base leading-[1.78] break-keep"
              :style="{ color: 'var(--sf-ink-soft)' }"
            >
              {{ heroSubtitle }}
            </p>
          </div>

          <div class="space-y-5">
            <div class="flex flex-wrap items-center gap-3">
              <a
                :href="primaryCtaHref"
                class="px-7 py-3.5 text-xs sm:text-sm font-extrabold sf-btn-primary inline-flex items-center gap-2"
              >
                <span>{{ primaryCtaText }}</span>
                <svg class="w-4 h-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" aria-hidden="true">
                  <path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14m-6-6 6 6-6 6" />
                </svg>
              </a>
              <a
                v-if="secondaryCtaHref && secondaryCtaText"
                :href="secondaryCtaHref"
                class="px-6 py-3.5 text-xs sm:text-sm font-bold sf-btn-outline inline-flex items-center"
              >
                {{ secondaryCtaText }}
              </a>
            </div>

            <div
              v-if="featuredMetrics.length"
              class="grid grid-cols-2 sm:grid-cols-3 gap-2.5 pt-4 border-t"
              :style="{ borderColor: 'var(--sf-border)' }"
            >
              <div
                v-for="(tm, idx) in featuredMetrics"
                :key="idx"
                class="px-3.5 py-2.5 rounded-2xl border"
                :style="{
                  backgroundColor: 'var(--sf-card-alt)',
                  borderColor: 'var(--sf-border)',
                }"
              >
                <div class="text-[10px] font-bold uppercase tracking-wider truncate" :style="{ color: 'var(--sf-ink-muted)' }">
                  {{ tm.label }}
                </div>
                <div class="sf-heading text-lg font-black mt-0.5 truncate" :style="{ color: theme.primaryColor }">
                  {{ tm.value }}
                </div>
              </div>
            </div>
          </div>
        </div>

        <div class="order-1 lg:order-2 lg:col-span-6 grid grid-cols-12 gap-3.5 sm:gap-4">
          <div
            class="col-span-12 relative overflow-hidden border shadow-md aspect-[16/9] sm:aspect-[16/11]"
            :style="{
              borderColor: 'var(--sf-border-strong)',
              borderRadius: 'var(--sf-radius-lg)',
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
            <div
              class="absolute bottom-3.5 left-3.5 right-3.5 px-4 py-3 rounded-2xl backdrop-blur-md border flex items-center justify-between gap-3"
              :style="{
                backgroundColor: theme.isDark ? 'rgba(15,23,42,0.78)' : 'rgba(255,255,255,0.9)',
                borderColor: 'var(--sf-border-strong)',
              }"
            >
              <div class="min-w-0">
                <div class="text-xs font-extrabold truncate" :style="{ color: 'var(--sf-ink)' }">
                  {{ heroBannerCaption?.title || brandName }}
                </div>
                <div class="text-[11px] truncate" :style="{ color: 'var(--sf-ink-muted)' }">
                  {{ categoryLabel }}
                </div>
              </div>
              <span
                class="shrink-0 px-3 py-1 rounded-full text-[11px] font-extrabold"
                :style="{
                  backgroundColor: theme.secondaryColor,
                  color: secondaryInkColor,
                }"
              >
                LIVE NOW
              </span>
            </div>
          </div>

          <div
            class="col-span-7 p-5 border flex flex-col justify-between gap-2"
            :style="{
              backgroundColor: theme.primaryColor,
              color: theme.primaryInkColor,
              borderColor: theme.primaryColor,
              borderRadius: 'var(--sf-radius-lg)',
            }"
          >
            <span class="text-[10px] font-extrabold uppercase tracking-[0.16em] opacity-80">
              FEATURED HIGHLIGHT
            </span>
            <p class="text-xs sm:text-sm font-bold leading-snug break-keep">
              {{ highlightSummary }}
            </p>
          </div>

          <div
            class="col-span-5 p-5 border flex flex-col justify-between gap-2"
            :style="{
              backgroundColor: 'var(--sf-card-alt)',
              borderColor: 'var(--sf-border-strong)',
              borderRadius: 'var(--sf-radius-lg)',
            }"
          >
            <span class="text-[10px] font-extrabold uppercase tracking-[0.14em]" :style="{ color: 'var(--sf-ink-muted)' }">
              QUICK START
            </span>
            <a
              :href="primaryCtaHref"
              class="text-xs sm:text-sm font-extrabold inline-flex items-center gap-1 transition hover:opacity-80"
              :style="{ color: theme.primaryColor }"
            >
              <span>바로 살펴보기</span>
              <span aria-hidden="true">→</span>
            </a>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import BrandImage from '../BrandImage.vue';
import { getContrastTextColor } from '../../../utils/colorContrast';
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
const secondaryInkColor = computed(() => getContrastTextColor(props.theme.secondaryColor));
const highlightSummary = computed(() => {
  const first = props.trustMetrics?.[0];
  if (first?.label && first?.value) {
    return `${first.label} ${first.value}${first.sub ? ` — ${first.sub}` : ''}`;
  }
  return props.heroBannerCaption?.title || `${props.brandName}의 시그니처 큐레이션을 만나보세요.`;
});
</script>
