<template>
  <div
    id="top"
    class="min-h-screen w-full flex flex-col relative break-keep"
    :class="theme.rootClasses"
    :style="theme.cssVars"
    :data-theme-archetype="theme.archetype"
    :data-surface-mode="theme.surfaceMode"
    data-testid="storefront-renderer-root"
  >
    <component :is="'style'" v-if="sanitizedCustomCss">
      {{ sanitizedCustomCss }}
    </component>

    <StorefrontHeader
      :brand-name="brandName"
      :logo-svg="runtime.logoSvg"
      :custom-badge="showFlashDeal ? announcementBadge : ''"
      :primary-coupon="showFlashDeal ? primaryCoupon : null"
      :nav-links="navLinks"
      :has-commerce="products.length > 0"
      :cart-count="cartTotalCount"
      :concierge-btn-label="conciergeBtnLabel"
      :buyer-profile="buyerProfile"
      :theme="theme"
      :preview-mode="previewMode"
      @open-cart="cartOpen = true"
      @open-concierge="conciergeOpen = true"
      @open-buyer-auth="buyerAuthOpen = true"
      @logout-buyer="handleBuyerLogout"
      @open-orders="buyerOrdersOpen = true"
      @focus-section="onPreviewFocus('VISUAL_THEME')"
    />

    <div
      :class="previewMode ? 'cursor-pointer' : ''"
      @click="previewMode && onPreviewFocus('VISUAL_THEME')"
    >
      <component
        :is="heroComponent"
        :brand-name="brandName"
        :category-label="categoryLabel"
        :custom-badge="customBadge"
        :hero-title="heroTitle"
        :hero-subtitle="heroSubtitle"
        :hero-banner-image="heroBannerImage"
        :hero-banner-caption="heroBannerCaption"
        :primary-cta-text="primaryCtaText"
        :primary-cta-href="primaryCtaHref"
        :secondary-cta-text="secondaryCtaText"
        :secondary-cta-href="secondaryCtaHref"
        :trust-metrics="trustMetrics"
        :theme="theme"
      />
    </div>

    <main class="flex-1 w-full">
      <template v-for="(sectionKey, sIdx) in orderedSections" :key="sectionKey">
        <div
          class="w-full"
          :class="sectionBandClass(sIdx)"
          :style="sectionBandStyle(sIdx)"
        >
          <div class="max-w-7xl mx-auto px-5 md:px-10 py-14 md:py-20">
          <div
            v-if="sectionKey === 'CATALOG_GRID'"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('CATALOG_EDIT')"
          >
            <CatalogGridSection
              :brand-name="brandName"
              :products="products"
              :categories="commerceCategories"
              :order-result="orderResult"
              :copy-overrides="copyOverrides"
              :theme="theme"
              @inspect-product="handleInspectProduct"
              @add-to-cart="handleQuickAddToCart"
              @dismiss-order-result="emit('dismiss-order-result')"
            />
          </div>

          <div
            v-else-if="sectionKey === 'BRAND_STORY' && brandStory"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('AI_CHAT')"
          >
            <BrandStorySection
              :brand-name="brandName"
              :brand-story="brandStory"
              :theme="theme"
            />
          </div>

          <div
            v-else-if="sectionKey === 'SPEC_COMPARISON' && specComparison"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('CATALOG_EDIT')"
          >
            <SpecComparisonSection
              :spec-comparison="specComparison"
              :copy-overrides="copyOverrides"
              :theme="theme"
            />
          </div>

          <div
            v-else-if="sectionKey === 'SUBSCRIPTION_TIERS'"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('CATALOG_EDIT')"
          >
            <SubscriptionTiersSection
              :tiers="subscriptionTiers"
              :copy-overrides="copyOverrides"
              :theme="theme"
              @select-plan="handleSelectPlan"
            />
          </div>

          <div
            v-else-if="sectionKey === 'SESSION_TIMETABLE'"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('CATALOG_EDIT')"
          >
            <SessionTimetableSection
              :sessions="sessionTimetable"
              :copy-overrides="copyOverrides"
              :theme="theme"
              @select-session="handleSelectSession"
            />
          </div>

          <div
            v-else-if="sectionKey === 'PRICING_MATRIX' && pricingMatrix"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('CATALOG_EDIT')"
          >
            <PricingMatrixSection
              :pricing-matrix="pricingMatrix"
              :copy-overrides="copyOverrides"
              :theme="theme"
            />
          </div>

          <div
            v-else-if="sectionKey === 'SPACE_TOUR_GALLERY'"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('CATALOG_EDIT')"
          >
            <SpaceTourGallerySection
              :brand-name="brandName"
              :space-tour="spaceTour"
              :gallery-images="galleryImages"
              :show-photo-gallery="showPhotoGallery"
              :theme="theme"
              @open-lightbox="(img) => (selectedLightboxImage = img)"
            />
          </div>

          <div
            v-else-if="sectionKey === 'STEP_GUIDE'"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('CATALOG_EDIT')"
          >
            <StepGuideSection
              :brand-name="brandName"
              :step-guide="stepGuide"
              :copy-overrides="copyOverrides"
              :theme="theme"
            />
          </div>

          <div
            v-else-if="sectionKey === 'EDITORIAL_FEED'"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('CATALOG_EDIT')"
          >
            <EditorialFeedSection
              :brand-name="brandName"
              :articles="articles"
              :copy-overrides="copyOverrides"
              :theme="theme"
              @read-article="(art) => (selectedArticle = art)"
            />
          </div>

          <div
            v-else-if="sectionKey === 'REVIEWS_POLL'"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('CATALOG_EDIT')"
          >
            <ReviewsPollSection
              :reviews="reviews"
              :poll-widget="pollWidget"
              :poll-results="runtime.pollResults"
              :copy-overrides="copyOverrides"
              :theme="theme"
              @vote-poll="(payload) => emit('vote-poll', payload)"
            />
          </div>

          <div
            v-else-if="sectionKey === 'FAQ_LOCATION'"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('FORM_EDIT')"
          >
            <FaqLocationPolicySection
              :faq-items="faqItems"
              :location-guide="locationGuide"
              :policy-rules="policyRules"
              :downloadable-docs="downloadableDocs"
              :copy-overrides="copyOverrides"
              :theme="theme"
            />
          </div>

          <div
            v-else-if="sectionKey === 'DYNAMIC_FORM'"
            :class="previewMode ? 'cursor-pointer' : ''"
            @click="previewMode && onPreviewFocus('FORM_EDIT')"
          >
            <DynamicFormSection
              :cms-form="cmsForm"
              :recruits="recruits"
              :site-slug="String(runtime.siteSlug || '')"
              :prefill-message="formPrefillMessage"
              :submitting="Boolean(submittingForm)"
              :form-submit-result="formSubmitResult"
              :copy-overrides="copyOverrides"
              :theme="theme"
              @submit-form="(payload) => emit('submit-form', payload)"
            />
          </div>
          </div>
        </div>
      </template>

      <div v-if="showAiConcierge && previewMode" class="max-w-7xl mx-auto px-5 md:px-10 pb-14">
        <FloatingConciergeWidget
          :open="true"
          :preview-mode="true"
          :brand-name="brandName"
          :greeting="conciergeGreeting"
          :messages="conciergeMessages || []"
          :asking="Boolean(askingConcierge)"
          :copy-overrides="copyOverrides"
          :theme="theme"
          @toggle="() => {}"
          @ask="(q) => emit('ask-concierge', q)"
        />
      </div>
    </main>

    <footer
      class="w-full py-12 px-5 md:px-10"
      :class="theme.footerVariant === 'KINETIC_BOLD' ? 'border-t-4' : 'border-t'"
      :style="{
        backgroundColor: 'var(--sf-footer-bg)',
        borderColor: theme.footerVariant === 'KINETIC_BOLD' ? theme.primaryColor : 'rgba(255,255,255,0.12)',
        color: 'var(--sf-footer-ink)',
      }"
      :data-footer-variant="theme.footerVariant"
    >
      <div class="max-w-7xl mx-auto grid grid-cols-1 md:grid-cols-12 gap-8 items-start">
        <div class="md:col-span-6 space-y-2.5">
          <div class="flex items-center gap-3 flex-wrap">
            <strong class="sf-heading text-lg font-bold text-white">{{ brandName }}</strong>
            <span class="px-2.5 py-0.5 rounded bg-white/15 text-[11px] font-semibold tracking-wide text-white/90">
              {{ categoryLabel }}
            </span>
          </div>
          <p v-if="tagline" class="text-xs opacity-80 max-w-xl leading-relaxed">
            {{ tagline }}
          </p>
          <p v-if="footerBusinessSummary" class="text-[11px] opacity-75 leading-relaxed">
            {{ footerBusinessSummary }}
          </p>
          <p v-if="footerAddressText" class="text-[11px] opacity-65">
            {{ footerAddressText }}
          </p>
          <div class="flex flex-wrap items-center gap-3 pt-1 text-[11px]">
            <button type="button" class="underline opacity-85 hover:opacity-100" @click="openLegalDoc('terms')">
              이용약관
            </button>
            <button type="button" class="underline font-bold opacity-95 hover:opacity-100" @click="openLegalDoc('privacy')">
              개인정보처리방침
            </button>
            <button type="button" class="underline opacity-85 hover:opacity-100" @click="openLegalDoc('refund')">
              청약철회 및 환불 안내
            </button>
          </div>
        </div>

        <div v-if="navLinks.length > 0" class="md:col-span-3 space-y-2">
          <div class="text-[11px] font-bold uppercase tracking-wider text-white/60">바로가기</div>
          <div class="flex flex-col gap-1.5 text-xs">
            <a
              v-for="link in navLinks.slice(0, 6)"
              :key="`ft-${link.href}`"
              :href="link.href"
              class="opacity-80 hover:opacity-100 transition"
            >
              {{ link.label }}
            </a>
          </div>
        </div>

        <div class="md:col-span-3 md:text-right space-y-3 text-xs">
          <div class="flex flex-wrap md:justify-end gap-2">
            <button
              type="button"
              class="px-3 py-1.5 rounded-lg bg-white/10 hover:bg-white/20 text-white text-[11px] font-bold transition"
              data-testid="sf-footer-share-btn"
              @click="copyLiveShareUrl"
            >
              {{ shareCopied ? '링크 복사됨' : '사이트 링크 공유' }}
            </button>
            <a
              href="#top"
              class="px-3 py-1.5 rounded-lg bg-white/10 hover:bg-white/20 text-white text-[11px] font-bold transition"
            >
              맨 위로 ↑
            </a>
          </div>
          <div class="sf-mono text-[11px] text-white/85">
            {{ runtime.customDomain || `/s/${runtime.siteSlug || ''}` }}
          </div>
          <div class="opacity-70">© {{ currentYear }} {{ businessInfo.companyName || brandName }}. All rights reserved.</div>
        </div>
      </div>
    </footer>

    <FloatingConciergeWidget
      v-if="showAiConcierge && !previewMode"
      :open="conciergeOpen"
      :preview-mode="false"
      :brand-name="brandName"
      :greeting="conciergeGreeting"
      :messages="conciergeMessages || []"
      :asking="Boolean(askingConcierge)"
      :copy-overrides="copyOverrides"
      :theme="theme"
      @toggle="(v) => (conciergeOpen = v)"
      @ask="(q) => emit('ask-concierge', q)"
    />

    <ProductDetailDrawer
      v-if="!previewMode"
      :product="inspectedProduct"
      :brand-name="brandName"
      :site-slug="String(runtime.siteSlug || '')"
      :shop-site-id="runtime.shopSiteId"
      :buyer-profile="buyerProfile"
      :theme="theme"
      @close="inspectedProduct = null"
      @add-to-cart="handleAddCartItem"
    />

    <SlideCartDrawer
      v-if="!previewMode"
      :open="cartOpen"
      :brand-name="brandName"
      :items="cartItems"
      :coupons="coupons"
      :shipping-policy="shippingPolicy"
      :placing-order="Boolean(placingOrder)"
      :theme="theme"
      @close="cartOpen = false"
      @update-qty="handleUpdateCartQty"
      @remove-item="handleRemoveCartItem"
      @checkout="handleCheckout"
    />

    <BuyerAuthModal
      v-if="!previewMode"
      :open="buyerAuthOpen"
      :site-slug="String(runtime.siteSlug || '')"
      :shop-site-id="runtime.shopSiteId"
      :brand-name="brandName"
      :theme="theme"
      @close="buyerAuthOpen = false"
      @authenticated="handleBuyerAuthenticated"
    />

    <BuyerOrderHistoryModal
      v-if="!previewMode"
      :open="buyerOrdersOpen"
      :site-slug="String(runtime.siteSlug || '')"
      :shop-site-id="runtime.shopSiteId"
      :buyer-profile="buyerProfile"
      :theme="theme"
      @close="buyerOrdersOpen = false"
      @open-auth="buyerOrdersOpen = false; buyerAuthOpen = true"
    />

    <LegalDocModal
      :open="legalDocOpen"
      :doc-type="activeLegalDocType"
      :brand-name="brandName"
      :legal-docs="legalDocs"
      :business-info="businessInfo"
      @close="legalDocOpen = false"
    />

    <ArticleReaderModal
      v-if="!previewMode"
      :article="selectedArticle"
      :brand-name="brandName"
      :products="products"
      :theme="theme"
      @close="selectedArticle = null"
      @inspect-product="(prod) => (inspectedProduct = prod)"
    />

    <div
      v-if="selectedLightboxImage && !previewMode"
      class="fixed inset-0 z-50 bg-black/85 backdrop-blur-sm flex items-center justify-center p-4"
      @click.self="selectedLightboxImage = null"
    >
      <div class="bg-zinc-950 rounded-2xl max-w-4xl w-full overflow-hidden border border-white/15 shadow-2xl">
        <div class="flex items-center justify-between px-6 py-4 border-b border-white/10 text-white">
          <strong class="text-sm font-bold truncate">
            {{ selectedLightboxImage.caption || selectedLightboxImage.originalName }}
          </strong>
          <button
            type="button"
            class="px-3 py-1 rounded-lg bg-white/10 hover:bg-white/20 text-xs font-bold"
            @click="selectedLightboxImage = null"
          >
            닫기
          </button>
        </div>
        <div class="p-4 flex items-center justify-center bg-black">
          <img
            :src="selectedLightboxImage.fileUrl"
            :alt="selectedLightboxImage.caption || selectedLightboxImage.originalName"
            class="max-h-[75vh] w-auto object-contain rounded-xl"
          />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { KkumzEntity } from '@/types/kkumz';
