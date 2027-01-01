<template>
  <section id="section-commerce" class="space-y-8 scroll-mt-24" data-testid="sdui-catalog-grid">
    <div class="flex flex-col md:flex-row md:items-end justify-between gap-4 pb-5 sf-section-divider">
      <div class="space-y-1.5">
        <span
          class="sf-kicker text-xs font-bold uppercase tracking-[0.16em]"
          :style="{ color: theme.isDark ? theme.accentColor : theme.secondaryColor }"
        >
          {{ copyOverrides.catalogKicker || 'OFFICIAL COLLECTION' }}
        </span>
        <h2 class="sf-heading text-2xl md:text-3xl font-bold" :style="{ color: 'var(--sf-ink)' }">
          {{ copyOverrides.catalogTitle || `${brandName} 시그니처 컬렉션` }}
        </h2>
        <p v-if="copyOverrides.catalogSubtitle" class="text-xs sm:text-sm" :style="{ color: 'var(--sf-ink-soft)' }">
          {{ copyOverrides.catalogSubtitle }}
        </p>
      </div>

      <div class="flex flex-col sm:flex-row flex-wrap items-stretch sm:items-center gap-2.5">
        <div class="relative flex-1 sm:flex-none sm:w-52">
          <input
            v-model="searchKeyword"
            type="search"
            placeholder="상품명·키워드 검색"
            class="w-full px-3.5 py-1.5 text-xs border focus:outline-none"
            :style="{
              backgroundColor: 'var(--sf-card-alt)',
              borderColor: 'var(--sf-border-strong)',
              color: 'var(--sf-ink)',
              borderRadius: theme.radius,
            }"
            data-testid="sf-catalog-search-input"
          />
        </div>
        <select
          v-model="sortMode"
          aria-label="상품 정렬"
          class="px-3 py-1.5 text-xs font-semibold border focus:outline-none"
          :style="{
            backgroundColor: 'var(--sf-card-alt)',
            borderColor: 'var(--sf-border-strong)',
            color: 'var(--sf-ink)',
            borderRadius: theme.radius,
          }"
          data-testid="sf-catalog-sort-select"
        >
          <option value="DEFAULT">기본 정렬</option>
          <option value="NEW">신상품순</option>
          <option value="PRICE_ASC">낮은 가격순</option>
          <option value="PRICE_DESC">높은 가격순</option>
          <option value="SALES">판매량순</option>
        </select>
        <label
          class="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold border cursor-pointer select-none"
          :style="{
            backgroundColor: inStockOnly ? theme.primaryColor : 'var(--sf-card-alt)',
            borderColor: inStockOnly ? theme.primaryColor : 'var(--sf-border-strong)',
            color: inStockOnly ? theme.primaryInkColor : 'var(--sf-ink)',
            borderRadius: theme.radius,
          }"
        >
          <input v-model="inStockOnly" type="checkbox" class="sr-only" />
          <span>품절 제외</span>
        </label>
      </div>
    </div>

    <div v-if="effectiveCategories.length" class="flex flex-wrap gap-2">
      <button
        type="button"
        class="px-3.5 py-1.5 text-xs font-bold border transition"
        :style="chipStyle(selectedCategoryId === null)"
        @click="selectedCategoryId = null"
      >
        전체 ({{ products.length }})
      </button>
      <button
        v-for="cat in effectiveCategories"
        :key="cat.id"
        type="button"
        class="px-3.5 py-1.5 text-xs font-bold border transition"
        :style="chipStyle(selectedCategoryId === cat.id)"
        @click="selectedCategoryId = cat.id"
      >
        {{ cat.name }}
      </button>
    </div>

    <div
      v-if="orderResult"
      class="p-5 rounded-2xl border flex flex-col md:flex-row md:items-center justify-between gap-4"
      :style="{
        backgroundColor: theme.isDark ? 'rgba(16, 185, 129, 0.12)' : '#ecfdf5',
        borderColor: theme.isDark ? 'rgba(52, 211, 153, 0.35)' : '#6ee7b7',
      }"
    >
      <div class="space-y-1">
        <div class="flex items-center gap-2">
          <span class="px-2.5 py-0.5 rounded-full bg-emerald-600 text-white text-[11px] font-bold">
            주문 · 예약 완료
          </span>
          <span class="text-sm font-bold" :style="{ color: 'var(--sf-ink)' }">
            주문번호 {{ orderResult.orderSn }}
          </span>
        </div>
        <p class="text-xs" :style="{ color: 'var(--sf-ink-soft)' }">
          항목: <strong>{{ orderResult.productName }}</strong> ({{ orderResult.quantity }}건) · 결제금액
          <strong>{{ formatKrw(orderResult.payAmount) }}</strong>
        </p>
      </div>
      <button
        type="button"
        class="px-3.5 py-1.5 text-xs font-bold sf-btn-outline self-start md:self-center"
        @click="emit('dismiss-order-result')"
      >
        확인 닫기
      </button>
    </div>

    <div
      v-if="filteredProducts.length === 0"
      class="sf-card p-10 text-center space-y-2"
      data-testid="sf-catalog-empty"
    >
      <p class="text-sm font-bold" :style="{ color: 'var(--sf-ink)' }">
        조건에 맞는 상품이 없습니다.
      </p>
      <p class="text-xs" :style="{ color: 'var(--sf-ink-muted)' }">
        검색어나 카테고리, 품절 제외 필터를 조정해 보세요.
      </p>
      <button
        type="button"
        class="mt-2 px-4 py-2 text-xs font-bold sf-btn-outline"
        @click="resetFilters"
      >
        필터 초기화
      </button>
    </div>

    <div v-else class="grid gap-6" :class="gridClass" :data-card-variant="theme.cardVariant">
      <article
        v-for="(prod, pIdx) in filteredProducts"
        :key="prod.id"
        class="group sf-card overflow-hidden flex flex-col justify-between transition duration-200 hover:-translate-y-1 hover:shadow-xl"
        :class="theme.cardVariant === 'MAGAZINE_LEAD' && pIdx === 0 && filteredProducts.length >= 3 ? 'sm:col-span-2' : ''"
        :style="theme.cardVariant === 'CORPORATE_CLEAN' ? { borderTop: `3px solid ${theme.primaryColor}` } : undefined"
      >
        <div>
          <div
            v-if="theme.cardVariant === 'TECH_SPEC'"
            class="px-4 py-2 border-b flex items-center justify-between text-[10px] sf-mono uppercase tracking-widest"
            :style="{ borderColor: 'var(--sf-border)', backgroundColor: 'var(--sf-card-alt)', color: 'var(--sf-ink-muted)' }"
          >
            <span>MODEL // 0{{ pIdx + 1 }}</span>
            <span :style="{ color: theme.primaryColor }">{{ prod.badge || prod.note || 'SERIES' }}</span>
          </div>
          <div
            v-else-if="theme.cardVariant === 'LUXURY_FRAME'"
            class="px-4 py-2 border-b flex items-center justify-between text-[10px] uppercase tracking-[0.2em]"
            :style="{ borderColor: 'var(--sf-border-strong)', color: 'var(--sf-ink-muted)' }"
          >
            <span>NO. 0{{ pIdx + 1 }}</span>
            <span :style="{ color: theme.accentColor }">{{ prod.productCategoryName || 'ATELIER' }}</span>
          </div>
          <div
            class="relative overflow-hidden cursor-pointer"
            :class="cardImageAspectClass(pIdx)"
            @click="emit('inspect-product', prod)"
          >
            <BrandImage
              :src="prod.pic"
              :alt="prod.name"
              :brand-name="brandName"
              :primary-color="theme.primaryColor"
              :secondary-color="theme.secondaryColor"
              :is-dark="theme.isDark"
              img-class="group-hover:scale-105"
            />
            <span
              v-if="(prod.note || prod.badge) && theme.cardVariant !== 'TECH_SPEC'"
              class="absolute top-3 left-3 z-20 px-2.5 py-1 text-[11px] font-bold shadow-sm"
              :style="{ backgroundColor: theme.primaryColor, color: theme.primaryInkColor, borderRadius: theme.radius }"
            >
              {{ prod.note || prod.badge }}
            </span>
            <span
              v-if="isProductSoldOut(prod)"
              class="absolute top-3 right-3 z-20 px-2.5 py-1 rounded-full bg-rose-600 text-white text-[11px] font-bold shadow-sm"
            >
              품절
            </span>
            <span
              v-else-if="prod.stock !== undefined && prod.stock !== null"
              class="absolute top-3 right-3 z-20 px-2.5 py-1 rounded-full bg-black/70 text-white text-[11px] font-semibold backdrop-blur-sm"
            >
              잔여 {{ prod.stock }}{{ prod.unit || '개' }}
            </span>
          </div>

          <div class="p-5 space-y-2.5">
            <div class="flex items-center justify-between text-[11px] font-semibold" :style="{ color: 'var(--sf-ink-muted)' }">
              <span :class="theme.isDark ? 'sf-mono uppercase' : ''">
                {{ prod.productCategoryName || prod.productSn }}
              </span>
              <span v-if="prod.sale">누적 {{ prod.sale }}건</span>
            </div>

            <h3
              class="sf-heading text-base font-bold leading-snug line-clamp-2 cursor-pointer hover:opacity-80 transition"
              :style="{ color: 'var(--sf-ink)' }"
              @click="emit('inspect-product', prod)"
            >
              {{ prod.name }}
            </h3>

            <p class="text-xs leading-relaxed line-clamp-2" :style="{ color: 'var(--sf-ink-soft)' }">
              {{ prod.subTitle || prod.description }}
            </p>

            <div v-if="Array.isArray(prod.options) && prod.options.length" class="flex flex-wrap gap-1.5 pt-1">
              <span
                v-for="opt in prod.options.slice(0, 3)"
                :key="opt"
                class="px-2 py-0.5 text-[10px] font-semibold border"
                :style="{
                  backgroundColor: 'var(--sf-card-alt)',
                  borderColor: 'var(--sf-border)',
                  color: 'var(--sf-ink-soft)',
                  borderRadius: '4px',
                }"
              >
                {{ opt }}
              </span>
            </div>
          </div>
        </div>

        <div class="p-5 pt-0 space-y-3.5">
          <div class="flex items-baseline justify-between pt-3.5 border-t" :style="{ borderColor: 'var(--sf-border)' }">
            <span class="text-[11px] font-semibold" :style="{ color: 'var(--sf-ink-muted)' }">
              {{ copyOverrides.productPriceLabel || '공식 판매가' }}
            </span>
            <div class="text-right">
              <span
                v-if="discountPercent(prod) > 0"
                class="inline-block px-1.5 py-0.5 rounded text-[10px] font-extrabold mr-1.5 align-middle"
                :style="{ backgroundColor: `${theme.accentColor}22`, color: theme.accentColor }"
              >
                -{{ discountPercent(prod) }}%
              </span>
              <span
                v-if="Number(prod.originalPrice) > displayProductPrice(prod)"
                class="text-xs line-through mr-1.5"
                :style="{ color: 'var(--sf-ink-muted)' }"
              >
                {{ formatKrw(prod.originalPrice) }}
              </span>
              <span
                class="text-lg font-extrabold"
                :class="theme.isDark ? 'sf-mono' : ''"
                :style="{ color: 'var(--sf-ink)' }"
              >
                {{ formatKrw(displayProductPrice(prod)) }}
              </span>
              <small v-if="prod.unit" class="text-[11px] ml-0.5" :style="{ color: 'var(--sf-ink-muted)' }">
                / {{ prod.unit }}
              </small>
            </div>
          </div>

          <div class="grid grid-cols-5 gap-2">
            <button
              type="button"
              class="col-span-2 py-2.5 text-xs font-bold sf-btn-outline disabled:opacity-45 disabled:cursor-not-allowed"
              :disabled="isProductSoldOut(prod)"
              @click="emit('add-to-cart', prod)"
            >
              {{ isProductSoldOut(prod) ? '품절' : '담기' }}
            </button>
            <button
              type="button"
              class="col-span-3 py-2.5 text-xs font-bold sf-btn-primary"
              @click="emit('inspect-product', prod)"
            >
              {{ copyOverrides.productCtaLabel || '상세 보기 · 주문' }}
            </button>
          </div>
        </div>
      </article>
    </div>
  </section>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue';
