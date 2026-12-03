package com.suqingyue.baifan;

/**
 * 一条"未记录账单"。
 *
 * 用于先记下金额、但还不知道具体哪一天会消费的账单,
 * 常驻显示在记账页,不参与任何按日/周/月的统计。
 */
public class PendingBill {
    public long id;
    public double amount;
    public String note;
    public long createdAt;

    public PendingBill() {
    }

    public PendingBill(double amount, String note) {
        this.amount = amount;
        this.note = note == null ? "" : note;
        this.createdAt = System.currentTimeMillis();
    }
}