import { ref, computed, watch, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { shopBuyerApi } from '@/api/kkumzApi';
import { useStorefrontSeo } from '@/composables/useStorefrontSeo';
import './storefront-themes.css';
import {
  displayProductPrice,
  resolveOrderedSections,
  resolveThemeSpec,
  type SectionKey,
  type StorefrontCartItem,
  type StorefrontCopyOverrides,
} from './storefrontTypes';
import StorefrontHeader, { type StorefrontNavLink } from './StorefrontHeader.vue';
import HeroEditorialStory from './heroes/HeroEditorialStory.vue';
import HeroPromoCommerce from './heroes/HeroPromoCommerce.vue';
import HeroSplitVisual from './heroes/HeroSplitVisual.vue';
import HeroFullScenic from './heroes/HeroFullScenic.vue';
import HeroCenteredSpotlight from './heroes/HeroCenteredSpotlight.vue';
import HeroKineticPoster from './heroes/HeroKineticPoster.vue';
import HeroBentoPop from './heroes/HeroBentoPop.vue';
import HeroAsymmetricGallery from './heroes/HeroAsymmetricGallery.vue';
import CatalogGridSection from './sections/CatalogGridSection.vue';
import BrandStorySection from './sections/BrandStorySection.vue';
import SpecComparisonSection from './sections/SpecComparisonSection.vue';
import SubscriptionTiersSection from './sections/SubscriptionTiersSection.vue';
import SessionTimetableSection from './sections/SessionTimetableSection.vue';
import PricingMatrixSection from './sections/PricingMatrixSection.vue';
import SpaceTourGallerySection from './sections/SpaceTourGallerySection.vue';
import StepGuideSection from './sections/StepGuideSection.vue';
import EditorialFeedSection from './sections/EditorialFeedSection.vue';
import ReviewsPollSection from './sections/ReviewsPollSection.vue';
import FaqLocationPolicySection from './sections/FaqLocationPolicySection.vue';
import DynamicFormSection from './sections/DynamicFormSection.vue';
import ProductDetailDrawer from './modals/ProductDetailDrawer.vue';
import SlideCartDrawer from './modals/SlideCartDrawer.vue';
import ArticleReaderModal from './modals/ArticleReaderModal.vue';
import BuyerAuthModal from './modals/BuyerAuthModal.vue';
import BuyerOrderHistoryModal from './modals/BuyerOrderHistoryModal.vue';
import LegalDocModal, { type LegalDocType } from './modals/LegalDocModal.vue';
import FloatingConciergeWidget, { type ConciergeMessage } from './modals/FloatingConciergeWidget.vue';

const props = defineProps<{
  runtime: KkumzEntity;
  previewMode?: boolean;
  placingOrder?: boolean;
  orderResult?: KkumzEntity | null;
  submittingForm?: boolean;
  formSubmitResult?: KkumzEntity | null;
  conciergeMessages?: ConciergeMessage[];
  askingConcierge?: boolean;
}>();

const emit = defineEmits<{
  (e: 'checkout', payload: {
    items: StorefrontCartItem[];
    couponCode?: string;
    discountAmount?: number;
    receiverName: string;
    receiverPhone: string;
    receiverPostCode?: string;
    receiverAddress: string;
    agreedTerms?: boolean;
  }): void;
  (e: 'dismiss-order-result'): void;
  (e: 'submit-form', payload: {
    formId?: string | number;
    applicantName: string;
    phone: string;
    optionValue: string;
    message: string;
    extraFields: KkumzEntity;
  }): void;
  (e: 'vote-poll', payload: { pollKey: string; optionIndex: number; optionLabel: string }): void;
  (e: 'ask-concierge', question: string): void;
  (e: 'focus-tab', tab: 'AI_CHAT' | 'VISUAL_THEME' | 'CATALOG_EDIT' | 'FORM_EDIT'): void;
}>();

const currentYear = new Date().getFullYear();
const shareCopied = ref(false);

async function copyLiveShareUrl() {
  if (typeof window === 'undefined') return;
  const slug = String(props.runtime?.siteSlug || '');
  const shareUrl = slug ? `${window.location.origin}/s/${slug}` : window.location.href;
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(shareUrl);
    }
    shareCopied.value = true;
    setTimeout(() => {
      shareCopied.value = false;
    }, 2400);
  } catch {
    shareCopied.value = false;
  }
}

