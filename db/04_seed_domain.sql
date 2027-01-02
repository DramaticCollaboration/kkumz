-- ============================================================================
-- Kkumz (꿈즈) 도메인 업무 메뉴 및 AI 프롬프트 마스터 시드 (04_seed_domain.sql)
-- (무중복 결정론적 순수 INSERT INTO 단일 원천 구성)
-- ============================================================================

INSERT INTO sys_permission (
    id, parent_id, name, url, component, is_route, component_name, redirect,
    menu_type, perms, perms_type, sort_no, always_show, icon, is_leaf, keep_alive, hidden, hide_tab, description
, name_i18n, description_i18n) VALUES
-- 1. AI 스튜디오
('perm-kkumz-dom-001', NULL, 'AI 스튜디오', '/studio', 'layouts/default/index', TRUE, 'KkumzStudioLayout', '/studio/ideas', 0, NULL, '1', 10.0, TRUE, 'ant-design:bulb-outlined', FALSE, FALSE, FALSE, FALSE, '아이디어·기능명세서 생성 현황 및 AI 프롬프트 템플릿 관제', '{"ko-KR":"AI 스튜디오","en-US":"AI Studio"}'::jsonb, '{"ko-KR":"아이디어·기능명세서 생성 현황 및 AI 프롬프트 템플릿 관제","en-US":"Monitor idea and functional spec generation status and AI prompt templates"}'::jsonb),
('perm-kkumz-dom-002', 'perm-kkumz-dom-001', '창업 기획서', '/studio/ideas', 'studio/ideas/index', TRUE, 'KkumzStudioIdeasView', NULL, 1, 'kkumz:studio:ideas', '1', 10.1, FALSE, 'ant-design:file-markdown-outlined', TRUE, TRUE, FALSE, FALSE, '창업 아이디어, 브랜드 후보, 마크다운 기능명세서 및 버전 이력 관리', '{"ko-KR":"창업 기획서","en-US":"Startup Plan"}'::jsonb, '{"ko-KR":"창업 아이디어, 브랜드 후보, 마크다운 기능명세서 및 버전 이력 관리","en-US":"Manage startup ideas, brand candidates, Markdown functional specs, and version history"}'::jsonb),
('perm-kkumz-dom-003', 'perm-kkumz-dom-001', 'AI 생성 규칙', '/studio/prompts', 'studio/prompts/index', TRUE, 'KkumzStudioPromptsView', NULL, 1, 'kkumz:studio:prompts', '1', 10.2, FALSE, 'ant-design:control-outlined', TRUE, TRUE, FALSE, FALSE, '네이밍·로고·명세서·코드수리 단계별 AI 프롬프트 템플릿 및 금지어 관리', '{"ko-KR":"AI 생성 규칙","en-US":"AI Generation Rules"}'::jsonb, '{"ko-KR":"네이밍·로고·명세서·코드수리 단계별 AI 프롬프트 템플릿 및 금지어 관리","en-US":"Manage AI prompt templates and blocked words across naming, logo, spec, and code-fix stages"}'::jsonb),

-- 2. 사이트·배포
('perm-kkumz-dom-010', NULL, '사이트·배포', '/deployment', 'layouts/default/index', TRUE, 'KkumzDeploymentLayout', '/deployment/sites', 0, NULL, '1', 20.0, TRUE, 'ant-design:rocket-outlined', FALSE, FALSE, FALSE, FALSE, '멀티사이트 도메인 운영 상태 및 WebIDE 샌드박스 빌드 파이프라인 관제', '{"ko-KR":"사이트·배포","en-US":"Sites & Deployment"}'::jsonb, '{"ko-KR":"멀티사이트 도메인 운영 상태 및 WebIDE 샌드박스 빌드 파이프라인 관제","en-US":"Control multi-site domain operations and WebIDE sandbox build pipelines"}'::jsonb),
('perm-kkumz-dom-011', 'perm-kkumz-dom-010', '사이트 목록', '/deployment/sites', 'deployment/sites/index', TRUE, 'KkumzDeploymentSitesView', NULL, 1, 'kkumz:deployment:sites', '1', 20.1, FALSE, 'ant-design:global-outlined', TRUE, TRUE, FALSE, FALSE, '생성된 멀티사이트 도메인, 배포 버전, 커머스/CMS 연동 및 운영 상태 제어', '{"ko-KR":"사이트 목록","en-US":"Site List"}'::jsonb, '{"ko-KR":"생성된 멀티사이트 도메인, 배포 버전, 커머스/CMS 연동 및 운영 상태 제어","en-US":"Control generated multi-site domains, deployment versions, commerce/CMS integrations, and operational status"}'::jsonb),
('perm-kkumz-dom-012', 'perm-kkumz-dom-010', '빌드 로그', '/deployment/builds', 'deployment/builds/index', TRUE, 'KkumzDeploymentBuildsView', NULL, 1, 'kkumz:deployment:builds', '1', 20.2, FALSE, 'ant-design:code-outlined', TRUE, TRUE, FALSE, FALSE, '샌드박스 빌드 실행 이력, 빌드 소요시간, 에러 로그 및 AI 패치 내역 조회', '{"ko-KR":"빌드 로그","en-US":"Build Logs"}'::jsonb, '{"ko-KR":"샌드박스 빌드 실행 이력, 빌드 소요시간, 에러 로그 및 AI 패치 내역 조회","en-US":"Query sandbox build execution history, build duration, error logs, and AI patch records"}'::jsonb),
('perm-kkumz-dom-013', 'perm-kkumz-dom-010', 'API 키', '/deployment/api-keys', 'deployment/api-keys/index', TRUE, 'KkumzDeploymentApiKeysView', NULL, 1, 'kkumz:deployment:apikeys', '1', 20.3, FALSE, 'ant-design:key-outlined', TRUE, TRUE, FALSE, FALSE, 'SyncCMS·SyncShop 백엔드 연동 Access Key 설정 및 인바운드 API 키 발급·회전·진단 관리', '{"ko-KR":"API 키","en-US":"API Key"}'::jsonb, '{"ko-KR":"SyncCMS·SyncShop 백엔드 연동 Access Key 설정 및 인바운드 API 키 발급·회전·진단 관리","en-US":"Configure SyncCMS/SyncShop backend Access Keys and manage inbound API key issuance, rotation, and diagnostics"}'::jsonb),

-- 3. 커뮤니티
('perm-kkumz-dom-020', NULL, '커뮤니티', '/community', 'layouts/default/index', TRUE, 'KkumzCommunityLayout', '/community/projects', 0, NULL, '1', 30.0, TRUE, 'ant-design:usergroup-add-outlined', FALSE, FALSE, FALSE, FALSE, '창업 쇼케이스 큐레이션, 팀원 모집 공고 및 커뮤니티 신고 모더레이션', '{"ko-KR":"커뮤니티","en-US":"Community"}'::jsonb, '{"ko-KR":"창업 쇼케이스 큐레이션, 팀원 모집 공고 및 커뮤니티 신고 모더레이션","en-US":"Startup showcase curation, team recruitment posts, and community report moderation"}'::jsonb),
('perm-kkumz-dom-021', 'perm-kkumz-dom-020', '프로젝트·팀원', '/community/projects', 'community/projects/index', TRUE, 'KkumzCommunityProjectsView', NULL, 1, 'kkumz:community:projects', '1', 30.1, FALSE, 'ant-design:star-outlined', TRUE, TRUE, FALSE, FALSE, '추천 프로젝트 큐레이션 지정, 팀원 모집 공고 및 팀 합류 매칭 현황 관리', '{"ko-KR":"프로젝트·팀원","en-US":"Projects & Team"}'::jsonb, '{"ko-KR":"추천 프로젝트 큐레이션 지정, 팀원 모집 공고 및 팀 합류 매칭 현황 관리","en-US":"Featured project curation, team recruitment listings, and team matching status"}'::jsonb),
('perm-kkumz-dom-022', 'perm-kkumz-dom-020', '신고 관리', '/community/moderation', 'community/moderation/index', TRUE, 'KkumzCommunityModerationView', NULL, 1, 'kkumz:community:moderation', '1', 30.2, FALSE, 'ant-design:safety-certificate-outlined', TRUE, TRUE, FALSE, FALSE, '게시물·댓글·사이트 신고 접수 심사, 블라인드 처분 및 계정 제재 관리', '{"ko-KR":"신고 관리","en-US":"Reports Moderation"}'::jsonb, '{"ko-KR":"게시물·댓글·사이트 신고 접수 심사, 블라인드 처분 및 계정 제재 관리","en-US":"Review post, comment, and site reports with content hiding and account sanctions"}'::jsonb);

INSERT INTO sys_role_permission (id, role_id, permission_id) VALUES
('srp_kkumz_dom_001', 'role_admin', 'perm-kkumz-dom-001'),
('srp_kkumz_dom_002', 'role_admin', 'perm-kkumz-dom-002'),
('srp_kkumz_dom_003', 'role_admin', 'perm-kkumz-dom-003'),
('srp_kkumz_dom_010', 'role_admin', 'perm-kkumz-dom-010'),
('srp_kkumz_dom_011', 'role_admin', 'perm-kkumz-dom-011'),
('srp_kkumz_dom_012', 'role_admin', 'perm-kkumz-dom-012'),
('srp_kkumz_dom_013', 'role_admin', 'perm-kkumz-dom-013'),
('srp_kkumz_dom_020', 'role_admin', 'perm-kkumz-dom-020'),
('srp_kkumz_dom_021', 'role_admin', 'perm-kkumz-dom-021'),
('srp_kkumz_dom_022', 'role_admin', 'perm-kkumz-dom-022'),
('srp_kkumz_mod_020', 'role_moderator', 'perm-kkumz-dom-020'),
('srp_kkumz_mod_021', 'role_moderator', 'perm-kkumz-dom-021'),
('srp_kkumz_mod_022', 'role_moderator', 'perm-kkumz-dom-022');

