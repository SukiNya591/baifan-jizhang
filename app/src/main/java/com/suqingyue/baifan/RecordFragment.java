package com.suqingyue.baifan;

import android.app.DatePickerDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * 记账页。
 * 最上方日期行(无记录的日子颜色减淡),点日期切换、点按钮开日历;
 * 下方统计当日消费;再下面是五个分类卡片,每条消费都带自由备注。
 */
public class RecordFragment extends Fragment {

    /** 首次构建时,选中日期左右各保留的天数(约两个月,滚动时会自动继续扩展) */
    private static final int INITIAL_BEFORE = 60;
    private static final int INITIAL_AFTER = 60;
    /** 滑到边缘附近时,每次追加的天数 */
    private static final int EXTEND_DAYS = 30;
    /** 距边缘多少像素内触发追加 */
    private static final int EDGE_TRIGGER_PX = 400;
    /** 左侧最多堆积多少额外天数;超过就重建,避免视图过多 */
    private static final int LEAD_DAY_LIMIT = 360;
    /** 数据前的占位格数量:把选中日期推到第三个可见位置 */
    private static final int LEAD_SLOTS = 2;

    /** 当前列表相对选中日期覆盖的天数范围 */
    private int leadDays = INITIAL_BEFORE;
    private int trailDays = INITIAL_AFTER;
    /** 左侧额外追加的天数,用于判断是否需要重建 */
    private int extraLeadDays;
    private String builtDate;
    /** 上次构建日期行时"今天"是哪一天,用于跨天检测 */
    private String builtToday;
    /** 上次对齐后滚动条应有的位置,用于回到页面时判断是否需要复位 */
    private int expectedScrollX = -1;
    private boolean alignGuard;

    private ImageView bgImage;
    private View bgScrim;
    private TextView txtSelected;
    private TextView txtToday;
    private TextView txtDayTotal;
    private TextView txtDaySummary;
    private TextView btnModeExpense;
    private TextView btnModeIncome;
    private LinearLayout incomeContainer;
    private View btnIncomeAdd;
    private ViewGroup categoryContainer;
    private DateScrollView dateScroll;
    private LinearLayout dateRow;
    private View daySummaryCard;
    private View dayNoteCard;
    private EditText dayNoteView;
    private View pendingCard;
    private TextView txtPendingTotal;
    private LinearLayout pendingContainer;

    private String selectedDate;
    private Db db;
    private final List<CategorySection> sections = new ArrayList<>();
    private boolean noteSaving = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_record, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        db = Db.get(requireContext());
        selectedDate = Dates.todayString();

        bgImage = view.findViewById(R.id.bg_image);
        bgScrim = view.findViewById(R.id.bg_scrim);
        txtSelected = view.findViewById(R.id.txt_selected);
        txtToday = view.findViewById(R.id.txt_today);
        txtDayTotal = view.findViewById(R.id.txt_day_total);
        txtDaySummary = view.findViewById(R.id.txt_day_summary);
        btnModeExpense = view.findViewById(R.id.btn_mode_expense);
        btnModeIncome = view.findViewById(R.id.btn_mode_income);
        incomeContainer = view.findViewById(R.id.income_container);
        btnIncomeAdd = view.findViewById(R.id.btn_income_add);
        categoryContainer = view.findViewById(R.id.category_container);
        btnModeExpense.setOnClickListener(v -> switchMode(Budget.MODE_EXPENSE));
        btnModeIncome.setOnClickListener(v -> switchMode(Budget.MODE_INCOME));
        btnIncomeAdd.setOnClickListener(v -> openIncomeDialog(null));
        dateScroll = view.findViewById(R.id.date_scroll);
        dateRow = view.findViewById(R.id.date_row);
        daySummaryCard = view.findViewById(R.id.card_day_summary);
        dayNoteCard = view.findViewById(R.id.card_day_note);
        pendingCard = view.findViewById(R.id.card_pending);
        txtPendingTotal = view.findViewById(R.id.txt_pending_total);
        pendingContainer = view.findViewById(R.id.pending_container);
        view.findViewById(R.id.btn_pending_add).setOnClickListener(v -> openPendingDialog(null));
        // 不恢复上次滚动位置:每次进来都由 alignSelectedToThirdSlotNow 定位
        dateScroll.setSaveEnabled(false);
        dateScroll.setOnScrollChangeListener(
                (v, scrollX, scrollY, oldScrollX, oldScrollY) -> maybeExtendRange());

        view.findViewById(R.id.btn_calendar).setOnClickListener(v -> openCalendar());
        view.findViewById(R.id.btn_today).setOnClickListener(v -> backToToday());