import BrandImage from '../BrandImage.vue';
import {
  displayProductPrice,
  formatKrw,
  resolveGridColumnsClass,
  type ResolvedThemeSpec,
  type StorefrontCopyOverrides,
} from '../storefrontTypes';

const props = defineProps<{
  brandName: string;
  products: Array<Record<string, any>>;
  categories: Array<Record<string, any>>;
  orderResult?: Record<string, any> | null;
  copyOverrides: StorefrontCopyOverrides;
  theme: ResolvedThemeSpec;
}>();

const emit = defineEmits<{
  (e: 'inspect-product', product: Record<string, any>): void;
  (e: 'add-to-cart', product: Record<string, any>): void;
  (e: 'dismiss-order-result'): void;
}>();

const selectedCategoryId = ref<number | string | null>(null);
const searchKeyword = ref('');
const sortMode = ref<'DEFAULT' | 'NEW' | 'PRICE_ASC' | 'PRICE_DESC' | 'SALES'>('DEFAULT');
const inStockOnly = ref(false);

function isProductSoldOut(prod: Record<string, any>): boolean {
  if (prod?.stock === undefined || prod?.stock === null) return false;
  return Number(prod.stock) <= 0;
}

function cardImageAspectClass(index: number): string {
  if (props.theme.cardVariant === 'MAGAZINE_LEAD' && index === 0 && filteredProducts.value.length >= 3) {
    return 'aspect-[16/9]';
  }
  if (props.theme.cardVariant === 'GALLERY_TALL' || props.theme.cardVariant === 'LUXURY_FRAME') {
    return 'aspect-[4/5]';
  }
  if (props.theme.cardVariant === 'POP_BUBBLE') {
    return 'aspect-square';
  }
  return 'aspect-[4/3]';
}