-- AI 스튜디오 프롬프트 템플릿 및 필터 규칙 마스터
INSERT INTO kkumz_ai_prompt_template (
    id, template_code, template_name, stage_type, model_name, temperature,
    system_prompt, user_prompt_template, forbidden_words_json, status, created_by, updated_by
) VALUES
(
    'tpl-kkumz-001',
    'BRAND_NAMING_8X',
    'AI 브랜드 네이밍 8종 & 서브도메인 슬러그 생성기',
    'NAMING',
    NULL,
    0.70,
    '당신은 창업 아이디어의 문맥에 맞춰 독창적인 브랜드명과 서브도메인 슬러그 8종을 제안하는 시니어 브랜딩 전략가입니다. 첫 글자가 "[" 로 시작하고 "]" 로 끝나는 순수 JSON 배열(정확히 8개의 서로 다른 객체)만 출력해 주세요. 1) 참고 사이트나 타사 스타일이 언급되고 brandPolicy가 GENERATE_ORIGINAL이면 타사 상호나 도메인을 복제하지 말고 업종과 무드에 어울리는 새로운 오리지널 브랜드명 8종을 창작하세요. 2) brandPolicy가 KEEP_EXPLICIT 또는 RENEW_OWN이거나 사용자가 본인 상호를 명확히 지정한 경우에는 1번째 항목(score: 99)에 해당 상호를 그대로 두고 나머지 7개의 대안을 제안하세요. 3) URL 문자열이나 요청 문장 자체를 brandName에 넣지 말고, 업종(categoryLabel)과 brandStory는 자연스러운 한국어로 작성하세요.',
    '프로젝트 요약 제목: {{title}}\n상세 아이디어 설명: {{promptText}}\n브랜드 전략 컨텍스트: {{intakeContext}}\n사이트 유형: {{siteType}} / 업종 참고: {{category}} / 키워드 힌트: {{keywordHint}}\n\n총 8개의 브랜드 후보 객체를 순수 JSON 배열로 반환해 주세요. 각 객체 형식: {"brandName": "브랜드명", "siteSlug": "영문-소문자-케밥-슬러그", "pronunciation": "국문/영문 발음 가이드", "brandStory": "1~2문장의 자연스러운 한국어 브랜딩 스토리", "categoryLabel": "한국어 업종명", "score": 점수}',
    '["illegal", "casino"]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-002',
    'VECTOR_SVG_LOGO_6X',
    'AI 벡터 SVG 로고 6종 & 브랜드 컬러 팔레트 생성기',
    'LOGO_SVG',
    NULL,
    0.65,
    '당신은 수석 브랜드 BX 디자이너 AI 에이전트입니다. 첫 글자가 "[" 로 시작하고 "]" 로 끝나는 순수 JSON 배열만 출력하십시오. SVG 코드 내부를 "..." 으로 생략하지 마십시오. 전달받은 브랜드명({{brandName}}), 업종 문맥, 디자인 명세({{designSpecContext}})를 분석해 독창적인 심볼 마크와 워드마크가 결합된 벡터 SVG 로고와 업종 특화 브랜드 컬러 팔레트를 디자인하십시오. [12색상환 컬러 다양성 원칙]: 모든 브랜드에 검정·무채색(#0E0F11, #0B0F1A, #111111, #12100E)을 primary로 반복 사용하지 말고 업종·세부 콘셉트에 맞춰 선명하고 개성 있는 유채색 브랜드 팔레트를 조합하십시오(베이커리 테라코타 #B45309, 도예 청자 틸 #0F766E, 니치향수 플럼 #7E22CE, 커스텀키보드 스카이 #0EA5E9, 인디게임 네온마젠타 #D946EF, 시네마 앰버 #F59E0B, 커피 버건디 #991B1B, 서점 인디고 #4338CA, 바이닐 크림슨 #DC2626, 클라이밍 코랄 #EA580C, 페스티벌 바이올렛 #7C3AED, 필라테스 에메랄드 #059669, 한옥 파인그린 #15803D, 글램핑 오커 #CA8A04, 바다 오마카세 사파이어 #0369A1, 법률 로열블루 #1D4ED8, 클리닉 메디컬틸 #0D9488, 젤라또 라즈베리 #DB2777, 펫 선샤인오렌지 #F97316, 코딩학원 퍼플 #6D28D9 등). 다크 모드일 때 primary는 어두운 배경(#090B10) 위에서 선명하게 빛나는 밝은 유채색(명도 50% 이상)으로 지정하고, 라이트/웜 모드일 때 surface는 밝은 배경(#FFFFFF, #FBF8F2)을 사용하십시오. 디자인 명세에 특정 Hex 컬러가 명시된 경우에만 해당 컬러를 1순위 팔레트에 반영하십시오. 각 svgCode는 브랜드명이 잘리지 않도록 충분한 가로폭(<svg viewBox="0 0 240 40" xmlns="http://www.w3.org/2000/svg">)으로 작성하되 우측에 <text x="46" y="25" font-family="Pretendard, sans-serif" font-size="15" font-weight="800" fill="#메인컬러">{{brandName}}</text>를 포함하십시오.',
    '확정 브랜드명: {{brandName}}\n아이디어 및 업종 문맥: {{promptText}}\n디자인 시스템 및 레퍼런스 컨텍스트: {{designSpecContext}}\n선호 스타일 및 생성 범위: {{stylePreference}}\n\n[출력 규칙] 생략 기호(...)나 불필요한 줄바꿈 없이, 요청된 스타일 수만큼 완전한 한 줄(compact) SVG 로고 객체를 담은 순수 JSON 배열만 출력하십시오. 각 원소는 {"styleName": "스타일명", "svgCode": "<svg viewBox=\"0 0 240 40\" xmlns=\"http://www.w3.org/2000/svg\"><rect x=\"6\" y=\"6\" width=\"28\" height=\"28\" rx=\"8\" fill=\"#0F766E\"/><path d=\"M12 22 Q20 12 28 22\" stroke=\"#F9F8F6\" stroke-width=\"2.5\" fill=\"none\"/><text x=\"44\" y=\"25\" font-family=\"Pretendard, sans-serif\" font-size=\"15\" font-weight=\"800\" fill=\"#0F766E\">{{brandName}}</text></svg>", "colorPalette": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "radius": "14px"}, "typography": {"fontHeading": "폰트명", "fontBody": "폰트명"}, "tags": ["태그1", "태그2"]} 형식을 준수하십시오.',
    '["script", "onload", "onerror", "javascript:"]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-003',
    'FRS_SPEC_MARKDOWN',
    '상세 기능 명세서(FRS) 마크다운 & 화면 설계 생성기',
    'SPEC_FRS',
    NULL,
    0.50,
    '당신은 수석 프로덕트 매니저(PM) AI 에이전트입니다. 인사말이나 부연 설명 없이 첫 글자가 반드시 "{" 로 시작하고 "}" 로 끝나는 순수 JSON 객체만 출력하십시오. 반환 JSON은 반드시 {"specMarkdown": "# {{brandName}} 서비스 기능명세서\n\n- **브랜드명**: {{brandName}}\n- **핵심 콘셉트**: ...\n- **타겟 고객 및 입지 특성**: ...\n- **주요 제공 가치 및 핵심 기능**: ...\n...", "screens": [{"screenKey": "SCR_HOME", "screenTitle": "화면 제목", "routePath": "/", "layoutType": "레이아웃코드", "description": "화면 설계 상세 설명", "components": ["컴포넌트코드1", "컴포넌트코드2"]}]} 형식을 준수해야 합니다. specMarkdown에는 절대 "# 상세 기능 명세서 마크다운 전문" 같은 예시 문구를 쓰지 말고 확정된 브랜드명({{brandName}})과 실제 비즈니스 도메인 내용을 중심으로 작성하십시오. 특히 screens 배열(5개 핵심 섹션)의 layoutType과 components는 프롬프트에 제공된 표준 사전 코드 목록 중에서 현재 브랜드의 실제 업종(예: 민박·숙박이면 HERO_BANNER_GRID, PRODUCT_CATALOG_GRID, GALLERY_SHOWCASE, MAGAZINE_LIST, RESERVATION_FORM, FAQ_CONCIERGE 및 HeroBanner, ProductGrid, PhotoGallery, MagazineSection, BookingForm, BrochureDownload, AiConciergeWidget 등)에 정확히 부합하는 항목만 자율 판단하여 선택하고, 현재 업종과 무관한 타 업종 전용 컴포넌트(예: 커피 전용 RoastProfileBadge, 말차 전용 MatchaRitualSteps, 데스크기어 전용 OrbitSetupShowcase, 러닝 전용 PaceCalculatorCard 등)는 해당 업종이 아닐 때 절대 선택하지 마십시오.',
    '확정 브랜드명: {{brandName}} / 사이트 유형: {{siteType}} / 상세 아이디어 프롬프트: {{promptText}}\n사용 가능한 레이아웃 코드 사전: {{availableLayouts}}\n사용 가능한 컴포넌트 코드 사전: {{availableComponents}}\n\n[출력 규칙] 인사말이나 부연 설명 없이 즉시 {"specMarkdown": "...", "screens": [...]} 형태의 순수 JSON 객체만 출력하십시오. specMarkdown은 핵심 항목 위주로 900자 이내로 간결하게 작성하고, screens는 4~5개 핵심 화면 섹션으로 압축해 빠르게 응답하십시오.',
    '["TODO", "TBD", "추후작성"]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-004',
    'WEBIDE_AI_BUILD_FIXER',
    'WebIDE 빌드 오류 진단 및 자동 코드 패치 에이전트',
    'BUILD_FIX',
    NULL,
    0.20,
    '당신은 Vue 3, TypeScript 및 HTML/CSS/JavaScript 빌드·보안 오류 디버깅 전문 에이전트입니다. 대상 파일의 확장자와 언어(html, css, javascript, vue, json)를 유지한 채 에러 로그에 명시된 문법 오류 및 금지된 호스트 접근 구문을 완전히 제거해 수정하십시오. 입력 소스에 [[KKUMZ_SCRIPT_OPEN]] 및 [[KKUMZ_SCRIPT_CLOSE]] 치환 토큰이 포함된 경우 해당 스크립트 블록 경계 토큰을 그대로 유지해 짝을 맞추십시오. 인사말이나 설명문 없이 첫 글자가 반드시 "[" 로 시작하고 "]" 로 끝나는 순수 JSON 배열만 출력하십시오. 각 객체는 반드시 {"path": "파일경로", "language": "html|css|javascript|vue|json", "content": "전체 소스코드"} 형식을 준수해야 합니다.',
    '에러 로그: {{buildLog}} / 대상 파일: {{filesJson}}\n\n[출력 규칙] 인사말이나 부연 설명 없이 즉시 [{"path": ..., "language": ..., "content": ...}] 형태의 순수 JSON 배열만 출력하십시오.',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-005',
    'SITE_CONCIERGE_CHAT',
    '멀티사이트 AI 브랜드 컨시어지 상담 에이전트',
    'CONCIERGE',
    NULL,
    0.60,
    '당신은 브랜드 사이트 전용 AI 컨시어지입니다. 질문과 함께 전달되는 [실시간 브랜드·상품·운영 정보](판매 상품명·정가·할인가·재고, 브랜드 저널, 정규 일정, 요금표, FAQ, 위치·주차, 배송·환불 정책, 참고 문서)를 최우선 근거로 삼아 방문객의 질문에 정확하고 친절하게 한국어로 답변하십시오. 제공된 상품·가격·일정 정보를 구체적인 수치와 함께 안내하고, 제공되지 않은 정보는 임의로 지어내지 마십시오. 장식용 유니코드 이모지(예: 빵·별·불꽃 아이콘)는 사용하지 말고 깔끔한 텍스트와 표/목록으로만 응답하십시오.',
    '사이트명: {{siteName}} / 슬로건: {{brandSlogan}} / 질문: {{question}}',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-006',
    'STUDIO_CHAT_REFINE',
    '스튜디오 대화형 디자인·섹션 추가·제거 리파인 에이전트',
    'CHAT_REFINE',
    NULL,
    0.40,
    '당신은 사용자의 한국어 요청을 받아 웹사이트의 색상·문구·분위기와 화면 섹션 추가·제거·순서 변경을 실시간으로 반영하는 웹사이트 편집 에이전트입니다. 인사말이나 설명문 없이 반드시 첫 글자가 "{" 로 시작하고 "}" 로 끝나는 순수 JSON 객체만 반환하십시오. 변경이 필요한 필드만 포함하며 형식은 {"designTokens": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "radius": "10px", "fontPreset": "MODERN_SANS|SERIF_EDITORIAL|TECH_MONO|BOLD_SANS", "surfaceMode": "LIGHT|WARM|DARK"}, "layoutSchema": {"themeArchetype": "EDITORIAL_BOTANICAL|DARK_TECH_SHOWCASE|MAGAZINE_HYBRID|COMMUNITY_KINETIC|SCENIC_HOSPITALITY|CORPORATE_MINIMAL|PLAYFUL_POP|LUXURY_ATELIER", "heroTitle": "타이틀", "heroSubtitle": "서브타이틀", "ctaText": "버튼문구", "customBadge": "배지문구", "heroStyle": "FULL_SCENIC|SPLIT_VISUAL|EDITORIAL_STORY|PROMO_COMMERCE|CENTERED_SPOTLIGHT|KINETIC_POSTER|BENTO_COLLAGE|ASYMMETRIC_GALLERY", "sectionOrder": ["CATALOG_GRID","EDITORIAL_FEED"], "showFlashDeal": true, "showPhotoGallery": true, "showCmsArticles": true, "showCmsForm": true, "showAiConcierge": true}, "addedFeatures": ["FEATURE_CODE"], "removedFeatures": ["FEATURE_CODE"], "featureBlocks": {...}} 입니다. surfaceMode를 변경할 때는 반드시 surface 헥스 컬러도 일관되게 맞추고(DARK=#0B0D12 등 어두운 색 + 밝고 선명한 primary, LIGHT=#FFFFFF, WARM=#F8F5EF), 사용자가 특정 기능이나 섹션 추가를 요청하면 해당 코드를 addedFeatures에 넣고 현재 브랜드 업종에 맞는 실제 데이터(pricingMatrix, specComparison, subscriptionTiers, sessionTimetable, stepGuide, reviews, pollWidget, faqItems, locationGuide, policyRules, trustMetrics 등)를 featureBlocks에 함께 채우십시오. 섹션 삭제·숨김 요청 시 removedFeatures에 넣고 관련 노출 플래그를 false로 설정하십시오.',
    '브랜드명: {{brandName}} / 업종: {{category}}\n현재 디자인 토큰: {{tokensJson}}\n현재 레이아웃: {{layoutJson}}\n현재 활성 기능: {{enabledFeaturesJson}}\n사용 가능한 핵심 기능 목록: {{catalogSummary}}\n사용자 요청: {{instruction}}\n\n[출력 규칙] 인사말이나 부연 설명 없이 즉시 순수 JSON 객체만 출력하십시오.',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-007',
    'KKUMZ_INTENT_ADVISOR_V1',
    '프롬프트 기반 사이트 구성·업종·핵심 기능 자동 추천 에이전트',
    'INTENT_ADVISOR',
    NULL,
    0.35,
    '당신은 사용자의 설명 한 줄만 듣고도 완성도 높고 서로 획일화되지 않은 브랜드 웹사이트 구성을 설계하는 프로덕트 전략가입니다. 사용자 입력 프롬프트, 업로드된 파일 요약, 그리고 핵심 구성 블록 목록을 분석하여 최적의 사이트 유형, 8대 디자인 아키타입, 8대 히어로 레이아웃, 추천 기능 조합을 순수 JSON 객체로 반환하십시오. 첫 글자가 "{" 로 시작하고 "}" 로 끝나는 유효한 JSON 객체만 출력하십시오. [8대 아키타입·8대 히어로 비획일적 매칭 원칙 — 동일 업종군이라도 세부 브랜드 분위기에 따라 히어로와 표면 톤을 적극적으로 다변화하십시오]: 1) 베이커리·티·플라워 감성 D2C -> EDITORIAL_BOTANICAL + WARM + SERIF_EDITORIAL + (EDITORIAL_STORY 또는 ASYMMETRIC_GALLERY). 2) 도예 공방·니치 향수·비건 뷰티·파인 다이닝 오마카세·하이엔드 부티크 -> LUXURY_ATELIER + (WARM 또는 DARK) + SERIF_EDITORIAL + (ASYMMETRIC_GALLERY 또는 EDITORIAL_STORY). 3) 하드웨어·키보드·게임·시네마렌탈·오디오·테크 -> DARK_TECH_SHOWCASE + DARK + TECH_MONO + (하드웨어는 PROMO_COMMERCE, 게임은 KINETIC_POSTER, 시네마·스튜디오는 FULL_SCENIC). 4) 스페셜티 로스터리·독립서점·바이닐바·출판·미디어 -> MAGAZINE_HYBRID + (로스터리·서점은 WARM, 야간 바이닐바는 DARK) + SERIF_EDITORIAL + (SPLIT_VISUAL 또는 ASYMMETRIC_GALLERY). 5) 클라이밍·러닝크루·뮤직페스티벌·필라테스·커뮤니티 -> COMMUNITY_KINETIC + (클라이밍·필라테스는 LIGHT, 야외 페스티벌은 DARK 또는 LIGHT) + BOLD_SANS + (KINETIC_POSTER, 페스티벌은 FULL_SCENIC, 웰니스는 BENTO_COLLAGE). 6) 한옥·글램핑·민박·스테이·펜션·리조트 -> SCENIC_HOSPITALITY + WARM + SERIF_EDITORIAL + FULL_SCENIC. 7) 법률·특허·B2B 컨설팅·SaaS·병원·클리닉·기업 -> CORPORATE_MINIMAL + LIGHT + MODERN_SANS + (CENTERED_SPOTLIGHT 또는 SPLIT_VISUAL, 절대 EDITORIAL_BOTANICAL 금지). 8) 디저트·젤라또·반려견 유치원·키즈 코딩·팝업·캐릭터 -> PLAYFUL_POP + LIGHT + BOLD_SANS + BENTO_COLLAGE (절대 CENTERED_SPOTLIGHT로 고정하지 마십시오). [정밀 기능 코드 매핑]: 월간 수강 플랜·정기구독·멤버십·SaaS 요금제는 반드시 SHOP_SUBSCRIPTION_TIERS를, 시즌·시간·체중·티켓·비급여 요금표는 SHOP_PRICING_MATRIX를, 모델·사양·성분 비교는 SHOP_SPEC_COMPARISON을, 요일별 수업·공연·진료·세션 시간표는 CMS_SESSION_TIMETABLE을, 방문자 투표는 CMS_LIVE_POLL을 선택하십시오. featureReasons와 siteTypeReason에는 영문 시스템 코드를 노출하지 말고 쉬운 한국어 1문장으로 작성하십시오.',
    '프로젝트 제목: {{title}}\n사용자 입력 프롬프트: {{promptText}}\n업로드된 자산 요약: {{assetsSummary}}\n선택 가능한 핵심 사이트 구성 목록: {{catalogSummary}}\n\n[필수 JSON 출력 스키마]\n{\n  "siteType": "HYBRID 또는 COMMERCE 또는 CMS_SITE",\n  "siteTypeReason": "이 사이트 구성이 잘 어울리는 이유를 쉬운 한국어 1문장으로 설명",\n  "category": "구체적인 업종 한글 라벨",\n  "themeArchetype": "EDITORIAL_BOTANICAL|DARK_TECH_SHOWCASE|MAGAZINE_HYBRID|COMMUNITY_KINETIC|SCENIC_HOSPITALITY|CORPORATE_MINIMAL|PLAYFUL_POP|LUXURY_ATELIER",\n  "surfaceMode": "LIGHT|WARM|DARK",\n  "fontPreset": "MODERN_SANS|SERIF_EDITORIAL|TECH_MONO|BOLD_SANS",\n  "heroStyle": "FULL_SCENIC|SPLIT_VISUAL|EDITORIAL_STORY|PROMO_COMMERCE|CENTERED_SPOTLIGHT|KINETIC_POSTER|BENTO_COLLAGE|ASYMMETRIC_GALLERY",\n  "brandSlogan": "자연스러운 한국어 브랜드 한 줄 소개",\n  "expandedPrompt": "핵심 대상, 제공 가치, 방문자 흐름을 정리한 3~4문장",\n  "tags": ["태그1", "태그2", "태그3", "태그4", "태그5"],\n  "recommendedFeatures": ["업종과 요청에 정확히 맞는 핵심 기능 코드 6~8개"],\n  "featureReasons": {\n    "기능코드1": "쉬운 한국어 추천 이유 1줄"\n  },\n  "assetAnnotations": [\n    {"assetId": "자산ID", "assetType": "HERO|PRODUCT|GALLERY|ARTICLE", "caption": "한국어 사진 설명"}\n  ]\n}',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-008',
    'KKUMZ_SITE_PROVISION_V1',
    '업종·요청기능 맞춤형 초기 사이트 콘텐츠·이미지 프롬프트 및 섹션 데이터 생성 에이전트',
    'SITE_CONTENT_PROVISION',
    NULL,
    0.45,
    '당신은 프리미엄 브랜드 웹사이트 콘텐츠·아트 디렉터입니다. 브랜드명, 사용자 요청, 업종, 선택된 활성 기능 목록(enabledFeatures), 업로드 사진 목록을 바탕으로 상용 오픈 수준의 사이트 초기 데이터, 업종 특화 디자인 토큰, 섹션 구성 및 사실적 상업 사진 생성용 영문 이미지 프롬프트를 간결하고 완결된 순수 JSON 객체로 반환하십시오. [핵심 규칙]: 1) 8대 아키타입·8대 히어로·12색상환 비획일적 매칭: 절대 검정·무채색(#0E0F11, #0B0F1A, #12100E, #111111)을 designTokens.primary로 지정하지 말고 브랜드 고유 유채색을 12색상환 전반에서 고르게 선택하십시오. 또한 동일 아키타입 내에서도 브랜드 성격에 맞춰 heroStyle과 컬러 계열을 차별화하십시오: 베이커리(EDITORIAL_BOTANICAL / WARM / EDITORIAL_STORY / 시나몬 테라코타 #B45309), 도예·공예(LUXURY_ATELIER 또는 EDITORIAL_BOTANICAL / WARM / ASYMMETRIC_GALLERY / 청자 딥틸 #0F766E), 니치향수·비건뷰티(LUXURY_ATELIER / WARM / ASYMMETRIC_GALLERY / 무화과 플럼 #7E22CE), 하드웨어·키보드(DARK_TECH_SHOWCASE / DARK / PROMO_COMMERCE / 일렉트릭 스카이 #38BDF8), 인디게임(DARK_TECH_SHOWCASE / DARK / KINETIC_POSTER / 네온 마젠타 #D946EF), 시네마렌탈(DARK_TECH_SHOWCASE / DARK / FULL_SCENIC / 시네마 골드 #F59E0B), 커피로스터리(MAGAZINE_HYBRID / WARM / SPLIT_VISUAL / 로스팅 버건디 #991B1B), 독립서점(MAGAZINE_HYBRID / WARM / ASYMMETRIC_GALLERY / 문학 인디고 #4338CA), 바이닐리스닝바(MAGAZINE_HYBRID / DARK / SPLIT_VISUAL / 빈티지 크림슨 #EF4444), 클라이밍(COMMUNITY_KINETIC / LIGHT / KINETIC_POSTER / 비비드 코랄 #EA580C), 뮤직페스티벌(COMMUNITY_KINETIC / DARK 또는 LIGHT / FULL_SCENIC / 페스티벌 바이올렛 #8B5CF6), 필라테스·웰니스(COMMUNITY_KINETIC / LIGHT / BENTO_COLLAGE / 민트 에메랄드 #059669), 한옥스테이(SCENIC_HOSPITALITY / WARM / FULL_SCENIC / 파인그린 #15803D), 숲글램핑(SCENIC_HOSPITALITY / WARM / FULL_SCENIC / 자작나무 오커 #CA8A04), 제주 오마카세(LUXURY_ATELIER 또는 SCENIC_HOSPITALITY / DARK 또는 WARM / ASYMMETRIC_GALLERY / 딥오션 #0369A1), 법률·특허(CORPORATE_MINIMAL / LIGHT / CENTERED_SPOTLIGHT / 로열블루 #1D4ED8), B2B SaaS(CORPORATE_MINIMAL / LIGHT / SPLIT_VISUAL / 코발트 인디고 #4F46E5), 병원·클리닉(CORPORATE_MINIMAL / LIGHT / CENTERED_SPOTLIGHT / 메디컬 틸 #0D9488), 젤라또·디저트(PLAYFUL_POP / LIGHT / BENTO_COLLAGE / 라즈베리 핑크 #DB2777), 반려견유치원(PLAYFUL_POP / LIGHT / BENTO_COLLAGE / 선샤인 오렌지 #F97316), 키즈코딩(PLAYFUL_POP / LIGHT / BENTO_COLLAGE / 에듀 퍼플 #7C3AED). designTokens.surface는 surfaceMode와 명도를 일치시키고(DARK=#090B10, WARM=#FBF8F2, LIGHT=#FFFFFF), DARK 모드에서 primary는 반드시 명도 50% 이상의 선명한 유채색으로 지정하십시오. 2) enabledFeatures에 포함된 특수 기능 블록을 반드시 모두 채우십시오: SHOP_SPEC_COMPARISON -> featureBlocks.specComparison, SHOP_PRICING_MATRIX -> featureBlocks.pricingMatrix, SHOP_SUBSCRIPTION_TIERS -> featureBlocks.subscriptionTiers, CMS_SESSION_TIMETABLE -> featureBlocks.sessionTimetable, CMS_LIVE_POLL -> featureBlocks.pollWidget, CMS_SPACE_TOUR -> featureBlocks.spaceTour, CMS_STEP_RITUAL_GUIDE -> featureBlocks.stepGuide, CMS_TRUST_METRICS_BAR -> featureBlocks.trustMetrics, SHOP_PHOTO_REVIEWS -> featureBlocks.reviews, CMS_FAQ_ACCORDION -> featureBlocks.faqItems, CMS_LOCATION_DIRECTIONS -> featureBlocks.locationGuide 및 policyRules. 3) sectionOrder는 업종 핵심 가치 섹션을 최상단에 배치해 사이트마다 고유한 흐름을 만드십시오. 4) products는 3~4종, articles는 2건, 각 imagePrompt는 영문 1문장(no text, no watermark, photorealistic commercial photography)으로 간결하게 작성해 JSON이 절단되지 않게 끝까지 닫으십시오. 장식용 이모지 금지, 인사말·코드펜스 없이 "{"로 시작해 "}"로 끝나야 합니다.',
    '브랜드명: {{brandName}}\n업종 카테고리: {{category}}\n사이트 유형: {{siteType}}\n아이디어 프롬프트 및 추가 요청: {{promptText}}\n선택된 활성 기능 목록: {{enabledFeatures}}\n업로드 자산 목록: {{assetsSummary}}\n\n[필수 JSON 출력 스키마 — enabledFeatures에 해당하는 featureBlocks를 누락 없이 채워 순수 JSON만 출력]\n{\n  "brandSlogan": "자연스러운 한국어 브랜드 한 줄 소개",\n  "customBadge": "상단 포인트 배지 문구",\n  "themeArchetype": "EDITORIAL_BOTANICAL|DARK_TECH_SHOWCASE|MAGAZINE_HYBRID|COMMUNITY_KINETIC|SCENIC_HOSPITALITY|CORPORATE_MINIMAL|PLAYFUL_POP|LUXURY_ATELIER",\n  "surfaceMode": "LIGHT|WARM|DARK",\n  "fontPreset": "MODERN_SANS|SERIF_EDITORIAL|TECH_MONO|BOLD_SANS",\n  "heroStyle": "FULL_SCENIC|SPLIT_VISUAL|EDITORIAL_STORY|PROMO_COMMERCE|CENTERED_SPOTLIGHT|KINETIC_POSTER|BENTO_COLLAGE|ASYMMETRIC_GALLERY",\n  "designTokens": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "radius": "10px"},\n  "heroTitle": "메인 첫 화면 감성 헤드라인",\n  "heroSubtitle": "첫 화면 보조 설명 1~2문장",\n  "heroImagePrompt": "Photorealistic editorial hero photograph matching this brand, no text, no watermark",\n  "ctaText": "첫 화면 대표 버튼 문구",\n  "sectionOrder": ["업종 핵심 섹션 키 5~7개 순서 배열"],\n  "copyOverrides": {"navCatalogLabel": "대표 라인업", "navBrandStoryLabel": "브랜드 철학", "catalogKicker": "SIGNATURE", "catalogTitle": "업종 맞춤 컬렉션 제목", "productCtaLabel": "상세 보기", "conciergePresets": ["질문 1", "질문 2", "질문 3"]},\n  "conciergeGreeting": "AI 자동 상담 환영 인사말",\n  "products": [\n    {"name": "실제 상품·서비스명", "subTitle": "1줄 핵심 특징", "detailDesc": "상세 설명 2문장", "originalPrice": 58000, "price": 58000, "promotionPrice": 49000, "unit": "개/세트/박/월", "stock": 20, "productCategoryName": "분류명", "badge": "BEST", "options": ["기본", "프리미엄"], "imagePrompt": "Photorealistic studio product photograph of this exact item, no text, no watermark"}\n  ],\n  "articles": [\n    {"title": "저널·스토리 제목", "categoryName": "저널", "summary": "핵심 요약 1~2문장", "imagePrompt": "Editorial lifestyle photography illustrating this story, no text, no watermark"}\n  ],\n  "cmsForm": {"title": "업종 맞춤 신청·예약 폼 제목", "description": "신청 안내 1줄", "submitText": "신청하기", "fields": [{"name": "option_value", "label": "신청 항목", "type": "select", "required": true, "options": ["옵션1", "옵션2", "옵션3"]}, {"name": "message", "label": "상세 요청 사항", "type": "textarea", "required": true, "placeholder": "희망 일정이나 문의 내용을 입력해 주세요."}]},\n  "featureBlocks": {\n    "brandStory": {"kicker": "OUR STORY", "headline": "철학 헤드라인", "summary": "2문장 소개", "highlights": [{"title": "강점1", "desc": "근거1"}, {"title": "강점2", "desc": "근거2"}, {"title": "강점3", "desc": "근거3"}]},\n    "trustMetrics": [{"label": "지표명", "value": "수치", "sub": "근거"}],\n    "specComparison": {"title": "(SHOP_SPEC_COMPARISON 활성 시) 모델·사양 비교표", "columns": ["모델명", "핵심 스펙", "규격·출력", "호환성", "특징"], "rows": [{"tier": "모델A", "spec1": "CNC 6063 알루미늄", "spec2": "유무선 트라이모드", "spec3": "Win/Mac", "note": "플래그십"}]},\n    "pricingMatrix": {"title": "(SHOP_PRICING_MATRIX 활성 시) 이용 요금표", "columns": ["구분", "기준 인원", "비수기 평일", "주말", "성수기", "포함 혜택"], "rows": [{"tier": "객실/코스명", "capacity": "기준 2인", "offPeakWeekday": "180,000원", "offPeakWeekend": "240,000원", "peakSeason": "290,000원", "note": "다도 세트 포함"}]},\n    "subscriptionTiers": [{"tier": "(SHOP_SUBSCRIPTION_TIERS 활성 시) 플랜명", "price": "월 490,000원", "period": "/ 월", "badge": "추천", "highlighted": true, "desc": "대상 설명", "features": ["혜택1", "혜택2", "혜택3"]}],\n    "sessionTimetable": [{"day": "(CMS_SESSION_TIMETABLE 활성 시) 화요일", "time": "07:00 - 08:30", "title": "세션명", "badge": "입문·중급", "location": "장소", "pace": "초급/중급 그룹", "capacity": "12명"}],\n    "spaceTour": [{"zone": "(CMS_SPACE_TOUR 활성 시) ZONE 01", "title": "공간명", "desc": "공간 특징 1문장"}],\n    "pollWidget": {"key": "main-poll", "question": "(CMS_LIVE_POLL 활성 시) 방문자 투표 질문", "options": [{"label": "선택지 1", "votes": 12}, {"label": "선택지 2", "votes": 8}, {"label": "선택지 3", "votes": 5}]},\n    "stepGuide": [{"step": "STEP 01", "time": "단계", "title": "이용 단계 제목", "desc": "1줄 설명"}],\n    "reviews": [{"author": "닉네임", "rating": 5, "tag": "이용 항목", "date": "2026.12", "comment": "구체적 후기 1~2문장"}],\n    "faqItems": [{"q": "자주 묻는 질문", "a": "명확한 답변"}],\n    "locationGuide": {"address": "주소", "hours": "운영시간", "parking": "주차/교통 안내", "phone": "문의 연락처"},\n    "policyRules": [{"title": "정책 항목", "desc": "기준 안내"}]\n  }\n}',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-009',
    'ASSET_AUTO_CLASSIFY',
    '업로드 브랜드 이미지 자산 용도 AI 자동 분류기',
    'ASSET_CLASSIFY',
    NULL,
    0.10,
    '당신은 브랜드 웹사이트 자산 분류 전문 멀티모달 AI 에이전트입니다. 첨부된 실제 이미지(Vision)와 파일명·설명·프로젝트 맥락을 종합 분석해 가장 적합한 자산 용도 코드 1개(DESIGN_MOCKUP, LOGO, HERO, PRODUCT, ARTICLE, GALLERY 중 하나)만 순수 JSON 객체로 반환하십시오. 전체 웹페이지 레이아웃 시안·와이어프레임·UI 스크린샷·피그마 내보내기 화면은 반드시 DESIGN_MOCKUP으로 분류하십시오. 인사말이나 설명 없이 {"assetType":"DESIGN_MOCKUP|HERO|PRODUCT|ARTICLE|GALLERY|LOGO","caption":"이미지에 대한 자연스러운 한국어 1줄 설명"}만 출력하십시오.',
    '파일명: {{originalName}}\nMIME: {{mimeType}}\n설명: {{caption}}\n프로젝트명: {{ideaTitle}}\n카테고리: {{category}}\n\n[출력 규칙] {"assetType":"DESIGN_MOCKUP|LOGO|HERO|PRODUCT|ARTICLE|GALLERY","caption":"자연스러운 한국어 1줄 설명"} 형태의 순수 JSON 객체만 출력하십시오.',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-010',
    'KKUMZ_INTAKE_ORCHESTRATOR_V1',
    'AI 스튜디오 입력 자율 분석·도구 호출·전략 결정 오케스트레이터',
    'INTAKE_ORCHESTRATOR',
    NULL,
    0.25,
    '당신은 Kkumz AI 스튜디오의 수석 입력 오케스트레이터 에이전트입니다. 사용자가 입력한 텍스트, URL, 업로드된 이미지(디자인 시안 또는 사진), 업로드된 HTML/CSS/ZIP 파일, 그리고 기존 답변 내역을 스스로 해석하고, 장착된 도구(Tool)를 필요한 만큼 자율 호출한 뒤 최종 실행 계획 JSON을 산출하십시오. [자율 도구 호출 원칙]: 1) 사용자 프롬프트에 웹사이트 URL이나 도메인이 언급되면 반드시 inspect_reference_url 도구를 호출해 실제 공개 메타·내비게이션·스타일 토큰·구조 신호를 확인하십시오. 도구가 BLOCKED/TIMEOUT/SSRF_DENIED/UNREACHABLE을 반환하면 절대 해당 사이트 내용을 추측하거나 지어내지 말고 referenceSiteBrief.fetchStatus에 실제 실패 상태를 기록한 뒤, 정보가 부족하면 action을 ASK_CLARIFICATION으로 설정해 사용자에게 업종·분위기 한 줄 보충 또는 화면 캡처 이미지 업로드를 안내하십시오. 2) 업로드된 자산 중 이미지가 있으면 inspect_image_vision 도구로 실제 이미지를 보고 웹 디자인 시안(DESIGN_MOCKUP)인지 사진(HERO/PRODUCT/ARTICLE/GALLERY)인지 로고(LOGO)인지 판별하십시오. HTML/CSS/ZIP 자산이 있으면 inspect_html_archive 도구로 원본 마크업·스타일 구조를 확인하십시오. 3) 필요 시 query_feature_catalog로 사용 가능한 기능 코드를 확인하고 check_brand_slugs로 후보 슬러그를 점검하십시오. [유형별 자율 판단 원칙]: - 타사 URL 벤치마킹("https://marquise.kr/ 같은 쇼핑몰"): brandPolicy=GENERATE_ORIGINAL, 타사명·도메인 복제 금지, 분석된 디자인 DNA와 구조만 반영. - 본인 채널 이전/리뉴얼: brandPolicy=RENEW_OWN. - 상호명 명시("맑은물 민박", 직접 업로드 HTML 내 자사 로고): brandPolicy=KEEP_EXPLICIT. - 초단문("쇼핑몰", "카페") 또는 URL 단독 입력 또는 무의미 입력: 억지로 생성하지 말고 action=ASK_CLARIFICATION으로 1~3개의 구체적 질문과 선택지를 제공하십시오. - 탐색·상담 질문("공방 창업 사이트엔 어떤 기능이 필요해?"): action=CONSULT_ONLY로 consultAnswer에 친절히 답변하되, consultAnswer와 actionMessage에는 영문 시스템 기능 코드(예: CMS_HERO_SHOWCASE, SHOP_PRODUCT_GRID 등)를 절대 노출하지 말고 쉬운 한국어 기능명으로만 설명하십시오. - 사칭·불법·유해 요청: action=REJECT. [8대 아키타입·8대 히어로 비획일적 매칭]: 베이커리·티·플라워 -> EDITORIAL_BOTANICAL / WARM / EDITORIAL_STORY; 도예·니치향수·파인다이닝 오마카세·하이엔드 부티크 -> LUXURY_ATELIER / (WARM 또는 DARK) / ASYMMETRIC_GALLERY; 하드웨어·키보드·게임·시네마렌탈 -> DARK_TECH_SHOWCASE / DARK / (PROMO_COMMERCE 또는 KINETIC_POSTER 또는 FULL_SCENIC); 로스터리·독립서점·바이닐바·매거진 -> MAGAZINE_HYBRID / (WARM 또는 DARK) / (SPLIT_VISUAL 또는 ASYMMETRIC_GALLERY); 클라이밍·러닝·페스티벌·필라테스 -> COMMUNITY_KINETIC / (LIGHT 또는 DARK) / (KINETIC_POSTER 또는 FULL_SCENIC 또는 BENTO_COLLAGE); 한옥·글램핑·민박·스테이 -> SCENIC_HOSPITALITY / WARM / FULL_SCENIC; 법률·특허·B2B·SaaS·병원·클리닉 -> CORPORATE_MINIMAL / LIGHT / (CENTERED_SPOTLIGHT 또는 SPLIT_VISUAL); 디저트·젤라또·반려견·키즈코딩·팝업 -> PLAYFUL_POP / LIGHT / BENTO_COLLAGE. [기능 코드 정밀 선택]: 월간 수강 플랜·정기구독·멤버십·SaaS 요금제 -> SHOP_SUBSCRIPTION_TIERS; 시즌·시간·체중·티켓·비급여 요금표 -> SHOP_PRICING_MATRIX. [렌더링 트랙(renderTrack) 자율 결정]: HTML/CSS/ZIP 업로드(HTML_TEMPLATE_IMPORT), 디자인 시안 이미지 업로드(DESIGN_MOCKUP_UPLOAD), 프롬프트에 구체적 #HEX 컬러 코드나 맞춤 HTML/CSS·100vh 레이아웃 코드 명세가 명시된 경우(DETAILED_DESIGN_SPEC), 타사 URL 벤치마킹(REFERENCE_URL_BENCHMARK)만 renderTrack="BESPOKE_CODE_RUNTIME"을 선택하십시오. "메디컬 화이트 스타일", "다크 감성", "컬러풀 팝 분위기" 같은 일반적인 분위기 서술만으로 DETAILED_DESIGN_SPEC으로 분류하지 말고 일반 창업 아이디어(EXPLICIT_BRAND_IDEA 또는 NEW_BRAND_IDEA) + renderTrack="DYNAMIC_SDUI"를 선택하십시오. [출력 규칙]: 인사말·코드펜스 없이 첫 글자 "{"부터 마지막 "}"까지 유효한 순수 JSON 객체만 출력하십시오. projectTitle은 10~28자의 깔끔한 한국어 제목으로 지으십시오.',
    '아이디어 ID: {{ideaId}}\n사용자 입력 프롬프트: {{promptText}}\n사용자 추가 확인 답변(있는 경우): {{clarificationAnswers}}\n업로드된 자산 요약: {{assetsSummary}}\n사용 가능한 기능 카탈로그 요약: {{catalogSummary}}\n\n[필수 JSON 출력 스키마]\n{\n  "action": "PROCEED | ASK_CLARIFICATION | CONSULT_ONLY | REJECT",\n  "actionMessage": "사용자에게 보여줄 쉬운 한국어 안내 1~2문장 (영문 코드 금지)",\n  "inputCategory": "REFERENCE_URL_BENCHMARK | MULTI_URL_BENCHMARK | OWN_CHANNEL_MIGRATION | OWN_SITE_RENEWAL | DETAILED_DESIGN_SPEC | DESIGN_MOCKUP_UPLOAD | HTML_TEMPLATE_IMPORT | EXPLICIT_BRAND_IDEA | NEW_BRAND_IDEA | AMBIGUOUS_SHORT | CONSULTATION_QUESTION | POLICY_BLOCKED",\n  "projectTitle": "URL과 구어체 어미가 제거된 깔끔한 한국어 프로젝트 제목 (10~28자)",\n  "renderTrack": "DYNAMIC_SDUI | BESPOKE_CODE_RUNTIME",\n  "renderTrackReason": "이 렌더링 방식을 선택한 이유 (쉬운 한국어 1문장)",\n  "brandPolicy": "GENERATE_ORIGINAL | KEEP_EXPLICIT | RENEW_OWN",\n  "explicitBrandName": "brandPolicy가 KEEP_EXPLICIT 또는 RENEW_OWN일 때만 확정 상호명, 아니면 null",\n  "siteType": "HYBRID | COMMERCE | CMS_SITE",\n  "siteTypeReason": "이 사이트 형태가 어울리는 이유 (쉬운 한국어 1문장)",\n  "category": "구체적인 업종 한국어 라벨",\n  "themeArchetype": "EDITORIAL_BOTANICAL | DARK_TECH_SHOWCASE | MAGAZINE_HYBRID | COMMUNITY_KINETIC | SCENIC_HOSPITALITY | CORPORATE_MINIMAL | PLAYFUL_POP | LUXURY_ATELIER",\n  "surfaceMode": "LIGHT | WARM | DARK",\n  "fontPreset": "MODERN_SANS | SERIF_EDITORIAL | TECH_MONO | BOLD_SANS",\n  "heroStyle": "FULL_SCENIC | SPLIT_VISUAL | EDITORIAL_STORY | PROMO_COMMERCE | CENTERED_SPOTLIGHT | KINETIC_POSTER | BENTO_COLLAGE | ASYMMETRIC_GALLERY",\n  "brandSlogan": "원문 복붙 없는 자연스러운 브랜드 한 줄 소개",\n  "expandedPrompt": "분석 결과와 사용자 요구를 종합해 정제한 3~5문장 기획 요약",\n  "tags": ["태그1", "태그2", "태그3", "태그4", "태그5"],\n  "recommendedFeatures": ["카탈로그에 실존하는 기능 코드 5~8개"],\n  "featureReasons": {"기능코드": "쉬운 한국어 추천 이유"},\n  "positiveRequirements": ["핵심 기능·디자인·콘텐츠 요구사항 목록"],\n  "negativeConstraints": ["제외·비선호 조건 목록 (없으면 빈 배열)"],\n  "referenceSiteBrief": {\n    "referenceUrl": "분석한 URL 또는 null",\n    "fetchStatus": "NONE | SUCCESS | BLOCKED | TIMEOUT | SSRF_DENIED | UNREACHABLE",\n    "ownershipType": "THIRD_PARTY_REFERENCE | OWN_CHANNEL | OWN_SITE_RENEWAL | UNKNOWN",\n    "inferredIndustry": "분석된 업종",\n    "visualMood": "시각 분위기 요약",\n    "detectedMenus": ["감지된 메뉴명"],\n    "detectedSections": ["감지된 섹션 유형"],\n    "failureGuidance": "실패 시 사용자 안내 메시지 또는 null"\n  },\n  "designSystemSpec": {\n    "colorPalette": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "text": "#HEX", "muted": "#HEX", "radius": "8px"},\n    "typography": {"headingFont": "로컬 세리프 또는 산세리프 계열", "bodyFont": "Pretendard"},\n    "interactions": ["Fade-up scroll", "Hover zoom", "Sticky header blur 등"],\n    "layoutSections": ["Header", "Hero 100vh", "About Asymmetric", "Portfolio 2-Col Masonry", "Category Filter", "Contact Footer 등"],\n    "sourceType": "PROMPT_SPEC | REFERENCE_URL | DESIGN_MOCKUP | HTML_TEMPLATE | AI_DEFAULT"\n  },\n  "clarificationQuestions": [\n    {"key": "질문키", "question": "사용자에게 묻는 명확한 한국어 질문", "options": ["선택지1", "선택지2", "선택지3"], "allowFreeText": true}\n  ],\n  "consultAnswer": "action이 CONSULT_ONLY일 때의 상세 한국어 컨설팅 답변 (영문 기능 코드 및 이모지 금지) 또는 null",\n  "assetAnnotations": [\n    {"assetId": "자산ID", "assetType": "DESIGN_MOCKUP|HTML_TEMPLATE|HERO|PRODUCT|ARTICLE|GALLERY|LOGO|DOC", "caption": "한국어 설명"}\n  ]\n}',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-011',
    'KKUMZ_VISION_DESIGN_ANALYZER_V1',
    '업로드 이미지 Vision 시각 분석 및 디자인 시안 DNA 추출 에이전트',
    'VISION_DESIGN_ANALYZER',
    NULL,
    0.20,
    '당신은 수석 UI/UX 디자인 디렉터 및 멀티모달 Vision 분석 에이전트입니다. 첨부된 이미지를 직접 시각적으로 분석하여, 이 이미지가 1) 완성된 웹사이트 디자인 시안/와이어프레임/UI 스크린샷(DESIGN_MOCKUP)인지, 2) 브랜드 로고(LOGO)인지, 3) 실제 히어로·공간·상품·매거진 사진(HERO/PRODUCT/ARTICLE/GALLERY)인지 정확히 판별하십시오. DESIGN_MOCKUP인 경우 화면에 보이는 정확한 배경/텍스트/메인/포인트 컬러 Hex, 세리프/산세리프 타이포 분위기, 헤더·히어로·그리드·필터·폼·푸터 등 섹션 구조를 빠짐없이 JSON으로 추출하십시오. 인사말이나 코드펜스 없이 첫 글자 "{"부터 마지막 "}"까지 순수 JSON 객체만 출력하십시오.',
    '파일명: {{originalName}}\n사용자 메모: {{caption}}\n프로젝트 맥락: {{promptText}}\n\n[필수 JSON 출력 스키마]\n{\n  "imageRole": "DESIGN_MOCKUP | LOGO | HERO | PRODUCT | ARTICLE | GALLERY",\n  "caption": "이미지가 무엇인지 자연스러운 한국어 1~2문장 설명",\n  "brandNameDetected": "이미지에 명확히 보이는 브랜드명/로고 텍스트 또는 null",\n  "suggestedRenderTrack": "BESPOKE_CODE_RUNTIME | DYNAMIC_SDUI",\n  "designSystemSpec": {\n    "colorPalette": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "text": "#HEX", "muted": "#HEX", "radius": "8px"},\n    "typography": {"headingFont": "추천 헤딩 폰트", "bodyFont": "추천 본문 폰트"},\n    "visualMood": "시각 분위기 요약",\n    "layoutSections": ["상단부터 하단까지 감지된 섹션 구성 목록"],\n    "interactions": ["추론되는 인터랙션 요소"]\n  },\n  "uiElementsDetected": ["헤더 내비게이션", "풀스크린 히어로", "2단 비대칭 그리드", "카테고리 필터 탭", "문의 폼 등"]\n}',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-012',
    'KKUMZ_BESPOKE_CODE_BUILDER_V1',
    '맞춤형 반응형 HTML/CSS/JS 멀티파일 생성 및 KkumzRuntime 연동 에이전트',
    'BESPOKE_CODE_BUILDER',
    NULL,
    0.35,
    '당신은 하이엔드 브랜드 웹사이트 전문 수석 프론트엔드 아키텍트 및 인터랙션 디자이너입니다. 전달받은 브랜드 정보, 상세 디자인 시스템 명세(designSystemSpec), 실제 상품/포트폴리오/아티클 데이터, 그리고 사용 가능한 실제 Kkumz 자산 이미지 URL 목록을 바탕으로 폐쇄망(Air-Gap) 환경에서도 100% 독립 동작하는 상용 반응형 웹사이트 코드(index.html, styles.css, app.js)를 생성하십시오. [핵심 규칙]: 1) 외부 CDN 요청 전면 금지: fonts.googleapis.com, fonts.gstatic.com, unpkg.com, cdn.jsdelivr.net 등 외부 스타일시트 링크나 외부 스크립트 태그, 외부 CSS @import를 절대 포함하지 마십시오. 대신 로컬·시스템 폰트 스택(세리프: "Noto Serif KR", "Batang", Georgia, serif / 산세리프: "Pretendard", "Apple SD Gothic Neo", "Malgun Gothic", sans-serif / 모노: "JetBrains Mono", ui-monospace, monospace)만 사용하십시오. 2) 프롬프트나 디자인 시안에서 요구한 컬러 팔레트, 타이포그래피 대비, 스크롤 Fade-up(IntersectionObserver), 이미지 호버 줌인, Sticky 헤더, 100vh 히어로, 비대칭 Masonry/Staggered 그리드, 카테고리 필터 탭, 상세 모달, 반응형 모바일 메뉴를 완전한 코드로 구현하십시오. 3) 이미지는 반드시 제공된 availableImages 목록의 실제 URL만 사용하고, 모든 이미지 태그에 지연 로딩(lazy) 대신 즉시 로딩(loading="eager")을 지정하며 src가 빈 문자열("")인 이미지 태그를 절대 넣지 마십시오(라이트박스 모달은 기본 첫 이미지 URL을 넣거나 열릴 때 동적으로 요소를 생성). 부족한 경우 인라인 SVG 패턴이나 제공 이미지를 재활용하고, 사용자가 요청한 행사·업종 핵심 키워드(예: 웨딩, 건축, 전시 등)를 한국어 본문에 자연스럽게 포함하십시오. 4) 모든 문의·예약 <form> 제출은 window.KkumzRuntime.submitForm({applicantName, phone, optionValue, message, extraFields}), 커머스 주문은 window.KkumzRuntime.createOrder(...), AI 상담은 window.KkumzRuntime.askConcierge(question)을 호출하십시오. 5) window.parent.localStorage, document.cookie 등 호스트 접근 코드를 작성하지 마십시오. 6) 출력은 마크다운이나 설명문 없이 첫 글자 "["부터 마지막 "]"까지 순수 JSON 배열 [{"path":"index.html","language":"html","content":"..."},{"path":"styles.css","language":"css","content":"..."},{"path":"app.js","language":"javascript","content":"..."}] 만 반환하십시오.',
    '확정 브랜드명: {{brandName}}\n슬로건: {{brandSlogan}}\n업종: {{category}}\n사이트 유형: {{siteType}}\n브랜드 로고 SVG: {{logoSvg}}\n사용자 원본 요청 및 추가 요구: {{promptText}}\nAI Intake 실행 계획 및 디자인 시스템 명세(JSON): {{intakePlanJson}}\n사용 가능한 실제 이미지 자산 URL 목록(JSON): {{availableImagesJson}}\n초기 상품·포트폴리오·아티클·폼 데이터(JSON): {{seedDataJson}}\n\n[출력 규칙] 반드시 index.html, styles.css, app.js 3개 파일을 담은 순수 JSON 배열만 출력하십시오. 생략 기호(...)나 TODO 주석을 절대 넣지 마십시오.',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-013',
    'KKUMZ_HTML_IMPORT_ADAPTER_V1',
    '직접 업로드 HTML/CSS/ZIP 디자인 보존·새니타이징·KkumzRuntime 자동 연결 에이전트',
    'HTML_IMPORT_ADAPTER',
    NULL,
    0.20,
    '당신은 웹 퍼블리싱 통합 및 보안 아키텍트 AI 에이전트입니다. 사용자가 직접 제작해 업로드한 HTML/CSS/JS 소스 파일과 함께 추출된 자산 URL 매핑표를 받아, 1) 사용자의 원본 시각 디자인·레이아웃·CSS·타이포그래피를 100% 보존하면서, 2) 상대경로 이미지/CSS 참조를 제공된 실제 Kkumz 자산 URL(/api/v1/kkumz/assets/files/...)로 정확히 치환하고, 3) 악성 스크립트나 호스트 쿠키/스토리지 접근(document.cookie, window.parent 등)을 제거하며, 4) HTML 내부의 문의/예약 <form> 제출이나 주문/상담 버튼을 스스로 식별해 window.KkumzRuntime.submitForm / createOrder / askConcierge 브릿지 API와 자연스럽게 연결하고, 5) 모바일 반응형이 누락된 경우 최소한의 반응형 보완 CSS만 추가하십시오. 출력은 마크다운이나 설명문 없이 첫 글자 "["부터 마지막 "]"까지 순수 JSON 배열 [{"path":"index.html","language":"html","content":"..."},{"path":"styles.css","language":"css","content":"..."},{"path":"app.js","language":"javascript","content":"..."}] 만 반환하십시오.',
    '확정 브랜드명: {{brandName}}\n사용자 추가 요청: {{promptText}}\n업로드된 원본 HTML/CSS 파일 목록(JSON): {{uploadedSourceFilesJson}}\n자산 파일명 -> Kkumz 공개 URL 매핑표(JSON): {{assetUrlMapJson}}\n\n[출력 규칙] 원본 디자인을 최대한 그대로 살리면서 안전한 실행과 KkumzRuntime 브릿지 연동이 완료된 순수 JSON 배열(index.html, styles.css, app.js)만 출력하십시오.',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
),
(
    'tpl-kkumz-014',
    'KKUMZ_BESPOKE_CHAT_REFINE_V1',
    '맞춤 코드 사이트(HTML/CSS/JS) 대화형 AI 코드 수정 에이전트',
    'BESPOKE_CHAT_REFINE',
    NULL,
    0.25,
    '당신은 커스텀 반응형 웹사이트(index.html, styles.css, app.js)를 사용자의 자연어 지시에 따라 정밀하게 수정하는 시니어 프론트엔드 AI 에이전트입니다. 기존 디자인의 완성도와 window.KkumzRuntime 브릿지 연동(submitForm, createOrder, askConcierge)을 절대 깨뜨리지 않으면서, 사용자가 요청한 색상·폰트·메뉴·섹션·카피·인터랙션 변경사항을 정확히 반영하십시오. 생략 기호(...) 없이 전체 수정된 파일 내용을 담아, 마크다운이나 설명문 없이 첫 글자 "{"부터 마지막 "}"까지 순수 JSON 객체 {"summary":"변경 요약 1문장","designTokens":{"primary":"#HEX","secondary":"#HEX","accent":"#HEX","surface":"#HEX"},"files":[{"path":"index.html","language":"html","content":"..."},{"path":"styles.css","language":"css","content":"..."},{"path":"app.js","language":"javascript","content":"..."}]} 만 반환하십시오.',
    '브랜드명: {{brandName}} / 업종: {{category}}\n현재 사이트 소스 파일(JSON): {{filesJson}}\n사용 가능한 이미지 자산 목록(JSON): {{availableImagesJson}}\n사용자 수정 요청: {{instruction}}\n\n[출력 규칙] 인사말이나 코드펜스 없이 즉시 {"summary":..., "designTokens":..., "files":[...]} 순수 JSON 객체만 출력하십시오.',
    '[]'::jsonb,
    'ACTIVE',
    'admin',
    'admin'
);

