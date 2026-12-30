package com.empasy.sync.kkumz.domain;

import com.empasy.sync.core.common.config.SystemConfigHolder;
import com.empasy.sync.core.payment.TossPaymentsClient;
import com.empasy.sync.kkumz.domain.KkumzDTO.*;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Kkumz(꿈즈) 핵심 도메인 비즈니스 퍼사드 서비스
 * - AI 브랜드·멀티사이트 빌더 (AgentScope Java + DB 프롬프트 템플릿 기반)
 * - SyncShop / SyncCMS 멀티사이트 표준 REST API 연동 (Fail-Fast 투명 예외 전파)
 * - 창업 쇼케이스 피드, 팀원 모집/지원, 실시간 댓글, Git 연동 및 Admin 백오피스
 * 각 도메인 책임은 동일 패키지의 전담 협력 컴포넌트에 위임합니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KkumzService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<KkumzAiGatewayService> aiGatewayProvider;
    private final ObjectProvider<SyncServiceApiClient> syncServiceApiClientProvider;
    private volatile KkumzObjectStorageAdapter objectStorageAdapter;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setObjectStorageAdapter(KkumzObjectStorageAdapter objectStorageAdapter) {
        this.objectStorageAdapter = objectStorageAdapter;
    }
    private final ObjectProvider<TossPaymentsClient> tossPaymentsClientProvider;
    private final ObjectProvider<com.empasy.sync.kkumz.system.KkumzSystemService> systemServiceProvider;

    private volatile TossPaymentsClient tossPaymentsClientOverride;
    private volatile SyncServiceApiClient syncServiceApiClientOverride;
    private KkumzAiGatewayService aiGatewayService;

    public void setTossPaymentsClient(TossPaymentsClient tossPaymentsClient) {
        this.tossPaymentsClientOverride = tossPaymentsClient;
    }

    public void setSyncServiceApiClient(SyncServiceApiClient syncServiceApiClient) {
        this.syncServiceApiClientOverride = syncServiceApiClient;
    }

    TossPaymentsClient tossPaymentsClient() {
        TossPaymentsClient override = this.tossPaymentsClientOverride;
        if (override != null) {
            return override;
        }
        return this.tossPaymentsClientProvider != null ? this.tossPaymentsClientProvider.getIfAvailable() : null;
    }

    boolean hasExplicitTossClientOverride() {
        return this.tossPaymentsClientOverride != null;
    }

    com.empasy.sync.kkumz.system.KkumzSystemService systemService() {
        return this.systemServiceProvider != null ? this.systemServiceProvider.getIfAvailable() : null;
    }

    SyncServiceApiClient syncServiceApiClient() {
        SyncServiceApiClient override = this.syncServiceApiClientOverride;
        if (override != null) {
            return override;
        }
        return this.syncServiceApiClientProvider != null ? this.syncServiceApiClientProvider.getIfAvailable() : null;
    }

    KkumzObjectStorageAdapter objectStorage() {
        return this.objectStorageAdapter;
    }

    @Value("${kkumz.storage.upload-dir:uploads/kkumz}")
    private String storageUploadDir;

    @Value("${kkumz.storage.public-prefix:/api/v1/kkumz/assets/files}")
    private String storagePublicPrefix;

    @Value("${kkumz.integration.cms-base-url:}")
    private String defaultCmsBaseUrl;

    @Value("${kkumz.integration.shop-base-url:}")
    private String defaultShopBaseUrl;

    @Value("${kkumz.integration.crawl-base-url:}")
    private String defaultCrawlBaseUrl;

    @Value("${kkumz.integration.crawl-internal-token:}")
    private String defaultCrawlInternalToken;

    @Value("${kkumz.server.public-base-url:}")
    private String kkumzPublicBaseUrl;

    @Value("${sync.payments.toss.client-key:}")
    private String tossPublicClientKey;

    private final ReentrantLock collaboratorLock = new ReentrantLock();
    private volatile KkumzAccessAndMetadataSupport accessMetaSupport;
    private volatile KkumzIdeaAndSpecSupport ideaSpecSupport;
    private volatile KkumzAssetSupport assetSupport;
    private volatile KkumzBrandKitSupport brandKitSupport;
    private volatile KkumzSiteBuildAndDeploySupport buildDeploySupport;
    private volatile KkumzGitIntegrationSupport gitSupport;
    private volatile KkumzStorefrontRuntimeSupport runtimeSupport;
    private volatile KkumzCommunityAndAdminSupport communityAdminSupport;
    private volatile KkumzImageGenerationSupport imageGenSupport;
    private volatile KkumzIntakeAgentSupport intakeAgentSupport;
    private volatile KkumzBespokeSiteSupport bespokeSiteSupport;

    @PostConstruct
    public void initRuntimeResources() {
        if (this.aiGatewayService == null) {
            KkumzAiGatewayService provided = this.aiGatewayProvider != null ? this.aiGatewayProvider.getIfAvailable() : null;
            this.aiGatewayService = provided != null ? provided : new KkumzAiGatewayService(this.jdbcTemplate, this.objectMapper, null);
        }
        try {
            Files.createDirectories(assets().resolveUploadDir());
        } catch (IOException e) {
            log.warn("업로드 디렉터리 초기화 경고: {}", e.getMessage());
        }
    }

    JdbcTemplate jdbcTemplate() {
        return this.jdbcTemplate;
    }

    ObjectMapper objectMapper() {
        return this.objectMapper;
    }

    String storageUploadDir() {
        return this.storageUploadDir;
    }

    String storagePublicPrefix() {
        return this.storagePublicPrefix;
    }

    String resolveCmsBaseUrl() {
        return SystemConfigHolder.getValue("kkumz.integration.cms.base-url", defaultCmsBaseUrl != null ? defaultCmsBaseUrl : "");
    }

    String resolveShopBaseUrl() {
        return SystemConfigHolder.getValue("kkumz.integration.shop.base-url", defaultShopBaseUrl != null ? defaultShopBaseUrl : "");
    }

    String resolveKkumzPublicBaseUrl() {
        return SystemConfigHolder.getValue("kkumz.server.public-base-url", kkumzPublicBaseUrl != null ? kkumzPublicBaseUrl : "");
    }

    String resolveTossPublicClientKey() {
        return SystemConfigHolder.getValue("sync.payments.toss.client-key", tossPublicClientKey != null ? tossPublicClientKey : "");
    }

    String resolveCrawlBaseUrl() {
        return SystemConfigHolder.getValue("kkumz.integration.crawl.base-url", defaultCrawlBaseUrl != null ? defaultCrawlBaseUrl : "");
    }

    String resolveCrawlInternalToken() {
        return SystemConfigHolder.getValue("kkumz.integration.crawl.internal-token", defaultCrawlInternalToken != null ? defaultCrawlInternalToken : "");
    }

    KkumzAiGatewayService ensureAiGateway() {
        if (this.aiGatewayService == null) {
            KkumzAiGatewayService provided = this.aiGatewayProvider != null ? this.aiGatewayProvider.getIfAvailable() : null;
            this.aiGatewayService = provided != null ? provided : new KkumzAiGatewayService(this.jdbcTemplate, this.objectMapper, null);
        }
        return this.aiGatewayService;
    }

    KkumzAccessAndMetadataSupport accessMeta() {
        KkumzAccessAndMetadataSupport local = this.accessMetaSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.accessMetaSupport;
                if (local == null) {
                    local = new KkumzAccessAndMetadataSupport(this);
                    this.accessMetaSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzIdeaAndSpecSupport ideaSpec() {
        KkumzIdeaAndSpecSupport local = this.ideaSpecSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.ideaSpecSupport;
                if (local == null) {
                    local = new KkumzIdeaAndSpecSupport(this);
                    this.ideaSpecSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzAssetSupport assets() {
        KkumzAssetSupport local = this.assetSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.assetSupport;
                if (local == null) {
                    local = new KkumzAssetSupport(this);
                    this.assetSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzBrandKitSupport brandKit() {
        KkumzBrandKitSupport local = this.brandKitSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.brandKitSupport;
                if (local == null) {
                    local = new KkumzBrandKitSupport(this);
                    this.brandKitSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzSiteBuildAndDeploySupport buildDeploy() {
        KkumzSiteBuildAndDeploySupport local = this.buildDeploySupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.buildDeploySupport;
                if (local == null) {
                    local = new KkumzSiteBuildAndDeploySupport(this);
                    this.buildDeploySupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzGitIntegrationSupport git() {
        KkumzGitIntegrationSupport local = this.gitSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.gitSupport;
                if (local == null) {
                    local = new KkumzGitIntegrationSupport(this);
                    this.gitSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzStorefrontRuntimeSupport runtime() {
        KkumzStorefrontRuntimeSupport local = this.runtimeSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.runtimeSupport;
                if (local == null) {
                    local = new KkumzStorefrontRuntimeSupport(this);
                    this.runtimeSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzImageGenerationSupport imageGen() {
        KkumzImageGenerationSupport local = this.imageGenSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.imageGenSupport;
                if (local == null) {
                    local = new KkumzImageGenerationSupport(this);
                    this.imageGenSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzCommunityAndAdminSupport communityAdmin() {
        KkumzCommunityAndAdminSupport local = this.communityAdminSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.communityAdminSupport;
                if (local == null) {
                    local = new KkumzCommunityAndAdminSupport(this);
                    this.communityAdminSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzIntakeAgentSupport intakeAgent() {
        KkumzIntakeAgentSupport local = this.intakeAgentSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.intakeAgentSupport;
                if (local == null) {
                    local = new KkumzIntakeAgentSupport(this);
                    this.intakeAgentSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    KkumzBespokeSiteSupport bespokeSite() {
        KkumzBespokeSiteSupport local = this.bespokeSiteSupport;
        if (local == null) {
            collaboratorLock.lock();
            try {
                local = this.bespokeSiteSupport;
                if (local == null) {
                    local = new KkumzBespokeSiteSupport(this);
                    this.bespokeSiteSupport = local;
                }
            } finally {
                collaboratorLock.unlock();
            }
        }
        return local;
    }

    public Map<String, Object> getStudioMetadata() {
        return accessMeta().getStudioMetadata();
    }

    public List<Map<String, Object>> listIdeas(String authorUsername, String siteType, Boolean mineOnly) {
        return ideaSpec().listIdeas(authorUsername, siteType, mineOnly);
    }

    @Transactional
    public Map<String, Object> createIdea(CreateIdeaRequest req) {
        return ideaSpec().createIdea(req);
    }

    public Map<String, Object> getIdeaDetail(String ideaId) {
        return ideaSpec().getIdeaDetail(ideaId);
    }

    @Transactional
    public Map<String, Object> saveOrRollbackIdeaVersion(String ideaId, SaveIdeaVersionRequest req) {
        return ideaSpec().saveOrRollbackIdeaVersion(ideaId, req);
    }

    public Map<String, Object> analyzeIdeaIntent(String ideaId, AnalyzeIntentRequest req) {
        return ideaSpec().analyzeIdeaIntent(ideaId, req);
    }

    @Transactional
    public Map<String, Object> updateIdeaFeatures(String ideaId, UpdateIdeaFeaturesRequest req) {
        return ideaSpec().updateIdeaFeatures(ideaId, req);
    }

    public List<Map<String, Object>> listIdeaScreens(String ideaId) {
        return ideaSpec().listIdeaScreens(ideaId);
    }

    @Transactional
    public List<Map<String, Object>> saveIdeaScreen(String ideaId, SaveScreenSpecRequest req) {
        return ideaSpec().saveIdeaScreen(ideaId, req);
    }

    @Transactional
    public List<Map<String, Object>> deleteIdeaScreen(String ideaId, String screenId) {
        return ideaSpec().deleteIdeaScreen(ideaId, screenId);
    }

    public List<Map<String, Object>> listIdeaAssets(String ideaId) {
        return assets().listIdeaAssets(ideaId);
    }

    public Map<String, Object> uploadIdeaAssets(
            String ideaId,
            List<MultipartFile> files,
            MultipartFile singleFile,
            String assetType,
            String caption,
            Boolean applyToPrompt,
            String uploadedBy
    ) {
        return assets().uploadIdeaAssets(ideaId, files, singleFile, assetType, caption, applyToPrompt, uploadedBy);
    }

    @Transactional
    public Map<String, Object> updateIdeaAsset(String ideaId, String assetId, UpdateIdeaAssetRequest req) {
        return assets().updateIdeaAsset(ideaId, assetId, req);
    }

    @Transactional
    public Map<String, Object> deleteIdeaAsset(String ideaId, String assetId) {
        return assets().deleteIdeaAsset(ideaId, assetId);
    }

    @Transactional
    public Map<String, Object> applyAssetToPrompt(String ideaId, String assetId) {
        return assets().applyAssetToPrompt(ideaId, assetId);
    }

    @Transactional
    public Map<String, Object> uploadCustomBrandLogo(String ideaId, MultipartFile file, String styleName) {
        return assets().uploadCustomBrandLogo(ideaId, file, styleName);
    }

    public StoredAssetPayload loadStoredAssetFile(String storedName) {
        return assets().loadStoredAssetFile(storedName);
    }

    public Map<String, Object> generateNameSuggestions(String ideaId, GenerateNamesRequest req) {
        return brandKit().generateNameSuggestions(ideaId, req);
    }

    public Map<String, Object> generateLogoSuggestions(String ideaId, GenerateLogosRequest req) {
        return brandKit().generateLogoSuggestions(ideaId, req);
    }

    @Transactional
    public Map<String, Object> selectBrand(String ideaId, SelectBrandRequest req) {
        return brandKit().selectBrand(ideaId, req);
    }

    public Map<String, Object> generateSpec(String ideaId, boolean forceRegenerate) {
        return ideaSpec().generateSpec(ideaId, forceRegenerate);
    }

    @Transactional
    public Map<String, Object> updateSpec(String ideaId, UpdateSpecRequest req) {
        return ideaSpec().updateSpec(ideaId, req);
    }

    public Map<String, Object> scaffoldSite(String ideaId, boolean forceRegenerate) {
        return buildDeploy().scaffoldSite(ideaId, forceRegenerate);
    }

    public Map<String, Object> generateSiteImage(String siteIdOrSlug, GenerateSiteImageRequest req) {
        return imageGen().generateSingleSiteImage(siteIdOrSlug, req);
    }

    public Map<String, Object> regenerateSiteContent(String siteIdOrSlug, RegenerateSiteContentRequest req) {
        return buildDeploy().regenerateSiteContent(siteIdOrSlug, req);
    }

    public Map<String, Object> chatRefineSite(String siteIdOrSlug, ChatRefineRequest req) {
        return buildDeploy().chatRefineSite(siteIdOrSlug, req);
    }

    public Map<String, Object> getWebIdeFiles(String siteIdOrSlug) {
        return buildDeploy().getWebIdeFiles(siteIdOrSlug);
    }

    @Transactional
    public Map<String, Object> updateWebIdeFiles(String siteIdOrSlug, UpdateWebIdeFilesRequest req) {
        return buildDeploy().updateWebIdeFiles(siteIdOrSlug, req);
    }

    public Map<String, Object> aiFixBuildError(String siteIdOrSlug, FixBuildRequest req) {
        return buildDeploy().aiFixBuildError(siteIdOrSlug, req);
    }

    @Transactional
    public Map<String, Object> rollbackSiteRelease(String siteIdOrSlug, Integer versionNo) {
        return buildDeploy().rollbackSiteRelease(siteIdOrSlug, versionNo);
    }

    @Transactional
    public Map<String, Object> deploySite(String siteIdOrSlug, DeploySiteRequest req) {
        return buildDeploy().deploySite(siteIdOrSlug, req);
    }

    @Transactional
    public Map<String, Object> unpublishSite(String siteIdOrSlug) {
        return buildDeploy().unpublishSite(siteIdOrSlug);
    }

    public Map<String, Object> getSiteGitRepo(String siteIdOrSlug) {
        return git().getSiteGitRepo(siteIdOrSlug);
    }

    public Map<String, Object> provisionSiteGitRepo(String siteIdOrSlug, ProvisionGitRepoRequest req) {
        return git().provisionSiteGitRepo(siteIdOrSlug, req);
    }

    public Map<String, Object> pushSiteToGitRepo(String siteIdOrSlug, GitPushSyncRequest req) {
        return git().pushSiteToGitRepo(siteIdOrSlug, req);
    }

    public Map<String, Object> pullSiteFromGitRepo(String siteIdOrSlug, GitPullSyncRequest req) {
        return git().pullSiteFromGitRepo(siteIdOrSlug, req);
    }

    public Map<String, Object> handleGitWebhook(String siteIdOrSlug, String signatureHeader, GitWebhookSyncRequest req) {
        return git().handleGitWebhook(siteIdOrSlug, signatureHeader, req);
    }

    public Map<String, Object> rotateSiteGitKeys(String siteIdOrSlug, RotateGitKeysRequest req) {
        return git().rotateSiteGitKeys(siteIdOrSlug, req);
    }

    public Map<String, Object> verifyCustomDomain(String siteIdOrSlug, VerifyCustomDomainRequest req) {
        return buildDeploy().verifyCustomDomain(siteIdOrSlug, req);
    }

    public Map<String, Object> getSiteLaunchReadiness(String siteIdOrSlug) {
        return buildDeploy().getSiteLaunchReadiness(siteIdOrSlug);
    }

    public StoredAssetPayload downloadSiteSshPrivateKey(String siteIdOrSlug) {
        return git().downloadSiteSshPrivateKey(siteIdOrSlug);
    }

    public StoredAssetPayload downloadSiteGitArchive(String siteIdOrSlug) {
        return git().downloadSiteGitArchive(siteIdOrSlug);
    }

    public Map<String, Object> getSiteRuntime(String siteSlug) {
        return runtime().getSiteRuntime(siteSlug);
    }

    public String renderSiteRobotsTxt(String siteSlug, String baseOrigin) {
        return runtime().renderSiteRobotsTxt(siteSlug, baseOrigin);
    }

    public String renderSiteSitemapXml(String siteSlug, String baseOrigin) {
        return runtime().renderSiteSitemapXml(siteSlug, baseOrigin);
    }

    public Map<String, Object> createCommerceOrder(String siteSlug, CommerceOrderRequest req) {
        return runtime().createCommerceOrder(siteSlug, req);
    }

    public Map<String, Object> confirmCommerceOrderPayment(String siteSlug, ConfirmCommercePaymentRequest req) {
        return runtime().confirmCommerceOrderPayment(siteSlug, req);
    }

    public Map<String, Object> submitCmsForm(String siteSlug, CmsFormSubmitRequest req) {
        return runtime().submitCmsForm(siteSlug, req);
    }

    public Map<String, Object> voteSitePoll(String siteSlug, PollVoteRequest req) {
        return runtime().voteSitePoll(siteSlug, req);
    }

    public List<Map<String, Object>> listSiteFormSubmissions(String siteSlug) {
        return runtime().listSiteFormSubmissions(siteSlug);
    }

    public Map<String, Object> createShopAdminSsoRedirect(String siteSlug) {
        return runtime().createShopAdminSsoRedirect(siteSlug);
    }

    public Map<String, Object> searchSiteCommerceProducts(String siteSlug, Map<String, String> queryParams) {
        return runtime().searchSiteCommerceProducts(siteSlug, queryParams);
    }

    public Map<String, Object> lookupGuestCommerceOrder(String siteSlug, GuestOrderLookupRequest req) {
        return runtime().lookupGuestCommerceOrder(siteSlug, req);
    }

    public Map<String, Object> askSiteConcierge(String siteSlug, SiteConciergeRequest req) {
        return runtime().askSiteConcierge(siteSlug, req);
    }

    public List<Map<String, Object>> getCommunityFeed(String siteType, String recruitRole, String sortBy, String keyword) {
        return communityAdmin().getCommunityFeed(siteType, recruitRole, sortBy, keyword);
    }

    public Map<String, Object> getWorkspaceSummary() {
        return communityAdmin().getWorkspaceSummary();
    }

    @Transactional
    public Map<String, Object> toggleSiteLike(String siteIdOrSlug, String username) {
        return communityAdmin().toggleSiteLike(siteIdOrSlug, username);
    }

    public List<Map<String, Object>> listSiteComments(String siteIdOrSlug) {
        return communityAdmin().listSiteComments(siteIdOrSlug);
    }

    @Transactional
    public List<Map<String, Object>> addSiteComment(String siteIdOrSlug, CreateCommentRequest req) {
        return communityAdmin().addSiteComment(siteIdOrSlug, req);
    }

    @Transactional
    public List<Map<String, Object>> deleteSiteComment(String siteIdOrSlug, String commentId) {
        return communityAdmin().deleteSiteComment(siteIdOrSlug, commentId);
    }

    public List<Map<String, Object>> listSiteRecruits(String siteIdOrSlug) {
        return communityAdmin().listSiteRecruits(siteIdOrSlug);
    }

    @Transactional
    public List<Map<String, Object>> createSiteRecruit(String siteIdOrSlug, CreateRecruitRequest req) {
        return communityAdmin().createSiteRecruit(siteIdOrSlug, req);
    }

    public List<Map<String, Object>> listSiteTeamMembers(String siteIdOrSlug) {
        return communityAdmin().listSiteTeamMembers(siteIdOrSlug);
    }

    @Transactional
    public List<Map<String, Object>> applyToTeam(String siteIdOrSlug, TeamApplyRequest req) {
        return communityAdmin().applyToTeam(siteIdOrSlug, req);
    }

    @Transactional
    public List<Map<String, Object>> inviteTeamMember(String siteIdOrSlug, TeamInviteRequest req) {
        return communityAdmin().inviteTeamMember(siteIdOrSlug, req);
    }

    @Transactional
    public List<Map<String, Object>> updateTeamMemberStatus(String siteIdOrSlug, String memberId, UpdateMemberStatusRequest req) {
        return communityAdmin().updateTeamMemberStatus(siteIdOrSlug, memberId, req);
    }

    public List<Map<String, Object>> getTeamRoleRecommendations(String siteIdOrSlug) {
        return communityAdmin().getTeamRoleRecommendations(siteIdOrSlug);
    }

    public Map<String, Object> getSyncInsightFunnelAnalytics() {
        return communityAdmin().getSyncInsightFunnelAnalytics();
    }

    public List<Map<String, Object>> listNotifications(String username) {
        return communityAdmin().listNotifications(username);
    }

    @Transactional
    public void markAllNotificationsRead(String username) {
        communityAdmin().markAllNotificationsRead(username);
    }

    public Map<String, Object> getAdminDashboardSummary() {
        return communityAdmin().getAdminDashboardSummary();
    }

    public List<Map<String, Object>> listAdminIdeas(String siteType, String status, String keyword) {
        return communityAdmin().listAdminIdeas(siteType, status, keyword);
    }

    @Transactional
    public void deleteAdminIdea(String ideaId) {
        communityAdmin().deleteAdminIdea(ideaId);
    }

    public List<Map<String, Object>> listAdminPromptTemplates(String stageType) {
        return communityAdmin().listAdminPromptTemplates(stageType);
    }

    @Transactional
    public Map<String, Object> saveAdminPromptTemplate(SavePromptTemplateRequest req) {
        return communityAdmin().saveAdminPromptTemplate(req);
    }

    @Transactional
    public void deleteAdminPromptTemplate(String promptId) {
        communityAdmin().deleteAdminPromptTemplate(promptId);
    }

    public List<Map<String, Object>> listAdminSites(String siteType, String status, String keyword) {
        return communityAdmin().listAdminSites(siteType, status, keyword);
    }

    @Transactional
    public Map<String, Object> updateAdminSiteStatus(String siteId, UpdateSiteStatusRequest req) {
        return communityAdmin().updateAdminSiteStatus(siteId, req);
    }

    public List<Map<String, Object>> listAdminBuilds(String status, String deployMode) {
        return communityAdmin().listAdminBuilds(status, deployMode);
    }

    public List<Map<String, Object>> listAdminCommunityProjects(String siteType, String keyword) {
        return communityAdmin().listAdminCommunityProjects(siteType, keyword);
    }

    public List<Map<String, Object>> listModerationReports(String status) {
        return communityAdmin().listModerationReports(status);
    }

    public Map<String, Object> createModerationReport(String siteIdOrSlug, CreateReportRequest req) {
        return communityAdmin().createModerationReport(siteIdOrSlug, req);
    }

    @Transactional
    public List<Map<String, Object>> resolveModerationReport(String reportId, ResolveReportRequest req) {
        return communityAdmin().resolveModerationReport(reportId, req);
    }

    public List<Map<String, Object>> listAdminApiKeys(String direction, String serviceCode, String status, String keyword) {
        return communityAdmin().listAdminApiKeys(direction, serviceCode, status, keyword);
    }

    @Transactional
    public Map<String, Object> saveAdminApiKey(SaveApiAccessKeyRequest req) {
        return communityAdmin().saveAdminApiKey(req);
    }

    @Transactional
    public Map<String, Object> rotateAdminApiKey(String keyId) {
        return communityAdmin().rotateAdminApiKey(keyId);
    }

    @Transactional
    public Map<String, Object> updateAdminApiKeyStatus(String keyId, String status) {
        return communityAdmin().updateAdminApiKeyStatus(keyId, status);
    }

    public Map<String, Object> verifyAdminApiKey(String keyId) {
        return communityAdmin().verifyAdminApiKey(keyId);
    }

    @Transactional
    public void deleteAdminApiKey(String keyId) {
        communityAdmin().deleteAdminApiKey(keyId);
    }
}
