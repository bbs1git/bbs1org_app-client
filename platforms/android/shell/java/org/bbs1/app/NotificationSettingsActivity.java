package org.bbs1.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class NotificationSettingsActivity extends Activity {
    private static final int REQUEST_NOTIFICATION_PERMISSION = 2001;
    private TextView permissionStatus;
    private Button permissionButton;
    private RadioGroup intervalGroup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildContent());
        updatePermissionStatus();
    }

    private View buildContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(246, 247, 247));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(getColor(R.color.brand));
        header.setPadding(dp(16), dp(12), dp(16), dp(12));

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextColor(Color.WHITE);
        back.setTextSize(28);
        back.setGravity(Gravity.CENTER);
        back.setPadding(dp(4), 0, dp(16), dp(2));
        back.setOnClickListener(view -> finish());
        header.addView(back);

        TextView title = new TextView(this);
        title.setText("通知设置");
        title.setTextColor(Color.WHITE);
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(22), dp(20), dp(28));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
        ));

        TextView heading = new TextView(this);
        heading.setText("后台检查间隔");
        heading.setTextColor(Color.rgb(25, 32, 28));
        heading.setTextSize(18);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        body.addView(heading);

        TextView hint = new TextView(this);
        hint.setText("Android 后台任务最短 15 分钟检查一次，系统省电策略可能继续延后。间隔越短越及时，也会稍微增加耗电。");
        hint.setTextColor(Color.rgb(95, 105, 100));
        hint.setTextSize(14);
        hint.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        hintLp.topMargin = dp(8);
        body.addView(hint, hintLp);

        intervalGroup = new RadioGroup(this);
        intervalGroup.setOrientation(RadioGroup.VERTICAL);
        String[] labels = {"每 15 分钟", "每 30 分钟", "每小时", "每 2 小时", "每 4 小时", "每 8 小时", "每天"};
        int current = NotificationPrefs.getIntervalMinutes(this);
        for (int i = 0; i < NotificationPrefs.INTERVAL_MINUTES.length; i++) {
            RadioButton option = new RadioButton(this);
            int minutes = NotificationPrefs.INTERVAL_MINUTES[i];
            option.setId(minutes);
            option.setText(labels[i]);
            option.setTextSize(16);
            option.setTextColor(Color.rgb(30, 38, 34));
            option.setPadding(dp(4), dp(10), dp(4), dp(10));
            option.setChecked(minutes == current);
            intervalGroup.addView(option);
        }
        LinearLayout.LayoutParams groupLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        groupLp.topMargin = dp(10);
        body.addView(intervalGroup, groupLp);

        Button save = new Button(this);
        save.setText("保存并立即检查");
        save.setAllCaps(false);
        save.setTextSize(16);
        save.setTextColor(Color.WHITE);
        save.setBackgroundColor(getColor(R.color.brand));
        save.setPadding(dp(12), dp(12), dp(12), dp(12));
        save.setOnClickListener(view -> saveAndCheck());
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        saveLp.topMargin = dp(20);
        body.addView(save, saveLp);

        TextView permissionHeading = new TextView(this);
        permissionHeading.setText("通知权限");
        permissionHeading.setTextColor(Color.rgb(25, 32, 28));
        permissionHeading.setTextSize(18);
        permissionHeading.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams permissionHeadingLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        permissionHeadingLp.topMargin = dp(28);
        body.addView(permissionHeading, permissionHeadingLp);

        permissionStatus = new TextView(this);
        permissionStatus.setTextColor(Color.rgb(95, 105, 100));
        permissionStatus.setTextSize(14);
        permissionStatus.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        statusLp.topMargin = dp(8);
        body.addView(permissionStatus, statusLp);

        permissionButton = new Button(this);
        permissionButton.setAllCaps(false);
        permissionButton.setTextSize(15);
        permissionButton.setOnClickListener(view -> openNotificationPermission());
        LinearLayout.LayoutParams permissionButtonLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        permissionButtonLp.topMargin = dp(10);
        body.addView(permissionButton, permissionButtonLp);

        Button test = new Button(this);
        test.setText("发送测试通知");
        test.setAllCaps(false);
        test.setTextSize(15);
        test.setOnClickListener(view -> {
            if (!NotificationHelper.canPost(this)) {
                Toast.makeText(this, "请先允许通知权限", Toast.LENGTH_SHORT).show();
                return;
            }
            NotificationHelper.showTest(this);
            Toast.makeText(this, "已发送测试通知", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams testLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        testLp.topMargin = dp(8);
        body.addView(test, testLp);

        Button update = new Button(this);
        update.setText("检查应用更新 · " + AppUpdate.currentVersion(this));
        update.setAllCaps(false);
        update.setOnClickListener(view -> startActivity(new Intent(this, AppUpdateActivity.class)));
        body.addView(update, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        return root;
    }

    private void saveAndCheck() {
        int checkedId = intervalGroup.getCheckedRadioButtonId();
        if (checkedId <= 0) {
            Toast.makeText(this, "请选择检查间隔", Toast.LENGTH_SHORT).show();
            return;
        }
        NotificationPrefs.setIntervalMinutes(this, checkedId);
        NotificationScheduler.reschedule(this);
        NotificationApi.checkAsync(this, true);
        Toast.makeText(this, "已保存，后台检查间隔为 " + formatMinutes(checkedId), Toast.LENGTH_SHORT).show();
        finish();
    }

    private String formatMinutes(int minutes) {
        if (minutes < 60) {
            return minutes + " 分钟";
        }
        if (minutes % 60 == 0) {
            return (minutes / 60) + " 小时";
        }
        return minutes + " 分钟";
    }

    private void updatePermissionStatus() {
        if (permissionStatus == null || permissionButton == null) {
            return;
        }
        boolean runtimeGranted = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        boolean enabled = runtimeGranted && NotificationHelper.areNotificationsEnabled(this);
        if (enabled) {
            permissionStatus.setText("通知权限已开启。收到新回复、提及或私信时会发系统通知。");
            permissionButton.setVisibility(View.GONE);
        } else {
            permissionStatus.setText(runtimeGranted
                    ? "系统里关闭了本应用的通知，请在系统设置中重新开启。"
                    : "还没有允许通知权限，客户端无法弹出提醒。");
            permissionButton.setVisibility(View.VISIBLE);
            permissionButton.setText(runtimeGranted ? "打开系统通知设置" : "允许通知");
        }
    }

    private void openNotificationPermission() {
        boolean runtimeGranted = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        if (!runtimeGranted) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATION_PERMISSION
            );
            return;
        }
        Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        try {
            startActivity(intent);
        } catch (Exception ignored) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignoredAgain) {
                Toast.makeText(this, "无法打开系统设置", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATION_PERMISSION) {
            updatePermissionStatus();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermissionStatus();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