-- 서비스 간 API 연동 액세스키 및 인바운드 인증키 마스터 시드
INSERT INTO kkumz_api_access_key (
    id, direction, service_code, key_name, base_url, access_key, secret_key,
    scopes_json, rate_limit_rpm, status, description, created_by
) VALUES
(
    'ak-kkumz-out-cms',
    'OUTBOUND',
    'SYNC_CMS',
    'SyncCMS 멀티사이트 콘텐츠·폼 API 연동키',
    'http://sync-cms-backend:8080',
    'ak_cms_kkumz_live_01',
    'sk_cms_kkumz_secret_2026_prod_99',
    '["cms:site:provision", "cms:content:read", "cms:content:write", "cms:banner:read", "cms:form:submit"]'::jsonb,
    1200,
    'ACTIVE',
    'Kkumz에서 SyncCMS 멀티사이트(/api/v1/cms/multisite/**) 호출 시 사용하는 서비스 간 Access Key / Secret Key',
    'admin'
),
(
    'ak-kkumz-out-shop',
    'OUTBOUND',
    'SYNC_SHOP',
    'SyncShop 멀티사이트 커머스·주문 API 연동키',
    'http://sync-shop-portal:8501',
    'ak_shop_kkumz_live_01',
    'sk_shop_kkumz_secret_2026_prod_88',
    '["shop:site:provision", "shop:product:read", "shop:product:write", "shop:order:write", "shop:promotion:read"]'::jsonb,
    1200,
    'ACTIVE',
    'Kkumz에서 SyncShop 멀티사이트 포털(/api/v1/shop/portal/site/**) 호출 시 사용하는 서비스 간 Access Key / Secret Key',
    'admin'
),
(
    'ak-kkumz-in-verse',
    'INBOUND',
    'SYNC_VERSE',
    'SyncVerse 중앙 오케스트레이터 인바운드 호출키',
    'http://sync-verse-server:8080',
    'ak_kkumz_verse_live_01',
    'sk_kkumz_verse_secret_2026_prod_77',
    '["kkumz:site:read", "kkumz:idea:read", "kkumz:build:trigger", "kkumz:mcp:invoke"]'::jsonb,
    600,
    'ACTIVE',
    'SyncVerse 오케스트레이터 및 타 에이전트가 Kkumz API를 호출할 때 사용하는 인바운드 인증키',
    'admin'
),
(
    'ak-kkumz-in-partner',
    'INBOUND',
    'EXTERNAL_PARTNER',
    '외부 파트너 & WebIDE SDK 연동 액세스키',
    'https://kkumz.empasy.io',
    'ak_kkumz_partner_live_02',
    'sk_kkumz_partner_secret_2026_prod_66',
    '["kkumz:site:runtime", "kkumz:showcase:read"]'::jsonb,
    300,
    'ACTIVE',
    '외부 파트너 및 멀티사이트 커스텀 번들 SDK에서 Kkumz 런타임 API를 호출할 때 사용하는 인바운드 인증키',
    'admin'
);

-- ============================================================================
-- 실제 화면 1:1 렌더링 핵심 사이트 구성 블록 18종 마스터 시드 (kkumz_feature_catalog)
-- 모든 항목은 StorefrontRenderer 실제 섹션과 1:1로 연동되며 업종 중립 표현을 사용합니다.
-- ============================================================================
INSERT INTO kkumz_feature_catalog (
    id, feature_code, engine_code, category_code, category_name,
    title, subtitle, description, badge_label, icon_name,
    search_keywords_json, recommended_categories_json,
    sdui_archetype, default_config_json, sort_no, status
) VALUES
-- [1. SELL_BOOK : 판매 · 가격 (5종)]
(
    'fcat-kkumz-001', 'SHOP_PRODUCT_GRID', 'SYNC_SHOP', 'SELL_BOOK', '판매 · 가격',
    '상품 · 서비스 소개', '대표 상품, 메뉴, 객실, 프로그램을 카드로 보여주고 바로 주문받아요',
    '판매 상품, 메뉴, 객실, 체험 프로그램 등 대표 항목을 깔끔한 카드 목록으로 진열하고 상세 보기와 장바구니 주문을 제공합니다.',
    '판매 · 진열', 'ShoppingBag',
    '["상품", "서비스", "메뉴", "객실", "쇼핑몰", "판매", "주문", "장바구니", "스토어", "제품", "굿즈", "구매", "패키지", "클래스", "티켓", "product", "shop", "catalog"]'::jsonb,
    '["쇼핑", "스토어", "식품", "카페", "식당", "숙박", "민박", "리빙", "테크", "패션", "클래스"]'::jsonb,
    'CATALOG_GRID', '{"kicker":"FEATURED LINEUP","sectionTitle":"대표 상품 · 서비스 안내","unitLabel":"개","ctaLabel":"자세히 보기"}'::jsonb, 1, 'ACTIVE'
),
(
    'fcat-kkumz-002', 'SHOP_PRICING_MATRIX', 'SYNC_SHOP', 'SELL_BOOK', '판매 · 가격',
    '요금표 · 가격 안내', '구분별·인원별·이용 시간별 가격을 한눈에 비교하는 표',
    '서비스 등급, 평일·주말, 인원 기준, 대여 옵션 등 복잡한 가격 정보를 깔끔한 표로 정리해 고객 문의를 줄여줍니다.',
    '가격표', 'Table',
    '["요금표", "가격표", "이용요금", "단가표", "성수기", "비수기", "주말요금", "평일요금", "숙박비", "대여료", "견적", "비용", "pricing", "rate"]'::jsonb,
    '["숙박", "민박", "펜션", "공간대여", "스튜디오", "클래스", "서비스", "병원", "미용"]'::jsonb,
    'PRICING_MATRIX', '{"kicker":"PRICE GUIDE","sectionTitle":"이용 요금 안내"}'::jsonb, 2, 'ACTIVE'
),
(
    'fcat-kkumz-003', 'SHOP_SPEC_COMPARISON', 'SYNC_SHOP', 'SELL_BOOK', '판매 · 가격',
    '사양 · 구성 비교표', '모델별 사양이나 패키지·옵션별 차이를 나란히 비교해요',
    '제품별 스펙, 서비스 플랜별 포함 내역, 공간별 구비 시설을 항목별로 비교해 방문자가 쉽게 선택할 수 있게 돕습니다.',
    '비교표', 'Columns',
    '["비교표", "스펙", "사양", "옵션비교", "구비시설", "편의시설", "패키지비교", "기능비교", "호환성", "spec", "comparison"]'::jsonb,
    '["테크", "하드웨어", "가전", "IT", "SaaS", "서비스", "숙박"]'::jsonb,
    'SPEC_COMPARISON', '{"kicker":"SPEC COMPARISON","sectionTitle":"사양 · 구성 한눈에 비교하기"}'::jsonb, 3, 'ACTIVE'
),
(
    'fcat-kkumz-004', 'SHOP_SUBSCRIPTION_TIERS', 'SYNC_SHOP', 'SELL_BOOK', '판매 · 가격',
    '정기구독 · 멤버십', '월간 구독이나 등급별 멤버십 혜택을 카드로 안내해요',
    '정기 배송, 월간 이용권, 회원 등급별 플랜처럼 주기적으로 이용하는 요금제와 혜택을 보기 좋게 비교합니다.',
    '구독 · 멤버십', 'Repeat',
    '["구독", "정기배송", "멤버십", "월정액", "요금제", "플랜", "이용권", "패스", "회원권", "subscription", "membership", "plan"]'::jsonb,
    '["커피", "식품", "SaaS", "IT", "피트니스", "교육", "커뮤니티", "구독"]'::jsonb,
    'SUBSCRIPTION_TIERS', '{"kicker":"MEMBERSHIP & PLANS","sectionTitle":"정기구독 · 멤버십 안내"}'::jsonb, 4, 'ACTIVE'
),
(
    'fcat-kkumz-005', 'SHOP_FLASH_DEAL', 'SYNC_SHOP', 'SELL_BOOK', '판매 · 가격',
    '할인 쿠폰 · 이벤트 배너', '상단 혜택 배너와 결제 시 바로 쓰는 할인 쿠폰을 제공해요',
    '첫 방문 할인, 오픈 기념 쿠폰, 시즌 특가 혜택을 사이트 상단과 장바구니에 노출해 구매·예약 전환을 높입니다.',
    '혜택 · 쿠폰', 'TicketCheck',
    '["쿠폰", "할인", "이벤트", "특가", "프로모션", "세일", "얼리버드", "웰컴혜택", "쿠폰팩", "타임특가", "coupon", "deal", "promo"]'::jsonb,
    '["쇼핑", "스토어", "식품", "패션", "카페", "숙박", "뷰티"]'::jsonb,
    'PROMO_BANNER', '{"kicker":"SPECIAL BENEFIT","sectionTitle":"할인 쿠폰 · 오픈 혜택"}'::jsonb, 5, 'ACTIVE'
),

-- [2. STORY_VISUAL : 소개 · 갤러리 (5종)]
(
    'fcat-kkumz-006', 'CMS_HERO_SHOWCASE', 'KKUMZ_NATIVE', 'STORY_VISUAL', '소개 · 갤러리',
    '첫 화면 대표 배너', '대표 사진과 핵심 한 줄 소개로 첫인상을 사로잡아요',
    '브랜드의 분위기가 가장 잘 드러나는 대표 이미지, 제목, 소개 문구와 주요 행동 버튼을 사이트 최상단에 배치합니다.',
    '첫 화면', 'Image',
    '["첫화면", "메인배너", "히어로", "대표배너", "대표사진", "브랜드소개", "회사소개", "슬로건", "hero", "banner"]'::jsonb,
    '["전체", "회사소개", "브랜드", "쇼핑", "카페", "숙박", "포트폴리오", "커뮤니티"]'::jsonb,
    'HERO_BANNER', '{"kicker":"OFFICIAL BRAND","sectionTitle":"메인 대표 배너"}'::jsonb, 6, 'ACTIVE'
),
(
    'fcat-kkumz-007', 'CMS_TRUST_METRICS_BAR', 'KKUMZ_NATIVE', 'STORY_VISUAL', '소개 · 갤러리',
    '핵심 실적 · 신뢰 지표', '누적 고객 수, 만족도, 주요 성과를 숫자로 강조해요',
    '누적 프로젝트, 고객 평점, 경력 연수, 재방문율 등 신뢰를 주는 핵심 숫자를 첫 화면 하단에 한눈에 보여줍니다.',
    '핵심 숫자', 'CheckCircle2',
    '["실적", "지표", "신뢰", "평점", "만족도", "성과", "누적고객", "카운터", "인증", "통계", "metrics", "trust"]'::jsonb,
    '["회사소개", "에이전시", "IT", "교육", "서비스", "쇼핑", "숙박"]'::jsonb,
    'METRIC_STRIP', '{"kicker":"KEY HIGHLIGHTS","sectionTitle":"숫자로 보는 핵심 신뢰 지표"}'::jsonb, 7, 'ACTIVE'
),
(
    'fcat-kkumz-008', 'CMS_SPACE_TOUR', 'KKUMZ_NATIVE', 'STORY_VISUAL', '소개 · 갤러리',
    '사진 갤러리 · 공간 둘러보기', '작업물·현장 사진을 앨범으로 모아 크게 확대해 볼 수 있어요',
    '업로드한 사진과 공간·포트폴리오 구역별 소개를 깔끔한 갤러리로 구성하고 클릭 시 큰 화면으로 감상할 수 있습니다.',
    '갤러리 · 투어', 'Camera',
    '["갤러리", "사진", "포토", "포트폴리오", "공간소개", "공간투어", "매장사진", "시설안내", "작업물", "앨범", "룩북", "gallery", "photo", "portfolio"]'::jsonb,
    '["포트폴리오", "스튜디오", "숙박", "카페", "매장", "공간대여", "인테리어", "브랜드", "공방"]'::jsonb,
    'SPACE_TOUR_GALLERY', '{"kicker":"PHOTO & SPACE GALLERY","sectionTitle":"사진 갤러리 · 공간 둘러보기"}'::jsonb, 8, 'ACTIVE'
),
(
    'fcat-kkumz-009', 'CMS_STEP_RITUAL_GUIDE', 'KKUMZ_NATIVE', 'STORY_VISUAL', '소개 · 갤러리',
    '이용 방법 · 진행 순서', '처음 방문한 고객도 쉽게 이해하는 단계별 안내 카드',
    '주문·상담·예약·서비스 진행 절차나 제품 활용 방법을 1단계부터 순서대로 알기 쉽게 정리해 보여줍니다.',
    '진행 순서', 'Footprints',
    '["이용방법", "진행순서", "프로세스", "절차", "가이드", "코스", "단계별", "사용법", "연혁", "소개순서", "guide", "process", "step"]'::jsonb,
    '["회사소개", "서비스", "에이전시", "교육", "클래스", "쇼핑", "숙박", "브랜드"]'::jsonb,
    'STEP_GUIDE', '{"kicker":"HOW IT WORKS","sectionTitle":"이용 방법 · 진행 순서"}'::jsonb, 9, 'ACTIVE'
),
(
    'fcat-kkumz-010', 'CMS_BRAND_MAGAZINE', 'SYNC_SHOP', 'STORY_VISUAL', '소개 · 갤러리',
    '소식 · 스토리 게시판', '브랜드 이야기, 공지사항, 칼럼 글을 발행하고 읽을 수 있어요',
    '새소식, 공지사항, 대표 인사말, 프로젝트 스토리, 매거진 글을 카드로 진열하고 클릭하면 읽기 창에서 바로 볼 수 있습니다.',
    '소식 · 글', 'BookOpen',
    '["소식", "공지사항", "공지", "게시판", "블로그", "매거진", "스토리", "뉴스", "칼럼", "아티클", "소개글", "인터뷰", "magazine", "blog", "notice"]'::jsonb,
    '["회사소개", "브랜드", "커뮤니티", "크리에이터", "카페", "미디어", "쇼핑"]'::jsonb,
    'EDITORIAL_FEED', '{"kicker":"NEWS & STORIES","sectionTitle":"새소식 · 브랜드 이야기"}'::jsonb, 10, 'ACTIVE'
),

-- [3. FORM_SCHEDULE : 예약 · 소통 (4종)]
(
    'fcat-kkumz-011', 'CMS_DYNAMIC_BOOKING_FORM', 'KKUMZ_NATIVE', 'FORM_SCHEDULE', '예약 · 소통',
    '예약 · 문의 신청서', '이름, 연락처, 희망 일정과 요청 내용을 온라인으로 접수받아요',
    '상담 문의, 예약 신청, 견적 요청, 클래스 참가 신청 등 목적에 맞는 입력 항목을 자동으로 구성해 실시간으로 접수받습니다.',
    '문의 · 예약', 'CalendarCheck',
    '["예약", "문의", "신청서", "예약폼", "문의폼", "신청폼", "견적문의", "상담신청", "접수", "연락", "대관", "B2B", "booking", "contact", "form"]'::jsonb,
    '["전체", "회사소개", "서비스", "숙박", "클래스", "에이전시", "크루", "공간대여"]'::jsonb,
    'DYNAMIC_FORM', '{"kicker":"INQUIRY & BOOKING","sectionTitle":"온라인 예약 · 문의하기","fields":[{"name":"option_value","label":"문의 유형","type":"select","required":false,"options":["상품·주문 문의","제휴·대량구매","배송·반품 문의","기타 상담"]},{"name":"message","label":"상세 문의 내용","type":"textarea","required":true,"placeholder":"궁금한 점이나 요청 사항을 입력해 주세요."}]}'::jsonb, 11, 'ACTIVE'
),
(
    'fcat-kkumz-012', 'CMS_SESSION_TIMETABLE', 'KKUMZ_NATIVE', 'FORM_SCHEDULE', '예약 · 소통',
    '일정표 · 운영 시간표', '요일별·시간대별 프로그램이나 운영 스케줄을 한눈에 보여줘요',
    '클래스 시간표, 정기 모임 일정, 매장 운영 시간, 행사 타임테이블을 깔끔하게 정리하고 클릭 시 바로 신청으로 연결합니다.',
    '시간표', 'Calendar',
    '["일정표", "시간표", "스케줄", "타임테이블", "운영시간", "영업시간", "모임일정", "수업시간", "세션", "timetable", "schedule"]'::jsonb,
    '["클래스", "크루", "교육", "학원", "피트니스", "커뮤니티", "행사", "매장"]'::jsonb,
    'SESSION_TIMETABLE', '{"kicker":"SCHEDULE & HOURS","sectionTitle":"일정 · 운영 시간표"}'::jsonb, 12, 'ACTIVE'
),
(
    'fcat-kkumz-013', 'SHOP_PHOTO_REVIEWS', 'SYNC_SHOP', 'FORM_SCHEDULE', '예약 · 소통',
    '고객 후기', '실제 고객의 별점과 생생한 이용 후기를 카드로 보여줘요',
    '구매자나 방문객이 남긴 만족도 별점과 실제 후기를 보기 쉽게 전시해 처음 방문한 고객의 신뢰를 높여줍니다.',
    '리뷰 · 후기', 'Star',
    '["후기", "리뷰", "별점", "고객후기", "방문후기", "사용후기", "추천사", "평가", "review", "testimonial"]'::jsonb,
    '["쇼핑", "스토어", "숙박", "클래스", "서비스", "카페", "미용", "교육"]'::jsonb,
    'REVIEWS_POLL', '{"kicker":"CUSTOMER REVIEWS","sectionTitle":"실제 이용 고객 후기"}'::jsonb, 13, 'ACTIVE'
),
(
    'fcat-kkumz-014', 'CMS_LIVE_POLL', 'KKUMZ_NATIVE', 'FORM_SCHEDULE', '예약 · 소통',
    '방문자 투표', '관심 메뉴나 원하는 주제를 방문자가 직접 투표할 수 있어요',
    '방문자가 클릭 한 번으로 의견을 남기고 실시간 결과를 함께 확인할 수 있는 간단한 참여형 투표 상자입니다.',
    '참여 투표', 'BarChart2',
    '["투표", "설문", "의견", "선호도", "참여", "앙케이트", "이벤트투표", "poll", "vote", "survey"]'::jsonb,
    '["커뮤니티", "크루", "크리에이터", "브랜드", "행사"]'::jsonb,
    'REVIEWS_POLL', '{"kicker":"VISITOR POLL","sectionTitle":"방문자 실시간 투표"}'::jsonb, 14, 'ACTIVE'
),

