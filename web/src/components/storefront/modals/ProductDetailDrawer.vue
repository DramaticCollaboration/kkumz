<template>
  <div
    v-if="product"
    class="fixed inset-0 z-50 flex justify-end bg-black/60 backdrop-blur-sm"
    data-testid="sf-product-detail-drawer"
    @click.self="emit('close')"
  >
    <div
      class="w-full max-w-xl h-full overflow-y-auto shadow-2xl flex flex-col justify-between border-l"
      :style="{
        backgroundColor: 'var(--sf-card)',
        borderColor: 'var(--sf-border)',
        color: 'var(--sf-ink)',
      }"
    >
      <div>
        <div
          class="sticky top-0 z-10 px-6 py-4 flex items-center justify-between gap-4 border-b backdrop-blur-md"
          :style="{ backgroundColor: 'var(--sf-header-bg)', borderColor: 'var(--sf-border)' }"
        >
          <div class="min-w-0">
            <span
              class="sf-kicker block text-[10px] font-bold uppercase tracking-widest"
              :style="{ color: theme.isDark ? theme.accentColor : theme.secondaryColor }"
            >
              {{ product.productCategoryName || brandName }}
            </span>
            <strong class="sf-heading text-sm sm:text-base font-bold truncate block">
              {{ product.name }}
            </strong>
          </div>
          <button
            type="button"
            class="px-3 py-1.5 text-xs font-bold sf-btn-outline shrink-0"
            @click="emit('close')"
          >
            닫기
          </button>
        </div>

        <div class="p-6 space-y-6">
          <div class="space-y-3">
            <div class="aspect-[4/3] overflow-hidden border" :style="{ borderRadius: 'var(--sf-radius-lg)', borderColor: 'var(--sf-border)' }">
              <BrandImage
                :src="activeImage"
                :alt="product.name"
                :brand-name="brandName"
                :primary-color="theme.primaryColor"
                :secondary-color="theme.secondaryColor"
                :is-dark="theme.isDark"
              />
            </div>

            <div v-if="galleryList.length > 1" class="flex gap-2 overflow-x-auto pb-1">
              <button
                v-for="(imgUrl, idx) in galleryList"
                :key="`${imgUrl}-${idx}`"
                type="button"
                class="w-16 h-16 shrink-0 overflow-hidden border-2 transition"
                :style="{
                  borderRadius: theme.radius,
                  borderColor: activeImage === imgUrl ? theme.primaryColor : 'var(--sf-border)',
                }"
                @click="activeImage = imgUrl"
              >
                <BrandImage
                  :src="imgUrl"
                  :alt="`${product.name} ${idx + 1}`"
                  :brand-name="brandName"
                  :primary-color="theme.primaryColor"
                  :secondary-color="theme.secondaryColor"
                  :is-dark="theme.isDark"
                />
              </button>
            </div>
          </div>

          <div class="space-y-3">
            <div class="flex flex-wrap items-center gap-2">
              <span
                v-if="product.note || product.badge"
                class="px-2.5 py-0.5 text-[11px] font-bold text-white"
                :style="{ backgroundColor: theme.primaryColor, borderRadius: theme.radius }"
              >
                {{ product.note || product.badge }}
              </span>
              <span
                v-if="product.productSn"
                class="sf-mono text-[11px]"
                :style="{ color: 'var(--sf-ink-muted)' }"
              >
                SKU {{ product.productSn }}
              </span>
              <span
                v-if="product.stock !== undefined && product.stock !== null"
                class="text-xs font-semibold"
                :style="{ color: 'var(--sf-ink-soft)' }"
              >
                · 잔여 {{ activeStock }}{{ product.unit || '개' }}
              </span>
            </div>

            <h2 class="sf-heading text-2xl font-bold leading-snug">
              {{ product.name }}
            </h2>

            <p v-if="product.subTitle || product.description" class="text-sm leading-relaxed" :style="{ color: 'var(--sf-ink-soft)' }">
              {{ product.subTitle || product.description }}
            </p>

            <div class="pt-3 border-t flex items-baseline justify-between" :style="{ borderColor: 'var(--sf-border)' }">
              <span class="text-xs font-semibold" :style="{ color: 'var(--sf-ink-muted)' }">
                공식 판매가
              </span>
              <div class="text-right">
                <span
                  v-if="Number(product.originalPrice) > activePrice"
                  class="text-xs line-through mr-2"
                  :style="{ color: 'var(--sf-ink-muted)' }"
                >
                  {{ formatKrw(product.originalPrice) }}
                </span>
                <span class="text-2xl font-extrabold" :class="theme.isDark ? 'sf-mono' : ''">
                  {{ formatKrw(activePrice) }}
                </span>
                <small v-if="product.unit" class="text-xs ml-1" :style="{ color: 'var(--sf-ink-muted)' }">
                  / {{ product.unit }}
                </small>
              </div>
            </div>
          </div>

          <div v-if="selectableOptions.length" class="space-y-2.5">
            <label class="block text-xs font-bold uppercase tracking-wider" :style="{ color: 'var(--sf-ink-soft)' }">
              옵션 선택
            </label>
            <div class="flex flex-wrap gap-2">
              <button
                v-for="opt in selectableOptions"
                :key="opt.label"
                type="button"
                class="px-3.5 py-2 text-xs font-bold border transition"
                :style="optionChipStyle(selectedOption === opt.label)"
                @click="selectOption(opt)"
              >
                {{ opt.label }}
                <span v-if="opt.price > 0 && opt.price !== basePrice" class="ml-1 opacity-75">
                  ({{ formatKrw(opt.price) }})
                </span>
              </button>
            </div>
          </div>

          <div class="sf-card-alt p-4 flex items-center justify-between gap-4">
            <span class="text-xs font-bold">수량</span>
            <div class="flex items-center gap-3">
              <button
                type="button"
                class="w-8 h-8 sf-btn-outline text-sm font-bold flex items-center justify-center"
                :disabled="isSoldOut || quantity <= 1"
                @click="quantity = Math.max(1, quantity - 1)"
              >
                -
              </button>
              <span class="sf-mono text-sm font-bold w-8 text-center">{{ isSoldOut ? 0 : quantity }}</span>
              <button
                type="button"
                class="w-8 h-8 sf-btn-outline text-sm font-bold flex items-center justify-center"
                :disabled="isSoldOut || quantity >= maxQty"
                @click="quantity = Math.min(maxQty, quantity + 1)"
              >
                +
              </button>
            </div>
          </div>

          <div
            v-if="product.detailHtml || product.detailDesc"
            class="pt-4 border-t space-y-3"
            :style="{ borderColor: 'var(--sf-border)' }"
          >
            <h3 class="sf-heading text-base font-bold">
              {{ product.detailTitle || '상세 안내' }}
            </h3>
            <div
              v-if="product.detailHtml"
              class="sf-prose text-xs sm:text-sm leading-relaxed space-y-2"
              :style="{ color: 'var(--sf-ink-soft)' }"
              v-html="sanitizedDetailHtml"
            ></div>
            <p v-else class="text-xs sm:text-sm leading-relaxed" :style="{ color: 'var(--sf-ink-soft)' }">
              {{ product.detailDesc }}
            </p>
          </div>

          <!-- 실구매자 포토리뷰 & 상품 Q&A -->
          <div
            v-if="siteSlug"
            class="pt-5 border-t space-y-4"
            :style="{ borderColor: 'var(--sf-border)' }"
          >
            <div class="flex items-center gap-2 border-b pb-2" :style="{ borderColor: 'var(--sf-border)' }">
              <button
                type="button"
                class="px-3 py-1.5 text-xs font-bold rounded-lg transition"
                :style="engagementTabStyle(engagementTab === 'reviews')"
                @click="engagementTab = 'reviews'"
              >
                실구매 포토리뷰 ({{ productReviews.length }})
              </button>
              <button
                type="button"
                class="px-3 py-1.5 text-xs font-bold rounded-lg transition"
                :style="engagementTabStyle(engagementTab === 'qna')"
                @click="engagementTab = 'qna'"
              >
                상품 Q&A ({{ productInquiries.length }})
              </button>
            </div>

            <div v-if="engagementNotice" class="p-2.5 rounded-lg text-xs font-semibold bg-emerald-500/10 text-emerald-700">
              {{ engagementNotice }}
            </div>
            <div v-if="engagementError" class="p-2.5 rounded-lg text-xs font-semibold bg-red-500/10 text-red-600">
              {{ engagementError }}
            </div>

            <!-- 리뷰 탭 -->
            <div v-if="engagementTab === 'reviews'" class="space-y-3">
              <form
                v-if="buyerProfile"
                class="sf-card-alt p-3.5 space-y-2.5 text-xs"
                @submit.prevent="handleSubmitReview"
              >
                <div class="flex items-center justify-between gap-2">
                  <strong class="font-bold">실구매 리뷰 작성</strong>
                  <select
                    v-model.number="reviewForm.star"
                    class="px-2 py-1 border rounded text-xs"
                    :style="{ backgroundColor: 'var(--sf-card)', borderColor: 'var(--sf-border-strong)' }"
                  >
                    <option :value="5">별점 5점</option>
                    <option :value="4">별점 4점</option>
                    <option :value="3">별점 3점</option>
                    <option :value="2">별점 2점</option>
                    <option :value="1">별점 1점</option>
                  </select>
                </div>
                <textarea
                  v-model="reviewForm.content"
                  rows="2"
                  required
                  placeholder="실제 사용해 보신 솔직한 후기를 남겨 주세요."
                  class="w-full px-3 py-2 border rounded text-xs"
                  :style="{ backgroundColor: 'var(--sf-card)', borderColor: 'var(--sf-border-strong)' }"
                ></textarea>
                <input
                  v-model="reviewForm.pics"
                  type="text"
                  placeholder="포토 이미지 URL (선택, 쉼표 구분)"
                  class="w-full px-3 py-1.5 border rounded text-xs"
                  :style="{ backgroundColor: 'var(--sf-card)', borderColor: 'var(--sf-border-strong)' }"
                />
                <button
                  type="submit"
                  class="px-3.5 py-1.5 text-xs font-bold sf-btn-primary disabled:opacity-50"
                  :disabled="submittingEngagement"
                >
                  {{ submittingEngagement ? '등록 중...' : '리뷰 등록' }}
                </button>
              </form>

              <div v-if="productReviews.length === 0" class="text-xs opacity-70 py-3">
                아직 등록된 리뷰가 없습니다.
              </div>
              <div v-else class="space-y-2.5">
                <div v-for="rv in productReviews" :key="rv.id" class="sf-card-alt p-3 space-y-1.5 text-xs">
                  <div class="flex items-center justify-between">
                    <strong>{{ rv.author || '구매 회원' }}</strong>
                    <span class="font-bold">평점 {{ rv.rating || 5 }} / 5</span>
                  </div>
                  <p class="leading-relaxed" :style="{ color: 'var(--sf-ink-soft)' }">{{ rv.content }}</p>
                  <div v-if="rv.pics" class="flex flex-wrap gap-2 pt-1">
                    <img
                      v-for="(picUrl, pIdx) in String(rv.pics).split(',').map((s) => s.trim()).filter(Boolean)"
                      :key="pIdx"
                      :src="picUrl"
                      alt="리뷰 사진"
                      class="w-16 h-16 object-cover rounded border"
                    />
                  </div>
                </div>
              </div>
            </div>

            <!-- 상품 Q&A 탭 -->
            <div v-else class="space-y-3">
              <form class="sf-card-alt p-3.5 space-y-2.5 text-xs" @submit.prevent="handleSubmitQna">
                <strong class="block font-bold">상품 문의 남기기</strong>
                <input
                  v-model="qnaForm.title"
                  type="text"
                  required
                  placeholder="문의 제목"
                  class="w-full px-3 py-1.5 border rounded text-xs"
                  :style="{ backgroundColor: 'var(--sf-card)', borderColor: 'var(--sf-border-strong)' }"
                />
                <textarea
                  v-model="qnaForm.content"
                  rows="2"
                  required
                  placeholder="배송, 사이즈, 옵션 등 궁금한 점을 질문해 주세요."
                  class="w-full px-3 py-2 border rounded text-xs"
                  :style="{ backgroundColor: 'var(--sf-card)', borderColor: 'var(--sf-border-strong)' }"
                ></textarea>
                <div class="flex items-center justify-between">
                  <label class="inline-flex items-center gap-1.5 cursor-pointer">
                    <input v-model="qnaForm.secret" type="checkbox" />
                    <span>비밀글로 문의</span>
                  </label>
                  <button
                    type="submit"
                    class="px-3.5 py-1.5 text-xs font-bold sf-btn-primary disabled:opacity-50"
                    :disabled="submittingEngagement"
                  >
                    {{ submittingEngagement ? '등록 중...' : 'Q&A 등록' }}
                  </button>
                </div>
              </form>

              <div v-if="productInquiries.length === 0" class="text-xs opacity-70 py-3">
                등록된 상품 Q&A가 없습니다.
              </div>
              <div v-else class="space-y-2.5">
                <div v-for="iq in productInquiries" :key="iq.id" class="sf-card-alt p-3 space-y-1.5 text-xs">
                  <div class="flex items-center justify-between gap-2">
                    <strong>{{ iq.title }}</strong>
                    <span class="text-[11px] opacity-70">
                      {{ Number(iq.status) === 1 ? '답변완료' : '답변대기' }} · {{ iq.authorName }}
                    </span>
                  </div>
                  <p class="leading-relaxed" :style="{ color: 'var(--sf-ink-soft)' }">{{ iq.content }}</p>
                  <div
                    v-if="iq.answerContent"
                    class="mt-2 p-2.5 rounded border-l-2 text-xs"
                    :style="{ borderColor: theme.primaryColor, backgroundColor: 'var(--sf-card)' }"
                  >
                    <strong class="block mb-0.5">판매자 답변</strong>
                    <p>{{ iq.answerContent }}</p>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div
        class="sticky bottom-0 p-5 border-t space-y-3 backdrop-blur-md"
        :style="{ backgroundColor: 'var(--sf-header-bg)', borderColor: 'var(--sf-border)' }"
      >
        <div class="flex items-baseline justify-between text-xs">
          <span :style="{ color: 'var(--sf-ink-muted)' }">합계 금액 ({{ quantity }}건)</span>
          <strong class="text-xl font-extrabold" :class="theme.isDark ? 'sf-mono' : ''">
            {{ formatKrw(activePrice * quantity) }}
          </strong>
        </div>
        <div class="grid grid-cols-2 gap-3">
          <button
            type="button"
            class="py-3 text-xs sm:text-sm font-bold sf-btn-outline disabled:opacity-45 disabled:cursor-not-allowed"
            :disabled="isSoldOut"
            data-testid="sf-detail-add-cart-btn"
            @click="handleAddToCart(false)"
          >
            {{ isSoldOut ? '품절' : '장바구니 담기' }}
          </button>
          <button
            type="button"
            class="py-3 text-xs sm:text-sm font-bold sf-btn-primary disabled:opacity-45 disabled:cursor-not-allowed"
            :disabled="isSoldOut"
            data-testid="sf-detail-buy-now-btn"
            @click="handleAddToCart(true)"
          >
            {{ isSoldOut ? '품절된 상품' : '바로 주문하기' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { extractErrorMessage, type KkumzEntity } from '@/types/kkumz';
import { ref, reactive, computed, watch } from 'vue';
import { shopBuyerApi } from '@/api/kkumzApi';
import BrandImage from '../BrandImage.vue';
import { sanitizeHtml } from '@/utils/sanitizeHtml';
import {
  displayProductPrice,
  formatKrw,
  type ResolvedThemeSpec,
  type StorefrontCartItem,
} from '../storefrontTypes';

interface OptionChoice {
  skuId?: number;
  label: string;
  price: number;
  stock: number;
}

const props = defineProps<{
  product: KkumzEntity | null;
  brandName: string;
  siteSlug?: string;
  shopSiteId?: number | string | null;
  buyerProfile?: KkumzEntity | null;
  theme: ResolvedThemeSpec;
}>();

const emit = defineEmits<{
  (e: 'close'): void;
  (e: 'add-to-cart', item: StorefrontCartItem, openCartAfter: boolean): void;
}>();

const activeImage = ref('');
const selectedOption = ref('');
const selectedSkuId = ref<number | undefined>(undefined);
const activePriceOverride = ref<number | null>(null);
const activeStockOverride = ref<number | null>(null);
const quantity = ref(1);

const sanitizedDetailHtml = computed(() => sanitizeHtml(String(props.product?.detailHtml || '')));

const basePrice = computed(() => displayProductPrice(props.product));

const galleryList = computed<string[]>(() => {
  if (!props.product) return [];
  const urls: string[] = [];
  if (props.product.pic) urls.push(String(props.product.pic));
  const rawAlbum = props.product.albumPics;
  if (typeof rawAlbum === 'string' && rawAlbum.trim()) {
    rawAlbum
      .split(',')
      .map((s) => s.trim())
      .filter((s) => s && !urls.includes(s))
      .forEach((u) => urls.push(u));
  } else if (Array.isArray(rawAlbum)) {
    rawAlbum
      .map((s) => String(s || '').trim())
      .filter((s) => s && !urls.includes(s))
      .forEach((u) => urls.push(u));
  }
  return urls;
});

const selectableOptions = computed<OptionChoice[]>(() => {
  if (!props.product) return [];
  const skus = props.product.skus;
  if (Array.isArray(skus) && skus.length > 0) {
    return skus
      .map((sku: KkumzEntity) => {
        const label = formatSkuLabel(sku);
        const skuStock = Number(sku.stock ?? 0);
        const lockStock = Number(sku.lockStock ?? 0);
        return {
          skuId: sku.id ? Number(sku.id) : undefined,
          label,
          price: Number(sku.promotionPrice || sku.price || basePrice.value),
          stock: Math.max(0, skuStock - lockStock),
        };
      })
      .filter((o) => Boolean(o.label));
  }
  const opts = props.product.options;
  if (Array.isArray(opts) && opts.length > 0) {
    return opts.map((opt) => ({
      label: String(opt),
      price: basePrice.value,
      stock: Number(props.product?.stock ?? 99),
    }));
  }
  return [];
});

const activePrice = computed(() =>
  activePriceOverride.value && activePriceOverride.value > 0
    ? activePriceOverride.value
    : basePrice.value,
);

const activeStock = computed(() =>
  activeStockOverride.value !== null
    ? activeStockOverride.value
    : Number(props.product?.stock ?? 0),
);

const isSoldOut = computed(() => activeStock.value <= 0);
const maxQty = computed(() => (isSoldOut.value ? 0 : Math.min(99, activeStock.value)));

function formatSkuLabel(sku: KkumzEntity): string {
  const rawSp = sku.spData;
  if (typeof rawSp === 'string' && rawSp.trim()) {
    try {
      const parsed = JSON.parse(rawSp);
      if (Array.isArray(parsed)) {
        const parts = parsed
          .map((item: KkumzEntity) => String(item?.value || item?.key || '').trim())
          .filter(Boolean);
        if (parts.length > 0) return parts.join(' / ');
      }
    } catch {
      return rawSp.trim();
    }
  }
  return String(sku.skuCode || '').trim();
}

function selectOption(opt: OptionChoice) {
  selectedOption.value = opt.label;
  selectedSkuId.value = opt.skuId;
  activePriceOverride.value = opt.price;
  activeStockOverride.value = opt.stock;
  if (opt.stock > 0 && quantity.value > opt.stock) {
    quantity.value = opt.stock;
  }
}

function optionChipStyle(active: boolean) {
  if (active) {
    return {
      backgroundColor: props.theme.primaryColor,
      borderColor: props.theme.primaryColor,
      color: '#ffffff',
      borderRadius: props.theme.radius,
    };
  }
  return {
    backgroundColor: 'var(--sf-card-alt)',
    borderColor: 'var(--sf-border-strong)',
    color: 'var(--sf-ink)',
    borderRadius: props.theme.radius,
  };
}

function handleAddToCart(openCartAfter: boolean) {
  if (!props.product || isSoldOut.value) return;
  emit(
    'add-to-cart',
    {
      productId: Number(props.product.id || 0),
      skuId: selectedSkuId.value,
      name: String(props.product.name || ''),
      pic: String(props.product.pic || activeImage.value || ''),
      unitPrice: activePrice.value,
      quantity: Math.min(quantity.value, Math.max(1, maxQty.value)),
      selectedOption: selectedOption.value || undefined,
      unit: props.product.unit ? String(props.product.unit) : undefined,
      stock: activeStock.value,
    },
    openCartAfter,
  );
  emit('close');
}

const engagementTab = ref<'reviews' | 'qna'>('reviews');
const productReviews = ref<KkumzEntity[]>([]);
const productInquiries = ref<KkumzEntity[]>([]);
const submittingEngagement = ref(false);
const engagementNotice = ref('');
const engagementError = ref('');
const reviewForm = reactive({ star: 5, content: '', pics: '' });
const qnaForm = reactive({ title: '', content: '', secret: false });

function engagementTabStyle(active: boolean) {
  return active
    ? { backgroundColor: props.theme.primaryColor, color: '#ffffff' }
    : { backgroundColor: 'var(--sf-card-alt)', color: 'var(--sf-ink-soft)' };
}

async function loadProductEngagement(productId: number) {
  if (!props.siteSlug || !productId) return;
  try {
    const [reviews, qnas] = await Promise.all([
      shopBuyerApi.listProductReviews(props.siteSlug, props.shopSiteId, productId),
      shopBuyerApi.listInquiries(props.siteSlug, props.shopSiteId, { inquiryType: 'PRODUCT_QNA', productId }),
    ]);
    productReviews.value = Array.isArray(reviews) ? reviews : [];
    productInquiries.value = Array.isArray(qnas) ? qnas : [];
  } catch {
    productReviews.value = [];
    productInquiries.value = [];
  }
}

async function handleSubmitReview() {
  if (!props.product?.id || !props.siteSlug || !reviewForm.content.trim()) return;
  engagementNotice.value = '';
  engagementError.value = '';
  submittingEngagement.value = true;
  try {
    await shopBuyerApi.createProductReview(props.siteSlug, props.shopSiteId, {
      productId: Number(props.product.id),
      star: reviewForm.star,
      content: reviewForm.content.trim(),
      productAttribute: selectedOption.value || undefined,
      pics: reviewForm.pics.trim() || undefined,
    });
    reviewForm.content = '';
    reviewForm.pics = '';
    engagementNotice.value = '실구매 리뷰가 등록되었습니다.';
    await loadProductEngagement(Number(props.product.id));
  } catch (err) {
    engagementError.value = extractErrorMessage(err, '리뷰 등록에 실패했습니다. 실구매 완료 회원만 작성할 수 있습니다.');
  } finally {
    submittingEngagement.value = false;
  }
}

async function handleSubmitQna() {
  if (!props.product?.id || !props.siteSlug || !qnaForm.title.trim() || !qnaForm.content.trim()) return;
  engagementNotice.value = '';
  engagementError.value = '';
  submittingEngagement.value = true;
  try {
    await shopBuyerApi.createInquiry(props.siteSlug, props.shopSiteId, {
      inquiryType: 'PRODUCT_QNA',
      productId: Number(props.product.id),
      title: qnaForm.title.trim(),
      content: qnaForm.content.trim(),
      secret: qnaForm.secret,
    });
    qnaForm.title = '';
    qnaForm.content = '';
    qnaForm.secret = false;
    engagementNotice.value = '상품 Q&A가 등록되었습니다.';
    await loadProductEngagement(Number(props.product.id));
  } catch (err) {
    engagementError.value = extractErrorMessage(err, '문의 등록 중 오류가 발생했습니다.');
  } finally {
    submittingEngagement.value = false;
  }
}

watch(
  () => props.product,
  (prod) => {
    if (!prod) return;
    engagementNotice.value = '';
    engagementError.value = '';
    activeImage.value = String(prod.pic || galleryList.value[0] || '');
    quantity.value = 1;
    const firstOpt = selectableOptions.value.find((o) => o.stock > 0) || selectableOptions.value[0];
    if (firstOpt) {
      selectOption(firstOpt);
    } else {
      selectedOption.value = '';
      selectedSkuId.value = undefined;
      activePriceOverride.value = null;
      activeStockOverride.value = null;
    }
    if (prod.id && props.siteSlug) {
      loadProductEngagement(Number(prod.id));
    }
  },
  { immediate: true },
);
</script>
