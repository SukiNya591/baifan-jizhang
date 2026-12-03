package com.suqingyue.baifan;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 预算与收入目标存储。
 *
 * 这类数据属于"设置"而不是账目数据,所以放在 SharedPreferences:
 * 这样导出/导入/清空账目时不会牵动它们,语义更清晰。
 * 0 表示未设置,界面显示为 "--"。
 *
 * v1.12.0 起多了两种"倾向":
 * - MODE_EXPENSE 开销倾向:统计并限制花销,用 budget_* 三个额度;
 * - MODE_INCOME  收入倾向:统计净收入(收入-花销),用 target_* 三个目标。
 * 两种倾斜各存各的值,来回切换不会互相覆盖。
 */
public final class Budget {

    public static final int KIND_DAY = 0;
    public static final int KIND_WEEK = 1;
    public static final int KIND_MONTH = 2;

    /** 开销倾向:看花销,和额度比 */
    public static final int MODE_EXPENSE = 0;
    /** 收入倾向:看净收入,和目标比 */
    public static final int MODE_INCOME = 1;

    private static final String PREF = "baifan_budget";
    private static final String KEY_MODE = "budget_mode";
    private static final String[] KEYS = {"budget_day", "budget_week", "budget_month"};
    private static final String[] TARGET_KEYS = {"target_day", "target_week", "target_month"};

    private Budget() {
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 读取某项预算;0 表示未设置。 */
    public static double get(Context ctx, int kind) {
        return prefs(ctx).getFloat(KEYS[kind], 0f);
    }

    public static void set(Context ctx, int kind, double value) {
        prefs(ctx).edit().putFloat(KEYS[kind], (float) Math.max(0, value)).apply();
    }

    public static boolean has(Context ctx, int kind) {
        return get(ctx, kind) > 0;
    }

    // ------------------------------------------------------------ 收入目标

    /** 读取某项收入目标;0 表示未设置。 */
    public static double getTarget(Context ctx, int kind) {
        return prefs(ctx).getFloat(TARGET_KEYS[kind], 0f);
    }

    public static void setTarget(Context ctx, int kind, double value) {
        prefs(ctx).edit().putFloat(TARGET_KEYS[kind], (float) Math.max(0, value)).apply();
    }

    public static boolean hasTarget(Context ctx, int kind) {
        return getTarget(ctx, kind) > 0;
    }

    // ------------------------------------------------------------ 倾向

    public static int getMode(Context ctx) {
        return prefs(ctx).getInt(KEY_MODE, MODE_EXPENSE) == MODE_INCOME
                ? MODE_INCOME : MODE_EXPENSE;
    }

    public static void setMode(Context ctx, int mode) {
        prefs(ctx).edit().putInt(KEY_MODE,
                mode == MODE_INCOME ? MODE_INCOME : MODE_EXPENSE).apply();
    }

    /** 三项是否都未设置。 */
    public static boolean allEmpty(Context ctx) {
        return allEmpty(ctx, KEYS);
    }

    /** 当前倾向下,三项是否都未设置。 */
    public static boolean allEmptyInMode(Context ctx) {
        return allEmpty(ctx, getMode(ctx) == MODE_INCOME ? TARGET_KEYS : KEYS);
    }

    private static boolean allEmpty(Context ctx, String[] keys) {
        for (String key : keys) {
            if (prefs(ctx).getFloat(key, 0f) > 0) {
                return false;
            }
        }
        return true;
    }
}