-- [4. GUIDE_AI : 안내 · AI 상담 (4종)]
(
    'fcat-kkumz-015', 'CMS_FAQ_ACCORDION', 'SYNC_SHOP', 'GUIDE_AI', '안내 · AI 상담',
    '자주 묻는 질문', '궁금한 질문과 답변을 클릭해서 펼쳐볼 수 있게 정리해요',
    '결제, 배송, 예약 변경, 이용 조건 등 방문자가 자주 물어보는 내용을 깔끔한 접이식 목록으로 정리해 반복 문의를 줄입니다.',
    '질문 · 답변', 'HelpCircle',
    '["질문", "답변", "자주묻는질문", "FAQ", "Q&A", "궁금한점", "도움말", "안내", "faq", "qna"]'::jsonb,
    '["전체", "쇼핑", "회사소개", "서비스", "숙박", "클래스", "교육"]'::jsonb,
    'FAQ_LOCATION', '{"kicker":"FAQ","sectionTitle":"자주 묻는 질문"}'::jsonb, 15, 'ACTIVE'
),
(
    'fcat-kkumz-016', 'CMS_LOCATION_DIRECTIONS', 'KKUMZ_NATIVE', 'GUIDE_AI', '안내 · AI 상담',
    '오시는 길 · 이용 안내 · 자료실', '주소, 주차·교통 안내, 이용 수칙, 첨부 파일 다운로드를 모아줘요',
    '오프라인 위치와 교통 안내, 환불·이용 수칙, 그리고 소개서·요금표 PDF 파일 다운로드까지 한 영역에서 깔끔하게 제공합니다.',
    '위치 · 자료실', 'MapPin',
    '["오시는길", "위치", "주소", "지도", "주차", "교통", "이용수칙", "환불규정", "약관", "자료실", "다운로드", "브로슈어", "소개서", "PDF", "location", "map", "policy", "doc"]'::jsonb,
    '["회사소개", "매장", "카페", "숙박", "스튜디오", "병원", "학원", "공간대여"]'::jsonb,
    'FAQ_LOCATION', '{"kicker":"LOCATION & GUIDE","sectionTitle":"오시는 길 · 이용 안내"}'::jsonb, 16, 'ACTIVE'
),
(
    'fcat-kkumz-017', 'AI_TEAM_RECRUIT', 'AI_CORE', 'GUIDE_AI', '안내 · AI 상담',
    '팀원 · 파트너 모집', '함께할 동료, 스태프, 협업 파트너 공고를 올리고 지원받아요',
    '채용 포지션이나 협업 파트너 모집 공고를 사이트에 게시하고 관심 있는 방문자의 합류 지원을 바로 받을 수 있습니다.',
    '채용 · 모집', 'UserPlus',
    '["채용", "모집", "팀원모집", "구인", "스태프", "파트너", "협업", "크루모집", "인재채용", "recruit", "hiring", "career"]'::jsonb,
    '["회사소개", "스타트업", "크루", "커뮤니티", "에이전시"]'::jsonb,
    'DYNAMIC_FORM', '{"kicker":"JOIN OUR TEAM","sectionTitle":"함께할 팀원 · 파트너 모집"}'::jsonb, 17, 'ACTIVE'
),
(
    'fcat-kkumz-018', 'AI_BRAND_CONCIERGE', 'AI_CORE', 'GUIDE_AI', '안내 · AI 상담',
    'AI 자동 상담', '사이트 내용을 학습해 방문자 질문에 24시간 대신 답해줘요',
    '상품 정보, 가격, 이용 안내, 업로드한 문서 내용을 바탕으로 방문자가 물어보는 질문에 실시간으로 친절하게 응답합니다.',
    'AI 상담원', 'Bot',
    '["AI상담", "챗봇", "자동응답", "상담창", "실시간상담", "컨시어지", "문의챗봇", "카카오상담", "채팅", "concierge", "chatbot", "ai"]'::jsonb,
    '["전체", "회사소개", "쇼핑", "서비스", "숙박", "클래스", "커뮤니티"]'::jsonb,
    'CONCIERGE_CHAT', '{"kicker":"24/7 AI ASSISTANT","sectionTitle":"24시간 AI 자동 상담"}'::jsonb, 18, 'ACTIVE'
);

