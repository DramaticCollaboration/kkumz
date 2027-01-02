<template>
  <ConfigProvider :theme="appTheme" :locale="getAntdLocale">
    <AppProvider>
      <RouterView />
    </AppProvider>
  </ConfigProvider>
</template>

<script lang="ts" setup>
  import { watch, ref, onMounted, onBeforeUnmount } from 'vue';
  import { theme } from 'ant-design-vue';
  import { ConfigProvider } from 'ant-design-vue';
  import { AppProvider } from '/@/components/Application';
  import { useTitle } from '/@/hooks/web/useTitle';
  import { useLocale } from '/@/locales/useLocale';
  import { useAppStore } from '/@/store/modules/app';
  import { useRootSetting } from '/@/hooks/setting/useRootSetting';
  import { ThemeEnum } from '/@/enums/appEnum';
  import { changeTheme } from '/@/logics/theme/index';

  const appStore = useAppStore();
  // 날짜 및 시간 국제화 문제 해결
  import dayjs from 'dayjs';
  import 'dayjs/locale/ko';
  import 'dayjs/locale/en';
  // support Multi-language
  const { getAntdLocale, getLocale } = useLocale();
  watch(() => getLocale.value, (loc) => { dayjs.locale(loc === 'en-US' ? 'en' : 'ko'); }, { immediate: true });

  useTitle();
  /**
   * 다크 모드의 기본 텍스트는 #ffffff(WCAG AAA), 데이 모드의 기본 텍스트는 #1E293B로 유지합니다.
   */
  const modeAction = (data) => {
    if (data.token) {
      const basePrimary = appStore.getProjectConfig?.themeColor || '#2563EB';
      if (getDarkMode.value === ThemeEnum.DARK) {
        Object.assign(data.token, {
          colorTextBase: '#ffffff',
          colorPrimary: '#60A5FA',
          colorInfo: '#60A5FA',
          colorLink: '#60A5FA',
          colorSuccess: '#34D399',
          colorWarning: '#FBBF24',
          colorError: '#F87171',
        });
      } else {
        Object.assign(data.token, {
          colorTextBase: '#1E293B',
          colorPrimary: basePrimary,
          colorInfo: basePrimary,
          colorLink: '#1D4ED8',
          colorSuccess: '#047857',
          colorWarning: '#B45309',
          colorError: '#B91C1C',
        });
      }
    }
  };
  const appTheme: any = ref({});
  const { getDarkMode } = useRootSetting();
  watch(
    () => getDarkMode.value,
    (newValue) => {
      delete appTheme.value.algorithm;
      if (newValue === ThemeEnum.DARK) {
        appTheme.value.algorithm = theme.darkAlgorithm;
      }
      if (import.meta.env.PROD && appStore.getProjectConfig?.themeColor) {
        changeTheme(appStore.getProjectConfig.themeColor);
      }
      modeAction(appTheme.value);
      appTheme.value = {
        ...appTheme.value,
      };
    },
    { immediate: true }
  );
  watch(
    () => appStore.getProjectConfig,
    (newValue) => {
      const primary = newValue?.themeColor || '#2563EB';
      const result = {
        ...appTheme.value,
        ...{
          token: {
            colorPrimary: primary,
            wireframe: true,
            fontSize: 14,
            colorTextBase: '#1E293B',
            colorSuccess: '#047857',
            colorInfo: primary,
            borderRadius: 4,
            sizeStep: 4,
            sizeUnit: 4,
            colorWarning: '#B45309',
            colorError: '#B91C1C',
            fontFamily: "'Inter', 'Pretendard', 'Noto Sans KR', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif",
          },
        },
      };
      appTheme.value = result;
      modeAction(result);
    },
    { immediate: true }
  );
  setTimeout(() => {
    appStore.getProjectConfig?.themeColor && changeTheme(appStore.getProjectConfig.themeColor);
  }, 300);

  let themeAttrObserver: MutationObserver | null = null;
  onMounted(() => {
    const htmlEl = document.documentElement;
    const syncThemeFromAttribute = () => {
      const attr = htmlEl.getAttribute('data-theme');
      if (attr !== ThemeEnum.DARK && attr !== ThemeEnum.LIGHT) return;
      const isDark = attr === ThemeEnum.DARK;
      if (htmlEl.classList.contains('dark') !== isDark) {
        htmlEl.classList.toggle('dark', isDark);
      }
      if (appStore.getDarkMode !== attr) {
        appStore.setDarkMode(attr);
      }
    };
    syncThemeFromAttribute();
    themeAttrObserver = new MutationObserver(syncThemeFromAttribute);
    themeAttrObserver.observe(htmlEl, { attributes: true, attributeFilter: ['data-theme'] });
  });

  onBeforeUnmount(() => {
    themeAttrObserver?.disconnect();
    themeAttrObserver = null;
  });

</script>
<style lang="less">
  img {
    display: inline-block;
  }
</style>
