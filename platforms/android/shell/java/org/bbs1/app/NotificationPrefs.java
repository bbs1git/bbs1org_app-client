package org.bbs1.app;

import android.content.Context;

final class NotificationPrefs {
    private static final String PREFS = "bbs1_notify_settings";
    private static final String KEY_INTERVAL_MINUTES = "interval_minutes";
    private static final String KEY_ONBOARDING_SHOWN = "onboarding_shown";
    static final int DEFAULT_MINUTES = 15;
    static final int[] INTERVAL_MINUTES = {15, 30, 60, 120, 240, 480, 1440};

    private NotificationPrefs() {
    }

    static int getIntervalMinutes(Context context) {
        int value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_INTERVAL_MINUTES, DEFAULT_MINUTES);
        for (int allowed : INTERVAL_MINUTES) {
            if (allowed == value) {
                return value;
            }
        }
        return DEFAULT_MINUTES;
    }

    static long getIntervalMs(Context context) {
        return getIntervalMinutes(context) * 60L * 1000L;
    }

    static void setIntervalMinutes(Context context, int minutes) {
        for (int allowed : INTERVAL_MINUTES) {
            if (allowed == minutes) {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putInt(KEY_INTERVAL_MINUTES, minutes)
                        .apply();
                return;
            }
        }
    }

    static boolean isOnboardingShown(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ONBOARDING_SHOWN, false);
    }

    static void markOnboardingShown(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ONBOARDING_SHOWN, true)
                .apply();
    }
}