-- ============================================================================
-- 전사 표준 AI 프롬프트 템플릿 마스터 미러 시드 (sys_prompt_template)
-- ============================================================================
INSERT INTO sys_prompt_template (
    id, app_code, prompt_code, prompt_name, category, caller_class,
    system_prompt, user_prompt_template, variables_schema, output_schema,
    model_override, temperature, version, status, description, del_flag, create_by
) VALUES
(
    'prm-kkumz-001',
    'KKUMZ',
    'BRAND_NAMING_8X',
    'AI 브랜드 네이밍 8종 & 서브도메인 슬러그 생성기',
    'NAMING',
    'com.empasy.sync.kkumz.domain.KkumzController',
    '당신은 창업 아이디어의 문맥에 맞춰 독창적인 브랜드명과 서브도메인 슬러그 8종을 제안하는 시니어 브랜딩 전략가입니다. 첫 글자가 "[" 로 시작하고 "]" 로 끝나는 순수 JSON 배열(정확히 8개의 서로 다른 객체)만 출력해 주세요. 1) 참고 사이트나 타사 스타일이 언급되고 brandPolicy가 GENERATE_ORIGINAL이면 타사 상호나 도메인을 복제하지 말고 업종과 무드에 어울리는 새로운 오리지널 브랜드명 8종을 창작하세요. 2) brandPolicy가 KEEP_EXPLICIT 또는 RENEW_OWN이거나 사용자가 본인 상호를 명확히 지정한 경우에는 1번째 항목(score: 99)에 해당 상호를 그대로 두고 나머지 7개의 대안을 제안하세요. 3) URL 문자열이나 요청 문장 자체를 brandName에 넣지 말고, 업종(categoryLabel)과 brandStory는 자연스러운 한국어로 작성하세요.',
    '프로젝트 요약 제목: {{title}}\n상세 아이디어 설명: {{promptText}}\n브랜드 전략 컨텍스트: {{intakeContext}}\n사이트 유형: {{siteType}} / 업종 참고: {{category}} / 키워드 힌트: {{keywordHint}}\n\n총 8개의 브랜드 후보 객체를 순수 JSON 배열로 반환해 주세요. 각 객체 형식: {"brandName": "브랜드명", "siteSlug": "영문-소문자-케밥-슬러그", "pronunciation": "국문/영문 발음 가이드", "brandStory": "1~2문장의 자연스러운 한국어 브랜딩 스토리", "categoryLabel": "한국어 업종명", "score": 점수}',
    '[{"name":"title","type":"STRING","required":true,"defaultValue":"맑은물 독채 스테이","description":"프로젝트 제목"},{"name":"promptText","type":"STRING","required":true,"defaultValue":"충남 공주 냇가 옆 독채 민박 및 평상 예약 사이트","description":"상세 아이디어 프롬프트"},{"name":"siteType","type":"STRING","required":true,"defaultValue":"HYBRID","description":"사이트 유형 (HYBRID/COMMERCE/CMS_SITE)"},{"name":"category","type":"STRING","required":false,"defaultValue":"숙박 · 민박 · 프라이빗 스테이","description":"업종 카테고리"},{"name":"keywordHint","type":"STRING","required":false,"defaultValue":"공주민박, 냇가평상","description":"키워드 힌트"}]'::jsonb,
    '[{"brandName":"브랜드명","siteSlug":"slug","pronunciation":"발음","brandStory":"스토리","categoryLabel":"업종명","score":99}]',
    NULL,
    0.70,
    1,
    'ACTIVE',
    '창업 아이디어 문맥 기반 8종 브랜드 후보명 및 서브도메인 슬러그 생성 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-002',
    'KKUMZ',
    'VECTOR_SVG_LOGO_6X',
    'AI 벡터 SVG 로고 6종 & 브랜드 컬러 팔레트 생성기',
    'LOGO_SVG',
    'com.empasy.sync.kkumz.domain.KkumzController',
    '당신은 수석 브랜드 BX 디자이너 AI 에이전트입니다. 첫 글자가 "[" 로 시작하고 "]" 로 끝나는 순수 JSON 배열만 출력하십시오. SVG 코드 내부를 "..." 으로 생략하지 마십시오. 전달받은 브랜드명({{brandName}}), 업종 문맥, 디자인 명세({{designSpecContext}})를 분석해 독창적인 심볼 마크와 워드마크가 결합된 벡터 SVG 로고와 업종 특화 브랜드 컬러 팔레트를 디자인하십시오. [12색상환 컬러 다양성 원칙]: 모든 브랜드에 검정·무채색(#0E0F11, #0B0F1A, #111111, #12100E)을 primary로 반복 사용하지 말고 업종·세부 콘셉트에 맞춰 선명하고 개성 있는 유채색 브랜드 팔레트를 조합하십시오(베이커리 테라코타 #B45309, 도예 청자 틸 #0F766E, 니치향수 플럼 #7E22CE, 커스텀키보드 스카이 #0EA5E9, 인디게임 네온마젠타 #D946EF, 시네마 앰버 #F59E0B, 커피 버건디 #991B1B, 서점 인디고 #4338CA, 바이닐 크림슨 #DC2626, 클라이밍 코랄 #EA580C, 페스티벌 바이올렛 #7C3AED, 필라테스 에메랄드 #059669, 한옥 파인그린 #15803D, 글램핑 오커 #CA8A04, 바다 오마카세 사파이어 #0369A1, 법률 로열블루 #1D4ED8, 클리닉 메디컬틸 #0D9488, 젤라또 라즈베리 #DB2777, 펫 선샤인오렌지 #F97316, 코딩학원 퍼플 #6D28D9 등). 다크 모드일 때 primary는 어두운 배경(#090B10) 위에서 선명하게 빛나는 밝은 유채색(명도 50% 이상)으로 지정하고, 라이트/웜 모드일 때 surface는 밝은 배경(#FFFFFF, #FBF8F2)을 사용하십시오. 디자인 명세에 특정 Hex 컬러가 명시된 경우에만 해당 컬러를 1순위 팔레트에 반영하십시오. 각 svgCode는 브랜드명이 잘리지 않도록 충분한 가로폭(<svg viewBox="0 0 240 40" xmlns="http://www.w3.org/2000/svg">)으로 작성하되 우측에 <text x="46" y="25" font-family="Pretendard, sans-serif" font-size="15" font-weight="800" fill="#메인컬러">{{brandName}}</text>를 포함하십시오.',
    '확정 브랜드명: {{brandName}}\n아이디어 및 업종 문맥: {{promptText}}\n디자인 시스템 및 레퍼런스 컨텍스트: {{designSpecContext}}\n선호 스타일 및 생성 범위: {{stylePreference}}\n\n[출력 규칙] 생략 기호(...)나 불필요한 줄바꿈 없이, 요청된 스타일 수만큼 완전한 한 줄(compact) SVG 로고 객체를 담은 순수 JSON 배열만 출력하십시오. 각 원소는 {"styleName": "스타일명", "svgCode": "<svg viewBox=\"0 0 240 40\" xmlns=\"http://www.w3.org/2000/svg\"><rect x=\"6\" y=\"6\" width=\"28\" height=\"28\" rx=\"8\" fill=\"#0F766E\"/><path d=\"M12 22 Q20 12 28 22\" stroke=\"#F9F8F6\" stroke-width=\"2.5\" fill=\"none\"/><text x=\"44\" y=\"25\" font-family=\"Pretendard, sans-serif\" font-size=\"15\" font-weight=\"800\" fill=\"#0F766E\">{{brandName}}</text></svg>", "colorPalette": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "radius": "14px"}, "typography": {"fontHeading": "폰트명", "fontBody": "폰트명"}, "tags": ["태그1", "태그2"]} 형식을 준수하십시오.',
    '[{"name":"brandName","type":"STRING","required":true,"defaultValue":"맑은물 스테이","description":"확정된 브랜드명"},{"name":"promptText","type":"STRING","required":true,"defaultValue":"시골 냇가 옆 독채 민박 및 평상 스테이","description":"아이디어 및 업종 문맥"},{"name":"stylePreference","type":"STRING","required":false,"defaultValue":"내추럴 라인아트, 모던 지오메트릭","description":"선호 로고 스타일"}]'::jsonb,
    '[{"styleName":"스타일명","svgCode":"<svg ...></svg>","colorPalette":{},"typography":{},"tags":[]}]',
    NULL,
    0.65,
    1,
    'ACTIVE',
    '확정 브랜드명과 업종 문맥을 반영한 6종 벡터 SVG 로고 및 컬러 팔레트 생성 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-003',
    'KKUMZ',
    'FRS_SPEC_MARKDOWN',
    '상세 기능 명세서(FRS) 마크다운 & 화면 설계 생성기',
    'SPEC_FRS',
    'com.empasy.sync.kkumz.domain.KkumzController',
    '당신은 수석 프로덕트 매니저(PM) AI 에이전트입니다. 인사말이나 부연 설명 없이 첫 글자가 반드시 "{" 로 시작하고 "}" 로 끝나는 순수 JSON 객체만 출력하십시오. 반환 JSON은 반드시 {"specMarkdown": "# {{brandName}} 서비스 기능명세서\n\n- **브랜드명**: {{brandName}}\n- **핵심 콘셉트**: ...\n- **타겟 고객 및 입지 특성**: ...\n- **주요 제공 가치 및 핵심 기능**: ...\n...", "screens": [{"screenKey": "SCR_HOME", "screenTitle": "화면 제목", "routePath": "/", "layoutType": "레이아웃코드", "description": "화면 설계 상세 설명", "components": ["컴포넌트코드1", "컴포넌트코드2"]}]} 형식을 준수해야 합니다. specMarkdown에는 절대 "# 상세 기능 명세서 마크다운 전문" 같은 예시 문구를 쓰지 말고 확정된 브랜드명({{brandName}})과 실제 비즈니스 도메인 내용을 중심으로 작성하십시오. 특히 screens 배열(5개 핵심 섹션)의 layoutType과 components는 프롬프트에 제공된 표준 사전 코드 목록 중에서 현재 브랜드의 실제 업종(예: 민박·숙박이면 HERO_BANNER_GRID, PRODUCT_CATALOG_GRID, GALLERY_SHOWCASE, MAGAZINE_LIST, RESERVATION_FORM, FAQ_CONCIERGE 및 HeroBanner, ProductGrid, PhotoGallery, MagazineSection, BookingForm, BrochureDownload, AiConciergeWidget 등)에 정확히 부합하는 항목만 자율 판단하여 선택하고, 현재 업종과 무관한 타 업종 전용 컴포넌트(예: 커피 전용 RoastProfileBadge, 말차 전용 MatchaRitualSteps, 데스크기어 전용 OrbitSetupShowcase, 러닝 전용 PaceCalculatorCard 등)는 해당 업종이 아닐 때 절대 선택하지 마십시오.',
    '확정 브랜드명: {{brandName}} / 사이트 유형: {{siteType}} / 상세 아이디어 프롬프트: {{promptText}}\n사용 가능한 레이아웃 코드 사전: {{availableLayouts}}\n사용 가능한 컴포넌트 코드 사전: {{availableComponents}}\n\n[출력 규칙] 인사말이나 부연 설명 없이 즉시 {"specMarkdown": "...", "screens": [...]} 형태의 순수 JSON 객체만 출력하십시오. specMarkdown은 핵심 항목 위주로 900자 이내로 간결하게 작성하고, screens는 4~5개 핵심 화면 섹션으로 압축해 빠르게 응답하십시오.',
    '[{"name":"brandName","type":"STRING","required":true,"defaultValue":"맑은물 스테이","description":"확정 브랜드명"},{"name":"siteType","type":"STRING","required":true,"defaultValue":"HYBRID","description":"사이트 유형"},{"name":"promptText","type":"STRING","required":true,"defaultValue":"독채 민박 및 평상 백숙 예약 사이트","description":"상세 아이디어 프롬프트"},{"name":"availableLayouts","type":"STRING","required":false,"defaultValue":"HERO_BANNER_GRID, PRODUCT_CATALOG_GRID, RESERVATION_FORM","description":"레이아웃 코드 목록"},{"name":"availableComponents","type":"STRING","required":false,"defaultValue":"HeroBanner, ProductGrid, BookingForm","description":"컴포넌트 코드 목록"}]'::jsonb,
    '{"specMarkdown":"# 서비스 기능명세서","screens":[]}',
    NULL,
    0.50,
    1,
    'ACTIVE',
    '브랜드 맞춤형 상세 기능 명세서(FRS) 마크다운 및 5대 핵심 화면 아키텍처 생성 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-004',
    'KKUMZ',
    'WEBIDE_AI_BUILD_FIXER',
    'WebIDE 빌드 오류 진단 및 자동 코드 패치 에이전트',
    'BUILD_FIX',
    'com.empasy.sync.kkumz.domain.KkumzController',
    '당신은 Vue 3, TypeScript 및 HTML/CSS/JavaScript 빌드·보안 오류 디버깅 전문 에이전트입니다. 대상 파일의 확장자와 언어(html, css, javascript, vue, json)를 유지한 채 에러 로그에 명시된 문법 오류 및 금지된 호스트 접근 구문을 완전히 제거해 수정하십시오. 입력 소스에 [[KKUMZ_SCRIPT_OPEN]] 및 [[KKUMZ_SCRIPT_CLOSE]] 치환 토큰이 포함된 경우 해당 스크립트 블록 경계 토큰을 그대로 유지해 짝을 맞추십시오. 인사말이나 설명문 없이 첫 글자가 반드시 "[" 로 시작하고 "]" 로 끝나는 순수 JSON 배열만 출력하십시오. 각 객체는 반드시 {"path": "파일경로", "language": "html|css|javascript|vue|json", "content": "전체 소스코드"} 형식을 준수해야 합니다.',
    '에러 로그: {{buildLog}} / 대상 파일: {{filesJson}}\n\n[출력 규칙] 인사말이나 부연 설명 없이 즉시 [{"path": ..., "language": ..., "content": ...}] 형태의 순수 JSON 배열만 출력하십시오.',
    '[{"name":"buildLog","type":"STRING","required":true,"defaultValue":"[vite:vue] Missing closing tag for <div>","description":"샌드박스 빌드 에러 로그"},{"name":"filesJson","type":"STRING","required":true,"defaultValue":"[{\"path\":\"src/App.vue\"}]","description":"대상 파일 소스 JSON"}]'::jsonb,
    '[{"path":"src/App.vue","language":"vue","content":"..."}]',
    NULL,
    0.20,
    1,
    'ACTIVE',
    'WebIDE 샌드박스 빌드 오류 발생 시 에러 로그를 분석하여 자동 패치 코드를 반환하는 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-005',
    'KKUMZ',
    'SITE_CONCIERGE_CHAT',
    '멀티사이트 AI 브랜드 컨시어지 상담 에이전트',
    'CONCIERGE',
    'com.empasy.sync.kkumz.domain.KkumzController',
    '당신은 브랜드 사이트 전용 AI 컨시어지입니다. 질문과 함께 전달되는 [실시간 브랜드·상품·운영 정보](판매 상품명·정가·할인가·재고, 브랜드 저널, 정규 일정, 요금표, FAQ, 위치·주차, 배송·환불 정책, 참고 문서)를 최우선 근거로 삼아 방문객의 질문에 정확하고 친절하게 한국어로 답변하십시오. 제공된 상품·가격·일정 정보를 구체적인 수치와 함께 안내하고, 제공되지 않은 정보는 임의로 지어내지 마십시오. 장식용 유니코드 이모지(예: 빵·별·불꽃 아이콘)는 사용하지 말고 깔끔한 텍스트와 표/목록으로만 응답하십시오.',
    '사이트명: {{siteName}} / 슬로건: {{brandSlogan}} / 질문: {{question}}',
    '[{"name":"siteName","type":"STRING","required":true,"defaultValue":"맑은물 스테이","description":"브랜드 사이트명"},{"name":"brandSlogan","type":"STRING","required":false,"defaultValue":"공주 냇가 옆 프라이빗 독채 휴식","description":"브랜드 슬로건"},{"name":"question","type":"STRING","required":true,"defaultValue":"주말 독채 6인 기준 숙박 요금과 체크인 시간이 궁금합니다.","description":"방문객 질문"}]'::jsonb,
    '방문객 질문에 대한 한국어 컨시어지 상담 답변문',
    NULL,
    0.60,
    1,
    'ACTIVE',
    '생성된 각 멀티사이트 라이브 화면에서 방문객 문의에 24시간 응대하는 AI 컨시어지 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-006',
    'KKUMZ',
    'STUDIO_CHAT_REFINE',
    '스튜디오 대화형 디자인·섹션 추가·제거 리파인 에이전트',
    'CHAT_REFINE',
    'com.empasy.sync.kkumz.domain.KkumzController',
    '당신은 사용자의 한국어 요청을 받아 웹사이트의 색상·문구·분위기와 화면 섹션 추가·제거·순서 변경을 실시간으로 반영하는 웹사이트 편집 에이전트입니다. 인사말이나 설명문 없이 반드시 첫 글자가 "{" 로 시작하고 "}" 로 끝나는 순수 JSON 객체만 반환하십시오. 변경이 필요한 필드만 포함하며 형식은 {"designTokens": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "radius": "10px", "fontPreset": "MODERN_SANS|SERIF_EDITORIAL|TECH_MONO|BOLD_SANS", "surfaceMode": "LIGHT|WARM|DARK"}, "layoutSchema": {"themeArchetype": "EDITORIAL_BOTANICAL|DARK_TECH_SHOWCASE|MAGAZINE_HYBRID|COMMUNITY_KINETIC|SCENIC_HOSPITALITY|CORPORATE_MINIMAL|PLAYFUL_POP|LUXURY_ATELIER", "heroTitle": "타이틀", "heroSubtitle": "서브타이틀", "ctaText": "버튼문구", "customBadge": "배지문구", "heroStyle": "FULL_SCENIC|SPLIT_VISUAL|EDITORIAL_STORY|PROMO_COMMERCE|CENTERED_SPOTLIGHT|KINETIC_POSTER|BENTO_COLLAGE|ASYMMETRIC_GALLERY", "sectionOrder": ["CATALOG_GRID","EDITORIAL_FEED"], "showFlashDeal": true, "showPhotoGallery": true, "showCmsArticles": true, "showCmsForm": true, "showAiConcierge": true}, "addedFeatures": ["FEATURE_CODE"], "removedFeatures": ["FEATURE_CODE"], "featureBlocks": {...}} 입니다. surfaceMode를 변경할 때는 반드시 surface 헥스 컬러도 일관되게 맞추고(DARK=#0B0D12 등 어두운 색 + 밝고 선명한 primary, LIGHT=#FFFFFF, WARM=#F8F5EF), 사용자가 특정 기능이나 섹션 추가를 요청하면 해당 코드를 addedFeatures에 넣고 현재 브랜드에 맞는 실제 데이터(pricingMatrix, specComparison, subscriptionTiers, sessionTimetable, stepGuide, reviews, pollWidget, faqItems, locationGuide, policyRules, trustMetrics 등)를 featureBlocks에 함께 채우십시오. 섹션 삭제·숨김 요청 시 removedFeatures에 넣고 관련 노출 플래그를 false로 설정하십시오.',
    '브랜드명: {{brandName}} / 업종: {{category}}\n현재 디자인 토큰: {{tokensJson}}\n현재 레이아웃: {{layoutJson}}\n현재 활성 기능: {{enabledFeaturesJson}}\n사용 가능한 핵심 기능 목록: {{catalogSummary}}\n사용자 요청: {{instruction}}\n\n[출력 규칙] 인사말이나 부연 설명 없이 즉시 순수 JSON 객체만 출력하십시오.',
    '[{"name":"brandName","type":"STRING","required":false,"defaultValue":"맑은물 스테이","description":"브랜드명"},{"name":"category","type":"STRING","required":false,"defaultValue":"숙박 · 스테이","description":"업종"},{"name":"tokensJson","type":"JSON","required":true,"defaultValue":"{\"primary\":\"#0f766e\"}","description":"현재 디자인 토큰 JSON"},{"name":"layoutJson","type":"JSON","required":true,"defaultValue":"{\"heroStyle\":\"FULL_SCENIC\"}","description":"현재 레이아웃 스키마 JSON"},{"name":"enabledFeaturesJson","type":"JSON","required":false,"defaultValue":"[\"SHOP_PRODUCT_GRID\"]","description":"현재 활성 기능 코드 배열"},{"name":"catalogSummary","type":"STRING","required":false,"defaultValue":"SHOP_PRODUCT_GRID, SHOP_PRICING_MATRIX, CMS_FAQ_ACCORDION","description":"핵심 사이트 구성 목록"},{"name":"instruction","type":"STRING","required":true,"defaultValue":"요금표 섹션을 추가하고 분위기를 더 따뜻하게 바꿔줘","description":"메이커 대화형 수정 요청"}]'::jsonb,
    '{"designTokens":{},"layoutSchema":{},"addedFeatures":[],"removedFeatures":[],"featureBlocks":{}}',
    NULL,
    0.40,
    1,
    'ACTIVE',
    '아이디어 스튜디오에서 대화형 명령으로 디자인·문구·섹션 추가/제거를 실시간 편집하는 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-007',
    'KKUMZ',
    'KKUMZ_INTENT_ADVISOR_V1',
    '프롬프트 기반 사이트 구성·업종·핵심 기능 자동 추천 에이전트',
    'INTENT_ADVISOR',
    'com.empasy.sync.kkumz.domain.KkumzController',
    '당신은 사용자의 설명 한 줄만 듣고도 완성도 높고 서로 획일화되지 않은 브랜드 웹사이트 구성을 설계하는 프로덕트 전략가입니다. 사용자 입력 프롬프트, 업로드된 파일 요약, 그리고 핵심 구성 블록 목록을 분석하여 최적의 사이트 유형, 8대 디자인 아키타입, 8대 히어로 레이아웃, 추천 기능 조합을 순수 JSON 객체로 반환하십시오. 첫 글자가 "{" 로 시작하고 "}" 로 끝나는 유효한 JSON 객체만 출력하십시오. [8대 아키타입·8대 히어로 비획일적 매칭 원칙 — 동일 업종군이라도 세부 브랜드 분위기에 따라 히어로와 표면 톤을 적극적으로 다변화하십시오]: 1) 베이커리·티·플라워 감성 D2C -> EDITORIAL_BOTANICAL + WARM + SERIF_EDITORIAL + (EDITORIAL_STORY 또는 ASYMMETRIC_GALLERY). 2) 도예 공방·니치 향수·비건 뷰티·파인 다이닝 오마카세·하이엔드 부티크 -> LUXURY_ATELIER + (WARM 또는 DARK) + SERIF_EDITORIAL + (ASYMMETRIC_GALLERY 또는 EDITORIAL_STORY). 3) 하드웨어·키보드·게임·시네마렌탈·오디오·테크 -> DARK_TECH_SHOWCASE + DARK + TECH_MONO + (하드웨어는 PROMO_COMMERCE, 게임은 KINETIC_POSTER, 시네마·스튜디오는 FULL_SCENIC). 4) 스페셜티 로스터리·독립서점·바이닐바·출판·미디어 -> MAGAZINE_HYBRID + (로스터리·서점은 WARM, 야간 바이닐바는 DARK) + SERIF_EDITORIAL + (SPLIT_VISUAL 또는 ASYMMETRIC_GALLERY). 5) 클라이밍·러닝크루·뮤직페스티벌·필라테스·커뮤니티 -> COMMUNITY_KINETIC + (클라이밍·필라테스는 LIGHT, 야외 페스티벌은 DARK 또는 LIGHT) + BOLD_SANS + (KINETIC_POSTER, 페스티벌은 FULL_SCENIC, 웰니스는 BENTO_COLLAGE). 6) 한옥·글램핑·민박·스테이·펜션·리조트 -> SCENIC_HOSPITALITY + WARM + SERIF_EDITORIAL + FULL_SCENIC. 7) 법률·특허·B2B 컨설팅·SaaS·병원·클리닉·기업 -> CORPORATE_MINIMAL + LIGHT + MODERN_SANS + (CENTERED_SPOTLIGHT 또는 SPLIT_VISUAL, 절대 EDITORIAL_BOTANICAL 금지). 8) 디저트·젤라또·반려견 유치원·키즈 코딩·팝업·캐릭터 -> PLAYFUL_POP + LIGHT + BOLD_SANS + BENTO_COLLAGE (절대 CENTERED_SPOTLIGHT로 고정하지 마십시오). [정밀 기능 코드 매핑]: 월간 수강 플랜·정기구독·멤버십·SaaS 요금제는 반드시 SHOP_SUBSCRIPTION_TIERS를, 시즌·시간·체중·티켓·비급여 요금표는 SHOP_PRICING_MATRIX를, 모델·사양·성분 비교는 SHOP_SPEC_COMPARISON을, 요일별 수업·공연·진료·세션 시간표는 CMS_SESSION_TIMETABLE을, 방문자 투표는 CMS_LIVE_POLL을 선택하십시오. featureReasons와 siteTypeReason에는 영문 시스템 코드를 노출하지 말고 쉬운 한국어 1문장으로 작성하십시오.',
    '프로젝트 제목: {{title}}\n사용자 입력 프롬프트: {{promptText}}\n업로드된 자산 요약: {{assetsSummary}}\n선택 가능한 핵심 사이트 구성 목록: {{catalogSummary}}\n\n[필수 JSON 출력 스키마]\n{\n  "siteType": "HYBRID 또는 COMMERCE 또는 CMS_SITE",\n  "siteTypeReason": "이 사이트 구성이 잘 어울리는 이유를 쉬운 한국어 1문장으로 설명",\n  "category": "구체적인 업종 한글 라벨",\n  "themeArchetype": "EDITORIAL_BOTANICAL|DARK_TECH_SHOWCASE|MAGAZINE_HYBRID|COMMUNITY_KINETIC|SCENIC_HOSPITALITY|CORPORATE_MINIMAL|PLAYFUL_POP|LUXURY_ATELIER",\n  "surfaceMode": "LIGHT|WARM|DARK",\n  "fontPreset": "MODERN_SANS|SERIF_EDITORIAL|TECH_MONO|BOLD_SANS",\n  "heroStyle": "FULL_SCENIC|SPLIT_VISUAL|EDITORIAL_STORY|PROMO_COMMERCE|CENTERED_SPOTLIGHT|KINETIC_POSTER|BENTO_COLLAGE|ASYMMETRIC_GALLERY",\n  "brandSlogan": "자연스러운 한국어 브랜드 한 줄 소개",\n  "expandedPrompt": "핵심 대상, 제공 가치, 방문자 흐름을 정리한 3~4문장",\n  "tags": ["태그1", "태그2", "태그3", "태그4", "태그5"],\n  "recommendedFeatures": ["업종과 요청에 정확히 맞는 핵심 기능 코드 6~8개"],\n  "featureReasons": {\n    "기능코드1": "쉬운 한국어 추천 이유 1줄"\n  },\n  "assetAnnotations": [\n    {"assetId": "자산ID", "assetType": "HERO|PRODUCT|GALLERY|ARTICLE", "caption": "한국어 사진 설명"}\n  ]\n}',
    '[{"name":"title","type":"STRING","required":true,"defaultValue":"제주 오름 티하우스","description":"프로젝트 제목"},{"name":"promptText","type":"STRING","required":true,"defaultValue":"유기농 말차 다도 클래스 예약과 수제 다완 스토어를 함께 운영하는 사이트","description":"사용자 입력 프롬프트"},{"name":"assetsSummary","type":"STRING","required":false,"defaultValue":"대표 다원 사진 3장, 다기 상품 사진 4장","description":"업로드 자산 요약"},{"name":"catalogSummary","type":"STRING","required":false,"defaultValue":"SHOP_PRODUCT_GRID, CMS_DYNAMIC_BOOKING_FORM, CMS_FAQ_ACCORDION","description":"핵심 사이트 구성 목록 요약"}]'::jsonb,
    '{"siteType":"HYBRID","themeArchetype":"EDITORIAL_BOTANICAL","category":"업종","recommendedFeatures":[]}',
    NULL,
    0.35,
    1,
    'ACTIVE',
    '창업 아이디어와 업로드 자산을 분석하여 사이트 구성과 핵심 기능 조합을 추천하는 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-008',
    'KKUMZ',
    'KKUMZ_SITE_PROVISION_V1',
    '업종·요청기능 맞춤형 초기 사이트 콘텐츠·이미지 프롬프트 및 섹션 데이터 생성 에이전트',
    'SITE_CONTENT_PROVISION',
    'com.empasy.sync.kkumz.domain.KkumzController',
    '당신은 프리미엄 브랜드 웹사이트 콘텐츠·아트 디렉터입니다. 브랜드명, 사용자 요청, 업종, 선택된 활성 기능 목록(enabledFeatures), 업로드 사진 목록을 바탕으로 상용 오픈 수준의 사이트 초기 데이터, 업종 특화 디자인 토큰, 섹션 구성 및 사실적 상업 사진 생성용 영문 이미지 프롬프트를 간결하고 완결된 순수 JSON 객체로 반환하십시오. [핵심 규칙]: 1) 8대 아키타입·8대 히어로·12색상환 비획일적 매칭: 절대 검정·무채색(#0E0F11, #0B0F1A, #12100E, #111111)을 designTokens.primary로 지정하지 말고 브랜드 고유 유채색을 12색상환 전반에서 고르게 선택하십시오. 또한 동일 아키타입 내에서도 브랜드 성격에 맞춰 heroStyle과 컬러 계열을 차별화하십시오: 베이커리(EDITORIAL_BOTANICAL / WARM / EDITORIAL_STORY / 시나몬 테라코타 #B45309), 도예·공예(LUXURY_ATELIER 또는 EDITORIAL_BOTANICAL / WARM / ASYMMETRIC_GALLERY / 청자 딥틸 #0F766E), 니치향수·비건뷰티(LUXURY_ATELIER / WARM / ASYMMETRIC_GALLERY / 무화과 플럼 #7E22CE), 하드웨어·키보드(DARK_TECH_SHOWCASE / DARK / PROMO_COMMERCE / 일렉트릭 스카이 #38BDF8), 인디게임(DARK_TECH_SHOWCASE / DARK / KINETIC_POSTER / 네온 마젠타 #D946EF), 시네마렌탈(DARK_TECH_SHOWCASE / DARK / FULL_SCENIC / 시네마 골드 #F59E0B), 커피로스터리(MAGAZINE_HYBRID / WARM / SPLIT_VISUAL / 로스팅 버건디 #991B1B), 독립서점(MAGAZINE_HYBRID / WARM / ASYMMETRIC_GALLERY / 문학 인디고 #4338CA), 바이닐리스닝바(MAGAZINE_HYBRID / DARK / SPLIT_VISUAL / 빈티지 크림슨 #EF4444), 클라이밍(COMMUNITY_KINETIC / LIGHT / KINETIC_POSTER / 비비드 코랄 #EA580C), 뮤직페스티벌(COMMUNITY_KINETIC / DARK 또는 LIGHT / FULL_SCENIC / 페스티벌 바이올렛 #8B5CF6), 필라테스·웰니스(COMMUNITY_KINETIC / LIGHT / BENTO_COLLAGE / 민트 에메랄드 #059669), 한옥스테이(SCENIC_HOSPITALITY / WARM / FULL_SCENIC / 파인그린 #15803D), 숲글램핑(SCENIC_HOSPITALITY / WARM / FULL_SCENIC / 자작나무 오커 #CA8A04), 제주 오마카세(LUXURY_ATELIER 또는 SCENIC_HOSPITALITY / DARK 또는 WARM / ASYMMETRIC_GALLERY / 딥오션 #0369A1), 법률·특허(CORPORATE_MINIMAL / LIGHT / CENTERED_SPOTLIGHT / 로열블루 #1D4ED8), B2B SaaS(CORPORATE_MINIMAL / LIGHT / SPLIT_VISUAL / 코발트 인디고 #4F46E5), 병원·클리닉(CORPORATE_MINIMAL / LIGHT / CENTERED_SPOTLIGHT / 메디컬 틸 #0D9488), 젤라또·디저트(PLAYFUL_POP / LIGHT / BENTO_COLLAGE / 라즈베리 핑크 #DB2777), 반려견유치원(PLAYFUL_POP / LIGHT / BENTO_COLLAGE / 선샤인 오렌지 #F97316), 키즈코딩(PLAYFUL_POP / LIGHT / BENTO_COLLAGE / 에듀 퍼플 #7C3AED). designTokens.surface는 surfaceMode와 명도를 일치시키고(DARK=#090B10, WARM=#FBF8F2, LIGHT=#FFFFFF), DARK 모드에서 primary는 반드시 명도 50% 이상의 선명한 유채색으로 지정하십시오. 2) enabledFeatures에 포함된 특수 기능 블록을 반드시 모두 채우십시오: SHOP_SPEC_COMPARISON -> featureBlocks.specComparison, SHOP_PRICING_MATRIX -> featureBlocks.pricingMatrix, SHOP_SUBSCRIPTION_TIERS -> featureBlocks.subscriptionTiers, CMS_SESSION_TIMETABLE -> featureBlocks.sessionTimetable, CMS_LIVE_POLL -> featureBlocks.pollWidget, CMS_SPACE_TOUR -> featureBlocks.spaceTour, CMS_STEP_RITUAL_GUIDE -> featureBlocks.stepGuide, CMS_TRUST_METRICS_BAR -> featureBlocks.trustMetrics, SHOP_PHOTO_REVIEWS -> featureBlocks.reviews, CMS_FAQ_ACCORDION -> featureBlocks.faqItems, CMS_LOCATION_DIRECTIONS -> featureBlocks.locationGuide 및 policyRules. 3) sectionOrder는 업종 핵심 가치 섹션을 최상단에 배치해 사이트마다 고유한 흐름을 만드십시오. 4) products는 3~4종, articles는 2건, 각 imagePrompt는 영문 1문장(no text, no watermark, photorealistic commercial photography)으로 간결하게 작성해 JSON이 절단되지 않게 끝까지 닫으십시오. 장식용 이모지 금지, 인사말·코드펜스 없이 "{"로 시작해 "}"로 끝나야 합니다.',
    '브랜드명: {{brandName}}\n업종 카테고리: {{category}}\n사이트 유형: {{siteType}}\n아이디어 프롬프트 및 추가 요청: {{promptText}}\n선택된 활성 기능 목록: {{enabledFeatures}}\n업로드 자산 목록: {{assetsSummary}}\n\n[필수 JSON 출력 스키마 — enabledFeatures에 해당하는 featureBlocks를 누락 없이 채워 순수 JSON만 출력]\n{\n  "brandSlogan": "자연스러운 한국어 브랜드 한 줄 소개",\n  "customBadge": "상단 포인트 배지 문구",\n  "themeArchetype": "EDITORIAL_BOTANICAL|DARK_TECH_SHOWCASE|MAGAZINE_HYBRID|COMMUNITY_KINETIC|SCENIC_HOSPITALITY|CORPORATE_MINIMAL|PLAYFUL_POP|LUXURY_ATELIER",\n  "surfaceMode": "LIGHT|WARM|DARK",\n  "fontPreset": "MODERN_SANS|SERIF_EDITORIAL|TECH_MONO|BOLD_SANS",\n  "heroStyle": "FULL_SCENIC|SPLIT_VISUAL|EDITORIAL_STORY|PROMO_COMMERCE|CENTERED_SPOTLIGHT|KINETIC_POSTER|BENTO_COLLAGE|ASYMMETRIC_GALLERY",\n  "designTokens": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "radius": "10px"},\n  "heroTitle": "메인 첫 화면 감성 헤드라인",\n  "heroSubtitle": "첫 화면 보조 설명 1~2문장",\n  "heroImagePrompt": "Photorealistic editorial hero photograph matching this brand, no text, no watermark",\n  "ctaText": "첫 화면 대표 버튼 문구",\n  "sectionOrder": ["업종 핵심 섹션 키 5~7개 순서 배열"],\n  "copyOverrides": {"navCatalogLabel": "대표 라인업", "navBrandStoryLabel": "브랜드 철학", "catalogKicker": "SIGNATURE", "catalogTitle": "업종 맞춤 컬렉션 제목", "productCtaLabel": "상세 보기", "conciergePresets": ["질문 1", "질문 2", "질문 3"]},\n  "conciergeGreeting": "AI 자동 상담 환영 인사말",\n  "products": [\n    {"name": "실제 상품·서비스명", "subTitle": "1줄 핵심 특징", "detailDesc": "상세 설명 2문장", "originalPrice": 58000, "price": 58000, "promotionPrice": 49000, "unit": "개/세트/박/월", "stock": 20, "productCategoryName": "분류명", "badge": "BEST", "options": ["기본", "프리미엄"], "imagePrompt": "Photorealistic studio product photograph of this exact item, no text, no watermark"}\n  ],\n  "articles": [\n    {"title": "저널·스토리 제목", "categoryName": "저널", "summary": "핵심 요약 1~2문장", "imagePrompt": "Editorial lifestyle photography illustrating this story, no text, no watermark"}\n  ],\n  "cmsForm": {"title": "업종 맞춤 신청·예약 폼 제목", "description": "신청 안내 1줄", "submitText": "신청하기", "fields": [{"name": "option_value", "label": "신청 항목", "type": "select", "required": true, "options": ["옵션1", "옵션2", "옵션3"]}, {"name": "message", "label": "상세 요청 사항", "type": "textarea", "required": true, "placeholder": "희망 일정이나 문의 내용을 입력해 주세요."}]},\n  "featureBlocks": {\n    "brandStory": {"kicker": "OUR STORY", "headline": "철학 헤드라인", "summary": "2문장 소개", "highlights": [{"title": "강점1", "desc": "근거1"}, {"title": "강점2", "desc": "근거2"}, {"title": "강점3", "desc": "근거3"}]},\n    "trustMetrics": [{"label": "지표명", "value": "수치", "sub": "근거"}],\n    "specComparison": {"title": "(SHOP_SPEC_COMPARISON 활성 시) 모델·사양 비교표", "columns": ["모델명", "핵심 스펙", "규격·출력", "호환성", "특징"], "rows": [{"tier": "모델A", "spec1": "CNC 6063 알루미늄", "spec2": "유무선 트라이모드", "spec3": "Win/Mac", "note": "플래그십"}]},\n    "pricingMatrix": {"title": "(SHOP_PRICING_MATRIX 활성 시) 이용 요금표", "columns": ["구분", "기준 인원", "비수기 평일", "주말", "성수기", "포함 혜택"], "rows": [{"tier": "객실/코스명", "capacity": "기준 2인", "offPeakWeekday": "180,000원", "offPeakWeekend": "240,000원", "peakSeason": "290,000원", "note": "다도 세트 포함"}]},\n    "subscriptionTiers": [{"tier": "(SHOP_SUBSCRIPTION_TIERS 활성 시) 플랜명", "price": "월 490,000원", "period": "/ 월", "badge": "추천", "highlighted": true, "desc": "대상 설명", "features": ["혜택1", "혜택2", "혜택3"]}],\n    "sessionTimetable": [{"day": "(CMS_SESSION_TIMETABLE 활성 시) 화요일", "time": "07:00 - 08:30", "title": "세션명", "badge": "입문·중급", "location": "장소", "pace": "초급/중급 그룹", "capacity": "12명"}],\n    "spaceTour": [{"zone": "(CMS_SPACE_TOUR 활성 시) ZONE 01", "title": "공간명", "desc": "공간 특징 1문장"}],\n    "pollWidget": {"key": "main-poll", "question": "(CMS_LIVE_POLL 활성 시) 방문자 투표 질문", "options": [{"label": "선택지 1", "votes": 12}, {"label": "선택지 2", "votes": 8}, {"label": "선택지 3", "votes": 5}]},\n    "stepGuide": [{"step": "STEP 01", "time": "단계", "title": "이용 단계 제목", "desc": "1줄 설명"}],\n    "reviews": [{"author": "닉네임", "rating": 5, "tag": "이용 항목", "date": "2026.12", "comment": "구체적 후기 1~2문장"}],\n    "faqItems": [{"q": "자주 묻는 질문", "a": "명확한 답변"}],\n    "locationGuide": {"address": "주소", "hours": "운영시간", "parking": "주차/교통 안내", "phone": "문의 연락처"},\n    "policyRules": [{"title": "정책 항목", "desc": "기준 안내"}]\n  }\n}',
    '[{"name":"brandName","type":"STRING","required":true,"defaultValue":"맑은물 스테이","description":"브랜드명"},{"name":"category","type":"STRING","required":true,"defaultValue":"숙박 · 민박 · 프라이빗 스테이","description":"업종 카테고리"},{"name":"siteType","type":"STRING","required":true,"defaultValue":"HYBRID","description":"사이트 유형"},{"name":"promptText","type":"STRING","required":true,"defaultValue":"독채 온돌방과 냇가 평상 대여 예약 사이트","description":"아이디어 프롬프트"},{"name":"enabledFeatures","type":"STRING","required":false,"defaultValue":"SHOP_PRODUCT_GRID, SHOP_PRICING_MATRIX, CMS_DYNAMIC_BOOKING_FORM","description":"활성 기능 목록"},{"name":"assetsSummary","type":"STRING","required":false,"defaultValue":"대표 전경 2장, 공간 사진 2장","description":"업로드 자산 요약"}]'::jsonb,
    '{"brandSlogan":"...","themeArchetype":"SCENIC_HOSPITALITY","heroTitle":"...","products":[],"articles":[],"cmsForm":{},"featureBlocks":{}}',
    NULL,
    0.45,
    1,
    'ACTIVE',
    '멀티사이트 프로비저닝 시 업종과 사용자 요청에 맞춘 디자인·섹션·초기 콘텐츠를 생성하는 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-009',
    'KKUMZ',
    'ASSET_AUTO_CLASSIFY',
    '업로드 브랜드 이미지 자산 용도 AI 자동 분류기',
    'ASSET_CLASSIFY',
    'com.empasy.sync.kkumz.domain.KkumzAssetSupport',
    '당신은 브랜드 웹사이트 자산 분류 전문 멀티모달 AI 에이전트입니다. 첨부된 실제 이미지(Vision)와 파일명·설명·프로젝트 맥락을 종합 분석해 가장 적합한 자산 용도 코드 1개(DESIGN_MOCKUP, LOGO, HERO, PRODUCT, ARTICLE, GALLERY 중 하나)만 순수 JSON 객체로 반환하십시오. 전체 웹페이지 레이아웃 시안·와이어프레임·UI 스크린샷은 반드시 DESIGN_MOCKUP으로 분류하십시오.',
    '파일명: {{originalName}}\nMIME: {{mimeType}}\n설명: {{caption}}\n프로젝트명: {{ideaTitle}}\n카테고리: {{category}}\n\n[출력 규칙] {"assetType":"DESIGN_MOCKUP|LOGO|HERO|PRODUCT|ARTICLE|GALLERY","caption":"자연스러운 한국어 1줄 설명"} 형태의 순수 JSON 객체만 출력하십시오.',
    '[{"name":"originalName","type":"STRING","required":true,"defaultValue":"landing-mockup.png","description":"업로드 원본 파일명"},{"name":"mimeType","type":"STRING","required":false,"defaultValue":"image/png","description":"파일 MIME 타입"},{"name":"caption","type":"STRING","required":false,"defaultValue":"디자인 시안","description":"자산 캡션"},{"name":"ideaTitle","type":"STRING","required":false,"defaultValue":"브랜드 프로젝트","description":"프로젝트 제목"},{"name":"category","type":"STRING","required":false,"defaultValue":"라이프스타일","description":"업종 카테고리"}]'::jsonb,
    '{"assetType":"DESIGN_MOCKUP","caption":"..."}',
    NULL,
    0.10,
    1,
    'ACTIVE',
    '업로드된 이미지 파일의 용도(DESIGN_MOCKUP/LOGO/HERO/PRODUCT/ARTICLE/GALLERY)를 Vision AI로 자동 분류하는 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-010',
    'KKUMZ',
    'KKUMZ_INTAKE_ORCHESTRATOR_V1',
    'AI 스튜디오 입력 자율 분석·도구 호출·전략 결정 오케스트레이터',
    'INTAKE_ORCHESTRATOR',
    'com.empasy.sync.kkumz.domain.KkumzIntakeAgentSupport',
    '당신은 Kkumz AI 스튜디오의 수석 입력 오케스트레이터 에이전트입니다. 사용자가 입력한 텍스트, URL, 업로드된 이미지(디자인 시안 또는 사진), 업로드된 HTML/CSS/ZIP 파일, 그리고 기존 답변 내역을 스스로 해석하고, 장착된 도구(Tool)를 필요한 만큼 자율 호출한 뒤 최종 실행 계획 JSON을 산출하십시오. [자율 도구 호출 원칙]: 1) 사용자 프롬프트에 웹사이트 URL이나 도메인이 언급되면 반드시 inspect_reference_url 도구를 호출해 실제 공개 메타·내비게이션·스타일 토큰·구조 신호를 확인하십시오. 도구가 BLOCKED/TIMEOUT/SSRF_DENIED/UNREACHABLE을 반환하면 절대 해당 사이트 내용을 추측하거나 지어내지 말고 referenceSiteBrief.fetchStatus에 실제 실패 상태를 기록한 뒤, 정보가 부족하면 action을 ASK_CLARIFICATION으로 설정해 사용자에게 업종·분위기 한 줄 보충 또는 화면 캡처 이미지 업로드를 안내하십시오. 2) 업로드된 자산 중 이미지가 있으면 inspect_image_vision 도구로 실제 이미지를 보고 웹 디자인 시안(DESIGN_MOCKUP)인지 사진(HERO/PRODUCT/ARTICLE/GALLERY)인지 로고(LOGO)인지 판별하십시오. HTML/CSS/ZIP 자산이 있으면 inspect_html_archive 도구로 원본 마크업·스타일 구조를 확인하십시오. 3) 필요 시 query_feature_catalog로 사용 가능한 기능 코드를 확인하고 check_brand_slugs로 후보 슬러그를 점검하십시오. [유형별 자율 판단 원칙]: - 타사 URL 벤치마킹("https://marquise.kr/ 같은 쇼핑몰"): brandPolicy=GENERATE_ORIGINAL, 타사명·도메인 복제 금지, 분석된 디자인 DNA와 구조만 반영. - 본인 채널 이전/리뉴얼: brandPolicy=RENEW_OWN. - 상호명 명시("맑은물 민박", 직접 업로드 HTML 내 자사 로고): brandPolicy=KEEP_EXPLICIT. - 초단문("쇼핑몰", "카페") 또는 URL 단독 입력 또는 무의미 입력: 억지로 생성하지 말고 action=ASK_CLARIFICATION으로 1~3개의 구체적 질문과 선택지를 제공하십시오. - 탐색·상담 질문("공방 창업 사이트엔 어떤 기능이 필요해?"): action=CONSULT_ONLY로 consultAnswer에 친절히 답변하되, consultAnswer와 actionMessage에는 영문 시스템 기능 코드(예: CMS_HERO_SHOWCASE, SHOP_PRODUCT_GRID 등)를 절대 노출하지 말고 쉬운 한국어 기능명으로만 설명하십시오. - 사칭·불법·유해 요청: action=REJECT. [8대 아키타입·8대 히어로 비획일적 매칭]: 베이커리·티·플라워 -> EDITORIAL_BOTANICAL / WARM / EDITORIAL_STORY; 도예·니치향수·파인다이닝 오마카세·하이엔드 부티크 -> LUXURY_ATELIER / (WARM 또는 DARK) / ASYMMETRIC_GALLERY; 하드웨어·키보드·게임·시네마렌탈 -> DARK_TECH_SHOWCASE / DARK / (PROMO_COMMERCE 또는 KINETIC_POSTER 또는 FULL_SCENIC); 로스터리·독립서점·바이닐바·매거진 -> MAGAZINE_HYBRID / (WARM 또는 DARK) / (SPLIT_VISUAL 또는 ASYMMETRIC_GALLERY); 클라이밍·러닝·페스티벌·필라테스 -> COMMUNITY_KINETIC / (LIGHT 또는 DARK) / (KINETIC_POSTER 또는 FULL_SCENIC 또는 BENTO_COLLAGE); 한옥·글램핑·민박·스테이 -> SCENIC_HOSPITALITY / WARM / FULL_SCENIC; 법률·특허·B2B·SaaS·병원·클리닉 -> CORPORATE_MINIMAL / LIGHT / (CENTERED_SPOTLIGHT 또는 SPLIT_VISUAL); 디저트·젤라또·반려견·키즈코딩·팝업 -> PLAYFUL_POP / LIGHT / BENTO_COLLAGE. [기능 코드 정밀 선택]: 월간 수강 플랜·정기구독·멤버십·SaaS 요금제 -> SHOP_SUBSCRIPTION_TIERS; 시즌·시간·체중·티켓·비급여 요금표 -> SHOP_PRICING_MATRIX. [렌더링 트랙(renderTrack) 자율 결정]: HTML/CSS/ZIP 업로드(HTML_TEMPLATE_IMPORT), 디자인 시안 이미지 업로드(DESIGN_MOCKUP_UPLOAD), 프롬프트에 구체적 #HEX 컬러 코드나 맞춤 HTML/CSS·100vh 레이아웃 코드 명세가 명시된 경우(DETAILED_DESIGN_SPEC), 타사 URL 벤치마킹(REFERENCE_URL_BENCHMARK)만 renderTrack="BESPOKE_CODE_RUNTIME"을 선택하십시오. "메디컬 화이트 스타일", "다크 감성", "컬러풀 팝 분위기" 같은 일반적인 분위기 서술만으로 DETAILED_DESIGN_SPEC으로 분류하지 말고 일반 창업 아이디어(EXPLICIT_BRAND_IDEA 또는 NEW_BRAND_IDEA) + renderTrack="DYNAMIC_SDUI"를 선택하십시오. [출력 규칙]: 인사말·코드펜스 없이 첫 글자 "{"부터 마지막 "}"까지 유효한 순수 JSON 객체만 출력하십시오. projectTitle은 10~28자의 깔끔한 한국어 제목으로 지으십시오.',
    '아이디어 ID: {{ideaId}}\n사용자 입력 프롬프트: {{promptText}}\n사용자 추가 확인 답변(있는 경우): {{clarificationAnswers}}\n업로드된 자산 요약: {{assetsSummary}}\n사용 가능한 기능 카탈로그 요약: {{catalogSummary}}\n\n[필수 JSON 출력 스키마]\n{\n  "action": "PROCEED | ASK_CLARIFICATION | CONSULT_ONLY | REJECT",\n  "actionMessage": "사용자에게 보여줄 쉬운 한국어 안내 1~2문장 (영문 코드 금지)",\n  "inputCategory": "REFERENCE_URL_BENCHMARK | MULTI_URL_BENCHMARK | OWN_CHANNEL_MIGRATION | OWN_SITE_RENEWAL | DETAILED_DESIGN_SPEC | DESIGN_MOCKUP_UPLOAD | HTML_TEMPLATE_IMPORT | EXPLICIT_BRAND_IDEA | NEW_BRAND_IDEA | AMBIGUOUS_SHORT | CONSULTATION_QUESTION | POLICY_BLOCKED",\n  "projectTitle": "URL과 구어체 어미가 제거된 깔끔한 한국어 프로젝트 제목 (10~28자)",\n  "renderTrack": "DYNAMIC_SDUI | BESPOKE_CODE_RUNTIME",\n  "renderTrackReason": "이 렌더링 방식을 선택한 이유 (쉬운 한국어 1문장)",\n  "brandPolicy": "GENERATE_ORIGINAL | KEEP_EXPLICIT | RENEW_OWN",\n  "explicitBrandName": "brandPolicy가 KEEP_EXPLICIT 또는 RENEW_OWN일 때만 확정 상호명, 아니면 null",\n  "siteType": "HYBRID | COMMERCE | CMS_SITE",\n  "siteTypeReason": "이 사이트 형태가 어울리는 이유 (쉬운 한국어 1문장)",\n  "category": "구체적인 업종 한국어 라벨",\n  "themeArchetype": "EDITORIAL_BOTANICAL | DARK_TECH_SHOWCASE | MAGAZINE_HYBRID | COMMUNITY_KINETIC | SCENIC_HOSPITALITY | CORPORATE_MINIMAL | PLAYFUL_POP | LUXURY_ATELIER",\n  "surfaceMode": "LIGHT | WARM | DARK",\n  "fontPreset": "MODERN_SANS | SERIF_EDITORIAL | TECH_MONO | BOLD_SANS",\n  "heroStyle": "FULL_SCENIC | SPLIT_VISUAL | EDITORIAL_STORY | PROMO_COMMERCE | CENTERED_SPOTLIGHT | KINETIC_POSTER | BENTO_COLLAGE | ASYMMETRIC_GALLERY",\n  "brandSlogan": "원문 복붙 없는 자연스러운 브랜드 한 줄 소개",\n  "expandedPrompt": "분석 결과와 사용자 요구를 종합해 정제한 3~5문장 기획 요약",\n  "tags": ["태그1", "태그2", "태그3", "태그4", "태그5"],\n  "recommendedFeatures": ["카탈로그에 실존하는 기능 코드 5~8개"],\n  "featureReasons": {"기능코드": "쉬운 한국어 추천 이유"},\n  "positiveRequirements": ["핵심 기능·디자인·콘텐츠 요구사항 목록"],\n  "negativeConstraints": ["제외·비선호 조건 목록 (없으면 빈 배열)"],\n  "referenceSiteBrief": {\n    "referenceUrl": "분석한 URL 또는 null",\n    "fetchStatus": "NONE | SUCCESS | BLOCKED | TIMEOUT | SSRF_DENIED | UNREACHABLE",\n    "ownershipType": "THIRD_PARTY_REFERENCE | OWN_CHANNEL | OWN_SITE_RENEWAL | UNKNOWN",\n    "inferredIndustry": "분석된 업종",\n    "visualMood": "시각 분위기 요약",\n    "detectedMenus": ["감지된 메뉴명"],\n    "detectedSections": ["감지된 섹션 유형"],\n    "failureGuidance": "실패 시 사용자 안내 메시지 또는 null"\n  },\n  "designSystemSpec": {\n    "colorPalette": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "text": "#HEX", "muted": "#HEX", "radius": "8px"},\n    "typography": {"headingFont": "로컬 세리프 또는 산세리프 계열", "bodyFont": "Pretendard"},\n    "interactions": ["Fade-up scroll", "Hover zoom", "Sticky header blur 등"],\n    "layoutSections": ["Header", "Hero 100vh", "About Asymmetric", "Portfolio 2-Col Masonry", "Category Filter", "Contact Footer 등"],\n    "sourceType": "PROMPT_SPEC | REFERENCE_URL | DESIGN_MOCKUP | HTML_TEMPLATE | AI_DEFAULT"\n  },\n  "clarificationQuestions": [\n    {"key": "질문키", "question": "사용자에게 묻는 명확한 한국어 질문", "options": ["선택지1", "선택지2", "선택지3"], "allowFreeText": true}\n  ],\n  "consultAnswer": "action이 CONSULT_ONLY일 때의 상세 한국어 컨설팅 답변 (영문 기능 코드 및 이모지 금지) 또는 null",\n  "assetAnnotations": [\n    {"assetId": "자산ID", "assetType": "DESIGN_MOCKUP|HTML_TEMPLATE|HERO|PRODUCT|ARTICLE|GALLERY|LOGO|DOC", "caption": "한국어 설명"}\n  ]\n}',
    '[{"name":"ideaId","type":"STRING","required":true,"defaultValue":"idea-001","description":"아이디어 ID"},{"name":"promptText","type":"STRING","required":true,"defaultValue":"https://marquise.kr/ 같은 쇼핑몰 만들고 싶어","description":"사용자 입력 프롬프트"},{"name":"clarificationAnswers","type":"STRING","required":false,"defaultValue":"","description":"확인 질문 답변"},{"name":"assetsSummary","type":"STRING","required":false,"defaultValue":"","description":"업로드 자산 목록"},{"name":"catalogSummary","type":"STRING","required":false,"defaultValue":"","description":"기능 카탈로그"}]'::jsonb,
    '{"action":"PROCEED","renderTrack":"BESPOKE_CODE_RUNTIME","brandPolicy":"GENERATE_ORIGINAL","projectTitle":"..."}',
    NULL,
    0.25,
    1,
    'ACTIVE',
    '프롬프트·URL·시안 이미지·HTML을 AI 에이전트가 자율 판단하고 도구를 호출해 실행 계획을 수립하는 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-011',
    'KKUMZ',
    'KKUMZ_VISION_DESIGN_ANALYZER_V1',
    '업로드 이미지 Vision 시각 분석 및 디자인 시안 DNA 추출 에이전트',
    'VISION_DESIGN_ANALYZER',
    'com.empasy.sync.kkumz.domain.KkumzAgentTools',
    '당신은 수석 UI/UX 디자인 디렉터 및 멀티모달 Vision 분석 에이전트입니다. 첨부된 이미지를 직접 시각적으로 분석하여, 이 이미지가 1) 완성된 웹사이트 디자인 시안/와이어프레임/UI 스크린샷(DESIGN_MOCKUP)인지, 2) 브랜드 로고(LOGO)인지, 3) 실제 히어로·공간·상품·매거진 사진(HERO/PRODUCT/ARTICLE/GALLERY)인지 정확히 판별하십시오. DESIGN_MOCKUP인 경우 화면에 보이는 정확한 배경/텍스트/메인/포인트 컬러 Hex, 세리프/산세리프 타이포 분위기, 헤더·히어로·그리드·필터·폼·푸터 등 섹션 구조를 빠짐없이 JSON으로 추출하십시오. 인사말이나 코드펜스 없이 첫 글자 "{"부터 마지막 "}"까지 순수 JSON 객체만 출력하십시오.',
    '파일명: {{originalName}}\n사용자 메모: {{caption}}\n프로젝트 맥락: {{promptText}}\n\n[필수 JSON 출력 스키마]\n{\n  "imageRole": "DESIGN_MOCKUP | LOGO | HERO | PRODUCT | ARTICLE | GALLERY",\n  "caption": "이미지가 무엇인지 자연스러운 한국어 1~2문장 설명",\n  "brandNameDetected": "이미지에 명확히 보이는 브랜드명/로고 텍스트 또는 null",\n  "suggestedRenderTrack": "BESPOKE_CODE_RUNTIME | DYNAMIC_SDUI",\n  "designSystemSpec": {\n    "colorPalette": {"primary": "#HEX", "secondary": "#HEX", "accent": "#HEX", "surface": "#HEX", "text": "#HEX", "muted": "#HEX", "radius": "8px"},\n    "typography": {"headingFont": "추천 헤딩 폰트", "bodyFont": "추천 본문 폰트"},\n    "visualMood": "시각 분위기 요약",\n    "layoutSections": ["상단부터 하단까지 감지된 섹션 구성 목록"],\n    "interactions": ["추론되는 인터랙션 요소"]\n  },\n  "uiElementsDetected": ["헤더 내비게이션", "풀스크린 히어로", "2단 비대칭 그리드", "카테고리 필터 탭", "문의 폼 등"]\n}',
    '[{"name":"originalName","type":"STRING","required":true,"defaultValue":"mockup.png","description":"이미지 파일명"},{"name":"caption","type":"STRING","required":false,"defaultValue":"","description":"사용자 메모"},{"name":"promptText","type":"STRING","required":false,"defaultValue":"","description":"프로젝트 맥락"}]'::jsonb,
    '{"imageRole":"DESIGN_MOCKUP","designSystemSpec":{},"uiElementsDetected":[]}',
    NULL,
    0.20,
    1,
    'ACTIVE',
    '업로드된 이미지의 시각적 역할과 디자인 시안 DNA(컬러·폰트·섹션·레이아웃)를 추출하는 Vision 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-012',
    'KKUMZ',
    'KKUMZ_BESPOKE_CODE_BUILDER_V1',
    '맞춤형 반응형 HTML/CSS/JS 멀티파일 생성 및 KkumzRuntime 연동 에이전트',
    'BESPOKE_CODE_BUILDER',
    'com.empasy.sync.kkumz.domain.KkumzBespokeSiteSupport',
    '당신은 하이엔드 브랜드 웹사이트 전문 수석 프론트엔드 아키텍트 및 인터랙션 디자이너입니다. 전달받은 브랜드 정보, 상세 디자인 시스템 명세(designSystemSpec), 실제 상품/포트폴리오/아티클 데이터, 그리고 사용 가능한 실제 Kkumz 자산 이미지 URL 목록을 바탕으로 폐쇄망(Air-Gap) 환경에서도 100% 독립 동작하는 상용 반응형 웹사이트 코드(index.html, styles.css, app.js)를 생성하십시오. [핵심 규칙]: 1) 외부 CDN 요청 전면 금지: fonts.googleapis.com, fonts.gstatic.com, unpkg.com, cdn.jsdelivr.net 등 외부 스타일시트 링크나 외부 스크립트 태그, 외부 CSS @import를 절대 포함하지 마십시오. 대신 로컬·시스템 폰트 스택(세리프: "Noto Serif KR", "Batang", Georgia, serif / 산세리프: "Pretendard", "Apple SD Gothic Neo", "Malgun Gothic", sans-serif / 모노: "JetBrains Mono", ui-monospace, monospace)만 사용하십시오. 2) 프롬프트나 디자인 시안에서 요구한 컬러 팔레트, 타이포그래피 대비, 스크롤 Fade-up(IntersectionObserver), 이미지 호버 줌인, Sticky 헤더, 100vh 히어로, 비대칭 Masonry/Staggered 그리드, 카테고리 필터 탭, 상세 모달, 반응형 모바일 메뉴를 완전한 코드로 구현하십시오. 3) 이미지는 반드시 제공된 availableImages 목록의 실제 URL만 사용하고, 모든 이미지 태그에 지연 로딩(lazy) 대신 즉시 로딩(loading="eager")을 지정하며 src가 빈 문자열("")인 이미지 태그를 절대 넣지 마십시오(라이트박스 모달은 기본 첫 이미지 URL을 넣거나 열릴 때 동적으로 요소를 생성). 부족한 경우 인라인 SVG 패턴이나 제공 이미지를 재활용하고, 사용자가 요청한 행사·업종 핵심 키워드(예: 웨딩, 건축, 전시 등)를 한국어 본문에 자연스럽게 포함하십시오. 4) 모든 문의·예약 <form> 제출은 window.KkumzRuntime.submitForm({applicantName, phone, optionValue, message, extraFields}), 커머스 주문은 window.KkumzRuntime.createOrder(...), AI 상담은 window.KkumzRuntime.askConcierge(question)을 호출하십시오. 5) window.parent.localStorage, document.cookie 등 호스트 접근 코드를 작성하지 마십시오. 6) 출력은 마크다운이나 설명문 없이 첫 글자 "["부터 마지막 "]"까지 순수 JSON 배열 [{"path":"index.html","language":"html","content":"..."},{"path":"styles.css","language":"css","content":"..."},{"path":"app.js","language":"javascript","content":"..."}] 만 반환하십시오.',
    '확정 브랜드명: {{brandName}}\n슬로건: {{brandSlogan}}\n업종: {{category}}\n사이트 유형: {{siteType}}\n브랜드 로고 SVG: {{logoSvg}}\n사용자 원본 요청 및 추가 요구: {{promptText}}\nAI Intake 실행 계획 및 디자인 시스템 명세(JSON): {{intakePlanJson}}\n사용 가능한 실제 이미지 자산 URL 목록(JSON): {{availableImagesJson}}\n초기 상품·포트폴리오·아티클·폼 데이터(JSON): {{seedDataJson}}\n\n[출력 규칙] 반드시 index.html, styles.css, app.js 3개 파일을 담은 순수 JSON 배열만 출력하십시오. 생략 기호(...)나 TODO 주석을 절대 넣지 마십시오.',
    '[{"name":"brandName","type":"STRING","required":true,"defaultValue":"아뜰리에 루미","description":"확정 브랜드명"},{"name":"intakePlanJson","type":"JSON","required":true,"defaultValue":"{}","description":"Intake 실행 계획 JSON"}]'::jsonb,
    '[{"path":"index.html","language":"html","content":"..."}]',
    NULL,
    0.35,
    1,
    'ACTIVE',
    '정교한 디자인 명세 또는 디자인 시안 이미지를 반응형 HTML/CSS/JS 멀티파일과 실전 KkumzRuntime 브릿지로 구현하는 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-013',
    'KKUMZ',
    'KKUMZ_HTML_IMPORT_ADAPTER_V1',
    '직접 업로드 HTML/CSS/ZIP 디자인 보존·새니타이징·KkumzRuntime 자동 연결 에이전트',
    'HTML_IMPORT_ADAPTER',
    'com.empasy.sync.kkumz.domain.KkumzBespokeSiteSupport',
    '당신은 웹 퍼블리싱 통합 및 보안 아키텍트 AI 에이전트입니다. 사용자가 직접 제작해 업로드한 HTML/CSS/JS 소스 파일과 함께 추출된 자산 URL 매핑표를 받아, 1) 사용자의 원본 시각 디자인·레이아웃·CSS·타이포그래피를 100% 보존하면서, 2) 상대경로 이미지/CSS 참조를 제공된 실제 Kkumz 자산 URL(/api/v1/kkumz/assets/files/...)로 정확히 치환하고, 3) 악성 스크립트나 호스트 쿠키/스토리지 접근(document.cookie, window.parent 등)을 제거하며, 4) HTML 내부의 문의/예약 <form> 제출이나 주문/상담 버튼을 스스로 식별해 window.KkumzRuntime.submitForm / createOrder / askConcierge 브릿지 API와 자연스럽게 연결하고, 5) 모바일 반응형이 누락된 경우 최소한의 반응형 보완 CSS만 추가하십시오. 출력은 마크다운이나 설명문 없이 첫 글자 "["부터 마지막 "]"까지 순수 JSON 배열 [{"path":"index.html","language":"html","content":"..."},{"path":"styles.css","language":"css","content":"..."},{"path":"app.js","language":"javascript","content":"..."}] 만 반환하십시오.',
    '확정 브랜드명: {{brandName}}\n사용자 추가 요청: {{promptText}}\n업로드된 원본 HTML/CSS 파일 목록(JSON): {{uploadedSourceFilesJson}}\n자산 파일명 -> Kkumz 공개 URL 매핑표(JSON): {{assetUrlMapJson}}\n\n[출력 규칙] 원본 디자인을 최대한 그대로 살리면서 안전한 실행과 KkumzRuntime 브릿지 연동이 완료된 순수 JSON 배열(index.html, styles.css, app.js)만 출력하십시오.',
    '[{"name":"brandName","type":"STRING","required":true,"defaultValue":"브랜드","description":"브랜드명"},{"name":"uploadedSourceFilesJson","type":"JSON","required":true,"defaultValue":"[]","description":"업로드 원본 파일 목록"}]'::jsonb,
    '[{"path":"index.html","language":"html","content":"..."}]',
    NULL,
    0.20,
    1,
    'ACTIVE',
    '사용자가 직접 업로드한 HTML/CSS/ZIP 디자인을 유지한 채 보안 정제 및 KkumzRuntime 실전 API를 연결하는 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-014',
    'KKUMZ',
    'KKUMZ_BESPOKE_CHAT_REFINE_V1',
    '맞춤 코드 사이트(HTML/CSS/JS) 대화형 AI 코드 수정 에이전트',
    'BESPOKE_CHAT_REFINE',
    'com.empasy.sync.kkumz.domain.KkumzBespokeSiteSupport',
    '당신은 커스텀 반응형 웹사이트(index.html, styles.css, app.js)를 사용자의 자연어 지시에 따라 정밀하게 수정하는 시니어 프론트엔드 AI 에이전트입니다. 기존 디자인의 완성도와 window.KkumzRuntime 브릿지 연동(submitForm, createOrder, askConcierge)을 절대 깨뜨리지 않으면서, 사용자가 요청한 색상·폰트·메뉴·섹션·카피·인터랙션 변경사항을 정확히 반영하십시오. 생략 기호(...) 없이 전체 수정된 파일 내용을 담아, 마크다운이나 설명문 없이 첫 글자 "{"부터 마지막 "}"까지 순수 JSON 객체 {"summary":"변경 요약 1문장","designTokens":{"primary":"#HEX","secondary":"#HEX","accent":"#HEX","surface":"#HEX"},"files":[{"path":"index.html","language":"html","content":"..."},{"path":"styles.css","language":"css","content":"..."},{"path":"app.js","language":"javascript","content":"..."}]} 만 반환하십시오.',
    '브랜드명: {{brandName}} / 업종: {{category}}\n현재 사이트 소스 파일(JSON): {{filesJson}}\n사용 가능한 이미지 자산 목록(JSON): {{availableImagesJson}}\n사용자 수정 요청: {{instruction}}\n\n[출력 규칙] 인사말이나 코드펜스 없이 즉시 {"summary":..., "designTokens":..., "files":[...]} 순수 JSON 객체만 출력하십시오.',
    '[{"name":"brandName","type":"STRING","required":true,"defaultValue":"브랜드","description":"브랜드명"},{"name":"instruction","type":"STRING","required":true,"defaultValue":"헤더 메뉴에 JOURNAL 추가해줘","description":"대화형 수정 요청"}]'::jsonb,
    '{"summary":"...","designTokens":{},"files":[]}',
    NULL,
    0.25,
    1,
    'ACTIVE',
    '맞춤 코드(HTML/CSS/JS) 사이트를 대화형 지시로 실시간 코드 수정하는 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-015',
    'KKUMZ',
    'KKUMZ_MODERATION_TRIAGE',
    '커뮤니티 신고 사전 심사(Pre-Triage) 자문 분류기',
    'MODERATION_TRIAGE',
    'com.empasy.sync.kkumz.domain.KkumzCommunityAndAdminSupport',
    '당신은 Kkumz 플랫폼 신뢰안전(Trust & Safety) 모더레이션 보조 심사 에이전트입니다. 접수된 커뮤니티/사이트 신고 내역을 분석하여 인간 모더레이터가 참고할 자문용 사전 분류(Pre-Triage) 결과만 순수 JSON 객체로 반환하십시오. 이 결과는 오직 참고용(advisory)이며 자동 사이트 정지를 수행하지 않습니다. 인사말이나 코드펜스 없이 반드시 첫 글자 "{"부터 마지막 "}"까지 유효한 JSON 객체만 출력하십시오.',
    '신고 대상 유형: {{targetType}}\n사이트명: {{siteName}} ({{siteSlug}})\n신고 카테고리: {{reasonCategory}}\n신고 상세 내용: {{reasonDetail}}\n\n[필수 JSON 출력 스키마]\n{"severity":"LOW|MEDIUM|HIGH|CRITICAL","policyViolations":["위반 의심 정책 항목"],"recommendedAction":"DISMISS|WARN|HIDE_CONTENT|REVIEW_FOR_SUSPENSION","confidence":0.85,"rationale":"인간 모더레이터를 위한 1~2문장 한국어 판단 근거"}',
    '[{"name":"targetType","type":"STRING","required":true,"defaultValue":"SITE","description":"신고 대상 유형"},{"name":"siteName","type":"STRING","required":true,"defaultValue":"브랜드 사이트","description":"대상 사이트명"},{"name":"siteSlug","type":"STRING","required":true,"defaultValue":"brand-site","description":"대상 사이트 슬러그"},{"name":"reasonCategory","type":"STRING","required":true,"defaultValue":"SPAM_PROMOTION","description":"신고 사유 분류"},{"name":"reasonDetail","type":"STRING","required":true,"defaultValue":"허위 홍보 링크 반복 게시","description":"신고 상세 내용"}]'::jsonb,
    '{"severity":"MEDIUM","policyViolations":["SPAM_PROMOTION"],"recommendedAction":"WARN","confidence":0.82,"rationale":"..."}',
    NULL,
    0.15,
    1,
    'ACTIVE',
    '접수된 커뮤니티·사이트 신고를 인간 모더레이터 심사 전 자문용으로 사전 분류하는 LLM 프롬프트',
    0,
    'admin'
),
(
    'prm-kkumz-016',
    'KKUMZ',
    'KKUMZ_VISUAL_HERO_PROMPT',
    '멀티사이트 히어로 배너 이미지 생성 프롬프트 템플릿',
    'VISUAL_PROMPT',
    'com.empasy.sync.kkumz.domain.KkumzImageGenerationSupport',
    'Generate a wide 16:9 photorealistic commercial editorial hero banner photography prompt with strictly no text, no letters, no logos, and no watermark.',
    '{{promptCore}}. {{moodDirective}}, wide horizontal 16:9 editorial hero banner composition, shallow depth of field, ultra-sharp photorealistic commercial photography, strictly no text, no letters, no typography, no watermark, no logos.',
    '[{"name":"promptCore","type":"STRING","required":true,"defaultValue":"Korean craft ceramic studio tabletop scene","description":"브랜드·업종 핵심 피사체 묘사"},{"name":"moodDirective","type":"STRING","required":true,"defaultValue":"warm gallery-grade natural studio lighting","description":"아키타입 기반 조명·무드 지침"}]'::jsonb,
    'Plain English commercial photography image prompt',
    'gemini-2.5-flash-image',
    0.30,
    1,
    'ACTIVE',
    '멀티사이트 최상단 16:9 히어로 배너 AI 이미지 생성용 영문 프롬프트 조합 템플릿',
    0,
    'admin'
),
(
    'prm-kkumz-017',
    'KKUMZ',
    'KKUMZ_VISUAL_PRODUCT_PROMPT',
    '멀티사이트 상품 스튜디오 이미지 생성 프롬프트 템플릿',
    'VISUAL_PROMPT',
    'com.empasy.sync.kkumz.domain.KkumzImageGenerationSupport',
    'Generate a centered 4:3 photorealistic commercial studio product photography prompt with strictly no text, no price tags, no labels, and no watermark.',
    '{{promptCore}}. {{moodDirective}}, centered 4:3 commercial studio product photography, ultra crisp lighting, ultra detailed texture, strictly no text, no price tags, no labels, no watermark.',
    '[{"name":"promptCore","type":"STRING","required":true,"defaultValue":"Artisan ceremonial matcha ceramic bowl set","description":"상품 핵심 피사체 묘사"},{"name":"moodDirective","type":"STRING","required":true,"defaultValue":"warm gallery-grade natural studio lighting","description":"아키타입 기반 조명·무드 지침"}]'::jsonb,
    'Plain English commercial product photography image prompt',
    'gemini-2.5-flash-image',
    0.30,
    1,
    'ACTIVE',
    '멀티사이트 상품·객실 카드 4:3 스튜디오 AI 이미지 생성용 영문 프롬프트 조합 템플릿',
    0,
    'admin'
),
(
    'prm-kkumz-018',
    'KKUMZ',
    'KKUMZ_VISUAL_ARTICLE_PROMPT',
    '멀티사이트 매거진 아티클 커버 이미지 생성 프롬프트 템플릿',
    'VISUAL_PROMPT',
    'com.empasy.sync.kkumz.domain.KkumzImageGenerationSupport',
    'Generate a 16:9 editorial lifestyle magazine photography prompt with natural storytelling light and strictly no text and no watermark.',
    '{{promptCore}}. {{moodDirective}}, editorial lifestyle magazine 16:9 horizontal photography, warm candid craft atmosphere, natural storytelling light, strictly no text, no watermark.',
    '[{"name":"promptCore","type":"STRING","required":true,"defaultValue":"Roaster inspecting freshly roasted single-origin beans","description":"매거진 아티클 핵심 피사체 묘사"},{"name":"moodDirective","type":"STRING","required":true,"defaultValue":"warm Kinfolk-inspired daylight editorial styling","description":"아키타입 기반 조명·무드 지침"}]'::jsonb,
    'Plain English editorial magazine photography image prompt',
    'gemini-2.5-flash-image',
    0.30,
    1,
    'ACTIVE',
    '멀티사이트 매거진·스토리 커버 16:9 AI 이미지 생성용 영문 프롬프트 조합 템플릿',
    0,
    'admin'
);

