package com.suqingyue.baifan;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;
import java.util.Map;

/**
 * 统计页。
 *
 * 顶部「统计」右侧有三个选项卡:支出 / 收入 / 收支并计;
 * 三张卡片(本月 / 本周 / 今日)是统计范围,可点击切换。
 *
 * 「分类与占比」按当前选项卡显示:支出时是分类占比,收入时直接列出收入明细,
 * 收支并计时在分类占比下面单开一行收入。
 *
 * 两张预算卡的含义跟着选项卡走(见 refreshBudgets):
 *   支出 → 「支出统计」花销 / 额度,收入不参与;
 *   收入 → 「收入统计」总收入 / 目标,不扣花销;
 *   收支并计 → 「净支出」与「净收入」,两者都按 收入 − 花销 互相抵消。
 */
public class StatsFragment extends Fragment {

    /** 当前选中的统计范围 */
    private static final int SCOPE_MONTH = 0;
    private static final int SCOPE_WEEK = 1;
    private static final int SCOPE_TODAY = 2;

    /** 当前选中的统计内容 */
    private static final int TAB_EXPENSE = 0;
    private static final int TAB_INCOME = 1;
    private static final int TAB_BOTH = 2;

    private ImageView bgImage;
    private View bgScrim;
    private TextView txtMonthTotal;
    private TextView txtWeekTotal;
    private TextView txtTodayTotal;
    private TextView txtSubMonth;
    private TextView txtSubWeek;
    private TextView txtSubToday;
    private TextView txtLabelMonth;
    private TextView txtLabelWeek;
    private TextView txtLabelToday;
    private TextView txtMonthRange;
    private TextView txtDetailTitle;
    private TextView txtDetailScope;
    private LinearLayout detailContainer;
    private TextView txtDetailEmpty;
    private TextView txtIncomeSummary;
    private LinearLayout incomeBillsContainer;

    private TextView tabExpense;
    private TextView tabIncome;
    private TextView tabBoth;

    private MaterialCardView cardMonth;
    private MaterialCardView cardWeek;
    private MaterialCardView cardToday;
    private MaterialCardView cardDetail;
    private MaterialCardView cardBudget;
    private MaterialCardView cardBudgetIncome;
    private LinearLayout budgetContainer;
    private LinearLayout budgetIncomeContainer;
    private TextView txtPendingBanner;
    private View btnBudgetExpense;
    private View btnBudgetIncome;
    private TextView txtBudgetTitle;
    private TextView txtBudgetHint;
    private TextView txtBudgetIncomeTitle;
    private TextView txtBudgetIncomeHint;
    /** 花销与预算:今天 / 本周 / 本月 三行 */
    private final View[] budgetRows = new View[3];
    /** 收入倾向:今天 / 本周 / 本月 三行 */
    private final View[] budgetIncomeRows = new View[3];

    private int scope = SCOPE_MONTH;
    private int tab = TAB_EXPENSE;
    private Db db;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_stats, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        db = Db.get(requireContext());
        bgImage = view.findViewById(R.id.bg_image);
        bgScrim = view.findViewById(R.id.bg_scrim);
        txtMonthTotal = view.findViewById(R.id.txt_month_total);
        txtWeekTotal = view.findViewById(R.id.txt_week_total);
        txtTodayTotal = view.findViewById(R.id.txt_today_total);
        txtSubMonth = view.findViewById(R.id.txt_sub_month);
        txtSubWeek = view.findViewById(R.id.txt_sub_week);
        txtSubToday = view.findViewById(R.id.txt_sub_today);
        txtLabelMonth = view.findViewById(R.id.txt_label_month);
        txtLabelWeek = view.findViewById(R.id.txt_label_week);
        txtLabelToday = view.findViewById(R.id.txt_label_today);
        txtMonthRange = view.findViewById(R.id.txt_month_range);
        txtDetailTitle = view.findViewById(R.id.txt_detail_title);
        txtDetailScope = view.findViewById(R.id.txt_detail_scope);
        detailContainer = view.findViewById(R.id.detail_container);
        txtDetailEmpty = view.findViewById(R.id.txt_detail_empty);
        txtIncomeSummary = view.findViewById(R.id.txt_income_summary);
        incomeBillsContainer = view.findViewById(R.id.income_bills_container);

        tabExpense = view.findViewById(R.id.tab_expense);
        tabIncome = view.findViewById(R.id.tab_income);
        tabBoth = view.findViewById(R.id.tab_both);
        tabExpense.setOnClickListener(v -> selectTab(TAB_EXPENSE));
        tabIncome.setOnClickListener(v -> selectTab(TAB_INCOME));
        tabBoth.setOnClickListener(v -> selectTab(TAB_BOTH));

