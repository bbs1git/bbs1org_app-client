package org.bbs1.app;

import android.app.Application;
import android.webkit.CookieManager;

public class Bbs1Application extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        CookieManager.getInstance().setAcceptCookie(true);
        NotificationScheduler.schedule(this);
    }
}