const theme = computed(() => resolveThemeSpec(props.runtime));

const heroComponent = computed(() => {
  const style = theme.value.heroStyle;
  if (style === 'PROMO_COMMERCE') return HeroPromoCommerce;
  if (style === 'SPLIT_VISUAL') return HeroSplitVisual;
  if (style === 'FULL_SCENIC') return HeroFullScenic;
  if (style === 'CENTERED_SPOTLIGHT') return HeroCenteredSpotlight;
  if (style === 'KINETIC_POSTER') return HeroKineticPoster;
  if (style === 'BENTO_COLLAGE') return HeroBentoPop;
  if (style === 'ASYMMETRIC_GALLERY') return HeroAsymmetricGallery;
  return HeroEditorialStory;
});

function sectionBandClass(index: number): string {
  const alternatingArchetypes = new Set([
    'CORPORATE_MINIMAL',
    'SCENIC_HOSPITALITY',
    'PLAYFUL_POP',
    'DARK_TECH_SHOWCASE',
    'LUXURY_ATELIER',
  ]);
  if (alternatingArchetypes.has(theme.value.archetype) && index % 2 === 1) {
    return 'sf-band-alt border-y';
  }
  return '';
}

function sectionBandStyle(index: number): Record<string, string> {
  if (sectionBandClass(index)) {
    return { borderColor: 'var(--sf-border)' };
  }
  return {};
}

