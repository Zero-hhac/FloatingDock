package com.joshepw.nexusfloatinghelper;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.List;

/**
 * 悬浮 Dock 窗口控制器：负责窗口的创建/移除、图标、位置、拖动、自动隐藏与显示动画。
 * 从原来 2000 多行的 BackgroundService 中拆分出来，Service 只保留生命周期相关代码。
 *
 * 所有方法都必须在主线程调用。
 */
final class DockWindowController implements DockTouchListener.Callback {
    private static final String TAG = "DockWindow";
    private static final long MOVE_ANIM_MS = 200;
    private static final long HIDE_ANIM_MS = 300;
    private static final long ICON_FADE_MS = 200;

    private final Context context;
    private final WindowManager windowManager;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout root;
    private LinearLayout iconContainer;
    private DockBackground background;
    private WindowManager.LayoutParams params;
    private boolean attached;

    private boolean hidden;
    private boolean dragging;
    /** 隐藏前的位置，用于恢复 */
    private int shownX;
    private int shownY;
    private ValueAnimator moveAnimator;
    private final Runnable autoHide = this::hide;

    DockWindowController(Context context) {
        this.context = context;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
    }

    // ------------------------------------------------------------------
    // 窗口生命周期
    // ------------------------------------------------------------------

    void show() {
        if (attached) {
            remove();
        }
        FloatingButtonConfig.migrateOldPositionMargin(context);

        root = new FrameLayout(context);
        iconContainer = new LinearLayout(context);
        iconContainer.setOrientation(LinearLayout.HORIZONTAL);
        // 保持与旧版一致的 16px 内边距
        iconContainer.setPadding(16, 16, 16, 16);
        root.addView(iconContainer);
        background = new DockBackground(context, iconContainer);

        root.setOnTouchListener(new DockTouchListener(root, this, null,
            DockTouchListener.CONTAINER_LONG_PRESS_MS, true));

        params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : legacyPhoneType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;

        rebuildIcons();
        int[] pos = computeTargetPosition(true);
        params.x = pos[0];
        params.y = pos[1];

        try {
            windowManager.addView(root, params);
            attached = true;
            Log.d(TAG, "Dock 窗口已显示");
        } catch (Exception e) {
            // 例如悬浮窗权限在运行中被收回
            Log.e(TAG, "添加悬浮窗失败", e);
            attached = false;
            return;
        }
        scheduleAutoHide();
    }

    @SuppressWarnings("deprecation")
    private static int legacyPhoneType() {
        return WindowManager.LayoutParams.TYPE_PHONE;
    }

    void remove() {
        handler.removeCallbacksAndMessages(null);
        cancelMoveAnimation();
        if (background != null) {
            background.cancelAnimations();
        }
        if (attached && root != null) {
            try {
                windowManager.removeView(root);
            } catch (Exception e) {
                Log.e(TAG, "移除悬浮窗失败", e);
            }
        }
        attached = false;
        hidden = false;
        dragging = false;
        root = null;
        iconContainer = null;
        background = null;
        params = null;
    }

    boolean isAttached() {
        return attached;
    }

    private void updateLayout() {
        if (!attached || root == null || params == null) {
            return;
        }
        try {
            windowManager.updateViewLayout(root, params);
        } catch (Exception e) {
            Log.e(TAG, "更新窗口位置失败", e);
        }
    }

    // ------------------------------------------------------------------
    // 配置变化（由 Service 收到广播后调用）
    // ------------------------------------------------------------------

    /** 全部配置可能都变了：背景、图标、位置、行为、是否可拖动。 */
    void onFullConfigChanged() {
        if (!attached) return;
        showImmediately();
        background.applyConfig(true);
        rebuildIcons();
        moveTo(computeTargetPosition(true), true);
        scheduleAutoHide();
    }

    /** 图标尺寸 / 颜色 / 间距变化 */
    void onIconStyleChanged() {
        if (!attached) return;
        showImmediately();
        rebuildIcons();
        moveTo(computeTargetPosition(true), true);
        scheduleAutoHide();
    }

    /** Dock 里的应用列表变化 */
    void onIconsChanged() {
        onIconStyleChanged();
    }

    void onPositionChanged() {
        if (!attached) return;
        showImmediately();
        moveTo(computeTargetPosition(true), true);
        scheduleAutoHide();
    }

