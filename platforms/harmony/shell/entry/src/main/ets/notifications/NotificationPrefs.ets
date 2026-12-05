import { common } from '@kit.AbilityKit';
import { preferences } from '@kit.ArkData';

export class NotificationPrefs {
  static readonly DEFAULT_MINUTES: number = 15;
  static readonly OPTIONS: number[] = [15, 30, 60, 120, 240, 480, 1440];

  private static readonly STORE_NAME: string = 'bbs1_notify';
  private static readonly KEY_INTERVAL: string = 'interval_minutes';
  private static readonly KEY_LAST_UID: string = 'last_uid';
  private static readonly KEY_LAST_ID: string = 'last_notification_id';
  private static readonly KEY_LAST_UNREAD: string = 'last_unread';
  private static readonly KEY_COOKIE: string = 'web_cookie';

  private static async store(context: common.Context): Promise<preferences.Preferences> {
    return await preferences.getPreferences(context, { name: NotificationPrefs.STORE_NAME });
  }

  static async getInterval(context: common.Context): Promise<number> {
    let store = await NotificationPrefs.store(context);
    let value = await store.get(NotificationPrefs.KEY_INTERVAL, NotificationPrefs.DEFAULT_MINUTES) as number;
    return NotificationPrefs.OPTIONS.includes(value) ? value : NotificationPrefs.DEFAULT_MINUTES;
  }

  static async setInterval(context: common.Context, minutes: number): Promise<void> {
    let value = NotificationPrefs.OPTIONS.includes(minutes) ? minutes : NotificationPrefs.DEFAULT_MINUTES;
    let store = await NotificationPrefs.store(context);
    await store.put(NotificationPrefs.KEY_INTERVAL, value);
    await store.flush();
  }

  static async getLastUID(context: common.Context): Promise<number> {
    let store = await NotificationPrefs.store(context);
    return await store.get(NotificationPrefs.KEY_LAST_UID, -1) as number;
  }

  static async getLastNotificationID(context: common.Context): Promise<number> {
    let store = await NotificationPrefs.store(context);
    return await store.get(NotificationPrefs.KEY_LAST_ID, 0) as number;
  }

  static async saveBaseline(
    context: common.Context,
    uid: number,
    latestID: number,
    unread: number
  ): Promise<void> {
    let store = await NotificationPrefs.store(context);
    await store.put(NotificationPrefs.KEY_LAST_UID, uid);
    await store.put(NotificationPrefs.KEY_LAST_ID, latestID);
    await store.put(NotificationPrefs.KEY_LAST_UNREAD, unread);
    await store.flush();
  }

  static async saveWithoutAdvancingNotification(
    context: common.Context,
    uid: number,
    unread: number
  ): Promise<void> {
    let store = await NotificationPrefs.store(context);
    await store.put(NotificationPrefs.KEY_LAST_UID, uid);
    await store.put(NotificationPrefs.KEY_LAST_UNREAD, unread);
    await store.flush();
  }

  static async resetBaseline(context: common.Context): Promise<void> {
    let store = await NotificationPrefs.store(context);
    await store.put(NotificationPrefs.KEY_LAST_UID, -1);
    await store.put(NotificationPrefs.KEY_LAST_ID, 0);
    await store.put(NotificationPrefs.KEY_LAST_UNREAD, 0);
    await store.flush();
  }

  static async getCookie(context: common.Context): Promise<string> {
    let store = await NotificationPrefs.store(context);
    return await store.get(NotificationPrefs.KEY_COOKIE, '') as string;
  }

  static async setCookie(context: common.Context, cookie: string): Promise<void> {
    let store = await NotificationPrefs.store(context);
    await store.put(NotificationPrefs.KEY_COOKIE, cookie);
    await store.flush();
  }

  static async clearCookie(context: common.Context): Promise<void> {
    let store = await NotificationPrefs.store(context);
    await store.put(NotificationPrefs.KEY_COOKIE, '');
    await store.flush();
  }

  static label(minutes: number): string {
    if (minutes === 60) {
      return '每小时';
    }
    if (minutes === 120) {
      return '每 2 小时';
    }
    if (minutes === 240) {
      return '每 4 小时';
    }
    if (minutes === 480) {
      return '每 8 小时';
    }
    if (minutes === 1440) {
      return '每天';
    }
    return `每 ${minutes} 分钟`;
  }
}