const sanitizedCustomCss = computed(() => {
  const raw = String(props.runtime?.customCss || '').trim();
  if (!raw) return '';
  return raw.replace(/<\/?style[^>]*>/gi, '').replace(/<\/?script[^>]*>/gi, '');
});

const brandName = computed(
  () => String(props.runtime?.brandName || props.runtime?.siteName || '공식 브랜드 스토어'),
);
const tagline = computed(
  () => String(props.runtime?.tagline || props.runtime?.brandSlogan || ''),
);
const categoryLabel = computed(
  () => String(props.runtime?.categoryLabel || props.runtime?.siteName || 'Official Brand'),
);
const layoutSchema = computed<Record<string, any>>(() => props.runtime?.layoutSchema || {});
const copyOverrides = computed<StorefrontCopyOverrides>(
  () => (layoutSchema.value?.copyOverrides || {}) as StorefrontCopyOverrides,
);

const customBadge = computed(() =>
  String(layoutSchema.value?.customBadge || layoutSchema.value?.announcement || ''),
);
const announcementBadge = computed(() => {
  const badge = customBadge.value.trim();
  if (!badge) return '';
  const heroLabel = String(heroBannerCaption.value?.title || categoryLabel.value || '').trim();
  if (primaryCoupon.value && heroLabel && badge === heroLabel) {
    return '';
  }
  return badge;
});
const heroTitle = computed(() => String(layoutSchema.value?.heroTitle || brandName.value));
const heroSubtitle = computed(() => String(layoutSchema.value?.heroSubtitle || tagline.value));

const showFlashDeal = computed(() => layoutSchema.value?.showFlashDeal !== false);
const showPhotoGallery = computed(() => layoutSchema.value?.showPhotoGallery !== false);
const showCmsArticles = computed(() => layoutSchema.value?.showCmsArticles !== false);
const showCmsForm = computed(() => layoutSchema.value?.showCmsForm !== false);
const showAiConcierge = computed(() => layoutSchema.value?.showAiConcierge !== false);

const products = computed<Array<Record<string, any>>>(() => {
  if (Array.isArray(props.runtime?.products) && props.runtime.products.length > 0) {
    return props.runtime.products;
  }
  if (Array.isArray(props.runtime?.commerce?.products)) {
    return props.runtime.commerce.products;
  }
  return [];
});

const commerceCategories = computed<Array<Record<string, any>>>(() => {
  if (Array.isArray(props.runtime?.categories) && props.runtime.categories.length > 0) {
    return props.runtime.categories;
  }
  if (Array.isArray(props.runtime?.commerce?.categories)) {
    return props.runtime.commerce.categories;
  }
  return [];
});

const coupons = computed<Array<Record<string, any>>>(() => {
  const list = props.runtime?.coupons || props.runtime?.commerce?.coupons || [];
  return Array.isArray(list) ? list : [];
});
const primaryCoupon = computed(() => (coupons.value.length > 0 ? coupons.value[0] : null));

const articles = computed<Array<Record<string, any>>>(() => {
  if (Array.isArray(props.runtime?.articles) && props.runtime.articles.length > 0) {
    return props.runtime.articles;
  }
  if (Array.isArray(props.runtime?.cms?.articles)) {
    return props.runtime.cms.articles;
  }
  return [];
});

