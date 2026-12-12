-- ============================================================================
-- Kkumz (꿈즈) 플랫폼 공통 시스템 스키마 (01_schema_system.sql)
-- ============================================================================

DROP TABLE IF EXISTS sys_message_template CASCADE;
DROP TABLE IF EXISTS sys_depart_permission CASCADE;
DROP TABLE IF EXISTS sys_depart CASCADE;
DROP TABLE IF EXISTS sys_role_index CASCADE;
DROP TABLE IF EXISTS sys_log CASCADE;
DROP TABLE IF EXISTS sys_dict_item CASCADE;
DROP TABLE IF EXISTS sys_dict CASCADE;
DROP TABLE IF EXISTS sys_permission_data_rule CASCADE;
DROP TABLE IF EXISTS sys_role_permission CASCADE;
DROP TABLE IF EXISTS sys_user_role CASCADE;
DROP TABLE IF EXISTS sys_permission CASCADE;
DROP TABLE IF EXISTS sys_role CASCADE;
DROP TABLE IF EXISTS sys_user CASCADE;

CREATE TABLE sys_user (
    id VARCHAR(64) PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    realname VARCHAR(100) NOT NULL,
    password VARCHAR(255) NOT NULL,
    salt VARCHAR(64),
    avatar VARCHAR(500),
    email VARCHAR(128),
    phone VARCHAR(32),
    org_code VARCHAR(64) DEFAULT 'KKUMZ',
    status INTEGER NOT NULL DEFAULT 1,
    del_flag INTEGER NOT NULL DEFAULT 0,
    create_by VARCHAR(64) DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT 'admin',
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    preferred_locale varchar(10) NOT NULL DEFAULT 'ko-KR');