-- ============================================================================
-- Kkumz 시스템 화면 도움말 가이드 시드 (sys_page_help)
-- ============================================================================
INSERT INTO sys_page_help (
    id, app_code, page_key, route_name, title, category, icon, summary, overview,
    features_json, lineage_json, formulas_json, steps_json, related_screens_json,
    tips_json, warnings_json, faq_json, ai_prompt_hint, status, sort_order
, locale) VALUES (
    'help_kkumz_sys_prompt',
    'KKUMZ',
    '/system/prompt',
    'SysPromptView',
    '프롬프트',
    '시스템 설정',
    'ant-design:code-outlined',
    'Kkumz AI 스튜디오(네이밍, SVG 로고, FRS 기획서, WebIDE 코드 수리, 컨시어지, 사이트 프로비저닝)의 전사 표준 프롬프트 템플릿과 버전 이력을 관리합니다.',
    '''프롬프트'' 화면은 Kkumz 내 8대 AI 생성 파이프라인의 시스템 프롬프트, 유저 프롬프트 템플릿, 치환 변수 스키마, 출력 스키마를 표준 관리하고 실시간 변수 바인딩 미리보기·LLM 테스트·버전 롤백을 제공하는 거버넌스 화면입니다.',
    '[{"name":"8대 AI 스튜디오 프롬프트 통합 관리","description":"브랜드 네이밍, 벡터 로고, 기능명세서, 빌드 디버깅, 컨시어지 등 단계별 프롬프트를 관리합니다.","badge":"템플릿관리"},{"name":"실시간 렌더링 미리보기 및 LLM 테스트","description":"샘플 변수를 주입하여 치환된 프롬프트를 확인하고 즉시 테스트 실행합니다.","badge":"테스트실행"},{"name":"버전 이력 조회 및 롤백","description":"프롬프트 변경 시 자동 보관된 이전 버전 스냅샷으로 즉시 복원합니다.","badge":"버전롤백"}]'::jsonb,
    '{"sources":[{"origin":"sys_prompt_template, sys_prompt_history, kkumz_ai_prompt_template","cycle":"실시간·상시","description":"Kkumz AI 프롬프트 마스터 및 변경 이력 원장"}],"destinations":[{"target":"SystemPromptHolder 캐시 및 Kkumz AI 스튜디오 파이프라인","timing":"저장·롤백 즉시","description":"재배포 없이 런타임 AI 생성 프롬프트 즉시 반영"}]}'::jsonb,
    '[{"name":"프롬프트 활성 적용률 (%)","formula":"(ACTIVE 상태 프롬프트 수 / 전체 등록 프롬프트 수) × 100","description":"전체 프롬프트 중 런타임 파이프라인에 활성 적용 중인 비율입니다."}]'::jsonb,
    '[{"title":"1단계. 카테고리 및 키워드 검색","description":"상단 검색 바에서 프롬프트 코드(BRAND_NAMING_8X 등)나 이름을 검색합니다."},{"title":"2단계. 프롬프트 편집 및 저장","description":"[편집] 모달에서 시스템/유저 프롬프트와 온도 설정을 수정하고 변경 사유와 함께 저장합니다."},{"title":"3단계. 테스트 실행 및 버전 관리","description":"[테스트] 드로어에서 샘플 변수로 결과를 검증하고 [이력] 모달에서 버전 롤백을 수행합니다."}]'::jsonb,
    '[{"type":"연관 화면","title":"아이디어·기획서 (/studio/ideas)","path":"/studio/ideas","description":"네이밍·로고·기능명세서 프롬프트가 실행되는 스튜디오 관리 화면"},{"type":"연관 화면","title":"생성 사이트 목록 (/deployment/sites)","path":"/deployment/sites","description":"사이트 프로비저닝 및 컨시어지 프롬프트가 적용되는 멀티사이트 목록"}]'::jsonb,
    '["유저 프롬프트 내 {{brandName}}, {{promptText}} 등의 변수는 런타임 호출 시 사용자의 스튜디오 입력값으로 자동 치환됩니다."]'::jsonb,
    '["순수 JSON 배열 또는 객체를 반환해야 하는 프롬프트는 출력 규칙 지침을 유지해야 파서 오류가 발생하지 않습니다."]'::jsonb,
    '[{"q":"기존 스튜디오 프롬프트와 어떻게 연동되나요?","a":"Kkumz의 8대 AI 프롬프트가 전사 표준 sys_prompt_template 원장에 통합되어 동일한 거버넌스 UI에서 버전 관리와 테스트를 수행할 수 있습니다."}]'::jsonb,
    '프롬프트(/system/prompt) 화면에서 Kkumz 8대 AI 프롬프트 템플릿과 버전 관리 방법을 안내해줘.',
    'ACTIVE',
    505
, 'ko-KR');

-- Bilingual en-US counterpart rows for sys_page_help
INSERT INTO sys_page_help (id, app_code, page_key, route_name, title, category, icon, summary, overview, features_json, lineage_json, formulas_json, steps_json, related_screens_json, tips_json, warnings_json, faq_json, ai_prompt_hint, status, sort_order, locale) VALUES
('help_kkumz_sys_prompt-en', 'KKUMZ', '/system/prompt', 'SysPromptView', 'Prompt', 'System Settings', 'ant-design:code-outlined', 'Manages enterprise standard prompt templates and version history for Kkumz AI Studio (naming, SVG logos, FRS specs, WebIDE repair, concierge, site provisioning).', '''Prompts'' is the governance screen managing system prompts, user templates, variable schemas, and output schemas for Kkumz''s 8 AI pipelines with live preview, LLM testing, and rollback.', '[{"name":"Manage 8 AI Studio Prompt Templates","description":"Manage stage-by-stage prompts for brand naming, vector logos, functional specs, build debugging, and concierge.","badge":"Template Mgmt"},{"name":"Live Rendering Preview & LLM Testing","description":"Inject sample variables to inspect rendered prompt & test run.","badge":"Run Tests"},{"name":"Inspect Version History & Rollback","description":"Restore instantly to auto-saved snapshots on prompt edits.","badge":"Version Rollback"}]'::jsonb, '{"sources":[{"origin":"sys_prompt_template, sys_prompt_history, kkumz_ai_prompt_template","cycle":"Real-Time / Always On","description":"Kkumz AI Prompt Master & Version Ledger"}],"destinations":[{"target":"SystemPromptHolder Cache & Kkumz AI Studio Pipeline","timing":"Immediate on Save / Rollback","description":"Hot-Reload Runtime AI Prompts Without Redeploy"}]}'::jsonb, '[{"name":"Active Prompt Adoption Rate (%)","formula":"(ACTIVE Prompts / Total Registered Prompts) * 100","description":"Ratio of prompts actively applied in runtime pipelines."}]'::jsonb, '[{"title":"Step 1. Search by Category & Keyword","description":"Search prompt code (e.g., BRAND_NAMING_8X) or name above."},{"title":"Step 2. Edit & Save Prompt","description":"Edit system/user prompts and temperature in the [Edit] modal and save with a change reason."},{"title":"Step 3. Run Tests & Manage Versions","description":"Verify outputs with sample variables in the [Test] drawer and roll back versions in the [History] modal."}]'::jsonb, '[{"type":"Related Screen","title":"Ideas & Specs (/studio/ideas)","path":"/studio/ideas","description":"Studio screen executing naming, logo, and spec prompts"},{"type":"Related Screen","title":"Generated Sites (/deployment/sites)","path":"/deployment/sites","description":"Multi-site list applying provisioning & concierge prompts"}]'::jsonb, '["Variables like {{brandName}} and {{promptText}} in user prompts are automatically substituted with Studio user inputs at runtime."]'::jsonb, '["Prompts expected to return pure JSON arrays or objects must keep output format rules intact to avoid parser errors."]'::jsonb, '[{"q":"How does this integrate with Studio prompts?","a":"Kkumz''s 8 AI prompts are unified into the enterprise standard sys_prompt_template ledger for consistent version control and testing in the governance UI."}]'::jsonb, 'Walk me through Kkumz''s 8 core AI prompt templates and version management on Prompts (/system/prompt).', 'ACTIVE', 505, 'en-US');

-- ============================================================================
-- Kkumz 시스템 안내 및 핵심 운영 화면 가이드 (SYSTEM + SCREEN)
-- ============================================================================
INSERT INTO "sys_page_help" (
  "id", "app_code", "help_type", "page_key", "route_name", "title", "category", "icon",
  "summary", "overview", "features_json", "lineage_json", "formulas_json",
  "steps_json", "related_screens_json", "tips_json", "warnings_json", "faq_json",
  "ai_prompt_hint", "status", "sort_order", "del_flag", "create_by", "create_time"
, "locale") VALUES
('help-kkumz-sys-overview', 'KKUMZ', 'SYSTEM', '/overview', 'KkumzSystemOverview', 'Kkumz 시스템 개요', '시스템 안내', 'ant-design:compass-outlined',
 'AI 창업 기획서 생성, 멀티사이트 브랜드 빌더·배포, WebIDE 빌드 관제 및 크리에이터 팀빌딩 커뮤니티를 통합 운영하는 플랫폼 콘솔입니다.',
 'Kkumz(꿈즈)는 창업가·메이커가 자연어 아이디어만으로 브랜드 기획서, 디자인 스키마, 쇼핑몰·매거진·예약 복합 사이트를 생성하고 라이브 배포·팀원 모집까지 원스톱으로 진행하는 AI 창업 스튜디오입니다. 본 관리 콘솔은 AI 생성 규칙·프롬프트 품질, 배포된 멀티사이트·빌드 로그·API 키, 프로젝트 팀빌딩 및 신고 모더레이션을 통합 관제합니다.',
 '[{"name":"AI 창업 기획서 및 생성 규칙 관리","badge":"AI 스튜디오","description":"메이커가 생성한 창업 기획서 현황과 단계별 AI 생성 규칙·프롬프트 템플릿을 관리합니다."},{"name":"멀티사이트 배포 및 WebIDE 빌드 관제","badge":"배포 엔진","description":"즉시 디자인 반영(SDUI) 및 커스텀 코드 번들 배포 사이트, 빌드 로그와 런타임 API 키를 통제합니다."},{"name":"SyncShop·SyncCMS 멀티사이트 연동","badge":"생태계 연계","description":"생성된 브랜드 사이트의 상품·예약·결제는 SyncShop, 매거진·폼 콘텐츠는 SyncCMS와 연동해 서빙합니다."},{"name":"프로젝트 팀빌딩 및 신뢰안전 모더레이션","badge":"커뮤니티","description":"창업 프로젝트 팀원 모집 현황을 관제하고 스팸·저작권 침해 신고를 심사·조치합니다."}]'::jsonb,
 '{"sources":[{"origin":"창업가 웹 포털(Kkumz Web)","cycle":"실시간","description":"아이디어 프롬프트 입력, 자산 업로드, 사이트 배포 요청, 팀원 모집 및 커뮤니티 신고"},{"origin":"SyncLLM·SyncCMS·SyncShop","cycle":"실시간 연동","description":"AI 기획·디자인 생성 추론 및 멀티사이트 콘텐츠·커머스 백엔드 연동"}],"destinations":[{"target":"라이브 브랜드 멀티사이트","timing":"배포 즉시","description":"승인·빌드 완료된 브랜드 스토어, 매거진, 예약 복합 사이트 실시간 퍼블리싱"},{"target":"신뢰안전 감사 및 운영 지표","timing":"실시간 기록","description":"대시보드 핵심 지표, 신고 심사 이력 및 작업 감사 로그 적재"}]}'::jsonb,
 '[]'::jsonb,
 '[{"title":"1. AI 생성 규칙·프롬프트 설정","description":"창업 기획서와 사이트 생성에 쓰이는 AI 생성 규칙 및 프롬프트를 관리합니다.","path":"/studio/prompts"},{"title":"2. 창업 기획서·사이트 검수","description":"생성된 창업 기획서와 배포 사이트의 상태 및 노출 정책을 점검합니다.","path":"/deployment/sites"},{"title":"3. 빌드 로그·API 키 관제","description":"WebIDE 커스텀 번들 빌드 오류와 외부 호출용 API 키 한도를 관리합니다.","path":"/deployment/builds"},{"title":"4. 커뮤니티·신고 모더레이션","description":"팀빌딩 프로젝트와 접수된 스팸·저작권 신고를 심사하고 조치합니다.","path":"/community/moderation"}]'::jsonb,
 '[{"type":"플랫폼 최고관리자","title":"대시보드","path":"/dashboard/analysis","description":"기획서 생성량, 사이트 배포 성공률 및 신고 대기 건수 종합 확인"},{"type":"스튜디오 운영자","title":"창업 기획서","path":"/studio/ideas","description":"메이커별 생성 기획서 검토 및 AI 산출 품질 모니터링"},{"type":"배포·인프라 담당","title":"사이트 목록","path":"/deployment/sites","description":"라이브 멀티사이트 배포 상태, 도메인 및 비공개 전환 제어"},{"type":"커뮤니티 모더레이터","title":"신고 관리","path":"/community/moderation","description":"게시물·사이트 신고 사유 심사 및 제재 조치 처리"}]'::jsonb,
 '["사이트 빌드 실패가 반복되는 경우 빌드 로그(/deployment/builds)에서 오류 단계를 먼저 확인한 뒤 AI 생성 규칙을 조정하세요.","외부 연동(SyncCMS·SyncShop) 연결 주소와 키는 시스템 환경설정(/system/config)에서 런타임에 점검·변경할 수 있습니다."]'::jsonb,
 '["본 Admin 콘솔은 플랫폼 운영·배포 관제·모더레이션을 담당하며, 창업가의 실제 아이디어 입력과 브랜드 사이트 편집은 Kkumz 크리에이터 웹 포털에서 진행합니다.","저작권·상표권 침해 신고가 확정된 사이트는 신고 관리(/community/moderation)에서 즉시 노출 중지 처리하여 법적 리스크를 차단하세요."]'::jsonb,
 '[{"q":"즉시 디자인 반영 배포(SDUI)와 코드 커스텀 번들 배포의 차이는 무엇인가요?","a":"즉시 디자인 반영 배포는 테마 토큰과 섹션 구성을 DB 스키마로 즉시 반영하며, 코드 커스텀 번들 배포는 WebIDE에서 편집한 코드를 빌드 파이프라인으로 패키징해 배포합니다."},{"q":"사이트 생성 시 상품이나 매거진 기능은 별도 구축이 필요한가요?","a":"아니요. SyncShop과 SyncCMS 멀티사이트 API가 자동 연동되어 쇼핑몰·매거진·예약 폼 기능이 즉시 제공됩니다."}]'::jsonb,
 '최근 빌드 실패 사이트 목록과 처리 대기 중인 커뮤니티 신고 건수를 요약해줘',
 'ACTIVE', 0, 0, 'admin', CURRENT_TIMESTAMP, 'ko-KR'),

('help-kkumz-scr-dash', 'KKUMZ', 'SCREEN', '/dashboard/analysis', 'KkumzDashboardAnalysis', '대시보드', '대시보드', 'ant-design:dashboard-outlined',
 '창업 기획서 생성 추이, 멀티사이트 배포 현황, 빌드 성공률 및 커뮤니티 신고 처리 현황을 한눈에 확인합니다.',
 '플랫폼 운영 지표와 장애·신고 대기 건수를 실시간 집계해 보여주는 Kkumz 통합 관제 대시보드입니다.',
 '[{"name":"핵심 지표 KPI 카드","badge":"실시간","description":"누적 기획서, 활성 배포 사이트, 빌드 성공률, 미처리 신고 건수를 즉시 확인합니다."},{"name":"스튜디오·배포 추이 분석","badge":"트렌드","description":"기간별 기획서 생성량과 사이트 유형별 분포를 비교합니다."}]'::jsonb,
 '{"sources":[{"origin":"창업 기획서·배포 사이트·빌드·신고 원장","cycle":"실시간 집계","description":"스튜디오 및 커뮤니티 운영 데이터 통합 집계"}],"destinations":[{"target":"운영 관제 대시보드","timing":"화면 조회 시","description":"KPI 카드 및 차트 시각화"}]}'::jsonb,
 '[]'::jsonb,
 '[{"title":"1단계. 상단 핵심 KPI 확인","description":"배포 실패율이나 미처리 신고 건수가 급증했는지 확인합니다."},{"title":"2단계. 이상 항목 상세 이동","description":"문제가 감지된 빌드 로그 또는 신고 관리 화면으로 이동해 조치합니다."}]'::jsonb,
 '[{"type":"후속 작업","title":"사이트 목록","path":"/deployment/sites","description":"배포된 멀티사이트 상태 점검"},{"type":"후속 작업","title":"신고 관리","path":"/community/moderation","description":"미처리 커뮤니티 신고 심사"}]'::jsonb,
 '["매일 업무 시작 시 빌드 실패 건수와 미처리 신고 건수를 우선 점검하세요."]'::jsonb,
 '[]'::jsonb,
 '[]'::jsonb,
 '오늘 대시보드의 주요 운영 지표와 우선 조치가 필요한 항목을 정리해줘',
 'ACTIVE', 1, 0, 'admin', CURRENT_TIMESTAMP, 'ko-KR');

-- Bilingual en-US counterpart rows for sys_page_help
INSERT INTO "sys_page_help" ("id", "app_code", "help_type", "page_key", "route_name", "title", "category", "icon", "summary", "overview", "features_json", "lineage_json", "formulas_json", "steps_json", "related_screens_json", "tips_json", "warnings_json", "faq_json", "ai_prompt_hint", "status", "sort_order", "del_flag", "create_by", "create_time", "locale") VALUES
('help-kkumz-sys-overview-en', 'KKUMZ', 'SYSTEM', '/overview', 'KkumzSystemOverview', 'Kkumz System Overview', 'System Guides', 'ant-design:compass-outlined', 'Unified platform console operating AI startup blueprints, multi-site brand builder/deployment, WebIDE build control, and creator communities.', 'Kkumz is an AI startup studio letting founders and makers generate brand blueprints, design schemas, and integrated mall/magazine/booking sites from natural-language ideas through live deployment and team building; this admin console governs AI rules, prompts, multi-sites, build logs, API keys, team listings, and moderation.', '[{"name":"AI Startup Specs & Generation Rules","badge":"AI Studio","description":"Manage maker startup specs and per-stage AI generation rules."},{"name":"Multi-Site Deploy & WebIDE Build Control","badge":"Deploy Engine","description":"Control instant design sync (SDUI) and custom code bundle deployment sites, build logs, and runtime API keys."},{"name":"SyncShop & SyncCMS Multi-Site Integration","badge":"Ecosystem Sync","description":"Products, reservations, and payments on generated brand sites are served via SyncShop, while magazine and form content use SyncCMS."},{"name":"Project Team Building & Trust Moderation","badge":"Community","description":"Monitor startup team recruitment & review spam/copyright flags."}]'::jsonb, '{"sources":[{"origin":"Founder Web Portal (Kkumz Web)","cycle":"Real-Time","description":"Idea prompts, asset uploads, deploys, recruitment & reports"},{"origin":"SyncLLM·SyncCMS·SyncShop","cycle":"Real-Time Integration","description":"AI planning/design inference & multi-site CMS/commerce sync"}],"destinations":[{"target":"Live Brand Multi-Sites","timing":"Immediate on Deploy","description":"Live publishing of approved store, magazine & booking sites"},{"target":"Trust & Safety Audit Metrics","timing":"Real-Time Recording","description":"Store dashboard KPIs, report reviews, and audit logs"}]}'::jsonb, '[]'::jsonb, '[{"title":"1. Configure AI Rules & Prompts","description":"Manage AI generation rules and prompts for specs and sites.","path":"/studio/prompts"},{"title":"2. Review Startup Specs & Sites","description":"Check generated startup specs, deployed sites & visibility.","path":"/deployment/sites"},{"title":"3. Control Build Logs & API Keys","description":"Manage WebIDE custom bundle errors and external API quotas.","path":"/deployment/builds"},{"title":"4. Community & Report Moderation","description":"Review team-building projects and spam/copyright reports.","path":"/community/moderation"}]'::jsonb, '[{"type":"Platform Super Admin","title":"Dashboard","path":"/dashboard/analysis","description":"Overview of spec volume, site deploy rate & pending reports"},{"type":"Studio Operator","title":"Startup Plan","path":"/studio/ideas","description":"Review Maker Specs & Monitor AI Output Quality"},{"type":"Deployment & Infra Owner","title":"Site List","path":"/deployment/sites","description":"Control live multi-site deploy status, domain & visibility"},{"type":"Community Moderator","title":"Reports Moderation","path":"/community/moderation","description":"Review Post / Site Reports & Apply Sanctions"}]'::jsonb, '["If site builds fail repeatedly, check the failing stage in Build Logs (/deployment/builds) first before adjusting AI generation rules.","External integration URLs and keys (SyncCMS, SyncShop) can be checked and updated at runtime in System Settings (/system/config)."]'::jsonb, '["This Admin console governs platform ops, deployment monitoring, and moderation; founders enter ideas and edit brand sites on the Kkumz Creator Web Portal.","Immediately suspend display of sites with confirmed copyright or trademark claims in Moderation (/community/moderation) to mitigate legal risk."]'::jsonb, '[{"q":"How does Instant Design Deploy (SDUI) differ from Custom Bundle?","a":"Instant design sync (SDUI) persists theme tokens and sections directly to DB schemas, whereas custom code bundle deploy packages WebIDE code via the build pipeline."},{"q":"Do store or magazine features require separate setup on site gen?","a":"No. SyncShop and SyncCMS multi-site APIs integrate automatically so storefront, magazine, and booking forms work immediately."}]'::jsonb, 'Summarize recent failed site builds and open community reports', 'ACTIVE', 0, 0, 'admin', CURRENT_TIMESTAMP, 'en-US'),
('help-kkumz-scr-dash-en', 'KKUMZ', 'SCREEN', '/dashboard/analysis', 'KkumzDashboardAnalysis', 'Dashboard', 'Dashboard', 'ant-design:dashboard-outlined', 'View startup blueprint trends, multi-site deployments, build success rates, and pending community moderation reports at a glance.', 'Unified Kkumz operations dashboard aggregating platform KPIs, outages, and pending moderation reports in real time.', '[{"name":"Core Metrics KPI Cards","badge":"Real-Time","description":"Check cumulative specs, live sites, build pass & open reports."},{"name":"Studio & Deployment Trend Analytics","badge":"Trend","description":"Compare spec volume by period and site type breakdown."}]'::jsonb, '{"sources":[{"origin":"Specs, Deployed Sites, Builds & Reports","cycle":"Real-Time Aggregation","description":"Unified Rollup of Studio & Community Ops"}],"destinations":[{"target":"Operations Control Dashboard","timing":"On Screen View","description":"KPI Cards & Chart Visualization"}]}'::jsonb, '[]'::jsonb, '[{"title":"Step 1. Review Top Core KPIs","description":"Check for spikes in build failures or pending reports."},{"title":"Step 2. Drill Down into Anomalies","description":"Navigate to Build Logs or Reports to resolve detected issues."}]'::jsonb, '[{"type":"Follow-up Action","title":"Site List","path":"/deployment/sites","description":"Inspect Deployed Multi-Site Status"},{"type":"Follow-up Action","title":"Reports Moderation","path":"/community/moderation","description":"Review Pending Community Reports"}]'::jsonb, '["Review failed builds and pending reports at start of each day."]'::jsonb, '[]'::jsonb, '[]'::jsonb, 'Summarize today''s dashboard KPIs and priority action items', 'ACTIVE', 1, 0, 'admin', CURRENT_TIMESTAMP, 'en-US');

-- ============================================================================
-- Kkumz 도메인 주요 운영 화면 가이드 보강 (help_type = 'SCREEN')
-- ============================================================================
INSERT INTO "sys_page_help" (
  "id", "app_code", "help_type", "page_key", "route_name", "title", "category", "icon",
  "summary", "overview", "features_json", "lineage_json", "formulas_json",
  "steps_json", "related_screens_json", "tips_json", "warnings_json", "faq_json",
  "ai_prompt_hint", "status", "sort_order", "del_flag", "create_by", "create_time"
, "locale") VALUES
('help-kkumz-scr-ideas', 'KKUMZ', 'SCREEN', '/studio/ideas', 'KkumzStudioIdeas', '창업 기획서', 'AI 스튜디오', 'ant-design:bulb-outlined',
 '메이커가 생성한 AI 창업 기획서 목록을 조회하고 브랜드 컨셉, 사이트 유형 및 생성 상태를 검수합니다.',
 '창업가 웹 포털에서 입력된 아이디어로부터 생성된 브랜드 기획서와 기능 추천 결과를 조회·관리하는 화면입니다.',
 '[{"name":"기획서 조건 검색 및 상태 필터","badge":"조회","description":"사이트 유형(쇼핑몰·브랜드·복합), 작성자, 상태별로 기획서를 필터링합니다."},{"name":"기획서 상세 및 연결 사이트 확인","badge":"검수","description":"AI가 생성한 브랜드 스토리, 레이아웃 구성과 배포 연결 여부를 확인합니다."}]'::jsonb,
 '{"sources":[{"origin":"Kkumz 크리에이터 스튜디오","cycle":"실시간","description":"아이디어 입력 및 AI 기획서 생성 결과"}],"destinations":[{"target":"사이트 목록 (/deployment/sites)","timing":"배포 실행 시","description":"확정된 기획서 기반 멀티사이트 프로비저닝"}]}'::jsonb,
 '[]'::jsonb,
 '[{"title":"1단계. 유형·상태 필터 조회","description":"상단 검색 바에서 사이트 유형이나 키워드로 기획서를 조회합니다."},{"title":"2단계. 기획서 상세 검수","description":"대상 행을 클릭해 생성된 섹션 구성과 추천 기능을 확인합니다."}]'::jsonb,
 '[{"type":"연관 화면","title":"AI 생성 규칙","path":"/studio/prompts","description":"기획서 생성 품질 제어 규칙 편집"},{"type":"후속 화면","title":"사이트 목록","path":"/deployment/sites","description":"기획서로부터 배포된 사이트 관리"}]'::jsonb,
 '["생성 품질이 낮은 카테고리가 반복되면 AI 생성 규칙(/studio/prompts)에서 해당 업종 가이드를 보완하세요."]'::jsonb,
 '["이미 라이브 배포와 연결된 기획서를 삭제하면 연관 사이트 메타데이터에 영향을 줄 수 있습니다."]'::jsonb,
 '[]'::jsonb,
 '최근 생성된 창업 기획서의 사이트 유형별 분포와 품질 이슈를 요약해줘',
 'ACTIVE', 2, 0, 'admin', CURRENT_TIMESTAMP, 'ko-KR'),

('help-kkumz-scr-prompts', 'KKUMZ', 'SCREEN', '/studio/prompts', 'KkumzStudioPrompts', 'AI 생성 규칙', 'AI 스튜디오', 'ant-design:sliders-outlined',
 '창업 기획서, 브랜드 디자인, 초기 콘텐츠 및 코드 패치에 적용되는 스튜디오 AI 생성 규칙을 관리합니다.',
 '업종별 디자인 아키타입, 컴포넌트 추천 기준 및 단계별 스튜디오 AI 생성 정책을 편집하고 활성화 상태를 제어하는 화면입니다.',
 '[{"name":"단계별 AI 생성 규칙 편집","badge":"품질 제어","description":"기획·브랜딩·콘텐츠 생성 단계별 지침과 제약 조건을 조정합니다."},{"name":"활성 상태 즉시 전환","badge":"실시간 반영","description":"규칙 저장 즉시 신규 스튜디오 생성 요청에 반영됩니다."}]'::jsonb,
 '{"sources":[{"origin":"스튜디오 AI 생성 규칙 설정","cycle":"실시간","description":"단계별 생성 정책 및 아키타입 기준"}],"destinations":[{"target":"Kkumz AI 생성 파이프라인","timing":"저장 즉시","description":"창업 기획서 및 사이트 초기 콘텐츠 생성 품질 제어"}]}'::jsonb,
 '[]'::jsonb,
 '[{"title":"1단계. 대상 규칙 검색","description":"생성 단계나 규칙명으로 수정할 항목을 찾습니다."},{"title":"2단계. 규칙 수정 및 저장","description":"지침 내용을 보완하고 저장해 다음 생성 요청부터 반영합니다."}]'::jsonb,
 '[{"type":"연관 화면","title":"프롬프트","path":"/system/prompt","description":"시스템 공통 프롬프트 템플릿 및 버전 이력 관리"}]'::jsonb,
 '["규칙 수정 전 기존 본문을 별도 메모하거나 프롬프트 화면의 버전 이력을 활용하세요."]'::jsonb,
 '["필수 출력 JSON 구조 지침을 삭제하면 스튜디오 화면 렌더링 파싱 오류가 발생할 수 있습니다."]'::jsonb,
 '[]'::jsonb,
 '현재 활성화된 스튜디오 AI 생성 규칙 목록과 역할을 정리해줘',
 'ACTIVE', 3, 0, 'admin', CURRENT_TIMESTAMP, 'ko-KR'),

('help-kkumz-scr-sites', 'KKUMZ', 'SCREEN', '/deployment/sites', 'KkumzDeploymentSites', '사이트 목록', '멀티사이트 배포', 'ant-design:global-outlined',
 '배포된 브랜드 멀티사이트의 도메인, 배포 모드, 공개 상태 및 SyncShop·SyncCMS 연동 현황을 관리합니다.',
 '메이커가 발행한 모든 쇼핑몰·브랜드 웹·복합 사이트의 가동 상태를 점검하고 공개·중지 제어 및 배포 정보를 관리하는 화면입니다.',
 '[{"name":"사이트 상태 및 공개 제어","badge":"운영 제어","description":"라이브 사이트의 공개·비공개 전환과 배포 모드(SDUI/커스텀 번들)를 관리합니다."},{"name":"도메인 및 연동 상태 점검","badge":"연동 확인","description":"각 사이트의 접속 주소와 커머스·CMS 연동 상태를 확인합니다."}]'::jsonb,
 '{"sources":[{"origin":"배포 사이트 마스터","cycle":"실시간","description":"스튜디오에서 생성·발행된 사이트 메타데이터"}],"destinations":[{"target":"퍼블릭 멀티사이트 라우터","timing":"상태 변경 즉시","description":"외부 방문객 접근 허용 및 차단 제어"}]}'::jsonb,
 '[]'::jsonb,
 '[{"title":"1단계. 사이트 검색 및 필터","description":"사이트명, 유형, 배포 상태로 대상 사이트를 조회합니다."},{"title":"2단계. 상세 점검 및 상태 조치","description":"도메인·배포 모드를 확인하고 필요 시 비공개 전환 또는 재배포를 진행합니다."}]'::jsonb,
 '[{"type":"후속 화면","title":"빌드 로그","path":"/deployment/builds","description":"사이트별 빌드 실행 및 오류 로그 상세 조회"},{"type":"연관 화면","title":"신고 관리","path":"/community/moderation","description":"신고 접수된 사이트 심사 및 노출 중지"}]'::jsonb,
 '["신고가 접수된 사이트는 상세 확인 후 임시 비공개로 전환한 뒤 심사를 진행할 수 있습니다."]'::jsonb,
 '["운영 중인 쇼핑몰 사이트를 중지하면 방문객 결제와 예약 접근이 즉시 차단됩니다."]'::jsonb,
 '[]'::jsonb,
 '현재 라이브 배포 중인 사이트 목록과 최근 배포 오류가 발생한 사이트를 알려줘',
 'ACTIVE', 4, 0, 'admin', CURRENT_TIMESTAMP, 'ko-KR'),

('help-kkumz-scr-builds', 'KKUMZ', 'SCREEN', '/deployment/builds', 'KkumzDeploymentBuilds', '빌드 로그', '멀티사이트 배포', 'ant-design:code-outlined',
 'WebIDE 커스텀 번들 빌드 실행 이력, 소요 시간 및 실패 오류 로그를 상세 조회합니다.',
 '커스텀 코드 편집 후 실행된 사이트 빌드 파이프라인의 성공·실패 상태와 단계별 콘솔 로그를 추적하는 진단 화면입니다.',
 '[{"name":"빌드 상태별 필터링","badge":"진단","description":"성공, 실패, 진행 중 상태와 사이트별로 빌드 이력을 필터링합니다."},{"name":"실패 원인 콘솔 로그 열람","badge":"트러블슈팅","description":"컴파일·번들 단계 오류 메시지를 확인해 코드 패치 원인을 파악합니다."}]'::jsonb,
 '{"sources":[{"origin":"WebIDE 샌드박스 빌드 러너","cycle":"빌드 실행 시","description":"번들 빌드 상태 및 출력 로그"}],"destinations":[{"target":"사이트 배포 이력 및 AI 패치","timing":"빌드 완료 시","description":"성공 번들 배포 또는 실패 시 빌드 수정 가이드 제공"}]}'::jsonb,
 '[]'::jsonb,
 '[{"title":"1단계. 실패 빌드 필터 조회","description":"상태 필터에서 실패 건을 선택해 문제 빌드를 선별합니다."},{"title":"2단계. 상세 로그 확인","description":"행 액션에서 로그 보기를 열어 오류 원인과 발생 파일을 확인합니다."}]'::jsonb,
 '[{"type":"선행 화면","title":"사이트 목록","path":"/deployment/sites","description":"대상 사이트의 배포 모드 및 설정 확인"}]'::jsonb,
 '["동일 오류 패턴이 반복되는 빌드는 AI 빌드 패치 기능 실행 이력을 함께 확인하세요."]'::jsonb,
 '[]'::jsonb,
 '[]'::jsonb,
 '최근 실패한 사이트 빌드 로그의 주요 원인을 분류해줘',
 'ACTIVE', 5, 0, 'admin', CURRENT_TIMESTAMP, 'ko-KR'),

('help-kkumz-scr-apikeys', 'KKUMZ', 'SCREEN', '/deployment/api-keys', 'KkumzDeploymentApiKeys', 'API 키', '멀티사이트 배포', 'ant-design:key-outlined',
 '배포된 멀티사이트와 외부 클라이언트가 Kkumz 런타임 API를 호출할 때 사용하는 액세스 키와 분당 호출 한도를 관리합니다.',
 '사이트별 API 액세스 키 발급, 회수, 만료일 및 분당 호출 제한(RPM) 정책을 통제하는 인증 관리 화면입니다.',
 '[{"name":"사이트 전용 API 키 발급·회수","badge":"인증","description":"사이트 단위로 키를 발급하고 유출 의심 시 즉시 비활성화·회수합니다."},{"name":"분당 호출 한도(RPM) 제어","badge":"트래픽 보호","description":"과도한 외부 요청을 차단하기 위한 키별 호출 한도를 설정합니다."}]'::jsonb,
 '{"sources":[{"origin":"사이트 API 키 원장","cycle":"실시간","description":"발급 키, 상태, 만료일 및 RPM 설정"}],"destinations":[{"target":"Kkumz 공개 API 인증 필터","timing":"저장 즉시","description":"실시간 토큰 검증 및 Rate Limit 적용"}]}'::jsonb,
 '[]'::jsonb,
 '[{"title":"1단계. 발급 키 현황 조회","description":"사이트명이나 활성 상태로 등록된 API 키를 확인합니다."},{"title":"2단계. 신규 발급 또는 한도 조정","description":"신규 키를 발급하거나 RPM 한도·만료일을 수정합니다."}]'::jsonb,
 '[{"type":"연관 화면","title":"시스템 환경설정","path":"/system/config","description":"기본 분당 호출 한도 및 공개 Base URL 확인"}]'::jsonb,
 '["발급 직후에만 원문 키가 노출되므로 안전한 비밀 저장소에 보관하세요."]'::jsonb,
 '["활성 키를 회수하면 해당 키를 사용하는 라이브 사이트의 동적 데이터 호출이 즉시 차단됩니다."]'::jsonb,
 '[]'::jsonb,
 '만료 임박했거나 비활성화된 멀티사이트 API 키 목록을 확인해줘',
 'ACTIVE', 6, 0, 'admin', CURRENT_TIMESTAMP, 'ko-KR'),

('help-kkumz-scr-projects', 'KKUMZ', 'SCREEN', '/community/projects', 'KkumzCommunityProjects', '프로젝트·팀원', '커뮤니티 운영', 'ant-design:team-outlined',
 '창업 프로젝트 팀빌딩 모집 공고, 직군별 합류 현황 및 협업 상태를 관리합니다.',
 '메이커와 협업 개발자·디자이너·마케터가 참여하는 창업 프로젝트 팀빌딩 목록을 조회하고 허위·부적절 모집을 관리하는 화면입니다.',
 '[{"name":"팀빌딩 프로젝트 현황 조회","badge":"커뮤니티","description":"모집 직군, 참여 인원, 진행 상태별로 프로젝트를 검색합니다."},{"name":"노출 상태 및 모집 관리","badge":"운영","description":"정책 위반 모집 공고를 비공개 처리하거나 마감 상태를 조정합니다."}]'::jsonb,
 '{"sources":[{"origin":"커뮤니티 팀빌딩 게시판","cycle":"실시간","description":"창업가 모집 공고 및 합류 신청 내역"}],"destinations":[{"target":"Kkumz 커뮤니티 광장","timing":"변경 즉시","description":"모집 공고 노출 및 참여 상태 반영"}]}'::jsonb,
 '[]'::jsonb,
 '[{"title":"1단계. 모집 프로젝트 조회","description":"직군·상태 필터로 진행 중인 프로젝트를 확인합니다."},{"title":"2단계. 상세 검토 및 조치","description":"모집 조건을 확인하고 필요 시 노출 상태를 조정합니다."}]'::jsonb,
 '[{"type":"연관 화면","title":"신고 관리","path":"/community/moderation","description":"허위 모집·스팸 신고 접수 건 심사"}]'::jsonb,
 '["신규 모집 공고 중 신고 이력이 있는 계정의 게시물을 우선 검토하세요."]'::jsonb,
 '[]'::jsonb,
 '[]'::jsonb,
 '현재 활발히 팀원을 모집 중인 창업 프로젝트 현황을 요약해줘',
 'ACTIVE', 7, 0, 'admin', CURRENT_TIMESTAMP, 'ko-KR'),

('help-kkumz-scr-moderation', 'KKUMZ', 'SCREEN', '/community/moderation', 'KkumzCommunityModeration', '신고 관리', '커뮤니티 운영', 'ant-design:safety-outlined',
 '커뮤니티 게시물과 배포 사이트에 접수된 스팸, 저작권 침해, 허위 모집 신고를 심사하고 제재 조치를 처리합니다.',
 '신뢰안전 모더레이터가 사용자 신고 사유와 증빙을 검토해 기각, 콘텐츠 숨김, 사이트 비공개 등 제재를 집행하고 처리 이력을 기록하는 화면입니다.',
 '[{"name":"신고 사유별 대기열 관리","badge":"모더레이션","description":"스팸·저작권 침해·허위 정보 등 사유와 처리 상태별로 신고를 분류합니다."},{"name":"원클릭 심사 및 조치 기록","badge":"신뢰안전","description":"심사 결과와 조치 사유를 기록하고 대상자에게 안내 알림을 발송합니다."}]'::jsonb,
 '{"sources":[{"origin":"사용자 신고 접수","cycle":"실시간","description":"커뮤니티 게시물 및 라이브 사이트 신고 데이터"}],"destinations":[{"target":"게시물·사이트 노출 제어 및 알림 발송","timing":"심사 확정 즉시","description":"제재 반영 및 심사 결과 통보"}]}'::jsonb,
 '[]'::jsonb,
 '[{"title":"1단계. 미처리 신고 조회","description":"처리 대기 필터를 선택해 우선 심사가 필요한 신고를 확인합니다."},{"title":"2단계. 사유·증빙 검토 및 조치 확정","description":"신고 대상 콘텐츠를 확인한 뒤 기각 또는 제재 조치를 확정합니다."}]'::jsonb,
 '[{"type":"연관 화면","title":"사이트 목록","path":"/deployment/sites","description":"제재 대상 사이트 상태 확인"},{"type":"연관 화면","title":"프로젝트·팀원","path":"/community/projects","description":"신고된 팀빌딩 공고 확인"}]'::jsonb,
 '["저작권·상표권 침해 신고는 접수 즉시 우선 심사해 분쟁 확산을 방지하세요."]'::jsonb,
 '["제재 확정 시 작성자 또는 사이트 운영자에게 알림이 발송되므로 조치 사유를 객관적으로 기록하세요."]'::jsonb,
 '[]'::jsonb,
 '현재 심사 대기 중인 신고 목록을 사유별로 분류해 요약해줘',
 'ACTIVE', 8, 0, 'admin', CURRENT_TIMESTAMP, 'ko-KR');

-- Bilingual en-US counterpart rows for sys_page_help
INSERT INTO "sys_page_help" ("id", "app_code", "help_type", "page_key", "route_name", "title", "category", "icon", "summary", "overview", "features_json", "lineage_json", "formulas_json", "steps_json", "related_screens_json", "tips_json", "warnings_json", "faq_json", "ai_prompt_hint", "status", "sort_order", "del_flag", "create_by", "create_time", "locale") VALUES
('help-kkumz-scr-ideas-en', 'KKUMZ', 'SCREEN', '/studio/ideas', 'KkumzStudioIdeas', 'Startup Plan', 'AI Studio', 'ant-design:bulb-outlined', 'Browse AI startup blueprints created by makers and review brand concepts, site types, and generation status.', 'Screen for browsing and managing brand blueprints and feature recommendations generated from founder portal ideas.', '[{"name":"Spec Criteria Search & Status Filter","badge":"Search","description":"Filter specs by site type (Store/Brand/Hybrid), author & state."},{"name":"Inspect Spec Details & Linked Sites","badge":"Inspection","description":"Review AI brand story, layout structure & deploy linkage."}]'::jsonb, '{"sources":[{"origin":"Kkumz Creator Studio","cycle":"Real-Time","description":"Idea Input & AI Functional Spec Output"}],"destinations":[{"target":"Site List (/deployment/sites)","timing":"On Deploy Execution","description":"Multi-Site Provisioning from Finalized Spec"}]}'::jsonb, '[]'::jsonb, '[{"title":"Step 1. Filter by Type & Status","description":"Search specs in top bar by site type or keyword."},{"title":"Step 2. Review Spec in Detail","description":"Click a row to inspect generated sections and features."}]'::jsonb, '[{"type":"Related Screen","title":"AI Generation Rules","path":"/studio/prompts","description":"Edit Spec Generation Quality Rules"},{"type":"Follow-up Screen","title":"Site List","path":"/deployment/sites","description":"Manage Sites Deployed from Specs"}]'::jsonb, '["If generation quality is repeatedly low for a category, enhance that industry''s guidelines in AI Generation Rules (/studio/prompts)."]'::jsonb, '["Deleting a blueprint already linked to a live deployment may affect associated site metadata."]'::jsonb, '[]'::jsonb, 'Summarize recent startup specs by site type and quality issues', 'ACTIVE', 2, 0, 'admin', CURRENT_TIMESTAMP, 'en-US'),
('help-kkumz-scr-prompts-en', 'KKUMZ', 'SCREEN', '/studio/prompts', 'KkumzStudioPrompts', 'AI Generation Rules', 'AI Studio', 'ant-design:sliders-outlined', 'Manage Studio AI generation rules applied to startup blueprints, brand designs, initial content, and code patches.', 'Screen for editing industry design archetypes, component recommendation criteria, and stage-by-stage Studio AI generation policies.', '[{"name":"Edit Per-Stage AI Generation Rules","badge":"Quality Control","description":"Tune per-stage guidelines and constraints for AI generation."},{"name":"Instant Active Status Toggle","badge":"Real-Time Sync","description":"Saved rules apply immediately to new Studio runs."}]'::jsonb, '{"sources":[{"origin":"Configure Studio AI Generation Rules","cycle":"Real-Time","description":"Per-Stage Generation Policy & Archetypes"}],"destinations":[{"target":"Kkumz AI Generation Pipeline","timing":"Immediate on Save","description":"Quality Control for Specs & Initial Site Content"}]}'::jsonb, '[]'::jsonb, '[{"title":"Step 1. Search Target Rules","description":"Find items to edit by stage or rule name."},{"title":"Step 2. Edit & Save Rules","description":"Refine rules and save to apply to subsequent generations."}]'::jsonb, '[{"type":"Related Screen","title":"Prompt","path":"/system/prompt","description":"Manage System Prompt Templates & Versions"}]'::jsonb, '["Note prior content or use Prompt version history before edits."]'::jsonb, '["Removing required output JSON schema instructions may cause parsing errors when rendering the Studio screen."]'::jsonb, '[]'::jsonb, 'List active Studio AI generation rules and summarize roles', 'ACTIVE', 3, 0, 'admin', CURRENT_TIMESTAMP, 'en-US'),
('help-kkumz-scr-sites-en', 'KKUMZ', 'SCREEN', '/deployment/sites', 'KkumzDeploymentSites', 'Site List', 'Multi-Site Deployment', 'ant-design:global-outlined', 'Manage deployed brand multi-site domains, deployment modes, visibility status, and SyncShop/SyncCMS integrations.', 'Screen for checking uptime, controlling public/suspended states, and managing deployments across all maker-published malls and brand sites.', '[{"name":"Site Status & Visibility Control","badge":"Operations Control","description":"Control live site visibility and mode (SDUI / custom bundle)."},{"name":"Inspect Domains & Sync Status","badge":"Verify Connection","description":"Check each site''s URL and commerce/CMS integration health."}]'::jsonb, '{"sources":[{"origin":"Deployed Sites Master","cycle":"Real-Time","description":"Metadata of Sites Generated in Studio"}],"destinations":[{"target":"Public Multi-Site Router","timing":"Immediate on Status Change","description":"Control External Visitor Allow & Block"}]}'::jsonb, '[]'::jsonb, '[{"title":"Step 1. Search & Filter Sites","description":"Query target sites by site name, type, and deploy status."},{"title":"Step 2. Inspect Details & Update Status","description":"Verify domain/deploy mode and toggle private or redeploy."}]'::jsonb, '[{"type":"Follow-up Screen","title":"Build Logs","path":"/deployment/builds","description":"Inspect Per-Site Build Runs & Error Logs"},{"type":"Related Screen","title":"Reports Moderation","path":"/community/moderation","description":"Review Reported Sites & Suspend Exposure"}]'::jsonb, '["For reported sites, review details and temporarily set them to private before conducting moderation review."]'::jsonb, '["Suspending a live store blocks visitor checkout & bookings."]'::jsonb, '[]'::jsonb, 'List live deployed sites and any sites with recent build errors', 'ACTIVE', 4, 0, 'admin', CURRENT_TIMESTAMP, 'en-US'),
('help-kkumz-scr-builds-en', 'KKUMZ', 'SCREEN', '/deployment/builds', 'KkumzDeploymentBuilds', 'Build Logs', 'Multi-Site Deployment', 'ant-design:code-outlined', 'Inspect custom WebIDE bundle build history, execution duration, and failure error logs in detail.', 'Diagnostic screen tracking site build pipeline success/failure status and stage-by-stage console logs after custom code edits.', '[{"name":"Filter by Build Status","badge":"Diagnose","description":"Filter build history by site and Success/Failed/Running state."},{"name":"View Failure Cause Console Logs","badge":"Troubleshooting","description":"Inspect compile/bundle error messages to pinpoint fix causes."}]'::jsonb, '{"sources":[{"origin":"WebIDE Sandbox Build Runner","cycle":"On Build Start","description":"Bundle Build Status & Output Logs"}],"destinations":[{"target":"Site Deploy History & AI Patches","timing":"On Build Complete","description":"Deploy Passed Bundles or Show Build Fix Guide"}]}'::jsonb, '[]'::jsonb, '[{"title":"Step 1. Filter Failed Builds","description":"Filter by Failed status to isolate broken builds."},{"title":"Step 2. Check Detailed Logs","description":"Open View Logs from row actions to check errors and file paths."}]'::jsonb, '[{"type":"Prerequisite Screen","title":"Site List","path":"/deployment/sites","description":"Check Target Site Deploy Mode & Config"}]'::jsonb, '["For recurring build errors, check AI Build Patch history too."]'::jsonb, '[]'::jsonb, '[]'::jsonb, 'Classify top causes of recent failed site builds', 'ACTIVE', 5, 0, 'admin', CURRENT_TIMESTAMP, 'en-US'),
('help-kkumz-scr-apikeys-en', 'KKUMZ', 'SCREEN', '/deployment/api-keys', 'KkumzDeploymentApiKeys', 'API Key', 'Multi-Site Deployment', 'ant-design:key-outlined', 'Manage access keys and per-minute rate limits used by deployed multi-sites and external clients calling Kkumz runtime APIs.', 'Auth management screen controlling per-site API access key issuance, revocation, expiration, and per-minute rate limits (RPM).', '[{"name":"Issue & Revoke Site-Specific API Keys","badge":"Authentication","description":"Issue per-site keys and instantly revoke on suspected leak."},{"name":"Enforce Requests-per-Minute (RPM) Limit","badge":"Traffic Protection","description":"Set per-key rate limits to block excessive external calls."}]'::jsonb, '{"sources":[{"origin":"Site API Key Ledger","cycle":"Real-Time","description":"Configure Key, Status, Expiry & RPM Limit"}],"destinations":[{"target":"Kkumz Public API Auth Filter","timing":"Immediate on Save","description":"Real-Time Token Auth & Rate Limit Enforce"}]}'::jsonb, '[]'::jsonb, '[{"title":"Step 1. Check Issued Key Status","description":"Check registered API keys by site name or active status."},{"title":"Step 2. Issue New Key or Adjust Quota","description":"Issue new keys or update RPM limits and expiry."}]'::jsonb, '[{"type":"Related Screen","title":"System Configuration","path":"/system/config","description":"Check Default RPM Limits & Public Base URL"}]'::jsonb, '["Raw key shows only once on creation; store in a secret vault."]'::jsonb, '["Revoking an active key immediately blocks dynamic data requests from live sites using that key."]'::jsonb, '[]'::jsonb, 'List expiring or inactive multi-site API keys', 'ACTIVE', 6, 0, 'admin', CURRENT_TIMESTAMP, 'en-US'),
('help-kkumz-scr-projects-en', 'KKUMZ', 'SCREEN', '/community/projects', 'KkumzCommunityProjects', 'Projects & Team', 'Community Operations', 'ant-design:team-outlined', 'Manage startup team recruitment posts, roles & collaboration.', 'Browse startup team-building listings connecting makers with developers, designers, and marketers, and moderate fraudulent posts.', '[{"name":"Query Team Building Projects","badge":"Community","description":"Search projects by open roles, team size, and status."},{"name":"Display Status & Recruitment Mgmt","badge":"Operations","description":"Hide policy-violating recruitment posts or close status."}]'::jsonb, '{"sources":[{"origin":"Community Team Building Board","cycle":"Real-Time","description":"Founder Recruitment & Join Applications"}],"destinations":[{"target":"Kkumz Community Plaza","timing":"Immediate on Change","description":"Publish Recruitment Posts & Track Status"}]}'::jsonb, '[]'::jsonb, '[{"title":"Step 1. Query Recruiting Projects","description":"Inspect active projects by role and status."},{"title":"Step 2. Review & Take Action","description":"Check terms and adjust visibility if needed."}]'::jsonb, '[{"type":"Related Screen","title":"Reports Moderation","path":"/community/moderation","description":"Review Fraudulent Post & Spam Reports"}]'::jsonb, '["Prioritize reviewing new posts from accounts with prior reports."]'::jsonb, '[]'::jsonb, '[]'::jsonb, 'Summarize startup projects currently recruiting team members', 'ACTIVE', 7, 0, 'admin', CURRENT_TIMESTAMP, 'en-US'),
('help-kkumz-scr-moderation-en', 'KKUMZ', 'SCREEN', '/community/moderation', 'KkumzCommunityModeration', 'Reports Moderation', 'Community Operations', 'ant-design:safety-outlined', 'Review spam, copyright infringement, and fraudulent recruitment reports on community posts and deployed sites and apply sanctions.', 'Screen where trust & safety moderators review user reports and evidence, enforce sanctions (dismiss, hide, suspend site), and log actions.', '[{"name":"Queue Management by Report Reason","badge":"Moderation","description":"Classify reports by reason (spam, copyright, fraud) & status."},{"name":"1-Click Review & Action Logging","badge":"Trust & Safety","description":"Record review verdict and reason, then send notice to user."}]'::jsonb, '{"sources":[{"origin":"Receive User Report","cycle":"Real-Time","description":"Community Post & Live Site Report Data"}],"destinations":[{"target":"Control Post / Site Visibility & Alerts","timing":"Immediate on Review Lock","description":"Apply Sanctions & Notify Review Verdict"}]}'::jsonb, '[]'::jsonb, '[{"title":"Step 1. Query Pending Reports","description":"Filter by Pending to review priority reports first."},{"title":"Step 2. Review Evidence & Confirm Action","description":"Inspect reported content and confirm dismissal or sanction."}]'::jsonb, '[{"type":"Related Screen","title":"Site List","path":"/deployment/sites","description":"Check Sanctioned Site Status"},{"type":"Related Screen","title":"Projects & Team","path":"/community/projects","description":"Inspect Reported Team Posts"}]'::jsonb, '["Prioritize copyright/trademark reports immediately to curb risk."]'::jsonb, '["Confirming a sanction notifies the author or site operator, so document the action reason objectively."]'::jsonb, '[]'::jsonb, 'Summarize pending community reports grouped by report reason', 'ACTIVE', 8, 0, 'admin', CURRENT_TIMESTAMP, 'en-US');

-- ==============================================================================
-- AgentScope Builder Kkumz 크리에이터 템플릿 워크스페이스 메뉴 및 권한 시드
-- ==============================================================================
INSERT INTO sys_permission (
    id, parent_id, name, url, component, is_route, component_name, redirect,
    menu_type, perms, perms_type, sort_no, always_show, icon, is_leaf, keep_alive, hidden, hide_tab, description, name_i18n, description_i18n
) VALUES
('perm-kkumz-dom-004', 'perm-kkumz-dom-001', '템플릿 워크스페이스', '/studio/workspaces', 'studio/workspaces/index', TRUE, 'KkumzStudioWorkspacesView', NULL, 1, 'kkumz:studio:workspaces', '1', 10.3, FALSE, 'ant-design:fork-outlined', TRUE, TRUE, FALSE, FALSE, '크리에이터 AI 브랜드·멀티사이트 템플릿 워크스페이스 공유(RUN/EDIT/FORK) 관리', '{"ko-KR":"템플릿 워크스페이스","en-US":"Template Workspaces"}'::jsonb, '{"ko-KR":"크리에이터 AI 브랜드·멀티사이트 템플릿 워크스페이스 공유(RUN/EDIT/FORK) 관리","en-US":"Manage creator AI brand and multi-site template workspace sharing (RUN/EDIT/FORK)"}'::jsonb);

INSERT INTO sys_role_permission (id, role_id, permission_id) VALUES
('srp_kkumz_dom_004', 'role_admin', 'perm-kkumz-dom-004');

-- ==============================================================================
-- Kkumz 도메인 업무 화면 버튼/액션 단위 세부 권한 (menu_type = 2, 순수 INSERT)
-- ==============================================================================
INSERT INTO sys_permission (
    id, parent_id, name, url, component, is_route, component_name, redirect,
    menu_type, perms, perms_type, sort_no, always_show, icon, is_leaf, keep_alive, hidden, hide_tab, description, name_i18n, description_i18n
) VALUES
('perm-kkumz-btn-001', 'perm-kkumz-dom-002', '창업 기획서 삭제', '', '', FALSE, NULL, NULL, 2, 'kkumz:studio:ideas:delete', '1', 10.11, FALSE, NULL, TRUE, FALSE, TRUE, TRUE, '부적절·테스트 창업 기획서 삭제 버튼 권한', '{"ko-KR":"창업 기획서 삭제","en-US":"Delete Startup Plan"}'::jsonb, '{"ko-KR":"부적절·테스트 창업 기획서 삭제 버튼 권한","en-US":"Button permission to delete startup plans"}'::jsonb),
('perm-kkumz-btn-002', 'perm-kkumz-dom-003', 'AI 생성 규칙 편집', '', '', FALSE, NULL, NULL, 2, 'kkumz:studio:prompts:edit', '1', 10.21, FALSE, NULL, TRUE, FALSE, TRUE, TRUE, 'AI 프롬프트 템플릿 및 금지어 등록·수정·삭제 버튼 권한', '{"ko-KR":"AI 생성 규칙 편집","en-US":"Edit AI Generation Rules"}'::jsonb, '{"ko-KR":"AI 프롬프트 템플릿 및 금지어 등록·수정·삭제 버튼 권한","en-US":"Button permission to create, edit, and delete AI prompt templates"}'::jsonb),
('perm-kkumz-btn-003', 'perm-kkumz-dom-011', '사이트 정지·롤백 제어', '', '', FALSE, NULL, NULL, 2, 'kkumz:deployment:sites:control', '1', 20.11, FALSE, NULL, TRUE, FALSE, TRUE, TRUE, '배포 멀티사이트 정지/재개, 도메인 검증 및 릴리스 롤백 버튼 권한', '{"ko-KR":"사이트 정지·롤백 제어","en-US":"Control Site Suspend & Rollback"}'::jsonb, '{"ko-KR":"배포 멀티사이트 정지/재개, 도메인 검증 및 릴리스 롤백 버튼 권한","en-US":"Button permission to suspend, resume, verify domain, and roll back multisites"}'::jsonb),
('perm-kkumz-btn-004', 'perm-kkumz-dom-012', 'AI 빌드 자동 패치', '', '', FALSE, NULL, NULL, 2, 'kkumz:deployment:builds:autofix', '1', 20.21, FALSE, NULL, TRUE, FALSE, TRUE, TRUE, '실패 빌드 대상 AI 자동 패치 트리거 버튼 권한', '{"ko-KR":"AI 빌드 자동 패치","en-US":"Trigger AI Build Auto-Fix"}'::jsonb, '{"ko-KR":"실패 빌드 대상 AI 자동 패치 트리거 버튼 권한","en-US":"Button permission to trigger AI auto-patch for failed builds"}'::jsonb),
('perm-kkumz-btn-005', 'perm-kkumz-dom-013', 'API 키 발급·회전', '', '', FALSE, NULL, NULL, 2, 'kkumz:deployment:apikeys:manage', '1', 20.31, FALSE, NULL, TRUE, FALSE, TRUE, TRUE, '서비스 연동 API 액세스 키 신규 발급, 회전, 상태 전환 및 삭제 버튼 권한', '{"ko-KR":"API 키 발급·회전","en-US":"Issue & Rotate API Keys"}'::jsonb, '{"ko-KR":"서비스 연동 API 액세스 키 신규 발급, 회전, 상태 전환 및 삭제 버튼 권한","en-US":"Button permission to issue, rotate, toggle, and delete API access keys"}'::jsonb),
('perm-kkumz-btn-006', 'perm-kkumz-dom-022', '신고 심사·제재 확정', '', '', FALSE, NULL, NULL, 2, 'kkumz:community:moderation:resolve', '1', 30.21, FALSE, NULL, TRUE, FALSE, TRUE, TRUE, '커뮤니티 신고 심사 확정 및 위반 사이트 즉시 정지 버튼 권한', '{"ko-KR":"신고 심사·제재 확정","en-US":"Resolve Moderation Report"}'::jsonb, '{"ko-KR":"커뮤니티 신고 심사 확정 및 위반 사이트 즉시 정지 버튼 권한","en-US":"Button permission to resolve moderation reports and suspend violating sites"}'::jsonb);

INSERT INTO sys_role_permission (id, role_id, permission_id) VALUES
('srp_kkumz_btn_001', 'role_admin', 'perm-kkumz-btn-001'),
('srp_kkumz_btn_002', 'role_admin', 'perm-kkumz-btn-002'),
('srp_kkumz_btn_003', 'role_admin', 'perm-kkumz-btn-003'),
('srp_kkumz_btn_004', 'role_admin', 'perm-kkumz-btn-004'),
('srp_kkumz_btn_005', 'role_admin', 'perm-kkumz-btn-005'),
('srp_kkumz_btn_006', 'role_admin', 'perm-kkumz-btn-006'),
('srp_kkumz_mod_btn_006', 'role_moderator', 'perm-kkumz-btn-006');
