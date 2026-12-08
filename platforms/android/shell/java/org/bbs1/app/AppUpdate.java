package org.bbs1.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

final class AppUpdate {
    static final String ENDPOINT = "https://bbs1.org/index.php?a=app_download_update";
    static final long MAX_BYTES = 200L * 1024 * 1024;
    private static final AtomicBoolean CHECKING = new AtomicBoolean();

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("app_update", Context.MODE_PRIVATE);
    }

    static long code(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    static PackageInfo installed(Context context) throws Exception {
        return context.getPackageManager().getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNATURES);
    }

    static String currentVersion(Context context) {
        try {
            PackageInfo info = installed(context);
            return info.versionName + " (" + code(info) + ")";
        } catch (Exception error) { return "未知"; }
    }

    static HttpURLConnection connect(String address) throws Exception {
        URL url = new URL(address);
        if (!"https".equalsIgnoreCase(url.getProtocol()) || !"bbs1.org".equalsIgnoreCase(url.getHost())
                || (url.getPort() != -1 && url.getPort() != 443) || url.getUserInfo() != null) {
            throw new IOException("更新地址必须使用 bbs1.org 的 HTTPS 链接");
        }
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Cache-Control", "no-cache");
        try {
            if (connection.getResponseCode() != 200) throw new IOException("服务器暂时无法提供更新（HTTP " + connection.getResponseCode() + "）");
            return connection;
        } catch (Exception error) {
            connection.disconnect();
            throw error;
        }
    }

    static JSONObject fetch() throws Exception {
        HttpURLConnection connection = connect(ENDPOINT);
        try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > 65536) throw new IOException("版本信息过大");
                output.write(buffer, 0, count);
            }
            JSONObject release = new JSONObject(output.toString("UTF-8"));
            if (!release.optBoolean("ok")) throw new IOException("版本接口返回异常");
            return release;
        } finally { connection.disconnect(); }
    }

    static void automatic(Activity activity) {
        SharedPreferences preferences = prefs(activity);
        long elapsed = System.currentTimeMillis() - preferences.getLong("last_check", 0);
        if (!preferences.getBoolean("automatic", true) || (elapsed >= 0 && elapsed < 6 * 60 * 60 * 1000L)
                || !CHECKING.compareAndSet(false, true)) return;
        // 失败后至少间隔 15 分钟，避免每次切回前台重复请求。
        preferences.edit().putLong("last_check", System.currentTimeMillis() - (6 * 60 - 15) * 60000L).apply();
        new Thread(() -> {
            try {
                JSONObject release = fetch();
                preferences.edit().putLong("last_check", System.currentTimeMillis()).apply();
                if (release.optBoolean("available") && release.optLong("version_code") > code(installed(activity))) {
                    activity.runOnUiThread(() -> {
                        if (!activity.isFinishing() && !activity.isDestroyed() && activity.hasWindowFocus()) {
                            activity.startActivity(new Intent(activity, AppUpdateActivity.class)
                                    .putExtra("release", release.toString()));
                        } else {
                            // 本次未能展示，下一次回前台重新检查。
                            preferences.edit().remove("last_check").apply();
                        }
                    });
                }
            } catch (Exception ignored) {
                // 自动检查失败保持安静，手动入口展示错误并可重试。
            } finally { CHECKING.set(false); }
        }, "app-update-check").start();
    }

    static void validateRelease(Context context, JSONObject release) throws Exception {
        if (!context.getPackageName().equals(release.optString("package_name"))
                || release.optLong("version_code") <= code(installed(context))
                || !release.optString("sha256").matches("[a-f0-9]{64}")
                || release.optLong("size") <= 0 || release.optLong("size") > MAX_BYTES) {
            throw new IOException("版本信息无效，请联系管理员核对 APK 的版本和校验值");
        }
        if (release.optInt("min_sdk", 23) > Build.VERSION.SDK_INT) throw new IOException("当前 Android 版本不支持此更新");
    }

    static File apk(Context context) { return new File(context.getCacheDir(), "app-update.apk"); }

    static void validateApk(Context context, File file, JSONObject release) throws Exception {
        validateRelease(context, release);
        if (file.length() != release.getLong("size")) throw new IOException("安装包大小不一致，请重新下载");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[32768];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder hex = new StringBuilder();
        for (byte value : digest.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", value & 255));
        if (!hex.toString().equals(release.getString("sha256"))) throw new IOException("安装包校验失败，请重新下载");
        PackageInfo archive = context.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(), PackageManager.GET_SIGNATURES);
        PackageInfo current = installed(context);
        if (archive == null || !context.getPackageName().equals(archive.packageName)
                || code(archive) != release.getLong("version_code")
                || archive.signatures == null || current.signatures == null
                || archive.signatures.length == 0 || archive.signatures.length != current.signatures.length) {
            throw new IOException("安装包包名、版本或签名不匹配");
        }
        for (Signature signature : current.signatures) {
            if (!Arrays.asList(archive.signatures).contains(signature)) throw new IOException("安装包签名不一致，无法覆盖更新");
        }
    }
}