const cmsForm = computed<Record<string, any> | null>(() => {
  if (layoutSchema.value?.customCmsForm) return layoutSchema.value.customCmsForm;
  if (props.runtime?.cmsForm) return props.runtime.cmsForm;
  const forms = props.runtime?.cms?.forms;
  if (Array.isArray(forms) && forms.length > 0) return forms[0];
  const rawOrder = Array.isArray(layoutSchema.value?.sectionOrder) ? layoutSchema.value.sectionOrder : [];
  const wantsForm =
    showCmsForm.value &&
    (rawOrder.includes('DYNAMIC_FORM') || Boolean(layoutSchema.value?.showCmsForm));
  if (wantsForm) {
    return {
      formId: 'native-inquiry',
      title: copyOverrides.value.navFormLabel || `${brandName.value} 온라인 문의·예약`,
      description: `${brandName.value} 이용 안내, 예약, 제휴 문의를 남겨주시면 빠르게 확인 후 연락드립니다.`,
      submitText: '온라인 신청서 제출하기',
      fields: [],
    };
  }
  return null;
});

const recruits = computed<Array<Record<string, any>>>(() => {
  const list = props.runtime?.recruits || [];
  return Array.isArray(list) ? list : [];
});
const openRecruits = computed(() =>
  recruits.value.filter((r) => String(r.status || 'OPEN').toUpperCase() === 'OPEN'),
);

const galleryImages = computed<Array<Record<string, any>>>(() => {
  const list = props.runtime?.galleryImages || layoutSchema.value?.galleryImages || [];
  return Array.isArray(list) ? list : [];
});

const downloadableDocs = computed<Array<Record<string, any>>>(() => {
  const list = props.runtime?.downloadableDocs || layoutSchema.value?.downloadableDocs || [];
  return Array.isArray(list) ? list : [];
});

const featureBlocks = computed<Record<string, any>>(
  () => props.runtime?.featureBlocks || layoutSchema.value?.featureBlocks || {},
);

const trustMetrics = computed<Array<Record<string, any>>>(() =>
  Array.isArray(featureBlocks.value?.trustMetrics) ? featureBlocks.value.trustMetrics : [],
);
const brandStory = computed<Record<string, any> | null>(() => {
  const raw = featureBlocks.value?.brandStory;
  if (raw && typeof raw === 'object' && !Array.isArray(raw) && (raw.headline || raw.summary)) {
    return raw;
  }
  return null;
});
const specComparison = computed<Record<string, any> | null>(
  () => featureBlocks.value?.specComparison || null,
);
const subscriptionTiers = computed<Array<Record<string, any>>>(() =>
  Array.isArray(featureBlocks.value?.subscriptionTiers) ? featureBlocks.value.subscriptionTiers : [],
);
const sessionTimetable = computed<Array<Record<string, any>>>(() =>
  Array.isArray(featureBlocks.value?.sessionTimetable) ? featureBlocks.value.sessionTimetable : [],
);
const pricingMatrix = computed<Record<string, any> | null>(
  () => featureBlocks.value?.pricingMatrix || null,
);
const spaceTour = computed<Array<Record<string, any>>>(() =>
  Array.isArray(featureBlocks.value?.spaceTour) ? featureBlocks.value.spaceTour : [],
);
const stepGuide = computed<Array<Record<string, any>>>(() =>
  Array.isArray(featureBlocks.value?.stepGuide) ? featureBlocks.value.stepGuide : [],
);
const reviews = computed<Array<Record<string, any>>>(() =>
  Array.isArray(featureBlocks.value?.reviews) ? featureBlocks.value.reviews : [],
);
const pollWidget = computed<Record<string, any> | null>(
  () => featureBlocks.value?.pollWidget || null,
);
const faqItems = computed<Array<Record<string, any>>>(() =>
  Array.isArray(featureBlocks.value?.faqItems) ? featureBlocks.value.faqItems : [],
);
const locationGuide = computed<Record<string, any> | null>(
  () => featureBlocks.value?.locationGuide || null,
);
const policyRules = computed<Array<string | Record<string, any>>>(() =>
  Array.isArray(featureBlocks.value?.policyRules) ? featureBlocks.value.policyRules : [],
);

const heroBannerImage = computed<string>(() => {
  if (layoutSchema.value?.heroBannerImage) return String(layoutSchema.value.heroBannerImage);
  const shopBanners = props.runtime?.commerce?.banners;
  if (Array.isArray(shopBanners) && shopBanners.length > 0 && shopBanners[0].pic) {
    return String(shopBanners[0].pic);
  }
  const cmsBanners = props.runtime?.cms?.banners;
  if (Array.isArray(cmsBanners) && cmsBanners.length > 0 && cmsBanners[0].imageUrl) {
    return String(cmsBanners[0].imageUrl);
  }
  const firstProdWithPic = products.value.find((p) => p && typeof p.pic === 'string' && p.pic.trim().length > 0);
  if (firstProdWithPic) {
    return String(firstProdWithPic.pic);
  }
  const firstGallery = galleryImages.value.find((g) => g && (g.fileUrl || g.url));
  if (firstGallery) {
    return String(firstGallery.fileUrl || firstGallery.url);
  }
  return '';
});

const heroBannerCaption = computed<{ title: string; sub: string } | null>(() => {
  const rawCap = layoutSchema.value?.heroBannerCaption;
  if (rawCap) {
    if (typeof rawCap === 'object') {
      return {
        title: String(rawCap.title || ''),
        sub: String(rawCap.sub || brandName.value),
      };
    }
    return { title: String(rawCap), sub: brandName.value };
  }
  const shopBanners = props.runtime?.commerce?.banners;
  if (Array.isArray(shopBanners) && shopBanners.length > 0) {
    return { title: String(shopBanners[0].name || ''), sub: String(shopBanners[0].note || '') };
  }
  const cmsBanners = props.runtime?.cms?.banners;
  if (Array.isArray(cmsBanners) && cmsBanners.length > 0) {
    return {
      title: String(cmsBanners[0].title || ''),
      sub: String(cmsBanners[0].subTitle || ''),
    };
  }
  return null;
});

