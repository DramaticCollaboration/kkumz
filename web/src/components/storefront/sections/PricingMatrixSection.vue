<template>
  <section id="section-pricing" class="space-y-7 scroll-mt-24" data-testid="sdui-pricing-matrix">
    <div class="flex flex-col md:flex-row md:items-end justify-between gap-3 pb-5 sf-section-divider">
      <div class="space-y-1.5">
        <span
          class="sf-kicker text-xs font-bold uppercase tracking-[0.16em]"
          :style="{ color: theme.isDark ? theme.accentColor : theme.secondaryColor }"
        >
          {{ copyOverrides.pricingKicker || 'SEASON & GUEST PRICING MATRIX' }}
        </span>
        <h2 class="sf-heading text-2xl md:text-3xl font-bold" :style="{ color: 'var(--sf-ink)' }">
          {{ copyOverrides.pricingTitle || pricingMatrix.title || '상세 요금 안내' }}
        </h2>
      </div>
      <p class="text-xs sm:text-sm" :style="{ color: 'var(--sf-ink-muted)' }">
        {{ copyOverrides.pricingSubtitle || '시즌·요일 및 기준 인원별 공식 요금 안내입니다.' }}
      </p>
    </div>

    <div class="overflow-x-auto sf-card shadow-sm">
      <table class="w-full text-left border-collapse text-xs md:text-sm">
        <thead v-if="resolvedColumns.length">
          <tr :style="{ backgroundColor: theme.primaryColor, color: theme.primaryInkColor }">
            <th
              v-for="col in resolvedColumns"
              :key="col"
              class="py-4 px-5 font-bold whitespace-nowrap"
            >
              {{ col }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="(row, rIdx) in normalizedRows"
            :key="rIdx"
            class="border-t transition"
            :style="{ borderColor: 'var(--sf-border)' }"
          >
            <td
              v-for="(cell, cIdx) in row"
              :key="cIdx"
              class="py-4 px-5"
              :class="cIdx === 0 ? 'font-bold whitespace-nowrap' : 'whitespace-nowrap'"
              :style="cellStyle(cIdx, row.length)"
            >
              {{ cell }}
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import type { ResolvedThemeSpec, StorefrontCopyOverrides } from '../storefrontTypes';

const props = defineProps<{
  pricingMatrix: Record<string, any>;
  copyOverrides: StorefrontCopyOverrides;
  theme: ResolvedThemeSpec;
}>();

const resolvedColumns = computed<string[]>(() => {
  if (Array.isArray(props.pricingMatrix?.columns) && props.pricingMatrix.columns.length > 0) {
    return props.pricingMatrix.columns.map((c: unknown) => String(c || ''));
  }
  return [];
});

const normalizedRows = computed<string[][]>(() => {
  const rawRows = Array.isArray(props.pricingMatrix?.rows) ? props.pricingMatrix.rows : [];
  return rawRows.map((row: Record<string, any>) => {
    if (Array.isArray(row.values)) {
      return [String(row.tier || row.name || row.label || ''), ...row.values.map((v: unknown) => String(v ?? ''))];
    }
    const cols = [
      String(row.tier || row.name || ''),
      String(row.capacity || row.target || '-'),
      String(row.offPeakWeekday || row.weekday || '-'),
      String(row.offPeakWeekend || row.weekend || '-'),
      String(row.peakSeason || row.peak || '-'),
      String(row.note || row.includes || ''),
    ];
    return resolvedColumns.value.length > 0 ? cols.slice(0, resolvedColumns.value.length) : cols;
  });
});

function cellStyle(colIdx: number, totalCols: number): Record<string, string> {
  if (colIdx === 0) return { color: 'var(--sf-ink)' };
  if (colIdx === totalCols - 2) return { color: props.theme.accentColor, fontWeight: '800' };
  return { color: 'var(--sf-ink-soft)' };
}
</script>
