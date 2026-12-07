package com.joshepw.nexusfloatinghelper;

import android.app.Activity;
import android.content.Intent;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

/**
 * 主界面“Dock 设置”区域的绑定：读取配置填入控件、输入即保存、通知服务刷新。
 * 从 MainActivity 中拆分出来；所有键名与取值范围与旧版一致。
 */
final class SettingsBinder {

    /** 保存一个整数配置 */
    private interface IntSaver {
        void save(int value);
    }

    private final Activity activity;
    private boolean initializing = true;

    private EditText iconSizeInput;
    private Spinner positionSpinner;
    private EditText borderRadiusInput;
    private EditText backgroundColorInput;
    private EditText backgroundAlphaInput;
    private EditText iconColorInput;
    private EditText iconAlphaInput;
    private EditText iconGapInput;
    private EditText iconPaddingInput;
    private EditText marginXInput;
    private EditText marginYInput;
    private Spinner behaviorSpinner;
    private View hideTimeoutContainer;
    private EditText hideTimeoutInput;
    private CompoundButton draggableSwitch;

    private static final String[] BEHAVIOR_VALUES = {
        FloatingButtonConfig.BEHAVIOR_HIDE_ON_ACTION,
        FloatingButtonConfig.BEHAVIOR_HIDE_AFTER_TIME
    };

    SettingsBinder(Activity activity) {
        this.activity = activity;
    }

    /** 查找控件、加载配置、绑定监听。只调用一次。 */
    void bind() {
        iconSizeInput = numberInput(R.id.icon_size_container, 1, 200);
        positionSpinner = activity.findViewById(R.id.position_spinner);
        borderRadiusInput = numberInput(R.id.border_radius_container, 0, 100);
        backgroundColorInput = activity.findViewById(R.id.background_color_input);
        backgroundAlphaInput = numberInput(R.id.background_alpha_container, 0, 255);
        iconColorInput = activity.findViewById(R.id.icon_color_input);
        iconAlphaInput = numberInput(R.id.icon_alpha_container, 0, 255);
        iconGapInput = numberInput(R.id.icon_gap_container, 0, 50);
        iconPaddingInput = numberInput(R.id.icon_padding_container, 0, 50);
        marginXInput = numberInput(R.id.position_margin_x_container, -200, 200);
        marginYInput = numberInput(R.id.position_margin_y_container, -200, 200);
        marginXInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        marginYInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        behaviorSpinner = activity.findViewById(R.id.dock_behavior_spinner);
        hideTimeoutContainer = activity.findViewById(R.id.hide_timeout_container);
        hideTimeoutInput = numberInput(R.id.hide_timeout_container_input, 1, 60);
        draggableSwitch = activity.findViewById(R.id.dock_draggable_switch);

        setupSpinners();
        load();
        setupAutoSave();
        // Spinner 的首次 onItemSelected 是异步回调的，等它过去再允许保存
        activity.getWindow().getDecorView().post(() -> initializing = false);
    }

    // ------------------------------------------------------------------
    // 控件初始化
    // ------------------------------------------------------------------

    /** 初始化带 +/- 按钮的数字输入框，返回其中的 EditText。 */
    private EditText numberInput(int containerId, int min, int max) {
        View container = activity.findViewById(containerId);
        EditText input = container.findViewById(R.id.number_input);
        Button inc = container.findViewById(R.id.increment_button);
        Button dec = container.findViewById(R.id.decrement_button);
        inc.setOnClickListener(v -> input.setText(String.valueOf(Math.min(parseOr(input, min) + 1, max))));
        dec.setOnClickListener(v -> input.setText(String.valueOf(Math.max(parseOr(input, min) - 1, min))));
        return input;
    }

