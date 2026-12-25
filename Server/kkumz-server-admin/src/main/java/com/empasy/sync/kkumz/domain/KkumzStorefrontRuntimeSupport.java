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
        boolean isPublished = root.accessMeta().isSitePubliclyPublished(site);
        boolean canViewAsMember = canEdit || (currentUser != null && !currentUser.isBlank() && root.accessMeta().canViewSite(site, currentUser) && !isPublished);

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
        String resolvedRenderTrack = (KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE.equals(resolvedDeployMode) || hasHtmlBundle)
                ? KkumzBespokeSiteSupport.DEPLOY_MODE_BESPOKE
                : "DYNAMIC_SDUI";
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
        if (capabilities.commerceEnabled()) {
            commerceData = loadCommerceData(shopSiteId, resolvedSlug);
            runtime.put("commerce", commerceData);
            List<Map<String, Object>> skuList = commerceData.get("skus") instanceof List<?> sl
                    ? castMapList(sl)
                    : List.of();
            runtime.put("skus", skuList);
            if (commerceData.get("products") instanceof List<?> pList) {
                runtime.put("products", attachSkusToProducts(castMapList(pList), skuList));
            }
            if (commerceData.get("categories") instanceof List<?> cList) {
                runtime.put("categories", cList);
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
        }

        if (capabilities.contentEnabled()) {
            Map<String, Object> cmsData = loadCmsData(cmsSiteId, resolvedSlug);
            runtime.put("cms", cmsData);
            if (cmsData.get("articles") instanceof List<?> aList) {
                runtime.put("articles", aList);
            }
            if (cmsData.get("banners") instanceof List<?> bList) {
                runtime.put("banners", bList);
            }
        }

        if (layoutSchema.get("customProducts") instanceof List<?> cp && !cp.isEmpty()) {
            runtime.put("products", cp);
        }
        if (layoutSchema.get("customCategories") instanceof List<?> cc && !cc.isEmpty()) {
            runtime.put("categories", cc);
        }
        if (layoutSchema.get("customArticles") instanceof List<?> ca && !ca.isEmpty()) {
            runtime.put("articles", ca);
        } else if (runtime.get("articles") instanceof List<?> existingArts && existingArts.isEmpty()
                && commerceData.get("subjects") instanceof List<?> subjectList && !subjectList.isEmpty()) {
            runtime.put("articles", subjectList);
        }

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
        if (req == null || req.getProductId() == null) {
            throw new IllegalArgumentException("주문 상품 ID(productId)는 필수입니다.");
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

        int quantity = (req.getQuantity() != null && req.getQuantity() > 0) ? req.getQuantity() : 1;
        String receiverName = req.getReceiverName().trim();
        String receiverPhone = req.getReceiverPhone().trim();
        String receiverAddress = req.getReceiverAddress().trim();
        String resolvedSlug = String.valueOf(site.get("siteSlug"));

        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncShop 서비스 API 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
        }

        // 클라이언트 임의 discountAmount는 절대 전송·신뢰하지 않으며, 쿠폰 코드는 SyncShop 서버에서 검증합니다.
        Map<String, Object> orderPayload = new LinkedHashMap<>();
        orderPayload.put("productId", req.getProductId());
        orderPayload.put("quantity", quantity);
        orderPayload.put("receiverName", receiverName);
        orderPayload.put("receiverPhone", receiverPhone);
        orderPayload.put("receiverAddress", receiverAddress);
        orderPayload.put("note", req.getNote() != null ? req.getNote() : "");
        if (req.getCouponCode() != null && !req.getCouponCode().isBlank()) {
            orderPayload.put("couponCode", req.getCouponCode().trim());
        }
        String buyerUsername = root.accessMeta().resolveCurrentUsernameFromRequest();
        if (buyerUsername != null && !buyerUsername.isBlank()) {
            orderPayload.put("memberUsername", buyerUsername.trim());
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
                receiverName + " 고객님이 '" + productName + "' " + quantity + "건(" + payAmount + "원) 주문을 생성했습니다.",
                "/s/" + resolvedSlug
        );
        apiResult.put("shopSiteId", shopSiteId);
        apiResult.put("status", "PENDING_PAYMENT");
        apiResult.put("paymentRequired", true);
        apiResult.putIfAbsent("orderedAt", Timestamp.from(Instant.now()));
        return apiResult;
    }

    /**
     * Toss Payments PG 결제 승인 결과를 SyncShop 서버 원장(order.payAmount)과 대조 검증한 뒤에만
     * SyncShop 결제 확정 API를 호출해 주문 상태를 결제 완료(PAID_READY_FOR_SHIPMENT)로 전이합니다.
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
        TossPaymentsClient tossClient = root.tossPaymentsClient();
        if (tossClient == null) {
            throw new IllegalStateException("TossPaymentsClient가 구성되지 않아 결제를 승인할 수 없습니다.");
        }

        String resolvedSlug = String.valueOf(site.get("siteSlug"));
        Map<String, Object> order = apiClient.fetchShopOrder(shopSiteId, resolvedSlug, orderSn);
        if (order == null || order.isEmpty()) {
            throw new IllegalArgumentException("결제 승인 대상 주문을 찾을 수 없습니다: " + orderSn);
        }

        Object rawStatus = order.get("status");
        boolean isPendingPayment = (rawStatus instanceof Number n && n.intValue() == 0)
                || "PENDING_PAYMENT".equalsIgnoreCase(String.valueOf(rawStatus))
                || "0".equals(String.valueOf(rawStatus));
        if (!isPendingPayment) {
            throw new IllegalStateException("결제 대기 상태(PENDING_PAYMENT)인 주문만 승인할 수 있습니다: currentStatus=" + rawStatus);
        }

        String currentUser = root.accessMeta().resolveCurrentUsernameFromRequest();
        String orderMember = order.get("memberUsername") != null ? String.valueOf(order.get("memberUsername")).trim() : "";
        if (root.accessMeta().isHttpRequestActive() && currentUser != null && !currentUser.isBlank()
                && !orderMember.isBlank() && !currentUser.equalsIgnoreCase(orderMember)
                && !root.accessMeta().isAdminUser(currentUser)) {
            throw new SecurityException("[403] 본인의 주문만 결제 승인할 수 있습니다.");
        }

        Object rawPayAmount = order.get("payAmount");
        if (rawPayAmount == null) {
            throw new IllegalStateException("SyncShop 주문 원장에 결제 금액(payAmount)이 누락되었습니다: " + orderSn);
        }
        BigDecimal dbPayAmount = rawPayAmount instanceof BigDecimal bd
                ? bd.setScale(0, RoundingMode.HALF_UP)
                : new BigDecimal(String.valueOf(rawPayAmount)).setScale(0, RoundingMode.HALF_UP);
        long expectedAmount = dbPayAmount.longValueExact();

        TossPaymentConfirmResponse confirmed = tossClient.confirmPayment(req.getPaymentKey().trim(), orderSn, expectedAmount);

        Map<String, Object> confirmPayload = new LinkedHashMap<>();
        confirmPayload.put("orderSn", orderSn);
        confirmPayload.put("paymentKey", confirmed.getPaymentKey());
        confirmPayload.put("payAmount", dbPayAmount);
        confirmPayload.put("method", confirmed.getMethod());
        confirmPayload.put("approvedAt", confirmed.getApprovedAt());
        confirmPayload.put("receiptUrl", confirmed.getReceiptUrl());
        Map<String, Object> shopConfirmed = apiClient.confirmShopOrderPayment(shopSiteId, resolvedSlug, confirmPayload);

        String summaryProductName = String.valueOf(
                shopConfirmed.getOrDefault("productName", order.getOrDefault("productName", "브랜드 상품")));
        int totalQty = order.get("quantity") instanceof Number qn ? Math.max(1, qn.intValue()) : 1;

        root.accessMeta().createNotification(
                String.valueOf(site.get("ownerUsername")),
                "COMMERCE_ORDER",
                "[" + site.get("siteName") + "] 결제 완료 신규 주문 (" + orderSn + ")",
                order.get("receiverName") + " 고객님이 '" + summaryProductName + "' " + totalQty + "건(" + expectedAmount + "원) 결제를 완료했습니다.",
                "/s/" + resolvedSlug
        );

        Map<String, Object> res = new LinkedHashMap<>(shopConfirmed);
        res.putIfAbsent("orderId", order.get("orderId") != null ? order.get("orderId") : order.get("id"));
        res.put("orderSn", orderSn);
        res.put("shopSiteId", shopSiteId);
        res.put("paymentKey", confirmed.getPaymentKey());
        res.put("payAmount", dbPayAmount);
        res.put("method", confirmed.getMethod());
        res.put("approvedAt", confirmed.getApprovedAt());
        res.put("receiptUrl", confirmed.getReceiptUrl());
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
        Long cmsSiteId = site.get("cmsSiteId") != null ? ((Number) site.get("cmsSiteId")).longValue() : null;
        if (cmsSiteId == null) {
            throw new IllegalStateException("해당 사이트에 매핑된 SyncCMS 사이트 ID(cmsSiteId)가 없습니다: " + siteSlug);
        }
        SyncServiceApiClient apiClient = root.syncServiceApiClient();
        if (apiClient == null) {
            throw new IllegalStateException("SyncCMS 서비스 API 클라이언트(SyncServiceApiClient)가 구성되지 않았습니다.");
        }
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

        Map<String, Object> apiResult = new LinkedHashMap<>(apiClient.submitCmsForm(cmsSiteId, resolvedSlug, payload));
        root.accessMeta().createNotification(
                String.valueOf(site.get("ownerUsername")),
                "CMS_FORM_SUBMIT",
                "[" + site.get("siteName") + "] 신규 온라인 신청 접수",
                applicant + "님이 참가/예약 신청서를 제출했습니다.",
                "/s/" + resolvedSlug
        );
        apiResult.put("cmsSiteId", cmsSiteId);
        apiResult.put("applicantName", applicant);
        apiResult.put("submittedData", payload);
        apiResult.putIfAbsent("status", "RECEIVED");
        apiResult.putIfAbsent("submittedAt", Timestamp.from(Instant.now()));
        return apiResult;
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
}
