<template>
  <div class="studio-shell">
    <StudioTopbar
      :busy="busy"
      :selected-idea-id="selectedIdeaId"
      :ideas="ideas"
      :easy-mode="easyMode"
      :active-step="activeStep"
      :active-site-slug="activeSiteSlug"
      :site-runtime="siteRuntime"
      @go-feed="router.push('/feed')"
      @go-workspace="router.push('/workspace')"
      @select-idea="onSelectIdea"
      @set-mode="handleSetStudioMode"
      @open-live-site="openLiveSiteBySlug"
    />

    <StudioAccessDeniedSection
      v-if="accessDenied"
      :access-denied-brand="accessDeniedBrand"
      :access-denied-owner="accessDeniedOwner"
      @go-workspace="router.push('/workspace')"
      @go-feed="router.push('/feed')"
      @switch-account="openAuthModal('login', () => initStudio(), '이 사이트의 소유자 또는 협업 팀원 계정으로 로그인해 주세요.')"
    />

    <div
      v-else
      class="studio-body"
      :class="{
        'is-step4': activeStep === 4,
        'is-sidebar-compact': sidebarCompact,
      }"
    >
      <StudioSidebar
        :current-idea="currentIdea"
        :preview-logo-svg="previewLogoSvg"
        :preview-brand-name="previewBrandName"
        :brand-surface-color="customBrandForm.colorPalette.surface"
        :site-type="formStep1.siteType"
        :easy-mode="easyMode"
        :displayed-steps="displayedSteps"
        :active-step="activeStep"
        :busy="busy"
        :compact="sidebarCompact"
        @go-step="goToStep"
        @set-mode="handleSetStudioMode"
        @toggle-compact="sidebarCompact = !sidebarCompact"
      />

      <section class="studio-canvas">
        <StudioStatusBanners
          :toast-message="toastMessage"
          :toast-type="toastType"
          :busy="busy"
          :busy-message="busyMessage"
          :busy-steps="busySteps"
          :error-banner="errorBanner"
          :active-step="activeStep"
          @clear-toast="toastMessage = ''"
          @retry-error="runErrorRetry"
          @force-step2="handleForceMoveToStep2"
          @dismiss-error="errorBanner = null"
        />

        <!-- 1단계: 아이디어 정의 (1화면 1과업 서브탭 위자드 - 방안 A) -->
        <div
          v-if="activeStep === 1"
          class="canvas-panel"
          :class="{ 'is-busy-locked': busy }"
          :inert="busy || undefined"
        >
          <div class="panel-header step1-focused-header">
            <div>
              <span class="step-kicker">STEP 01 · 만들고 싶은 사이트 알려주기</span>
              <h1 class="studio-main-heading">어떤 사이트를 만들고 싶으신가요?</h1>
              <p>한 줄 설명만으로 AI가 이름·로고·기능을 자동 구성합니다. 세부 조정이 필요할 때만 상단 탭을 전환하세요.</p>
            </div>
            <div v-if="selectedIdeaId" class="header-btns">
              <button type="button" class="secondary-btn" :disabled="busy" @click="createNewIdeaFromStep1">
                + 새 프로젝트로 시작
              </button>
            </div>
          </div>

          <div class="step-subtabs-bar" role="tablist" aria-label="1단계 세부 작업 선택" data-testid="step1-subtabs">
            <button
              type="button"
              role="tab"
              class="step-subtab-btn"
              data-testid="step1-tab-idea"
              :aria-selected="step1Tab === 'IDEA'"
              :class="{ active: step1Tab === 'IDEA' }"
              @click="step1Tab = 'IDEA'"
            >
              <span class="subtab-num">1</span>
              <span>사이트 설명</span>
            </button>
            <button
              type="button"
              role="tab"
              class="step-subtab-btn"
              data-testid="step1-tab-strategy"
              :aria-selected="step1Tab === 'STRATEGY'"
              :class="{ active: step1Tab === 'STRATEGY' }"
              @click="step1Tab = 'STRATEGY'"
            >
              <span class="subtab-num">2</span>
              <span>AI 전략 · 업종</span>
              <em class="subtab-badge">{{ formatSiteTypeLabel(formStep1.siteType) }}</em>
            </button>
            <button
              type="button"
              role="tab"
              class="step-subtab-btn"
              data-testid="step1-tab-features"
              :aria-selected="step1Tab === 'FEATURES'"
              :class="{ active: step1Tab === 'FEATURES' }"
              @click="step1Tab = 'FEATURES'"
            >
              <span class="subtab-num">3</span>
              <span>기능 구성</span>
              <em class="subtab-badge">{{ enabledFeatures.length + customFeatureRequests.length }}개</em>
            </button>
            <button
              type="button"
              role="tab"
              class="step-subtab-btn"
              data-testid="step1-tab-assets"
              :aria-selected="step1Tab === 'ASSETS'"
              :class="{ active: step1Tab === 'ASSETS' }"
              @click="step1Tab = 'ASSETS'"
            >
              <span class="subtab-num">4</span>
              <span>사진 · 시안 · HTML</span>
              <em class="subtab-badge">{{ ideaAssets.length }}건</em>
            </button>
          </div>

          <div
            v-if="intakeNeedsUserInput"
            class="intake-clarification-box"
            :class="intakeAction.toLowerCase()"
            data-testid="intake-clarification-card"
            style="margin-bottom: 16px"
          >
            <div class="intake-clarification-head">
              <strong>
                {{
                  intakeAction === 'CONSULT_ONLY'
                    ? 'AI 스튜디오 컨설팅 안내'
                    : intakeAction === 'REJECT'
                      ? '요청 내용 확인 필요'
                      : '더 정확한 사이트 제작을 위해 AI가 몇 가지를 여쭤봅니다'
                }}
              </strong>
              <p v-if="aiIntentAnalysis.actionMessage">{{ aiIntentAnalysis.actionMessage }}</p>
            </div>

            <p v-if="aiIntentAnalysis.consultAnswer" class="intake-consult-answer">
              {{ aiIntentAnalysis.consultAnswer }}
            </p>

            <div v-if="intakeClarificationQuestions.length > 0" class="intake-question-list">
              <div
                v-for="q in intakeClarificationQuestions"
                :key="q.key"
                class="intake-question-item"
              >
                <label class="intake-question-label">{{ q.question }}</label>
                <div v-if="q.options.length > 0" class="intake-option-chips">
                  <button
                    v-for="opt in q.options"
                    :key="opt"
                    type="button"
                    class="intake-opt-chip"
                    :class="{ selected: clarificationAnswers[q.key] === opt }"
                    @click="clarificationAnswers[q.key] = opt"
                  >
                    {{ opt }}
                  </button>
                </div>
                <input
                  v-if="q.allowFreeText"
                  v-model="clarificationAnswers[q.key]"
                  type="text"
                  class="intake-answer-input"
                  placeholder="원하시는 답변을 직접 입력하거나 위 선택지를 눌러주세요"
                />
              </div>
              <div class="intake-question-actions">
                <button
                  type="button"
                  class="primary-btn"
                  :disabled="busy || analyzingIntent"
                  @click="runIntentAnalysis(false)"
                >
                  {{ analyzingIntent ? '답변 반영 분석 중...' : '답변 반영해 다시 분석하기' }}
                </button>
                <button type="button" class="secondary-btn" @click="step1Tab = 'ASSETS'">
                  디자인 시안 · 참고 캡처 · HTML 올리기
                </button>
              </div>
            </div>
          </div>

          <!-- 서브탭 1-1: 사이트 설명 입력 (초집중 기본 화면) -->
          <div v-if="step1Tab === 'IDEA'" class="step-subtab-pane" data-testid="step1-pane-idea">
            <div v-if="studioPresets.length > 0" class="starter-preset-bar">
              <span class="starter-label">어떻게 적을지 고민되신다면 예시를 눌러보세요</span>
              <div class="starter-chips">
                <button
                  v-for="preset in studioPresets"
                  :key="preset.code || preset.title"
                  type="button"
                  class="starter-chip"
                  @click="applyStarterPreset(preset)"
                >
                  {{ preset.title || preset.label }}
                </button>
              </div>
            </div>

            <div class="field-group prompt-hero-group">
              <div class="field-label-split">
                <label>만들고 싶은 사이트 설명</label>
                <div class="intent-action-btns">
                  <button
                    type="button"
                    class="ai-intent-sub-btn"
                    :disabled="busy || analyzingIntent"
                    @click="step1Tab = 'ASSETS'"
                  >
                    + 사진·시안·HTML 첨부 ({{ ideaAssets.length }})
                  </button>
                  <button
                    type="button"
                    class="ai-intent-btn"
                    :disabled="busy || analyzingIntent"
                    @click="runIntentAnalysis(false)"
                  >
                    {{ analyzingIntent ? 'AI 맞춤 기능 분석 중...' : 'AI 맞춤 구성 미리 분석' }}
                  </button>
                </div>
              </div>
              <textarea
                v-model="formStep1.promptText"
                rows="4"
                data-testid="step1-prompt-textarea"
                placeholder="예: 우리 회사 소개와 견적 문의 홈페이지 만들고 싶어 / 제주 유기농 말차와 수제 백자 다완 쇼핑몰 만들고 싶어"
                @input="onStep1PromptInput"
              ></textarea>
            </div>

            <!-- 분석 완료 후에만 간결한 1줄 요약 스트립 노출 -->
            <div v-if="hasIntentAnalysisResult" class="step1-compact-summary-strip" data-testid="ai-intent-summary-card">
              <div class="summary-strip-badges">
                <span class="intent-kicker-pill">AI 추천 구성</span>
                <span class="intent-arch-badge">{{ formatSiteTypeLabel(formStep1.siteType) }}</span>
                <span class="intent-track-badge" :class="{ bespoke: intakeRenderTrack === 'BESPOKE_CODE_RUNTIME' }">
                  {{ intakeRenderTrack === 'BESPOKE_CODE_RUNTIME' ? 'AI 맞춤 코드·HTML' : '표준 블록 즉시 오픈' }}
                </span>
                <span class="summary-strip-count">
                  기능 {{ enabledFeatureSummaries.length + customFeatureRequests.length }}개 준비됨
                </span>
              </div>
              <button type="button" class="easy-link-btn" @click="step1Tab = 'STRATEGY'">
                AI 분석 상세·기능 조정 →
              </button>
            </div>

            <div class="step-footer-bar">
              <div class="step-footer-left">
                <button type="button" class="secondary-btn" :disabled="busy" @click="step1Tab = 'STRATEGY'">
                  세부 구성 직접 조정 →
                </button>
              </div>
              <div class="step-footer-right">
                <button
                  type="button"
                  class="fasttrack-btn"
                  data-testid="step1-fasttrack-btn"
                  :disabled="busy"
                  @click="runOneClickAutoComplete"
                >
                  {{ busy ? '자동 완성 중...' : '1분 자동 완성: 완성된 사이트 바로 보기' }}
                </button>
                <button
                  type="button"
                  class="primary-btn"
                  data-testid="step1-next-btn"
                  :disabled="busy"
                  @click="saveCurrentIdeaAndGoStep2"
                >
                  {{ busy ? (busyMessage || '저장 및 AI 생성 중...') : '다음: 어울리는 이름과 로고 추천받기 →' }}
                </button>
              </div>
            </div>
          </div>

          <!-- 서브탭 1-2: AI 전략 · 업종 · 키워드 -->
          <div v-else-if="step1Tab === 'STRATEGY'" class="step-subtab-pane" data-testid="step1-pane-strategy">
            <div class="ai-intent-banner" data-testid="ai-intent-detail-card">
              <div class="ai-intent-head">
                <div class="ai-intent-badges">
                  <span class="intent-kicker-pill">AI 자율 분석 전략</span>
                  <span class="intent-arch-badge">추천 사이트 형태: {{ formatSiteTypeLabel(formStep1.siteType) }}</span>
                  <span class="intent-track-badge" :class="{ bespoke: intakeRenderTrack === 'BESPOKE_CODE_RUNTIME' }">
                    {{ intakeRenderTrack === 'BESPOKE_CODE_RUNTIME' ? 'AI 맞춤 디자인 · HTML 런타임' : '표준 블록 즉시 오픈' }}
                  </span>
                  <span v-if="aiIntentAnalysis.heroStyle" class="intent-hero-badge">
                    추천 첫 화면: {{ formatHeroStyleLabel(aiIntentAnalysis.heroStyle, heroStyles) }}
                  </span>
                </div>
                <button
                  type="button"
                  class="ai-intent-sub-btn"
                  :disabled="busy || analyzingIntent"
                  @click="runIntentAnalysis(true)"
                >
                  {{ analyzingIntent ? '확장 중...' : '설명 문구 더 풍성하게 자동 확장' }}
                </button>
              </div>

              <div class="arch-override-group" style="margin-top: 8px">
                <span class="override-label">사이트 형태:</span>
                <button
                  v-for="t in siteTypes"
                  :key="t.code"
                  type="button"
                  class="arch-mini-chip"
                  :class="{ active: formStep1.siteType === t.code }"
                  @click="formStep1.siteType = t.code"
                >
                  {{ formatSiteTypeLabel(t.code) }}
                </button>
                <span class="override-label" style="margin-left: 8px">제작 엔진:</span>
                <button
                  type="button"
                  class="arch-mini-chip"
                  :class="{ active: intakeRenderTrack === 'DYNAMIC_SDUI' }"
                  @click="preferredRenderTrack = 'DYNAMIC_SDUI'"
                >
                  표준 블록
                </button>
                <button
                  type="button"
                  class="arch-mini-chip"
                  :class="{ active: intakeRenderTrack === 'BESPOKE_CODE_RUNTIME' }"
                  @click="preferredRenderTrack = 'BESPOKE_CODE_RUNTIME'"
                >
                  AI 맞춤 코드·HTML
                </button>
              </div>

              <div
                v-if="intakeReferenceBrief"
                class="intake-ref-brief-card"
                :class="{ warn: String(intakeReferenceBrief.fetchStatus || '').toUpperCase() !== 'SUCCESS' }"
                data-testid="intake-reference-brief"
              >
                <div class="intake-ref-head">
                  <strong>참고 사이트 자율 분석 결과</strong>
                  <span class="intake-ref-status">
                    {{ intakeReferenceBrief.referenceUrl || 'URL 분석' }} · {{ intakeReferenceBrief.fetchStatus }}
                  </span>
                </div>
                <p v-if="intakeReferenceBrief.inferredIndustry || intakeReferenceBrief.visualMood" class="intake-ref-desc">
                  {{ intakeReferenceBrief.inferredIndustry }}
                  <span v-if="intakeReferenceBrief.visualMood"> · {{ intakeReferenceBrief.visualMood }}</span>
                </p>
                <p v-if="intakeReferenceBrief.failureGuidance" class="intake-ref-guidance">
                  {{ intakeReferenceBrief.failureGuidance }}
                  <button type="button" class="easy-link-btn" style="margin-left: 8px" @click="step1Tab = 'ASSETS'">
                    참고 화면 캡처 이미지 올리기 →
                  </button>
                </p>
              </div>

              <div
                v-if="intakeDesignSpec && (intakeDesignSpec.colorPalette || intakeDesignSpec.typography)"
                class="intake-design-dna-row"
              >
                <div
                  v-if="intakeDesignSpec.colorPalette && typeof intakeDesignSpec.colorPalette === 'object'"
                  class="intake-dna-swatches"
                >
                  <span class="intake-dna-label">감지된 디자인 컬러:</span>
                  <span
                    v-for="(hex, key) in (intakeDesignSpec.colorPalette as Record<string, string>)"
                    :key="String(key)"
                    class="intake-dna-chip"
                  >
                    <i v-if="String(hex).startsWith('#')" :style="{ background: String(hex) }"></i>
                    {{ key }}: {{ hex }}
                  </span>
                </div>
                <div
                  v-if="intakeDesignSpec.typography && typeof intakeDesignSpec.typography === 'object'"
                  class="intake-dna-typo"
                >
                  <span class="intake-dna-label">타이포그래피:</span>
                  <span>
                    {{ (intakeDesignSpec.typography as Record<string, string>).headingFont || '' }}
                    / {{ (intakeDesignSpec.typography as Record<string, string>).bodyFont || '' }}
                  </span>
                </div>
              </div>

              <div v-if="intakeNegativeConstraints.length > 0" class="intake-negative-row">
                <span class="intake-dna-label">반영할 제외 조건:</span>
                <span v-for="nc in intakeNegativeConstraints" :key="nc" class="intake-neg-pill">{{ nc }}</span>
              </div>

              <p v-if="aiIntentAnalysis.renderTrackReason" class="ai-intent-reason">
                <strong>AI 엔진 판단:</strong> {{ aiIntentAnalysis.renderTrackReason }}
              </p>
              <p v-if="aiIntentAnalysis.siteTypeReason" class="ai-intent-reason">
                <strong>AI 추천 안내:</strong> {{ aiIntentAnalysis.siteTypeReason }}
              </p>

              <div
                v-if="aiIntentAnalysis.expandedPrompt && aiIntentAnalysis.expandedPrompt !== formStep1.promptText"
                class="expanded-prompt-box"
              >
                <div class="expanded-prompt-top">
                  <strong>AI가 더 자세하게 다듬은 사이트 설명 제안</strong>
                  <button type="button" class="apply-expanded-btn" @click="applyExpandedPrompt">
                    이 설명으로 적용 →
                  </button>
                </div>
                <p>{{ aiIntentAnalysis.expandedPrompt }}</p>
              </div>
            </div>

            <div class="step1-collapsible-section" data-testid="step1-meta-panel">
              <div class="field-group" style="margin-bottom: 14px">
                <label>프로젝트 관리용 제목</label>
                <input
                  v-model="formStep1.title"
                  type="text"
                  placeholder="예: 엠파시 공식 브랜드 홈페이지 / 공주 맑은물 민박"
                />
              </div>

              <div class="step1-meta-grid">
                <div class="field-group">
                  <label>업종 · 분야 자유 입력 또는 선택</label>
                  <input
                    v-model="formStep1.category"
                    list="kkumz-industry-datalist"
                    type="text"
                    class="step1-select"
                    data-testid="step1-category-input"
                    placeholder="AUTO (AI 자동 파악) 또는 원하는 업종을 자유롭게 입력"
                  />
                  <datalist id="kkumz-industry-datalist">
                    <option value="AUTO">AI 자동 파악</option>
                    <option value="FASHION_APPAREL">패션 · 의류 · 스트리트웨어 · 잡화</option>
                    <option value="BEAUTY_COSMETICS">뷰티 · 코스메틱 · 스킨케어 · 향수</option>
                    <option value="FOOD_BEVERAGE">식품 · 로스터리 · 베이커리 · 특산물</option>
                    <option value="RETAIL_CRAFT">공예 · 리빙 · 인테리어 · 편집숍</option>
                    <option value="DIGITAL_TECH">디지털 · 가전 · 커스텀 기기 · 굿즈</option>
                    <option value="PET_SUPPLIES">반려동물 · 펫푸드 · 펫용품</option>
                    <option value="SPORTS_OUTDOOR">스포츠 · 캠핑 · 아웃도어 · 웰니스</option>
                    <option value="BOOKS_STATIONERY">도서 · 문구 · 아트프린트 · 취미</option>
                    <option value="ACCOMMODATION">숙박 · 감성 스테이 · 예약 서비스</option>
                    <option value="CULTURE_CLASS">원데이 클래스 · 전시 · 티켓</option>
                    <option value="B2B_WHOLESALE">B2B 도매 · 기업 납품 · 대량 주문</option>
                  </datalist>
                </div>

                <div class="field-group">
                  <label>핵심 키워드 태그</label>
                  <div class="tag-editor-box">
                    <div class="tag-chip-list">
                      <span v-for="(tag, tIdx) in formStep1.tags" :key="tag + tIdx" class="editable-tag-chip">
                        #{{ tag }}
                        <button type="button" class="tag-del-x" @click="formStep1.tags.splice(tIdx, 1)">×</button>
                      </span>
                      <input
                        v-model="newTagInput"
                        type="text"
                        class="tag-inline-input"
                        placeholder="키워드 입력 후 Enter"
                        @keydown.enter.prevent="addStep1Tag"
                      />
                      <button type="button" class="tiny-add-btn" @click="addStep1Tag">+ 태그 추가</button>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <div class="step-footer-bar">
              <div class="step-footer-left">
                <button type="button" class="secondary-btn" @click="step1Tab = 'IDEA'">← 사이트 설명</button>
              </div>
              <div class="step-footer-right">
                <button type="button" class="secondary-btn" @click="step1Tab = 'FEATURES'">다음: 기능 구성 선택 →</button>
                <button type="button" class="primary-btn" :disabled="busy" @click="saveCurrentIdeaAndGoStep2">
                  이름·로고 추천받기 →
                </button>
              </div>
            </div>
          </div>

          <!-- 서브탭 1-3: 기능 구성 선택 -->
          <div v-else-if="step1Tab === 'FEATURES'" class="step-subtab-pane" data-testid="step1-pane-features">
            <StudioStep1FeatureCatalogPanel
              :feature-catalog="featureCatalog"
              :feature-categories="featureCategories"
              :filtered-feature-catalog="filteredFeatureCatalog"
              :recommended-feature-codes="recommendedFeatureCodes"
              :enabled-features="enabledFeatures"
              :custom-feature-requests="customFeatureRequests"
              :ai-feature-reasons="aiFeatureReasons"
              :feature-search-query="featureSearchQuery"
              :active-feature-category-tab="activeFeatureCategoryTab"
              :busy="busy"
              :selected-idea-id="selectedIdeaId"
              @update:feature-search-query="(val) => (featureSearchQuery = val)"
              @update:active-feature-category-tab="(val) => (activeFeatureCategoryTab = val)"
              @select-recommended="selectRecommendedFeatures"
              @save-features="saveEnabledFeaturesToServer(true)"
              @toggle-feature="toggleFeatureCard"
              @add-custom-request="addCustomFeatureRequest"
              @remove-custom-request="removeCustomFeatureRequest"
            />

            <div class="step-footer-bar">
              <div class="step-footer-left">
                <button type="button" class="secondary-btn" @click="step1Tab = 'STRATEGY'">← AI 전략 · 업종</button>
              </div>
              <div class="step-footer-right">
                <button type="button" class="secondary-btn" @click="step1Tab = 'ASSETS'">다음: 사진·시안·HTML 첨부 →</button>
                <button type="button" class="primary-btn" :disabled="busy" @click="saveCurrentIdeaAndGoStep2">
                  이름·로고 추천받기 →
                </button>
              </div>
            </div>
          </div>

          <!-- 서브탭 1-4: 사진 · 디자인 시안 · HTML/ZIP 통합 업로드 -->
          <div v-else-if="step1Tab === 'ASSETS'" class="step-subtab-pane" data-testid="step1-pane-assets">
            <StudioStep1AssetUploadPanel
              :idea-assets="ideaAssets"
              :asset-types="assetTypes"
              :selectable-asset-types="selectableAssetTypes"
              :asset-type-labels="assetTypeLabels"
              :upload-asset-type="uploadAssetType"
              :busy="busy"
              :asset-uploading="assetUploading"
              @update:upload-asset-type="(val) => (uploadAssetType = val)"
              @upload-files="(files) => handleUploadIdeaFiles(files, uploadAssetType)"
              @asset-meta-change="onAssetMetaChange"
              @apply-asset-text="applyAssetTextToPrompt"
              @remove-asset="removeIdeaAsset"
            />

            <div class="step-footer-bar">
              <div class="step-footer-left">
                <button type="button" class="secondary-btn" @click="step1Tab = 'FEATURES'">← 기능 구성</button>
              </div>
              <div class="step-footer-right">
                <button type="button" class="primary-btn" :disabled="busy" @click="saveCurrentIdeaAndGoStep2">
                  이름·로고 추천받기 →
                </button>
              </div>
            </div>
          </div>
        </div>

        <!-- 2단계: 네이밍 & 로고 -->
        <StudioStep2BrandPanel
          v-else-if="activeStep === 2"
          :busy="busy"
          :asset-uploading="assetUploading"
          :easy-mode="easyMode"
          :naming-tone-preference="namingTonePreference"
          :keyword-hint="keywordHint"
          :custom-brand-form="customBrandForm"
          :selected-name-obj="selectedNameObj"
          :selected-logo-obj="selectedLogoObj"
          :preview-logo-svg="previewLogoSvg"
          :preview-brand-name="previewBrandName"
          :active-site-slug="activeSiteSlug"
          :generating-names="generatingNames"
          :generating-logos="generatingLogos"
          :name-suggestions="nameSuggestions"
          :logo-suggestions="logoSuggestions"
          :selected-name-id="selectedNameId"
          :selected-logo-id="selectedLogoId"
          @update:naming-tone-preference="(val) => (namingTonePreference = val)"
          @update:keyword-hint="(val) => (keywordHint = val)"
          @regenerate-names="regenerateNames"
          @regenerate-logos="regenerateLogos"
          @upload-logo="handleStep2LogoUpload"
          @confirm-brand="confirmBrandAndNext"
          @select-name="selectNameCandidate"
          @select-logo="selectLogoCandidate"
          @custom-palette-change="onCustomPaletteChange"
          @custom-brand-name-input="onCustomBrandNameInput"
          @custom-slug-input="onCustomSlugInput"
        />

        <!-- 3단계: 기능명세서 & 화면설계 -->
        <StudioStep3SpecPanel
          v-else-if="activeStep === 3"
          :busy="busy"
          :spec-edit-mode="specEditMode"
          :current-idea="currentIdea"
          :active-site-slug="activeSiteSlug"
          :preview-brand-name="previewBrandName"
          :editable-highlights="editableHighlights"
          :editable-spec-markdown="editableSpecMarkdown"
          :editable-screens="editableScreens"
          :idea-versions="ideaVersions"
          :layout-labels="layoutLabels"
          :component-labels="componentLabels"
          @update:spec-edit-mode="(val) => (specEditMode = val)"
          @update:editable-spec-markdown="(val) => (editableSpecMarkdown = val)"
          @save-spec="saveSpecVersion"
          @provision-step4="provisionAndGoStep4(false)"
          @add-highlight="addSpecHighlightItem"
          @remove-highlight="removeSpecHighlightItem"
          @sync-highlights-to-markdown="syncHighlightsToMarkdown"
          @sync-markdown-to-highlights="syncMarkdownToHighlights"
          @add-screen="addEditableScreen"
          @remove-screen="removeEditableScreen"
          @move-screen="moveEditableScreen"
          @regenerate-spec="regenerateSpec"
          @rollback-version="rollbackSpecVersion"
        />

        <!-- 4단계: 실시간 프리뷰 편집 -->
        <div
          v-else-if="activeStep === 4"
          class="canvas-panel is-step4-panel"
          :class="{ 'is-busy-locked': busy }"
          :inert="busy || undefined"
        >
          <div class="panel-header step4-panel-header">
            <div>
              <span class="step-kicker">
                {{
                  easyMode
                    ? 'STEP 03 · 내 사이트 꾸미기 & 바로 오픈'
                    : 'STEP 04 · 실시간 사이트 미리보기 & 디자인·상품 편집'
                }}
              </span>
              <h2>
                {{
                  easyMode
                    ? '실시간으로 내 사이트를 보면서 문구·사진·상품을 수정하고 오픈하세요'
                    : '실시간 디자인·문구·상품 편집 및 스토어 프리뷰'
                }}
              </h2>
            </div>
            <div class="header-btns">
              <button
                v-if="siteRuntime?.shopSiteId"
                type="button"
                class="secondary-btn"
                data-testid="step4-shop-admin-sso-btn"
                :disabled="busy"
                @click="openShopAdminConsoleFromStudio"
              >
                스토어 운영 콘솔 ↗
              </button>
              <button
                type="button"
                class="instant-open-btn"
                data-testid="step4-instant-open-btn"
                :disabled="busy || !siteRuntime"
                @click="handleStep4PrimaryPublishClick"
              >
                {{
                  busy
                    ? '오픈 반영 중...'
                    : siteRuntime?.isPublished
                      ? '변경사항 라이브 반영'
                      : '사이트 공개하기'
                }}
              </button>
            </div>
          </div>

          <div
            v-if="liveOpenCelebration && siteRuntime"
            class="live-open-celebration-banner"
            data-testid="live-open-celebration"
          >
            <div class="celebration-left">
              <span class="celebration-badge">사이트 오픈 완료</span>
              <div class="celebration-text">
                <strong>축하합니다! '{{ visualForm.siteName || siteRuntime.siteName }}' 사이트가 인터넷에 바로 오픈되었습니다.</strong>
                <p>
                  내 사이트 인터넷 주소:
                  <code data-testid="live-open-slug-code">/s/{{ siteRuntime.siteSlug }}</code>
                  · v{{ siteRuntime.activeVersion }} · {{ formatDeployModeLabel(siteRuntime.deployMode) }}
                </p>
              </div>
            </div>
            <div class="celebration-actions">
              <button
                type="button"
                class="primary-btn"
                data-testid="open-live-site-btn"
                @click="openLiveSiteBySlug(siteRuntime.siteSlug || '')"
              >
                오픈된 내 사이트 바로가기 /s/{{ siteRuntime.siteSlug }} ↗
              </button>
              <button
                type="button"
                class="secondary-btn"
                data-testid="copy-live-url-btn"
                @click="copyLiveSiteUrl"
              >
                사이트 주소 복사
              </button>
              <button
                type="button"
                class="secondary-btn"
                data-testid="celebration-go-lounge-btn"
                @click="router.push({ name: 'ProjectLoungeView', params: { siteSlug: siteRuntime.siteSlug || '' } })"
              >
                팀빌딩 라운지 열기
              </button>
              <button
                type="button"
                class="secondary-btn"
                @click="liveOpenCelebration = false"
              >
                닫기
              </button>
            </div>
          </div>

          <div
            v-if="siteRuntime && !siteRuntime.isPublished && !liveOpenCelebration"
            class="studio-draft-notice-bar"
            data-testid="step4-draft-notice"
          >
            <div class="draft-notice-left">
              <span class="draft-notice-chip">비공개 초안</span>
              <p>
                나만 볼 수 있는 초안 상태입니다. 문구·사진·상품을 다듬은 뒤 우측 상단 <strong>사이트 공개하기</strong>를 누르면 외부에 공개됩니다.
              </p>
            </div>
          </div>
          <div
            v-else-if="siteRuntime && siteRuntime.isPublished && siteRuntime.hasUnpublishedChanges && !liveOpenCelebration"
            class="studio-draft-notice-bar diff"
            data-testid="step4-unpublished-diff-notice"
          >
            <div class="draft-notice-left">
              <span class="draft-notice-chip diff">미반영 수정본 있음 (작업 v{{ siteRuntime.activeVersion }})</span>
              <p>
                방문자에게는 배포 버전 v{{ siteRuntime.publishedVersion }}이 표시됩니다. 우측 상단 <strong>변경사항 라이브 반영</strong>을 누르면 최신본이 공개됩니다.
              </p>
            </div>
          </div>

          <div
            v-if="siteRuntime && siteRuntime.layoutSchema?.aiProvisionStatus === 'DEGRADED'"
            class="ai-degraded-banner"
            data-testid="step4-ai-degraded-notice"
          >
            <div class="draft-notice-left">
              <span class="ai-degraded-chip">AI 콘텐츠 보완 필요</span>
              <p>
                {{
                  siteRuntime.layoutSchema?.aiProvisionWarning ||
                  'AI 초기 상품·콘텐츠 생성이 완료되지 않아 기본 편집 틀로 구성되었습니다.'
                }}
              </p>
            </div>
            <button
              type="button"
              class="secondary-btn"
              :disabled="busy"
              @click="provisionAndGoStep4(false)"
            >
              AI 맞춤 콘텐츠 다시 생성
            </button>
          </div>

          <div class="preview-split" v-if="siteRuntime">
            <div class="chat-panel">
              <div class="status-box status-box-compact">
                <div class="status-row">
                  <code class="status-slug-code">/s/{{ siteRuntime.siteSlug }}</code>
                  <strong class="status-type-text">{{ formatSiteTypeLabel(siteRuntime.siteType) }}</strong>
                </div>
                <div class="status-row status-row-badges">
                  <span
                    class="status-badge-pill"
                    :class="siteRuntime.isPublished ? 'published' : 'draft'"
                  >
                    {{
                      siteRuntime.isPublished
                        ? `배포 완료 · v${siteRuntime.publishedVersion || siteRuntime.activeVersion}`
                        : '비공개 초안'
                    }}
                  </span>
                  <span class="status-version-text">{{ formatWorkVersionLabel(siteRuntime) }}</span>
                </div>
              </div>

              <div class="editor-mode-tabs" :class="{ 'is-bespoke': isBespokePreview }">
                <button
                  type="button"
                  :class="{ active: step4Tab === 'AI_CHAT' }"
                  @click="step4Tab = 'AI_CHAT'"
                >
                  AI 대화
                </button>
                <button
                  v-if="!isBespokePreview"
                  type="button"
                  data-testid="step4-tab-visual-theme"
                  :class="{ active: step4Tab === 'VISUAL_THEME' }"
                  @click="step4Tab = 'VISUAL_THEME'"
                >
                  디자인
                </button>
                <button
                  type="button"
                  :class="{ active: step4Tab === 'CATALOG_EDIT' }"
                  @click="step4Tab = 'CATALOG_EDIT'"
                >
                  상품·글
                </button>
                <button
                  v-if="!isBespokePreview"
                  type="button"
                  :class="{ active: step4Tab === 'FORM_EDIT' }"
                  @click="step4Tab = 'FORM_EDIT'"
                >
                  신청폼
                </button>
                <button
                  v-if="!isBespokePreview"
                  type="button"
                  data-testid="step4-tab-store-policy"
                  :class="{ active: step4Tab === 'STORE_POLICY' }"
                  @click="step4Tab = 'STORE_POLICY'"
                >
                  정책
                </button>
              </div>

              <div v-if="isBespokePreview" class="bespoke-editor-notice" data-testid="step4-bespoke-notice">
                <strong>맞춤 HTML/CSS/JS 샌드박스 모드</strong>
                <p>아래 AI 대화로 디자인·코드를 즉시 수정하거나, 코드 편집기에서 HTML/CSS를 직접 다듬을 수 있습니다.</p>
                <div class="bespoke-editor-actions">
                  <button type="button" class="tiny-add-btn" :disabled="busy" @click="goToStep(5)">
                    WebIDE 코드 편집 →
                  </button>
                  <button
                    type="button"
                    class="tiny-add-btn"
                    data-testid="step4-switch-sdui-btn"
                    :disabled="busy"
                    @click="provisionAndGoStep4(true)"
                  >
                    표준 실시간 편집으로 재생성
                  </button>
                </div>
              </div>

              <!-- 탭 1: AI 자연어 대화형 수정 -->
              <div v-if="step4Tab === 'AI_CHAT'" class="tab-pane">
                <label class="block-label">AI에게 말로 수정 요청하기</label>
                <textarea
                  v-model="chatInstruction"
                  rows="3"
                  data-testid="step4-ai-chat-textarea"
                  placeholder="예: 요금표 추가해줘 / 자주 묻는 질문 넣어줘 / 분위기를 더 따뜻하게 바꿔줘 / 후기 영역은 빼줘"
                ></textarea>
                <button
                  type="button"
                  class="primary-btn full"
                  data-testid="step4-ai-chat-submit"
                  :disabled="busy"
                  @click="applyChatRefine"
                >
                  {{ busy ? '화면에 반영하는 중...' : '요청 내용 바로 반영하기' }}
                </button>

                <div
                  v-if="!isBespokePreview && (activeRuntimeFeatures.length > 0 || addableRuntimeFeatures.length > 0)"
                  class="step4-section-composer"
                  data-testid="step4-section-composer"
                >
                  <div v-if="activeRuntimeFeatures.length > 0" class="step4-section-block">
                    <span class="preset-title">현재 화면에 들어간 구성 · 누르면 바로 뺄 수 있어요</span>
                    <div class="step4-section-pill-list">
                      <button
                        v-for="feat in activeRuntimeFeatures"
                        :key="String(feat.featureCode)"
                        type="button"
                        class="step4-section-pill active"
                        :disabled="busy || feat.featureCode === 'CMS_HERO_SHOWCASE'"
                        :title="feat.featureCode === 'CMS_HERO_SHOWCASE' ? '첫 화면 대표 배너는 기본 구성이에요' : '누르면 화면에서 뺍니다'"
                        @click="removeSectionFromSite(feat)"
                      >
                        <span>{{ feat.title }}</span>
                        <span v-if="feat.featureCode !== 'CMS_HERO_SHOWCASE'" class="step4-pill-x">×</span>
                      </button>
                    </div>
                  </div>

                  <div v-if="addableRuntimeFeatures.length > 0" class="step4-section-block">
                    <button
                      type="button"
                      class="step4-addable-toggle"
                      data-testid="step4-toggle-addable-sections"
                      @click="showStep4AddableSections = !showStep4AddableSections"
                    >
                      <span>{{ showStep4AddableSections ? '섹션 추가 목록 접기 ▲' : `+ 섹션 바로 추가하기 (${addableRuntimeFeatures.length}개) ▼` }}</span>
                    </button>
                    <div v-if="showStep4AddableSections" class="step4-section-pill-list">
                      <button
                        v-for="feat in addableRuntimeFeatures"
                        :key="String(feat.featureCode)"
                        type="button"
                        class="step4-section-pill addable"
                        :disabled="busy"
                        @click="addSectionByChat(feat)"
                      >
                        + {{ feat.title }}
                      </button>
                    </div>
                  </div>
                </div>

                <div class="preset-group">
                  <span class="preset-title">AI 콘텐츠 · 이미지 원클릭 개선</span>
                  <button
                    type="button"
                    :disabled="busy"
                    @click="regenerateSiteAll({ regenerateCopy: true, regenerateImages: true })"
                  >
                    AI 콘텐츠 + 이미지 전체 재구성
                  </button>
                  <button
                    type="button"
                    :disabled="busy"
                    @click="regenerateSiteAll({ regenerateCopy: false, regenerateImages: true })"
                  >
                    AI 대표 배너·상품 이미지만 새로 생성
                  </button>
                </div>

                <div class="preset-group">
                  <span class="preset-title">한 번에 분위기 바꾸기</span>
                  <button type="button" @click="applyQuickTheme('차분하고 자연스러운 딥그린 분위기로 색상을 바꿔줘')">
                    차분한 자연 · 딥그린 분위기
                  </button>
                  <button type="button" @click="applyQuickTheme('세련된 다크 네이비·인디고 분위기로 바꿔줘')">
                    세련된 다크 · 모던 분위기
                  </button>
                  <button type="button" @click="applyQuickTheme('따뜻한 아이보리·우드 톤의 감성 분위기로 바꿔줘')">
                    따뜻한 아이보리 · 감성 분위기
                  </button>
                  <button type="button" @click="applyQuickTheme('부드러운 로즈·코랄 톤의 밝은 분위기로 바꿔줘')">
                    밝고 화사한 코랄 분위기
                  </button>
                </div>

                <div class="preset-group">
                  <span class="preset-title">첫 화면 문구 빠르게 다듬기</span>
                  <button type="button" @click="applyQuickTheme('첫 화면 제목과 소개 문구를 더 감성적이고 읽기 쉽게 다듬어줘')">
                    첫 화면 문구 감성적으로 다듬기
                  </button>
                  <button type="button" @click="applyQuickTheme('오픈 기념 혜택이 돋보이도록 첫 화면 문구와 버튼을 바꿔줘')">
                    오픈 혜택 강조 문구로 바꾸기
                  </button>
                </div>
              </div>

              <!-- 탭 2: 배너·브랜드·컬러·노출 섹션 직접 편집 -->
              <div v-else-if="step4Tab === 'VISUAL_THEME'" class="tab-pane">
                <div v-if="themeArchetypes.length" class="mini-field">
                  <label>원클릭 비주얼 무드 · 아키타입 리믹스 ({{ themeArchetypes.length }}종)</label>
                  <div class="visual-remix-grid" data-testid="visual-archetype-gallery">
                    <button
                      v-for="arch in themeArchetypes"
                      :key="arch.code"
                      type="button"
                      class="visual-remix-card"
                      :class="{ active: visualForm.themeArchetype === arch.code }"
                      :title="arch.desc || arch.label"
                      @click="applyVisualArchetypeRemix(arch)"
                    >
                      <div class="remix-card-top">
                        <span class="remix-card-title">{{ arch.label }}</span>
                        <span class="remix-surface-tag" :class="String(arch.surfaceMode || 'LIGHT').toLowerCase()">
                          {{ arch.surfaceMode === 'DARK' ? '다크' : arch.surfaceMode === 'WARM' ? '웜' : '라이트' }}
                        </span>
                      </div>
                      <div class="remix-swatches">
                        <span class="remix-dot" :style="{ backgroundColor: arch.surface || '#ffffff' }"></span>
                        <span class="remix-dot" :style="{ backgroundColor: arch.primary || '#14532d' }"></span>
                        <span class="remix-dot" :style="{ backgroundColor: arch.secondary || '#475569' }"></span>
                        <span class="remix-dot" :style="{ backgroundColor: arch.accent || '#d97706' }"></span>
                      </div>
                    </button>
                  </div>
                </div>
                <div v-if="heroStyles.length" class="mini-field">
                  <label>첫 화면 히어로 구조 ({{ heroStyles.length }}종)</label>
                  <div class="hero-pill-grid" data-testid="visual-hero-gallery">
                    <button
                      v-for="hs in heroStyles"
                      :key="hs.code"
                      type="button"
                      class="hero-pill-btn"
                      :class="{ active: visualForm.heroStyle === hs.code }"
                      :title="hs.description || hs.desc || hs.label"
                      @click="visualForm.heroStyle = hs.code"
                    >
                      {{ hs.label }}
                    </button>
                  </div>
                </div>
                <div class="color-picker-row">
                  <div class="mini-field">
                    <label>서피스 무드</label>
                    <select v-model="visualForm.surfaceMode">
                      <option value="LIGHT">라이트 (화이트)</option>
                      <option value="WARM">웜 (아이보리/페이퍼)</option>
                      <option value="DARK">다크 (스튜디오 블랙)</option>
                    </select>
                  </div>
                  <div v-if="fontPresets.length" class="mini-field">
                    <label>타이포그래피 프리셋</label>
                    <select v-model="visualForm.fontPreset">
                      <option v-for="fp in fontPresets" :key="fp.code" :value="fp.code">
                        {{ fp.label }}
                      </option>
                    </select>
                  </div>
                </div>
                <div class="mini-field">
                  <label>상단 GNB 사이트 브랜드명</label>
                  <input v-model="visualForm.siteName" type="text" placeholder="예: 냇가식당, 청류민박" />
                </div>
                <div class="mini-field">
                  <label>브랜드 한줄 슬로건</label>
                  <input v-model="visualForm.brandSlogan" type="text" placeholder="브랜드 핵심 슬로건" />
                </div>

                <div class="mini-field hero-media-box">
                  <div class="hero-media-head">
                    <label>메인 히어로 배너 배경 사진</label>
                    <div class="hero-media-btns">
                      <input
                        ref="step4HeroInputRef"
                        type="file"
                        accept="image/*"
                        class="hidden-file-input"
                        @change="onStep4HeroFileChange"
                      />
                      <button
                        type="button"
                        class="tiny-add-btn"
                        :disabled="busy || assetUploading"
                        @click="generateAiHeroImage"
                      >
                        AI 배너 생성
                      </button>
                      <button
                        type="button"
                        class="tiny-add-btn"
                        :disabled="busy || assetUploading"
                        @click="triggerStep4HeroUpload"
                      >
                        {{ assetUploading ? '업로드 중...' : '+ 배너 사진 업로드' }}
                      </button>
                      <button
                        v-if="visualForm.heroBannerImage"
                        type="button"
                        class="tiny-del-btn"
                        @click="visualForm.heroBannerImage = ''"
                      >
                        사진 제거
                      </button>
                    </div>
                  </div>
                  <div v-if="visualForm.heroBannerImage" class="hero-media-preview">
                    <img :src="visualForm.heroBannerImage" alt="Hero Banner Preview" />
                    <input
                      v-model="visualForm.heroBannerCaption"
                      type="text"
                      placeholder="배너 사진 캡션"
                    />
                  </div>
                  <input
                    v-model="visualForm.heroBannerImage"
                    type="text"
                    placeholder="배너 이미지 URL 직접 입력 또는 아래 보관함에서 선택"
                  />
                  <select
                    v-if="imageAssets.length > 0"
                    class="asset-picker-select"
                    :value="visualForm.heroBannerImage"
                    @change="(e: Event) => onPickHeroAsset((e.target as HTMLSelectElement).value)"
                  >
                    <option value="">-- 업로드된 사진 보관함에서 배너 사진 선택 · {{ imageAssets.length }}장 --</option>
                    <option v-for="img in imageAssets" :key="img.id" :value="img.fileUrl">
                      [{{ formatAssetTypeLabel(img.assetType || '') }}] {{ img.caption || img.originalName }}
                    </option>
                  </select>
                </div>

                <div class="mini-field">
                  <label>상단 포인트 배지 문구</label>
                  <input v-model="visualForm.customBadge" type="text" placeholder="예: 공식 브랜드 쇼케이스" />
                </div>
                <div class="mini-field">
                  <label>메인 히어로 헤드라인</label>
                  <input v-model="visualForm.heroTitle" type="text" />
                </div>
                <div class="mini-field">
                  <label>서브 슬로건 설명 문구</label>
                  <textarea v-model="visualForm.heroSubtitle" rows="2"></textarea>
                </div>
                <div class="mini-field">
                  <label>메인 행동 유도 버튼 문구</label>
                  <input v-model="visualForm.ctaText" type="text" />
                </div>

                <div class="color-picker-row">
                  <div class="color-field">
                    <label>메인 브랜드 컬러</label>
                    <div class="color-input-wrap">
                      <input v-model="visualForm.primaryColor" type="color" />
                      <span>{{ visualForm.primaryColor }}</span>
                    </div>
                  </div>
                  <div class="color-field">
                    <label>보조 그라디언트 컬러</label>
                    <div class="color-input-wrap">
                      <input v-model="visualForm.secondaryColor" type="color" />
                      <span>{{ visualForm.secondaryColor }}</span>
                    </div>
                  </div>
                </div>

                <div class="color-picker-row">
                  <div class="color-field">
                    <label>포인트 액센트 컬러</label>
                    <div class="color-input-wrap">
                      <input v-model="visualForm.accentColor" type="color" />
                      <span>{{ visualForm.accentColor }}</span>
                    </div>
                  </div>
                  <div class="color-field">
                    <label>배경 서피스 컬러</label>
                    <div class="color-input-wrap">
                      <input v-model="visualForm.surfaceColor" type="color" />
                      <span>{{ visualForm.surfaceColor }}</span>
                    </div>
                  </div>
                </div>

                <div class="mini-field">
                  <label>카드·버튼 모서리 곡률</label>
                  <select v-model="visualForm.radius">
                    <option value="6px">샤프 모던 · 6px</option>
                    <option value="12px">스탠다드 라운드 · 12px</option>
                    <option value="16px">소프트 감성 라운드 · 16px</option>
                    <option value="24px">풀 라운드 · 24px</option>
                  </select>
                </div>

                <div class="toggle-group">
                  <label class="toggle-row">
                    <input v-model="visualForm.showFlashDeal" type="checkbox" />
                    <span>한정 수량/웰컴 쿠폰 배너 표시</span>
                  </label>
                  <label class="toggle-row">
                    <input v-model="visualForm.showPhotoGallery" type="checkbox" />
                    <span>현장 포토 갤러리 섹션 표시</span>
                  </label>
                  <label class="toggle-row">
                    <input v-model="visualForm.showCmsArticles" type="checkbox" />
                    <span>브랜드 매거진 &amp; 아티클 섹션 표시</span>
                  </label>
                  <label class="toggle-row">
                    <input v-model="visualForm.showCmsForm" type="checkbox" />
                    <span>온라인 참가·예약 신청 폼 표시</span>
                  </label>
                  <label class="toggle-row">
                    <input v-model="visualForm.showAiConcierge" type="checkbox" />
                    <span>AI 브랜드 컨시어지 상담창 표시</span>
                  </label>
                </div>

                <button type="button" class="primary-btn full" :disabled="busy" @click="saveVisualThemeOverrides">
                  {{ busy ? '적용 중...' : '배너·브랜드·컬러·섹션 설정 즉시 적용' }}
                </button>
              </div>

              <!-- 탭 3: 진열 상품 & 매거진 아티클 & 갤러리/첨부문서 직접 편집 -->
              <div v-else-if="step4Tab === 'CATALOG_EDIT'" class="tab-pane catalog-edit-pane">
                <input
                  ref="step4CatalogImageInputRef"
                  type="file"
                  accept="image/*"
                  class="hidden-file-input"
                  @change="onStep4CatalogImageFileChange"
                />
                <input
                  ref="step4ExtraAssetInputRef"
                  type="file"
                  multiple
                  accept="image/*,.pdf,.doc,.docx,.txt,.md,.csv"
                  class="hidden-file-input"
                  @change="onStep4ExtraAssetFileChange"
                />

                <div class="catalog-edit-header">
                  <strong>{{ formatCatalogHeadingLabel(siteRuntime.siteType) }} 직접 편집 · {{ editableProducts.length }}종</strong>
                  <button type="button" class="tiny-add-btn" @click="addEditableProduct">+ 항목 추가</button>
                </div>
                <div class="editable-item-list">
                  <div v-for="(prod, pIdx) in editableProducts" :key="prod.id || pIdx" class="editable-item-card">
                    <div class="editable-card-top">
                      <span>항목 #{{ pIdx + 1 }}</span>
                      <div class="screen-head-actions">
                        <button
                          type="button"
                          class="order-mini-btn"
                          :disabled="pIdx === 0"
                          title="위로 이동"
                          @click="moveEditableProduct(pIdx, -1)"
                        >
                          ↑
                        </button>
                        <button
                          type="button"
                          class="order-mini-btn"
                          :disabled="pIdx === editableProducts.length - 1"
                          title="아래로 이동"
                          @click="moveEditableProduct(pIdx, 1)"
                        >
                          ↓
                        </button>
                        <button type="button" class="tiny-del-btn" @click="editableProducts.splice(pIdx, 1)">삭제</button>
                      </div>
                    </div>
                    <div class="item-media-row">
                      <img v-if="prod.pic" :src="prod.pic" :alt="prod.name" class="item-mini-thumb" />
                      <div v-else class="item-thumb-empty">사진 미등록</div>
                      <div class="item-media-controls">
                        <div class="item-media-btn-row">
                          <button
                            type="button"
                            class="tiny-add-btn"
                            :disabled="busy || assetUploading"
                            @click="generateAiCatalogItemImage('PRODUCT', pIdx)"
                          >
                            AI 이미지 생성
                          </button>
                          <button
                            type="button"
                            class="tiny-add-btn"
                            :disabled="assetUploading"
                            @click="triggerCatalogItemImageUpload('PRODUCT', pIdx)"
                          >
                            + 사진 업로드
                          </button>
                          <button
                            type="button"
                            class="order-mini-btn"
                            @click="toggleCatalogUrlEditor(`prod-${pIdx}`)"
                          >
                            {{ expandedImageUrlKeys[`prod-${pIdx}`] ? 'URL 닫기' : 'URL 입력' }}
                          </button>
                          <button
                            v-if="prod.pic"
                            type="button"
                            class="tiny-del-btn"
                            @click="prod.pic = ''"
                          >
                            비우기
                          </button>
                        </div>
                        <select
                          v-if="imageAssets.length > 0"
                          class="asset-picker-select"
                          :value="prod.pic"
                          @change="(e: Event) => { const v = (e.target as HTMLSelectElement).value; if (v) prod.pic = v; }"
                        >
                          <option value="">보관함 사진에서 선택 · {{ imageAssets.length }}</option>
                          <option v-for="img in imageAssets" :key="img.id" :value="img.fileUrl">
                            {{ img.caption || img.originalName }}
                          </option>
                        </select>
                      </div>
                    </div>
                    <div v-if="expandedImageUrlKeys[`prod-${pIdx}`]" class="catalog-field">
                      <label>이미지 URL</label>
                      <input v-model="prod.pic" type="text" placeholder="https://... 또는 업로드 경로 입력" />
                    </div>
                    <div class="catalog-field">
                      <label>상품명</label>
                      <input v-model="prod.name" type="text" placeholder="상품·서비스 이름을 입력하세요" />
                    </div>
                    <div class="catalog-field">
                      <label>카테고리</label>
                      <input v-model="prod.productCategoryName" type="text" placeholder="예: 한우 구이용, 선물세트" />
                    </div>
                    <div class="editable-price-row">
                      <div class="catalog-field">
                        <label>판매가 (원)</label>
                        <input v-model.number="prod.promotionPrice" type="number" min="0" placeholder="0" />
                      </div>
                      <div class="catalog-field">
                        <label>정상가 (원)</label>
                        <input v-model.number="prod.price" type="number" min="0" placeholder="0" />
                      </div>
                    </div>
                    <div class="editable-price-row">
                      <div class="catalog-field">
                        <label>판매 단위</label>
                        <input v-model="prod.unit" type="text" placeholder="예: 세트, 팩, 개" />
                      </div>
                      <div class="catalog-field">
                        <label>재고 수량</label>
                        <input v-model.number="prod.stock" type="number" min="0" placeholder="0" />
                      </div>
                    </div>
                    <div class="catalog-field">
                      <label>한줄 소개·혜택</label>
                      <input v-model="prod.subTitle" type="text" placeholder="핵심 매력 포인트 및 포함 혜택을 입력하세요" />
                    </div>
                    <div class="catalog-field">
                      <label>상품 상세 설명</label>
                      <textarea v-model="prod.detailDesc" rows="2" placeholder="소재, 사이즈, 배송 안내 등 상세 설명을 자유롭게 입력하세요"></textarea>
                    </div>
                    <div class="catalog-field">
                      <div class="flex items-center justify-between mb-1">
                        <label>옵션 · SKU 구성 ({{ Array.isArray(prod.skus) ? prod.skus.length : 0 }}종)</label>
                        <button
                          type="button"
                          class="tiny-add-btn"
                          data-testid="add-sku-option-btn"
                          @click="addProductSkuOption(pIdx)"
                        >
                          + 옵션 추가
                        </button>
                      </div>
                      <div v-if="Array.isArray(prod.skus) && prod.skus.length > 0" class="space-y-1.5">
                        <div
                          v-for="(sku, sIdx) in prod.skus"
                          :key="sku.id || sIdx"
                          class="grid grid-cols-12 gap-1.5 items-center"
                        >
                          <input
                            v-model="sku.option"
                            type="text"
                            class="col-span-5"
                            placeholder="옵션명 (예: 블랙 / L)"
                          />
                          <input
                            v-model.number="sku.price"
                            type="number"
                            min="0"
                            class="col-span-3"
                            placeholder="가격"
                          />
                          <input
                            v-model.number="sku.stock"
                            type="number"
                            min="0"
                            class="col-span-2"
                            placeholder="재고"
                          />
                          <button
                            type="button"
                            class="col-span-2 tiny-del-btn"
                            @click="removeProductSkuOption(pIdx, sIdx)"
                          >
                            삭제
                          </button>
                        </div>
                      </div>
                    </div>
                  </div>
                </div>

                <div class="catalog-edit-header" style="margin-top: 10px">
                  <strong>매거진 아티클 편집 · {{ editableArticles.length }}건</strong>
                  <button type="button" class="tiny-add-btn" @click="addEditableArticle">+ 아티클 추가</button>
                </div>
                <div class="editable-item-list">
                  <div v-for="(art, aIdx) in editableArticles" :key="art.id || aIdx" class="editable-item-card">
                    <div class="editable-card-top">
                      <span>아티클 #{{ aIdx + 1 }}</span>
                      <div class="screen-head-actions">
                        <button
                          type="button"
                          class="order-mini-btn"
                          :disabled="aIdx === 0"
                          title="위로 이동"
                          @click="moveEditableArticle(aIdx, -1)"
                        >
                          ↑
                        </button>
                        <button
                          type="button"
                          class="order-mini-btn"
                          :disabled="aIdx === editableArticles.length - 1"
                          title="아래로 이동"
                          @click="moveEditableArticle(aIdx, 1)"
                        >
                          ↓
                        </button>
                        <button type="button" class="tiny-del-btn" @click="editableArticles.splice(aIdx, 1)">삭제</button>
                      </div>
                    </div>
                    <div class="item-media-row">
                      <img v-if="art.cover" :src="art.cover" :alt="art.title" class="item-mini-thumb" />
                      <div v-else class="item-thumb-empty">커버 없음</div>
                      <div class="item-media-controls">
                        <div class="item-media-btn-row">
                          <button
                            type="button"
                            class="tiny-add-btn"
                            :disabled="busy || assetUploading"
                            @click="generateAiCatalogItemImage('ARTICLE', aIdx)"
                          >
                            AI 커버 생성
                          </button>
                          <button
                            type="button"
                            class="tiny-add-btn"
                            :disabled="assetUploading"
                            @click="triggerCatalogItemImageUpload('ARTICLE', aIdx)"
                          >
                            + 커버 업로드
                          </button>
                          <button
                            type="button"
                            class="order-mini-btn"
                            @click="toggleCatalogUrlEditor(`art-${aIdx}`)"
                          >
                            {{ expandedImageUrlKeys[`art-${aIdx}`] ? 'URL 닫기' : 'URL 입력' }}
                          </button>
                          <button
                            v-if="art.cover"
                            type="button"
                            class="tiny-del-btn"
                            @click="art.cover = ''"
                          >
                            비우기
                          </button>
                        </div>
                        <select
                          v-if="imageAssets.length > 0"
                          class="asset-picker-select"
                          :value="art.cover"
                          @change="(e: Event) => { const v = (e.target as HTMLSelectElement).value; if (v) art.cover = v; }"
                        >
                          <option value="">보관함 사진에서 선택 · {{ imageAssets.length }}</option>
                          <option v-for="img in imageAssets" :key="img.id" :value="img.fileUrl">
                            {{ img.caption || img.originalName }}
                          </option>
                        </select>
                      </div>
                    </div>
                    <div v-if="expandedImageUrlKeys[`art-${aIdx}`]" class="catalog-field">
                      <label>커버 이미지 URL</label>
                      <input v-model="art.cover" type="text" placeholder="커버 이미지 URL 직접 입력" />
                    </div>
                    <div class="catalog-field">
                      <label>아티클 제목</label>
                      <input v-model="art.title" type="text" placeholder="매거진 아티클 제목" />
                    </div>
                    <div class="editable-price-row">
                      <div class="catalog-field">
                        <label>카테고리</label>
                        <input v-model="art.categoryName" type="text" placeholder="카테고리" />
                      </div>
                      <div class="catalog-field">
                        <label>작성자</label>
                        <input v-model="art.author" type="text" placeholder="작성자" />
                      </div>
                    </div>
                    <div class="catalog-field">
                      <label>한줄 요약</label>
                      <input v-model="art.description" type="text" placeholder="목록 노출용 한줄 요약 설명" />
                    </div>
                    <div class="catalog-field">
                      <label>상세 본문</label>
                      <textarea v-model="art.bodyHtml" rows="2" placeholder="아티클 상세 본문 내용"></textarea>
                    </div>
                  </div>
                </div>

                <div class="catalog-edit-header" style="margin-top: 10px">
                  <strong>포토 갤러리 {{ previewGalleryImages.length }}장 &amp; 참고문서 {{ previewDownloadableDocs.length }}건</strong>
                  <button
                    type="button"
                    class="tiny-add-btn"
                    :disabled="assetUploading"
                    @click="triggerStep4ExtraAssetUpload"
                  >
                    + 갤러리·자료 파일 추가
                  </button>
                </div>

                <div class="catalog-sticky-save-bar">
                  <button type="button" class="primary-btn full" :disabled="busy" @click="saveCatalogAndArticlesOverrides">
                    {{ busy ? '저장 중...' : '상품·매거진 변경사항 즉시 반영' }}
                  </button>
                </div>
              </div>

              <!-- 탭 4: 온라인 예약·신청 폼 & AI 컨시어지 직접 편집 -->
              <div v-else-if="step4Tab === 'FORM_EDIT'" class="tab-pane">
                <div class="mini-field">
                  <label>온라인 예약·신청 폼 제목</label>
                  <input
                    v-model="editableCmsForm.title"
                    type="text"
                    placeholder="예: 냇가 평상 & 독채 민박 사전 예약 신청"
                  />
                </div>
                <div class="mini-field">
                  <label>예약·신청 폼 상세 안내 문구</label>
                  <textarea
                    v-model="editableCmsForm.description"
                    rows="3"
                    placeholder="예: 원하시는 방문 일자와 인원수를 남겨주시면 호스트가 확인 후 안내 문자를 드립니다."
                  ></textarea>
                </div>
                <div class="mini-field">
                  <label>신청 제출 버튼 문구</label>
                  <input
                    v-model="editableCmsForm.submitText"
                    type="text"
                    placeholder="예: 온라인 예약·문의 접수"
                  />
                </div>
                <div class="mini-field">
                  <label>AI 브랜드 컨시어지 환영 인사말</label>
                  <textarea
                    v-model="editableCmsForm.conciergeGreeting"
                    rows="2"
                    placeholder="예: 안녕하세요! 객실 요금, 평상 예약, 계절 메뉴, 오시는 길 등 궁금한 점을 물어보세요."
                  ></textarea>
                </div>

                <button type="button" class="primary-btn full" :disabled="busy" @click="saveFormOverrides">
                  {{ busy ? '저장 중...' : '예약 폼·컨시어지 설정 즉시 반영' }}
                </button>
              </div>

              <!-- 탭 5: 배송비 정책 · 사업자 정보 · 법적 약관 직접 편집 (SyncShop shop_site SSOT 동기화) -->
              <div v-else-if="step4Tab === 'STORE_POLICY'" class="tab-pane" data-testid="step4-store-policy-pane">
                <strong class="block text-xs font-bold text-slate-800 mb-2">1. 배송비 정책</strong>
                <div class="editable-price-row">
                  <div class="mini-field">
                    <label>기본 배송비 (원)</label>
                    <input v-model.number="editableStorePolicy.baseShippingFee" type="number" min="0" data-testid="policy-base-shipping-input" />
                  </div>
                  <div class="mini-field">
                    <label>무료배송 기준 (원)</label>
                    <input v-model.number="editableStorePolicy.freeShippingThreshold" type="number" min="0" data-testid="policy-free-threshold-input" />
                  </div>
                </div>
                <div class="mini-field">
                  <label>도서산간 추가비 (원)</label>
                  <input v-model.number="editableStorePolicy.remoteAreaFee" type="number" min="0" />
                </div>

                <strong class="block text-xs font-bold text-slate-800 mt-3 mb-2">2. 전자상거래 사업자 정보 (푸터 표시)</strong>
                <div class="editable-price-row">
                  <div class="mini-field">
                    <label>상호명</label>
                    <input v-model="editableStorePolicy.companyName" type="text" placeholder="예: 주식회사 아날로그랩" data-testid="policy-company-name-input" />
                  </div>
                  <div class="mini-field">
                    <label>대표자명</label>
                    <input v-model="editableStorePolicy.ceoName" type="text" placeholder="예: 홍길동" />
                  </div>
                </div>
                <div class="editable-price-row">
                  <div class="mini-field">
                    <label>사업자등록번호</label>
                    <input v-model="editableStorePolicy.businessRegNo" type="text" placeholder="예: 123-45-67890" />
                  </div>
                  <div class="mini-field">
                    <label>통신판매업신고</label>
                    <input v-model="editableStorePolicy.ecommerceLicenseNo" type="text" placeholder="예: 제2026-서울강남-0001호" />
                  </div>
                </div>
                <div class="mini-field">
                  <label>사업장 주소</label>
                  <input v-model="editableStorePolicy.address" type="text" placeholder="사업장 소재지 주소 입력" />
                </div>
                <div class="editable-price-row">
                  <div class="mini-field">
                    <label>고객센터 전화</label>
                    <input v-model="editableStorePolicy.csPhone" type="text" placeholder="예: 02-1234-5678" />
                  </div>
                  <div class="mini-field">
                    <label>고객센터 이메일</label>
                    <input v-model="editableStorePolicy.csEmail" type="email" placeholder="cs@example.com" />
                  </div>
                </div>

                <strong class="block text-xs font-bold text-slate-800 mt-3 mb-2">3. 이용약관 · 개인정보 · 교환/환불 안내</strong>
                <div class="mini-field">
                  <label>이용약관</label>
                  <textarea v-model="editableStorePolicy.terms" rows="2" placeholder="스토어 이용약관 전문을 입력하세요"></textarea>
                </div>
                <div class="mini-field">
                  <label>개인정보처리방침</label>
                  <textarea v-model="editableStorePolicy.privacy" rows="2" placeholder="개인정보 수집·이용 및 보관 방침을 입력하세요"></textarea>
                </div>
                <div class="mini-field">
                  <label>교환·반품·청약철회</label>
                  <textarea v-model="editableStorePolicy.refund" rows="2" placeholder="수령 후 7일 이내 교환·반품 정책 및 반송 주소를 입력하세요"></textarea>
                </div>

                <button
                  type="button"
                  class="primary-btn full"
                  data-testid="save-store-policy-btn"
                  :disabled="busy"
                  @click="saveStorePolicyOverrides"
                >
                  {{ busy ? '저장 중...' : '스토어 정책·사업자 정보 즉시 반영' }}
                </button>
              </div>

              <div class="step4-left-open-box">
                <div class="step4-left-sub-links">
                  <button
                    type="button"
                    class="text-link-btn"
                    @click="openLiveSiteBySlug(siteRuntime.siteSlug || '')"
                  >
                    {{ siteRuntime.isPublished ? '라이브 사이트 열기' : '내 사이트 미리보기' }} /s/{{ siteRuntime.siteSlug }} ↗
                  </button>
                  <button
                    type="button"
                    class="text-link-btn"
                    @click="goToStep(6)"
                  >
                    도메인·공개범위 고급 설정 →
                  </button>
                </div>
              </div>
            </div>

            <StudioStep4LivePreviewStage
              :viewport-mode="viewportMode"
              :visual-form="visualForm"
              :site-runtime="siteRuntime"
              :preview-brand-name="previewBrandName"
              :preview-hero-style="previewHeroStyle"
              :preview-products="previewProducts"
              :preview-categories="previewCategories"
              :preview-gallery-images="previewGalleryImages"
              :preview-articles="previewArticles"
              :preview-downloadable-docs="previewDownloadableDocs"
              :preview-feature-blocks="previewFeatureBlocks"
              :editable-cms-form="editableCmsForm"
              @focus-tab="focusStep4Editor"
              @update:viewport-mode="(mode) => (viewportMode = mode)"
              @open-live-site="openLiveSiteBySlug"
            />
          </div>
          <div v-else class="empty-step-box">
            <strong>아직 제작된 내 사이트 화면이 없습니다.</strong>
            <p>아래 버튼을 눌러 AI가 설계한 구성으로 내 사이트 화면 자동 제작을 실행해 주세요.</p>
            <button type="button" class="primary-btn" :disabled="busy" @click="provisionAndGoStep4(false)">
              {{ busy ? '사이트 화면 제작 중...' : '내 사이트 화면 자동 제작 실행 →' }}
            </button>
          </div>
        </div>

        <!-- 5단계: WebIDE 코드 편집 -->
        <StudioStep5WebIdePanel
          v-else-if="activeStep === 5"
          :busy="busy"
          :active-site-slug="activeSiteSlug"
          :web-ide-data="webIdeData"
          :web-ide-files="webIdeFiles"
          :active-file-index="activeFileIndex"
          :active-web-ide-file="activeWebIdeFile"
          :web-ide-commit-msg="webIdeCommitMsg"
          :git-repo-info="gitRepoInfo"
          :show-git-config-form="showGitConfigForm"
          :git-form="gitForm"
          @go-step="goToStep"
          @sync-step4-to-webide="syncStep4ToWebIde"
          @update:web-ide-commit-msg="(val) => (webIdeCommitMsg = val)"
          @save-and-build="saveAndBuildWebIde"
          @ai-fix-build="runAiFixBuild"
          @update:show-git-config-form="(val) => (showGitConfigForm = val)"
          @provision-git-repo="provisionGitRepository"
          @push-webide-to-git="pushWebIdeToGit"
          @rotate-git-keys="rotateGitDeveloperKeys"
          @copy-text="copyTextToClipboard"
          @add-file="addNewWebIdeFile"
          @remove-file="removeWebIdeFile"
          @update:active-file-index="(idx) => (activeFileIndex = idx)"
          @format-json="formatActiveJsonFile"
        />

        <!-- 6단계: 빌드 & 배포 -->
        <StudioStep6DeployPanel
          v-else-if="activeStep === 6"
          :busy="busy"
          :site-runtime="siteRuntime"
          :preview-brand-name="previewBrandName"
          :preview-products-count="previewProducts.length"
          :preview-articles-count="previewArticles.length"
          :preview-gallery-count="previewGalleryImages.length"
          :preview-docs-count="previewDownloadableDocs.length"
          :deploy-form="deployForm"
          @open-live-site="openLiveSiteBySlug"
          @open-shop-admin="openShopAdminConsoleFromStudio"
          @go-step="goToStep"
          @unpublish="executeUnpublish"
          @deploy="executeDeploy"
          @rollback-release="rollbackRelease"
          @provision-step4="provisionAndGoStep4(false)"
        />
      </section>
    </div>

    <StudioPublishModal
      :open="showPublishModal"
      :busy="busy"
      :site-runtime="siteRuntime"
      :deploy-form="deployForm"
      @close="showPublishModal = false"
      @confirm="confirmPublishFromModal"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import {
  kkumzApi,
  kkumzAuth,
  openAuthModal,
  formatSiteTypeLabel,
  formatDeployModeLabel,
} from '@/api/kkumzApi';
import { isBespokeRuntime } from '@/components/storefront/kkumzRuntimeBridge';
import StudioTopbar from './StudioTopbar.vue';
import StudioAccessDeniedSection from './StudioAccessDeniedSection.vue';
import StudioSidebar from './StudioSidebar.vue';
import StudioStatusBanners from './StudioStatusBanners.vue';
import StudioStep1AssetUploadPanel from './StudioStep1AssetUploadPanel.vue';
import StudioStep1FeatureCatalogPanel from './StudioStep1FeatureCatalogPanel.vue';
import StudioStep2BrandPanel from './StudioStep2BrandPanel.vue';
import StudioStep3SpecPanel from './StudioStep3SpecPanel.vue';
import StudioStep4LivePreviewStage from './StudioStep4LivePreviewStage.vue';
import StudioStep5WebIdePanel from './StudioStep5WebIdePanel.vue';
import StudioStep6DeployPanel from './StudioStep6DeployPanel.vue';
import StudioPublishModal from './StudioPublishModal.vue';
import {
  formatCatalogHeadingLabel,
  formatHeroStyleLabel,
  formatWorkVersionLabel,
} from './studioFormatters';
import { useStudioState } from './useStudioState';
import { useStudioIdeAndDeploy } from './useStudioIdeAndDeploy';
import { useStudioRefineAndAssets } from './useStudioRefineAndAssets';
import { useStudioWorkflow } from './useStudioWorkflow';

