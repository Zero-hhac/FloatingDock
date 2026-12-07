package com.joshepw.nexusfloatinghelper;

import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/**
 * 主界面：权限引导、Dock 应用列表、Dock 设置、检查更新。
 * 设置项的绑定在 {@link SettingsBinder}，权限相关在 {@link PermissionHelper}。
 */
public class MainActivity extends AppCompatActivity implements PermissionHelper.Listener {
    private static final String TAG = "MainActivity";

    private DockAppAdapter dockAppAdapter;
    private SettingsBinder settings;
    private PermissionHelper permissions;

    private TextView permissionStatusText;
    private Button overlayButton;
    private Button accessibilityButton;
    private Button notificationButton;
    private Button callButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MaterialSymbolsMapper.initialize(this);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        View mainView = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        permissions = new PermissionHelper(this, this);
        settings = new SettingsBinder(this);

        bindPermissionSection();
        setupRecyclerView();
        settings.bind();

        findViewById(R.id.add_app_button).setOnClickListener(v ->
            startActivity(new Intent(this, SelectAppActivity.class)));
        findViewById(R.id.save_button).setOnClickListener(v -> settings.saveAll());
        findViewById(R.id.start_service_button).setOnClickListener(v -> startDockService(true));
        findViewById(R.id.check_updates_button).setOnClickListener(v -> checkForUpdates());

        if (permissions.hasOverlay()) {
            startDockService(false);
        } else if (savedInstanceState == null) {
            permissions.requestOverlay();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 从选择应用 / 选择图标页面返回，或从系统设置返回后刷新
        refreshDockAppsList();
        refreshPermissionSection();
    }

    // ------------------------------------------------------------------
    // 权限区
    // ------------------------------------------------------------------

    private void bindPermissionSection() {
        permissionStatusText = findViewById(R.id.permission_status_text);
        overlayButton = findViewById(R.id.overlay_permission_button);
        accessibilityButton = findViewById(R.id.accessibility_button);
        notificationButton = findViewById(R.id.notification_permission_button);
        callButton = findViewById(R.id.call_permission_button);

        overlayButton.setOnClickListener(v -> permissions.requestOverlay());
        accessibilityButton.setOnClickListener(v -> permissions.requestAccessibility());
        notificationButton.setOnClickListener(v -> permissions.requestNotification());
        callButton.setOnClickListener(v -> permissions.requestCallPermission());
        findViewById(R.id.battery_settings_button).setOnClickListener(v ->
            permissions.openBatteryAndAutostartSettings());
    }

    private void refreshPermissionSection() {
        permissionStatusText.setText(permissions.buildStatusText());
        overlayButton.setVisibility(permissions.hasOverlay() ? View.GONE : View.VISIBLE);
        accessibilityButton.setVisibility(permissions.hasAccessibility() ? View.GONE : View.VISIBLE);
        notificationButton.setVisibility(permissions.hasNotification() ? View.GONE : View.VISIBLE);
        // 只有 Dock 里放了接听/挂断动作时才提示通话权限
        callButton.setVisibility(needsCallPermission() && !permissions.hasCallPermission()
            ? View.VISIBLE : View.GONE);
    }

