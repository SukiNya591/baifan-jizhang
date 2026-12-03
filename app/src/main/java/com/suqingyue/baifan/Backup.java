package com.suqingyue.baifan;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** 数据导出与导入。导出为一个自包含的 JSON 文件(含背景图)。 */
public final class Backup {

    public static final String FILE_PREFIX = "baifan--";
    public static final String FILE_SUFFIX = ".json";
    private static final int FORMAT_VERSION = 1;

    private Backup() {
    }

    /** 建议文件名,例如 baifan--261011.json */
    public static String suggestedFileName() {
        return FILE_PREFIX + compactToday() + FILE_SUFFIX;
    }

    /** 年月日的紧凑写法:2026-10-11 -> 261011 */
    private static String compactToday() {
        String date = Dates.todayString(); // yyyy-MM-dd
        String[] parts = date.split("-");
        if (parts.length != 3) {
            return date.replace("-", "");
        }
        String year = parts[0].length() >= 2 ? parts[0].substring(parts[0].length() - 2) : parts[0];
        return year + parts[1] + parts[2];
    }

    /** 生成导出内容。 */
    public static String buildJson(Context ctx) throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "白饭记账");
        root.put("version", AppInfo.VERSION);
        root.put("formatVersion", FORMAT_VERSION);
        root.put("exportedAt", System.currentTimeMillis());

        Db db = Db.get(ctx);
        root.put("expenses", db.exportExpenses());
        root.put("dayNotes", db.exportDayNotes());
        // v1.8+ 追加字段:旧版本读到本文件会忽略它,不会报错
        root.put("pendingBills", db.exportPending());

        JSONObject bg = new JSONObject();
        String record = BgManager.exportBase64(ctx, BgManager.KEY_RECORD);
        String stats = BgManager.exportBase64(ctx, BgManager.KEY_STATS);
        String settings = BgManager.exportBase64(ctx, BgManager.KEY_SETTINGS);
        if (record != null) {
            bg.put(BgManager.KEY_RECORD, record);
        }
        if (stats != null) {
            bg.put(BgManager.KEY_STATS, stats);
        }
        if (settings != null) {
            bg.put(BgManager.KEY_SETTINGS, settings);
        }
        root.put("backgrounds", bg);
        return root.toString(1);
    }

    public static void writeTo(Context ctx, Uri target) throws Exception {
        String json = buildJson(ctx);
        OutputStream out = ctx.getContentResolver().openOutputStream(target, "wt");
        if (out == null) {
            throw new IllegalStateException("无法写入所选位置");
        }
        try {
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.flush();
        } finally {
            out.close();
        }
    }

    public static class Result {
        public int expenseCount;
        public int pendingCount;
        public boolean backgroundRestored;
    }

    /** 读取并导入。overwrite=true 时先清空现有账目。 */
    public static Result importFrom(Context ctx, Uri source, boolean overwrite) throws Exception {
        String json = readAll(ctx, source);
        JSONObject root = new JSONObject(json);
        JSONArray expenses = root.optJSONArray("expenses");
        if (expenses == null) {
            throw new IllegalArgumentException("文件格式不正确:缺少 expenses 字段");
        }

        Db db = Db.get(ctx);
        if (overwrite) {
            db.deleteAll();
        }
        Result result = new Result();
        result.expenseCount = db.importExpenses(expenses);

        if (overwrite) {
            JSONObject notes = root.optJSONObject("dayNotes");
            if (notes != null) {
                db.importDayNotes(notes);
            }
        }

        // 未记录账单:覆盖模式先清空;合并模式直接追加
        JSONArray pending = root.optJSONArray("pendingBills");
        if (pending != null) {
            if (overwrite) {
                db.deleteAllPending();
            }
            result.pendingCount = db.importPending(pending);
        }

        JSONObject bg = root.optJSONObject("backgrounds");
        if (bg != null) {
            boolean ok = false;
            if (overwrite && bg.has(BgManager.KEY_RECORD)) {
                ok |= BgManager.importBase64(ctx, BgManager.KEY_RECORD,
                        bg.optString(BgManager.KEY_RECORD));
            } else if (bg.has(BgManager.KEY_RECORD) && !BgManager.has(ctx, BgManager.KEY_RECORD)) {
                ok |= BgManager.importBase64(ctx, BgManager.KEY_RECORD,
                        bg.optString(BgManager.KEY_RECORD));
            }
            if (overwrite && bg.has(BgManager.KEY_STATS)) {
                ok |= BgManager.importBase64(ctx, BgManager.KEY_STATS,
                        bg.optString(BgManager.KEY_STATS));
            } else if (bg.has(BgManager.KEY_STATS) && !BgManager.has(ctx, BgManager.KEY_STATS)) {
                ok |= BgManager.importBase64(ctx, BgManager.KEY_STATS,
                        bg.optString(BgManager.KEY_STATS));
            }
            result.backgroundRestored = ok;
        }
        return result;
    }

    private static String readAll(Context ctx, Uri uri) throws Exception {
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new IllegalStateException("无法读取所选文件");
        }
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = in.read(chunk)) > 0) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toString(StandardCharsets.UTF_8.name());
        } finally {
            in.close();
        }
    }
}
