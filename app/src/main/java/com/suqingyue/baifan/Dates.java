package com.suqingyue.baifan;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** 日期与金额相关的工具方法。日期一律用 yyyy-MM-dd 字符串。 */
public final class Dates {

    public static final String PATTERN = "yyyy-MM-dd";
    private static final DecimalFormat MONEY = new DecimalFormat("#,##0.00");
    private static final DecimalFormat MONEY_SHORT = new DecimalFormat("#,##0.##");
    private static final String[] WEEKDAY_CN = {"日", "一", "二", "三", "四", "五", "六"};

    private Dates() {
    }

    public static String format(Calendar c) {
        return new SimpleDateFormat(PATTERN, Locale.CHINA).format(c.getTime());
    }

    public static String format(Date d) {
        return new SimpleDateFormat(PATTERN, Locale.CHINA).format(d);
    }

    public static Calendar parse(String date) {
        Calendar c = Calendar.getInstance();
        try {
            Date d = new SimpleDateFormat(PATTERN, Locale.CHINA).parse(date);
            if (d != null) {
                c.setTime(d);
            }
        } catch (Exception ignored) {
        }
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    public static Calendar today() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    public static String todayString() {
        return format(today());
    }

    public static Calendar addDays(String date, int delta) {
        Calendar c = parse(date);
        c.add(Calendar.DAY_OF_MONTH, delta);
        return c;
    }

    public static String shift(String date, int deltaDays) {
        return format(addDays(date, deltaDays));
    }

    /** 周一到周日的序号:周一=0 ... 周日=6 */
    public static int mondayIndex(Calendar c) {
        int dow = c.get(Calendar.DAY_OF_WEEK); // 周日=1 ... 周六=7
        return (dow + 5) % 7;
    }

    /** 本周周一(以周一为一周起点)。 */
    public static String weekStart(String date) {
        Calendar c = parse(date);
        c.add(Calendar.DAY_OF_MONTH, -mondayIndex(c));
        return format(c);
    }

    /** 本周周日。 */
    public static String weekEnd(String date) {
        return shift(weekStart(date), 6);
    }

    /** 本月第一天。 */
    public static String monthStart(String date) {
        Calendar c = parse(date);
        c.set(Calendar.DAY_OF_MONTH, 1);
        return format(c);
    }

    /** 本月最后一天。 */
    public static String monthEnd(String date) {
        Calendar c = parse(date);
        c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
        return format(c);
    }

    public static String weekdayCn(String date) {
        Calendar c = parse(date);
        return "周" + WEEKDAY_CN[c.get(Calendar.DAY_OF_WEEK) - 1];
    }

    public static int dayOfMonth(String date) {
        return parse(date).get(Calendar.DAY_OF_MONTH);
    }

    public static int monthOf(String date) {
        return parse(date).get(Calendar.MONTH) + 1;
    }

    public static int yearOf(String date) {
        return parse(date).get(Calendar.YEAR);
    }

    /** 用于标题展示,例如 “今天 · 10月10日 周六” */
    public static String prettyDate(String date) {
        Calendar c = parse(date);
        return String.format(Locale.CHINA, "%d月%d日 %s",
                c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), weekdayCn(date));
    }

    public static String money(double v) {
        return "¥ " + MONEY.format(v);
    }

    public static String moneyShort(double v) {
        if (v == 0) {
            return "¥ 0";
        }
        return "¥ " + MONEY_SHORT.format(v);
    }

    public static String planNumber(double v) {
        return MONEY.format(v);
    }
}
