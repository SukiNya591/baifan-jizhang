package com.suqingyue.baifan;

/**
 * 一条账目记录(支出或收入)。
 * date 使用 yyyy-MM-dd 字符串,便于按天/周/月做范围查询与排序。
 *
 * v1.12.0 起支出与收入共用这张表,靠 type 区分:
 * 旧数据没有 type 列,升级时统一补成 TYPE_EXPENSE,行为与升级前完全一致。
 */
public class Expense {

    /** 支出 */
    public static final int TYPE_EXPENSE = 0;
    /** 收入 */
    public static final int TYPE_INCOME = 1;

    public long id;
    public String date;
    /** 支出分类 id(收入记录不使用该字段,统一存空串) */
    public String category;
    public double amount;
    public String note;
    public long createdAt;
    public int type = TYPE_EXPENSE;

    public Expense() {
    }

    public Expense(String date, String category, double amount, String note) {
        this.date = date;
        this.category = category;
        this.amount = amount;
        this.note = note == null ? "" : note;
        this.createdAt = System.currentTimeMillis();
    }

    public static Expense income(String date, double amount, String note) {
        Expense e = new Expense(date, "", amount, note);
        e.type = TYPE_INCOME;
        return e;
    }

    public boolean isIncome() {
        return type == TYPE_INCOME;
    }
}
