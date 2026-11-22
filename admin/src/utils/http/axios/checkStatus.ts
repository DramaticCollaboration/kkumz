import type { ErrorMessageMode } from '/#/axios';
import { useMessage } from '/@/hooks/web/useMessage';
import { useI18n } from '/@/hooks/web/useI18n';
import { useUserStoreWithOut } from '/@/store/modules/user';
import projectSetting from '/@/settings/projectSetting';
import { SessionTimeoutProcessingEnum } from '/@/enums/appEnum';

const { createMessage, createErrorModal } = useMessage();
const error = createMessage.error!;
const stp = projectSetting.sessionTimeoutProcessing;

let isHandlingUnauthorized = false;

export function resetUnauthorizedGuard(): void {
  isHandlingUnauthorized = false;
}

function isOnLoginPage(): boolean {
  if (typeof window === 'undefined') return false;
  return window.location.pathname === '/login' || window.location.hash.startsWith('#/login');
}

export function checkStatus(status: number, msg: string, errorMessageMode: ErrorMessageMode = 'message', isLoginApi = false): void {
  const { t } = useI18n();
  const userStore = useUserStoreWithOut();
  let errMessage = '';

  switch (status) {
    case 400:
      errMessage = `${msg}`;
      break;
    case 401:
    case 510:
      userStore.setToken(undefined);
      if (!isLoginApi && isOnLoginPage()) {
        return;
      }
      errMessage = msg || t('sys.api.errMsg401');
      if (!isLoginApi && !isHandlingUnauthorized) {
        isHandlingUnauthorized = true;
        const releaseGuard = () => {
          setTimeout(() => {
            isHandlingUnauthorized = false;
          }, 1500);
        };
        if (stp === SessionTimeoutProcessingEnum.PAGE_COVERAGE) {
          userStore.setSessionTimeout(true);
          releaseGuard();
        } else {
          Promise.resolve(userStore.logout(true)).catch(() => undefined).finally(releaseGuard);
        }
      }
      break;
    case 403:
      errMessage = msg || t('sys.api.errMsg403');
      break;
    case 404:
      errMessage = msg || t('sys.api.errMsg404');
      break;
    case 405:
      errMessage = t('sys.api.errMsg405');
      break;
    case 408:
      errMessage = t('sys.api.errMsg408');
      break;
    case 500:
      errMessage = msg || t('sys.api.errMsg500');
      break;
    case 501:
      errMessage = t('sys.api.errMsg501');
      break;
    case 502:
      errMessage = t('sys.api.errMsg502');
      break;
    case 503:
      errMessage = t('sys.api.errMsg503');
      break;
    case 504:
      errMessage = t('sys.api.errMsg504');
      break;
    case 505:
      errMessage = t('sys.api.errMsg505');
      break;
    default:
  }

  if (errMessage) {
    if (errorMessageMode === 'modal') {
      createErrorModal({ title: t('sys.api.errorTip'), content: errMessage });
    } else if (errorMessageMode === 'message') {
      error({ content: errMessage, key: `global_error_message_status_${status}` });
    }
  }
}