    void onBackgroundChanged() {
        if (!attached) return;
        showImmediately();
        background.applyConfig(true);
        scheduleAutoHide();
    }

    /** 屏幕旋转 / 分辨率变化：重新计算位置，避免 Dock 跑到屏幕外。 */
    void onScreenChanged() {
        if (!attached) return;
        showImmediately();
        // 等新尺寸生效后再计算
        handler.post(() -> {
            if (attached) {
                moveTo(computeTargetPosition(true), false);
                scheduleAutoHide();
            }
        });
    }

    // ------------------------------------------------------------------
    // 图标与位置
    // ------------------------------------------------------------------

    private void rebuildIcons() {
        if (iconContainer == null) return;
        iconContainer.removeAllViews();
        List<DockApp> apps = DockAppManager.getDockApps(context);
        for (int i = 0; i < apps.size(); i++) {
            DockApp app = apps.get(i);
            ImageView icon = DockIconFactory.create(context, app, i);
            icon.setOnTouchListener(new DockTouchListener(icon, this, app,
                DockTouchListener.ICON_LONG_PRESS_MS, false));
            iconContainer.addView(icon);
        }
        // 没有任何图标时整个 Dock 不显示
        root.setVisibility(apps.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private int[] measureDock() {
        if (root == null) return new int[]{0, 0};
        int spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        root.measure(spec, spec);
        int w = root.getMeasuredWidth();
        int h = root.getMeasuredHeight();
        if (w == 0 || h == 0) {
            w = root.getWidth();
            h = root.getHeight();
        }
        return new int[]{w, h};
    }

    /**
     * 计算 Dock 应在的位置。
     *
     * @param useSavedDrag 可拖动模式下是否优先使用用户拖动后保存的位置
     */
    private int[] computeTargetPosition(boolean useSavedDrag) {
        int[] screen = DockPositionCalculator.getScreenSize(windowManager);
        int[] dock = measureDock();
        if (useSavedDrag && FloatingButtonConfig.isDockDraggable(context)
            && FloatingButtonConfig.hasDragPosition(context)) {
            return DockPositionCalculator.clampToScreen(
                FloatingButtonConfig.getDragX(context), FloatingButtonConfig.getDragY(context),
                screen[0], screen[1], dock[0], dock[1]);
        }
        float density = context.getResources().getDisplayMetrics().density;
        int marginX = Math.round(FloatingButtonConfig.getPositionMarginX(context) * density);
        int marginY = Math.round(FloatingButtonConfig.getPositionMarginY(context) * density);
        return DockPositionCalculator.compute(FloatingButtonConfig.getPosition(context),
            marginX, marginY, screen[0], screen[1], dock[0], dock[1]);
    }

    private void cancelMoveAnimation() {
        if (moveAnimator != null) {
            moveAnimator.removeAllListeners();
            moveAnimator.removeAllUpdateListeners();
            moveAnimator.cancel();
            moveAnimator = null;
        }
    }

    /** 移动窗口；用一个动画同时更新 x / y（旧版两个动画各自 updateViewLayout）。 */
    private void moveTo(int[] target, boolean animate) {
        moveTo(target[0], target[1], animate ? MOVE_ANIM_MS : 0, null);
    }

    private void moveTo(int targetX, int targetY, long durationMs, Runnable onEnd) {
        if (params == null) return;
        cancelMoveAnimation();
        if (durationMs <= 0) {
            params.x = targetX;
            params.y = targetY;
            updateLayout();
            if (onEnd != null) onEnd.run();
            return;
        }
        final int fromX = params.x;
        final int fromY = params.y;
        moveAnimator = ValueAnimator.ofFloat(0f, 1f);
        moveAnimator.setDuration(durationMs);
        moveAnimator.setInterpolator(new DecelerateInterpolator());
        moveAnimator.addUpdateListener(a -> {
            if (params == null) return;
            float f = a.getAnimatedFraction();
            params.x = fromX + Math.round((targetX - fromX) * f);
            params.y = fromY + Math.round((targetY - fromY) * f);
            updateLayout();
        });
        moveAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (onEnd != null) onEnd.run();
            }
        });
        moveAnimator.start();
    }

    // ------------------------------------------------------------------
    // 隐藏 / 显示
    // ------------------------------------------------------------------

    private boolean isAutoHideMode() {
        return FloatingButtonConfig.BEHAVIOR_HIDE_AFTER_TIME.equals(FloatingButtonConfig.getDockBehavior(context));
    }

    /** 重新开始自动隐藏倒计时（仅“超时后隐藏”模式）。 */
    void scheduleAutoHide() {
        handler.removeCallbacks(autoHide);
        if (attached && !hidden && !dragging && isAutoHideMode()) {
            handler.postDelayed(autoHide, FloatingButtonConfig.getDockHideTimeout(context));
        }
    }

    /** 把 Dock 收到屏幕边缘，只露出半个图标大小。 */
    void hide() {
        if (!attached || hidden || params == null || dragging) return;
        handler.removeCallbacks(autoHide);
        cancelMoveAnimation();
        hidden = true;
        shownX = params.x;
        shownY = params.y;

        int[] screen = DockPositionCalculator.getScreenSize(windowManager);
        int[] dock = measureDock();
        float density = context.getResources().getDisplayMetrics().density;
        int exposedPx = Math.round(FloatingButtonConfig.getIconSize(context) * 0.5f * density);

        String edge = FloatingButtonConfig.isDockDraggable(context)
            ? DockPositionCalculator.nearestEdge(shownX, shownY, screen[0], screen[1], dock[0], dock[1])
            : DockPositionCalculator.edgeForPosition(FloatingButtonConfig.getPosition(context));
        int[] target = DockPositionCalculator.hiddenPosition(edge, shownX, shownY,
            screen[0], screen[1], dock[0], dock[1], exposedPx);
        Log.d(TAG, "隐藏 Dock，方向：" + edge);

        fadeIcons(0f);
        background.setHidden(true);
        moveTo(target[0], target[1], HIDE_ANIM_MS, null);
    }

    /** 带动画地把 Dock 拉回来。 */
    void reveal() {
        if (!attached || !hidden) return;
        hidden = false;
        background.setHidden(false);
        moveTo(shownX, shownY, HIDE_ANIM_MS, () -> {
            fadeIcons(1f);
            scheduleAutoHide();
        });
    }

    /** 立即恢复显示（配置变化时使用，不做动画）。 */
    private void showImmediately() {
        if (!hidden) return;
        hidden = false;
        cancelMoveAnimation();
        background.setHidden(false);
        if (params != null) {
            params.x = shownX;
            params.y = shownY;
            updateLayout();
        }
        if (iconContainer != null) {
            for (int i = 0; i < iconContainer.getChildCount(); i++) {
                View child = iconContainer.getChildAt(i);
                child.animate().cancel();
                child.setAlpha(1f);
            }
        }
    }

    private void fadeIcons(float alpha) {
        if (iconContainer == null) return;
        for (int i = 0; i < iconContainer.getChildCount(); i++) {
            View child = iconContainer.getChildAt(i);
            child.animate().cancel();
            child.animate().alpha(alpha).setDuration(ICON_FADE_MS).start();
        }
    }

    // ------------------------------------------------------------------
    // DockTouchListener.Callback
    // ------------------------------------------------------------------

    @Override
    public boolean isDraggable() {
        return FloatingButtonConfig.isDockDraggable(context);
    }

    @Override
    public boolean isHidden() {
        return hidden;
    }

    @Override
    public int[] onDragStart() {
        dragging = true;
        handler.removeCallbacks(autoHide);
        cancelMoveAnimation();
        if (background != null) background.setDragging(true);
        Log.d(TAG, "开始拖动");
        return params != null ? new int[]{params.x, params.y} : new int[]{0, 0};
    }

    @Override
    public void onDragMove(int x, int y) {
        if (params == null) return;
        params.x = x;
        params.y = y;
        updateLayout();
    }

    @Override
    public void onDragEnd() {
        dragging = false;
        if (background != null) background.setDragging(false);
        if (params != null) {
            // 旧版日志写着“位置已保存”但实际没保存，这里真正持久化
            FloatingButtonConfig.saveDragPosition(context, params.x, params.y);
            Log.d(TAG, "拖动结束，位置已保存：" + params.x + "," + params.y);
        }
        scheduleAutoHide();
    }

    @Override
    public void onTap(DockApp item) {
        if (hidden) {
            reveal();
            return;
        }
        scheduleAutoHide();
        if (item == null) {
            return;
        }
        if (item.isAction()) {
            ActionExecutor.executeAction(context, item.getActionId());
        } else {
            AppLauncher.openApp(context, item.getPackageName(), item.getActivityName());
        }
    }
}