const router = useRouter();
const sidebarCompact = ref(false);
const expandedImageUrlKeys = reactive<Record<string, boolean>>({});
function toggleCatalogUrlEditor(key: string) {
  expandedImageUrlKeys[key] = !expandedImageUrlKeys[key];
}
const state = useStudioState();
const ideAndDeploy = useStudioIdeAndDeploy(state);
const refineAndAssets = useStudioRefineAndAssets(state);
const workflow = useStudioWorkflow(state, ideAndDeploy.loadWebIde);

const {
  easyMode,
  step1Tab,
  showStep4AddableSections,
  hasIntentAnalysisResult,
  liveOpenCelebration,
  showPublishModal,
  displayedSteps,
  siteTypes,
  assetTypes,
  assetTypeLabels,
  studioPresets,
  layoutLabels,
  componentLabels,
  featureCatalog,
  featureCategories,
  heroStyles,
  themeArchetypes,
  fontPresets,
  enabledFeatures,
  aiIntentAnalysis,
  clarificationAnswers,
  preferredRenderTrack,
  intakeAction,
  intakeNeedsUserInput,
  intakeRenderTrack,
  intakeClarificationQuestions,
  intakeReferenceBrief,
  intakeDesignSpec,
  intakeNegativeConstraints,
  featureSearchQuery,
  activeFeatureCategoryTab,
  analyzingIntent,
  step4HeroInputRef,
  step4CatalogImageInputRef,
  step4ExtraAssetInputRef,
  uploadAssetType,
  assetUploading,
  ideas,
  selectedIdeaId,
  currentIdea,
  accessDenied,
  accessDeniedOwner,
  accessDeniedBrand,
  activeStep,
  busy,
  busyMessage,
  busySteps,
  generatingNames,
  generatingLogos,
  toastMessage,
  toastType,
  errorBanner,
  specEditMode,
  step4Tab,
  formStep1,
  newTagInput,
  namingTonePreference,
  keywordHint,
  selectedNameId,
  selectedLogoId,
  customBrandForm,
  editableSpecMarkdown,
  editableHighlights,
  editableScreens,
  siteRuntime,
  viewportMode,
  chatInstruction,
  visualForm,
  editableProducts,
  editableArticles,
  editableCmsForm,
  editableStorePolicy,
  webIdeData,
  webIdeFiles,
  activeFileIndex,
  webIdeCommitMsg,
  showGitConfigForm,
  gitForm,
  gitRepoInfo,
  deployForm,
  nameSuggestions,
  logoSuggestions,
  ideaVersions,
  ideaAssets,
  selectableAssetTypes,
  imageAssets,
  previewGalleryImages,
  previewDownloadableDocs,
  previewHeroStyle,
  selectedNameObj,
  selectedLogoObj,
  previewBrandName,
  previewLogoSvg,
  activeSiteSlug,
  activeWebIdeFile,
  previewProducts,
  previewCategories,
  previewArticles,
  previewFeatureBlocks,
  recommendedFeatureCodes,
  enabledFeatureSummaries,
  aiFeatureReasons,
  customFeatureRequests,
  filteredFeatureCatalog,
  activeRuntimeFeatures,
  addableRuntimeFeatures,
  setStudioMode,
  openLiveSiteBySlug,
  onStep1PromptInput,
  runErrorRetry,
  forceMoveToStep2,
  formatAssetTypeLabel,
  toggleFeatureCard,
  addCustomFeatureRequest,
  removeCustomFeatureRequest,
  selectRecommendedFeatures,
  applyExpandedPrompt,
  applyStarterPreset,
  addStep1Tag,
  renderLogoWithBrand,
  onCustomBrandNameInput,
  onCustomSlugInput,
  onCustomPaletteChange,
  addSpecHighlightItem,
  removeSpecHighlightItem,
  syncHighlightsToMarkdown,
  syncMarkdownToHighlights,
  addEditableScreen,
  moveEditableScreen,
} = state;