const sectionAvailability = computed<Record<SectionKey, boolean>>(() => ({
  CATALOG_GRID: products.value.length > 0,
  BRAND_STORY: Boolean(brandStory.value),
  SPEC_COMPARISON: Boolean(Array.isArray(specComparison.value?.rows) && specComparison.value.rows.length > 0),
  SUBSCRIPTION_TIERS: subscriptionTiers.value.length > 0,
  SESSION_TIMETABLE: sessionTimetable.value.length > 0,
  PRICING_MATRIX: Boolean(Array.isArray(pricingMatrix.value?.rows) && pricingMatrix.value.rows.length > 0),
  SPACE_TOUR_GALLERY:
    spaceTour.value.length > 0 || (showPhotoGallery.value && galleryImages.value.length > 0),
  STEP_GUIDE: stepGuide.value.length > 0,
  EDITORIAL_FEED: showCmsArticles.value && articles.value.length > 0,
  REVIEWS_POLL: reviews.value.length > 0 || Boolean(pollWidget.value),
  FAQ_LOCATION:
    faqItems.value.length > 0 ||
    Boolean(locationGuide.value) ||
    policyRules.value.length > 0 ||
    downloadableDocs.value.length > 0,
  DYNAMIC_FORM: showCmsForm.value && (Boolean(cmsForm.value) || openRecruits.value.length > 0),
}));

const orderedSections = computed<SectionKey[]>(() =>
  resolveOrderedSections(
    theme.value.archetype,
    layoutSchema.value?.sectionOrder,
    sectionAvailability.value,
  ),
);

function buildSectionNavLink(key: SectionKey): StorefrontNavLink | null {
  const c = copyOverrides.value;
  switch (key) {
    case 'CATALOG_GRID':
      return { href: '#section-commerce', label: c.navCatalogLabel || `컬렉션 (${products.value.length})` };
    case 'BRAND_STORY':
      return { href: '#section-story', label: c.navBrandStoryLabel || '브랜드 철학' };
    case 'SPEC_COMPARISON':
      return { href: '#section-spec', label: c.navSpecLabel || '스펙 비교' };
    case 'SUBSCRIPTION_TIERS':
      return { href: '#section-subscription', label: c.navSubscriptionLabel || '정기 구독' };
    case 'SESSION_TIMETABLE':
      return { href: '#section-timetable', label: c.navTimetableLabel || '정기 일정' };
    case 'PRICING_MATRIX':
      return { href: '#section-pricing', label: c.navPricingLabel || '요금 안내' };
    case 'SPACE_TOUR_GALLERY':
      return { href: '#section-gallery', label: c.navGalleryLabel || '공간·갤러리' };
    case 'EDITORIAL_FEED':
      return { href: '#section-articles', label: c.navEditorialLabel || '저널' };
    case 'FAQ_LOCATION':
      return { href: '#section-faq-location', label: c.navFaqLabel || '안내·FAQ' };
    case 'DYNAMIC_FORM':
      return { href: '#section-form', label: c.navFormLabel || '예약·신청' };
    default:
      return null;
  }
}

const navLinks = computed<StorefrontNavLink[]>(() => {
  const links: StorefrontNavLink[] = [];
  for (const key of orderedSections.value) {
    const link = buildSectionNavLink(key);
    if (link) links.push(link);
  }
  return links.slice(0, 6);
});

const primaryCtaText = computed(() =>
  String(layoutSchema.value?.primaryCta || layoutSchema.value?.ctaText || '컬렉션 살펴보기'),
);

const primaryCtaHref = computed(() => {
  const first = orderedSections.value[0];
  const link = first ? buildSectionNavLink(first) : null;
  return link ? link.href : '#section-commerce';
});

const secondaryCtaMeta = computed<{ text: string; href: string }>(() => {
  const normPrimary = primaryCtaText.value.replace(/\s+/g, '').toLowerCase();
  const candidates: Array<{ enabled: boolean; href: string; text: string }> = [
    {
      enabled: sectionAvailability.value.DYNAMIC_FORM,
      href: '#section-form',
      text: String(cmsForm.value?.title || copyOverrides.value.navFormLabel || '온라인 문의 · 예약'),
    },
    {
      enabled: sectionAvailability.value.SUBSCRIPTION_TIERS,
      href: '#section-subscription',
      text: copyOverrides.value.navSubscriptionLabel || '구독 · 자문 플랜 보기',
    },
    {
      enabled: sectionAvailability.value.SESSION_TIMETABLE,
      href: '#section-timetable',
      text: copyOverrides.value.navTimetableLabel || '정규 세션 시간표 보기',
    },
    {
      enabled: sectionAvailability.value.PRICING_MATRIX,
      href: '#section-pricing',
      text: copyOverrides.value.navPricingLabel || '요금 안내 보기',
    },
    {
      enabled: sectionAvailability.value.SPEC_COMPARISON,
      href: '#section-spec',
      text: copyOverrides.value.navSpecLabel || '스펙 비교 보기',
    },
    {
      enabled: sectionAvailability.value.EDITORIAL_FEED,
      href: '#section-articles',
      text: copyOverrides.value.navEditorialLabel || '브랜드 저널 읽기',
    },
    {
      enabled: sectionAvailability.value.CATALOG_GRID,
      href: '#section-commerce',
      text: copyOverrides.value.navCatalogLabel || '대표 라인업 보기',
    },
    {
      enabled: sectionAvailability.value.BRAND_STORY,
      href: '#section-story',
      text: copyOverrides.value.navBrandStoryLabel || '브랜드 스토리',
    },
  ];
  for (const item of candidates) {
    if (!item.enabled || item.href === primaryCtaHref.value) continue;
    const normCand = item.text.replace(/\s+/g, '').toLowerCase();
    if (!normCand || normCand === normPrimary || normPrimary.includes(normCand) || normCand.includes(normPrimary)) {
      continue;
    }
    return { text: item.text, href: item.href };
  }
  return { text: '', href: '' };
});

const secondaryCtaText = computed(() => secondaryCtaMeta.value.text);
const secondaryCtaHref = computed(() => secondaryCtaMeta.value.href);

