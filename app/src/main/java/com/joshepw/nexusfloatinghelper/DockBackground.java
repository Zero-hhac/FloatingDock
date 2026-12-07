package com.joshepw.nexusfloatinghelper;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Dock 背景（圆角、颜色、边框）。
 * 只维护一个 GradientDrawable，拖动时显示橙色边框，隐藏时显示半透明白色边框。
 * 旧版本每帧都 new 一个 GradientDrawable 并用 LayerDrawable 叠边框，逻辑复杂且容易丢状态。
 */
final class DockBackground {
    private static final int DRAG_BORDER_DP = 3;
    private static final int DRAG_BORDER_COLOR = 0xFFFF9800;
    private static final int HIDDEN_BORDER_DP = 5;
    private static final int HIDDEN_BORDER_ALPHA = 150;
    private static final long ANIM_MS = 300;

    private final Context context;
    private final View target;
    private final GradientDrawable drawable = new GradientDrawable();
    private boolean dragging;
    private boolean hidden;
    private int hiddenAlpha;
    private ValueAnimator radiusAnimator;
    private ValueAnimator borderAnimator;

    DockBackground(Context context, View target) {
        this.context = context;
        this.target = target;
        drawable.setShape(GradientDrawable.RECTANGLE);
        target.setBackground(drawable);
        applyConfig(false);
    }

    private int dp(int v) {
        return Math.round(v * context.getResources().getDisplayMetrics().density);
    }

    /** 从配置读取圆角与颜色；animate 为 true 时圆角平滑过渡。 */
    void applyConfig(boolean animate) {
        drawable.setColor(FloatingButtonConfig.getBackgroundArgb(context));
        float targetRadius = dp(FloatingButtonConfig.getBorderRadius(context));
        if (radiusAnimator != null) {
            radiusAnimator.cancel();
        }
        if (!animate) {
            drawable.setCornerRadius(targetRadius);
            return;
        }
        radiusAnimator = ValueAnimator.ofFloat(drawable.getCornerRadius(), targetRadius);
        radiusAnimator.setDuration(200);
        radiusAnimator.addUpdateListener(a -> {
            drawable.setCornerRadius((Float) a.getAnimatedValue());
            target.invalidate();
        });
        radiusAnimator.start();
    }

    void setDragging(boolean dragging) {
        this.dragging = dragging;
        refreshStroke();
    }

    void setHidden(boolean hidden) {
        this.hidden = hidden;
        if (borderAnimator != null) {
            borderAnimator.cancel();
        }
        borderAnimator = ValueAnimator.ofInt(hiddenAlpha, hidden ? HIDDEN_BORDER_ALPHA : 0);
        borderAnimator.setDuration(ANIM_MS);
        borderAnimator.setInterpolator(new DecelerateInterpolator());
        borderAnimator.addUpdateListener(a -> {
            hiddenAlpha = (Integer) a.getAnimatedValue();
            refreshStroke();
        });
        borderAnimator.start();
    }

    private void refreshStroke() {
        if (dragging) {
            drawable.setStroke(dp(DRAG_BORDER_DP), DRAG_BORDER_COLOR);
        } else if (hidden || hiddenAlpha > 0) {
            drawable.setStroke(dp(HIDDEN_BORDER_DP), (hiddenAlpha << 24) | 0x00FFFFFF);
        } else {
            drawable.setStroke(0, 0);
        }
        target.invalidate();
    }

    void cancelAnimations() {
        if (radiusAnimator != null) radiusAnimator.cancel();
        if (borderAnimator != null) borderAnimator.cancel();
    }
}