function resetFilters() {
  selectedCategoryId.value = null;
  searchKeyword.value = '';
  sortMode.value = 'DEFAULT';
  inStockOnly.value = false;
}

const effectiveCategories = computed<Array<{ id: number | string; name: string }>>(() => {
  const fromProducts: Array<{ id: string; name: string }> = [];
  const seenNames = new Set<string>();
  for (const prod of props.products) {
    const rawName = String(prod?.productCategoryName || '').trim();
    if (rawName && !seenNames.has(rawName)) {
      seenNames.add(rawName);
      fromProducts.push({ id: `cat-${rawName}`, name: rawName });
    }
  }
  const matchedProvided = (props.categories || []).filter((cat) =>
    props.products.some(
      (p) =>
        p.productCategoryId === cat.id ||
        (cat.name && String(p.productCategoryName || '').trim() === String(cat.name).trim()),
    ),
  );
  if (matchedProvided.length > 0) {
    return matchedProvided.map((c) => ({ id: c.id, name: String(c.name || '') }));
  }
  return fromProducts.length > 1 ? fromProducts : [];
});

const filteredProducts = computed(() => {
  let list = [...props.products];
  if (selectedCategoryId.value !== null) {
    const cat = effectiveCategories.value.find((c) => c.id === selectedCategoryId.value);
    list = list.filter(
      (p) =>
        p.productCategoryId === selectedCategoryId.value ||
        (cat && String(p.productCategoryName || '').trim() === cat.name),
    );
  }
  const q = searchKeyword.value.trim().toLowerCase();
  if (q) {
    list = list.filter((p) => {
      const hay = [p.name, p.subTitle, p.description, p.productCategoryName, p.productSn]
        .filter(Boolean)
        .join(' ')
        .toLowerCase();
      return hay.includes(q);
    });
  }
  if (inStockOnly.value) {
    list = list.filter((p) => !isProductSoldOut(p));
  }
  if (sortMode.value === 'PRICE_ASC') {
    list.sort((a, b) => displayProductPrice(a) - displayProductPrice(b));
  } else if (sortMode.value === 'PRICE_DESC') {
    list.sort((a, b) => displayProductPrice(b) - displayProductPrice(a));
  } else if (sortMode.value === 'SALES') {
    list.sort((a, b) => Number(b.sale || 0) - Number(a.sale || 0));
  } else if (sortMode.value === 'NEW') {
    list.sort((a, b) => Number(b.id || 0) - Number(a.id || 0));
  }
  return list;
});

function discountPercent(prod: Record<string, any>): number {
  const orig = Number(prod?.originalPrice || 0);
  const sale = displayProductPrice(prod);
  if (orig <= sale || orig <= 0 || sale <= 0) return 0;
  return Math.round(((orig - sale) / orig) * 100);
}

const maxCols = computed<3 | 4>(() =>
  props.theme.archetype === 'EDITORIAL_BOTANICAL' ||
  props.theme.archetype === 'SCENIC_HOSPITALITY' ||
  props.theme.archetype === 'LUXURY_ATELIER'
    ? 3
    : 4,
);

const gridClass = computed(() => resolveGridColumnsClass(filteredProducts.value.length, maxCols.value));

function chipStyle(active: boolean) {
  if (active) {
    return {
      backgroundColor: props.theme.primaryColor,
      borderColor: props.theme.primaryColor,
      color: props.theme.primaryInkColor,
      borderRadius: props.theme.radius,
    };
  }
  return {
    backgroundColor: 'var(--sf-card-alt)',
    borderColor: 'var(--sf-border)',
    color: 'var(--sf-ink-soft)',
    borderRadius: props.theme.radius,
  };
}
</script>
