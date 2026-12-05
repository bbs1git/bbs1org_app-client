export const BASE_URL: string = 'https://bbs1.org/';
export const BASE_ORIGIN: string = 'https://bbs1.org';
export const API_URL: string = 'https://bbs1.org/index.php?a=apk_notify_api';
export const AUTH_COOKIE_NAME: string = 'bbs_auth';

export interface LatestNotification {
  id: number;
  kind?: string;
  kind_label?: string;
  content?: string;
  sender?: string;
  topic_id?: number;
  reply_id?: number;
  created_at?: number;
  url?: string;
}

export interface NotificationPayload {
  ok: boolean;
  login?: boolean;
  uid?: number;
  username?: string;
  unread?: number;
  latest?: LatestNotification | null;
  notification_url?: string;
  server_time?: number;
}
