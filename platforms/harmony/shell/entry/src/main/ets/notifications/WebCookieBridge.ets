import { common } from '@kit.AbilityKit';
import { webview } from '@kit.ArkWeb';
import { AUTH_COOKIE_NAME, BASE_URL } from './NotificationTypes';
import { NotificationPrefs } from './NotificationPrefs';

export class WebCookieBridge {
  static async capture(context: common.Context, clearIfMissing: boolean = false): Promise<void> {
    try {
      let cookie = await webview.WebCookieManager.fetchCookie(BASE_URL);
      if (cookie.includes(AUTH_COOKIE_NAME)) {
        await NotificationPrefs.setCookie(context, cookie);
      } else if (clearIfMissing) {
        await NotificationPrefs.clearCookie(context);
      }
    } catch (error) {
      console.warn(`bbs1 capture cookie: ${JSON.stringify(error)}`);
    }
  }
}
