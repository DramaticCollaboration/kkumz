package com.empasy.sync.kkumz.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Kkumz(꿈즈) AI 브랜드·멀티사이트 빌더, 창업 팀빌딩 커뮤니티 및 전용 Admin 백오피스 DTO 모음
 */
public class KkumzDTO {

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateIdeaRequest {
        private String title;
        private String promptText;
        private String siteType;
        private String category;
        private List<String> tags;
        private String visibility;
        private List<String> enabledFeatures;
        private Map<String, Object> aiIntentAnalysis;
        private String authorUsername;
        private String authorDisplayName;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalyzeIntentRequest {
        private String title;
        private String promptText;
        private String category;
        private List<String> tags;
        private Boolean applyExpandedPrompt;
        private Boolean applyRecommendedFeatures;
        private Map<String, Object> clarificationAnswers;
        private String preferredRenderTrack;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateIdeaFeaturesRequest {
        private String title;
        private String promptText;
        private List<String> enabledFeatures;
        private String siteType;
        private String category;
        private List<String> tags;
        private Map<String, Object> aiIntentAnalysis;
        private Boolean syncScreens;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveIdeaVersionRequest {
        private String title;
        private String promptText;
        private String siteType;
        private String category;
        private String specMarkdown;
        private List<Map<String, Object>> screens;
        private List<String> enabledFeatures;
        private Map<String, Object> aiIntentAnalysis;
        private Integer rollbackToVersionNo;
        private String createdBy;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GenerateNamesRequest {
        private String keywordHint;
        private String toneStyle;
        private Boolean forceRegenerate;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GenerateLogosRequest {
        private String brandName;
        private String siteSlug;
        private String stylePreference;
        private Boolean forceRegenerate;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SelectBrandRequest {
        private String nameSuggestionId;
        private String logoSuggestionId;
        private String brandName;
        private String siteSlug;
        private String pronunciation;
        private String brandStory;
        private String logoSvg;
        private Map<String, Object> designTokens;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateSpecRequest {
        private String title;
        private String promptText;
        private String siteType;
        private String category;
        private List<String> tags;
        private String visibility;
        private String specMarkdown;
        private List<Map<String, Object>> screens;
        private List<String> enabledFeatures;
        private Map<String, Object> aiIntentAnalysis;
        private String updatedBy;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveScreenSpecRequest {
        private String id;
        private String screenKey;
        private String screenTitle;
        private String routePath;
        private String layoutType;
        private String description;
        private List<String> components;
        private Integer sortNo;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatRefineRequest {
        private String instruction;
        private String siteName;
        private String brandSlogan;
        private String logoSvg;
        private Map<String, Object> tokenOverrides;
        private Map<String, Object> layoutOverrides;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateWebIdeFilesRequest {
        private List<Map<String, Object>> files;
        private String commitMessage;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeploySiteRequest {
        private String deployMode;
        private String releaseNote;
        private String visibility;
        private String customDomain;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FixBuildRequest {
        private String errorContext;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CommerceOrderItemRequest {
        private Long productId;
        private Long skuId;
        private Integer quantity;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CommerceOrderRequest {
        private Long productId;
        private Long skuId;
        private Integer quantity;
        private List<CommerceOrderItemRequest> items;
        private String receiverName;
        private String receiverPhone;
        private String receiverPostCode;
        private String receiverAddress;
        private String note;
        private String couponCode;
        private BigDecimal discountAmount;
        private Boolean agreedTerms;
        private String idempotencyKey;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConfirmCommercePaymentRequest {
        private String paymentKey;
        private String orderSn;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GuestOrderLookupRequest {
        private String orderSn;
        private String receiverPhone;
        private String guestAccessToken;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PollVoteRequest {
        private String pollKey;
        private Integer optionIndex;
        private String optionLabel;
        private String voterFingerprint;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CmsFormSubmitRequest {
        private Long formId;
        private String applicantName;
        private String phone;
        private String optionValue;
        private String message;
        private Map<String, Object> extraFields;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateCommentRequest {
        private String username;
        private String displayName;
        private String authorRoleBadge;
        private String content;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRecruitRequest {
        private String positionRole;
        private String title;
        private String description;
        private List<String> requiredSkills;
        private Integer headcount;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TeamApplyRequest {
        private String recruitId;
        private String username;
        private String displayName;
        private String positionRole;
        private String applicationMessage;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TeamInviteRequest {
        private String username;
        private String displayName;
        private String memberRole;
        private String positionRole;
        private String message;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateMemberStatusRequest {
        private String status;
        private String memberRole;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateSiteStatusRequest {
        private String status;
        private String visibility;
        private String customDomain;
        private Boolean isFeatured;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateReportRequest {
        private String targetType;
        private String targetId;
        private String reporterUsername;
        private String reasonCategory;
        private String reasonDetail;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResolveReportRequest {
        private String status;
        private String actionCode;
        private String actionTaken;
        private Boolean suspendSite;
        private String moderatorUsername;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SiteConciergeRequest {
        private String question;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SavePromptTemplateRequest {
        private String id;
        private String templateCode;
        private String templateName;
        private String stageType;
        private String modelName;
        private BigDecimal temperature;
        private String systemPrompt;
        private String userPromptTemplate;
        private List<String> forbiddenWords;
        private String status;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateIdeaAssetRequest {
        private String assetType;
        private String caption;
        private Integer sortNo;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GenerateSiteImageRequest {
        private String targetType;
        private Integer targetIndex;
        private String itemName;
        private String prompt;
        private String caption;
        private String size;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegenerateSiteContentRequest {
        private Boolean regenerateCopy;
        private Boolean regenerateImages;
        private String styleNote;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StoredAssetPayload {
        private byte[] bytes;
        private String mimeType;
        private String originalName;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveApiAccessKeyRequest {
        private String id;
        private String keyName;
        private String direction;
        private String serviceCode;
        private String baseUrl;
        private String accessKey;
        private String secretKey;
        private List<String> scopes;
        private Integer rateLimitPerMin;
        private String status;
        private String description;
        private String createdBy;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProvisionGitRepoRequest {
        private String repoOwner;
        private String repoName;
        private String defaultBranch;
        private String visibility;
        private String githubPatToken;
        private Boolean includeFullViteScaffold;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GitPushSyncRequest {
        private String commitMessage;
        private List<Map<String, Object>> files;
        private String githubPatToken;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RotateGitKeysRequest {
        private Boolean rotateSshKey;
        private Boolean rotateSiteApiKey;
        private String githubPatToken;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerifyCustomDomainRequest {
        private String customDomain;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GitPullSyncRequest {
        private String branch;
        private String githubPatToken;
        private String username;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GitWebhookSyncRequest {
        private String ref;
        private String commitSha;
        private String commitMessage;
        private String pusher;
        private List<Map<String, Object>> files;
    }
}
