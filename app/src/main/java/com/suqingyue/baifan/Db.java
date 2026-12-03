package com.suqingyue.baifan;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地账目存储。
 * 全部数据保存在应用私有目录的 SQLite 数据库中,不联网。
 */
public class Db extends SQLiteOpenHelper {

    private static final String NAME = "baifan.db";
    private static final int VERSION = 3;

    public static final String T_EXPENSE = "expense";
    public static final String T_DAY_NOTE = "day_note";
    public static final String T_PENDING = "pending_bill";

    private static Db instance;

    public static synchronized Db get(Context context) {
        if (instance == null) {
            instance = new Db(context.getApplicationContext());
        }
        return instance;
    }

    private Db(Context context) {
        super(context, NAME, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_EXPENSE + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "date TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "amount REAL NOT NULL,"
                + "note TEXT NOT NULL DEFAULT '',"
                + "created_at INTEGER NOT NULL,"
                + "type INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_expense_date ON " + T_EXPENSE + "(date)");
        db.execSQL("CREATE TABLE " + T_DAY_NOTE + " ("
                + "date TEXT PRIMARY KEY,"
                + "note TEXT NOT NULL DEFAULT '')");
        createPendingTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // v2 新增"未记录账单"表。用 IF NOT EXISTS 保证重复升级也安全,
        // 已有账目数据完全不受影响。
        if (oldVersion < 2) {
            createPendingTable(db);
        }
        // v3 起支出与收入共用 expense 表,靠 type 区分。
        // 老数据的 type 一律补 0(支出),升级后账目与统计结果与升级前一致。
        if (oldVersion < 3) {
            try {
                db.execSQL("ALTER TABLE " + T_EXPENSE
                        + " ADD COLUMN type INTEGER NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
                // 已经加过这一列时忽略,保证重复升级安全
            }
        }
    }

    private void createPendingTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_PENDING + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "amount REAL NOT NULL,"
                + "note TEXT NOT NULL DEFAULT '',"
                + "created_at INTEGER NOT NULL)");
    }

    // ---------------------------------------------------------------- 增删改

    public long insert(Expense e) {
        ContentValues v = new ContentValues();
        v.put("date", e.date);
        v.put("category", e.category == null ? "" : e.category);
        v.put("amount", e.amount);
        v.put("note", e.note == null ? "" : e.note);
        v.put("created_at", e.createdAt > 0 ? e.createdAt : System.currentTimeMillis());
        v.put("type", e.type);
        long id = getWritableDatabase().insert(T_EXPENSE, null, v);
        e.id = id;
        return id;
    }

    public void update(Expense e) {
        ContentValues v = new ContentValues();
        v.put("date", e.date);
        v.put("category", e.category == null ? "" : e.category);
        v.put("amount", e.amount);
        v.put("note", e.note == null ? "" : e.note);
        v.put("type", e.type);
        getWritableDatabase().update(T_EXPENSE, v, "id=?",
                new String[]{String.valueOf(e.id)});
    }

    public void delete(long id) {
        getWritableDatabase().delete(T_EXPENSE, "id=?", new String[]{String.valueOf(id)});
    }

    public void deleteAll() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(T_EXPENSE, null, null);
    }

    // ---------------------------------------------------------------- 查询

    /** 某天某个分类下的全部记录,按创建时间升序。 */
    public List<Expense> listOf(String date, String category) {
        List<Expense> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,date,category,amount,note,created_at,type FROM " + T_EXPENSE
                        + " WHERE date=? AND category=? AND type=0"
                        + " ORDER BY created_at ASC, id ASC",
                new String[]{date, category});
        try {
            while (c.moveToNext()) {
                out.add(read(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** 某天的全部记录。 */
    public List<Expense> listOfDay(String date) {
        List<Expense> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,date,category,amount,note,created_at,type FROM " + T_EXPENSE
                        + " WHERE date=? AND type=0 ORDER BY created_at ASC, id ASC",
                new String[]{date});
        try {
            while (c.moveToNext()) {
                out.add(read(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** 某天的全部收入记录,按创建时间升序。 */
    public List<Expense> listIncomeOfDay(String date) {
        List<Expense> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,date,category,amount,note,created_at,type FROM " + T_EXPENSE
                        + " WHERE date=? AND type=1 ORDER BY created_at ASC, id ASC",
                new String[]{date});
        try {
            while (c.moveToNext()) {
                out.add(read(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** [from, to] 闭区间内的所有记录(日期字符串可直接比较)。 */
    public List<Expense> listRange(String from, String to) {
        List<Expense> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,date,category,amount,note,created_at,type FROM " + T_EXPENSE
                        + " WHERE date>=? AND date<=? AND type=0 ORDER BY date ASC, created_at ASC",
                new String[]{from, to});
        try {
            while (c.moveToNext()) {
                out.add(read(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** [from, to] 闭区间内的全部收入记录,按日期升序。 */
    public List<Expense> listIncomeRange(String from, String to) {
        List<Expense> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,date,category,amount,note,created_at,type FROM " + T_EXPENSE
                        + " WHERE date>=? AND date<=? AND type=1 ORDER BY date ASC, created_at ASC",
                new String[]{from, to});
        try {
            while (c.moveToNext()) {
                out.add(read(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    /**
     * [from, to] 闭区间内、指定分类的全部记录,按日期升序。
     * 用于统计页"查询"某个分类的详细账单。
     */
    public List<Expense> listRangeOfCategory(String from, String to, String category) {
        List<Expense> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,date,category,amount,note,created_at,type FROM " + T_EXPENSE
                        + " WHERE date>=? AND date<=? AND category=? AND type=0"
                        + " ORDER BY date ASC, created_at ASC, id ASC",
                new String[]{from, to, category});
        try {
            while (c.moveToNext()) {
                out.add(read(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    public double totalOfDay(String date) {
        return scalar("SELECT SUM(amount) FROM " + T_EXPENSE
                        + " WHERE date=? AND type=0",
                new String[]{date});
    }

    public double totalRange(String from, String to) {
        return scalar("SELECT SUM(amount) FROM " + T_EXPENSE
                        + " WHERE date>=? AND date<=? AND type=0",
                new String[]{from, to});
    }

    /** 某天的收入合计。 */
    public double totalIncomeOfDay(String date) {
        return scalar("SELECT SUM(amount) FROM " + T_EXPENSE
                        + " WHERE date=? AND type=1",
                new String[]{date});
    }

    /** [from, to] 区间的收入合计。 */
    public double totalIncomeRange(String from, String to) {
        return scalar("SELECT SUM(amount) FROM " + T_EXPENSE
                        + " WHERE date>=? AND date<=? AND type=1",
                new String[]{from, to});
    }

    /** [from, to] 区间的收入笔数。 */
    public int countIncomeRange(String from, String to) {
        return (int) scalar("SELECT COUNT(*) FROM " + T_EXPENSE
                        + " WHERE date>=? AND date<=? AND type=1",
                new String[]{from, to});
    }

    /** 按分类汇总 [from, to] 区间的金额,返回保持分类固定顺序的映射。 */
    @NonNull
    public Map<String, Double> totalsByCategory(String from, String to) {
        Map<String, Double> map = new LinkedHashMap<>();
        for (Category cat : Category.all()) {
            map.put(cat.id, 0d);
        }
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT category, SUM(amount) FROM " + T_EXPENSE
                        + " WHERE date>=? AND date<=? AND type=0 GROUP BY category",
                new String[]{from, to});
        try {
            while (c.moveToNext()) {
                String cat = c.getString(0);
                double sum = c.getDouble(1);
                map.put(cat, map.containsKey(cat) ? map.get(cat) + sum : sum);
            }
        } finally {
            c.close();
        }
        return map;
    }

    /** 某分类在某天的合计。 */
    public double totalOf(String date, String category) {
        return scalar("SELECT SUM(amount) FROM " + T_EXPENSE
                        + " WHERE date=? AND category=? AND type=0",
                new String[]{date, category});
    }

    /** 有消费记录的日期集合(用于日期行淡化显示),范围 [from, to]。 */
    public List<String> datesWithRecords(String from, String to) {
        List<String> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT DISTINCT date FROM " + T_EXPENSE
                        + " WHERE date>=? AND date<=? AND amount>0 ORDER BY date ASC",
                new String[]{from, to});
        try {
            while (c.moveToNext()) {
                out.add(c.getString(0));
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** 全部有记录的日期(用于导入导出与统计可用性判断)。 */
    public int countAll() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + T_EXPENSE, null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    private double scalar(String sql, String[] args) {
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        try {
            if (c.moveToFirst() && !c.isNull(0)) {
                return c.getDouble(0);
            }
            return 0d;
        } finally {
            c.close();
        }
    }

    private Expense read(Cursor c) {
        Expense e = new Expense();
        e.id = c.getLong(0);
        e.date = c.getString(1);
        e.category = c.getString(2);
        e.amount = c.getDouble(3);
        e.note = c.getString(4);
        e.createdAt = c.getLong(5);
        e.type = c.getInt(6);
        return e;
    }

    // ---------------------------------------------------------------- 当日备注

    public void setDayNote(String date, @Nullable String note) {
        if (note == null || note.trim().isEmpty()) {
            getWritableDatabase().delete(T_DAY_NOTE, "date=?", new String[]{date});
            return;
        }
        ContentValues v = new ContentValues();
        v.put("date", date);
        v.put("note", note.trim());
        getWritableDatabase().insertWithOnConflict(T_DAY_NOTE, null, v,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    @NonNull
    public String getDayNote(String date) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT note FROM " + T_DAY_NOTE + " WHERE date=?", new String[]{date});
        try {
            return c.moveToFirst() ? c.getString(0) : "";
        } finally {
            c.close();
        }
    }

    // ---------------------------------------------------------------- 导入导出

    public JSONArray exportExpenses() throws JSONException {
        JSONArray arr = new JSONArray();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT date,category,amount,note,created_at,type FROM " + T_EXPENSE
                        + " ORDER BY date ASC, created_at ASC", null);
        try {
            while (c.moveToNext()) {
                JSONObject o = new JSONObject();
                o.put("date", c.getString(0));
                o.put("category", c.getString(1));
                o.put("amount", c.getDouble(2));
                o.put("note", c.getString(3));
                o.put("createdAt", c.getLong(4));
                o.put("type", c.getInt(5));
                arr.put(o);
            }
        } finally {
            c.close();
        }
        return arr;
    }

    public JSONObject exportDayNotes() throws JSONException {
        JSONObject o = new JSONObject();
        Cursor c = getReadableDatabase().rawQuery("SELECT date,note FROM " + T_DAY_NOTE, null);
        try {
            while (c.moveToNext()) {
                o.put(c.getString(0), c.getString(1));
            }
        } finally {
            c.close();
        }
        return o;
    }

    /** 导入一批记录,返回成功写入的条数。 */
    public int importExpenses(JSONArray arr) {
        int n = 0;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                String date = o.optString("date", "");
                String category = o.optString("category", "");
                double amount = o.optDouble("amount", 0);
                int type = o.optInt("type", Expense.TYPE_EXPENSE) == Expense.TYPE_INCOME
                        ? Expense.TYPE_INCOME : Expense.TYPE_EXPENSE;
                // 老备份文件没有 type 字段 → 一律按支出导入
                if (date.isEmpty() || amount <= 0) {
                    continue;
                }
                if (type == Expense.TYPE_EXPENSE && category.isEmpty()) {
                    continue;
                }
                ContentValues v = new ContentValues();
                v.put("date", date);
                v.put("category", type == Expense.TYPE_INCOME ? "" : category);
                v.put("amount", amount);
                v.put("note", o.optString("note", ""));
                v.put("created_at", o.optLong("createdAt", System.currentTimeMillis()));
                v.put("type", type);
                db.insert(T_EXPENSE, null, v);
                n++;
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return n;
    }

    public void importDayNotes(JSONObject obj) {
        if (obj == null) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        for (java.util.Iterator<String> it = obj.keys(); it.hasNext(); ) {
            String date = it.next();
            setDayNote(date, obj.optString(date, ""));
        }
    }

    // ------------------------------------------------------------ 未记录账单

    public long insertPending(double amount, String note) {
        ContentValues v = new ContentValues();
        v.put("amount", amount);
        v.put("note", note == null ? "" : note);
        v.put("created_at", System.currentTimeMillis());
        return getWritableDatabase().insert(T_PENDING, null, v);
    }

    public void updatePending(long id, double amount, String note) {
        ContentValues v = new ContentValues();
        v.put("amount", amount);
        v.put("note", note == null ? "" : note);
        getWritableDatabase().update(T_PENDING, v, "id=?", new String[]{String.valueOf(id)});
    }

    public void deletePending(long id) {
        getWritableDatabase().delete(T_PENDING, "id=?", new String[]{String.valueOf(id)});
    }

    public void deleteAllPending() {
        getWritableDatabase().delete(T_PENDING, null, null);
    }

    /** 全部未记录账单,按创建时间升序。 */
    @NonNull
    public List<PendingBill> listPending() {
        List<PendingBill> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,amount,note,created_at FROM " + T_PENDING
                        + " ORDER BY created_at ASC, id ASC", null);
        try {
            while (c.moveToNext()) {
                PendingBill b = new PendingBill();
                b.id = c.getLong(0);
                b.amount = c.getDouble(1);
                b.note = c.getString(2);
                b.createdAt = c.getLong(3);
                out.add(b);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public int countPending() {
        return (int) scalar("SELECT COUNT(*) FROM " + T_PENDING, null);
    }

    public double totalPending() {
        return scalar("SELECT SUM(amount) FROM " + T_PENDING, null);
    }

    public JSONArray exportPending() throws JSONException {
        JSONArray arr = new JSONArray();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT amount,note,created_at FROM " + T_PENDING
                        + " ORDER BY created_at ASC, id ASC", null);
        try {
            while (c.moveToNext()) {
                JSONObject o = new JSONObject();
                o.put("amount", c.getDouble(0));
                o.put("note", c.getString(1));
                o.put("createdAt", c.getLong(2));
                arr.put(o);
            }
        } finally {
            c.close();
        }
        return arr;
    }

    /** 导入未记录账单,返回成功写入的条数。 */
    public int importPending(JSONArray arr) {
        if (arr == null) {
            return 0;
        }
        int n = 0;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                double amount = o.optDouble("amount", 0);
                if (amount <= 0) {
                    continue;
                }
                ContentValues v = new ContentValues();
                v.put("amount", amount);
                v.put("note", o.optString("note", ""));
                v.put("created_at", o.optLong("createdAt", System.currentTimeMillis()));
                db.insert(T_PENDING, null, v);
                n++;
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return n;
    }
}