        setupDayNote(view);

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Category cat : Category.all()) {
            CategorySection section = new CategorySection(cat, inflater, categoryContainer);
            sections.add(section);
        }

        refreshAll();
    }

    @Override
    public void onResume() {
        super.onResume();
        Ui.applyBackground(requireContext(), bgImage, bgScrim, BgManager.KEY_RECORD);
        if (db != null) {
            refreshAll();
        }
        applyCardAlpha();
    }

    /**
     * 从其它标签页切回记账页时触发。
     *
     * 标签页之间用的是 hide/show,切回来不会走 onResume,日期行因此不会重建,
     * 于是出现"切回记账页时上面看不到今天"的现象。这里补齐同样的刷新。
     */
    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded() && db != null) {
            refreshAll();
            applyCardAlpha();
        }
    }

    private void setupDayNote(View root) {
        EditText note = root.findViewById(R.id.edit_day_note);
        note.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (noteSaving || selectedDate == null) {
                    return;
                }
                db.setDayNote(selectedDate, s.toString());
                maybeAutoSave();
            }
        });
        this.dayNoteView = note;
    }

    // ------------------------------------------------------------------ 刷新

    private void selectDate(String date) {
        selectedDate = date;
        refreshAll();
    }

    /**
     * 回到今天。
     *
     * 这里不只是把选中日期改成今天,还会重建整个日期行 —— 因为滑动时列表
     * 会不断向两侧扩展,直接按坐标去找"今天那一格"既麻烦又容易受扩展状态影响;
     * 重建后范围重新按今天铺开,今天必然落在第三个格子,滑动位置也随之复位。
     */
    private void backToToday() {
        String today = Dates.todayString();
        boolean alreadyThere = today.equals(selectedDate);
        selectedDate = today;
        refreshAll(); // 内部会调用 buildDateRow(),范围与滚动位置一并复位
        // 给出明确反馈:既让用户知道指令已生效,也便于区分"按钮没响应"和"日期行没复位"
        Ui.toast(requireContext(), getString(
                alreadyThere ? R.string.already_today : R.string.back_to_today_done));
    }

    /** 仅重新套用背景(透明度调整时用),不动日期行、不重置滑动位置。 */
    public void applyBackgroundOnly() {
        if (isAdded() && bgImage != null && bgScrim != null) {
            Ui.applyBackground(requireContext(), bgImage, bgScrim, BgManager.KEY_RECORD);
            applyCardAlpha();
        }
    }

    /**
     * 按用户设置给页面上的卡片(文本框)设置不透明度。
     * 卡片是独立于背景遮罩的一层,所以要单独处理,否则背景透了卡片还是实心白。
     */
    public void applyCardAlpha() {
        if (!isAdded()) {
            return;
        }
        // 注意:不要对日期格子做透明度处理。日期格子的"选中底色"和普通底色
        // 共用同一个 Drawable 常量状态,一旦对它 setAlpha,选中高亮就再也不会
        // 出现(点日期看起来毫无反应)。它们本来就是小方块,保持实心即可。
        List<View> cards = new ArrayList<>();
        for (CategorySection s : sections) {
            cards.add(s.card);
        }
        if (daySummaryCard != null) {
            cards.add(daySummaryCard);
        }
        if (dayNoteCard != null) {
            cards.add(dayNoteCard);
        }
        if (pendingCard != null) {
            cards.add(pendingCard);
        }
        Ui.applyCardAlpha(requireContext(), cards.toArray(new View[0]));
    }

    public void refreshAll() {
        if (dayNoteView != null) {
            noteSaving = true;
            dayNoteView.setText(db.getDayNote(selectedDate));
            noteSaving = false;
        }

        txtSelected.setText(isToday() ? "今天" : Dates.prettyDate(selectedDate));
        txtToday.setText(isToday() ? getString(R.string.today_hint)
                : getString(R.string.other_day_hint));

        // 必须先把各分类的金额按当前选中日期重新读一遍,
        // 再生成下面那行灰字汇总 —— 否则灰字用的是上一个日期的分类金额,
        // 会出现"灰字和下面的记录对不上"。
        boolean incomeMode = isIncomeMode();
        updateModeChips(incomeMode);
        // 收入模式下,除了当日备注,分类卡片与未记录账单都不显示
        categoryContainer.setVisibility(incomeMode ? View.GONE : View.VISIBLE);
        pendingCard.setVisibility(incomeMode ? View.GONE : View.VISIBLE);
        incomeContainer.setVisibility(incomeMode ? View.VISIBLE : View.GONE);
        btnIncomeAdd.setVisibility(incomeMode ? View.VISIBLE : View.GONE);

        updateNumbersOnly();

        // 日期行只在必要时重建:选中日期变了、跨天了,或者之前构建时
        // 页面不可见导致滚动位置没落位。否则每次都重建会让用户的滑动白费。
        boolean dateChanged = !selectedDate.equals(builtDate);
        boolean dayRolled = builtToday == null || !builtToday.equals(Dates.todayString());
        if (dateChanged || dayRolled || !isScrollAtExpectedPosition()) {
            buildDateRow();
        } else {
            refreshVisibleLabels();
        }
    }

    private boolean isToday() {
        return selectedDate.equals(Dates.todayString());
    }

    /**
     * 判断日期行是否停在该停的位置。
     *
     * 页面不可见时构建日期行,滚动定位会落空(控件还没布局),
     * 于是切回记账页会看到"今天不在第三格 / 今天没显示出来"。
     * 这里用预期位置与当前位置比对,不一致就重建。
     */
    private boolean isScrollAtExpectedPosition() {
        if (expectedScrollX < 0 || dateScroll == null) {
            return false;
        }
        return Math.abs(dateScroll.getScrollX() - expectedScrollX) <= 2;
    }

    /** 记账数据变化后自动保存到用户指定的文件(未指定则什么都不做)。 */
    private void maybeAutoSave() {
        if (!isAdded() || !AutoSave.hasTarget(requireContext())) {
            return;
        }
        if (!AutoSave.save(requireContext())) {
            // 保存失败:清掉无效目标,并让设置页显示"未保存有效数据"
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).notifyDataChanged();
            }
        }
    }

    private String buildDaySummary() {
        StringBuilder sb = new StringBuilder();
        for (CategorySection s : sections) {
            if (s.total > 0) {
                if (sb.length() > 0) {
                    sb.append(" · ");
                }
                sb.append(s.category.label).append(' ').append(Dates.moneyShort(s.total));
            }
        }
        return sb.length() == 0 ? getString(R.string.no_record_hint) : sb.toString();
    }

    // ------------------------------------------------------------ 支出 / 收入

    /** 当前是否处于"收入"模式(两个页面共用同一份设置)。 */
    private boolean isIncomeMode() {
        return Budget.getMode(requireContext()) == Budget.MODE_INCOME;
    }

    /** 点「今日消费 / 今日收入」切换模式。 */
    private void switchMode(int mode) {
        if (Budget.getMode(requireContext()) == mode) {
            return;
        }
        Budget.setMode(requireContext(), mode);
        refreshAll();
    }

    private void updateModeChips(boolean incomeMode) {
        int brand = requireContext().getColor(R.color.brand_primary);
        int variant = requireContext().getColor(R.color.on_surface_variant);
        btnModeExpense.setBackgroundResource(
                incomeMode ? R.drawable.bg_chip_normal : R.drawable.bg_chip_selected);
        btnModeExpense.setTextColor(incomeMode ? variant : brand);
        btnModeExpense.setTypeface(null, incomeMode ? Typeface.NORMAL : Typeface.BOLD);
        btnModeIncome.setBackgroundResource(
                incomeMode ? R.drawable.bg_chip_selected : R.drawable.bg_chip_normal);
        btnModeIncome.setTextColor(incomeMode ? brand : variant);
        btnModeIncome.setTypeface(null, incomeMode ? Typeface.BOLD : Typeface.NORMAL);
    }

    private String buildIncomeSummary(List<Expense> items) {
        if (items.isEmpty()) {
            return getString(R.string.income_summary_none);
        }
        double total = 0;
        for (Expense e : items) {
            total += e.amount;
        }
        return getString(R.string.income_count, items.size()) + " · " + Dates.moneyShort(total);
    }

    /** 收入模式下列出当天的收入明细,只有行尾的修改/删除按钮可点,整行和金额不响应。 */
    private void buildIncomeRows(List<Expense> items) {
        if (incomeContainer == null) {
            return;
        }
        incomeContainer.removeAllViews();
        if (items.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.income_empty);
            empty.setTextSize(13f);
            empty.setTextColor(requireContext().getColor(R.color.text_faded));
            incomeContainer.addView(empty);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Expense e : items) {
            View row = inflater.inflate(R.layout.item_income_row, incomeContainer, false);
            ((TextView) row.findViewById(R.id.txt_income_amount)).setText(Dates.money(e.amount));
            TextView note = row.findViewById(R.id.txt_income_note);
            // 与未记录账单同理:备注为空用 INVISIBLE 保留弹性占位,不要 GONE
            if (e.note == null || e.note.trim().isEmpty()) {
                note.setText("");
                note.setVisibility(View.INVISIBLE);
            } else {
                note.setText(e.note);
                note.setVisibility(View.VISIBLE);
            }
            View edit = row.findViewById(R.id.btn_income_edit);
            if (edit != null) {
                edit.setOnClickListener(v -> openIncomeDialog(e));
            }
            View delete = row.findViewById(R.id.btn_income_delete);
            if (delete != null) {
                delete.setOnClickListener(v -> confirmDeleteIncome(e));
            }
            incomeContainer.addView(row);
        }
    }

    /** 新增(editing 为 null)或修改一条收入。 */
    private void openIncomeDialog(@Nullable Expense editing) {
        View content = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_income, null, false);
        EditText amount = content.findViewById(R.id.edit_income_amount);
        EditText note = content.findViewById(R.id.edit_income_note);

        if (editing != null) {
            amount.setText(trimZeros(editing.amount));
            amount.setSelection(amount.getText().length());
            note.setText(editing.note == null ? "" : editing.note);
        }

        AlertDialog.Builder b = new AlertDialog.Builder(requireContext())
                .setTitle(editing == null ? R.string.add_income : R.string.edit_income)
                .setView(content)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null);
        if (editing != null) {
            b.setNeutralButton(R.string.delete, (d, w) -> confirmDeleteIncome(editing));
        }

        AlertDialog dialog = b.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = amount.getText().toString().trim();
            if (raw.isEmpty()) {
                amount.setError(getString(R.string.err_amount_empty));
                return;
            }
            double value;
            try {
                value = Double.parseDouble(raw);
            } catch (NumberFormatException ex) {
                amount.setError(getString(R.string.err_amount_invalid));
                return;
            }
            if (value <= 0) {
                amount.setError(getString(R.string.err_amount_zero));
                return;
            }
            String text = note.getText().toString().trim();
            if (editing == null) {
                db.insert(Expense.income(selectedDate, value, text));
            } else {
                editing.amount = value;
                editing.note = text;
                db.update(editing);
            }
            dialog.dismiss();
            Ui.toast(requireContext(), getString(R.string.income_saved));
            updateTotalsOnly();
            notifyStatsChanged();
        });

        if (amount.requestFocus()) {
            dialog.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
    }

    private void confirmDeleteIncome(Expense e) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.delete)
                .setMessage(getString(R.string.confirm_delete_income)
                        + "\n" + Dates.money(e.amount))
                .setPositiveButton(R.string.delete, (d, w) -> {
                    db.delete(e.id);
                    Ui.toast(requireContext(), getString(R.string.deleted));
                    updateTotalsOnly();
                    notifyStatsChanged();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ------------------------------------------------------------ 未记录账单

    /**
     * 刷新"未记录账单"区块。
     *
     * 这一块与选中日期无关,始终显示全部未记录账单,
     * 也不参与任何按日/周/月的统计。
     */
    private void refreshPendingBills() {
        if (pendingContainer == null) {
            return;
        }
        List<PendingBill> bills = db.listPending();

        if (bills.isEmpty()) {
            txtPendingTotal.setText("");
        } else {
            double total = 0;
            for (PendingBill b : bills) {
                total += b.amount;
            }
            txtPendingTotal.setText(getString(R.string.pending_total, Dates.money(total)));
        }

        pendingContainer.removeAllViews();
        if (bills.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.pending_empty);
            empty.setTextSize(13f);
            empty.setTextColor(requireContext().getColor(R.color.text_faded));
            pendingContainer.addView(empty);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (PendingBill b : bills) {
            View row = inflater.inflate(R.layout.item_pending_bill, pendingContainer, false);
            ((TextView) row.findViewById(R.id.txt_pending_amount))
                    .setText(Dates.money(b.amount));
            TextView note = row.findViewById(R.id.txt_pending_note);
            /*
             * 备注为空时用 INVISIBLE，**不能用 GONE**。
             * 这个 TextView 是 layout_weight=1 的弹性占位：它撑开多少，
             * 后面的「计入 / 删除」就被推到多右。GONE 会让它整个退出布局，
             * 弹性空间随之消失，两个按钮就贴到了金额右边（看起来像"跑到左边"）。
             *
             * 已记账列表（ExpenseAdapter）早就踩过这个坑并改成 INVISIBLE，
             * 未记录账单这里漏了 —— 两处行为必须一致，否则同一个页面上
             * 有备注和没备注的行按钮对不齐。
             */
            if (b.note == null || b.note.trim().isEmpty()) {
                note.setText("");
                note.setVisibility(View.INVISIBLE);
            } else {
                note.setText(b.note);
                note.setVisibility(View.VISIBLE);
            }
            row.setOnClickListener(v -> openPendingDialog(b));
            row.findViewById(R.id.btn_pending_convert)
                    .setOnClickListener(v -> openConvertDialog(b));
            row.findViewById(R.id.btn_pending_delete)
                    .setOnClickListener(v -> confirmDeletePending(b));
            pendingContainer.addView(row);
        }
    }

    /**
     * 「计入账单」:把这笔未记录账单转成某天的正式消费记录,并从未记录清单里移除。
     * 日期默认今天,可改;分类可自选。
     */
    private void openConvertDialog(PendingBill bill) {
        View content = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_convert_pending, null, false);
        TextView summary = content.findViewById(R.id.txt_convert_summary);
        TextView dateView = content.findViewById(R.id.txt_convert_date);
        Spinner spinner = content.findViewById(R.id.spinner_convert_category);
        EditText noteEdit = content.findViewById(R.id.edit_convert_note);

        summary.setText(getString(R.string.convert_summary, Dates.money(bill.amount)));
        noteEdit.setText(bill.note == null ? "" : bill.note);

        // 选中日期:默认今天
        final String[] picked = {Dates.todayString()};
        dateView.setText(Dates.prettyDate(picked[0]));

        // 分类下拉
        List<Category> cats = Category.all();
        List<String> labels = new ArrayList<>();
        for (Category c : cats) {
            labels.add(c.label);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);

        content.findViewById(R.id.btn_convert_pick_date).setOnClickListener(v -> {
            Calendar c = Dates.parse(picked[0]);
            new DatePickerDialog(requireContext(), (dp, y, m, d) -> {
                Calendar pickedCal = Calendar.getInstance();
                pickedCal.set(y, m, d);
                picked[0] = Dates.format(pickedCal);
                dateView.setText(Dates.prettyDate(picked[0]));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH),
                    c.get(Calendar.DAY_OF_MONTH)).show();
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.convert_title)
                .setView(content)
                .setPositiveButton(R.string.pending_convert, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int pos = spinner.getSelectedItemPosition();
            if (pos < 0 || pos >= cats.size()) {
                Ui.toast(requireContext(), getString(R.string.convert_failed));
                return;
            }
            Category cat = cats.get(pos);
            String note = noteEdit.getText().toString().trim();
            db.insert(new Expense(picked[0], cat.id, bill.amount, note));
            // 计入后从未记录清单移除,避免重复
            db.deletePending(bill.id);
            dialog.dismiss();
            Ui.toast(requireContext(), getString(R.string.convert_done, Dates.money(bill.amount)));

            // 如果计入的正是当前查看的日期,顺手把页面切过去
            selectedDate = picked[0];
            refreshAll();
            maybeAutoSave();
            notifyStatsChanged();
        });
    }

    /** 新增(edit 为 null)或修改一条未记录账单。 */
    private void openPendingDialog(@Nullable PendingBill edit) {
        View content = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_pending_bill, null, false);
        EditText editAmount = content.findViewById(R.id.edit_pending_amount);
        EditText editNote = content.findViewById(R.id.edit_pending_note);
        if (edit != null) {
            editAmount.setText(Dates.planNumber(edit.amount));
            editNote.setText(edit.note == null ? "" : edit.note);
        }

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(edit == null ? R.string.pending_dialog_add : R.string.pending_dialog_edit)
                .setView(content)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double amount = parseAmount(editAmount.getText().toString());
            if (amount <= 0) {
                Ui.toast(requireContext(), getString(R.string.pending_need_amount));
                return;
            }
            String note = editNote.getText().toString().trim();
            if (edit == null) {
                db.insertPending(amount, note);
                Ui.toast(requireContext(), getString(R.string.pending_saved));
            } else {
                db.updatePending(edit.id, amount, note);
            }
            dialog.dismiss();
            refreshPendingBills();
            maybeAutoSave();
            notifyStatsChanged();
        });
        editAmount.requestFocus();
    }

    private void confirmDeletePending(PendingBill bill) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.pending_title)
                .setMessage(Dates.money(bill.amount)
                        + (bill.note == null || bill.note.isEmpty() ? "" : "  " + bill.note)
                        + "\n\n" + getString(R.string.delete) + "?")
                .setPositiveButton(R.string.delete, (d, w) -> {
                    db.deletePending(bill.id);
                    Ui.toast(requireContext(), getString(R.string.pending_deleted));
                    refreshPendingBills();
                    maybeAutoSave();
                    notifyStatsChanged();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private double parseAmount(String raw) {
        if (raw == null) {
            return 0;
        }
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 让统计页刷新(未记录账单数量变化时,顶部提示要跟着变)。 */
    private void notifyStatsChanged() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).notifyDataChanged();
        }
    }

    /**
     * 重建日期行(选中日期或数据变化时调用)。
     *
     * 列表结构:[选中日期左侧 leadDays 天] → 选中日期 → [右侧 trailDays 天]。
     * 初始左右各留约两个月,滑到边缘时由 maybeExtendRange 自动继续追加,
     * 因此两个方向都能一直滑下去,不必预先算好终点。
     */
    private void buildDateRow() {
        builtDate = selectedDate;
        builtToday = Dates.todayString();
        leadDays = INITIAL_BEFORE;
        trailDays = INITIAL_AFTER;
        extraLeadDays = 0;
        expectedScrollX = -1;

        // 关键:先掐断可能仍在进行的惯性滚动。
        // 松手后的 fling 会在之后继续改变滚动位置,把刚设好的对齐覆盖掉,
        // 表现为"滑动过程中点回到今天没反应"。
        dateScroll.stopPinning();
        dateScroll.setSuppressScroll(true);

        List<String> haveRecords = db.datesWithRecords(
                Dates.shift(selectedDate, -leadDays), Dates.shift(selectedDate, trailDays));

        dateRow.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = -leadDays; i <= trailDays; i++) {
            String date = Dates.shift(selectedDate, i);
            dateRow.addView(createDateCell(inflater, date, date.equals(selectedDate),
                    haveRecords.contains(date)));
        }

        dateScroll.post(this::alignSelectedToThirdSlotNow);
        dateScroll.post(() -> verifyDateOrder("重建"));
    }

    /**
     * 把选中日期放到第三个可见格子。
     *
     * 选中日期在列表中的下标是 leadDays,要让前两个格子露在它左边,
     * 就把滚动位置设为"下标 leadDays - LEAD_SLOTS 那个格子的左边缘"。
     * 直接算坐标而不依赖 scrollToPosition 之类的对齐 API,行为是确定的。
     */
    private void alignSelectedToThirdSlotNow() {
        alignSelectedToThirdSlotNow(0);
    }

    private void alignSelectedToThirdSlotNow(int attempt) {
        int anchor = leadDays - LEAD_SLOTS; // 要停在最左边的那个格子
        if (anchor < 0 || anchor >= dateRow.getChildCount()) {
            return;
        }
        View anchorCell = dateRow.getChildAt(anchor);
        if (anchorCell == null) {
            return;
        }
        alignGuard = true;
        dateScroll.setSuppressScroll(true);
        int target = anchorCell.getLeft();
        expectedScrollX = target;
        // 逐帧锁定 900ms:足以覆盖松手后的惯性以及父类内部尚未清干净的滚动状态,
        // 期间任何滚动都会被压回 target。
        dateScroll.pinScrollTo(target, 900L);

        dateScroll.post(() -> {
            if (dateScroll == null) {
                return;
            }
            if (attempt < 3 && Math.abs(dateScroll.getScrollX() - target) > 2) {
                alignSelectedToThirdSlotNow(attempt + 1);
                return;
            }
            alignGuard = false;
            dateScroll.setSuppressScroll(false);
            // 锁定结束后再核对一次:若期间被别的滚动带走,补钉一次
            dateScroll.postDelayed(() -> {
                if (dateScroll != null && Math.abs(dateScroll.getScrollX() - target) > 2) {
                    dateScroll.pinScrollTo(target, 400L);
                }
            }, 950L);
        });
    }

    // ------------------------------------------------- 滑动到边缘时自动扩展范围

    /** 滚动监听:靠近任一端就追加日期,保证两个方向都能继续滑。 */
    private void maybeExtendRange() {
        if (alignGuard || selectedDate == null || builtDate == null
                || !builtDate.equals(selectedDate)) {
            return;
        }
        if (dateRow.getChildCount() == 0) {
            return;
        }
        View first = dateRow.getChildAt(0);
        if (first == null || first.getWidth() == 0) {
            return;
        }
        int scrollX = dateScroll.getScrollX();
        int contentWidth = first.getWidth() * dateRow.getChildCount();
        int viewport = dateScroll.getWidth();

        if (scrollX < EDGE_TRIGGER_PX) {
            prependDays(EXTEND_DAYS);
        } else if (scrollX + viewport > contentWidth - EDGE_TRIGGER_PX) {
            appendDays(EXTEND_DAYS);
        }
    }

    /** 在左侧追加若干天,并补偿滚动量,避免画面跳动。 */
    private void prependDays(int days) {
        if (days <= 0) {
            return;
        }
        if (extraLeadDays + days > LEAD_DAY_LIMIT) {
            buildDateRow(); // 左侧堆得太多,重建一次保持视图数量可控
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        // 记录"插入前左边缘显示的日期":插入后把它滚回左边缘即可,
        // 这样无论插入多少格、宽度是否完全均匀,视觉上都不会跳动。
        final String edgeDate = dateAtScreenLeft();

        // 递增插入,保证日期严格从小到大:
        // 每天插到最前面,先插入的会被后插入的顶到右边,
        // 于是最终顺序是 [最远] … [较近] [原有内容],天然递增。
        // (反向遍历会把最远的日期留在下标 0,导致"左边日期比右边大")
        for (int i = 1; i <= days; i++) {
            String date = Dates.shift(selectedDate, -(leadDays + i));
            View cell = createDateCell(inflater, date, false, hasRecordOn(date));
            dateRow.addView(cell, 0);
        }
        leadDays += days;
        extraLeadDays += days;

        // 左侧新增了格子,滚动位置必须同步右移同样的距离,否则画面会跳。
        // 新加入的视图此时尚未布局(getLeft() 还是 0),
        // 所以要等布局完成后再按"那个日期现在的位置"来定位。
        dateScroll.post(() -> {
            if (dateScroll == null || edgeDate == null) {
                return;
            }
            for (int i = 0; i < dateRow.getChildCount(); i++) {
                View cell = dateRow.getChildAt(i);
                if (edgeDate.equals(cell.getTag())) {
                    dateScroll.pinScrollTo(cell.getLeft(), 200L);
                    verifyDateOrder("左扩展");
                    return;
                }
            }
            verifyDateOrder("左扩展");
        });
    }

    /** 当前屏幕上最左边那个日期格子的日期;取不到时返回 null。 */
    private String dateAtScreenLeft() {
        if (dateRow == null) {
            return null;
        }
        int scrollX = dateScroll.getScrollX();
        for (int i = 0; i < dateRow.getChildCount(); i++) {
            View cell = dateRow.getChildAt(i);
            if (cell.getRight() > scrollX) {
                Object tagValue = cell.getTag();
                return tagValue instanceof String ? (String) tagValue : null;
            }
        }
        return null;
    }

    /** 在右侧追加若干天。右侧变长不影响当前可见位置,无需补偿。 */
    private void appendDays(int days) {
        if (days <= 0) {
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = trailDays + 1; i <= trailDays + days; i++) {
            String date = Dates.shift(selectedDate, i);
            dateRow.addView(createDateCell(inflater, date, false, hasRecordOn(date)));
        }
        trailDays += days;
        refreshVisibleLabels();
        verifyDateOrder("右扩展");
    }

    /**
     * 自检:日期行的日期必须严格递增,且"今天"必须恰好出现一次。
     *
     * 这是用户报告的"日期倒着来 / 找不到今天"的直接判据,
     * 只记录日志,不改变行为。
     */
    private void verifyDateOrder(String where) {
        if (dateRow == null) {
            return;
        }
        int count = dateRow.getChildCount();
        String prev = null;
        int todayCount = 0;
        String today = Dates.todayString();
        for (int i = 0; i < count; i++) {
            Object tagValue = dateRow.getChildAt(i).getTag();
            if (!(tagValue instanceof String)) {
                continue;
            }
            String date = (String) tagValue;
            if (date.equals(today)) {
                todayCount++;
            }
            if (prev != null && date.compareTo(prev) <= 0) {
                android.util.Log.e("BaifanDate", where + " 日期顺序异常: "
                        + prev + " → " + date + " (下标 " + (i - 1) + "," + i + ")");
                return;
            }
            prev = date;
        }
        if (count > 0 && todayCount != 1) {
            android.util.Log.e("BaifanDate", where + " 今天的格子数量异常: " + todayCount
                    + " (共 " + count + " 格)");
        }
    }

    private boolean hasRecordOn(String date) {
        return db.totalOfDay(date) > 0;
    }

    /**
     * 已存在的格子可能还带着"今天"的字样(跨天以后就过期了),
     * 这里只做一次轻量的文案校正,不重建列表。
     */
    private void refreshVisibleLabels() {
        String today = Dates.todayString();
        for (int i = 0; i < dateRow.getChildCount(); i++) {
            View cell = dateRow.getChildAt(i);
            Object tagValue = cell.getTag();
            if (!(tagValue instanceof String)) {
                continue;
            }
            String date = (String) tagValue;
            boolean isToday = date.equals(today);
            TextView weekday = cell.findViewById(R.id.txt_weekday);
            if (isToday && !"今天".equals(weekday.getText().toString())) {
                weekday.setText("今天");
            } else if (!isToday && "今天".equals(weekday.getText().toString())) {
                weekday.setText(Dates.weekdayCn(date));
            }
        }
    }

    private View createDateCell(LayoutInflater inflater, String date, boolean selected,
                                boolean hasRecord) {
        View cell = inflater.inflate(R.layout.item_date, dateRow, false);
        cell.setTag(date);
        TextView weekday = cell.findViewById(R.id.txt_weekday);
        TextView day = cell.findViewById(R.id.txt_day);
        View dot = cell.findViewById(R.id.dot);
        MaterialCardView card = cell.findViewById(R.id.date_card);

        boolean isToday = date.equals(Dates.todayString());
        int color = requireContext().getColor(R.color.on_surface);
        int faded = requireContext().getColor(R.color.text_faded);

        weekday.setText(isToday ? "今天" : Dates.weekdayCn(date));
        day.setText(String.valueOf(Dates.dayOfMonth(date)));

        // 没有消费记录的日子:日期颜色减淡、圆点隐藏
        day.setTextColor(hasRecord ? color : faded);
        weekday.setTextColor(hasRecord
                ? requireContext().getColor(R.color.on_surface_variant) : faded);
        dot.setVisibility(hasRecord ? View.VISIBLE : View.INVISIBLE);

        if (selected) {
            card.setCardBackgroundColor(requireContext().getColor(R.color.brand_primary_container));
            card.setStrokeWidth(0);
            day.setTextColor(requireContext().getColor(R.color.brand_on_primary_container));
        } else {
            card.setCardBackgroundColor(isToday
                    ? requireContext().getColor(R.color.date_today_bg)
                    : android.graphics.Color.TRANSPARENT);
            card.setStrokeWidth(Math.round(getResources().getDisplayMetrics().density));
        }

        cell.setOnClickListener(v -> selectDate(date));
        return cell;
    }

    private void updateTotalsOnly() {
        updateNumbersOnly();
        refreshVisibleLabels();
        maybeAutoSave();
    }

    /** 按当前模式刷新总金额与下方的明细内容。 */
    private void updateNumbersOnly() {
        if (isIncomeMode()) {
            List<Expense> incomes = db.listIncomeOfDay(selectedDate);
            txtDayTotal.setText(Dates.money(db.totalIncomeOfDay(selectedDate)));
            // 没有收入明细时,下面已经有"这一天还没有收入记录"的占位,
            // 这行汇总再说一遍就重复了,直接收起来。
            txtDaySummary.setVisibility(incomes.isEmpty() ? View.GONE : View.VISIBLE);
            txtDaySummary.setText(buildIncomeSummary(incomes));
            buildIncomeRows(incomes);
        } else {
            for (CategorySection s : sections) {
                s.reload();
            }
            refreshPendingBills();
            txtDayTotal.setText(Dates.money(db.totalOfDay(selectedDate)));
            txtDaySummary.setVisibility(View.VISIBLE);
            txtDaySummary.setText(buildDaySummary());
        }
    }

    // ------------------------------------------------------------------ 日历

    private void openCalendar() {
        Calendar c = Dates.parse(selectedDate);
        DatePickerDialog dialog = new DatePickerDialog(requireContext(),
                (v, year, month, day) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, day);
                    selectDate(Dates.format(picked));
                },
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dialog.show();
    }

    // ------------------------------------------------------------------ 编辑弹窗

    private void openExpenseDialog(Category category, @Nullable Expense editing) {
        View content = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_expense, null, false);
        EditText amount = content.findViewById(R.id.edit_amount);
        EditText note = content.findViewById(R.id.edit_note);

        if (editing != null) {
            amount.setText(trimZeros(editing.amount));
            amount.setSelection(amount.getText().length());
            note.setText(editing.note);
        }

        AlertDialog.Builder b = new AlertDialog.Builder(requireContext())
                .setTitle((editing == null ? getString(R.string.add_expense) : getString(R.string.edit_expense))
                        + " · " + category.label)
                .setView(content)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null);
        if (editing != null) {
            b.setNeutralButton(R.string.delete, (d, w) -> confirmDelete(editing));
        }

        AlertDialog dialog = b.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = amount.getText().toString().trim();
            if (raw.isEmpty()) {
                amount.setError(getString(R.string.err_amount_empty));
                return;
            }
            double value;
            try {
                value = Double.parseDouble(raw);
            } catch (NumberFormatException ex) {
                amount.setError(getString(R.string.err_amount_invalid));
                return;
            }
            if (value <= 0) {
                amount.setError(getString(R.string.err_amount_zero));
                return;
            }
            String text = note.getText().toString().trim();
            if (editing == null) {
                db.insert(new Expense(selectedDate, category.id, value, text));
                Ui.toast(requireContext(), getString(R.string.saved));
            } else {
                editing.amount = value;
                editing.note = text;
                db.update(editing);
                Ui.toast(requireContext(), getString(R.string.saved));
            }
            dialog.dismiss();
            updateTotalsOnly();
        });

        if (amount.requestFocus()) {
            dialog.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
    }

    private void confirmDelete(Expense e) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.delete)
                .setMessage(R.string.confirm_delete)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    db.delete(e.id);
                    Ui.toast(requireContext(), getString(R.string.deleted));
                    updateTotalsOnly();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static String trimZeros(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v)) {
            return String.valueOf((long) v);
        }
        return String.valueOf(v);
    }

    // ------------------------------------------------------------------ 分类卡片

    private class CategorySection implements ExpenseAdapter.Listener {
        final Category category;
        final RecyclerView recycler;
        final ExpenseAdapter adapter;
        final TextView totalView;
        final TextView emptyView;
        final View card;
        double total;

        CategorySection(Category category, LayoutInflater inflater, ViewGroup parent) {
            this.category = category;
            card = inflater.inflate(R.layout.item_category, parent, false);
            parent.addView(card);

            ((TextView) card.findViewById(R.id.txt_category_name)).setText(category.label);
            totalView = card.findViewById(R.id.txt_category_total);
            emptyView = card.findViewById(R.id.txt_category_empty);

            adapter = new ExpenseAdapter(this);
            recycler = card.findViewById(R.id.item_recycler);
            recycler.setLayoutManager(new LinearLayoutManager(getContext()));
            recycler.setAdapter(adapter);

            card.findViewById(R.id.btn_add_item)
                    .setOnClickListener(v -> openExpenseDialog(category, null));
        }

        void reload() {
            List<Expense> items = db.listOf(selectedDate, category.id);
            adapter.submit(items);
            total = db.totalOf(selectedDate, category.id);
            totalView.setText(Dates.money(total));
            emptyView.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        }

        @Override
        public void onEdit(Expense e) {
            openExpenseDialog(category, e);
        }

        @Override
        public void onDelete(Expense e) {
            confirmDelete(e);
        }
    }
}
