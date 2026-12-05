import { common } from '@kit.AbilityKit';
import { http } from '@kit.NetworkKit';
import {
  API_URL,
  BASE_ORIGIN,
  BASE_URL,
  LatestNotification,
  NotificationPayload
} from './NotificationTypes';
import { NotificationPrefs } from './NotificationPrefs';
import { NotificationPublisher } from './NotificationPublisher';

export class NotificationApi {
  static async check(context: common.Context, allowNotify: boolean): Promise<boolean> {
    let cookie = await NotificationPrefs.getCookie(context);
    if (cookie.length === 0) {
      await NotificationPrefs.resetBaseline(context);
      return true;
    }

    let client = http.createHttp();
    try {
      let response = await client.request(API_URL, {
        method: http.RequestMethod.GET,
        header: {
          'Cookie': cookie,
          'Accept': 'application/json',
          'Cache-Control': 'no-cache',
          'User-Agent': 'bbs1-HarmonyOS/1.0'
        },
        expectDataType: http.HttpDataType.STRING,
        connectTimeout: 10000,
        readTimeout: 15000
      });
      if (response.responseCode < 200 || response.responseCode >= 300) {
        return false;
      }
      if (typeof response.result !== 'string') {
        return false;
      }
      let payload = JSON.parse(response.result) as NotificationPayload;
      if (!payload.ok) {
        return false;
      }
      if (payload.login !== true || payload.uid === undefined || payload.uid <= 0) {
        await NotificationPrefs.resetBaseline(context);
        return true;
      }

      let uid = payload.uid;
      let latest = payload.latest;
      let latestID = latest?.id ?? 0;
      let unread = Math.max(0, payload.unread ?? 0);
      let lastUID = await NotificationPrefs.getLastUID(context);
      let lastID = await NotificationPrefs.getLastNotificationID(context);
      let baselineChanged = lastUID !== uid;
      let hasNewNotification = !baselineChanged && latestID > 0 && latestID > lastID;

      if (hasNewNotification && allowNotify) {
        let enabled = await NotificationPublisher.isEnabled();
        if (enabled && latest !== null && latest !== undefined) {
          let target = NotificationApi.resolveTarget(
            latest.url,
            payload.notification_url,
            uid
          );
          try {
            await NotificationPublisher.publish(latest, unread, target);
            await NotificationPrefs.saveBaseline(context, uid, latestID, unread);
          } catch (error) {
            console.warn(`bbs1 publish notification: ${JSON.stringify(error)}`);
            return false;
          }
          return true;
        }
        await NotificationPrefs.saveWithoutAdvancingNotification(context, uid, unread);
        return true;
      }

      await NotificationPrefs.saveBaseline(context, uid, latestID, unread);
      return true;
    } catch (error) {
      console.warn(`bbs1 notify api: ${JSON.stringify(error)}`);
      return false;
    } finally {
      client.destroy();
    }
  }

  private static resolveTarget(
    primary: string | undefined,
    fallback: string | undefined,
    uid: number
  ): string {
    let first = NotificationApi.normalizeTarget(primary);
    if (first.length > 0) {
      return first;
    }
    let second = NotificationApi.normalizeTarget(fallback);
    if (second.length > 0) {
      return second;
    }
    return `${BASE_ORIGIN}/index.php?a=user&id=${uid}&tab=notifications`;
  }

  private static normalizeTarget(raw: string | undefined): string {
    if (raw === undefined) {
      return '';
    }
    let value = raw.trim();
    if (value.length === 0) {
      return '';
    }
    if (value.startsWith('/')) {
      return BASE_ORIGIN + value;
    }
    if (value.startsWith('https://bbs1.org/') || value === BASE_ORIGIN) {
      return value;
    }
    if (value.startsWith('http://bbs1.org/')) {
      return 'https://' + value.substring('http://'.length);
    }
    if (value.startsWith('https://')) {
      return '';
    }
    return BASE_URL + value;
  }
}
