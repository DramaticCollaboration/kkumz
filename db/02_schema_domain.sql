-- ============================================================================
-- Kkumz (꿈즈) 도메인 전용 비즈니스 스키마 (02_schema_domain.sql)
-- ============================================================================

DROP TABLE IF EXISTS kkumz_site_conversion_event CASCADE;
DROP TABLE IF EXISTS kkumz_poll_vote CASCADE;
DROP TABLE IF EXISTS kkumz_form_submission CASCADE;
DROP TABLE IF EXISTS kkumz_feature_catalog CASCADE;
DROP TABLE IF EXISTS kkumz_site_git_repo CASCADE;
DROP TABLE IF EXISTS kkumz_api_access_key CASCADE;
DROP TABLE IF EXISTS kkumz_notification CASCADE;
DROP TABLE IF EXISTS kkumz_ai_prompt_template CASCADE;
DROP TABLE IF EXISTS kkumz_moderation_report CASCADE;
DROP TABLE IF EXISTS kkumz_feed_like CASCADE;
DROP TABLE IF EXISTS kkumz_feed_comment CASCADE;
DROP TABLE IF EXISTS kkumz_team_member CASCADE;
DROP TABLE IF EXISTS kkumz_team_recruit CASCADE;
DROP TABLE IF EXISTS kkumz_build_job CASCADE;
DROP TABLE IF EXISTS kkumz_site_release CASCADE;
DROP TABLE IF EXISTS kkumz_site CASCADE;
DROP TABLE IF EXISTS kkumz_screen_spec CASCADE;
DROP TABLE IF EXISTS kkumz_logo_suggestion CASCADE;
DROP TABLE IF EXISTS kkumz_name_suggestion CASCADE;
DROP TABLE IF EXISTS kkumz_idea_asset CASCADE;
DROP TABLE IF EXISTS kkumz_idea_version CASCADE;
DROP TABLE IF EXISTS kkumz_idea CASCADE;

