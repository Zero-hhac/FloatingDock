package com.joshepw.nexusfloatinghelper;

import android.graphics.Insets;
import android.graphics.Rect;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;

/**
 * Dock 位置计算（纯计算，无副作用）。
 *
 * 旧版本同一套 switch 复制了 4 份（初始位置 / 重置位置 / 更新位置 / 可拖动分支），
 * 而且可拖动与不可拖动两种模式下“垂直居中”时是否加 Y 边距不一致。这里统一成一份：
 * - 窗口始终使用 Gravity.TOP | Gravity.START，x / y 为相对屏幕左上角的像素坐标；
 * - 左 / 右：距对应边 marginX；水平居中：忽略 marginX；
 * - 上 / 下：距对应边 marginY；垂直居中：marginY 作为向下的偏移（与旧版不可拖动模式一致）。
 */
public final class DockPositionCalculator {

    private DockPositionCalculator() {
    }

    /** 可用屏幕尺寸 [宽, 高]（扣除导航栏，与旧版 getMetrics 的结果基本一致）。 */
    public static int[] getScreenSize(WindowManager windowManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowMetrics metrics = windowManager.getCurrentWindowMetrics();
            Rect bounds = metrics.getBounds();
            Insets nav = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.navigationBars());
            int width = bounds.width() - nav.left - nav.right;
            int height = bounds.height() - nav.bottom;
            return new int[]{width, height};
        }
        DisplayMetrics dm = new DisplayMetrics();
        //noinspection deprecation
        windowManager.getDefaultDisplay().getMetrics(dm);
        return new int[]{dm.widthPixels, dm.heightPixels};
    }

    /** 根据预设位置计算窗口左上角坐标 [x, y]。 */
    public static int[] compute(String position, int marginXPx, int marginYPx,
                                int screenW, int screenH, int dockW, int dockH) {
        int left = marginXPx;
        int centerX = screenW / 2 - dockW / 2;
        int right = screenW - dockW - marginXPx;
        int top = marginYPx;
        int centerY = screenH / 2 - dockH / 2 + marginYPx;
        int bottom = screenH - dockH - marginYPx;

        switch (position) {
            case "top_left":
                return new int[]{left, top};
            case "top_center":
                return new int[]{centerX, top};
            case "top_right":
                return new int[]{right, top};
            case "center_left":
                return new int[]{left, centerY};
            case "center_right":
                return new int[]{right, centerY};
            case "bottom_left":
                return new int[]{left, bottom};
            case "bottom_center":
                return new int[]{centerX, bottom};
            case "bottom_right":
            default:
                return new int[]{right, bottom};
        }
    }

    /** 把坐标限制在屏幕内（用于恢复拖动位置、屏幕旋转后）。 */
    public static int[] clampToScreen(int x, int y, int screenW, int screenH, int dockW, int dockH) {
        int maxX = Math.max(0, screenW - dockW);
        int maxY = Math.max(0, screenH - dockH);
        return new int[]{Math.max(0, Math.min(x, maxX)), Math.max(0, Math.min(y, maxY))};
    }

    /**
     * 计算“隐藏”时窗口应移动到的位置：只在屏幕边缘露出 exposedPx 像素。
     *
     * @param edge 隐藏方向："left" / "right" / "top" / "bottom"
     */
    public static int[] hiddenPosition(String edge, int x, int y, int screenW, int screenH,
                                       int dockW, int dockH, int exposedPx) {
        switch (edge) {
            case "left":
                return new int[]{-(dockW - exposedPx), y};
            case "top":
                return new int[]{x, -(dockH - exposedPx)};
            case "bottom":
                return new int[]{x, screenH - exposedPx};
            case "right":
            default:
                return new int[]{screenW - exposedPx, y};
        }
    }

    /** 可拖动模式：选离 Dock 中心最近的屏幕边缘。 */
    public static String nearestEdge(int x, int y, int screenW, int screenH, int dockW, int dockH) {
        int cx = x + dockW / 2;
        int cy = y + dockH / 2;
        int toLeft = cx;
        int toRight = screenW - cx;
        int toTop = cy;
        int toBottom = screenH - cy;
        int min = Math.min(Math.min(toLeft, toRight), Math.min(toTop, toBottom));
        if (min == toLeft) return "left";
        if (min == toRight) return "right";
        if (min == toTop) return "top";
        return "bottom";
    }

    /** 固定位置模式：根据预设位置决定隐藏方向（与旧版逻辑一致）。 */
    public static String edgeForPosition(String position) {
        if (position.contains("right")) return "right";
        if (position.contains("left")) return "left";
        if (position.startsWith("top")) return "top";
        if (position.startsWith("bottom")) return "bottom";
        return "right";
    }
}
