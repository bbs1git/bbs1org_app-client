package org.bbs1.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * 原生下拉刷新容器：页面已经在顶部时向下拖动，顶部露出提示条，松手后回调刷新。
 * 不用 AndroidX，保持壳包体积和构建方式不变。
 */
public class PullRefreshLayout extends FrameLayout {
    public interface OnRefreshListener {
        void onRefresh();
    }

    private static final float MAX_PULL_DP = 96f;
    private static final float TRIGGER_DP = 56f;
    private static final float REST_DP = 52f;
    private static final long REFRESH_TIMEOUT_MS = 15000L;

    private final float density;
    private final int touchSlop;
    private final float maxPull;
    private final float triggerPull;
    private final float restPull;
    private final TextView hint;

    private View scrollTarget;
    private OnRefreshListener listener;
    private boolean refreshing;
    private boolean pulling;
    private boolean enabled = true;
    private float startY;
    private float anchorY;
    private float pull;
    private final Runnable refreshTimeout = this::finishRefresh;

    public PullRefreshLayout(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        maxPull = MAX_PULL_DP * density;
        triggerPull = TRIGGER_DP * density;
        restPull = REST_DP * density;
        setBackgroundColor(Color.WHITE);

        hint = new TextView(context);
        hint.setText("下拉刷新");
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setTextColor(0xFF4B5563);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(14), dp(6), dp(14), dp(6));
        hint.setElevation(24f * density);
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(999f * density);
        background.setStroke(Math.max(1, dp(1)), 0xFFE5E7EB);
        hint.setBackground(background);
        hint.setAlpha(0f);
        hint.setTranslationY(-dp(48));
        addView(hint, new LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL));
    }

    public void setScrollTarget(View target) {
        scrollTarget = target;
    }

    public void setOnRefreshListener(OnRefreshListener onRefreshListener) {
        listener = onRefreshListener;
    }

    public boolean isRefreshing() {
        return refreshing;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) reset();
        super.setEnabled(enabled);
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        // WebView 开始滚动时会请求父容器不要拦截，导致顶部下拉收不到 MOVE；
        // 这里不采纳，是否真的拦截仍由 onInterceptTouchEvent 的“已在顶部 + 向下拖”决定。
        super.requestDisallowInterceptTouchEvent(false);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (!enabled || refreshing) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startY = event.getY();
                anchorY = startY;
                pulling = false;
                pull = 0f;
                return false;
            case MotionEvent.ACTION_MOVE:
                if (event.getPointerCount() > 1) return false;
                if (pulling) return false;
                if (!canPull()) {
                    // 页面还没到顶，锚点跟着手指走；到顶后再向下拖才算下拉。
                    anchorY = event.getY();
                    return false;
                }
                if (event.getY() < anchorY) anchorY = event.getY();
                if (event.getY() - anchorY > touchSlop) {
                    pulling = true;
                    startY = anchorY + touchSlop;
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!enabled || refreshing) return super.onTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startY = event.getY();
                anchorY = startY;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (event.getPointerCount() > 1) {
                    if (pulling) {
                        pulling = false;
                        settleBack();
                    }
                    return true;
                }
                if (!pulling) {
                    if (!canPull()) {
                        anchorY = event.getY();
                        return true;
                    }
                    if (event.getY() < anchorY) anchorY = event.getY();
                    if (event.getY() - anchorY > touchSlop && canPull()) {
                        pulling = true;
                        startY = anchorY + touchSlop;
                    } else {
                        return true;
                    }
                }
                pull = Math.max(0f, Math.min(maxPull, (event.getY() - startY) * 0.55f));
                applyPull();
                return true;
            case MotionEvent.ACTION_UP:
                if (!pulling) {
                    pull = 0f;
                    return true;
                }
                pulling = false;
                if (pull >= triggerPull) startRefresh();
                else settleBack();
                return true;
            case MotionEvent.ACTION_CANCEL:
                pulling = false;
                settleBack();
                return true;
            default:
                return true;
        }
    }

    public void finishRefresh() {
        if (!refreshing) return;
        refreshing = false;
        removeCallbacks(refreshTimeout);
        pull = 0f;
        hint.setText("刷新完成");
        hint.animate().alpha(0f).translationY(-dp(48)).setDuration(200).start();
        if (scrollTarget != null) scrollTarget.animate().translationY(0f).setDuration(200).start();
    }

    private boolean canPull() {
        return scrollTarget != null && !scrollTarget.canScrollVertically(-1);
    }

    private void applyPull() {
        hint.bringToFront();
        if (scrollTarget != null) scrollTarget.setTranslationY(pull);
        hint.setAlpha(Math.min(1f, pull / Math.max(1f, triggerPull * 0.7f)));
        hint.setTranslationY(pull - hintHeight() - dp(8));
        hint.setText(pull >= triggerPull ? "松开刷新" : "下拉刷新");
    }

    private void startRefresh() {
        refreshing = true;
        pull = restPull;
        hint.bringToFront();
        removeCallbacks(refreshTimeout);
        postDelayed(refreshTimeout, REFRESH_TIMEOUT_MS);
        hint.setText("正在刷新…");
        hint.animate()
                .alpha(1f)
                .translationY(restPull - hintHeight() - dp(8))
                .setDuration(160)
                .start();
        if (scrollTarget != null) {
            scrollTarget.animate().translationY(restPull).setDuration(180).start();
        }
        if (listener != null) listener.onRefresh();
    }

    private void settleBack() {
        pull = 0f;
        if (scrollTarget != null) scrollTarget.animate().translationY(0f).setDuration(200).start();
        hint.animate().alpha(0f).translationY(-dp(48)).setDuration(160).start();
    }

    private void reset() {
        if (refreshing) return;
        pulling = false;
        pull = 0f;
        removeCallbacks(refreshTimeout);
        if (scrollTarget != null) scrollTarget.setTranslationY(0f);
        hint.setAlpha(0f);
        hint.setTranslationY(-dp(48));
    }

    private int hintHeight() {
        int height = hint.getHeight();
        return height > 0 ? height : dp(30);
    }

    private int dp(float value) {
        return Math.round(value * density);
    }
}
