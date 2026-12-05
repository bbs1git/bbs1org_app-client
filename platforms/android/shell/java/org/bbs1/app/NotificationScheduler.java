package org.bbs1.app;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;

final class NotificationScheduler {
    private static final int JOB_ID = 4201;

    private NotificationScheduler() {
    }

    static void schedule(Context context) {
        try {
            JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (scheduler == null) {
                return;
            }
            long intervalMs = NotificationPrefs.getIntervalMs(context);
            if (Build.VERSION.SDK_INT >= 24) {
                JobInfo pending = scheduler.getPendingJob(JOB_ID);
                if (pending != null) {
                    if (pending.getIntervalMillis() == intervalMs) {
                        return;
                    }
                    scheduler.cancel(JOB_ID);
                }
            }
            JobInfo job = new JobInfo.Builder(
                    JOB_ID,
                    new ComponentName(context, NotificationJobService.class)
            )
                    .setPeriodic(intervalMs)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build();
            scheduler.schedule(job);
        } catch (Exception ignored) {
            // 某些定制系统会禁用 JobScheduler；前台检查和通知点击仍可正常工作。
        }
    }

    static void reschedule(Context context) {
        try {
            JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (scheduler != null) {
                scheduler.cancel(JOB_ID);
            }
        } catch (Exception ignored) {
        }
        schedule(context);
    }
}