const {
  provisionGitRepository,
  pushWebIdeToGit,
  rotateGitDeveloperKeys,
  copyTextToClipboard,
  addNewWebIdeFile,
  removeWebIdeFile,
  formatActiveJsonFile,
  syncStep4ToWebIde,
  saveAndBuildWebIde,
  runAiFixBuild,
  executeDeploy,
  executeUnpublish,
  executeQuickLiveOpen,
  copyLiveSiteUrl,
  rollbackRelease,
} = ideAndDeploy;

const {
  focusStep4Editor,
  moveEditableProduct,
  moveEditableArticle,
  applyChatRefine,
  applyQuickTheme,
  regenerateSiteAll,
  generateAiHeroImage,
  generateAiCatalogItemImage,
  addSectionByChat,
  removeSectionFromSite,
  handleUploadIdeaFiles,
  onAssetMetaChange,
  applyAssetTextToPrompt,
  removeIdeaAsset,
  handleStep2LogoUpload,
  triggerStep4HeroUpload,
  onStep4HeroFileChange,
  onPickHeroAsset,
  triggerCatalogItemImageUpload,
  onStep4CatalogImageFileChange,
  triggerStep4ExtraAssetUpload,
  onStep4ExtraAssetFileChange,
  saveVisualThemeOverrides,
  saveFormOverrides,
  saveStorePolicyOverrides,
  openShopAdminConsoleFromStudio,
  addEditableProduct,
  addProductSkuOption,
  removeProductSkuOption,
  addEditableArticle,
  saveCatalogAndArticlesOverrides,
} = refineAndAssets;

