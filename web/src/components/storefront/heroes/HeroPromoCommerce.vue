<template>
  <section
    class="w-full relative overflow-hidden border-b"
    :style="sectionStyle"
    data-hero-archetype="PROMO_COMMERCE"
  >
    <div
      class="pointer-events-none absolute -top-24 right-[-10%] w-[520px] h-[520px] rounded-full blur-3xl"
      :class="isTechDarkHero ? 'opacity-25' : 'opacity-15'"
      :style="{
        background: `radial-gradient(circle, ${isTechDarkHero ? theme.secondaryColor : theme.primaryColor} 0%, transparent 70%)`,
      }"
    ></div>

    <div class="max-w-7xl mx-auto px-6 md:px-10 py-16 md:py-24 relative z-10">
      <div class="grid grid-cols-1 lg:grid-cols-12 gap-10 lg:gap-12 items-center">
        <div class="lg:col-span-6 space-y-6">
          <div
            class="inline-flex items-center gap-2.5 px-3.5 py-1.5 rounded-full border"
            :style="badgeContainerStyle"
          >
            <span
              class="w-2 h-2 rounded-full shrink-0"
              :style="{ backgroundColor: isTechDarkHero ? theme.accentColor : theme.primaryColor }"
            ></span>
            <span
              class="text-[11px] font-bold tracking-[0.14em]"
              :class="isTechDarkHero ? 'sf-mono uppercase text-zinc-200' : ''"
              :style="isTechDarkHero ? undefined : { color: theme.primaryColor }"
            >
              {{ customBadge || categoryLabel || brandName }}
            </span>
          </div>

          <h1
            class="sf-heading text-3xl sm:text-5xl font-extrabold tracking-tight leading-[1.18]"
            :style="{ color: isTechDarkHero ? '#ffffff' : 'var(--sf-ink)' }"
          >
            {{ heroTitle }}
          </h1>

          <p
            class="text-sm sm:text-base leading-[1.8] max-w-xl"
            :style="{ color: isTechDarkHero ? '#a1a1aa' : 'var(--sf-ink-soft)' }"
          >
            {{ heroSubtitle }}
          </p>

          <div class="pt-2 flex flex-wrap gap-3">
            <a
              :href="primaryCtaHref"
              class="px-7 py-3.5 text-xs sm:text-sm font-bold inline-flex items-center gap-2 shadow-lg transition hover:opacity-92"
              :style="{ backgroundColor: theme.primaryColor, color: theme.primaryInkColor, borderRadius: theme.radius }"
            >
              <span>{{ primaryCtaText }}</span>
              <svg class="w-4 h-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true">
                <path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14m-6-6 6 6-6 6" />
              </svg>
            </a>
            <a
              v-if="secondaryCtaHref && secondaryCtaText"
              :href="secondaryCtaHref"
              class="px-6 py-3.5 text-xs sm:text-sm font-bold border transition inline-flex items-center"
              :class="isTechDarkHero ? 'text-zinc-200 border-white/20 hover:bg-white/10' : 'sf-btn-outline'"
              :style="{ borderRadius: theme.radius }"
            >
              {{ secondaryCtaText }}
            </a>
          </div>
        </div>

        <div class="lg:col-span-6">
          <div
            class="rounded-2xl overflow-hidden border shadow-2xl"
            :style="showcaseCardStyle"
          >
            <div
              v-if="isTechDarkHero"
              class="flex items-center justify-between px-4 py-2.5 border-b border-white/10 bg-zinc-950/80"
            >
              <span class="sf-mono text-[10px] uppercase tracking-widest text-zinc-400">
                {{ brandName }} // FLAGSHIP SETUP
              </span>
              <span
                class="sf-mono text-[10px] uppercase px-2 py-0.5 rounded bg-white/10"
                :style="{ color: theme.accentColor }"
              >
                LIVE SPEC
              </span>
            </div>
            <div class="aspect-[16/10] w-full overflow-hidden">
              <BrandImage
                :src="heroBannerImage"
                :alt="heroBannerCaption?.title || brandName"
                :brand-name="brandName"
                :primary-color="theme.primaryColor"
                :secondary-color="theme.secondaryColor"
                :is-dark="isTechDarkHero"
                eager
              />
            </div>
            <div
              v-if="heroBannerCaption?.title || categoryLabel"
              class="px-5 py-3.5 border-t flex flex-wrap items-center justify-between gap-2"
              :style="captionBarStyle"
            >
              <strong
                class="text-xs font-bold"
                :style="{ color: isTechDarkHero ? '#ffffff' : 'var(--sf-ink)' }"
              >
                {{ heroBannerCaption?.title || brandName }}
              </strong>
              <span
                class="text-[11px]"
                :class="isTechDarkHero ? 'sf-mono text-zinc-400' : ''"
                :style="isTechDarkHero ? undefined : { color: 'var(--sf-ink-muted)' }"
              >
                {{ heroBannerCaption?.sub || categoryLabel }}
              </span>
            </div>
          </div>
        </div>
      </div>

      <div
        v-if="trustMetrics.length"
        class="mt-14 grid gap-4"
        :class="metricsGridClass"
      >
        <div
          v-for="(tm, idx) in trustMetrics"
          :key="idx"
          class="p-5 rounded-xl border space-y-1.5"
          :style="metricCardStyle"
        >
          <div
            class="text-[11px] font-semibold uppercase tracking-wider"
            :class="isTechDarkHero ? 'sf-mono text-zinc-400' : ''"
            :style="isTechDarkHero ? undefined : { color: 'var(--sf-ink-muted)' }"
          >
            {{ tm.label }}
          </div>
          <div
            class="text-xl font-bold"
            :class="isTechDarkHero ? 'sf-mono' : 'sf-heading'"
            :style="{ color: isTechDarkHero ? theme.accentColor : theme.primaryColor }"
          >
            {{ tm.value }}
          </div>
          <p
            v-if="tm.sub"
            class="text-xs leading-relaxed"
            :style="{ color: isTechDarkHero ? '#a1a1aa' : 'var(--sf-ink-soft)' }"
          >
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