const conciergeGreeting = computed(() =>
  String(layoutSchema.value?.conciergeGreeting || copyOverrides.value.conciergeSubtitle || ''),
);
const conciergeBtnLabel = computed(() =>
  theme.value.isDark ? 'AI CONCIERGE' : 'AI 컨시어지',
);

const businessInfo = computed<Record<string, any>>(
  () => props.runtime?.businessInfo || props.runtime?.commerce?.businessInfo || {},
);
const legalDocs = computed<Record<string, any>>(
  () => props.runtime?.legalDocs || props.runtime?.commerce?.legalDocs || {},
);
const shippingPolicy = computed<Record<string, any>>(
  () => props.runtime?.shippingPolicy || props.runtime?.commerce?.shippingPolicy || {},
);

const footerBusinessSummary = computed(() => {
  const b = businessInfo.value;
  const parts: string[] = [];
  if (b.companyName) parts.push(`상호: ${b.companyName}`);
  if (b.ceoName) parts.push(`대표자: ${b.ceoName}`);
  if (b.businessRegNo) parts.push(`사업자등록번호: ${b.businessRegNo}`);
  const ecomNo = b.ecommerceRegNo || b.ecommerceLicenseNo;
  if (ecomNo) parts.push(`통신판매업신고번호: ${ecomNo}`);
  if (b.csPhone) parts.push(`고객센터: ${b.csPhone}`);
  if (b.csEmail) parts.push(`이메일: ${b.csEmail}`);
  return parts.join(' | ');
});

const footerAddressText = computed(() => {
  if (businessInfo.value?.businessAddress) {
    return String(businessInfo.value.businessAddress);
  }
  const addr = props.runtime?.commerce?.companyAddress;
  if (addr && (addr.province || addr.detailAddress)) {
    return [addr.addressName, addr.province, addr.city, addr.region, addr.detailAddress, addr.phone]
      .filter(Boolean)
      .join(' · ');
  }
  if (locationGuide.value?.address) {
    return String(locationGuide.value.address);
  }
  return '';
});

// Interactive State
const inspectedProduct = ref<Record<string, any> | null>(null);
const selectedArticle = ref<Record<string, any> | null>(null);
const selectedLightboxImage = ref<Record<string, any> | null>(null);
const cartOpen = ref(false);
const conciergeOpen = ref(false);
const buyerAuthOpen = ref(false);
const buyerOrdersOpen = ref(false);
const buyerProfile = ref<KkumzEntity | null>(null);
const legalDocOpen = ref(false);
const activeLegalDocType = ref<LegalDocType | null>(null);
const cartItems = ref<StorefrontCartItem[]>([]);
const formPrefillMessage = ref('');

function openLegalDoc(type: LegalDocType) {
  activeLegalDocType.value = type;
  legalDocOpen.value = true;
}

function cartStorageKey(): string {
  const slug = String(props.runtime?.siteSlug || '').trim();
  return slug ? `kkumz_cart_${slug}` : '';
}

function loadPersistedCart() {
  if (props.previewMode || typeof window === 'undefined') return;
  const key = cartStorageKey();
  if (!key) return;
  try {
    const raw = window.localStorage.getItem(key);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) {
        cartItems.value = parsed;
      }
    }
  } catch {
    // ignore malformed cart storage
  }
}

function persistCart() {
  if (props.previewMode || typeof window === 'undefined') return;
  const key = cartStorageKey();
  if (!key) return;
  try {
    window.localStorage.setItem(key, JSON.stringify(cartItems.value));
  } catch {
    // ignore storage quota errors
  }
}

async function loadBuyerSession() {
  if (props.previewMode) return;
  const slug = String(props.runtime?.siteSlug || '').trim();
  if (!slug || !shopBuyerApi.getToken(slug)) {
    buyerProfile.value = null;
    return;
  }
  try {
    buyerProfile.value = await shopBuyerApi.getProfile(slug, props.runtime?.shopSiteId);
  } catch {
    shopBuyerApi.clearToken(slug);
    buyerProfile.value = null;
  }
}

function handleBuyerAuthenticated(profile: KkumzEntity) {
  buyerProfile.value = profile;
}

function handleBuyerLogout() {
  const slug = String(props.runtime?.siteSlug || '').trim();
  if (slug) shopBuyerApi.clearToken(slug);
  buyerProfile.value = null;
}

watch(cartItems, () => persistCart(), { deep: true });
watch(
  () => props.runtime?.siteSlug,
  () => {
    loadPersistedCart();
    loadBuyerSession();
  },
);
onMounted(() => {
  loadPersistedCart();
  loadBuyerSession();
});

const cartTotalCount = computed(() =>
  cartItems.value.reduce((acc, item) => acc + Number(item.quantity || 1), 0),
);

function onPreviewFocus(tab: 'AI_CHAT' | 'VISUAL_THEME' | 'CATALOG_EDIT' | 'FORM_EDIT') {
  if (props.previewMode) {
    emit('focus-tab', tab);
  }
}

const route = useRoute();
const router = useRouter();
const runtimeRef = computed(() => props.runtime);
const activeSubPage = computed(() => String(route.meta?.subPage || 'home'));

function syncSubRoute(subPath: string) {
  if (props.previewMode) return;
  const slug = String(props.runtime?.siteSlug || route.params.siteSlug || '').trim();
  if (!slug) return;
  const target = subPath ? `/s/${encodeURIComponent(slug)}/${subPath}` : `/s/${encodeURIComponent(slug)}`;
  if (route.path !== target) {
    router.replace(target).catch(() => {});
  }
}