-- 1. 아이디어 마스터 (kkumz_idea)
CREATE TABLE kkumz_idea (
    id VARCHAR(64) PRIMARY KEY,
    author_username VARCHAR(64) NOT NULL,
    author_display_name VARCHAR(100) NOT NULL,
    title VARCHAR(200) NOT NULL,
    prompt_text TEXT NOT NULL,
    site_type VARCHAR(32) NOT NULL DEFAULT 'COMMERCE',
    category VARCHAR(64) NOT NULL DEFAULT 'AUTO',
    tags_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    visibility VARCHAR(32) NOT NULL DEFAULT 'PRIVATE',
    current_step INTEGER NOT NULL DEFAULT 1,
    selected_brand_name VARCHAR(128),
    selected_site_slug VARCHAR(64),
    selected_logo_svg TEXT,
    design_tokens_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    spec_markdown TEXT,
    screens_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    enabled_features_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    ai_intent_analysis_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. 아이디어 및 기능명세서 버전 히스토리 (kkumz_idea_version)
CREATE TABLE kkumz_idea_version (
    id VARCHAR(64) PRIMARY KEY,
    idea_id VARCHAR(64) NOT NULL REFERENCES kkumz_idea(id) ON DELETE CASCADE,
    version_no INTEGER NOT NULL DEFAULT 1,
    title VARCHAR(200) NOT NULL,
    prompt_text TEXT NOT NULL,
    spec_markdown TEXT NOT NULL,
    screens_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_by VARCHAR(64) NOT NULL DEFAULT 'admin',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_kkumz_idea_ver UNIQUE (idea_id, version_no)
);

-- 3. AI 브랜드 네이밍 추천 후보 (kkumz_name_suggestion)
CREATE TABLE kkumz_name_suggestion (
    id VARCHAR(64) PRIMARY KEY,
    idea_id VARCHAR(64) NOT NULL REFERENCES kkumz_idea(id) ON DELETE CASCADE,
    brand_name VARCHAR(128) NOT NULL,
    site_slug VARCHAR(64) NOT NULL,
    pronunciation VARCHAR(128) NOT NULL,
    brand_story TEXT NOT NULL,
    score INTEGER NOT NULL DEFAULT 95,
    slug_available BOOLEAN NOT NULL DEFAULT TRUE,
    is_selected BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 4. AI 벡터 SVG 로고 및 컬러 팔레트 후보 (kkumz_logo_suggestion)
CREATE TABLE kkumz_logo_suggestion (
    id VARCHAR(64) PRIMARY KEY,
    idea_id VARCHAR(64) NOT NULL REFERENCES kkumz_idea(id) ON DELETE CASCADE,
    style_name VARCHAR(100) NOT NULL,
    svg_code TEXT NOT NULL,
    color_palette_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    typography_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    tags_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    is_selected BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 5. 화면 설계 목록 (kkumz_screen_spec)
CREATE TABLE kkumz_screen_spec (
    id VARCHAR(64) PRIMARY KEY,
    idea_id VARCHAR(64) NOT NULL REFERENCES kkumz_idea(id) ON DELETE CASCADE,
    screen_key VARCHAR(64) NOT NULL,
    screen_title VARCHAR(150) NOT NULL,
    route_path VARCHAR(128) NOT NULL,
    layout_type VARCHAR(64) NOT NULL DEFAULT 'STANDARD_GRID',
    description VARCHAR(500),
    components_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    sort_no INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 6. 생성 및 배포된 멀티사이트 마스터 (kkumz_site)
CREATE TABLE kkumz_site (
    id VARCHAR(64) PRIMARY KEY,
    idea_id VARCHAR(64) NOT NULL REFERENCES kkumz_idea(id) ON DELETE CASCADE,
    site_slug VARCHAR(64) NOT NULL,
    site_name VARCHAR(128) NOT NULL,
    site_type VARCHAR(32) NOT NULL DEFAULT 'COMMERCE',
    category VARCHAR(64) NOT NULL DEFAULT 'FOOD_BEVERAGE',
    brand_slogan VARCHAR(255) NOT NULL,
    logo_svg TEXT NOT NULL,
    shop_site_id BIGINT,
    cms_site_id BIGINT,
    deploy_mode VARCHAR(32) NOT NULL DEFAULT 'DYNAMIC_SDUI',
    active_version INTEGER NOT NULL DEFAULT 1,
    published_version INTEGER DEFAULT NULL,
    published_at TIMESTAMP WITH TIME ZONE DEFAULT NULL,
    deployed_url VARCHAR(255) NOT NULL,
    custom_domain VARCHAR(255),
    custom_domain_status VARCHAR(32) NOT NULL DEFAULT 'UNCONFIGURED',
    dns_cname_target VARCHAR(255) NOT NULL DEFAULT 'sites.kkumz.empasy.io',
    dns_txt_token VARCHAR(128),
    dns_verified_at TIMESTAMP WITH TIME ZONE,
    ssl_status VARCHAR(32) NOT NULL DEFAULT 'NONE',
    ssl_expires_at TIMESTAMP WITH TIME ZONE,
    is_featured BOOLEAN NOT NULL DEFAULT FALSE,
    visibility VARCHAR(32) NOT NULL DEFAULT 'PRIVATE',
    like_count INTEGER NOT NULL DEFAULT 0,
    comment_count INTEGER NOT NULL DEFAULT 0,
    view_count INTEGER NOT NULL DEFAULT 0,
    owner_username VARCHAR(64) NOT NULL,
    owner_display_name VARCHAR(100) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_kkumz_site_slug UNIQUE (site_slug)
);

-- 7. 멀티사이트 릴리즈 스냅샷 및 WebIDE 소스 (kkumz_site_release)
CREATE TABLE kkumz_site_release (
    id VARCHAR(64) PRIMARY KEY,
    site_id VARCHAR(64) NOT NULL REFERENCES kkumz_site(id) ON DELETE CASCADE,
    version_no INTEGER NOT NULL DEFAULT 1,
    release_note VARCHAR(500) NOT NULL,
    deploy_mode VARCHAR(32) NOT NULL DEFAULT 'DYNAMIC_SDUI',
    design_tokens_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    layout_schema_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    webide_files_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    minio_bundle_path VARCHAR(500),
    build_status VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    build_log TEXT,
    created_by VARCHAR(64) NOT NULL DEFAULT 'admin',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_kkumz_site_rel_ver UNIQUE (site_id, version_no)
);

-- 8. 샌드박스 빌드 잡 & AI 에러 패치 이력 (kkumz_build_job)
CREATE TABLE kkumz_build_job (
    id VARCHAR(64) PRIMARY KEY,
    site_id VARCHAR(64) NOT NULL REFERENCES kkumz_site(id) ON DELETE CASCADE,
    release_id VARCHAR(64) REFERENCES kkumz_site_release(id) ON DELETE SET NULL,
    job_type VARCHAR(32) NOT NULL DEFAULT 'INITIAL_PROVISION',
    deploy_mode VARCHAR(32) NOT NULL DEFAULT 'DYNAMIC_SDUI',
    status VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    duration_ms BIGINT NOT NULL DEFAULT 1200,
    error_summary VARCHAR(500),
    ai_patch_applied BOOLEAN NOT NULL DEFAULT FALSE,
    build_log TEXT NOT NULL,
    triggered_by VARCHAR(64) NOT NULL DEFAULT 'admin',
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 9. 팀원 모집 공고 (kkumz_team_recruit)
CREATE TABLE kkumz_team_recruit (
    id VARCHAR(64) PRIMARY KEY,
    site_id VARCHAR(64) NOT NULL REFERENCES kkumz_site(id) ON DELETE CASCADE,
    position_role VARCHAR(32) NOT NULL DEFAULT 'FRONTEND',
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    required_skills_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    headcount INTEGER NOT NULL DEFAULT 1,
    recruited_count INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 10. 프로젝트 합류 팀원 및 지원/초대 내역 (kkumz_team_member)
CREATE TABLE kkumz_team_member (
    id VARCHAR(64) PRIMARY KEY,
    site_id VARCHAR(64) NOT NULL REFERENCES kkumz_site(id) ON DELETE CASCADE,
    recruit_id VARCHAR(64) REFERENCES kkumz_team_recruit(id) ON DELETE SET NULL,
    username VARCHAR(64) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    member_role VARCHAR(32) NOT NULL DEFAULT 'EDITOR',
    position_role VARCHAR(32) NOT NULL DEFAULT 'FRONTEND',
    join_type VARCHAR(32) NOT NULL DEFAULT 'APPLIED',
    application_message TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    joined_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 11. 커뮤니티 피드 댓글 (kkumz_feed_comment)
CREATE TABLE kkumz_feed_comment (
    id VARCHAR(64) PRIMARY KEY,
    site_id VARCHAR(64) NOT NULL REFERENCES kkumz_site(id) ON DELETE CASCADE,
    username VARCHAR(64) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    author_role_badge VARCHAR(64) DEFAULT '메이커',
    content TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 12. 커뮤니티 피드 좋아요 (kkumz_feed_like)
CREATE TABLE kkumz_feed_like (
    id VARCHAR(64) PRIMARY KEY,
    site_id VARCHAR(64) NOT NULL REFERENCES kkumz_site(id) ON DELETE CASCADE,
    username VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_kkumz_feed_like UNIQUE (site_id, username)
);

-- 13. 콘텐츠 신고 및 모더레이션 심사 원장 (kkumz_moderation_report)
CREATE TABLE kkumz_moderation_report (
    id VARCHAR(64) PRIMARY KEY,
    target_type VARCHAR(32) NOT NULL DEFAULT 'SITE',
    target_id VARCHAR(64) NOT NULL,
    site_id VARCHAR(64) NOT NULL REFERENCES kkumz_site(id) ON DELETE CASCADE,
    reporter_username VARCHAR(64) NOT NULL,
    reason_category VARCHAR(64) NOT NULL,
    reason_detail TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    action_taken VARCHAR(255),
    moderator_username VARCHAR(64),
    ai_triage_json JSONB,
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 14. AI 생성 프롬프트 템플릿 및 도메인 필터 규칙 (kkumz_ai_prompt_template)
CREATE TABLE kkumz_ai_prompt_template (
    id VARCHAR(64) PRIMARY KEY,
    template_code VARCHAR(64) NOT NULL UNIQUE,
    template_name VARCHAR(128) NOT NULL,
    stage_type VARCHAR(32) NOT NULL,
    model_name VARCHAR(64) DEFAULT 'morph-glm53flash',
    temperature NUMERIC(3,2) NOT NULL DEFAULT 0.70,
    system_prompt TEXT NOT NULL,
    user_prompt_template TEXT NOT NULL DEFAULT '',
    forbidden_words_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_by VARCHAR(64) NOT NULL DEFAULT 'admin',
    updated_by VARCHAR(64) NOT NULL DEFAULT 'admin',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 15. 사용자 인앱 알림 센터 (kkumz_notification)
CREATE TABLE kkumz_notification (
    id VARCHAR(64) PRIMARY KEY,
    recipient_username VARCHAR(64) NOT NULL,
    notif_type VARCHAR(32) NOT NULL DEFAULT 'SYSTEM',
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    link_url VARCHAR(255),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 16. 아이디어·사이트 업로드 미디어 및 참고 문서 자산 (kkumz_idea_asset)
CREATE TABLE kkumz_idea_asset (
    id VARCHAR(64) PRIMARY KEY,
    idea_id VARCHAR(64) NOT NULL REFERENCES kkumz_idea(id) ON DELETE CASCADE,
    asset_type VARCHAR(32) NOT NULL DEFAULT 'GALLERY',
    original_name VARCHAR(255) NOT NULL,
    stored_name VARCHAR(255) NOT NULL,
    file_url VARCHAR(500) NOT NULL,
    mime_type VARCHAR(128) NOT NULL DEFAULT 'application/octet-stream',
    file_size BIGINT NOT NULL DEFAULT 0,
    caption VARCHAR(300),
    extracted_text TEXT,
    sort_no INTEGER NOT NULL DEFAULT 1,
    uploaded_by VARCHAR(64) NOT NULL DEFAULT 'admin',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_kkumz_site_type_status ON kkumz_site (site_type, status, like_count DESC);
CREATE INDEX idx_kkumz_site_public_feed ON kkumz_site (status, visibility, published_version, is_featured DESC, like_count DESC);
CREATE INDEX idx_kkumz_recruit_site_status ON kkumz_team_recruit (site_id, status);
CREATE INDEX idx_kkumz_comment_site_time ON kkumz_feed_comment (site_id, created_at DESC);
CREATE INDEX idx_kkumz_report_status ON kkumz_moderation_report (status, created_at DESC);
CREATE INDEX idx_kkumz_build_site_time ON kkumz_build_job (site_id, started_at DESC);
CREATE INDEX idx_kkumz_noti_user_read ON kkumz_notification (recipient_username, is_read, created_at DESC);
CREATE INDEX idx_kkumz_asset_idea_sort ON kkumz_idea_asset (idea_id, asset_type, sort_no ASC, created_at ASC);

-- 17. 서비스 간 API 연동 액세스키 및 클라이언트 인증키 관리 (kkumz_api_access_key)
CREATE TABLE kkumz_api_access_key (
    id VARCHAR(64) PRIMARY KEY,
    direction VARCHAR(32) NOT NULL DEFAULT 'OUTBOUND',
    service_code VARCHAR(64) NOT NULL,
    key_name VARCHAR(128) NOT NULL,
    base_url VARCHAR(255),
    access_key VARCHAR(128) NOT NULL UNIQUE,
    secret_key VARCHAR(255) NOT NULL,
    scopes_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    rate_limit_rpm INTEGER NOT NULL DEFAULT 600,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMP WITH TIME ZONE,
    last_used_at TIMESTAMP WITH TIME ZONE,
    call_count BIGINT NOT NULL DEFAULT 0,
    description VARCHAR(500),
    created_by VARCHAR(64) NOT NULL DEFAULT 'admin',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_kkumz_api_key_dir_svc ON kkumz_api_access_key (direction, service_code, status);

-- 18. 멀티사이트 Git 리포지토리 프로비저닝 및 개발자 배포 키 원장 (kkumz_site_git_repo)
CREATE TABLE kkumz_site_git_repo (
    id VARCHAR(64) PRIMARY KEY,
    site_id VARCHAR(64) NOT NULL UNIQUE REFERENCES kkumz_site(id) ON DELETE CASCADE,
    provider VARCHAR(32) NOT NULL DEFAULT 'GITHUB',
    repo_owner VARCHAR(128) NOT NULL DEFAULT 'kkumz-sites',
    repo_name VARCHAR(128) NOT NULL,
    default_branch VARCHAR(64) NOT NULL DEFAULT 'main',
    visibility VARCHAR(32) NOT NULL DEFAULT 'PRIVATE',
    repo_html_url VARCHAR(500) NOT NULL,
    clone_ssh_url VARCHAR(500) NOT NULL,
    clone_https_url VARCHAR(500) NOT NULL,
    ssh_key_title VARCHAR(200) NOT NULL,
    ssh_key_fingerprint VARCHAR(128) NOT NULL,
    ssh_public_key TEXT NOT NULL,
    ssh_private_key_pem TEXT NOT NULL,
    site_api_key_id VARCHAR(64) REFERENCES kkumz_api_access_key(id) ON DELETE SET NULL,
    site_access_key VARCHAR(128) NOT NULL,
    site_secret_key VARCHAR(255) NOT NULL,
    last_commit_sha VARCHAR(64) NOT NULL,
    last_commit_message VARCHAR(500) NOT NULL,
    sync_mode VARCHAR(32) NOT NULL DEFAULT 'MANAGED_GIT',
    github_remote_synced BOOLEAN NOT NULL DEFAULT FALSE,
    commit_history_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    key_rotated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_synced_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL DEFAULT 'admin',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_kkumz_git_repo_site ON kkumz_site_git_repo (site_id);

-- 19. SyncShop × SyncCMS × AI 52종 전체 기능 카탈로그 마스터 (kkumz_feature_catalog)
CREATE TABLE kkumz_feature_catalog (
    id                          VARCHAR(64) PRIMARY KEY,
    feature_code                VARCHAR(64) NOT NULL UNIQUE,
    engine_code                 VARCHAR(32) NOT NULL DEFAULT 'SYNC_CMS',
    category_code               VARCHAR(64) NOT NULL,
    category_name               VARCHAR(100) NOT NULL,
    title                       VARCHAR(150) NOT NULL,
    subtitle                    VARCHAR(300) NOT NULL,
    description                 TEXT NOT NULL,
    badge_label                 VARCHAR(64) NOT NULL,
    icon_name                   VARCHAR(64) NOT NULL DEFAULT 'Sparkles',
    search_keywords_json        JSONB NOT NULL DEFAULT '[]'::jsonb,
    recommended_categories_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    sdui_archetype              VARCHAR(64) NOT NULL,
    default_config_json         JSONB NOT NULL DEFAULT '{}'::jsonb,
    sort_no                     INTEGER NOT NULL DEFAULT 1,
    status                      VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at                  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_kkumz_fcat_category ON kkumz_feature_catalog (category_code, sort_no ASC);
CREATE INDEX idx_kkumz_fcat_engine ON kkumz_feature_catalog (engine_code, sort_no ASC);

-- =============================================================================
-- AgentScope Builder 크리에이터 AI 브랜드·멀티사이트 템플릿 워크스페이스 (kz_workspace_asset)
-- =============================================================================
DROP TABLE IF EXISTS kz_workspace_share_acl CASCADE;
DROP TABLE IF EXISTS kz_workspace_asset CASCADE;

CREATE TABLE kz_workspace_asset (
    id VARCHAR(64) PRIMARY KEY,
    workspace_key VARCHAR(128) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    brand_name VARCHAR(150) NOT NULL,
    site_type VARCHAR(64) NOT NULL DEFAULT 'BRAND_SITE',
    owner_user VARCHAR(100) NOT NULL,
    persona_markdown TEXT NOT NULL DEFAULT '',
    design_tokens_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    sections_spec_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    visibility VARCHAR(32) NOT NULL DEFAULT 'TEAM',
    parent_workspace_id VARCHAR(64),
    source_idea_id VARCHAR(64),
    fork_count INTEGER NOT NULL DEFAULT 0,
    version_no INTEGER NOT NULL DEFAULT 1,
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    del_flag SMALLINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_kz_ws_asset_owner ON kz_workspace_asset (owner_user, update_time DESC) WHERE del_flag = 0;
CREATE INDEX IF NOT EXISTS idx_kz_ws_asset_type ON kz_workspace_asset (site_type, visibility) WHERE del_flag = 0;
COMMENT ON TABLE kz_workspace_asset IS 'Kkumz 크리에이터 AI 브랜드·멀티사이트 템플릿 워크스페이스 자산';

CREATE TABLE kz_workspace_share_acl (
    id VARCHAR(64) PRIMARY KEY,
    workspace_id VARCHAR(64) NOT NULL REFERENCES kz_workspace_asset(id) ON DELETE CASCADE,
    grantee_type VARCHAR(32) NOT NULL DEFAULT 'USER',
    grantee_id VARCHAR(128) NOT NULL,
    permission VARCHAR(16) NOT NULL DEFAULT 'RUN',
    granted_by VARCHAR(100) NOT NULL DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_kz_ws_acl_workspace ON kz_workspace_share_acl (workspace_id, grantee_id);
COMMENT ON TABLE kz_workspace_share_acl IS 'Kkumz 크리에이터 템플릿 워크스페이스 RUN/EDIT/FORK 공유 권한 원장';

-- 20. Kkumz 내장 온라인 문의·예약 폼 접수 원장 (SyncCMS 탈의존 자립 지원)
CREATE TABLE kkumz_form_submission (
    id                  VARCHAR(64) PRIMARY KEY,
    site_id             VARCHAR(64) NOT NULL REFERENCES kkumz_site(id) ON DELETE CASCADE,
    site_slug           VARCHAR(64) NOT NULL,
    form_id             VARCHAR(64),
    applicant_name      VARCHAR(120) NOT NULL,
    phone               VARCHAR(64) NOT NULL,
    option_value        VARCHAR(200),
    message             TEXT,
    extra_fields_json   JSONB NOT NULL DEFAULT '{}'::jsonb,
    privacy_agreed      BOOLEAN NOT NULL DEFAULT FALSE,
    status              VARCHAR(32) NOT NULL DEFAULT 'RECEIVED',
    handler_note        TEXT,
    submitted_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_kkumz_form_sub_site ON kkumz_form_submission (site_id, submitted_at DESC);
CREATE INDEX idx_kkumz_form_sub_slug ON kkumz_form_submission (site_slug, submitted_at DESC);
COMMENT ON TABLE kkumz_form_submission IS 'Kkumz 자체 내장 멀티사이트 문의·예약 폼 접수 원장';

-- 21. Kkumz 방문자 실시간 투표 영속화 원장 (CMS_LIVE_POLL)
CREATE TABLE kkumz_poll_vote (
    id                  VARCHAR(64) PRIMARY KEY,
    site_id             VARCHAR(64) NOT NULL REFERENCES kkumz_site(id) ON DELETE CASCADE,
    site_slug           VARCHAR(64) NOT NULL,
    poll_key            VARCHAR(128) NOT NULL DEFAULT 'default',
    option_index        INTEGER NOT NULL,
    option_label        VARCHAR(200) NOT NULL,
    voter_fingerprint   VARCHAR(128) NOT NULL,
    voted_at            TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_kkumz_poll_voter UNIQUE (site_id, poll_key, voter_fingerprint)
);

CREATE INDEX idx_kkumz_poll_vote_site ON kkumz_poll_vote (site_id, poll_key, option_index);
COMMENT ON TABLE kkumz_poll_vote IS 'Kkumz 멀티사이트 방문자 투표 영속 원장';

-- 22. Kkumz 멀티사이트 전환·주문·리드·퍼널 텔레메트리 원장 (SyncInsight 연동 기반)
CREATE TABLE kkumz_site_conversion_event (
    id                  VARCHAR(64) PRIMARY KEY,
    site_id             VARCHAR(64) REFERENCES kkumz_site(id) ON DELETE CASCADE,
    idea_id             VARCHAR(64) REFERENCES kkumz_idea(id) ON DELETE CASCADE,
    site_slug           VARCHAR(64),
    event_type          VARCHAR(48) NOT NULL,
    actor_username      VARCHAR(64),
    amount_krw          BIGINT NOT NULL DEFAULT 0,
    metadata_json       JSONB NOT NULL DEFAULT '{}'::jsonb,
    occurred_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_kkumz_conv_event_site_time ON kkumz_site_conversion_event (site_id, event_type, occurred_at DESC);
CREATE INDEX idx_kkumz_conv_event_type_time ON kkumz_site_conversion_event (event_type, occurred_at DESC);
COMMENT ON TABLE kkumz_site_conversion_event IS 'Kkumz 멀티사이트 전환·주문·리드·퍼널 텔레메트리 원장 (SyncInsight 연동 기반)';
