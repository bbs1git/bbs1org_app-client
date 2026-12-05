package org.bbs1.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.webkit.CookieManager;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

final class NotificationApi {
    static final String BASE_URL = "https://bbs1.org/";
    static final String API_URL = BASE_URL + "index.php?a=apk_notify_api";

    private static final String PREFS = "bbs1_notify_state";
    private static final String KEY_LAST_UID = "last_uid";
    private static final String KEY_LAST_NOTIFICATION_ID = "last_notification_id";
    private static final String KEY_LAST_UNREAD = "last_unread";
    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
    private static final int MAX_BODY_BYTES = 131072;

    private NotificationApi() {
    }

    static void checkAsync(Context context, boolean allowNotify) {
        if (!RUNNING.compareAndSet(false, true)) {
            return;
        }
        Context appContext = context.getApplicationContext();
        Thread thread = new Thread(() -> {
            try {
                checkSync(appContext, allowNotify);
            } finally {
                RUNNING.set(false);
            }
        }, "bbs1-notification-check");
        thread.setDaemon(true);
        thread.start();
    }

    static void checkSync(Context context, boolean allowNotify) {
        String cookie = null;
        try {
            cookie = CookieManager.getInstance().getCookie(BASE_URL);
        } catch (Exception ignored) {
        }
        if (cookie == null || cookie.trim().isEmpty()) {
            return;
        }

        HttpURLConnection connection = null;
        try {
            URL url = new URL(API_URL);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestMethod("GET");
            connection.setUseCaches(false);
            connection.setRequestProperty("Cookie", cookie);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("X-Requested-With", "XMLHttpRequest");
            connection.setRequestProperty("User-Agent", "bbs1-android/1.0");
            connection.setRequestProperty("Cache-Control", "no-cache");

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();
            String body = readLimited(stream);
            if (body == null || body.trim().isEmpty()) {
                return;
            }

            JSONObject json = new JSONObject(body);
            if (!json.optBoolean("ok", false)) {
                return;
            }
            if (!json.optBoolean("login", false)) {
                resetBaseline(context);
                return;
            }

            int uid = json.optInt("uid", 0);
            if (uid <= 0) {
                return;
            }
            int unread = Math.max(0, json.optInt("unread", 0));
            JSONObject latest = json.optJSONObject("latest");
            int latestId = latest != null ? latest.optInt("id", 0) : 0;
            int latestCreatedAt = latest != null ? latest.optInt("created_at", 0) : 0;

            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            int lastUid = prefs.getInt(KEY_LAST_UID, -1);
            int lastNotificationId = prefs.getInt(KEY_LAST_NOTIFICATION_ID, 0);

            boolean baselineChanged = lastUid != uid;
            boolean hasNewNotification = !baselineChanged
                    && latestId > 0
                    && latestId > lastNotificationId;

            boolean canNotify = NotificationHelper.canPost(context);
            if (hasNewNotification && allowNotify && canNotify) {
                String kindLabel = latest.optString("kind_label", "通知");
                String sender = latest.optString("sender", "");
                String content = latest.optString("content", "");
                String message = content;
                if (!sender.isEmpty() && !"系统".equals(sender)) {
                    message = sender + "：" + content;
                }
                if (message.isEmpty()) {
                    message = "你有 " + unread + " 条未读通知";
                }
                String title = "通知".equals(kindLabel) ? "bbs1.org" : kindLabel + " · bbs1.org";
                String targetUrl = resolveUrl(
                        latest.optString("url", ""),
                        json.optString("notification_url", ""),
                        uid
                );
                NotificationHelper.show(
                        context,
                        title,
                        message,
                        targetUrl,
                        latestCreatedAt * 1000L,
                        latestId
                );
            }

            if (hasNewNotification && allowNotify && !canNotify) {
                prefs.edit()
                        .putInt(KEY_LAST_UID, uid)
                        .putInt(KEY_LAST_UNREAD, unread)
                        .apply();
            } else {
                prefs.edit()
                        .putInt(KEY_LAST_UID, uid)
                        .putInt(KEY_LAST_NOTIFICATION_ID, latestId)
                        .putInt(KEY_LAST_UNREAD, unread)
                        .apply();
            }
        } catch (Exception ignored) {
            // 网络异常、登录页 HTML、站点维护页都静默跳过，等待下一次轮询。
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static void resetBaseline(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_LAST_UID, -1)
                .putInt(KEY_LAST_NOTIFICATION_ID, 0)
                .putInt(KEY_LAST_UNREAD, 0)
                .apply();
    }

    private static String resolveUrl(String primary, String fallback, int uid) {
        String url = normalizeUrl(primary);
        if (url == null) {
            url = normalizeUrl(fallback);
        }
        if (url == null) {
            url = BASE_URL + "index.php?a=user&id=" + uid + "&tab=notifications";
        }
        return url;
    }

    private static String normalizeUrl(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.startsWith("/")) {
            return BASE_URL.substring(0, BASE_URL.length() - 1) + value;
        }
        Uri uri = Uri.parse(value);
        if (!uri.isAbsolute()) {
            return BASE_URL + value;
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (host == null || !isTrustedHost(host)) {
            return null;
        }
        if ("http".equalsIgnoreCase(scheme)) {
            return uri.buildUpon().scheme("https").build().toString();
        }
        return "https".equalsIgnoreCase(scheme) ? uri.toString() : null;
    }

    static boolean isTrustedHost(String host) {
        if (host == null) {
            return false;
        }
        String lower = host.toLowerCase();
        return lower.equals("bbs1.org") || lower.endsWith(".bbs1.org");
    }

    private static String readLimited(InputStream stream) {
        if (stream == null) {
            return null;
        }
        try (InputStream input = stream; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_BODY_BYTES) {
                    return null;
                }
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            return null;
        }
    }
}