function applyRouteIntent() {
  if (props.previewMode) return;
  const sub = activeSubPage.value;
  if (sub === 'product' && route.params.productId) {
    const pid = String(route.params.productId).trim();
    const found = products.value.find((p) => String(p.id) === pid);
    if (found) {
      inspectedProduct.value = found;
    }
  } else if (sub === 'cart' || sub === 'checkout') {
    cartOpen.value = true;
  } else if (sub === 'mypage') {
    buyerOrdersOpen.value = true;
  } else if (sub === 'legal' && route.params.docType) {
    const rawDoc = String(route.params.docType).toLowerCase();
    const mapped: LegalDocType = rawDoc === 'privacy' ? 'privacy' : rawDoc === 'refund' || rawDoc === 'withdrawal' ? 'refund' : 'terms';
    activeLegalDocType.value = mapped;
    legalDocOpen.value = true;
  } else if (sub === 'search') {
    setTimeout(() => {
      const el = document.getElementById('section-commerce') || document.getElementById('section-catalog');
      if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }, 120);
  }
}

watch(
  () => [route.fullPath, products.value.length],
  () => applyRouteIntent(),
  { immediate: true },
);

watch(inspectedProduct, (prod) => {
  if (props.previewMode) return;
  if (prod?.id) {
    syncSubRoute(`products/${prod.id}`);
  } else if (activeSubPage.value === 'product') {
    syncSubRoute('');
  }
});

watch(legalDocOpen, (open) => {
  if (props.previewMode) return;
  if (open) {
    syncSubRoute(`legal/${activeLegalDocType.value}`);
  } else if (activeSubPage.value === 'legal') {
    syncSubRoute('');
  }
});

watch(cartOpen, (open) => {
  if (props.previewMode) return;
  if (!open && (activeSubPage.value === 'cart' || activeSubPage.value === 'checkout')) {
    syncSubRoute('');
  }
});

watch(buyerOrdersOpen, (open) => {
  if (props.previewMode) return;
  if (!open && activeSubPage.value === 'mypage') {
    syncSubRoute('');
  }
});

if (!props.previewMode) {
  useStorefrontSeo({
    runtime: runtimeRef,
    activeProduct: inspectedProduct,
    activeSubPage,
  });
}

function handleInspectProduct(prod: KkumzEntity) {
  if (props.previewMode) {
    emit('focus-tab', 'CATALOG_EDIT');
    return;
  }
  inspectedProduct.value = prod;
}

function handleQuickAddToCart(prod: KkumzEntity) {
  if (props.previewMode) {
    emit('focus-tab', 'CATALOG_EDIT');
    return;
  }
  let skuId: number | undefined;
  let firstOpt: string | undefined;
  let unitPrice = displayProductPrice(prod);
  let itemStock = Number(prod.stock ?? 0);
  if (Array.isArray(prod.skus) && prod.skus.length > 0) {
    const chosenSku =
      prod.skus.find((s: KkumzEntity) => Number(s.stock ?? 0) - Number(s.lockStock ?? 0) > 0) ||
      prod.skus[0];
    if (chosenSku) {
      if (chosenSku.id) skuId = Number(chosenSku.id);
      unitPrice = Number(chosenSku.promotionPrice || chosenSku.price || unitPrice);
      itemStock = Math.max(0, Number(chosenSku.stock ?? 0) - Number(chosenSku.lockStock ?? 0));
      firstOpt = String(chosenSku.skuCode || '');
      if (typeof chosenSku.spData === 'string' && chosenSku.spData.trim()) {
        try {
          const parsed = JSON.parse(chosenSku.spData);
          if (Array.isArray(parsed)) {
            const joined = parsed.map((p: KkumzEntity) => String(p?.value || '').trim()).filter(Boolean).join(' / ');
            if (joined) firstOpt = joined;
          }
        } catch {
          // keep skuCode fallback
        }
      }
    }
  } else if (Array.isArray(prod.options) && prod.options.length > 0) {
    firstOpt = String(prod.options[0]);
  }
  handleAddCartItem(
    {
      productId: Number(prod.id || 0),
      skuId,
      name: String(prod.name || ''),
      pic: String(prod.pic || ''),
      unitPrice,
      quantity: 1,
      selectedOption: firstOpt || undefined,
      unit: prod.unit ? String(prod.unit) : undefined,
      stock: itemStock,
    },
    true,
  );
}

function handleAddCartItem(item: StorefrontCartItem, openCartAfter: boolean) {
  const existing = cartItems.value.find(
    (c) => c.productId === item.productId && (c.selectedOption || '') === (item.selectedOption || ''),
  );
  if (existing) {
    existing.quantity += item.quantity;
  } else {
    cartItems.value.push({ ...item });
  }
  if (openCartAfter) {
    cartOpen.value = true;
  }
}

function handleUpdateCartQty(index: number, quantity: number) {
  if (cartItems.value[index]) {
    cartItems.value[index].quantity = Math.max(1, quantity);
  }
}

function handleRemoveCartItem(index: number) {
  cartItems.value.splice(index, 1);
}

function handleCheckout(payload: {
  items: StorefrontCartItem[];
  couponCode?: string;
  discountAmount?: number;
  receiverName: string;
  receiverPhone: string;
  receiverPostCode?: string;
  receiverAddress: string;
  agreedTerms?: boolean;
}) {
  emit('checkout', payload);
}

function scrollToFormOrConcierge(messageText: string) {
  if (props.previewMode) return;
  if (sectionAvailability.value.DYNAMIC_FORM) {
    formPrefillMessage.value = messageText;
    const el = document.getElementById('section-form');
    if (el) {
      el.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  } else {
    conciergeOpen.value = true;
    emit('ask-concierge', messageText);
  }
}

function handleSelectSession(session: KkumzEntity) {
  const text = `[세션 참가 신청] ${session.day || ''} ${session.time || ''} ${session.title || ''} (${session.pace || ''})`.trim();
  scrollToFormOrConcierge(text);
}

function handleSelectPlan(plan: KkumzEntity) {
  const text = `[정기 구독 신청] ${plan.tier || ''} (${plan.price || ''}) 구독 안내를 요청합니다.`.trim();
  scrollToFormOrConcierge(text);
}

watch(
  () => props.orderResult,
  (res) => {
    if (res) {
      cartItems.value = [];
      cartOpen.value = false;
    }
  },
);
</script>
