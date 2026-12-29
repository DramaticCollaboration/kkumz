import { kkumzApi } from '@/api/kkumzApi';
import type { StudioEntity, StudioState } from './useStudioState';

export function useStudioRefineAndAssets(state: StudioState) {
  const {
    activeSiteSlug,
    assetUploading,
    busy,
    busyMessage,
    catalogUploadTarget,
    chatInstruction,
    currentIdea,
    editableArticles,
    editableCmsForm,
    editableProducts,
    editableStorePolicy,
    enabledFeatures,
    errorBanner,
    formStep1,
    ideas,
    imageAssets,
    previewBrandName,
    previewLogoSvg,
    renderLogoWithBrand,
    reportError,
    selectedIdeaId,
    selectedLogoId,
    showToast,
    siteRuntime,
    step4CatalogImageInputRef,
    step4ExtraAssetInputRef,
    step4HeroInputRef,
    step4Tab,
    syncCustomBrandFromSelection,
    syncVisualFormFromRuntime,
    visualForm,
  } = state;

  function focusStep4Editor(tab: 'AI_CHAT' | 'VISUAL_THEME' | 'CATALOG_EDIT' | 'FORM_EDIT' | 'STORE_POLICY') {
    step4Tab.value = tab;
  }

  function moveEditableProduct(idx: number, delta: number) {
    const target = idx + delta;
    if (target < 0 || target >= editableProducts.value.length) return;
    const tmp = editableProducts.value[idx];
    editableProducts.value[idx] = editableProducts.value[target];
    editableProducts.value[target] = tmp;
  }

  function moveEditableArticle(idx: number, delta: number) {
    const target = idx + delta;
    if (target < 0 || target >= editableArticles.value.length) return;
    const tmp = editableArticles.value[idx];
    editableArticles.value[idx] = editableArticles.value[target];
    editableArticles.value[target] = tmp;
  }

  async function applyChatRefine() {
    if (!siteRuntime.value || !chatInstruction.value.trim()) {
      if (!chatInstruction.value.trim()) {
        showToast('수정할 디자인·문구 지시 내용을 입력해 주세요.', 'error');
      }
      return;
    }
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = 'AI 대화형 수정 사항을 프리뷰에 실시간 반영하고 있습니다...';
    try {
      siteRuntime.value = (await kkumzApi.chatRefineSite(siteRuntime.value.siteSlug || '', {
        instruction: chatInstruction.value.trim(),
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      chatInstruction.value = '';
      showToast('대화형 디자인 수정 사항이 프리뷰에 즉시 반영되었습니다.', 'success');
    } catch (err) {
      reportError(
        err,
        '대화형 디자인 수정에 실패했습니다',
        'AI 수정 지시를 반영하는 중 오류가 발생했습니다.',
        () => applyChatRefine(),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function applyQuickTheme(instruction: string) {
    chatInstruction.value = instruction;
    await applyChatRefine();
  }

  async function regenerateSiteAll(options: { regenerateCopy: boolean; regenerateImages: boolean }) {
    if (!siteRuntime.value || busy.value) return;
    const slug = String(siteRuntime.value.siteSlug || '');
    if (!slug) return;
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = options.regenerateCopy
      ? 'AI가 업종 맞춤 상품·브랜드 스토리·이미지를 처음부터 다시 구성하고 있습니다...'
      : 'AI가 현재 브랜드·상품에 어울리는 대표 배너와 상품 이미지를 새로 생성하고 있습니다...';
    try {
      siteRuntime.value = (await kkumzApi.regenerateSiteContent(slug, {
        regenerateCopy: options.regenerateCopy,
        regenerateImages: options.regenerateImages,
        styleNote: chatInstruction.value.trim() || undefined,
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      if (selectedIdeaId.value) {
        try {
          currentIdea.value = (await kkumzApi.getIdeaDetail(selectedIdeaId.value)) as StudioEntity;
        } catch {
          // 자산 목록 갱신 생략
        }
      }
      showToast(
        options.regenerateCopy
          ? 'AI가 사이트 콘텐츠와 도메인 맞춤 이미지를 새롭게 재구성했습니다.'
          : 'AI가 사이트 대표 배너와 상품·아티클 이미지를 새로 생성했습니다.',
        'success',
      );
    } catch (err) {
      reportError(
        err,
        'AI 사이트 재구성에 실패했습니다',
        'AI 이미지 또는 콘텐츠를 재생성하는 중 오류가 발생했습니다.',
        () => regenerateSiteAll(options),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function generateAiHeroImage() {
    if (!siteRuntime.value || busy.value) return;
    const slug = String(siteRuntime.value.siteSlug || '');
    if (!slug) return;
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = 'AI가 브랜드 분위기에 맞는 대표 히어로 배너 이미지를 생성하고 있습니다...';
    try {
      siteRuntime.value = (await kkumzApi.generateSiteImage(slug, {
        targetType: 'HERO',
        caption: visualForm.value.heroTitle || previewBrandName.value,
        size: '1344x768',
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      if (selectedIdeaId.value) {
        try {
          currentIdea.value = (await kkumzApi.getIdeaDetail(selectedIdeaId.value)) as StudioEntity;
        } catch {
          // 자산 목록 갱신 생략
        }
      }
      showToast('AI 대표 배너 이미지가 생성되어 프리뷰에 즉시 반영되었습니다.', 'success');
    } catch (err) {
      reportError(
        err,
        'AI 배너 이미지 생성에 실패했습니다',
        '히어로 배너 이미지를 생성하는 중 오류가 발생했습니다.',
        () => generateAiHeroImage(),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function generateAiCatalogItemImage(kind: 'PRODUCT' | 'ARTICLE', index: number) {
    if (!siteRuntime.value || busy.value) return;
    const slug = String(siteRuntime.value.siteSlug || '');
    if (!slug) return;
    const targetItem = kind === 'PRODUCT' ? editableProducts.value[index] : editableArticles.value[index];
    const itemName = String(targetItem?.name || targetItem?.title || '').trim();
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = `'${itemName || (kind === 'PRODUCT' ? '상품' : '아티클')}' 맞춤 AI 이미지를 생성하고 있습니다...`;
    try {
      siteRuntime.value = (await kkumzApi.generateSiteImage(slug, {
        targetType: kind,
        targetIndex: index,
        itemName: itemName || undefined,
        caption: itemName || undefined,
        size: kind === 'PRODUCT' ? '1024x768' : '1344x768',
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      if (selectedIdeaId.value) {
        try {
          currentIdea.value = (await kkumzApi.getIdeaDetail(selectedIdeaId.value)) as StudioEntity;
        } catch {
          // 자산 목록 갱신 생략
        }
      }
      showToast('도메인 맞춤 AI 이미지가 생성되어 즉시 반영되었습니다.', 'success');
    } catch (err) {
      reportError(
        err,
        'AI 이미지 생성에 실패했습니다',
        '선택한 항목의 AI 이미지를 생성하는 중 오류가 발생했습니다.',
        () => generateAiCatalogItemImage(kind, index),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function addSectionByChat(feat: StudioEntity) {
    if (!siteRuntime.value || busy.value) return;
    const featCode = String(feat.featureCode || '').trim();
    const featTitle = String(feat.title || featCode).trim();
    if (!featCode) return;
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = `'${featTitle}' 구성을 내 사이트에 맞게 새로 만들고 있어요...`;
    try {
      siteRuntime.value = (await kkumzApi.chatRefineSite(siteRuntime.value.siteSlug || '', {
        instruction: `'${featTitle}'(${featCode}) 섹션을 현재 사이트 업종과 내용에 어울리게 새로 채워서 추가해줘.`,
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      if (Array.isArray(siteRuntime.value?.enabledFeatures)) {
        enabledFeatures.value = siteRuntime.value.enabledFeatures.map((c: unknown) => String(c));
      }
      showToast(`'${featTitle}' 구성을 화면에 추가했어요.`, 'success');
    } catch (err) {
      reportError(
        err,
        `'${featTitle}' 구성 추가에 실패했습니다`,
        '새 섹션을 추가하는 중 오류가 발생했습니다.',
        () => addSectionByChat(feat),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function removeSectionFromSite(feat: StudioEntity) {
    if (!siteRuntime.value || busy.value) return;
    const featCode = String(feat.featureCode || '').trim();
    const featTitle = String(feat.title || featCode).trim();
    if (!featCode) return;
    const currentCodes: string[] = Array.isArray(siteRuntime.value.enabledFeatures)
      ? siteRuntime.value.enabledFeatures.map((c: unknown) => String(c))
      : [...enabledFeatures.value];
    const nextEnabled = currentCodes.filter((c) => c !== featCode);
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = `'${featTitle}' 구성을 화면에서 정리하고 있어요...`;
    try {
      siteRuntime.value = (await kkumzApi.chatRefineSite(siteRuntime.value.siteSlug || '', {
        instruction: '',
        layoutOverrides: {
          enabledFeatures: nextEnabled,
        },
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      enabledFeatures.value = [...nextEnabled];
      showToast(`'${featTitle}' 구성을 화면에서 뺐어요.`, 'info');
    } catch (err) {
      reportError(
        err,
        `'${featTitle}' 구성 제거에 실패했습니다`,
        '섹션 구성을 변경하는 중 오류가 발생했습니다.',
        () => removeSectionFromSite(feat),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function ensureIdeaForUpload(): Promise<string> {
    if (selectedIdeaId.value) {
      return selectedIdeaId.value;
    }
    const prompt = formStep1.value.promptText.trim() || formStep1.value.title.trim();
    if (!prompt) {
      throw new Error('먼저 프로젝트 제목 또는 아이디어 설명을 한 줄 이상 입력해 주세요.');
    }
    const created = (await kkumzApi.createIdea({
      title: formStep1.value.title || prompt,
      promptText: prompt,
      siteType: formStep1.value.siteType,
      category: formStep1.value.category,
      tags: formStep1.value.tags,
      visibility: 'PRIVATE',
    })) as StudioEntity;
    ideas.value = ((await kkumzApi.listIdeas({ mineOnly: true })) || []) as StudioEntity[];
    const createdId = String(created.id || '');
    selectedIdeaId.value = createdId;
    currentIdea.value = created;
    return createdId;
  }

  async function handleUploadIdeaFiles(files: File[], targetAssetType = 'AUTO') {
    if (!files.length) return;
    errorBanner.value = null;
    assetUploading.value = true;
    busy.value = true;
    busyMessage.value = `${files.length}개의 보유 사진·문서 파일을 업로드하고 텍스트/메타데이터를 분석하고 있습니다...`;
    try {
      const ideaId = await ensureIdeaForUpload();
      await kkumzApi.uploadIdeaAssets(ideaId, files, targetAssetType, '', true);
      const detail = (await kkumzApi.getIdeaDetail(ideaId)) as StudioEntity;
      currentIdea.value = detail;
      if (detail.promptText) {
        formStep1.value.promptText = detail.promptText;
      }
      const selLogo =
        (detail.logoSuggestions || []).find((l) => l.isSelected) ||
        detail.logoSuggestions?.[0];
      if (selLogo) {
        selectedLogoId.value = String(selLogo.id || '');
      }
      syncCustomBrandFromSelection(detail);
      if (activeSiteSlug.value) {
        try {
          siteRuntime.value = (await kkumzApi.getSiteRuntime(activeSiteSlug.value)) as StudioEntity;
          syncVisualFormFromRuntime(siteRuntime.value);
        } catch {
          // 프로비저닝 전 상태 무시
        }
      }
      showToast(
        `파일 ${files.length}건이 업로드되어 프로젝트 자산 보관함 및 AI 프롬프트에 자동 반영되었습니다.`,
        'success',
      );
    } catch (err: unknown) {
      const errMsg = err instanceof Error ? err.message : undefined;
      reportError(
        err,
        '파일 업로드에 실패했습니다',
        errMsg || '선택한 사진·문서 파일을 업로드하는 중 오류가 발생했습니다.',
      );
    } finally {
      assetUploading.value = false;
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function onAssetMetaChange(asset: StudioEntity) {
    if (!selectedIdeaId.value || !asset?.id) return;
    try {
      await kkumzApi.updateIdeaAsset(selectedIdeaId.value, String(asset.id), {
        assetType: asset.assetType,
        caption: asset.caption || '',
        sortNo: asset.sortNo,
      });
      const detail = (await kkumzApi.getIdeaDetail(selectedIdeaId.value)) as StudioEntity;
      currentIdea.value = detail;
      if (activeSiteSlug.value) {
        siteRuntime.value = (await kkumzApi.getSiteRuntime(activeSiteSlug.value)) as StudioEntity;
        syncVisualFormFromRuntime(siteRuntime.value);
      }
      showToast('자산 용도 및 설명이 저장되었습니다.', 'success');
    } catch (err) {
      reportError(err, '자산 정보 수정에 실패했습니다', '파일 용도 및 설명을 변경하는 중 오류가 발생했습니다.');
    }
  }

  async function applyAssetTextToPrompt(asset: StudioEntity) {
    if (!selectedIdeaId.value || !asset?.id) return;
    busy.value = true;
    busyMessage.value = '업로드 자료 내용을 AI 프롬프트에 반영하고 있습니다...';
    try {
      const detail = (await kkumzApi.applyAssetToPrompt(selectedIdeaId.value, String(asset.id))) as StudioEntity;
      currentIdea.value = detail;
      formStep1.value.promptText = detail.promptText || formStep1.value.promptText;
      showToast('자료 설명 및 추출 텍스트가 AI 프롬프트에 추가되었습니다.', 'success');
    } catch (err) {
      reportError(err, '프롬프트 반영에 실패했습니다', '자산 내용을 프롬프트에 반영하는 중 오류가 발생했습니다.');
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function removeIdeaAsset(asset: StudioEntity) {
    if (!selectedIdeaId.value || !asset?.id) return;
    busy.value = true;
    busyMessage.value = '선택한 업로드 파일을 삭제하고 있습니다...';
    try {
      await kkumzApi.deleteIdeaAsset(selectedIdeaId.value, String(asset.id));
      const detail = (await kkumzApi.getIdeaDetail(selectedIdeaId.value)) as StudioEntity;
      currentIdea.value = detail;
      if (activeSiteSlug.value) {
        siteRuntime.value = (await kkumzApi.getSiteRuntime(activeSiteSlug.value)) as StudioEntity;
        syncVisualFormFromRuntime(siteRuntime.value);
      }
      showToast('업로드 파일이 삭제되었습니다.', 'info');
    } catch (err) {
      reportError(err, '파일 삭제에 실패했습니다', '업로드 자산을 삭제하는 중 오류가 발생했습니다.');
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function handleStep2LogoUpload(file: File) {
    if (!file || !selectedIdeaId.value) return;
    errorBanner.value = null;
    assetUploading.value = true;
    busy.value = true;
    busyMessage.value = '보유 로고 파일을 업로드하고 브랜드 키트에 등록하고 있습니다...';
    try {
      const detail = (await kkumzApi.uploadCustomBrandLogo(
        selectedIdeaId.value,
        file,
        previewBrandName.value,
      )) as StudioEntity;
      currentIdea.value = detail;
      const selLogo =
        (detail.logoSuggestions || []).find((l) => l.isSelected) ||
        detail.logoSuggestions?.[0];
      if (selLogo) {
        selectedLogoId.value = String(selLogo.id || '');
      }
      syncCustomBrandFromSelection(detail);
      showToast('보유 로고가 업로드되어 현재 브랜드 로고로 즉시 선택되었습니다.', 'success');
    } catch (err) {
      reportError(err, '보유 로고 업로드에 실패했습니다', '로고 파일을 등록하는 중 오류가 발생했습니다.');
    } finally {
      assetUploading.value = false;
      busy.value = false;
      busyMessage.value = '';
    }
  }

  function triggerStep4HeroUpload() {
    step4HeroInputRef.value?.click();
  }

  async function saveVisualThemeOverrides() {
    if (!siteRuntime.value) return;
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = '배너 문구·브랜드·사진·컬러·섹션 설정을 프리뷰에 적용하고 있습니다...';
    try {
      const updatedLogo = renderLogoWithBrand(
        siteRuntime.value.logoSvg || previewLogoSvg.value,
        visualForm.value.siteName || siteRuntime.value.siteName,
      );
      siteRuntime.value = (await kkumzApi.chatRefineSite(siteRuntime.value.siteSlug || '', {
        instruction: '',
        siteName: visualForm.value.siteName,
        brandSlogan: visualForm.value.brandSlogan,
        logoSvg: updatedLogo,
        tokenOverrides: {
          primary: visualForm.value.primaryColor,
          primaryColor: visualForm.value.primaryColor,
          secondary: visualForm.value.secondaryColor,
          secondaryColor: visualForm.value.secondaryColor,
          accent: visualForm.value.accentColor,
          accentColor: visualForm.value.accentColor,
          surface: visualForm.value.surfaceColor,
          surfaceColor: visualForm.value.surfaceColor,
          radius: visualForm.value.radius,
          surfaceMode: visualForm.value.surfaceMode,
          fontPreset: visualForm.value.fontPreset,
        },
        layoutOverrides: {
          themeArchetype: visualForm.value.themeArchetype,
          heroStyle: visualForm.value.heroStyle,
          customBadge: visualForm.value.customBadge,
          heroTitle: visualForm.value.heroTitle,
          heroSubtitle: visualForm.value.heroSubtitle,
          ctaText: visualForm.value.ctaText,
          primaryCta: visualForm.value.ctaText,
          heroBannerImage: visualForm.value.heroBannerImage,
          heroBannerCaption: visualForm.value.heroBannerCaption,
          showFlashDeal: visualForm.value.showFlashDeal,
          showPhotoGallery: visualForm.value.showPhotoGallery,
          showCmsArticles: visualForm.value.showCmsArticles,
          showCmsForm: visualForm.value.showCmsForm,
          showAiConcierge: visualForm.value.showAiConcierge,
        },
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      showToast('배너·브랜드·컬러·섹션 노출 설정이 라이브 프리뷰에 즉시 반영되었습니다.', 'success');
    } catch (err) {
      reportError(
        err,
        '배너·컬러 설정 적용에 실패했습니다',
        '비주얼 테마 설정을 저장하는 중 오류가 발생했습니다.',
        () => saveVisualThemeOverrides(),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function onStep4HeroFileChange(e: Event) {
    const input = e.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file || !selectedIdeaId.value) return;
    assetUploading.value = true;
    busy.value = true;
    busyMessage.value = '메인 히어로 배너 사진을 업로드하고 프리뷰에 반영하고 있습니다...';
    try {
      const uploaded = (await kkumzApi.uploadIdeaAssets(
        selectedIdeaId.value,
        [file],
        'HERO',
        visualForm.value.heroTitle || '',
        false,
      )) as unknown as StudioEntity[];
      const first = uploaded?.[0];
      if (first?.fileUrl) {
        visualForm.value.heroBannerImage = first.fileUrl;
        visualForm.value.heroBannerCaption = first.caption || first.originalName || '';
      }
      currentIdea.value = (await kkumzApi.getIdeaDetail(selectedIdeaId.value)) as StudioEntity;
      await saveVisualThemeOverrides();
    } catch (err) {
      reportError(err, '배너 사진 업로드에 실패했습니다', '히어로 배너 이미지를 업로드하는 중 오류가 발생했습니다.');
    } finally {
      assetUploading.value = false;
      busy.value = false;
      busyMessage.value = '';
    }
  }

  function onPickHeroAsset(fileUrl: string) {
    visualForm.value.heroBannerImage = fileUrl || '';
    const matched = imageAssets.value.find((a) => a.fileUrl === fileUrl);
    if (matched?.caption) {
      visualForm.value.heroBannerCaption = matched.caption;
    }
  }

  function triggerCatalogItemImageUpload(kind: 'PRODUCT' | 'ARTICLE', index: number) {
    catalogUploadTarget.value = { kind, index };
    step4CatalogImageInputRef.value?.click();
  }

  async function onStep4CatalogImageFileChange(e: Event) {
    const input = e.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    const target = catalogUploadTarget.value;
    catalogUploadTarget.value = null;
    if (!file || !target || !selectedIdeaId.value) return;

    assetUploading.value = true;
    busy.value = true;
    busyMessage.value = '상품·매거진 사진을 업로드하고 있습니다...';
    try {
      const itemCaption =
        target.kind === 'PRODUCT'
          ? editableProducts.value[target.index]?.name || ''
          : editableArticles.value[target.index]?.title || '';
      const uploaded = (await kkumzApi.uploadIdeaAssets(
        selectedIdeaId.value,
        [file],
        target.kind,
        itemCaption,
        false,
      )) as unknown as StudioEntity[];
      const first = uploaded?.[0];
      if (first?.fileUrl) {
        if (target.kind === 'PRODUCT' && editableProducts.value[target.index]) {
          editableProducts.value[target.index].pic = first.fileUrl;
        } else if (target.kind === 'ARTICLE' && editableArticles.value[target.index]) {
          editableArticles.value[target.index].cover = first.fileUrl;
        }
      }
      currentIdea.value = (await kkumzApi.getIdeaDetail(selectedIdeaId.value)) as StudioEntity;
      showToast('사진이 업로드되어 항목에 적용되었습니다. 하단 상품·매거진 상세 변경사항 즉시 반영을 눌러 저장하세요.', 'success');
    } catch (err) {
      reportError(err, '항목 사진 업로드에 실패했습니다', '사진을 업로드하는 중 오류가 발생했습니다.');
    } finally {
      assetUploading.value = false;
      busy.value = false;
      busyMessage.value = '';
    }
  }

  function triggerStep4ExtraAssetUpload() {
    step4ExtraAssetInputRef.value?.click();
  }

  async function onStep4ExtraAssetFileChange(e: Event) {
    const input = e.target as HTMLInputElement;
    const files = input.files ? Array.from(input.files) : [];
    input.value = '';
    if (!files.length) return;
    await handleUploadIdeaFiles(files, 'AUTO');
  }

  async function saveFormOverrides() {
    if (!siteRuntime.value) return;
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = '온라인 예약·신청 폼 및 AI 컨시어지 설정을 저장하고 있습니다...';
    try {
      const existingForm = siteRuntime.value.cmsForm || {};
      const customForm = {
        ...existingForm,
        title: editableCmsForm.value.title,
        formName: editableCmsForm.value.title,
        description: editableCmsForm.value.description,
        submitText: editableCmsForm.value.submitText,
      };
      siteRuntime.value = (await kkumzApi.chatRefineSite(siteRuntime.value.siteSlug || '', {
        instruction: '',
        layoutOverrides: {
          customCmsForm: customForm,
          conciergeGreeting: editableCmsForm.value.conciergeGreeting,
        },
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      showToast('온라인 예약·신청 폼 및 컨시어지 안내 문구가 즉시 반영되었습니다.', 'success');
    } catch (err) {
      reportError(
        err,
        '예약·신청 폼 저장에 실패했습니다',
        '온라인 신청 폼 정보를 저장하는 중 오류가 발생했습니다.',
        () => saveFormOverrides(),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  function addEditableProduct() {
    editableProducts.value.push({
      id: Date.now(),
      name: '',
      pic: '',
      price: 0,
      promotionPrice: 0,
      subTitle: '',
      detailDesc: '',
      stock: 10,
      unit: '개',
      brandName: siteRuntime.value?.siteName || '',
      productCategoryName: '',
      skus: [],
    });
  }

  function addProductSkuOption(productIdx: number) {
    const prod = editableProducts.value[productIdx];
    if (!prod) return;
    if (!Array.isArray(prod.skus)) {
      prod.skus = [];
    }
    const baseSellPrice = Number(prod.promotionPrice || prod.price || 0);
    prod.skus.push({
      option: `옵션 ${prod.skus.length + 1}`,
      price: baseSellPrice,
      promotionPrice: baseSellPrice,
      stock: 10,
    });
  }

  function removeProductSkuOption(productIdx: number, skuIdx: number) {
    const prod = editableProducts.value[productIdx];
    if (!prod || !Array.isArray(prod.skus)) return;
    prod.skus.splice(skuIdx, 1);
  }

  async function saveStorePolicyOverrides() {
    if (!siteRuntime.value) return;
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = '배송비 정책·사업자 정보·법적 약관을 스토어와 SyncShop 원장에 저장하고 있습니다...';
    try {
      const p = editableStorePolicy.value;
      siteRuntime.value = (await kkumzApi.chatRefineSite(siteRuntime.value.siteSlug || '', {
        instruction: '',
        layoutOverrides: {
          shippingPolicy: {
            baseShippingFee: Math.max(0, Number(p.baseShippingFee || 0)),
            freeShippingThreshold: Math.max(0, Number(p.freeShippingThreshold || 0)),
            remoteAreaFee: Math.max(0, Number(p.remoteAreaFee || 0)),
          },
          businessInfo: {
            companyName: p.companyName.trim(),
            ceoName: p.ceoName.trim(),
            businessRegNo: p.businessRegNo.trim(),
            ecommerceLicenseNo: p.ecommerceLicenseNo.trim(),
            address: p.address.trim(),
            csPhone: p.csPhone.trim(),
            csEmail: p.csEmail.trim(),
          },
          legalDocs: {
            terms: p.terms.trim(),
            privacy: p.privacy.trim(),
            refund: p.refund.trim(),
          },
        },
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      showToast('배송비 정책, 사업자 정보 및 이용약관이 SyncShop과 스토어프론트에 즉시 반영되었습니다.', 'success');
    } catch (err) {
      reportError(
        err,
        '스토어 정책 저장에 실패했습니다',
        '배송비·사업자·약관 정보를 저장하는 중 오류가 발생했습니다.',
        () => saveStorePolicyOverrides(),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  async function openShopAdminConsoleFromStudio() {
    const slug = String(siteRuntime.value?.siteSlug || activeSiteSlug.value || '').trim();
    if (!slug) {
      showToast('먼저 사이트 화면을 생성한 뒤 스토어 운영 콘솔을 열어주세요.', 'error');
      return;
    }
    try {
      const res = await kkumzApi.createShopAdminSso(slug);
      const redirectUrl = String(res?.redirectUrl || '').trim();
      if (!redirectUrl) {
        showToast('SyncShop 운영 콘솔 연결 주소를 받지 못했습니다.', 'error');
        return;
      }
      window.open(redirectUrl, '_blank', 'noopener,noreferrer');
    } catch (err) {
      reportError(err, '스토어 운영 콘솔(SSO) 연결에 실패했습니다', 'SyncShop 판매자 SSO 티켓 발급 중 오류가 발생했습니다.');
    }
  }

  function addEditableArticle() {
    editableArticles.value.push({
      id: Date.now(),
      title: '',
      author: siteRuntime.value?.siteName ? `${siteRuntime.value.siteName} 에디터` : '호스트',
      description: '',
      summary: '',
      bodyHtml: '',
      categoryName: '브랜드 저널',
      cover: '',
      clicks: 0,
      viewCount: 0,
    });
  }

  async function saveCatalogAndArticlesOverrides() {
    if (!siteRuntime.value) return;
    errorBanner.value = null;
    busy.value = true;
    busyMessage.value = '진열 상품 및 매거진 아티클 구성을 업데이트하고 있습니다...';
    try {
      const normalizedProducts = editableProducts.value.map((p) => {
        const cleanSkus = Array.isArray(p.skus)
          ? p.skus
              .filter((s: StudioEntity) => String(s?.option || '').trim().length > 0)
              .map((s: StudioEntity) => {
                const skuSellPrice = Math.max(0, Number(s.price || p.promotionPrice || p.price || 0));
                return {
                  option: String(s.option).trim(),
                  price: skuSellPrice,
                  promotionPrice: skuSellPrice,
                  stock: Math.max(0, Number(s.stock ?? 0)),
                };
              })
          : [];
        return {
          ...p,
          price: Number(p.price || p.promotionPrice || 0),
          promotionPrice: Number(p.promotionPrice || p.price || 0),
          detailDesc: p.detailDesc || p.subTitle || '',
          skus: cleanSkus,
          options: cleanSkus.map((s: { option: string }) => s.option),
        };
      });
      const normalizedArticles = editableArticles.value.map((a) => ({
        ...a,
        summary: a.description || a.summary || '',
        bodyHtml: a.bodyHtml || `<p>${a.description || a.summary || ''}</p>`,
      }));
      siteRuntime.value = (await kkumzApi.chatRefineSite(siteRuntime.value.siteSlug || '', {
        instruction: '',
        layoutOverrides: {
          customProducts: normalizedProducts,
          customArticles: normalizedArticles,
        },
      })) as StudioEntity;
      syncVisualFormFromRuntime(siteRuntime.value);
      showToast('진열 상품 및 매거진 아티클 구성이 즉시 업데이트되었습니다.', 'success');
    } catch (err) {
      reportError(
        err,
        '상품·매거진 업데이트에 실패했습니다',
        '변경한 상품 및 아티클 정보를 반영하는 중 오류가 발생했습니다.',
        () => saveCatalogAndArticlesOverrides(),
      );
    } finally {
      busy.value = false;
      busyMessage.value = '';
    }
  }

  return {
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
    ensureIdeaForUpload,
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
  };
}
