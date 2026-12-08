package org.bbs1.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.JsPromptResult;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceError;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {
    static final String EXTRA_URL = "org.bbs1.app.extra.URL";
    private static final String HOME_URL = "https://bbs1.org/";
    private static final int REQUEST_FILE_CHOOSER = 1001;
    private static final int REQUEST_NOTIFICATION_PERMISSION = 1002;

    private WebView webView;
    private PullRefreshLayout refreshLayout;
    private ValueCallback<Uri[]> filePathCallback;
    private boolean pendingOnboarding;
    private boolean bypassCache;
    private boolean rootReported;
    private volatile boolean rootPage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        NotificationHelper.createChannel(this);
        NotificationScheduler.schedule(this);
        boolean permissionRequested = requestNotificationPermission();

        webView = new WebView(this);
        webView.setBackgroundColor(Color.WHITE);
        configureWebView();
        webView.addJavascriptInterface(new Bbs1Bridge(), "Bbs1Native");

        refreshLayout = new PullRefreshLayout(this);
        refreshLayout.setScrollTarget(webView);
        refreshLayout.setOnRefreshListener(this::forceReload);
        // 只在首页（且没有弹层）启用，避免在帖子页或弹层里误触发。
        refreshLayout.setEnabled(false);
        refreshLayout.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(refreshLayout);

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(safeUrl(getIntent().getStringExtra(EXTRA_URL)));
        }
        pendingOnboarding = permissionRequested;
        if (!permissionRequested) {
            scheduleOnboarding();
        }
        NotificationApi.checkAsync(this, true);
    }

    private boolean requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATION_PERMISSION
            );
            return true;
        }
        return false;
    }

    private void scheduleOnboarding() {
        if (NotificationPrefs.isOnboardingShown(this)) {
            return;
        }
        webView.postDelayed(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            NotificationPrefs.markOnboardingShown(this);
            new AlertDialog.Builder(this)
                    .setTitle("通知检查间隔")
                    .setMessage("后台最短每 15 分钟检查一次。你可以随时通过桌面图标快捷方式或通知上的“通知设置”调整。")
                    .setPositiveButton("去设置", (dialog, which) ->
                            startActivity(new Intent(this, NotificationSettingsActivity.class)))
                    .setNegativeButton("使用默认 15 分钟", null)
                    .show();
        }, 1000);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setUserAgentString(settings.getUserAgentString() + " bbs1Android/1.0");

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) {
            cookieManager.setAcceptThirdPartyCookies(webView, true);
        }

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (Build.VERSION.SDK_INT >= 24 && !request.isForMainFrame()) {
                    return false;
                }
                return handleUri(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUri(Uri.parse(url));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (bypassCache) {
                    view.getSettings().setCacheMode(WebSettings.LOAD_DEFAULT);
                    bypassCache = false;
                }
                if (refreshLayout != null) refreshLayout.finishRefresh();
                // app_experience 没上报路由时（插件停用等），按 URL 兜底判断是否首页。
                if (!rootReported && refreshLayout != null) {
                    refreshLayout.setEnabled(isHomeUrl(url));
                }
                if (isRedpacketOrigin(url)) {
                    view.evaluateJavascript("window.__bbs1RedpacketVersion=1;document.dispatchEvent(new Event('bbs1-redpacket-ready'));", null);
                }
                syncPageBackground(view);
                CookieManager.getInstance().flush();
                NotificationApi.checkAsync(MainActivity.this, true);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame() && refreshLayout != null) {
                    if (bypassCache) {
                        view.getSettings().setCacheMode(WebSettings.LOAD_DEFAULT);
                        bypassCache = false;
                    }
                    refreshLayout.finishRefresh();
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsPrompt(WebView view, String url, String message,
                                      String defaultValue, JsPromptResult result) {
                String prefix = "bbs1-redpacket-sign:";
                if (message != null && message.startsWith(prefix)) {
                    String payload = message.substring(prefix.length());
                    if (!isRedpacketOrigin(url) || !isRedpacketOrigin(view.getUrl())
                            || !payload.matches("client-redpacket:v1:[1-9][0-9]*:[0-9]{4}-[0-9]{2}-[0-9]{2}:[a-f0-9]{64}")) {
                        result.cancel();
                        return true;
                    }
                    try {
                        Mac mac = Mac.getInstance("HmacSHA256");
                        mac.init(new SecretKeySpec(RedpacketSecret.KEY.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
                        byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
                        StringBuilder signature = new StringBuilder();
                        for (byte b : digest) signature.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
                        result.confirm(signature.toString());
                    } catch (Exception error) {
                        result.cancel();
                    }
                    return true;
                }
                return super.onJsPrompt(view, url, message, defaultValue, result);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    Intent intent = params.createIntent();
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    startActivityForResult(
                            Intent.createChooser(intent, "选择文件"),
                            REQUEST_FILE_CHOOSER
                    );
                    return true;
                } catch (Exception error) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });

        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
            Uri uri = Uri.parse(url);
            if (NotificationApi.isTrustedHost(uri.getHost())
                    && ("app_download_file".equals(uri.getQueryParameter("a"))
                    || "/app_download_file".equals(uri.getPath()))) {
                startActivity(new Intent(this, AppUpdateActivity.class));
                return;
            }
            if ("blob".equalsIgnoreCase(uri.getScheme())) {
                Toast.makeText(this, "该下载需要浏览器打开", Toast.LENGTH_SHORT).show();
                return;
            }
            openExternal(uri);
        });
    }

    private boolean handleUri(Uri uri) {
        if (uri == null) {
            return false;
        }
        String scheme = uri.getScheme();
        if (scheme == null) {
            return false;
        }
        if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
            String host = uri.getHost();
            if (NotificationApi.isTrustedHost(host)) {
                if ("http".equalsIgnoreCase(scheme)) {
                    webView.loadUrl(uri.buildUpon().scheme("https").build().toString());
                    return true;
                }
                return false;
            }
            openExternal(uri);
            return true;
        }
        if ("bbs1".equalsIgnoreCase(scheme) && "updates".equalsIgnoreCase(uri.getHost())) {
            startActivity(new Intent(this, AppUpdateActivity.class));
            return true;
        }
        if ("intent".equalsIgnoreCase(scheme)) {
            try {
                Intent intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                startActivity(intent);
            } catch (Exception ignored) {
                Toast.makeText(this, "无法打开该链接", Toast.LENGTH_SHORT).show();
            }
            return true;
        }
        if ("mailto".equalsIgnoreCase(scheme)
                || "tel".equalsIgnoreCase(scheme)
                || "market".equalsIgnoreCase(scheme)
                || "weixin".equalsIgnoreCase(scheme)
                || "alipays".equalsIgnoreCase(scheme)) {
            openExternal(uri);
            return true;
        }
        return true;
    }

    private void forceReload() {
        if (webView == null) {
            if (refreshLayout != null) refreshLayout.finishRefresh();
            return;
        }
        String url = webView.getUrl();
        if (url == null || url.isEmpty()) {
            if (refreshLayout != null) refreshLayout.finishRefresh();
            return;
        }
        bypassCache = true;
        webView.getSettings().setCacheMode(WebSettings.LOAD_NO_CACHE);
        // 带上 no-cache 请求头，确保首页 HTML 走网络重新取，而不是命中 WebView 缓存。
        Map<String, String> headers = new HashMap<>();
        headers.put("Cache-Control", "no-cache, no-store");
        headers.put("Pragma", "no-cache");
        webView.loadUrl(url, headers);
    }

    private boolean isHomeUrl(String url) {
        if (url == null) return false;
        Uri uri = Uri.parse(url);
        if (!NotificationApi.isTrustedHost(uri.getHost())) return false;
        String path = uri.getPath() == null ? "/" : uri.getPath();
        if (!path.isEmpty() && !"/".equals(path) && !"/index.php".equals(path)) return false;
        String action = uri.getQueryParameter("a");
        return action == null || action.isEmpty() || "home".equals(action);
    }

    /**
     * 下拉时露出的背景要和页面一致，深色主题下不能闪白。
     */
    private void syncPageBackground(WebView view) {
        view.evaluateJavascript(
                "(function(){try{var c=getComputedStyle(document.body).backgroundColor;return c||''}catch(e){return ''}})()",
                value -> {
                    int color = parseCssColor(value);
                    if (color != 0 && refreshLayout != null) refreshLayout.setBackgroundColor(color);
                });
    }

    private int parseCssColor(String value) {
        if (value == null) return 0;
        String text = value.trim();
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            text = text.substring(1, text.length() - 1);
        }
        try {
            if (text.startsWith("#")) return Color.parseColor(text);
            if (text.startsWith("rgb")) {
                int open = text.indexOf('(');
                int close = text.indexOf(')');
                if (open < 0 || close <= open) return 0;
                String[] parts = text.substring(open + 1, close).split(",");
                if (parts.length < 3) return 0;
                int r = (int) Float.parseFloat(parts[0].trim());
                int g = (int) Float.parseFloat(parts[1].trim());
                int b = (int) Float.parseFloat(parts[2].trim());
                float a = 1f;
                if (parts.length > 3) a = Float.parseFloat(parts[3].trim());
                if (a <= 0f) return 0;
                return Color.rgb(r, g, b);
            }
        } catch (Exception ignored) {
            return 0;
        }
        return 0;
    }

    private void openExternal(Uri uri) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Exception ignored) {
            Toast.makeText(this, "无法打开该链接", Toast.LENGTH_SHORT).show();
        }
    }

    private String safeUrl(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return HOME_URL;
        }
        Uri uri = Uri.parse(raw.trim());
        String scheme = uri.getScheme();
        if (("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                && NotificationApi.isTrustedHost(uri.getHost())) {
            if ("http".equalsIgnoreCase(scheme)) {
                return uri.buildUpon().scheme("https").build().toString();
            }
            return uri.toString();
        }
        return HOME_URL;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String url = intent.getStringExtra(EXTRA_URL);
        if (url != null && webView != null) {
            webView.loadUrl(safeUrl(url));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        NotificationScheduler.schedule(this);
        NotificationApi.checkAsync(this, true);
        webView.postDelayed(() -> {
            if (!isFinishing() && !isDestroyed()) AppUpdate.automatic(this);
        }, 4000);
    }

    @Override
    protected void onPause() {
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null) {
            webView.saveState(outState);
        }
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (rootPage) {
            super.onBackPressed();
            return;
        }
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        super.onBackPressed();
    }

    private static boolean isRedpacketOrigin(String url) {
        if (url == null) return false;
        Uri uri = Uri.parse(url);
        return "https".equalsIgnoreCase(uri.getScheme())
                && "bbs1.org".equalsIgnoreCase(uri.getHost())
                && (uri.getPort() == -1 || uri.getPort() == 443)
                && uri.getUserInfo() == null;
    }

    private final class Bbs1Bridge {
        @JavascriptInterface
        public void setRoot(boolean root) {
            rootPage = root;
            rootReported = true;
            runOnUiThread(() -> {
                if (refreshLayout != null) refreshLayout.setEnabled(root);
            });
        }

        @JavascriptInterface
        public void exitApp() {
            runOnUiThread(() -> finish());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_FILE_CHOOSER) {
            if (filePathCallback == null) {
                super.onActivityResult(requestCode, resultCode, data);
                return;
            }
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                ClipData clipData = data.getClipData();
                if (clipData != null) {
                    results = new Uri[clipData.getItemCount()];
                    for (int i = 0; i < clipData.getItemCount(); i++) {
                        results[i] = clipData.getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATION_PERMISSION && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            NotificationApi.checkAsync(this, true);
        }
        if (requestCode == REQUEST_NOTIFICATION_PERMISSION && pendingOnboarding) {
            pendingOnboarding = false;
            scheduleOnboarding();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
