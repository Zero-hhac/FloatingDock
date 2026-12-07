package com.joshepw.nexusfloatinghelper;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;

/**
 * 根据 DockApp 生成 / 刷新 Dock 上的图标 View。
 *
 * 修复：旧版 updateIconSizes() 对所有图标调用 setColorFilter，
 * 导致“原生应用图标”（icon = "native"）在任何配置变更后被染成纯色。
 * 现在颜色只作用于 Material 图标本身，原生图标保持原样。
 */
public final class DockIconFactory {
    private static final String TAG = "DockIconFactory";
    public static final String NATIVE_ICON = "native";

    private DockIconFactory() {
    }

    /** 创建一个新的图标 View，并按当前配置设置尺寸、间距和图像。 */
    public static ImageView create(Context context, DockApp dockApp, int index) {
        ImageView iconView = new ImageView(context);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bind(context, iconView, dockApp, index);
        return iconView;
    }

    /** 按当前配置刷新已有图标 View 的尺寸、间距和图像。 */
    public static void bind(Context context, ImageView iconView, DockApp dockApp, int index) {
        float density = context.getResources().getDisplayMetrics().density;
        int sizePx = Math.round(FloatingButtonConfig.getIconSize(context) * density);
        int gapPx = Math.round(FloatingButtonConfig.getIconGap(context) * density);
        int paddingPx = Math.round(FloatingButtonConfig.getIconPadding(context) * density);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sizePx, sizePx);
        lp.setMargins(index > 0 ? gapPx : 0, 0, 0, 0);
        iconView.setLayoutParams(lp);
        iconView.setPadding(paddingPx, paddingPx, paddingPx, paddingPx);
        iconView.clearColorFilter();
        iconView.setImageDrawable(loadDrawable(context, dockApp, sizePx));
        iconView.setContentDescription(describe(context, dockApp));
    }

    /** 图标的无障碍描述：动作名或应用名。 */
    private static String describe(Context context, DockApp dockApp) {
        if (dockApp.isAction()) {
            SystemAction action = SystemActionHelper.getActionById(dockApp.getActionId(), context);
            return action != null ? action.getActionName() : dockApp.getActionId();
        }
        try {
            PackageManager pm = context.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(dockApp.getPackageName(), 0)).toString();
        } catch (Exception e) {
            return dockApp.getPackageName();
        }
    }

    private static Drawable loadDrawable(Context context, DockApp dockApp, int sizePx) {
        String iconName = dockApp.getMaterialIconName();
        if (NATIVE_ICON.equals(iconName) && dockApp.getPackageName() != null) {
            try {
                PackageManager pm = context.getPackageManager();
                return pm.getApplicationIcon(dockApp.getPackageName());
            } catch (PackageManager.NameNotFoundException e) {
                Log.w(TAG, "应用已卸载或不可见，使用默认图标：" + dockApp.getPackageName());
                return ContextCompat.getDrawable(context, android.R.drawable.sym_def_app_icon);
            }
        }
        MaterialIconDrawable drawable = new MaterialIconDrawable(context);
        drawable.setIcon(iconName);
        drawable.setSize(sizePx);
        drawable.setColor(FloatingButtonConfig.getIconArgb(context));
        drawable.setBounds(0, 0, sizePx, sizePx);
        return drawable;
    }
}