        cardMonth = view.findViewById(R.id.card_month);
        cardWeek = view.findViewById(R.id.card_week);
        cardToday = view.findViewById(R.id.card_today);
        cardDetail = view.findViewById(R.id.card_detail);
        cardMonth.setOnClickListener(v -> selectScope(SCOPE_MONTH));
        cardWeek.setOnClickListener(v -> selectScope(SCOPE_WEEK));
        cardToday.setOnClickListener(v -> selectScope(SCOPE_TODAY));

        cardBudget = view.findViewById(R.id.card_budget);
        cardBudgetIncome = view.findViewById(R.id.card_budget_income);
        budgetContainer = view.findViewById(R.id.budget_container);
        budgetIncomeContainer = view.findViewById(R.id.budget_income_container);
        txtPendingBanner = view.findViewById(R.id.txt_pending_banner);
        btnBudgetExpense = view.findViewById(R.id.btn_budget_expense);
        btnBudgetExpense.setOnClickListener(v -> openBudgetDialog(Budget.KIND_DAY, false));
        btnBudgetIncome = view.findViewById(R.id.btn_budget_income);
        btnBudgetIncome.setOnClickListener(v -> openBudgetDialog(Budget.KIND_DAY, true));
        txtBudgetTitle = view.findViewById(R.id.txt_budget_title);
        txtBudgetHint = view.findViewById(R.id.txt_budget_hint);
        txtBudgetIncomeTitle = view.findViewById(R.id.txt_budget_income_title);
        txtBudgetIncomeHint = view.findViewById(R.id.txt_budget_income_hint);
        buildBudgetRows();