    private boolean needsCallPermission() {
        for (DockApp app : DockAppManager.getDockApps(this)) {
            if (app.isAction() && ("answer_call".equals(app.getActionId())
                || "end_call".equals(app.getActionId()))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onPermissionStateChanged() {
        refreshPermissionSection();
        if (permissions.hasOverlay()) {
            startDockService(false);
        }
    }

    private void startDockService(boolean showToast) {
        if (!permissions.hasOverlay()) {
            Toast.makeText(this, R.string.overlay_permission_required, Toast.LENGTH_SHORT).show();
            permissions.requestOverlay();
            return;
        }
        boolean ok = ServiceStarter.start(this);
        if (showToast) {
            Toast.makeText(this, ok ? getString(R.string.service_started)
                : getString(R.string.service_start_error, "-"), Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------------
    // Dock 应用列表
    // ------------------------------------------------------------------

    private void setupRecyclerView() {
        RecyclerView recycler = findViewById(R.id.dock_apps_recycler);
        dockAppAdapter = new DockAppAdapter(this, new DockAppAdapter.OnDockAppClickListener() {
            @Override
            public void onDeleteClick(int position) {
                DockAppManager.removeDockApp(MainActivity.this, position);
                refreshDockAppsList();
            }

            @Override
            public void onAutoStartClick(int position) {
                showAutoStartDialog(position);
            }

            @Override
            public void onEditClick(int position) {
                editDockItem(position);
            }
        });
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(dockAppAdapter);

        // 长按拖动排序
        ItemTouchHelper helper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder from,
                                  @NonNull RecyclerView.ViewHolder to) {
                int fromPos = from.getBindingAdapterPosition();
                int toPos = to.getBindingAdapterPosition();
                if (fromPos == RecyclerView.NO_POSITION || toPos == RecyclerView.NO_POSITION) {
                    return false;
                }
                DockAppManager.reorderDockApps(MainActivity.this, fromPos, toPos);
                dockAppAdapter.notifyItemMoved(fromPos, toPos);
                notifyIconsChanged();
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
            }
        });
        helper.attachToRecyclerView(recycler);
    }

    private void refreshDockAppsList() {
        dockAppAdapter.updateList(DockAppManager.getDockApps(this));
        // 子页面可能已修改列表，通知服务刷新（重复刷新开销很小）
        notifyIconsChanged();
    }

    private void notifyIconsChanged() {
        Intent intent = new Intent(DockIntents.ACTION_UPDATE_ICONS);
        intent.setPackage(getPackageName());
        sendBroadcast(intent);
    }

    private void editDockItem(int position) {
        List<DockApp> dockApps = DockAppManager.getDockApps(this);
        if (position < 0 || position >= dockApps.size()) {
            Toast.makeText(this, R.string.error_invalid_position, Toast.LENGTH_SHORT).show();
            return;
        }
        DockApp dockApp = dockApps.get(position);
        Intent intent;
        if (dockApp.isAction()) {
            SystemAction action = SystemActionHelper.getActionById(dockApp.getActionId(), this);
            intent = new Intent(this, SelectIconActivity.class);
            intent.putExtra("action_id", dockApp.getActionId());
            intent.putExtra("action_name", action != null ? action.getActionName() : dockApp.getActionId());
            intent.putExtra("is_action", true);
        } else {
            String packageName = dockApp.getPackageName();
            if (ActivityUtils.hasMultipleActivities(this, packageName)) {
                intent = new Intent(this, SelectActivityActivity.class);
                intent.putExtra("is_editing", true);
            } else {
                intent = new Intent(this, SelectIconActivity.class);
                if (dockApp.getActivityName() != null && !dockApp.getActivityName().isEmpty()) {
                    intent.putExtra("activity_name", dockApp.getActivityName());
                }
            }
            intent.putExtra("package_name", packageName);
        }
        intent.putExtra("current_icon", dockApp.getMaterialIconName());
        intent.putExtra("index", position);
        startActivity(intent);
    }

    private void showAutoStartDialog(int position) {
        List<DockApp> dockApps = DockAppManager.getDockApps(this);
        if (position < 0 || position >= dockApps.size()) return;
        DockApp dockApp = dockApps.get(position);
        if (dockApp.isAction()) return;

        String packageName = dockApp.getPackageName();
        String activityName = dockApp.getActivityName();
        boolean active = FloatingButtonConfig.isAutoStartApp(this, packageName, activityName);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
            .setTitle(R.string.auto_start_dialog_title)
            .setMessage(R.string.auto_start_dialog_message)
            .setNegativeButton(R.string.auto_start_dialog_cancel, null);
        if (active) {
            builder.setPositiveButton(R.string.auto_start_dialog_deactivate, (d, w) -> {
                FloatingButtonConfig.clearAutoStartApp(this);
                refreshDockAppsList();
            });
        } else {
            builder.setPositiveButton(R.string.auto_start_dialog_activate, (d, w) -> {
                FloatingButtonConfig.saveAutoStartApp(this, packageName, activityName);
                refreshDockAppsList();
            });
        }
        builder.show();
    }

    // ------------------------------------------------------------------
    // 检查更新
    // ------------------------------------------------------------------

    private void checkForUpdates() {
        final String currentVersion;
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            currentVersion = info.versionName;
        } catch (Exception e) {
            Log.e(TAG, "读取版本号失败", e);
            return;
        }
        Toast.makeText(this, R.string.update_checking, Toast.LENGTH_SHORT).show();
        UpdateChecker.checkForUpdates(this, new UpdateChecker.UpdateCheckCallback() {
            @Override
            public void onUpdateAvailable(UpdateChecker.UpdateInfo updateInfo) {
                if (isUsable()) showUpdateDialog(updateInfo, currentVersion);
            }

            @Override
            public void onNoUpdateAvailable() {
                if (isUsable()) {
                    Toast.makeText(MainActivity.this, R.string.update_no_update, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(String error) {
                if (isUsable()) {
                    Toast.makeText(MainActivity.this, getString(R.string.update_check_error, error),
                        Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    /** 回调到达时界面可能已关闭，避免对已销毁的 Activity 弹窗导致崩溃 */
    private boolean isUsable() {
        return !isFinishing() && !isDestroyed();
    }

    private void showUpdateDialog(UpdateChecker.UpdateInfo updateInfo, String currentVersion) {
        new AlertDialog.Builder(this)
            .setTitle(R.string.update_available_title)
            .setMessage(getString(R.string.update_available_message, updateInfo.getVersionName(), currentVersion))
            .setPositiveButton(R.string.update_open_github, (d, w) ->
                UpdateChecker.openReleasePage(this, updateInfo.getReleaseUrl()))
            .setNegativeButton(R.string.update_later, null)
            .show();
    }
}
