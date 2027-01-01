package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.payment.TossPaymentConfirmResponse;
import com.empasy.sync.core.payment.TossPaymentsClient;
import com.empasy.sync.kkumz.domain.KkumzDTO.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import static com.empasy.sync.kkumz.domain.KkumzJsonAndTextUtils.*;

/**
 * Kkumz 라이브 멀티사이트 런타임(/s/:siteSlug) 렌더링, SyncShop 주문·SyncCMS 폼 연동 및 AI 컨시어지를 담당하는 협력 컴포넌트입니다.
 */
@Slf4j
@RequiredArgsConstructor
class KkumzStorefrontRuntimeSupport {

    private final KkumzService root;

    Map<String, Object> getSiteRuntime(String siteSlug) {
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        String siteId = String.valueOf(site.get("id"));
        String ideaId = String.valueOf(site.get("ideaId"));
        String siteType = String.valueOf(site.get("siteType"));
        int activeVer = site.get("activeVersion") instanceof Number n ? n.intValue() : 1;

        String currentUser = root.accessMeta().resolveCurrentUsernameFromRequest();
        String ownerUser = site.get("ownerUsername") != null ? String.valueOf(site.get("ownerUsername")).trim() : "";
        boolean isOwner = currentUser != null && !currentUser.isBlank() && currentUser.equalsIgnoreCase(ownerUser);
        boolean canEdit = isOwner || (currentUser != null && !currentUser.isBlank() && root.accessMeta().canEditSite(site, currentUser));
        boolean isPublished = root.accessMeta().isSiteLinkAccessible(site);
        boolean canViewAsMember = canEdit || (currentUser != null && !currentUser.isBlank() && root.accessMeta().isActiveTeamMember(site, currentUser));

        if (root.accessMeta().isHttpRequestActive() && !isPublished && !canViewAsMember) {
            throw new SecurityException("[403] 아직 배포되지 않았거나 비공개 상태인 사이트입니다.");
        }

        Integer publishedVer = root.accessMeta().resolvePublishedVersion(site);
        boolean hasUnpublishedChanges = !isPublished || (publishedVer != null && activeVer > publishedVer);
        int targetVer = (root.accessMeta().isHttpRequestActive() && !canViewAsMember && isPublished && publishedVer != null && publishedVer > 0)
                ? publishedVer
                : activeVer;
        boolean isPreviewMode = !isPublished || (publishedVer != null && targetVer != publishedVer);

        if (!canViewAsMember) {
            root.jdbcTemplate().update("UPDATE kkumz_site SET view_count = view_count + 1 WHERE id = ?", siteId);
        }

        Map<String, Object> activeRel = root.accessMeta().getLatestRelease(siteId, targetVer);
        List<Map<String, Object>> allReleases = root.jdbcTemplate().queryForList("""
                SELECT id, version_no AS "versionNo", release_note AS "releaseNote", deploy_mode AS "deployMode",
                       build_status AS "buildStatus", created_by AS "createdBy", created_at AS "createdAt"
                FROM kkumz_site_release
                WHERE site_id = ?
                ORDER BY version_no DESC
                """, siteId);

        Map<String, Object> layoutSchema = new LinkedHashMap<>(parseJsonObject(String.valueOf(activeRel.get("layoutSchemaJson"))));
        List<Map<String, Object>> ideaAssets = root.assets().listIdeaAssetsInternal(ideaId);
        List<Map<String, Object>> catalog = root.accessMeta().listFeatureCatalog();

        List<String> enabledFeatures = new ArrayList<>();
        if (layoutSchema.get("enabledFeatures") instanceof List<?> efList) {
            for (Object o : efList) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    enabledFeatures.add(String.valueOf(o).trim());
                }
            }
        }
        if (enabledFeatures.isEmpty() && ideaId != null && !ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId)) {
            try {
                List<Map<String, Object>> ideaRows = root.jdbcTemplate().queryForList(
                        "SELECT enabled_features_json::text AS \"ef\" FROM kkumz_idea WHERE id = ? LIMIT 1",
                        ideaId
                );
                if (!ideaRows.isEmpty()) {
                    enabledFeatures.addAll(parseJsonStringList(String.valueOf(ideaRows.get(0).get("ef"))));
                }
            } catch (Exception ignored) {
            }
        }
        layoutSchema.put("enabledFeatures", enabledFeatures);

        List<Map<String, Object>> activeFeatureCards = new ArrayList<>();
        for (Map<String, Object> fc : catalog) {
            String fCode = String.valueOf(fc.getOrDefault("featureCode", ""));
            if (enabledFeatures.contains(fCode)) {
                activeFeatureCards.add(fc);
            }
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> featureBlocks = layoutSchema.get("featureBlocks") instanceof Map<?, ?> fb
                ? new LinkedHashMap<>((Map<String, Object>) fb)
                : new LinkedHashMap<>();

        String siteBrandName = String.valueOf(site.getOrDefault("siteName", "브랜드"));
        String siteBrandSlogan = String.valueOf(site.getOrDefault("brandSlogan", ""));
        String rawCategory = String.valueOf(site.getOrDefault("category", ""));
        String siteCategoryLabel = root.accessMeta().resolveHumanCategoryLabel(rawCategory);
        Map<String, Object> designTokens = new LinkedHashMap<>(parseJsonObject(String.valueOf(activeRel.get("designTokensJson"))));
        List<Map<String, Object>> webideFiles = castMapList(parseJsonList(String.valueOf(activeRel.get("webideFilesJson"))));

        String themeArchetype = resolveThemeArchetype(
                layoutSchema.get("themeArchetype") != null ? String.valueOf(layoutSchema.get("themeArchetype")) : null,
                siteType,
                rawCategory,
                enabledFeatures
        );
        String heroStyle = layoutSchema.get("heroStyle") != null && !String.valueOf(layoutSchema.get("heroStyle")).isBlank()
                ? String.valueOf(layoutSchema.get("heroStyle"))
                : resolveDefaultHeroStyleForArchetype(themeArchetype, siteType);
        String surfaceMode = resolveSurfaceMode(designTokens, themeArchetype);
        String fontPreset = resolveFontPreset(designTokens, themeArchetype);
        designTokens.putIfAbsent("surfaceMode", surfaceMode);
        designTokens.putIfAbsent("fontPreset", fontPreset);
        reconcileSurfaceTokenWithMode(designTokens, surfaceMode);
        reconcilePrimaryTokenWithSurface(designTokens, surfaceMode, themeArchetype);
        layoutSchema.putIfAbsent("themeArchetype", themeArchetype);
        layoutSchema.putIfAbsent("heroStyle", heroStyle);

        Map<String, Object> runtime = new LinkedHashMap<>();
        site.put("isOwner", isOwner);
        site.put("canEdit", canEdit);
        site.put("isPublished", isPublished);
        site.put("publishedVersion", publishedVer);
        site.put("hasUnpublishedChanges", hasUnpublishedChanges);
        site.put("renderedVersion", targetVer);
        site.put("isPreviewMode", isPreviewMode);
        site.put("categoryLabel", siteCategoryLabel);
        runtime.putAll(site);
        runtime.put("isOwner", isOwner);
        runtime.put("canEdit", canEdit);
        runtime.put("isPublished", isPublished);
        runtime.put("publishedVersion", publishedVer);
        runtime.put("publishedAt", site.get("publishedAt"));
        runtime.put("hasUnpublishedChanges", hasUnpublishedChanges);
        runtime.put("renderedVersion", targetVer);
        runtime.put("isPreviewMode", isPreviewMode);
        runtime.put("brandName", site.get("siteName"));
        runtime.put("tagline", site.get("brandSlogan"));
        runtime.put("categoryLabel", siteCategoryLabel);
        runtime.put("site", site);
        runtime.put("activeVersion", activeVer);
        String resolvedDeployMode = activeRel.get("deployMode") != null
                ? String.valueOf(activeRel.get("deployMode")).trim().toUpperCase(java.util.Locale.ROOT)
                : String.valueOf(site.getOrDefault("deployMode", "DYNAMIC_SDUI")).trim().toUpperCase(java.util.Locale.ROOT);
        boolean hasHtmlBundle = webideFiles.stream().anyMatch(f -> {
            String p = f.get("path") != null ? String.valueOf(f.get("path")).toLowerCase(java.util.Locale.ROOT) : "";
            return p.endsWith(".html") || p.endsWith(".htm");
        });
        String resolvedRenderTrack;
        if (KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE.equals(resolvedDeployMode)) {
            resolvedRenderTrack = KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE;
        } else if ("DYNAMIC_SDUI".equals(resolvedDeployMode)) {
            resolvedRenderTrack = "DYNAMIC_SDUI";
        } else {
            resolvedRenderTrack = hasHtmlBundle ? KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE : "DYNAMIC_SDUI";
        }
        runtime.put("deployMode", resolvedDeployMode);
        runtime.put("renderTrack", resolvedRenderTrack);
        runtime.put("releaseNote", activeRel.get("releaseNote"));
        runtime.put("designTokens", designTokens);
        runtime.put("layoutSchema", layoutSchema);
        runtime.put("themeArchetype", themeArchetype);
        runtime.put("surfaceMode", surfaceMode);
        runtime.put("fontPreset", fontPreset);
        runtime.put("heroStyle", heroStyle);
        runtime.put("copyOverrides", layoutSchema.get("copyOverrides") instanceof Map<?, ?> co ? co : Map.of());
        runtime.put("sectionOrder", layoutSchema.get("sectionOrder") instanceof List<?> so ? so : List.of());
        runtime.put("customCss", extractSanitizedCustomCss(webideFiles));
        runtime.put("enabledFeatures", enabledFeatures);
        runtime.put("activeFeatureCards", activeFeatureCards);
        runtime.put("webideFiles", webideFiles);
        runtime.put("releases", allReleases);
        runtime.put("screenSpecs", root.ideaSpec().listIdeaScreensInternal(ideaId));
        runtime.put("assets", ideaAssets);
        String ideaSpecMarkdown = "";
        if (ideaId != null && !ideaId.isBlank() && !"null".equalsIgnoreCase(ideaId)) {
            try {
                List<Map<String, Object>> specRows = root.jdbcTemplate().queryForList(
                        "SELECT spec_markdown AS \"specMarkdown\" FROM kkumz_idea WHERE id = ? LIMIT 1",
                        ideaId
                );
                if (!specRows.isEmpty() && specRows.get(0).get("specMarkdown") != null) {
                    ideaSpecMarkdown = String.valueOf(specRows.get(0).get("specMarkdown"));
                }
            } catch (Exception ignored) {
                ideaSpecMarkdown = "";
            }
        }
        runtime.put("specMarkdown", ideaSpecMarkdown);
        runtime.put("products", List.of());
        runtime.put("categories", List.of());
        runtime.put("coupons", List.of());
        runtime.put("articles", List.of());
        runtime.put("banners", List.of());
        runtime.put("attributes", List.of());
        runtime.put("skus", List.of());
        runtime.put("brandProfile", Map.of());
        runtime.put("companyAddress", Map.of());

        String resolvedSlug = String.valueOf(site.get("siteSlug"));
        Long shopSiteId = site.get("shopSiteId") != null ? ((Number) site.get("shopSiteId")).longValue() : null;
        Long cmsSiteId = site.get("cmsSiteId") != null ? ((Number) site.get("cmsSiteId")).longValue() : null;

        SiteEngineCapabilities capabilities = resolveSiteEngineCapabilities(
                enabledFeatures, catalog, siteType, shopSiteId, cmsSiteId);
        Map<String, Object> commerceData = Map.of();
        boolean hasLiveShopProducts = false;
        boolean hasLiveShopCategories = false;
        if (capabilities.commerceEnabled()) {
            try {
                commerceData = loadCommerceData(shopSiteId, resolvedSlug);
                runtime.put("commerceSyncStatus", "LIVE");
            } catch (Exception commerceErr) {
                log.warn("SyncShop 스토어 데이터 실시간 동기화 지연 (siteSlug={}, shopSiteId={}): {}",
                        resolvedSlug, shopSiteId, commerceErr.getMessage());
                commerceData = Map.of(
                        "shopSiteId", shopSiteId != null ? shopSiteId : 0L,
                        "products", List.of(),
                        "banners", List.of(),
                        "categories", List.of(),
                        "coupons", List.of()
                );
                runtime.put("commerceSyncStatus", "DEGRADED");
                runtime.put("commerceSyncWarning", "커머스 엔진 실시간 연결이 일시 지연되어 저장된 카탈로그 스냅샷을 표시합니다.");
            }
            runtime.put("commerce", commerceData);
            List<Map<String, Object>> skuList = commerceData.get("skus") instanceof List<?> sl
                    ? castMapList(sl)
                    : List.of();
            runtime.put("skus", skuList);
            if (commerceData.get("products") instanceof List<?> pList && !pList.isEmpty()) {
                runtime.put("products", attachSkusToProducts(castMapList(pList), skuList));
                hasLiveShopProducts = true;
            }
            if (commerceData.get("categories") instanceof List<?> cList && !cList.isEmpty()) {
                runtime.put("categories", cList);
                hasLiveShopCategories = true;
            }
            if (commerceData.get("coupons") instanceof List<?> cpList) {
                runtime.put("coupons", cpList);
            }
            if (commerceData.get("attributes") instanceof List<?> attrList) {
                runtime.put("attributes", attrList);
            }
            if (commerceData.get("brandProfile") instanceof Map<?, ?> bp) {
                runtime.put("brandProfile", bp);
            }
            if (commerceData.get("companyAddress") instanceof Map<?, ?> ca) {
                runtime.put("companyAddress", ca);
            }
            if (commerceData.get("banners") instanceof List<?> bList && !bList.isEmpty()) {
                runtime.put("banners", bList);
            }
            if (commerceData.get("businessInfo") instanceof Map<?, ?> biz) {
                runtime.put("businessInfo", biz);
            }
            if (commerceData.get("legalDocs") instanceof Map<?, ?> legal) {
                runtime.put("legalDocs", legal);
            }
            Map<String, Object> shippingPolicy = new LinkedHashMap<>();
            if (commerceData.get("baseShippingFee") != null) {
                shippingPolicy.put("baseShippingFee", commerceData.get("baseShippingFee"));
            }
            if (commerceData.get("freeShippingThreshold") != null) {
                shippingPolicy.put("freeShippingThreshold", commerceData.get("freeShippingThreshold"));
            }
            if (commerceData.get("remoteAreaFee") != null) {
                shippingPolicy.put("remoteAreaFee", commerceData.get("remoteAreaFee"));
            }
            if (!shippingPolicy.isEmpty()) {
                runtime.put("shippingPolicy", shippingPolicy);
            }
        }
        String tossClientKey = root.resolveTossPublicClientKey();
        if (tossClientKey != null && !tossClientKey.isBlank()) {
            runtime.put("tossClientKey", tossClientKey.trim());
        }

        boolean cmsEnabled = root.syncServiceApiClient() != null && root.syncServiceApiClient().isCmsEnabled();
        if (capabilities.contentEnabled() && cmsEnabled && cmsSiteId != null) {
            Map<String, Object> cmsData = loadCmsData(cmsSiteId, resolvedSlug);
            runtime.put("cms", cmsData);
            if (cmsData.get("articles") instanceof List<?> aList) {
                runtime.put("articles", aList);
            }
            if (cmsData.get("banners") instanceof List<?> bList) {
                runtime.put("banners", bList);
            }
        } else if (shopSiteId != null && root.syncServiceApiClient() != null) {
            try {
                Map<String, Object> shopCms = root.syncServiceApiClient().fetchShopCmsContent(shopSiteId, resolvedSlug);
                if (shopCms != null && !shopCms.isEmpty()) {
                    runtime.put("cms", shopCms);
                    if (shopCms.get("articles") instanceof List<?> aList && !aList.isEmpty()) {
                        runtime.put("articles", aList);
                    }
                    if (shopCms.get("banners") instanceof List<?> bList && !bList.isEmpty()
                            && (!(runtime.get("banners") instanceof List<?> eb) || eb.isEmpty())) {
                        runtime.put("banners", bList);
                    }
                    if (shopCms.get("faqs") instanceof List<?> fList && !fList.isEmpty()
                            && !(featureBlocks.get("faqItems") instanceof List<?> ef && !ef.isEmpty())) {
                        featureBlocks.put("faqItems", fList);
                    }
                }
            } catch (Exception e) {
                log.debug("[KkumzRuntime] SyncShop 내장 CMS 조회 생략 (siteSlug={}): {}", resolvedSlug, e.getMessage());
            }
        }

        // Split-Brain 방지: SyncShop 실 상품/카테고리가 존재하면 DB 원장을 우선(SSOT)하고 없을 때만 스튜디오 초안 폴백
        if (!hasLiveShopProducts && layoutSchema.get("customProducts") instanceof List<?> cp && !cp.isEmpty()) {
            runtime.put("products", cp);
        }
        if (!hasLiveShopCategories && layoutSchema.get("customCategories") instanceof List<?> cc && !cc.isEmpty()) {
            runtime.put("categories", cc);
        }
        if ((!(runtime.get("articles") instanceof List<?> exArts) || exArts.isEmpty())
                && layoutSchema.get("customArticles") instanceof List<?> ca && !ca.isEmpty()) {
            runtime.put("articles", ca);
        } else if (runtime.get("articles") instanceof List<?> existingArts && existingArts.isEmpty()
                && commerceData.get("subjects") instanceof List<?> subjectList && !subjectList.isEmpty()) {
            runtime.put("articles", subjectList);
        }

        runtime.put("pollResults", loadPollResults(siteId));

        hydrateFeatureBlocksStrict(
                siteBrandName,
                siteBrandSlogan,
                rawCategory,
                enabledFeatures,
                ideaAssets,
                commerceData,
                featureBlocks
        );
        layoutSchema.put("featureBlocks", featureBlocks);
        runtime.put("featureBlocks", featureBlocks);

        boolean allowForm = !Boolean.FALSE.equals(layoutSchema.get("showCmsForm"))
                && (layoutSchema.get("customCmsForm") instanceof Map<?, ?>
                || (runtime.get("cms") instanceof Map<?, ?> cm && cm.get("forms") instanceof List<?> fl && !fl.isEmpty())
                || hasAnyFormFeature(enabledFeatures));
        if (allowForm) {
            if (layoutSchema.get("customCmsForm") instanceof Map<?, ?> cf && !cf.isEmpty()) {
                runtime.put("cmsForm", new LinkedHashMap<>((Map<String, Object>) cf));
            } else if (runtime.get("cms") instanceof Map<?, ?> cmsMap && cmsMap.get("forms") instanceof List<?> fList && !fList.isEmpty()) {
                runtime.put("cmsForm", new LinkedHashMap<>((Map<String, Object>) fList.get(0)));
            }
        }
        runtime.put("galleryImages", root.assets().resolveGalleryAssets(layoutSchema, ideaAssets));
        runtime.put("downloadableDocs", root.assets().resolveDocumentAssets(layoutSchema, ideaAssets));

        runtime.put("recruits", root.communityAdmin().listSiteRecruitsInternal(siteId));
        runtime.put("teamMembers", root.communityAdmin().listSiteTeamMembersInternal(siteId));
        runtime.put("comments", root.communityAdmin().listSiteCommentsInternal(siteId));

        return runtime;
    }

    Map<String, Object> createCommerceOrder(String siteSlug, CommerceOrderRequest req) {
        boolean hasItems = req != null && req.getItems() != null && !req.getItems().isEmpty();
        if (req == null || (!hasItems && req.getProductId() == null)) {
            throw new IllegalArgumentException("주문 상품 목록(items) 또는 상품 ID(productId)는 필수입니다.");
        }
        if (req.getReceiverName() == null || req.getReceiverName().isBlank()) {
            throw new IllegalArgumentException("수령인 성함(receiverName)은 필수입니다.");
        }
        if (req.getReceiverPhone() == null || req.getReceiverPhone().isBlank()) {
            throw new IllegalArgumentException("수령인 연락처(receiverPhone)는 필수입니다.");
        }
        if (req.getReceiverAddress() == null || req.getReceiverAddress().isBlank()) {
            throw new IllegalArgumentException("배송지 주소(receiverAddress)는 필수입니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        root.accessMeta().assertSiteReadable(site);
        Long shopSiteId = site.get("shopSiteId") != null ? ((Number) site.get("shopSiteId")).longValue() : null;
        if (shopSiteId == null) {
            throw new IllegalStateException("해당 사이트에 매핑된 SyncShop 스토어 ID(shopSiteId)가 없습니다: " + siteSlug);
        }

        int totalQty = 0;
        List<Map<String, Object>> normalizedItems = new ArrayList<>();
        if (hasItems) {
            for (CommerceOrderItemRequest item : req.getItems()) {
                if (item == null || item.getProductId() == null) {
                    continue;
                }
                int qty = (item.getQuantity() != null && item.getQuantity() > 0) ? item.getQuantity() : 1;
                Map<String, Object> itemMap = new LinkedHashMap<>();
                itemMap.put("productId", item.getProductId());
                if (item.getSkuId() != null && item.getSkuId() > 0) {
                    itemMap.put("skuId", item.getSkuId());
                }
                itemMap.put("quantity", qty);
                normalizedItems.add(itemMap);
                totalQty += qty;
            }
        }
        if (normalizedItems.isEmpty() && req.getProductId() != null) {
            int qty = (req.getQuantity() != null && req.getQuantity() > 0) ? req.getQuantity() : 1;
            Map<String, Object> single = new LinkedHashMap<>();
            single.put("productId", req.getProductId());
            if (req.getSkuId() != null && req.getSkuId() > 0) {
                single.put("skuId", req.getSkuId());
            }
            single.put("quantity", qty);
            normalizedItems.add(single);
            totalQty = qty;
        }
        if (normalizedItems.isEmpty()) {
            throw new IllegalArgumentException("유효한 주문 상품 항목이 없습니다.");
        }

        String receiverName = req.getReceiverName().trim();
        String receiverPhone = req.getReceiverPhone().trim();
        String receiverAddress = req.getReceiverAddress().trim();
        String resolvedSlug = String.valueOf(site.get("siteSlug"));

        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncShop 서비스 API 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
        }

        // 클라이언트 임의 discountAmount는 절대 전송·신뢰하지 않으며, 가격·할인·배송비는 SyncShop 서버 원장에서 계산합니다.
        Map<String, Object> orderPayload = new LinkedHashMap<>();
        orderPayload.put("items", normalizedItems);
        orderPayload.put("productId", normalizedItems.get(0).get("productId"));
        if (normalizedItems.get(0).get("skuId") != null) {
            orderPayload.put("skuId", normalizedItems.get(0).get("skuId"));
        }
        orderPayload.put("quantity", totalQty);
        orderPayload.put("receiverName", receiverName);
        orderPayload.put("receiverPhone", receiverPhone);
        orderPayload.put("receiverAddress", receiverAddress);
        if (req.getReceiverPostCode() != null && !req.getReceiverPostCode().isBlank()) {
            orderPayload.put("receiverPostCode", req.getReceiverPostCode().trim());
        }
        orderPayload.put("note", req.getNote() != null ? req.getNote() : "");
        if (req.getCouponCode() != null && !req.getCouponCode().isBlank()) {
            orderPayload.put("couponCode", req.getCouponCode().trim());
        }
        orderPayload.put("agreedTerms", Boolean.TRUE.equals(req.getAgreedTerms()));
        if (req.getIdempotencyKey() != null && !req.getIdempotencyKey().isBlank()) {
            orderPayload.put("idempotencyKey", req.getIdempotencyKey().trim());
        }
        String buyerAuthHeader = resolveBuyerAuthorizationHeader();
        if (buyerAuthHeader != null && !buyerAuthHeader.isBlank()) {
            orderPayload.put("buyerToken", buyerAuthHeader);
        }

        Map<String, Object> apiResult = new LinkedHashMap<>(apiClient.createShopOrder(shopSiteId, resolvedSlug, orderPayload));
        String orderSn = String.valueOf(apiResult.getOrDefault("orderSn", ""));
        if (orderSn.isBlank()) {
            throw new IllegalStateException("SyncShop 주문 API 응답에 필수 주문번호(orderSn)가 누락되었습니다.");
        }
        String productName = String.valueOf(apiResult.getOrDefault("productName", "브랜드 상품"));
        Object payAmount = apiResult.getOrDefault("payAmount", 0);

        root.accessMeta().createNotification(
                String.valueOf(site.get("ownerUsername")),
                "COMMERCE_ORDER",
                "[" + site.get("siteName") + "] 신규 주문 접수 (결제 대기: " + orderSn + ")",
                receiverName + " 고객님이 '" + productName + "' " + totalQty + "건(" + payAmount + "원) 주문을 생성했습니다.",
                "/s/" + resolvedSlug
        );
        long orderAmountKrw = payAmount instanceof Number n ? n.longValue() : 0L;
        root.accessMeta().recordConversionEvent(
                String.valueOf(site.get("id")),
                site.get("ideaId") != null ? String.valueOf(site.get("ideaId")) : null,
                resolvedSlug,
                "ORDER_CREATED",
                receiverName,
                orderAmountKrw,
                Map.of("orderSn", orderSn, "productName", productName, "quantity", totalQty)
        );
        apiResult.put("shopSiteId", shopSiteId);
        apiResult.put("status", "PENDING_PAYMENT");
        apiResult.put("paymentRequired", true);
        apiResult.putIfAbsent("orderedAt", Timestamp.from(Instant.now()));
        return apiResult;
    }

    private String resolveBuyerAuthorizationHeader() {
        try {
            org.springframework.web.context.request.RequestAttributes attrs =
                    org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
            if (attrs instanceof org.springframework.web.context.request.ServletRequestAttributes sra) {
                String hdr = sra.getRequest().getHeader("X-Buyer-Authorization");
                if (hdr != null && !hdr.isBlank()) {
                    return hdr.trim();
                }
            }
        } catch (Exception ignored) {
            // No active servlet request context
        }
        return null;
    }

    /**
     * ADR-05 단일 PG 결제 원장 정책:
     * Toss Payments PG 결제 승인·보상 취소·원장 기록(oms_payment_ledger) 및 재고 차감을
     * 단일 결제 권한 주체인 SyncShop Portal로 위임하여 확정합니다.
     */
    Map<String, Object> confirmCommerceOrderPayment(String siteSlug, ConfirmCommercePaymentRequest req) {
        if (req == null || req.getPaymentKey() == null || req.getPaymentKey().isBlank()) {
            throw new IllegalArgumentException("결제 키(paymentKey)는 필수입니다.");
        }
        String orderSn = req.getOrderSn() != null ? req.getOrderSn().trim() : "";
        if (orderSn.isBlank()) {
            throw new IllegalArgumentException("주문번호(orderSn)는 필수입니다.");
        }

        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        root.accessMeta().assertSiteReadable(site);
        Long shopSiteId = site.get("shopSiteId") != null ? ((Number) site.get("shopSiteId")).longValue() : null;
        if (shopSiteId == null) {
            throw new IllegalStateException("해당 사이트에 매핑된 SyncShop 스토어 ID(shopSiteId)가 없습니다: " + siteSlug);
        }
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncShop 서비스 API 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
        }

        String resolvedSlug = String.valueOf(site.get("siteSlug"));
        Map<String, Object> confirmPayload = new LinkedHashMap<>();
        confirmPayload.put("orderSn", orderSn);
        confirmPayload.put("paymentKey", req.getPaymentKey().trim());

        // 단위 테스트에서 명시적 TossPaymentsClient 오버라이드가 주입된 경우에만 로컬 사전 검증 유지
        if (root.hasExplicitTossClientOverride()) {
            Map<String, Object> order = apiClient.fetchShopOrder(shopSiteId, resolvedSlug, orderSn);
            if (order == null || order.isEmpty()) {
                throw new IllegalArgumentException("결제 승인 대상 주문을 찾을 수 없습니다: " + orderSn);
            }
            Object rawPayAmount = order.get("payAmount");
            if (rawPayAmount == null) {
                throw new IllegalStateException("SyncShop 주문 원장에 결제 금액(payAmount)이 누락되었습니다: " + orderSn);
            }
            BigDecimal dbPayAmount = rawPayAmount instanceof BigDecimal bd
                    ? bd.setScale(0, RoundingMode.HALF_UP)
                    : new BigDecimal(String.valueOf(rawPayAmount)).setScale(0, RoundingMode.HALF_UP);
            TossPaymentConfirmResponse confirmed = root.tossPaymentsClient()
                    .confirmPayment(req.getPaymentKey().trim(), orderSn, dbPayAmount.longValueExact());
            confirmPayload.put("payAmount", dbPayAmount);
            confirmPayload.put("method", confirmed.getMethod());
            confirmPayload.put("approvedAt", confirmed.getApprovedAt());
            confirmPayload.put("receiptUrl", confirmed.getReceiptUrl());
        }

        Map<String, Object> shopConfirmed = apiClient.confirmShopOrderPayment(shopSiteId, resolvedSlug, confirmPayload);

        String summaryProductName = String.valueOf(shopConfirmed.getOrDefault("productName", "브랜드 상품"));
        Object confirmedPayAmount = shopConfirmed.getOrDefault("payAmount", 0);

        root.accessMeta().createNotification(
                String.valueOf(site.get("ownerUsername")),
                "COMMERCE_ORDER",
                "[" + site.get("siteName") + "] 결제 완료 신규 주문 (" + orderSn + ")",
                summaryProductName + " (" + confirmedPayAmount + "원) 결제가 완료되었습니다.",
                "/s/" + resolvedSlug
        );
        long paidAmountKrw = confirmedPayAmount instanceof Number n ? n.longValue() : 0L;
        root.accessMeta().recordConversionEvent(
                String.valueOf(site.get("id")),
                site.get("ideaId") != null ? String.valueOf(site.get("ideaId")) : null,
                resolvedSlug,
                "ORDER_PAID",
                "buyer",
                paidAmountKrw,
                Map.of("orderSn", orderSn, "productName", summaryProductName)
        );

        Map<String, Object> res = new LinkedHashMap<>(shopConfirmed);
        res.put("orderSn", orderSn);
        res.put("shopSiteId", shopSiteId);
        res.putIfAbsent("paymentKey", req.getPaymentKey().trim());
        res.put("status", "PAID_READY_FOR_SHIPMENT");
        return res;
    }

    Map<String, Object> submitCmsForm(String siteSlug, CmsFormSubmitRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("신청 폼 요청 데이터(req)가 비어 있습니다.");
        }
        String applicant = (req.getApplicantName() != null && !req.getApplicantName().isBlank())
                ? req.getApplicantName().trim()
                : (req.getExtraFields() != null && req.getExtraFields().get("applicant_name") != null
                ? String.valueOf(req.getExtraFields().get("applicant_name")).trim()
                : "");
        if (applicant.isBlank()) {
            throw new IllegalArgumentException("신청자 성함(applicantName)은 필수입니다.");
        }
        String phone = (req.getPhone() != null && !req.getPhone().isBlank())
                ? req.getPhone().trim()
                : (req.getExtraFields() != null && req.getExtraFields().get("phone") != null
                ? String.valueOf(req.getExtraFields().get("phone")).trim()
                : "");
        if (phone.isBlank()) {
            throw new IllegalArgumentException("신청자 연락처(phone)는 필수입니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        Long cmsSiteId = site.get("cmsSiteId") != null ? ((Number) site.get("cmsSiteId")).longValue() : null;
        String resolvedSlug = String.valueOf(site.get("siteSlug"));

        Map<String, Object> payload = new LinkedHashMap<>();
        if (req.getExtraFields() != null) {
            payload.putAll(req.getExtraFields());
        }
        payload.put("applicantName", applicant);
        payload.put("applicant_name", applicant);
        payload.put("phone", phone);
        if (req.getFormId() != null) {
            payload.put("formId", req.getFormId());
        }
        if (req.getOptionValue() != null && !req.getOptionValue().isBlank()) {
            payload.put("optionValue", req.getOptionValue().trim());
            payload.put("option_value", req.getOptionValue().trim());
        }
        if (req.getMessage() != null && !req.getMessage().isBlank()) {
            payload.put("message", req.getMessage().trim());
        }

        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        boolean useExternalCms = cmsSiteId != null && apiClient != null && apiClient.isCmsEnabled();
        String submissionId = "fsub-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        String formIdStr = req.getFormId() != null ? String.valueOf(req.getFormId()) : null;
        Map<String, Object> apiResult;
        if (useExternalCms) {
            apiResult = new LinkedHashMap<>(apiClient.submitCmsForm(cmsSiteId, resolvedSlug, payload));
            apiResult.put("cmsSiteId", cmsSiteId);
            apiResult.putIfAbsent("submissionId", submissionId);
        } else {
            apiResult = new LinkedHashMap<>();
            apiResult.put("submissionId", submissionId);
            apiResult.put("storage", "KKUMZ_NATIVE");
        }
        // SyncCMS 활성 시에도 워크스페이스 문의 접수함 및 멀티사이트 활성도 KPI 집계를 위해 로컬 원장에 함께 기록합니다.
        root.jdbcTemplate().update("""
                INSERT INTO kkumz_form_submission (
                    id, site_id, site_slug, form_id, applicant_name, phone, option_value, message,
                    extra_fields_json, privacy_agreed, status, submitted_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, TRUE, 'RECEIVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                submissionId,
                siteId,
                resolvedSlug,
                formIdStr,
                applicant,
                phone,
                req.getOptionValue() != null ? req.getOptionValue().trim() : null,
                req.getMessage() != null ? req.getMessage().trim() : null,
                toJson(payload)
        );
        root.accessMeta().recordConversionEvent(
                siteId,
                site.get("ideaId") != null ? String.valueOf(site.get("ideaId")) : null,
                resolvedSlug,
                "FORM_SUBMITTED",
                applicant,
                0L,
                Map.of("submissionId", submissionId, "optionValue", req.getOptionValue() != null ? req.getOptionValue().trim() : "")
        );

        root.accessMeta().createNotification(
                String.valueOf(site.get("ownerUsername")),
                "CMS_FORM_SUBMIT",
                "[" + site.get("siteName") + "] 신규 온라인 신청 접수",
                applicant + "님이 참가/예약 신청서를 제출했습니다.",
                "/s/" + resolvedSlug
        );
        Integer totalSubmissions = root.jdbcTemplate().queryForObject(
                "SELECT COUNT(*) FROM kkumz_form_submission WHERE site_id = ?",
                Integer.class,
                siteId
        );
        apiResult.put("applicantName", applicant);
        apiResult.put("submittedData", payload);
        apiResult.putIfAbsent("totalSubmissions", totalSubmissions != null ? totalSubmissions : 1);
        apiResult.putIfAbsent("status", "RECEIVED");
        apiResult.putIfAbsent("submittedAt", Timestamp.from(Instant.now()));
        return apiResult;
    }

    List<Map<String, Object>> listSiteFormSubmissions(String siteSlug) {
        root.accessMeta().assertSiteEditable(siteSlug);
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        String siteId = String.valueOf(site.get("id"));
        List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                SELECT id, site_id AS "siteId", site_slug AS "siteSlug", form_id AS "formId",
                       applicant_name AS "applicantName", phone,
                       option_value AS "optionValue", message,
                       extra_fields_json::text AS "extraFieldsJson", privacy_agreed AS "privacyAgreed",
                       status, submitted_at AS "createdAt"
                FROM kkumz_form_submission
                WHERE site_id = ?
                ORDER BY submitted_at DESC
                LIMIT 200
                """, siteId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> copy = new LinkedHashMap<>(row);
            copy.put("payload", parseJsonObject(String.valueOf(copy.remove("extraFieldsJson"))));
            result.add(copy);
        }
        return result;
    }

    Map<String, Object> voteSitePoll(String siteSlug, PollVoteRequest req) {
        if (req == null || req.getOptionIndex() == null || req.getOptionIndex() < 0) {
            throw new IllegalArgumentException("선택한 투표 옵션 인덱스(optionIndex)가 유효하지 않습니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        root.accessMeta().assertSiteReadable(site);
        String siteId = String.valueOf(site.get("id"));
        String pollKey = (req.getPollKey() != null && !req.getPollKey().isBlank()) ? req.getPollKey().trim() : "default";
        String rawFp = (req.getVoterFingerprint() != null && !req.getVoterFingerprint().isBlank())
                ? req.getVoterFingerprint().trim()
                : root.accessMeta().resolveClientIpFromRequest();
        if (rawFp == null || rawFp.isBlank()) {
            rawFp = "anon-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        }
        String voterHash = com.empasy.sync.kkumz.system.KkumzSystemService.computeTokenHash(siteId + ":" + pollKey + ":" + rawFp);

        Integer existingVote = root.jdbcTemplate().queryForObject(
                "SELECT COUNT(*) FROM kkumz_poll_vote WHERE site_id = ? AND poll_key = ? AND voter_fingerprint = ?",
                Integer.class, siteId, pollKey, voterHash
        );
        boolean alreadyVoted = existingVote != null && existingVote > 0;
        if (!alreadyVoted) {
            String voteId = "pvote-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            String resolvedSlug = String.valueOf(site.get("siteSlug"));
            try {
                root.jdbcTemplate().update("""
                        INSERT INTO kkumz_poll_vote (id, site_id, site_slug, poll_key, option_index, option_label, voter_fingerprint, voted_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                        """,
                        voteId,
                        siteId,
                        resolvedSlug,
                        pollKey,
                        req.getOptionIndex(),
                        req.getOptionLabel() != null ? req.getOptionLabel().trim() : ("옵션 " + (req.getOptionIndex() + 1)),
                        voterHash
                );
            } catch (DataIntegrityViolationException dupEx) {
                log.debug("[KkumzRuntime] 동시 중복 투표 감지(멱등 처리): siteId={}, pollKey={}", siteId, pollKey);
                alreadyVoted = true;
            }
        }
        Map<String, Object> tallies = loadPollResults(siteId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("siteSlug", site.get("siteSlug"));
        res.put("pollKey", pollKey);
        res.put("alreadyVoted", alreadyVoted);
        res.put("results", tallies.getOrDefault(pollKey, Map.of("totalVotes", 0, "counts", Map.of())));
        return res;
    }

    private Map<String, Object> loadPollResults(String siteId) {
        Map<String, Object> byPoll = new LinkedHashMap<>();
        try {
            List<Map<String, Object>> rows = root.jdbcTemplate().queryForList("""
                    SELECT poll_key AS "pollKey", option_index AS "optionIndex", COUNT(*) AS "voteCount"
                    FROM kkumz_poll_vote
                    WHERE site_id = ?
                    GROUP BY poll_key, option_index
                    ORDER BY poll_key ASC, option_index ASC
                    """, siteId);
            Map<String, Map<Integer, Long>> grouped = new LinkedHashMap<>();
            for (Map<String, Object> r : rows) {
                String pk = String.valueOf(r.getOrDefault("pollKey", "default"));
                int idx = r.get("optionIndex") instanceof Number n ? n.intValue() : 0;
                long cnt = r.get("voteCount") instanceof Number n ? n.longValue() : 0L;
                grouped.computeIfAbsent(pk, k -> new LinkedHashMap<>()).put(idx, cnt);
            }
            for (Map.Entry<String, Map<Integer, Long>> entry : grouped.entrySet()) {
                long total = entry.getValue().values().stream().mapToLong(Long::longValue).sum();
                Map<String, Object> stat = new LinkedHashMap<>();
                stat.put("totalVotes", total);
                stat.put("counts", entry.getValue());
                byPoll.put(entry.getKey(), stat);
            }
        } catch (Exception e) {
            log.debug("[KkumzRuntime] kkumz_poll_vote 조회 생략: {}", e.getMessage());
        }
        return byPoll;
    }

    Map<String, Object> searchSiteCommerceProducts(String siteSlug, Map<String, String> queryParams) {
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        root.accessMeta().assertSiteReadable(site);
        Long shopSiteId = site.get("shopSiteId") != null ? ((Number) site.get("shopSiteId")).longValue() : null;
        if (shopSiteId == null) {
            return Map.of("list", List.of(), "total", 0);
        }
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncShop 서비스 API 클라이언트가 구성되지 않았습니다.");
        }
        return apiClient.searchShopProducts(shopSiteId, queryParams);
    }

    Map<String, Object> lookupGuestCommerceOrder(String siteSlug, GuestOrderLookupRequest req) {
        if (req == null || req.getOrderSn() == null || req.getOrderSn().isBlank()) {
            throw new IllegalArgumentException("주문번호(orderSn)는 필수입니다.");
        }
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        root.accessMeta().assertSiteReadable(site);
        Long shopSiteId = site.get("shopSiteId") != null ? ((Number) site.get("shopSiteId")).longValue() : null;
        if (shopSiteId == null) {
            throw new IllegalStateException("해당 사이트에 매핑된 SyncShop 스토어 ID(shopSiteId)가 없습니다.");
        }
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncShop 서비스 API 클라이언트가 구성되지 않았습니다.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderSn", req.getOrderSn().trim());
        if (req.getReceiverPhone() != null && !req.getReceiverPhone().isBlank()) {
            payload.put("receiverPhone", req.getReceiverPhone().trim());
        }
        if (req.getGuestAccessToken() != null && !req.getGuestAccessToken().isBlank()) {
            payload.put("guestAccessToken", req.getGuestAccessToken().trim());
        }
        return apiClient.lookupGuestShopOrder(shopSiteId, String.valueOf(site.get("siteSlug")), payload);
    }

    void provisionSyncShopSellerBestEffort(Map<String, Object> idea, Long shopSiteId, String siteSlug) {
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null || shopSiteId == null || idea == null) {
            return;
        }
        String username = idea.get("authorUsername") != null ? String.valueOf(idea.get("authorUsername")).trim() : "";
        if (username.isBlank()) {
            return;
        }
        String realname = idea.get("authorDisplayName") != null ? String.valueOf(idea.get("authorDisplayName")).trim() : username;
        String email = username + "@kkumz.kr";
        try {
            List<Map<String, Object>> uRows = root.jdbcTemplate().queryForList(
                    "SELECT email, realname FROM sys_user WHERE username = ? AND del_flag = 0 LIMIT 1",
                    username
            );
            if (!uRows.isEmpty()) {
                if (uRows.get(0).get("email") != null && !String.valueOf(uRows.get(0).get("email")).isBlank()) {
                    email = String.valueOf(uRows.get(0).get("email")).trim();
                }
                if (uRows.get(0).get("realname") != null && !String.valueOf(uRows.get(0).get("realname")).isBlank()) {
                    realname = String.valueOf(uRows.get(0).get("realname")).trim();
                }
            }
            apiClient.provisionShopSeller(username, realname, email, shopSiteId, siteSlug);
        } catch (Exception e) {
            log.warn("[KkumzRuntime] SyncShop 판매자 자동 프로비저닝 경고 (username={}, shopSiteId={}): {}",
                    username, shopSiteId, e.getMessage());
        }
    }

    Map<String, Object> createShopAdminSsoRedirect(String siteSlug) {
        root.accessMeta().assertSiteEditable(siteSlug);
        String currentUser = root.accessMeta().requireAuthenticatedUsername();
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        Long shopSiteId = site.get("shopSiteId") != null ? ((Number) site.get("shopSiteId")).longValue() : null;
        if (shopSiteId == null) {
            throw new IllegalStateException("SyncShop 스토어가 프로비저닝되지 않은 사이트입니다.");
        }
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncShop 서비스 API 클라이언트가 구성되지 않았습니다.");
        }
        String resolvedSlug = String.valueOf(site.get("siteSlug"));
        String ownerUser = site.get("ownerUsername") != null ? String.valueOf(site.get("ownerUsername")).trim() : currentUser;
        String targetUser = root.accessMeta().isAdminUser(currentUser) ? currentUser : ownerUser;

        // 판매자 계정 미생성 상태일 수 있으므로 멱등 프로비저닝 후 1회용 티켓 발급
        if (!root.accessMeta().isAdminUser(targetUser)) {
            provisionSyncShopSellerBestEffort(
                    Map.of("authorUsername", targetUser, "authorDisplayName", String.valueOf(site.getOrDefault("ownerDisplayName", targetUser))),
                    shopSiteId,
                    resolvedSlug
            );
        }

        Map<String, Object> ticketRes = apiClient.issueShopAdminSsoTicket(targetUser, shopSiteId, resolvedSlug);
        String ticket = ticketRes.get("ticket") != null ? String.valueOf(ticketRes.get("ticket")) : "";
        if (ticket.isBlank()) {
            throw new IllegalStateException("SyncShop Admin SSO 티켓 발급에 실패했습니다.");
        }
        String adminWebUrl = apiClient.resolveShopAdminWebUrl();
        String redirectUrl = (adminWebUrl != null && !adminWebUrl.isBlank() ? adminWebUrl : "")
                + "/#/tokenLogin?ticket=" + java.net.URLEncoder.encode(ticket, java.nio.charset.StandardCharsets.UTF_8)
                + "&siteId=" + shopSiteId;

        Map<String, Object> result = new LinkedHashMap<>(ticketRes);
        result.put("redirectUrl", redirectUrl);
        result.put("shopSiteId", shopSiteId);
        result.put("siteSlug", resolvedSlug);
        return result;
    }

    Map<String, Object> askSiteConcierge(String siteSlug, SiteConciergeRequest req) {
        if (req == null || req.getQuestion() == null || req.getQuestion().isBlank()) {
            throw new IllegalArgumentException("질문 내용(question)은 필수입니다.");
        }
        Map<String, Object> runtime = getSiteRuntime(siteSlug);
        @SuppressWarnings("unchecked")
        Map<String, Object> site = (Map<String, Object>) runtime.get("site");
        String siteName = String.valueOf(site.get("siteName"));
        String slogan = String.valueOf(site.get("brandSlogan"));
        String ideaId = String.valueOf(site.get("ideaId"));
        String question = req.getQuestion().trim();
        String enrichedQuestion = root.assets().buildConciergeQuestionWithContext(question, ideaId, runtime);

        String answer = root.ensureAiGateway().executeStagePrompt("CONCIERGE", Map.of(
                "siteName", siteName,
                "brandSlogan", slogan,
                "question", enrichedQuestion
        ));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("siteSlug", siteSlug);
        response.put("siteName", siteName);
        response.put("question", question);
        response.put("answer", answer);
        response.put("answeredAt", Timestamp.from(Instant.now()));
        return response;
    }

    private Map<String, Object> loadCommerceData(Long shopSiteId, String siteSlug) {
        if (shopSiteId == null) {
            return Map.of(
                    "shopSiteId", 0L,
                    "products", List.of(),
                    "banners", List.of(),
                    "categories", List.of(),
                    "coupons", List.of()
            );
        }
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncShop 서비스 API 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
        }
        Map<String, Object> apiData = new LinkedHashMap<>(apiClient.fetchShopBootstrap(shopSiteId, siteSlug));
        apiData.putIfAbsent("shopSiteId", shopSiteId);
        apiData.putIfAbsent("products", List.of());
        apiData.putIfAbsent("banners", List.of());
        apiData.putIfAbsent("categories", List.of());
        apiData.putIfAbsent("coupons", List.of());
        return apiData;
    }

    private Map<String, Object> loadCmsData(Long cmsSiteId, String siteSlug) {
        if (cmsSiteId == null) {
            return Map.of(
                    "cmsSiteId", 0L,
                    "articles", List.of(),
                    "banners", List.of(),
                    "forms", List.of()
            );
        }
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncCMS 서비스 API 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
        }
        Map<String, Object> apiData = new LinkedHashMap<>(apiClient.fetchCmsBootstrap(cmsSiteId, siteSlug));
        apiData.putIfAbsent("cmsSiteId", cmsSiteId);
        apiData.putIfAbsent("articles", List.of());
        apiData.putIfAbsent("banners", List.of());
        apiData.putIfAbsent("forms", List.of());
        return apiData;
    }

    Long provisionSyncShopSite(String siteSlug, String brandName, String slogan) {
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncShop 서비스 API 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
        }
        Map<String, Object> apiRes = apiClient.provisionShopSite(
                siteSlug, brandName, slogan, "#4F46E5", "SIGNATURE"
        );
        if (apiRes != null && apiRes.get("shopSiteId") instanceof Number num) {
            return num.longValue();
        }
        throw new IllegalStateException("SyncShop 스토어 프로비저닝 응답에 shopSiteId가 누락되었습니다: siteSlug=" + siteSlug);
    }

    Long provisionSyncCmsSite(String siteSlug, String brandName, String slogan, String category) {
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncCMS 서비스 API 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
        }
        Map<String, Object> apiRes = apiClient.provisionCmsSite(siteSlug, brandName, slogan);
        if (apiRes != null && apiRes.get("cmsSiteId") instanceof Number num) {
            return num.longValue();
        }
        throw new IllegalStateException("SyncCMS 멀티사이트 프로비저닝 응답에 cmsSiteId가 누락되었습니다: siteSlug=" + siteSlug);
    }

    private List<Map<String, Object>> attachSkusToProducts(
            List<Map<String, Object>> products,
            List<Map<String, Object>> skus
    ) {
        if (products.isEmpty() || skus.isEmpty()) {
            return products;
        }
        Map<Long, List<Map<String, Object>>> skusByProd = new LinkedHashMap<>();
        for (Map<String, Object> sku : skus) {
            Object pidObj = sku.get("productId");
            if (pidObj instanceof Number n) {
                Map<String, Object> copy = new LinkedHashMap<>(sku);
                Object spRaw = copy.get("spData");
                if (spRaw instanceof String spStr && !spStr.isBlank()) {
                    copy.put("specs", parseJsonList(spStr));
                }
                skusByProd.computeIfAbsent(n.longValue(), k -> new ArrayList<>()).add(copy);
            }
        }
        List<Map<String, Object>> enriched = new ArrayList<>();
        for (Map<String, Object> prod : products) {
            Map<String, Object> copy = new LinkedHashMap<>(prod);
            Object idObj = copy.get("id");
            if (idObj instanceof Number n) {
                List<Map<String, Object>> matchedSkus = skusByProd.getOrDefault(n.longValue(), List.of());
                if (!matchedSkus.isEmpty()) {
                    copy.put("skus", matchedSkus);
                    List<String> optionLabels = new ArrayList<>();
                    for (Map<String, Object> s : matchedSkus) {
                        if (s.get("specs") instanceof List<?> specList) {
                            for (Object sp : specList) {
                                if (sp instanceof Map<?, ?> spMap && spMap.get("value") != null) {
                                    String label = String.valueOf(spMap.get("value")).trim();
                                    if (!label.isBlank() && !optionLabels.contains(label)) {
                                        optionLabels.add(label);
                                    }
                                }
                            }
                        }
                    }
                    if (!optionLabels.isEmpty()) {
                        copy.put("options", optionLabels);
                    }
                }
            }
            enriched.add(copy);
        }
        return enriched;
    }

    @SuppressWarnings("unchecked")
    void hydrateFeatureBlocksStrict(
            String brandName,
            String brandSlogan,
            String category,
            List<String> enabledFeatures,
            List<Map<String, Object>> assets,
            Map<String, Object> commerceData,
            Map<String, Object> featureBlocks
    ) {
        Set<String> enabledSet = enabledFeatures != null ? new LinkedHashSet<>(enabledFeatures) : Set.of();

        // 1. pricingMatrix: SHOP_PRICING_MATRIX 활성 시에만 정규화 유지 (비활성 사이트 오염 차단)
        Object rawPm = featureBlocks.get("pricingMatrix");
        if (rawPm instanceof List<?> pmList && !pmList.isEmpty()) {
            List<Map<String, Object>> normalizedRows = new ArrayList<>();
            for (Object item : pmList) {
                if (item instanceof Map<?, ?> m) {
                    normalizedRows.add(new LinkedHashMap<>((Map<String, Object>) m));
                }
            }
            featureBlocks.put("pricingMatrix", Map.of(
                    "title", brandName + " 상세 요금표",
                    "columns", defaultPricingColumns(),
                    "rows", normalizedRows
            ));
        } else if (rawPm instanceof String) {
            featureBlocks.remove("pricingMatrix");
        }
        if (!enabledSet.isEmpty() && !enabledSet.contains("SHOP_PRICING_MATRIX")
                && !(rawPm instanceof Map<?, ?> pmMap && pmMap.get("rows") instanceof List<?> pmRows && !pmRows.isEmpty())) {
            featureBlocks.remove("pricingMatrix");
        }

        // 2. spaceTour: CMS_SPACE_TOUR 활성 시 + 실제 업로드 자산이 있을 때만 구성 (ed-1.jpg 소파 폴백 영구 제거)
        if (!(featureBlocks.get("spaceTour") instanceof List<?> st && !st.isEmpty())) {
            if (enabledSet.contains("CMS_SPACE_TOUR") && assets != null && !assets.isEmpty()) {
                List<Map<String, Object>> spots = new ArrayList<>();
                int limit = Math.min(4, assets.size());
                for (int i = 0; i < limit; i++) {
                    Map<String, Object> a = assets.get(i);
                    String fileUrl = a.get("fileUrl") != null ? String.valueOf(a.get("fileUrl")).trim() : "";
                    if (!fileUrl.isBlank()) {
                        String caption = String.valueOf(a.getOrDefault("caption", brandName + " 공간 #" + (i + 1)));
                        spots.add(Map.of(
                                "zone", "ZONE 0" + (i + 1),
                                "title", caption,
                                "desc", brandSlogan,
                                "description", brandSlogan,
                                "imageUrl", fileUrl
                        ));
                    }
                }
                if (!spots.isEmpty()) {
                    featureBlocks.put("spaceTour", spots);
                }
            }
        }

        // 3. reviews: SHOP_PHOTO_REVIEWS 활성 시 SyncShop pms_comment 실구매 리뷰 자동 연동
        if (!(featureBlocks.get("reviews") instanceof List<?> rv && !rv.isEmpty())) {
            boolean allowReviews = enabledSet.contains("SHOP_PHOTO_REVIEWS");
            if (allowReviews && commerceData != null && commerceData.get("reviews") instanceof List<?> shopReviews && !shopReviews.isEmpty()) {
                featureBlocks.put("reviews", shopReviews);
            }
        }

        // 4. faqItems: CMS_FAQ_ACCORDION 활성 시 SyncShop cms_help 도메인 FAQ 자동 연동
        if (!(featureBlocks.get("faqItems") instanceof List<?> fq && !fq.isEmpty())) {
            boolean allowFaq = enabledSet.contains("CMS_FAQ_ACCORDION");
            if (allowFaq && commerceData != null && commerceData.get("faqs") instanceof List<?> shopFaqs && !shopFaqs.isEmpty()) {
                featureBlocks.put("faqItems", shopFaqs);
            }
        }

        // 5. specComparison: SHOP_SPEC_COMPARISON 활성 시 SyncShop pms_product_attribute 실데이터로 구성
        if (featureBlocks.get("specComparison") instanceof String) {
            featureBlocks.remove("specComparison");
        }
        if (!(featureBlocks.get("specComparison") instanceof Map<?, ?> sc && !sc.isEmpty())
                && enabledSet.contains("SHOP_SPEC_COMPARISON")
                && commerceData != null
                && commerceData.get("attributes") instanceof List<?> attrList && !attrList.isEmpty()) {
            List<Map<String, Object>> specRows = new ArrayList<>();
            for (Map<String, Object> attr : castMapList(attrList)) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("tier", String.valueOf(attr.getOrDefault("name", "")));
                row.put("spec1", String.valueOf(attr.getOrDefault("inputList", "")));
                row.put("note", Integer.valueOf(1).equals(attr.get("type")) ? "제품 사양 파라미터" : "선택 옵션");
                specRows.add(row);
            }
            featureBlocks.put("specComparison", Map.of(
                    "title", brandName + " 상세 사양 · 옵션 매트릭스",
                    "columns", List.of("항목", "제원 / 옵션", "구분"),
                    "rows", specRows
            ));
        }

        // 6. 문자열 플레이스홀더 블록 정리 (AI가 미사용 블록을 안내 문자열로 출력한 경우 제거)
        for (String blockKey : List.of("subscriptionTiers", "sessionTimetable", "brandStory")) {
            if (featureBlocks.get(blockKey) instanceof String) {
                featureBlocks.remove(blockKey);
            }
        }
    }

    String renderSiteRobotsTxt(String siteSlug, String baseOrigin) {
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        String resolvedSlug = String.valueOf(site.getOrDefault("siteSlug", siteSlug));
        boolean isPublished = root.accessMeta().isSitePubliclyPublished(site);
        if (!isPublished) {
            return "User-agent: *\nDisallow: /\n";
        }
        String origin = normalizeBaseOrigin(baseOrigin, site);
        StringBuilder sb = new StringBuilder();
        sb.append("User-agent: *\n");
        sb.append("Allow: /s/").append(resolvedSlug).append("\n");
        sb.append("Allow: /s/").append(resolvedSlug).append("/products/\n");
        sb.append("Allow: /s/").append(resolvedSlug).append("/search\n");
        sb.append("Allow: /s/").append(resolvedSlug).append("/legal/\n");
        sb.append("Disallow: /s/").append(resolvedSlug).append("/cart\n");
        sb.append("Disallow: /s/").append(resolvedSlug).append("/checkout\n");
        sb.append("Disallow: /s/").append(resolvedSlug).append("/mypage\n");
        sb.append("Sitemap: ").append(origin).append("/api/v1/kkumz/sites/").append(resolvedSlug).append("/sitemap.xml\n");
        return sb.toString();
    }

    String renderSiteSitemapXml(String siteSlug, String baseOrigin) {
        Map<String, Object> site = root.accessMeta().findSiteByIdOrSlug(siteSlug);
        String resolvedSlug = String.valueOf(site.getOrDefault("siteSlug", siteSlug));
        boolean isPublished = root.accessMeta().isSitePubliclyPublished(site);
        String origin = normalizeBaseOrigin(baseOrigin, site);
        String today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).toString();

        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        if (!isPublished) {
            xml.append("</urlset>\n");
            return xml.toString();
        }

        appendSitemapUrl(xml, origin + "/s/" + resolvedSlug, today, "daily", "1.0");
        appendSitemapUrl(xml, origin + "/s/" + resolvedSlug + "/search", today, "daily", "0.8");
        appendSitemapUrl(xml, origin + "/s/" + resolvedSlug + "/legal/terms", today, "monthly", "0.3");
        appendSitemapUrl(xml, origin + "/s/" + resolvedSlug + "/legal/privacy", today, "monthly", "0.3");
        appendSitemapUrl(xml, origin + "/s/" + resolvedSlug + "/legal/refund", today, "monthly", "0.3");

        Long shopSiteId = site.get("shopSiteId") instanceof Number n ? n.longValue() : null;
        if (shopSiteId != null && shopSiteId > 0) {
            try {
                Map<String, Object> bootstrap = root.syncServiceApiClient().fetchShopBootstrap(shopSiteId, resolvedSlug);
                if (bootstrap != null && bootstrap.get("products") instanceof List<?> products) {
                    for (Object pObj : products) {
                        if (pObj instanceof Map<?, ?> pm && pm.get("id") != null) {
                            String prodId = String.valueOf(pm.get("id")).trim();
                            if (!prodId.isEmpty()) {
                                appendSitemapUrl(xml, origin + "/s/" + resolvedSlug + "/products/" + prodId, today, "weekly", "0.9");
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("[Sitemap] SyncShop 상품 목록 조회 생략 (siteSlug={}): {}", resolvedSlug, e.getMessage());
            }
        }
        xml.append("</urlset>\n");
        return xml.toString();
    }

    private String normalizeBaseOrigin(String requestOrigin, Map<String, Object> site) {
        String customDomain = site.get("customDomain") != null ? String.valueOf(site.get("customDomain")).trim() : "";
        if (!customDomain.isEmpty() && !customDomain.contains(" ")) {
            if (customDomain.startsWith("http://") || customDomain.startsWith("https://")) {
                return customDomain.replaceAll("/+$", "");
            }
            return "https://" + customDomain.replaceAll("/+$", "");
        }
        if (requestOrigin != null && !requestOrigin.isBlank()) {
            return requestOrigin.trim().replaceAll("/+$", "");
        }
        return "https://kkumz.local";
    }

    private void appendSitemapUrl(StringBuilder xml, String loc, String lastmod, String changefreq, String priority) {
        xml.append("  <url>\n");
        xml.append("    <loc>").append(escapeXml(loc)).append("</loc>\n");
        xml.append("    <lastmod>").append(escapeXml(lastmod)).append("</lastmod>\n");
        xml.append("    <changefreq>").append(changefreq).append("</changefreq>\n");
        xml.append("    <priority>").append(priority).append("</priority>\n");
        xml.append("  </url>\n");
    }

    private String escapeXml(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
