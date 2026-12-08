package org.bbs1.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;

public class AppUpdateActivity extends Activity {
    private TextView status;
    private Button action;
    private ProgressBar progress;
    private JSONObject release;
    private volatile boolean stopped;
    private boolean busy;
    private boolean waitingPermission;
    private volatile HttpURLConnection connection;
    private static final int REQUEST_INSTALL_PERMISSION = 3001;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        body.setPadding(padding, padding, padding, padding);
        TextView title = new TextView(this);
        title.setText("应用更新");
        title.setTextSize(22);
        body.addView(title);
        TextView version = new TextView(this);
        version.setText("当前版本：" + AppUpdate.currentVersion(this));
        body.addView(version);
        Switch automatic = new Switch(this);
        automatic.setText("自动检查新版本");
        automatic.setChecked(AppUpdate.prefs(this).getBoolean("automatic", true));
        automatic.setOnCheckedChangeListener((button, checked) ->
                AppUpdate.prefs(this).edit().putBoolean("automatic", checked).remove("last_check").apply());
        body.addView(automatic);
        TextView hint = new TextView(this);
        hint.setText("打开应用时自动检查，每 6 小时最多一次。下载前由你确认，下载完成后交给系统确认安装，保留登录和应用数据。");
        body.addView(hint);
        status = new TextView(this);
        status.setTextSize(16);
        status.setPadding(0, padding, 0, padding);
        body.addView(status);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setVisibility(android.view.View.GONE);
        body.addView(progress);
        action = new Button(this);
        action.setText("检查新版本");
        action.setOnClickListener(view -> {
            if (release == null) check();
            else if (AppUpdate.apk(this).isFile()) install();
            else download();
        });
        body.addView(action);
        Button website = new Button(this);
        website.setText("浏览器手动下载");
        website.setOnClickListener(view -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://bbs1.org/index.php?a=app_download"))); }
            catch (Exception error) { status.setText("无法打开浏览器"); }
        });
        body.addView(website);
        Button back = new Button(this);
        back.setText("稍后再说 / 返回");
        back.setOnClickListener(view -> finish());
        body.addView(back);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        setContentView(scroll);
        String raw = state != null ? state.getString("release") : getIntent().getStringExtra("release");
        try {
            if (raw != null) showRelease(new JSONObject(raw));
            else check();
        } catch (Exception error) { fail(error); }
    }

    private void work(String message) {
        busy = true;
        action.setEnabled(false);
        status.setText(message);
    }

    private void check() {
        if (busy) return;
        release = null;
        work("正在检查新版本…");
        new Thread(() -> {
            try {
                JSONObject result = AppUpdate.fetch();
                runOnUiThread(() -> {
                    if (stopped) return;
                    busy = false;
                    action.setEnabled(true);
                    try { showRelease(result); } catch (Exception error) { fail(error); }
                });
            } catch (Exception error) { runOnUiThread(() -> fail(error)); }
        }, "app-update-manual").start();
    }

    private void showRelease(JSONObject result) throws Exception {
        if (!result.optBoolean("available")) {
            status.setText("暂未发布可用安装包，请稍后再试。");
            return;
        }
        if (result.optLong("version_code") <= AppUpdate.code(AppUpdate.installed(this))) {
            status.setText("当前已是最新版本。");
            return;
        }
        AppUpdate.validateRelease(this, result);
        release = result;
        status.setText("发现新版本 " + result.optString("version") + " (" + result.optLong("version_code") + ")\n"
                + String.format(java.util.Locale.ROOT, "大小：%.2f MB\n\n", result.optLong("size") / 1048576.0)
                + result.optString("notes", ""));
        action.setText(AppUpdate.apk(this).isFile() ? "校验并安装" : "下载更新");
    }

    private void download() {
        if (busy || release == null) return;
        work("正在下载更新…");
        progress.setProgress(0);
        progress.setVisibility(android.view.View.VISIBLE);
        new Thread(() -> {
            File partial = null;
            try {
                partial = File.createTempFile("app-update-", ".part", getCacheDir());
                AppUpdate.validateRelease(this, release);
                connection = AppUpdate.connect(release.getString("url"));
                long total = release.getLong("size");
                long received = 0;
                int lastPercent = -1;
                try (InputStream input = connection.getInputStream(); OutputStream output = new FileOutputStream(partial)) {
                    byte[] buffer = new byte[32768];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        if (stopped || Thread.currentThread().isInterrupted()) throw new IOException("下载已取消");
                        received += count;
                        if (received > total || received > AppUpdate.MAX_BYTES) throw new IOException("安装包超过预期大小");
                        output.write(buffer, 0, count);
                        int percent = (int)(received * 100 / total);
                        if (percent != lastPercent) {
                            lastPercent = percent;
                            runOnUiThread(() -> { if (!stopped) progress.setProgress(percent); });
                        }
                    }
                }
                if (stopped) throw new IOException("下载已取消");
                AppUpdate.validateApk(this, partial, release);
                File target = AppUpdate.apk(this);
                if (target.exists() && !target.delete()) throw new IOException("无法替换旧安装包");
                if (!partial.renameTo(target)) throw new IOException("无法保存安装包");
                runOnUiThread(() -> {
                    if (stopped) return;
                    busy = false;
                    action.setEnabled(true);
                    progress.setVisibility(android.view.View.GONE);
                    action.setText("安装更新");
                    install();
                });
            } catch (Exception error) { runOnUiThread(() -> fail(error)); }
            finally {
                if (connection != null) connection.disconnect();
                if (partial != null) partial.delete();
            }
        }, "app-update-download").start();
    }

    private void install() {
        if (busy || release == null) return;
        work("正在校验安装包…");
        new Thread(() -> {
            try {
                AppUpdate.validateApk(this, AppUpdate.apk(this), release);
                runOnUiThread(() -> {
                    if (stopped) return;
                    busy = false;
                    action.setEnabled(true);
                    action.setText("安装更新");
                    try {
                        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                            waitingPermission = true;
                            status.setText("请在系统设置中允许此应用安装未知应用，返回后继续安装。");
                            startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + getPackageName())), REQUEST_INSTALL_PERMISSION);
                            return;
                        }
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        Uri uri = Uri.parse("content://" + getPackageName() + ".updates/app-update.apk");
                        intent.setDataAndType(uri, "application/vnd.android.package-archive");
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        intent.setClipData(android.content.ClipData.newRawUri("APK", uri));
                        startActivity(intent);
                        status.setText("已打开系统安装器。若取消安装，可点击“安装更新”重试。");
                    } catch (Exception error) { fail(error); }
                });
            } catch (Exception error) {
                AppUpdate.apk(this).delete();
                runOnUiThread(() -> fail(error));
            }
        }, "app-update-verify").start();
    }

    private void fail(Exception error) {
        if (stopped) return;
        busy = false;
        action.setEnabled(true);
        progress.setVisibility(android.view.View.GONE);
        status.setText("更新未完成：" + (error.getMessage() == null ? "请检查网络后重试" : error.getMessage()));
        action.setText(release == null ? "重新检查" : AppUpdate.apk(this).isFile() ? "重试安装" : "重新下载");
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == REQUEST_INSTALL_PERMISSION && waitingPermission) {
            waitingPermission = false;
            if (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls()) install();
            else status.setText("尚未允许安装权限。点击“安装更新”可再次授权，或使用浏览器手动下载。");
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        if (release != null) state.putString("release", release.toString());
        super.onSaveInstanceState(state);
    }

    @Override protected void onDestroy() {
        stopped = true;
        if (connection != null) connection.disconnect();
        super.onDestroy();
    }
}
