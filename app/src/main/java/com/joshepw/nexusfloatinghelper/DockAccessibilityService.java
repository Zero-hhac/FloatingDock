package com.joshepw.nexusfloatinghelper;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

/**
 * 无障碍服务：只用于执行“返回 / 主页 / 最近任务”这类全局动作。
 *
 * 隐私说明：配置里 canRetrieveWindowContent=false，且 packageNames 只限本应用，
 * 所以本服务读不到其他应用的屏幕内容，只能执行 performGlobalAction。
 */
public class DockAccessibilityService extends AccessibilityService {
    private static final String TAG = "DockA11yService";

    /** 当前已连接的服务实例；只在主线程读写。 */
    private static DockAccessibilityService instance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        Log.d(TAG, "无障碍服务已连接");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // 不处理任何事件
    }

    @Override
    public void onInterrupt() {
        // 无需处理
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        Log.d(TAG, "无障碍服务已断开");
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    /** 执行全局动作；服务未连接时返回 false。 */
    public static boolean performGlobal(int action) {
        DockAccessibilityService service = instance;
        return service != null && service.performGlobalAction(action);
    }

    /** 服务是否正在运行（已连接）。 */
    public static boolean isRunning() {
        return instance != null;
    }

    /** 在系统设置里是否已勾选本服务（服务可能还没连上）。 */
    public static boolean isEnabledInSettings(Context context) {
        String enabled = Settings.Secure.getString(
            context.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabled)) {
            return false;
        }
        ComponentName me = new ComponentName(context, DockAccessibilityService.class);
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabled);
        while (splitter.hasNext()) {
            ComponentName cn = ComponentName.unflattenFromString(splitter.next());
            if (me.equals(cn)) {
                return true;
            }
        }
        return false;
    }
}
