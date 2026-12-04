package com.suqingyue.baifan;

import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.materialswitch.MaterialSwitch;

/** 设置页:自定义背景(记账页 / 统计页)、数据导入导出、关于本软件。 */
public class SettingsFragment extends Fragment {

    private ImageView previewRecord;
    private ImageView previewStats;
    private ImageView previewSettings;
    private TextView txtBgRecord;
    private TextView txtBgStats;
    private TextView txtBgSettings;
    private ImageView bgImage;
    private View bgScrim;
    private View cardAppearance;
    private View cardData;
    private View cardStats;
    private View cardUpdate;
    private SwitchCompat switchBothExpense;
    private MaterialSwitch switchBothIncome;
    private TextView txtAutoSave;
    private SeekBar seekScrim;
    private TextView txtScrimValue;
    private SeekBar seekCardScrim;
    private TextView txtCardScrimValue;
    private boolean scrimTouching;
    private boolean cardScrimTouching;
    private String pendingBgKey;

    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && pendingBgKey != null) {
                    boolean ok = BgManager.setFromUri(requireContext(), pendingBgKey, uri);
                    Ui.toast(requireContext(), getString(ok ? R.string.settings_bg_done
                            : R.string.settings_bg_failed));
                    if (ok) {
                        // 记账页 / 统计页同步更新;设置页自己的背景就地刷新
                        notifyBackgroundChanged();
                        applyOwnBackground();
                    }
                    refresh();
                }
                pendingBgKey = null;
            });

    private final ActivityResultLauncher<String> createBackup =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"),
                    uri -> {
                        if (uri == null) {
                            return;
                        }
                        try {
                            Backup.writeTo(requireContext(), uri);
                            Ui.toast(requireContext(), getString(R.string.export_success,
                                    Backup.suggestedFileName()));
                        } catch (Exception e) {
                            Ui.toast(requireContext(), getString(R.string.export_failed,
                                    describe(e)));
                        }
                    });

    private final ActivityResultLauncher<String[]> openBackup =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    askImportMode(uri);
                }
            });

    /** 选定"另存数据"的目标文件:系统会先让用户命名,返回后即可开始自动保存。 */
    private final ActivityResultLauncher<String> chooseSaveTarget =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"),
                    uri -> {
                        if (uri == null) {
                            return;
                        }
                        AutoSave.setTarget(requireContext(), uri, pickDisplayName(uri));
                        boolean ok = AutoSave.save(requireContext());
                        Ui.toast(requireContext(), getString(ok
                                ? R.string.auto_save_done : R.string.auto_save_failed));
                        refresh();
                    });

    /**
     * 取一个像文件名的显示名。
     *
     * content URI 的最后一段常常只是数字 ID(例如 .../document/3),
     * 直接拿来显示会出现"自动保存至:3"这种莫名其妙的结果,
     * 所以这里只在它看起来像文件名时才采用。
     */
    private String pickDisplayName(android.net.Uri uri) {
        String last = uri.getLastPathSegment();
        if (last != null) {
            last = android.net.Uri.decode(last);
            // 含点号(扩展名)或不是纯数字,就认为它是文件名
            if (last.contains(".") || !last.matches("\\d+")) {
                return last;
            }
        }
        return Backup.suggestedFileName();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        previewRecord = view.findViewById(R.id.preview_record);
        previewStats = view.findViewById(R.id.preview_stats);
        previewSettings = view.findViewById(R.id.preview_settings);
        txtBgRecord = view.findViewById(R.id.txt_bg_record);
        txtBgStats = view.findViewById(R.id.txt_bg_stats);
        txtBgSettings = view.findViewById(R.id.txt_bg_settings);
        bgImage = view.findViewById(R.id.bg_image);
        bgScrim = view.findViewById(R.id.bg_scrim);
        cardAppearance = view.findViewById(R.id.card_appearance);
        cardData = view.findViewById(R.id.card_data);
        cardStats = view.findViewById(R.id.card_stats);
        cardUpdate = view.findViewById(R.id.card_update);
        buildUpdateLog(view);
        txtAutoSave = view.findViewById(R.id.txt_auto_save);
        seekScrim = view.findViewById(R.id.seek_scrim);
        txtScrimValue = view.findViewById(R.id.txt_scrim_value);
        seekCardScrim = view.findViewById(R.id.seek_card_scrim);
        txtCardScrimValue = view.findViewById(R.id.txt_card_scrim_value);
        setupScrimSlider();
        setupCardScrimSlider();
        setupBothSwitches(view);

        view.findViewById(R.id.btn_bg_record).setOnClickListener(v -> {
            pendingBgKey = BgManager.KEY_RECORD;
            pickImage.launch("image/*");
        });
        view.findViewById(R.id.btn_bg_stats).setOnClickListener(v -> {
            pendingBgKey = BgManager.KEY_STATS;
            pickImage.launch("image/*");
        });
        view.findViewById(R.id.btn_bg_settings).setOnClickListener(v -> {
            pendingBgKey = BgManager.KEY_SETTINGS;
            pickImage.launch("image/*");
        });

        previewRecord.setOnClickListener(v -> showBgActions(BgManager.KEY_RECORD));
        previewStats.setOnClickListener(v -> showBgActions(BgManager.KEY_STATS));
        previewSettings.setOnClickListener(v -> showBgActions(BgManager.KEY_SETTINGS));
        txtBgRecord.setOnClickListener(v -> showBgActions(BgManager.KEY_RECORD));
        txtBgStats.setOnClickListener(v -> showBgActions(BgManager.KEY_STATS));
        txtBgSettings.setOnClickListener(v -> showBgActions(BgManager.KEY_SETTINGS));

        view.findViewById(R.id.btn_save_as).setOnClickListener(v -> {
            try {
                chooseSaveTarget.launch(Backup.suggestedFileName());
            } catch (Exception e) {
                Ui.toast(requireContext(), getString(R.string.export_failed, describe(e)));
            }
        });
        view.findViewById(R.id.row_save_as).setOnClickListener(v -> {
            try {
                chooseSaveTarget.launch(Backup.suggestedFileName());
            } catch (Exception e) {
                Ui.toast(requireContext(), getString(R.string.export_failed, describe(e)));
            }
        });

        view.findViewById(R.id.row_export).setOnClickListener(v -> {
            try {
                createBackup.launch(Backup.suggestedFileName());
            } catch (Exception e) {
                Ui.toast(requireContext(), getString(R.string.export_failed, describe(e)));
            }
        });
        view.findViewById(R.id.row_import)
                .setOnClickListener(v -> openBackup.launch(new String[]{"application/json", "*/*"}));

        LinearLayout rowClear = view.findViewById(R.id.row_clear);
        rowClear.setOnClickListener(v -> confirmClear());

        view.findViewById(R.id.btn_about).setOnClickListener(v -> showAbout());

        refresh();
    }

    @Override
    public void onResume() {
        super.onResume();
        applyOwnBackground();
        refresh();
    }

    /** 从其它标签页切回设置页时,同样重新套用背景。 */
    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded()) {
            applyOwnBackground();
            refresh();
        }
    }

    /** 设置页自己的背景。 */
    private void applyOwnBackground() {
        if (isAdded() && bgImage != null && bgScrim != null) {
            Ui.applyBackground(requireContext(), bgImage, bgScrim, BgManager.KEY_SETTINGS);
            applyCardAlpha();
        }
    }

    /** 设置页卡片(文本框)透明度。 */
    private void applyCardAlpha() {
        if (!isAdded()) {
            return;
        }
        Ui.applyCardAlpha(requireContext(), cardAppearance, cardData, cardStats, cardUpdate);
    }

    /**
     * 更新内容:版本号当大标题,下面分条列出改动,最新的版本排在最上面。
     *
     * 说明文字控制在两行以内,保持"便条"的感觉。
     */
    private void buildUpdateLog(View root) {
        LinearLayout list = root.findViewById(R.id.update_list);
        if (list == null) {
            return;
        }
        list.removeAllViews();

        final String[][] versions = {
                {"2.3.0", "2026-12-04"},
                {"2.2.0", "2026-11-24"},
                {"2.1.0", "2026-11-24"},
                {"2.0.0", "2026-11-24"},
                {"1.12.0", "2026-11-24"},
                {"1.11.0", "2026-10-10"},
        };
        final int[] itemArrays = {
                R.array.update_230,
                R.array.update_220,
                R.array.update_210,
                R.array.update_200,
                R.array.update_1120,
                R.array.update_1110,
        };

        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < versions.length; i++) {
            String version = versions[i][0];
            String date = versions[i][1];

            // 版本号大标题 + 日期
            LinearLayout head = new LinearLayout(requireContext());
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(android.view.Gravity.BOTTOM);
            head.setPadding(0, i == 0 ? 0 : Math.round(14 * density), 0, 0);

            TextView txtVersion = new TextView(requireContext());
            txtVersion.setText("v" + version);
            txtVersion.setTextSize(20);
            txtVersion.setTypeface(null, Typeface.BOLD);
            txtVersion.setTextColor(requireContext().getColor(R.color.brand_primary));
            head.addView(txtVersion);

            TextView txtDate = new TextView(requireContext());
            txtDate.setText(date);
            txtDate.setTextSize(11);
            txtDate.setTextColor(requireContext().getColor(R.color.text_faded));
            LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            dateLp.leftMargin = Math.round(8 * density);
            dateLp.bottomMargin = Math.round(3 * density);
            head.addView(txtDate, dateLp);
            list.addView(head);

            // 分条写改动
            for (String item : getResources().getStringArray(itemArrays[i])) {
                TextView line = new TextView(requireContext());
                line.setText("· " + item);
                line.setTextSize(13);
                line.setTextColor(requireContext().getColor(R.color.on_surface_variant));
                line.setLineSpacing(Math.round(2 * density), 1f);
                line.setPadding(0, Math.round(4 * density), 0, 0);
                list.addView(line);
            }
        }
    }

    private void refresh() {
        if (!isAdded()) {
            return;
        }
        applyPreview(BgManager.KEY_RECORD, previewRecord, txtBgRecord);
        applyPreview(BgManager.KEY_STATS, previewStats, txtBgStats);
        applyPreview(BgManager.KEY_SETTINGS, previewSettings, txtBgSettings);
        refreshAutoSave();
        refreshScrimSlider();
        refreshCardScrimSlider();
        refreshBothSwitches();
    }

    /**
     * 背景透明度滑块。
     * 进度条表示"透明度百分比"(越大背景越清楚),
     * 内部遮罩不透明度 = 1 - 透明度,初始化时把默认值落盘,
     * 这样首次进来看到的就是实际的默认效果。
     */
    private void setupScrimSlider() {
        if (seekScrim == null) {
            return;
        }
        seekScrim.setMax(BgManager.maxTransparency());
        // 首次使用时把默认值落盘,保证"界面显示"与"实际效果"一致
        BgManager.setTransparency(requireContext(), BgManager.getTransparency(requireContext()));
        seekScrim.setProgress(BgManager.getTransparency(requireContext()));
        seekScrim.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                updateScrimLabel(progress);
                // 拖动过程中实时应用,所见即所得
                BgManager.setTransparency(requireContext(), progress);
                if (fromUser) {
                    notifyBackgroundChanged();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                scrimTouching = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                scrimTouching = false;
            }
        });
    }

    private void refreshScrimSlider() {
        if (seekScrim == null || scrimTouching) {
            return;
        }
        int progress = BgManager.getTransparency(requireContext());
        seekScrim.setProgress(progress);
        updateScrimLabel(progress);
    }

    private void updateScrimLabel(int progress) {
        if (txtScrimValue != null) {
            txtScrimValue.setText(getString(R.string.scrim_percent, progress));
        }
    }

    /**
     * 文本框(卡片)透明度滑块。
     * 卡片与背景遮罩是两层,背景透了卡片还是实心白,所以需要单独控制。
     */
    private void setupCardScrimSlider() {
        if (seekCardScrim == null) {
            return;
        }
        seekCardScrim.setMax(BgManager.maxCardTransparency());
        BgManager.setCardTransparency(requireContext(),
                BgManager.getCardTransparency(requireContext()));
        seekCardScrim.setProgress(BgManager.getCardTransparency(requireContext()));
        seekCardScrim.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                updateCardScrimLabel(progress);
                BgManager.setCardTransparency(requireContext(), progress);
                if (fromUser) {
                    // 三个页面都要跟着变,且重建卡片透明度
                    applyCardAlpha();
                    notifyBackgroundChanged();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                cardScrimTouching = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                cardScrimTouching = false;
            }
        });
    }

    /** 「收支并计统计」两个开关:控制统计页在收支并计时显示哪些卡。 */
    private void setupBothSwitches(View view) {
        switchBothExpense = view.findViewById(R.id.switch_both_expense);
        switchBothIncome = view.findViewById(R.id.switch_both_income);
        if (switchBothExpense != null) {
            switchBothExpense.setChecked(StatsPrefs.showExpenseInBoth(requireContext()));
            switchBothExpense.setOnCheckedChangeListener((btn, checked) -> {
                StatsPrefs.setShowExpenseInBoth(requireContext(), checked);
                notifyPages();
            });
        }
        if (switchBothIncome != null) {
            switchBothIncome.setChecked(StatsPrefs.showIncomeInBoth(requireContext()));
            switchBothIncome.setOnCheckedChangeListener((btn, checked) -> {
                StatsPrefs.setShowIncomeInBoth(requireContext(), checked);
                notifyPages();
            });
        }
        // 点整行也能切,省得非要去戳那个开关
        View rowExpense = view.findViewById(R.id.row_both_expense);
        if (rowExpense != null && switchBothExpense != null) {
            rowExpense.setOnClickListener(v -> switchBothExpense.toggle());
        }
        View rowIncome = view.findViewById(R.id.row_both_income);
        if (rowIncome != null && switchBothIncome != null) {
            rowIncome.setOnClickListener(v -> switchBothIncome.toggle());
        }
    }

    private void refreshBothSwitches() {
        if (!isAdded()) {
            return;
        }
        // 值没变就不 setChecked,免得反过来又触发监听、多刷一次统计页
        boolean showExpense = StatsPrefs.showExpenseInBoth(requireContext());
        if (switchBothExpense != null && switchBothExpense.isChecked() != showExpense) {
            switchBothExpense.setChecked(showExpense);
        }
        boolean showIncome = StatsPrefs.showIncomeInBoth(requireContext());
        if (switchBothIncome != null && switchBothIncome.isChecked() != showIncome) {
            switchBothIncome.setChecked(showIncome);
        }
    }

    private void refreshCardScrimSlider() {
        if (seekCardScrim == null || cardScrimTouching) {
            return;
        }
        int progress = BgManager.getCardTransparency(requireContext());
        seekCardScrim.setProgress(progress);
        updateCardScrimLabel(progress);
    }

    private void updateCardScrimLabel(int progress) {
        if (txtCardScrimValue != null) {
            txtCardScrimValue.setText(getString(R.string.scrim_percent, progress));
        }
    }

    /**
     * 刷新自动保存状态。
     * 没有指定文件、或原文件已找不到时,显示红字提示"未保存有效数据"。
     */
    private void refreshAutoSave() {
        if (txtAutoSave == null) {
            return;
        }
        String name = AutoSave.currentName(requireContext());
        boolean usable = name != null && AutoSave.targetReadable(requireContext());

        if (!usable) {
            // 记录失效则清掉,下次会重新要求用户命名
            if (name != null) {
                AutoSave.clear(requireContext());
            }
            txtAutoSave.setText(R.string.auto_save_none);
            txtAutoSave.setTextColor(requireContext().getColor(R.color.amount_negative));
            return;
        }

        long time = AutoSave.lastSavedAt(requireContext());
        StringBuilder sb = new StringBuilder(getString(R.string.auto_save_on));
        if (time > 0) {
            String stamp = new java.text.SimpleDateFormat("MM-dd HH:mm",
                    java.util.Locale.CHINA).format(new java.util.Date(time));
            sb.append("  ·  ").append(getString(R.string.auto_save_time, stamp));
        }
        txtAutoSave.setText(sb.toString());
        txtAutoSave.setTextColor(requireContext().getColor(R.color.on_surface_variant));
    }

    private void applyPreview(String key, ImageView view, TextView label) {
        android.graphics.Bitmap bmp = BgManager.load(requireContext(), key);
        if (bmp == null) {
            view.setImageDrawable(null);
            label.setText(R.string.settings_bg_none);
        } else {
            view.setImageBitmap(bmp);
            String size = BgManager.describe(requireContext(), key);
            label.setText(size == null ? getString(R.string.settings_bg_none) : size);
        }
    }

    private void showBgActions(String key) {
        if (!BgManager.has(requireContext(), key)) {
            return;
        }
        String title = key.equals(BgManager.KEY_RECORD)
                ? getString(R.string.settings_bg_record) : getString(R.string.settings_bg_stats);
        new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setItems(new CharSequence[]{
                        getString(R.string.settings_bg_pick),
                        getString(R.string.settings_bg_clear)},
                        (d, which) -> {
                            if (which == 0) {
                                pendingBgKey = key;
                                pickImage.launch("image/*");
                            } else {
                                BgManager.clear(requireContext(), key);
                                Ui.toast(requireContext(), getString(R.string.settings_bg_cleared));
                                notifyPages();
                                refresh();
                            }
                        })
                .show();
    }

    private void askImportMode(Uri uri) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.import_confirm_title)
                .setMessage(R.string.import_confirm_msg)
                .setPositiveButton(R.string.import_overwrite, (d, w) -> doImport(uri, true))
                .setNeutralButton(R.string.import_merge, (d, w) -> doImport(uri, false))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void doImport(Uri uri, boolean overwrite) {
        try {
            Backup.Result result = Backup.importFrom(requireContext(), uri, overwrite);
            Ui.toast(requireContext(), getString(R.string.import_success, result.expenseCount));
            notifyPages();
            refresh();
        } catch (Exception e) {
            Ui.toast(requireContext(), getString(R.string.import_failed, describe(e)));
        }
    }

    private void confirmClear() {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.clear_confirm_title)
                .setMessage(R.string.clear_confirm_msg)
                .setPositiveButton(R.string.settings_clear_all, (d, w) -> {
                    Db db = Db.get(requireContext());
                    db.deleteAll();
                    // 未记录账单也一并清掉,否则"清空全部数据"后会残留
                    db.deleteAllPending();
                    Ui.toast(requireContext(), getString(R.string.cleared));
                    notifyPages();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showAbout() {
        View content = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_about, null, false);
        new AlertDialog.Builder(requireContext())
                .setView(content)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    /** 通知其它两个页面刷新数据。 */
    private void notifyPages() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).notifyDataChanged();
        }
    }

    /** 只通知背景变化,不重建日期行。 */
    private void notifyBackgroundChanged() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).notifyBackgroundChanged();
        }
    }

    private String describe(Exception e) {
        String msg = e.getMessage();
        return msg == null || msg.isEmpty() ? getString(R.string.unknown_error) : msg;
    }
}