const {
  runIntentAnalysis,
  saveEnabledFeaturesToServer,
  removeEditableScreen,
  initStudio,
  onSelectIdea,
  syncStepToRouteQuery,
  goToStep,
  saveCurrentIdeaAndGoStep2,
  createNewIdeaFromStep1,
  runOneClickAutoComplete,
  regenerateNames,
  regenerateLogos,
  selectNameCandidate,
  selectLogoCandidate,
  confirmBrandAndNext,
  regenerateSpec,
  saveSpecVersion,
  rollbackSpecVersion,
  provisionAndGoStep4,
} = workflow;

const isBespokePreview = computed(() => isBespokeRuntime(siteRuntime.value));

watch(isBespokePreview, (bespoke) => {
  if (bespoke && step4Tab.value !== 'AI_CHAT' && step4Tab.value !== 'CATALOG_EDIT') {
    step4Tab.value = 'AI_CHAT';
  }
});

function handleSetStudioMode(isEasy: boolean) {
  setStudioMode(isEasy);
  if (selectedIdeaId.value) {
    syncStepToRouteQuery(activeStep.value);
  }
}

function handleForceMoveToStep2() {
  forceMoveToStep2();
  if (selectedIdeaId.value) {
    syncStepToRouteQuery(2);
  }
}