        refresh();
    }

    // ------------------------------------------------------- 选项卡与统计范围

    private void selectTab(int newTab) {
        if (newTab == tab) {
            updateTabUi();
            return;
        }
        tab = newTab;
        refresh();
    }

    /** 切换统计范围;若范围未变则不做无谓刷新。 */
    private void selectScope(int newScope) {
        if (newScope == scope) {
            updateSelectionUi();
            return;
        }
        scope = newScope;
        updateSelectionUi();
        buildDetail();
    }

    private void updateTabUi() {
        if (!isAdded()) {
            return;
        }
        styleChip(tabExpense, tab == TAB_EXPENSE);
        styleChip(tabIncome, tab == TAB_INCOME);
        styleChip(tabBoth, tab == TAB_BOTH);
    }

    private void styleChip(TextView chip, boolean selected) {
        if (chip == null) {
            return;
        }
        chip.setBackgroundResource(selected
                ? R.drawable.bg_chip_selected : R.drawable.bg_chip_normal);
        chip.setTextColor(requireContext().getColor(
                selected ? R.color.brand_primary : R.color.on_surface_variant));
        chip.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    // ------------------------------------------------------------- 花销与额度

    /** 建立两张卡各自的"今天 / 本周 / 本月"三行视图。 */
    private void buildBudgetRows() {
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int[] kinds = {Budget.KIND_DAY, Budget.KIND_WEEK, Budget.KIND_MONTH};
        for (int i = 0; i < kinds.length; i++) {
            final int kind = kinds[i];
            View row = inflater.inflate(R.layout.item_budget_row, budgetContainer, false);
            ((TextView) row.findViewById(R.id.txt_budget_name)).setText(kindName(kind));
            // 每行右侧都有独立的设置入口
            row.findViewById(R.id.btn_budget_set)
                    .setOnClickListener(v -> openBudgetDialog(kind, false));
            row.setOnClickListener(v -> openBudgetDialog(kind, false));
            budgetContainer.addView(row);
            budgetRows[i] = row;
        }
        for (int i = 0; i < kinds.length; i++) {
            final int kind = kinds[i];
            View row = inflater.inflate(R.layout.item_budget_row, budgetIncomeContainer, false);
            ((TextView) row.findViewById(R.id.txt_budget_name)).setText(kindName(kind));
            ((TextView) row.findViewById(R.id.btn_budget_set)).setText(R.string.budget_goal_set);
            row.findViewById(R.id.btn_budget_set)
                    .setOnClickListener(v -> openBudgetDialog(kind, true));
            row.setOnClickListener(v -> openBudgetDialog(kind, true));
            budgetIncomeContainer.addView(row);
            budgetIncomeRows[i] = row;
        }
    }

    private String kindName(int kind) {
        switch (kind) {
            case Budget.KIND_DAY:
                return getString(R.string.budget_day);
            case Budget.KIND_WEEK:
                return getString(R.string.budget_week);
            default:
                return getString(R.string.budget_month);
        }
    }

    private void openBudgetDialog(int kind, boolean incomeCard) {
        View content = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_budget, null, false);
        EditText editDay = content.findViewById(R.id.edit_budget_day);
        EditText editWeek = content.findViewById(R.id.edit_budget_week);
        EditText editMonth = content.findViewById(R.id.edit_budget_month);
        // 收入倾向卡设的是「目标」而不是「额度」,提示语与标题都要跟着变
        TextView inputHint = content.findViewById(R.id.txt_budget_input_hint);
        if (inputHint != null && incomeCard) {
            inputHint.setText(R.string.budget_goal_hint);
        }

        fillBudgetField(editDay, currentBudgetValue(Budget.KIND_DAY, incomeCard));
        fillBudgetField(editWeek, currentBudgetValue(Budget.KIND_WEEK, incomeCard));
        fillBudgetField(editMonth, currentBudgetValue(Budget.KIND_MONTH, incomeCard));

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(incomeCard ? R.string.budget_goal_dialog_title : R.string.budget_dialog_title)
                .setView(content)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            // 留空即清除该项
            applyBudgetField(editDay, Budget.KIND_DAY, incomeCard);
            applyBudgetField(editWeek, Budget.KIND_WEEK, incomeCard);
            applyBudgetField(editMonth, Budget.KIND_MONTH, incomeCard);
            Ui.toast(requireContext(), getString(incomeCard
                    ? R.string.budget_goal_saved : R.string.budget_saved));
            dialog.dismiss();
            refreshBudgets();
        });

        // 点哪一项就把焦点给它,省得手动点
        EditText focus;
        switch (kind) {
            case Budget.KIND_WEEK:
                focus = editWeek;
                break;
            case Budget.KIND_MONTH:
                focus = editMonth;
                break;
            default:
                focus = editDay;
        }
        focus.requestFocus();
    }

    private double currentBudgetValue(int kind, boolean incomeMode) {
        return incomeMode
                ? Budget.getTarget(requireContext(), kind)
                : Budget.get(requireContext(), kind);
    }

    private void fillBudgetField(EditText field, double value) {
        if (field == null) {
            return;
        }
        field.setText(value > 0 ? trimZeros(value) : "");
    }

    private void applyBudgetField(EditText field, int kind, boolean incomeMode) {
        if (field == null) {
            return;
        }
        String raw = field.getText().toString().trim();
        double value = 0;
        if (!raw.isEmpty()) {
            try {
                value = Double.parseDouble(raw);
            } catch (NumberFormatException ignored) {
                return; // 输入非法时保持原值不变
            }
        }
        if (incomeMode) {
            Budget.setTarget(requireContext(), kind, value);
        } else {
            Budget.set(requireContext(), kind, value);
        }
    }

    private static String trimZeros(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v)) {
            return String.valueOf((long) v);
        }
        return String.valueOf(v);
    }

    /**
     * 两张预算卡的含义随选项卡变化:
     *   支出     → 「支出统计」,只比较花销与额度,收入完全不参与;
     *   收入     → 「收入统计」,只比较总收入与目标,不扣花销;
     *   收支并计 → 「净支出」与「净收入」,两者都按 收入 − 花销 的口径互相抵消;
     *              是否显示由设置里「收支并计统计」的两个开关决定,可以都不显示。
     */
    private void refreshBudgets() {
        boolean showExpense;
        boolean showIncome;
        if (tab == TAB_EXPENSE) {
            showExpense = true;
            showIncome = false;
        } else if (tab == TAB_INCOME) {
            showExpense = false;
            showIncome = true;
        } else {
            showExpense = StatsPrefs.showExpenseInBoth(requireContext());
            showIncome = StatsPrefs.showIncomeInBoth(requireContext());
        }
        boolean both = tab == TAB_BOTH;
        if (txtBudgetTitle != null) {
            txtBudgetTitle.setText(both
                    ? R.string.stats_budget_title_net : R.string.stats_budget_title_expense);
        }
        if (txtBudgetHint != null) {
            txtBudgetHint.setText(both ? R.string.budget_hint_net : R.string.budget_hint);
        }
        if (txtBudgetIncomeTitle != null) {
            txtBudgetIncomeTitle.setText(both
                    ? R.string.stats_net_title : R.string.stats_income_card_title);
        }
        if (txtBudgetIncomeHint != null) {
            txtBudgetIncomeHint.setText(both
                    ? R.string.budget_hint_income : R.string.budget_hint_income_total);
        }
        if (cardBudget != null) {
            cardBudget.setVisibility(showExpense ? View.VISIBLE : View.GONE);
        }
        if (cardBudgetIncome != null) {
            cardBudgetIncome.setVisibility(showIncome ? View.VISIBLE : View.GONE);
        }
        refreshExpenseBudgets();
        refreshIncomeBudgets();
    }

    /**
     * 支出卡:今天 / 本周 / 本月。
     *
     *   支出页   → 比较「花销」与额度;
     *   收支并计 → 比较「净支出 = 花销 − 收入」与额度,收入会抵消一部分花销,
     *              抵消完还有剩就按 0 算,并提示「收入已抵消花销」。
     *
     *   未设额度 → 右侧显示 --,长条整体灰色;
     *   值 ≤ 额度 → 整条绿色,长度 = 值 / 额度;
     *   值 > 额度 → 整条铺满,左侧红色 = 超额 / 额度,百分比显示真实超额比例。
     */
    private void refreshExpenseBudgets() {
        String today = Dates.todayString();
        String[] ranges = {
                today, today,                                  // 今天
                Dates.weekStart(today), Dates.weekEnd(today),   // 本周
                Dates.monthStart(today), Dates.monthEnd(today), // 本月
        };
        int[] kinds = {Budget.KIND_DAY, Budget.KIND_WEEK, Budget.KIND_MONTH};
        int gray = requireContext().getColor(R.color.outline);
        boolean netMode = tab == TAB_BOTH;

        for (int i = 0; i < kinds.length; i++) {
            View row = budgetRows[i];
            if (row == null) {
                continue;
            }
            String from = ranges[i * 2];
            String to = ranges[i * 2 + 1];
            double spent = db.totalRange(from, to);
            double income = netMode ? db.totalIncomeRange(from, to) : 0;
            // 收支并计:收入抵扣花销,抵扣完按 0 计
            double value = netMode ? Math.max(0, spent - income) : spent;

            TextView amount = row.findViewById(R.id.txt_budget_amount);
            TextView status = row.findViewById(R.id.txt_budget_status);
            TextView incomeLine = row.findViewById(R.id.txt_budget_income);
            TextView setButton = row.findViewById(R.id.btn_budget_set);
            if (amount == null) {
                continue;
            }
            if (setButton != null) {
                setButton.setText(R.string.budget_set);
            }
            // 支出页不显示收入行;收支并计时补一行「花销 X · 收入 Y」说明抵扣依据
            if (incomeLine != null) {
                if (netMode) {
                    incomeLine.setVisibility(View.VISIBLE);
                    incomeLine.setText(getString(R.string.expense_card_line,
                            Dates.moneyShort(spent), Dates.moneyShort(income)));
                } else {
                    incomeLine.setVisibility(View.GONE);
                }
            }

            double limit = Budget.get(requireContext(), kinds[i]);
            LinearProgressIndicator green = row.findViewById(R.id.progress_budget_green);
            LinearProgressIndicator red = row.findViewById(R.id.progress_budget_red);
            showProgressBar(row);

            if (limit <= 0) {
                // 未设额度:一条灰条,数字显示 --
                amount.setText(getString(R.string.budget_amount,
                        Dates.moneyShort(value), getString(R.string.budget_no_limit)));
                if (status != null) {
                    status.setText("");
                }
                if (green != null) {
                    green.setIndicatorColor(gray);
                    green.setProgressCompat(100, false);
                }
                if (red != null) {
                    red.setVisibility(View.GONE);
                }
                continue;
            }

            amount.setText(getString(R.string.budget_amount,
                    Dates.moneyShort(value), Dates.moneyShort(limit)));

            if (green != null) {
                green.setIndicatorColor(requireContext().getColor(R.color.brand_primary));
            }

            if (netMode && value <= 0 && spent > 0) {
                // 收入把花销全抵掉了
                if (green != null) {
                    green.setProgressCompat(0, false);
                }
                if (red != null) {
                    red.setVisibility(View.GONE);
                }
                if (status != null) {
                    status.setText(R.string.budget_covered);
                    status.setTextColor(requireContext().getColor(R.color.income_green));
                }
                continue;
            }

            if (value <= limit) {
                // 额度内:整条绿色,长度按占额度的比例
                int filled = (int) Math.round(value / limit * 100);
                if (green != null) {
                    green.setProgressCompat(Math.min(100, filled), false);
                }
                if (red != null) {
                    red.setVisibility(View.GONE);
                }
                if (status != null) {
                    status.setText(R.string.budget_ok);
                    status.setTextColor(requireContext().getColor(R.color.on_surface_variant));
                }
            } else {
                // 超额:整条铺满。红色 = 超额占额度的比例,其余为绿色。
                // 条长封顶 100%,但文字里的百分比显示真实比例(可以超过 100%)。
                double overRatio = (value - limit) / limit;
                int overPercent = (int) Math.round(overRatio * 100);
                int redBarPercent = Math.min(100, overPercent);
                if (green != null) {
                    green.setProgressCompat(100, false);
                }
                if (red != null) {
                    red.setProgressCompat(redBarPercent, false);
                    red.setVisibility(View.VISIBLE);
                }
                if (status != null) {
                    status.setText(getString(R.string.budget_over,
                            Dates.moneyShort(value - limit), overPercent));
                    status.setTextColor(requireContext().getColor(R.color.amount_negative));
                }
            }
        }
    }

    /**
     * 收入卡:今天 / 本周 / 本月。
     *
     *   收入页   → 「收入统计」,只比较总收入与目标,不扣花销;
     *   收支并计 → 「净收入 = 收入 − 花销」与目标,花销会抵消一部分收入。
     *
     *   未设目标 → 右侧显示 --,长条整体灰色;
     *   目标内 → 黄色段 = 值 / 目标(从最左端开始),提示距目标还差多少;
     *   达/超目标 → 整条从最左端铺满绿色,提示超出多少。
     */
    private void refreshIncomeBudgets() {
        String today = Dates.todayString();
        String[] ranges = {
                today, today,                                  // 今天
                Dates.weekStart(today), Dates.weekEnd(today),   // 本周
                Dates.monthStart(today), Dates.monthEnd(today), // 本月
        };
        int[] kinds = {Budget.KIND_DAY, Budget.KIND_WEEK, Budget.KIND_MONTH};
        boolean netMode = tab == TAB_BOTH;

        for (int i = 0; i < kinds.length; i++) {
            View row = budgetIncomeRows[i];
            if (row == null) {
                continue;
            }
            String from = ranges[i * 2];
            String to = ranges[i * 2 + 1];
            double income = db.totalIncomeRange(from, to);
            double spent = netMode ? db.totalRange(from, to) : 0;
            // 收入页看总收入;收支并计看净收入(扣掉花销)
            double value = netMode ? income - spent : income;
            double target = Budget.getTarget(requireContext(), kinds[i]);

            TextView amount = row.findViewById(R.id.txt_budget_amount);
            TextView status = row.findViewById(R.id.txt_budget_status);
            TextView extraLine = row.findViewById(R.id.txt_budget_income);
            TextView setButton = row.findViewById(R.id.btn_budget_set);
            if (amount == null) {
                continue;
            }
            if (setButton != null) {
                setButton.setText(R.string.budget_goal_set);
            }
            if (extraLine != null) {
                if (netMode) {
                    extraLine.setVisibility(View.VISIBLE);
                    extraLine.setText(getString(R.string.net_card_line,
                            Dates.moneyShort(income), Dates.moneyShort(spent)));
                } else {
                    extraLine.setVisibility(View.GONE);
                }
            }

            if (target <= 0) {
                amount.setText(getString(netMode
                                ? R.string.income_net_only : R.string.income_total_only,
                        Dates.moneyShort(value)));
                if (status != null) {
                    status.setText("");
                }
                showSplitBar(row, 0, 0);
                continue;
            }

            amount.setText(getString(netMode
                            ? R.string.income_net_line : R.string.income_total_line,
                    Dates.moneyShort(value), Dates.moneyShort(target)));
            if (value <= 0) {
                // 还没赚到(净)收入:整条灰色,提示还差多少
                showSplitBar(row, 0, 0);
                if (status != null) {
                    status.setText(getString(R.string.budget_goal_pending,
                            Dates.moneyShort(target - value)));
                    status.setTextColor(requireContext().getColor(R.color.on_surface_variant));
                }
            } else if (value < target) {
                // 目标内:黄色段 = 值 / 目标,剩下的部分是底色
                showSplitBar(row, value / target, 0);
                if (status != null) {
                    status.setText(getString(R.string.budget_goal_pending,
                            Dates.moneyShort(target - value)));
                    status.setTextColor(requireContext().getColor(R.color.on_surface_variant));
                }
            } else {
                // 已经达到或超过目标:整条从最左端铺满绿色,不再留黄段
                showSplitBar(row, 0, 1);
                if (status != null) {
                    status.setText(getString(R.string.budget_goal_reached,
                            Dates.moneyShort(value - target)));
                    status.setTextColor(requireContext().getColor(R.color.income_green));
                }
            }
        }
    }

    /** 显示"绿打底 + 红覆盖"的进度条(花销与预算)。 */
    private void showProgressBar(View row) {
        View split = row.findViewById(R.id.bar_split);
        if (split != null) {
            split.setVisibility(View.GONE);
        }
        View green = row.findViewById(R.id.progress_budget_green);
        if (green != null) {
            green.setVisibility(View.VISIBLE);
        }
    }

    /**
     * 显示黄 / 绿两段长条(收入倾向)。
     * 红色段占用剩余宽度,底色即"未达部分"。
     */
    private void showSplitBar(View row, double yellowRatio, double greenRatio) {
        View green = row.findViewById(R.id.progress_budget_green);
        View red = row.findViewById(R.id.progress_budget_red);
        LinearLayout split = row.findViewById(R.id.bar_split);
        if (split == null) {
            return;
        }
        if (green != null) {
            green.setVisibility(View.GONE);
        }
        if (red != null) {
            red.setVisibility(View.GONE);
        }
        split.setVisibility(View.VISIBLE);

        int yellow = (int) Math.round(clamp01(yellowRatio) * 100);
        int greenPart = (int) Math.round(clamp01(greenRatio) * 100);
        if (yellow + greenPart > 100) {
            greenPart = 100 - yellow;
        }
        int rest = 100 - yellow - greenPart;
        setBarWeight(row.findViewById(R.id.bar_yellow), yellow);
        setBarWeight(row.findViewById(R.id.bar_green), greenPart);
        setBarWeight(row.findViewById(R.id.bar_rest), rest);
    }

    private static double clamp01(double v) {
        if (v < 0) {
            return 0;
        }
        return v > 1 ? 1 : v;
    }

    private void setBarWeight(View view, int weight) {
        if (view == null) {
            return;
        }
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) view.getLayoutParams();
        lp.width = 0;
        lp.weight = weight;
        view.setLayoutParams(lp);
        view.setVisibility(weight > 0 ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onResume() {
        super.onResume();
        Ui.applyBackground(requireContext(), bgImage, bgScrim, BgManager.KEY_STATS);
        if (db != null) {
            refresh();
        }
        applyCardAlpha();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded()) {
            Ui.applyBackground(requireContext(), bgImage, bgScrim, BgManager.KEY_STATS);
            refresh();
            applyCardAlpha();
        }
    }

    /** 仅重新套用背景(透明度调整时用),不重算数据。 */
    public void applyBackgroundOnly() {
        if (isAdded() && bgImage != null && bgScrim != null) {
            Ui.applyBackground(requireContext(), bgImage, bgScrim, BgManager.KEY_STATS);
            applyCardAlpha();
        }
    }

    /** 卡片(文本框)透明度:与背景遮罩是两层,需要单独处理。 */
    public void applyCardAlpha() {
        if (!isAdded()) {
            return;
        }
        Ui.applyCardAlpha(requireContext(), cardMonth, cardWeek, cardToday, cardDetail,
                cardBudget, cardBudgetIncome);
    }

    public void refresh() {
        String today = Dates.todayString();
        String monthFrom = Dates.monthStart(today);
        String monthTo = Dates.monthEnd(today);
        String weekFrom = Dates.weekStart(today);
        String weekTo = Dates.weekEnd(today);

        boolean incomeTab = tab == TAB_INCOME;

        double monthValue = incomeTab
                ? db.totalIncomeRange(monthFrom, monthTo) : db.totalRange(monthFrom, monthTo);
        double weekValue = incomeTab
                ? db.totalIncomeRange(weekFrom, weekTo) : db.totalRange(weekFrom, weekTo);
        double todayValue = incomeTab
                ? db.totalIncomeOfDay(today) : db.totalOfDay(today);

        txtMonthTotal.setText(Dates.moneyShort(monthValue));
        txtWeekTotal.setText(Dates.moneyShort(weekValue));
        txtTodayTotal.setText(Dates.moneyShort(todayValue));
        txtMonthRange.setText(String.format("%d年%d月", Dates.yearOf(today), Dates.monthOf(today)));

        updateTabUi();
        updateCardLabels();

        if (tab == TAB_BOTH) {
            setSubLine(txtSubToday, db.totalIncomeOfDay(today));
            setSubLine(txtSubWeek, db.totalIncomeRange(weekFrom, weekTo));
            setSubLine(txtSubMonth, db.totalIncomeRange(monthFrom, monthTo));
        } else {
            hideSubLine(txtSubToday);
            hideSubLine(txtSubWeek);
            hideSubLine(txtSubMonth);
        }

        refreshPendingBanner();
        updateSelectionUi();
        buildDetail();
        refreshBudgets();
    }

    private void updateCardLabels() {
        boolean incomeTab = tab == TAB_INCOME;
        txtLabelToday.setText(incomeTab ? R.string.stats_today_income : R.string.stats_today);
        txtLabelWeek.setText(incomeTab ? R.string.stats_week_income : R.string.stats_week);
        txtLabelMonth.setText(incomeTab ? R.string.stats_month_income : R.string.stats_month);
    }

    private void setSubLine(TextView view, double income) {
        if (view == null) {
            return;
        }
        view.setText(getString(R.string.stats_income_of_both, Dates.moneyShort(income)));
        view.setVisibility(View.VISIBLE);
    }

    private void hideSubLine(TextView view) {
        if (view != null) {
            view.setVisibility(View.GONE);
        }
    }

    /** 有未记录账单时,在页面顶部给出提示。 */
    private void refreshPendingBanner() {
        if (txtPendingBanner == null) {
            return;
        }
        int count = db.countPending();
        if (count > 0) {
            txtPendingBanner.setText(getString(R.string.pending_stats_banner, count));
            txtPendingBanner.setVisibility(View.VISIBLE);
        } else {
            txtPendingBanner.setVisibility(View.GONE);
        }
    }

    /** 高亮当前选中的范围卡片。 */
    private void updateSelectionUi() {
        if (!isAdded()) {
            return;
        }
        styleCard(cardMonth, scope == SCOPE_MONTH);
        styleCard(cardWeek, scope == SCOPE_WEEK);
        styleCard(cardToday, scope == SCOPE_TODAY);
    }

    private void styleCard(MaterialCardView card, boolean selected) {
        if (card == null) {
            return;
        }
        if (selected) {
            card.setCardBackgroundColor(requireContext().getColor(R.color.brand_primary_container));
            card.setStrokeColor(requireContext().getColor(R.color.brand_primary));
            card.setStrokeWidth(Math.round(1.5f * getResources().getDisplayMetrics().density));
        } else {
            card.setCardBackgroundColor(android.graphics.Color.TRANSPARENT);
            card.setStrokeColor(requireContext().getColor(R.color.outline));
            card.setStrokeWidth(Math.round(1f * getResources().getDisplayMetrics().density));
        }
    }

    private String shortOf(String date) {
        return String.format("%d月%d日", Dates.monthOf(date), Dates.dayOfMonth(date));
    }

    /** 当前范围对应的日期区间与文案。 */
    private String[] currentRange() {
        String today = Dates.todayString();
        switch (scope) {
            case SCOPE_WEEK:
                String from = Dates.weekStart(today);
                String to = Dates.weekEnd(today);
                return new String[]{from, to, getString(R.string.stats_scope_week,
                        shortOf(from) + " ~ " + shortOf(to))};
            case SCOPE_TODAY:
                return new String[]{today, today, getString(R.string.stats_scope_today,
                        shortOf(today))};
            default:
                String mFrom = Dates.monthStart(today);
                String mTo = Dates.monthEnd(today);
                return new String[]{mFrom, mTo, getString(R.string.stats_scope_month,
                        Dates.yearOf(today) + "年" + Dates.monthOf(today) + "月")};
        }
    }

    // ------------------------------------------------------------------ 明细

    private void buildDetail() {
        String[] range = currentRange();
        boolean incomeTab = tab == TAB_INCOME;

        txtDetailTitle.setText(incomeTab ? R.string.stats_income_title : R.string.stats_detail);
        // 标题已经是「收入明细」了,副标题只写统计范围,不要在重复一遍
        txtDetailScope.setText(range[2]);

        if (incomeTab) {
            // 收入:直接把明细列出来,不需要点查询
            detailContainer.setVisibility(View.GONE);
            buildIncomeDetail(range[0], range[1]);
            return;
        }

        incomeBillsContainer.setVisibility(View.GONE);
        detailContainer.setVisibility(View.VISIBLE);
        buildCategoryDetail(range[0], range[1]);
    }

    private void buildCategoryDetail(String from, String to) {
        detailContainer.removeAllViews();
        if (txtDetailEmpty != null) {
            txtDetailEmpty.setText(R.string.stats_no_data);
        }
        Map<String, Double> totals = db.totalsByCategory(from, to);

        double sum = 0;
        for (Double v : totals.values()) {
            sum += v;
        }

        if (sum <= 0) {
            txtDetailEmpty.setVisibility(View.VISIBLE);
            hideIncomeSummary();
            return;
        }
        txtDetailEmpty.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Map.Entry<String, Double> entry : totals.entrySet()) {
            View row = inflater.inflate(R.layout.item_stat_detail, detailContainer, false);
            double value = entry.getValue();
            int percent = (int) Math.round(value * 100 / sum);

            ((TextView) row.findViewById(R.id.txt_name)).setText(Category.labelOf(entry.getKey()));
            ((TextView) row.findViewById(R.id.txt_amount)).setText(Dates.moneyShort(value));
            ((TextView) row.findViewById(R.id.txt_percent)).setText(percent + "%");

            // 查询:查看该分类在当前统计范围内的逐笔明细
            final String categoryId = entry.getKey();
            final String rangeText = txtDetailScope.getText().toString();
            row.findViewById(R.id.btn_query).setOnClickListener(
                    v -> showBillsDialog(categoryId, from, to, rangeText));

            LinearProgressIndicator bar = row.findViewById(R.id.progress);
            bar.setProgressCompat(percent, false);
            bar.setIndicatorColor(requireContext().getColor(
                    value > 0 ? R.color.brand_primary : R.color.outline));

            detailContainer.addView(row);
        }

        // 收支并计:在分类占比下面单开一行收入
        if (tab == TAB_BOTH) {
            double income = db.totalIncomeRange(from, to);
            double base = sum + income;
            int share = base > 0 ? (int) Math.round(income * 100 / base) : 0;
            txtIncomeSummary.setText(getString(R.string.stats_income_of_both,
                    Dates.moneyShort(income))
                    + " · " + getString(R.string.stats_income_share, share));
            txtIncomeSummary.setVisibility(View.VISIBLE);
        } else {
            hideIncomeSummary();
        }
    }

    /** 收入明细直接列出来(不需要点查询)。 */
    private void buildIncomeDetail(String from, String to) {
        List<Expense> bills = db.listIncomeRange(from, to);
        incomeBillsContainer.removeAllViews();

        double total = 0;
        for (Expense e : bills) {
            total += e.amount;
        }

        if (bills.isEmpty()) {
            hideIncomeSummary();
            txtDetailEmpty.setText(R.string.stats_income_empty);
            txtDetailEmpty.setVisibility(View.VISIBLE);
            incomeBillsContainer.setVisibility(View.GONE);
            return;
        }

        txtDetailEmpty.setVisibility(View.GONE);
        txtIncomeSummary.setText(getString(R.string.bills_summary, bills.size(), Dates.money(total)));
        txtIncomeSummary.setVisibility(View.VISIBLE);

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Expense e : bills) {
            View row = inflater.inflate(R.layout.item_bill_line, incomeBillsContainer, false);
            ((TextView) row.findViewById(R.id.txt_bill_date)).setText(Dates.prettyDate(e.date));
            ((TextView) row.findViewById(R.id.txt_bill_amount)).setText(Dates.money(e.amount));

            TextView note = row.findViewById(R.id.txt_bill_note);
            if (e.note == null || e.note.trim().isEmpty()) {
                note.setText(R.string.bills_no_note);
                note.setTextColor(requireContext().getColor(R.color.text_faded));
            } else {
                note.setText(e.note);
            }
            incomeBillsContainer.addView(row);
        }
        incomeBillsContainer.setVisibility(View.VISIBLE);
    }

    private void hideIncomeSummary() {
        if (txtIncomeSummary != null) {
            txtIncomeSummary.setVisibility(View.GONE);
        }
    }

    /**
     * 查看某个分类在指定区间内的逐笔明细(日期 / 单次花销 / 备注)。
     *
     * 区间直接沿用统计页当前选中的范围(本月 / 本周 / 今日),
     * 这样"查询"看到的数字和上面那条占比是同一份数据。
     */
    private void showBillsDialog(String categoryId, String from, String to, String rangeText) {
        List<Expense> bills = db.listRangeOfCategory(from, to, categoryId);

        View content = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_bills, null, false);
        TextView summary = content.findViewById(R.id.txt_bills_summary);
        LinearLayout container = content.findViewById(R.id.bills_container);
        ScrollView scroll = content.findViewById(R.id.bills_scroll);
        TextView empty = content.findViewById(R.id.txt_bills_empty);

        double total = 0;
        for (Expense e : bills) {
            total += e.amount;
        }
        summary.setText(getString(R.string.bills_summary, bills.size(), Dates.money(total)));

        if (bills.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            scroll.setVisibility(View.GONE);
        } else {
            empty.setVisibility(View.GONE);
            scroll.setVisibility(View.VISIBLE);

            LayoutInflater inflater = LayoutInflater.from(requireContext());
            for (Expense e : bills) {
                View row = inflater.inflate(R.layout.item_bill_line, container, false);
                ((TextView) row.findViewById(R.id.txt_bill_date))
                        .setText(Dates.prettyDate(e.date));
                ((TextView) row.findViewById(R.id.txt_bill_amount))
                        .setText(Dates.money(e.amount));

                TextView note = row.findViewById(R.id.txt_bill_note);
                if (e.note == null || e.note.trim().isEmpty()) {
                    note.setText(R.string.bills_no_note);
                    note.setTextColor(requireContext().getColor(R.color.text_faded));
                } else {
                    note.setText(e.note);
                }
                container.addView(row);
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.bills_title,
                        Category.labelOf(categoryId), rangeText))
                .setView(content)
                .setPositiveButton(R.string.close, null)
                .create();
        dialog.show();

        // 列表太长时限制高度,避免对话框超出屏幕
        if (!bills.isEmpty()) {
            dialog.setOnShowListener(d -> scroll.post(() -> {
                int width = scroll.getWidth();
                if (width <= 0) {
                    return;
                }
                container.measure(
                        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                int maxPx = Math.round(
                        getResources().getDisplayMetrics().heightPixels * 0.5f);
                if (container.getMeasuredHeight() > maxPx) {
                    ViewGroup.LayoutParams lp = scroll.getLayoutParams();
                    lp.height = maxPx;
                    scroll.setLayoutParams(lp);
                }
            }));
        }
    }
}
