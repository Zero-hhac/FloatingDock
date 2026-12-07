package com.joshepw.nexusfloatinghelper;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

/**
 * 主界面的权限引导：悬浮窗、无障碍、通知、通话，以及小米/HyperOS 的自启动与省电设置入口。
 * 必须在 Activity 的 onCreate 中构造，以便注册结果回调。
 */
final class PermissionHelper {
    private static final String TAG = "PermissionHelper";

    interface Listener {
        /** 任一权限状态可能已变化 */
        void onPermissionStateChanged();
    }

    private final AppCompatActivity activity;
    private final Listener listener;
    private final ActivityResultLauncher<Intent> overlayLauncher;
    private final ActivityResultLauncher<String> permissionLauncher;

    PermissionHelper(AppCompatActivity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        overlayLauncher = activity.registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> listener.onPermissionStateChanged());
        permissionLauncher = activity.registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> listener.onPermissionStateChanged());
    }

    // ---------------- 状态查询 ----------------

    boolean hasOverlay() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(activity);
    }

    boolean hasAccessibility() {
        return DockAccessibilityService.isRunning()
            || DockAccessibilityService.isEnabledInSettings(activity);
    }

    boolean hasNotification() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED;
    }

    boolean hasCallPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return false;
        }
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.ANSWER_PHONE_CALLS)
            == PackageManager.PERMISSION_GRANTED;
    }

    /** 拼出权限状态说明文字 */
    String buildStatusText() {
        return activity.getString(R.string.permission_status_format,
            mark(hasOverlay()), mark(hasAccessibility()), mark(hasNotification()), mark(hasCallPermission()));
    }

    private String mark(boolean ok) {
        return activity.getString(ok ? R.string.permission_status_on : R.string.permission_status_off);
    }

    // ---------------- 请求 ----------------

    void requestOverlay() {
        if (hasOverlay()) {
            listener.onPermissionStateChanged();
            return;
        }
        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:" + activity.getPackageName()));
        try {
            overlayLauncher.launch(intent);
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "系统没有悬浮窗设置页，打开应用详情", e);
            openAppDetails();
        }
    }

    /** 无障碍：先说明用途（显著披露），用户同意后再跳设置。 */
    void requestAccessibility() {
        new AlertDialog.Builder(activity)
            .setTitle(R.string.accessibility_dialog_title)
            .setMessage(R.string.accessibility_dialog_message)
            .setPositiveButton(R.string.accessibility_dialog_go, (d, w) -> {
                try {
                    activity.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                } catch (ActivityNotFoundException e) {
                    Log.e(TAG, "无法打开无障碍设置", e);
                }
            })
            .setNegativeButton(R.string.auto_start_dialog_cancel, null)
            .show();
    }

    void requestNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotification()) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            openAppDetails();
        }
    }

    void requestCallPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !hasCallPermission()) {
            permissionLauncher.launch(Manifest.permission.ANSWER_PHONE_CALLS);
        } else {
            openAppDetails();
        }
    }

    /**
     * 小米 / HyperOS：自启动、省电策略都在“应用详情”页里，
     * 这里先弹出操作提示，再打开本应用的详情页。
     */
    void openBatteryAndAutostartSettings() {
        new AlertDialog.Builder(activity)
            .setTitle(R.string.battery_dialog_title)
            .setMessage(R.string.battery_dialog_message)
            .setPositiveButton(R.string.accessibility_dialog_go, (d, w) -> openAppDetails())
            .setNegativeButton(R.string.auto_start_dialog_cancel, null)
            .show();
    }

    void openAppDetails() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", activity.getPackageName(), null));
            activity.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Log.e(TAG, "无法打开应用详情", e);
        }
    }
}