CREATE TABLE sys_role (
    id VARCHAR(64) PRIMARY KEY,
    role_name VARCHAR(100) NOT NULL,
    role_code VARCHAR(64) NOT NULL UNIQUE,
    description VARCHAR(500),
    create_by VARCHAR(64) DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT 'admin',
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE sys_permission (
    id VARCHAR(64) PRIMARY KEY,
    parent_id VARCHAR(64),
    name VARCHAR(100) NOT NULL,
    url VARCHAR(255) NOT NULL,
    component VARCHAR(255) NOT NULL,
    is_route BOOLEAN NOT NULL DEFAULT TRUE,
    component_name VARCHAR(128),
    redirect VARCHAR(255),
    menu_type INTEGER NOT NULL DEFAULT 1,
    perms VARCHAR(128),
    perms_type VARCHAR(16) DEFAULT '1',
    sort_no NUMERIC(8,2) NOT NULL DEFAULT 1.0,
    always_show BOOLEAN NOT NULL DEFAULT FALSE,
    icon VARCHAR(128),
    is_leaf BOOLEAN NOT NULL DEFAULT TRUE,
    keep_alive BOOLEAN NOT NULL DEFAULT FALSE,
    hidden BOOLEAN NOT NULL DEFAULT FALSE,
    hide_tab BOOLEAN NOT NULL DEFAULT FALSE,
    description VARCHAR(500),
    create_by VARCHAR(64) DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT 'admin',
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER NOT NULL DEFAULT 0,
    rule_flag INTEGER NOT NULL DEFAULT 0,
    status INTEGER NOT NULL DEFAULT 1,
    internal_or_external BOOLEAN NOT NULL DEFAULT FALSE,
    name_i18n jsonb NOT NULL DEFAULT '{}'::jsonb,
    description_i18n jsonb NOT NULL DEFAULT '{}'::jsonb);

CREATE TABLE sys_user_role (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL REFERENCES sys_user(id) ON DELETE CASCADE,
    role_id VARCHAR(64) NOT NULL REFERENCES sys_role(id) ON DELETE CASCADE,
    CONSTRAINT uk_kkumz_sys_user_role UNIQUE (user_id, role_id)
);

CREATE TABLE sys_role_permission (
    id VARCHAR(64) PRIMARY KEY,
    role_id VARCHAR(64) NOT NULL REFERENCES sys_role(id) ON DELETE CASCADE,
    permission_id VARCHAR(64) NOT NULL REFERENCES sys_permission(id) ON DELETE CASCADE,
    data_rule_ids VARCHAR(500),
    operate_date TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    operate_ip VARCHAR(64),
    CONSTRAINT uk_kkumz_sys_role_perm UNIQUE (role_id, permission_id)
);

CREATE TABLE sys_dict (
    id VARCHAR(64) PRIMARY KEY,
    dict_name VARCHAR(100) NOT NULL,
    dict_code VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(500),
    del_flag INTEGER NOT NULL DEFAULT 0,
    type INTEGER NOT NULL DEFAULT 0,
    create_by VARCHAR(64) DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT 'admin',
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    dict_name_i18n jsonb NOT NULL DEFAULT '{}'::jsonb);

CREATE TABLE sys_dict_item (
    id VARCHAR(64) PRIMARY KEY,
    dict_id VARCHAR(64) NOT NULL REFERENCES sys_dict(id) ON DELETE CASCADE,
    item_text VARCHAR(100) NOT NULL,
    item_value VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    sort_order INTEGER NOT NULL DEFAULT 1,
    status INTEGER NOT NULL DEFAULT 1,
    create_by VARCHAR(64) DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT 'admin',
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    item_text_i18n jsonb NOT NULL DEFAULT '{}'::jsonb);

CREATE TABLE sys_log (
    id VARCHAR(64) PRIMARY KEY,
    log_type INTEGER NOT NULL DEFAULT 1,
    log_content VARCHAR(1000) NOT NULL,
    operate_type INTEGER,
    userid VARCHAR(64),
    username VARCHAR(100),
    ip VARCHAR(64),
    method VARCHAR(255),
    request_url VARCHAR(500),
    request_param TEXT,
    client_type VARCHAR(32) DEFAULT 'WEB',
    cost_time BIGINT DEFAULT 0,
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE sys_role_index (
    id VARCHAR(64) PRIMARY KEY,
    role_code VARCHAR(64) NOT NULL UNIQUE,
    url VARCHAR(255) NOT NULL,
    component VARCHAR(255) NOT NULL,
    is_route BOOLEAN NOT NULL DEFAULT TRUE,
    priority INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(16) NOT NULL DEFAULT '1',
    create_by VARCHAR(64) DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT 'admin',
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE sys_depart (
    id VARCHAR(64) PRIMARY KEY,
    parent_id VARCHAR(64),
    depart_name VARCHAR(100) NOT NULL,
    depart_name_en VARCHAR(100),
    depart_order INTEGER NOT NULL DEFAULT 0,
    description VARCHAR(500),
    org_category VARCHAR(16) NOT NULL DEFAULT '1',
    org_type VARCHAR(16) NOT NULL DEFAULT '1',
    org_code VARCHAR(64) NOT NULL UNIQUE,
    mobile VARCHAR(32),
    fax VARCHAR(32),
    address VARCHAR(255),
    memo VARCHAR(500),
    status VARCHAR(16) NOT NULL DEFAULT '1',
    del_flag INTEGER NOT NULL DEFAULT 0,
    create_by VARCHAR(64) DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT 'admin',
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE sys_depart_permission (
    id VARCHAR(64) PRIMARY KEY,
    depart_id VARCHAR(64) NOT NULL REFERENCES sys_depart(id) ON DELETE CASCADE,
    permission_id VARCHAR(64) NOT NULL REFERENCES sys_permission(id) ON DELETE CASCADE,
    data_rule_ids VARCHAR(500),
    CONSTRAINT uk_kkumz_sys_depart_perm UNIQUE (depart_id, permission_id)
);

CREATE TABLE sys_permission_data_rule (
    id VARCHAR(64) PRIMARY KEY,
    permission_id VARCHAR(64) NOT NULL REFERENCES sys_permission(id) ON DELETE CASCADE,
    rule_name VARCHAR(120) NOT NULL,
    rule_column VARCHAR(120),
    rule_conditions VARCHAR(64) NOT NULL DEFAULT '=',
    rule_value VARCHAR(500) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT '1',
    create_by VARCHAR(64) DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT 'admin',
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE sys_message_template (
    id VARCHAR(64) PRIMARY KEY,
    template_name VARCHAR(120) NOT NULL,
    template_code VARCHAR(64) NOT NULL UNIQUE,
    template_type VARCHAR(16) NOT NULL DEFAULT '4',
    template_content TEXT NOT NULL,
    template_test_json TEXT,
    use_status VARCHAR(16) NOT NULL DEFAULT '1',
    create_by VARCHAR(64) DEFAULT 'admin',
    create_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT 'admin',
    update_time TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_kkumz_sys_depart_parent ON sys_depart(parent_id, depart_order);
CREATE INDEX idx_kkumz_sys_log_type_time ON sys_log(log_type, create_time DESC);
CREATE INDEX idx_kkumz_sys_perm_parent ON sys_permission(parent_id, sort_no);
CREATE INDEX idx_kkumz_sys_perm_rule_perm ON sys_permission_data_rule(permission_id);
CREATE INDEX idx_kkumz_sys_dict_item_dict ON sys_dict_item(dict_id, sort_order);

-- ==============================================================================
-- 시스템 통합 동적 환경설정 테이블 (sys_config)
-- ==============================================================================
DROP TABLE IF EXISTS sys_config CASCADE;

CREATE TABLE sys_config (
    id VARCHAR(32) NOT NULL,
    config_category VARCHAR(50) NOT NULL,
    config_key VARCHAR(120) NOT NULL,
    config_name VARCHAR(150) NOT NULL,
    config_value TEXT DEFAULT NULL,
    default_value TEXT DEFAULT NULL,
    value_type VARCHAR(20) NOT NULL DEFAULT 'STRING',
    is_secret BOOLEAN DEFAULT FALSE,
    is_dynamic BOOLEAN DEFAULT TRUE,
    status SMALLINT DEFAULT 1,
    sort_order INTEGER DEFAULT 0,
    description VARCHAR(500) DEFAULT NULL,
    create_by VARCHAR(32) DEFAULT 'SYSTEM',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(32) DEFAULT NULL,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_sys_config_key UNIQUE (config_key)
);

CREATE INDEX idx_sys_config_category ON sys_config (config_category);
COMMENT ON TABLE sys_config IS '시스템 통합 동적 환경설정';

-- ==============================================================================
-- 전사 공통 화면 사용자 가이드 및 데이터 Lineage 마스터 (sys_page_help)
-- ==============================================================================
CREATE TABLE IF NOT EXISTS sys_page_help (
    id                    VARCHAR(64) PRIMARY KEY,
    app_code              VARCHAR(32) NOT NULL,
    help_type             varchar(20) NOT NULL DEFAULT 'SCREEN',
    page_key              VARCHAR(128) NOT NULL,
    route_name            VARCHAR(64) DEFAULT NULL,
    title                 VARCHAR(100) NOT NULL,
    category              VARCHAR(50) NOT NULL,
    icon                  VARCHAR(50) DEFAULT NULL,
    summary               VARCHAR(500) NOT NULL,
    overview              TEXT NOT NULL,
    features_json         JSONB DEFAULT '[]'::jsonb,
    lineage_json          JSONB DEFAULT '{}'::jsonb,
    formulas_json         JSONB DEFAULT '[]'::jsonb,
    steps_json            JSONB DEFAULT '[]'::jsonb,
    related_screens_json  JSONB DEFAULT '[]'::jsonb,
    tips_json             JSONB DEFAULT '[]'::jsonb,
    warnings_json         JSONB DEFAULT '[]'::jsonb,
    faq_json              JSONB DEFAULT '[]'::jsonb,
    ai_prompt_hint        TEXT DEFAULT NULL,
    status                VARCHAR(20) DEFAULT 'ACTIVE',
    sort_order            INTEGER DEFAULT 0,
    del_flag              INTEGER DEFAULT 0,
    create_by             VARCHAR(32) DEFAULT 'SYSTEM',
    create_time           TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by             VARCHAR(32) DEFAULT NULL,
    update_time           TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    locale varchar(10) NOT NULL DEFAULT 'ko-KR',
    CONSTRAINT uk_sys_page_help_app_key_locale UNIQUE (app_code, page_key, locale)
);

CREATE INDEX IF NOT EXISTS idx_sys_page_help_app_key ON sys_page_help (app_code, page_key);
CREATE INDEX IF NOT EXISTS idx_sys_page_help_cat ON sys_page_help (category);

-- ==============================================================================
-- 전사 AI 프롬프트 템플릿 및 변경 이력 테이블 (sys_prompt_template, sys_prompt_history)
-- ==============================================================================
CREATE TABLE IF NOT EXISTS sys_prompt_template (
    id                  VARCHAR(64) PRIMARY KEY,
    app_code            VARCHAR(32) NOT NULL DEFAULT 'COMMON',
    prompt_code         VARCHAR(100) NOT NULL UNIQUE,
    prompt_name         VARCHAR(150) NOT NULL,
    category            VARCHAR(50) NOT NULL DEFAULT 'AGENT',
    caller_class        VARCHAR(200),
    system_prompt       TEXT NOT NULL,
    user_prompt_template TEXT NOT NULL,
    variables_schema    JSONB NOT NULL DEFAULT '[]'::jsonb,
    output_schema       TEXT,
    model_override      VARCHAR(100),
    temperature         NUMERIC(3,2) DEFAULT 0.20,
    version             INT NOT NULL DEFAULT 1,
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    description         VARCHAR(500),
    del_flag            INT NOT NULL DEFAULT 0,
    create_by           VARCHAR(50) NOT NULL DEFAULT 'admin',
    create_time         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(50),
    update_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_prompt_history (
    id                  VARCHAR(64) PRIMARY KEY,
    prompt_id           VARCHAR(64) NOT NULL,
    app_code            VARCHAR(32) NOT NULL DEFAULT 'COMMON',
    prompt_code         VARCHAR(100) NOT NULL,
    version             INT NOT NULL DEFAULT 1,
    system_prompt       TEXT NOT NULL,
    user_prompt_template TEXT NOT NULL,
    variables_schema    JSONB DEFAULT '[]'::jsonb,
    output_schema       TEXT,
    model_override      VARCHAR(100),
    temperature         NUMERIC(3,2) DEFAULT 0.20,
    change_reason       VARCHAR(300),
    created_by          VARCHAR(50) NOT NULL DEFAULT 'admin',
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sys_prompt_template_app_cat ON sys_prompt_template(app_code, category, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_prompt_history_prompt_ver ON sys_prompt_history(prompt_id, version DESC);

