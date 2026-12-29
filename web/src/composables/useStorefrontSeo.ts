import { onBeforeUnmount, watch, type Ref } from 'vue';
import type { KkumzEntity } from '@/types/kkumz';

interface SeoInput {
  runtime: Ref<KkumzEntity | null | undefined>;
  activeProduct: Ref<KkumzEntity | null>;
  activeSubPage: Ref<string>;
}

const MANAGED_ATTR = 'data-kkumz-seo';

function upsertMeta(attrName: 'name' | 'property', key: string, content: string) {
  if (typeof document === 'undefined') return;
  let el = document.head.querySelector(`meta[${attrName}="${key}"]`) as HTMLMetaElement | null;
  if (!el) {
    el = document.createElement('meta');
    el.setAttribute(attrName, key);
    el.setAttribute(MANAGED_ATTR, 'true');
    document.head.appendChild(el);
  }
  el.setAttribute('content', content);
}

function upsertCanonical(href: string) {
  if (typeof document === 'undefined') return;
  let el = document.head.querySelector('link[rel="canonical"]') as HTMLLinkElement | null;
  if (!el) {
    el = document.createElement('link');
    el.setAttribute('rel', 'canonical');
    el.setAttribute(MANAGED_ATTR, 'true');
    document.head.appendChild(el);
  }
  el.setAttribute('href', href);
}

function upsertJsonLd(payload: Record<string, unknown>) {
  if (typeof document === 'undefined') return;
  let el = document.head.querySelector(`script[type="application/ld+json"][${MANAGED_ATTR}="true"]`) as HTMLScriptElement | null;
  if (!el) {
    el = document.createElement('script');
    el.setAttribute('type', 'application/ld+json');
    el.setAttribute(MANAGED_ATTR, 'true');
    document.head.appendChild(el);
  }
  el.textContent = JSON.stringify(payload);
}

export function useStorefrontSeo({ runtime, activeProduct, activeSubPage }: SeoInput) {
  function applySeo() {
    if (typeof document === 'undefined' || !runtime.value) return;
    const rt = runtime.value;
    const brandName = String(rt.brandName || rt.siteName || rt.siteSlug || 'Official Store');
    const slogan = String(rt.brandSlogan || rt.tagline || rt.summary || `${brandName} 공식 온라인 스토어`);
    const origin = typeof window !== 'undefined' ? window.location.origin : '';
    const pathname = typeof window !== 'undefined' ? window.location.pathname : `/s/${rt.siteSlug || ''}`;
    const canonicalUrl = `${origin}${pathname}`;
    const product = activeProduct.value;

    let title = `${brandName} — Official Brand Store`;
    let description = slogan;
    let ogImage = String(rt.heroBannerImage || rt.products?.[0]?.pic || '');
    let ogType = 'website';

    if (product) {
      const prodName = String(product.name || '');
      title = `${prodName} | ${brandName}`;
      description = String(product.subTitle || product.description || slogan).slice(0, 160);
      ogImage = String(product.pic || ogImage);
      ogType = 'product';
    } else if (activeSubPage.value === 'search') {
      title = `상품 검색 | ${brandName}`;
    } else if (activeSubPage.value === 'cart') {
      title = `장바구니 | ${brandName}`;
    } else if (activeSubPage.value === 'checkout') {
      title = `주문·결제 | ${brandName}`;
    } else if (activeSubPage.value === 'mypage') {
      title = `마이페이지 · 주문조회 | ${brandName}`;
    } else if (activeSubPage.value === 'legal') {
      title = `약관 및 정책 안내 | ${brandName}`;
    }

    if (ogImage.startsWith('/') && origin) {
      ogImage = `${origin}${ogImage}`;
    }

    document.title = title;
    upsertMeta('name', 'description', description);
    upsertMeta('property', 'og:type', ogType);
    upsertMeta('property', 'og:title', title);
    upsertMeta('property', 'og:description', description);
    upsertMeta('property', 'og:url', canonicalUrl);
    if (ogImage) {
      upsertMeta('property', 'og:image', ogImage);
    }
    upsertCanonical(canonicalUrl);

    if (product) {
      const priceVal = Number(product.promotionPrice || product.price || 0);
      const stockVal = Number(product.stock ?? 0);
      upsertJsonLd({
        '@context': 'https://schema.org',
        '@type': 'Product',
        name: String(product.name || ''),
        description,
        image: ogImage ? [ogImage] : undefined,
        sku: product.productSn ? String(product.productSn) : String(product.id || ''),
        brand: {
          '@type': 'Brand',
          name: brandName,
        },
        offers: {
          '@type': 'Offer',
          url: canonicalUrl,
          priceCurrency: 'KRW',
          price: priceVal,
          availability: stockVal > 0 ? 'https://schema.org/InStock' : 'https://schema.org/OutOfStock',
        },
      });
    } else {
      const biz = (rt.businessInfo || {}) as Record<string, unknown>;
      upsertJsonLd({
        '@context': 'https://schema.org',
        '@type': 'Store',
        name: brandName,
        description,
        url: canonicalUrl,
        image: ogImage || undefined,
        telephone: biz.csPhone ? String(biz.csPhone) : undefined,
        email: biz.csEmail ? String(biz.csEmail) : undefined,
      });
    }
  }

  watch([runtime, activeProduct, activeSubPage], applySeo, { immediate: true, deep: false });

  onBeforeUnmount(() => {
    if (typeof document === 'undefined') return;
    document.head.querySelectorAll(`[${MANAGED_ATTR}="true"]`).forEach((node) => node.remove());
  });
}