function applyVisualArchetypeRemix(arch: {
  code: string;
  label: string;
  surfaceMode?: string;
  fontPreset?: string;
  heroStyle?: string;
  radius?: string;
  primary?: string;
  secondary?: string;
  accent?: string;
  surface?: string;
}) {
  visualForm.value.themeArchetype = arch.code;
  if (arch.heroStyle) visualForm.value.heroStyle = arch.heroStyle;
  if (arch.surfaceMode) visualForm.value.surfaceMode = arch.surfaceMode;
  if (arch.fontPreset) visualForm.value.fontPreset = arch.fontPreset;
  if (arch.radius) visualForm.value.radius = arch.radius;
  if (arch.primary) visualForm.value.primaryColor = arch.primary;
  if (arch.secondary) visualForm.value.secondaryColor = arch.secondary;
  if (arch.accent) visualForm.value.accentColor = arch.accent;
  if (arch.surface) visualForm.value.surfaceColor = arch.surface;
}

function handleStep4PrimaryPublishClick() {
  if (!siteRuntime.value || busy.value) return;
  if (!siteRuntime.value.isPublished) {
    if (deployForm.value.visibility === 'PRIVATE') {
      deployForm.value.visibility = 'PUBLIC';
    }
    showPublishModal.value = true;
    return;
  }
  executeQuickLiveOpen();
}

async function confirmPublishFromModal() {
  showPublishModal.value = false;
  await executeQuickLiveOpen();
}

watch(
  () => kkumzAuth.user?.username,
  () => {
    initStudio();
  },
);

onMounted(() => {
  initStudio();
});
</script>

<style scoped src="./studio-view.css"></style>
