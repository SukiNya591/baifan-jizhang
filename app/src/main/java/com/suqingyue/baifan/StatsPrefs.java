package com.suqingyue.baifan;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 统计页「收支并计」显示项的开关。
 *
 * 收支并计时,分类与占比上面还可以再显示「花销与预算」和「净收入」两张卡,
 * 两个开关都能单独关掉;都关掉时就只剩「分类与占比」。
 */
public final class StatsPrefs {

    private static final String PREF = "baifan_stats";
    private static final String KEY_BOTH_EXPENSE = "both_show_expense";
    private static final String KEY_BOTH_INCOME = "both_show_income";

    private StatsPrefs() {
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 收支并计里是否显示「花销与预算」,默认显示。 */
    public static boolean showExpenseInBoth(Context ctx) {
        return prefs(ctx).getBoolean(KEY_BOTH_EXPENSE, true);
    }

    public static void setShowExpenseInBoth(Context ctx, boolean show) {
        prefs(ctx).edit().putBoolean(KEY_BOTH_EXPENSE, show).apply();
    }

    /** 收支并计里是否显示「净收入(收入倾向)」,默认显示。 */
    public static boolean showIncomeInBoth(Context ctx) {
        return prefs(ctx).getBoolean(KEY_BOTH_INCOME, true);
    }

    public static void setShowIncomeInBoth(Context ctx, boolean show) {
        prefs(ctx).edit().putBoolean(KEY_BOTH_INCOME, show).apply();
    }
}