const isTechDarkHero = computed(
  () => props.theme.isDark && props.theme.archetype === 'DARK_TECH_SHOWCASE',
);

const sectionStyle = computed(() =>
  isTechDarkHero.value
    ? {
        backgroundColor: '#09090b',
        borderColor: 'rgba(255,255,255,0.1)',
        color: '#f4f4f5',
      }
    : {
        backgroundColor: 'var(--sf-bg)',
        borderColor: 'var(--sf-border)',
        color: 'var(--sf-ink)',
      },
);

const badgeContainerStyle = computed(() =>
  isTechDarkHero.value
    ? { backgroundColor: 'rgba(255,255,255,0.05)', borderColor: 'rgba(255,255,255,0.15)' }
    : { backgroundColor: 'var(--sf-card)', borderColor: 'var(--sf-border-strong)' },
);

const showcaseCardStyle = computed(() =>
  isTechDarkHero.value
    ? { backgroundColor: 'rgba(24,24,27,0.9)', borderColor: 'rgba(255,255,255,0.12)' }
    : { backgroundColor: 'var(--sf-card)', borderColor: 'var(--sf-border-strong)' },
);

const captionBarStyle = computed(() =>
  isTechDarkHero.value
    ? { backgroundColor: 'rgba(9,9,11,0.9)', borderColor: 'rgba(255,255,255,0.1)' }
    : { backgroundColor: 'var(--sf-card)', borderColor: 'var(--sf-border)' },
);

const metricCardStyle = computed(() =>
  isTechDarkHero.value
    ? { backgroundColor: 'rgba(24,24,27,0.7)', borderColor: 'rgba(255,255,255,0.1)' }
    : { backgroundColor: 'var(--sf-card)', borderColor: 'var(--sf-border)' },
);

const metricsGridClass = computed(() => resolveGridColumnsClass(props.trustMetrics.length, 4));
</script>