    private static int parseOr(EditText input, int fallback) {
        try {
            return Integer.parseInt(input.getText().toString().trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void setupSpinners() {
        String[] positionLabels = {
            activity.getString(R.string.position_top_left),
            activity.getString(R.string.position_top_center),
            activity.getString(R.string.position_top_right),
            activity.getString(R.string.position_center_left),
            activity.getString(R.string.position_center_right),
            activity.getString(R.string.position_bottom_left),
            activity.getString(R.string.position_bottom_center),
            activity.getString(R.string.position_bottom_right)
        };
        ArrayAdapter<String> posAdapter = new ArrayAdapter<>(activity,
            android.R.layout.simple_spinner_item, positionLabels);
        posAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        positionSpinner.setAdapter(posAdapter);

        String[] behaviorLabels = {
            activity.getString(R.string.dock_behavior_hide_on_action),
            activity.getString(R.string.dock_behavior_hide_after_time)
        };
        ArrayAdapter<String> behaviorAdapter = new ArrayAdapter<>(activity,
            android.R.layout.simple_spinner_item, behaviorLabels);
        behaviorAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        behaviorSpinner.setAdapter(behaviorAdapter);
    }

    // ------------------------------------------------------------------
    // 加载
    // ------------------------------------------------------------------

    private void load() {
        FloatingButtonConfig.migrateOldPositionMargin(activity);

        iconSizeInput.setHint(R.string.hint_icon_size);
        iconSizeInput.setText(String.valueOf(FloatingButtonConfig.getIconSize(activity)));

        String position = FloatingButtonConfig.getPosition(activity);
        for (int i = 0; i < FloatingButtonConfig.POSITIONS.length; i++) {
            if (FloatingButtonConfig.POSITIONS[i].equals(position)) {
                positionSpinner.setSelection(i, false);
                break;
            }
        }

        borderRadiusInput.setHint(R.string.hint_border_radius);
        borderRadiusInput.setText(String.valueOf(FloatingButtonConfig.getBorderRadius(activity)));
        backgroundColorInput.setText(hex(FloatingButtonConfig.getBackgroundColor(activity)));
        backgroundAlphaInput.setHint(R.string.hint_alpha);
        backgroundAlphaInput.setText(String.valueOf(FloatingButtonConfig.getBackgroundAlpha(activity)));
        iconColorInput.setText(hex(FloatingButtonConfig.getIconColor(activity)));
        iconAlphaInput.setHint(R.string.hint_icon_alpha);
        iconAlphaInput.setText(String.valueOf(FloatingButtonConfig.getIconAlpha(activity)));
        iconGapInput.setHint(R.string.hint_icon_gap);
        iconGapInput.setText(String.valueOf(FloatingButtonConfig.getIconGap(activity)));
        iconPaddingInput.setHint(R.string.hint_icon_padding);
        iconPaddingInput.setText(String.valueOf(FloatingButtonConfig.getIconPadding(activity)));
        marginXInput.setHint(R.string.hint_margin);
        marginXInput.setText(String.valueOf(FloatingButtonConfig.getPositionMarginX(activity)));
        marginYInput.setHint(R.string.hint_margin);
        marginYInput.setText(String.valueOf(FloatingButtonConfig.getPositionMarginY(activity)));

        draggableSwitch.setChecked(FloatingButtonConfig.isDockDraggable(activity));

        String behavior = FloatingButtonConfig.getDockBehavior(activity);
        int behaviorIndex = FloatingButtonConfig.BEHAVIOR_HIDE_AFTER_TIME.equals(behavior) ? 1 : 0;
        behaviorSpinner.setSelection(behaviorIndex, false);
        hideTimeoutContainer.setVisibility(behaviorIndex == 1 ? View.VISIBLE : View.GONE);
        hideTimeoutInput.setText(String.valueOf(FloatingButtonConfig.getDockHideTimeout(activity) / 1000));
    }

    private static String hex(int rgb) {
        return String.format("%06X", rgb & 0x00FFFFFF);
    }

    // ------------------------------------------------------------------
    // 输入即保存
    // ------------------------------------------------------------------

    private void setupAutoSave() {
        autoSaveInt(iconSizeInput, 1, 200, v -> FloatingButtonConfig.saveIconSize(activity, v),
            DockIntents.ACTION_UPDATE_ICON_SIZE);
        autoSaveInt(borderRadiusInput, 0, 100, v -> FloatingButtonConfig.saveBorderRadius(activity, v),
            DockIntents.ACTION_UPDATE_BACKGROUND);
        autoSaveInt(backgroundAlphaInput, 0, 255, v -> FloatingButtonConfig.saveBackgroundAlpha(activity, v),
            DockIntents.ACTION_UPDATE_BACKGROUND);
        autoSaveInt(iconAlphaInput, 0, 255, v -> FloatingButtonConfig.saveIconAlpha(activity, v),
            DockIntents.ACTION_UPDATE_ICON_SIZE);
        autoSaveInt(iconGapInput, 0, 50, v -> FloatingButtonConfig.saveIconGap(activity, v),
            DockIntents.ACTION_UPDATE_ICON_SIZE);
        autoSaveInt(iconPaddingInput, 0, 50, v -> FloatingButtonConfig.saveIconPadding(activity, v),
            DockIntents.ACTION_UPDATE_ICON_SIZE);
        autoSaveInt(marginXInput, -200, 200, v -> FloatingButtonConfig.savePositionMarginX(activity, v),
            DockIntents.ACTION_UPDATE_POSITION);
        autoSaveInt(marginYInput, -200, 200, v -> FloatingButtonConfig.savePositionMarginY(activity, v),
            DockIntents.ACTION_UPDATE_POSITION);
        autoSaveInt(hideTimeoutInput, 1, 60, v -> FloatingButtonConfig.saveDockHideTimeout(activity, v * 1000),
            DockIntents.ACTION_UPDATE_DOCK_CONFIG);

        autoSaveColor(backgroundColorInput, v -> FloatingButtonConfig.saveBackgroundColor(activity, v),
            DockIntents.ACTION_UPDATE_BACKGROUND);
        autoSaveColor(iconColorInput, v -> FloatingButtonConfig.saveIconColor(activity, v),
            DockIntents.ACTION_UPDATE_ICON_SIZE);

        positionSpinner.setOnItemSelectedListener(new SimpleItemSelected(position -> {
            if (position >= 0 && position < FloatingButtonConfig.POSITIONS.length) {
                FloatingButtonConfig.savePosition(activity, FloatingButtonConfig.POSITIONS[position]);
                broadcast(DockIntents.ACTION_UPDATE_POSITION);
            }
        }));

        behaviorSpinner.setOnItemSelectedListener(new SimpleItemSelected(position -> {
            if (position < 0 || position >= BEHAVIOR_VALUES.length) return;
            hideTimeoutContainer.setVisibility(position == 1 ? View.VISIBLE : View.GONE);
            FloatingButtonConfig.saveDockBehavior(activity, BEHAVIOR_VALUES[position]);
            broadcast(DockIntents.ACTION_UPDATE_DOCK_CONFIG);
        }));

        draggableSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (initializing) return;
            FloatingButtonConfig.saveDockDraggable(activity, checked);
            // 旧版这里会停止再重启服务；现在服务内部直接重建触摸逻辑即可
            broadcast(DockIntents.ACTION_UPDATE_DOCK_CONFIG);
        });
    }

    private void autoSaveInt(EditText input, int min, int max, IntSaver saver, String action) {
        input.addTextChangedListener(new AfterTextChanged(() -> {
            Integer v = parseInRange(input, min, max);
            if (v != null) {
                saver.save(v);
                broadcast(action);
            }
        }));
    }

    private void autoSaveColor(EditText input, IntSaver saver, String action) {
        input.addTextChangedListener(new AfterTextChanged(() -> {
            Integer v = parseColor(input);
            if (v != null) {
                saver.save(v);
                broadcast(action);
            }
        }));
    }

    private static Integer parseInRange(EditText input, int min, int max) {
        String s = input.getText().toString().trim();
        if (TextUtils.isEmpty(s)) return null;
        try {
            int v = Integer.parseInt(s);
            return v >= min && v <= max ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 只接受 6 位十六进制 RGB，例如 FF9800（可带 #） */
    private static Integer parseColor(EditText input) {
        String s = input.getText().toString().trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (!s.matches("[0-9a-fA-F]{6}")) return null;
        return Integer.parseInt(s, 16);
    }

    // ------------------------------------------------------------------
    // “保存配置”按钮：校验所有字段，给出明确的错误提示
    // ------------------------------------------------------------------

    /** @return 是否全部保存成功 */
    boolean saveAll() {
        if (!check(iconSizeInput, 1, 200, R.string.error_icon_size_range)) return false;
        if (!check(borderRadiusInput, 0, 100, R.string.error_border_radius_range)) return false;
        if (!TextUtils.isEmpty(backgroundColorInput.getText()) && parseColor(backgroundColorInput) == null) {
            toast(R.string.error_background_color_invalid);
            return false;
        }
        if (!check(backgroundAlphaInput, 0, 255, R.string.error_alpha_range)) return false;
        if (!TextUtils.isEmpty(iconColorInput.getText()) && parseColor(iconColorInput) == null) {
            toast(R.string.error_icon_color_invalid);
            return false;
        }
        if (!check(iconAlphaInput, 0, 255, R.string.error_alpha_range)) return false;
        if (!check(iconGapInput, 0, 50, R.string.error_gap_range)) return false;
        if (!check(iconPaddingInput, 0, 50, R.string.error_padding_range)) return false;
        if (!check(marginXInput, -200, 200, R.string.error_margin_x_range)) return false;
        if (!check(marginYInput, -200, 200, R.string.error_margin_y_range)) return false;

        saveIfPresent(iconSizeInput, 1, 200, v -> FloatingButtonConfig.saveIconSize(activity, v));
        saveIfPresent(borderRadiusInput, 0, 100, v -> FloatingButtonConfig.saveBorderRadius(activity, v));
        saveIfPresent(backgroundAlphaInput, 0, 255, v -> FloatingButtonConfig.saveBackgroundAlpha(activity, v));
        saveIfPresent(iconAlphaInput, 0, 255, v -> FloatingButtonConfig.saveIconAlpha(activity, v));
        saveIfPresent(iconGapInput, 0, 50, v -> FloatingButtonConfig.saveIconGap(activity, v));
        saveIfPresent(iconPaddingInput, 0, 50, v -> FloatingButtonConfig.saveIconPadding(activity, v));
        saveIfPresent(marginXInput, -200, 200, v -> FloatingButtonConfig.savePositionMarginX(activity, v));
        saveIfPresent(marginYInput, -200, 200, v -> FloatingButtonConfig.savePositionMarginY(activity, v));
        Integer bg = parseColor(backgroundColorInput);
        if (bg != null) FloatingButtonConfig.saveBackgroundColor(activity, bg);
        Integer ic = parseColor(iconColorInput);
        if (ic != null) FloatingButtonConfig.saveIconColor(activity, ic);
        int pos = positionSpinner.getSelectedItemPosition();
        if (pos >= 0 && pos < FloatingButtonConfig.POSITIONS.length) {
            FloatingButtonConfig.savePosition(activity, FloatingButtonConfig.POSITIONS[pos]);
        }

        toast(R.string.config_saved);
        broadcast(DockIntents.ACTION_UPDATE_DOCK_CONFIG);
        return true;
    }

    /** 空值视为“不修改”；非空时必须在范围内 */
    private boolean check(EditText input, int min, int max, int errorRes) {
        if (TextUtils.isEmpty(input.getText().toString().trim())) return true;
        if (parseInRange(input, min, max) == null) {
            toast(errorRes);
            return false;
        }
        return true;
    }

    private void saveIfPresent(EditText input, int min, int max, IntSaver saver) {
        Integer v = parseInRange(input, min, max);
        if (v != null) saver.save(v);
    }

    private void toast(int res) {
        Toast.makeText(activity, res, Toast.LENGTH_SHORT).show();
    }

    private void broadcast(String action) {
        if (initializing) return;
        Intent intent = new Intent(action);
        intent.setPackage(activity.getPackageName());
        activity.sendBroadcast(intent);
    }

    // ------------------------------------------------------------------
    // 小工具类
    // ------------------------------------------------------------------

    private final class AfterTextChanged implements TextWatcher {
        private final Runnable action;

        AfterTextChanged(Runnable action) {
            this.action = action;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            if (!initializing) action.run();
        }
    }

    private interface IntConsumer {
        void accept(int value);
    }

    private final class SimpleItemSelected implements AdapterView.OnItemSelectedListener {
        private final IntConsumer onSelected;

        SimpleItemSelected(IntConsumer onSelected) {
            this.onSelected = onSelected;
        }

        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            if (!initializing) onSelected.accept(position);
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {
        }
    }
}
