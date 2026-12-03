package com.suqingyue.baifan;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import androidx.annotation.Nullable;

/**
 * 自动保存(另存数据)。
 *
 * 用户先给一份文件命名,之后每次改动账目都会自动写回该文件,
 * 这样就不必反复手动导出了。文件位置由用户选定,记在配置里。
 */
public final class AutoSave {

    private static final String PREF = "baifan_autosave";
    private static final String KEY_URI = "uri";
    private static final String KEY_NAME = "name";
    private static final String KEY_TIME = "time";

    private AutoSave() {
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 当前自动保存文件的显示名;未设置时返回 null。 */
    @Nullable
    public static String currentName(Context ctx) {
        return prefs(ctx).getString(KEY_NAME, null);
    }

    public static long lastSavedAt(Context ctx) {
        return prefs(ctx).getLong(KEY_TIME, 0L);
    }

    /** 是否已经指定过自动保存文件。 */
    public static boolean hasTarget(Context ctx) {
        return prefs(ctx).contains(KEY_URI);
    }

    /** 记住用户选择的文件(并尽量申请持久化权限)。 */
    public static void setTarget(Context ctx, Uri uri, @Nullable String displayName) {
        try {
            ctx.getContentResolver().takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception ignored) {
            // 有些 provider 不支持持久化权限,写入时会再尝试一次
        }
        SharedPreferences.Editor editor = prefs(ctx).edit().putString(KEY_URI, uri.toString());
        if (displayName != null && !displayName.isEmpty()) {
            editor.putString(KEY_NAME, displayName);
        } else {
            editor.putString(KEY_NAME, uri.getLastPathSegment());
        }
        editor.apply();
    }

    public static void clear(Context ctx) {
        prefs(ctx).edit().remove(KEY_URI).remove(KEY_NAME).remove(KEY_TIME).apply();
    }

    /**
     * 把当前数据写到已指定的文件。
     *
     * 返回 true 表示写入成功;失败时会清掉记录,让界面显示"未保存有效数据",
     * 避免用户误以为数据还在自动保存。
     */
    public static boolean save(Context ctx) {
        String uriString = prefs(ctx).getString(KEY_URI, null);
        if (uriString == null) {
            return false;
        }
        try {
            Uri uri = Uri.parse(uriString);
            // 通过文件描述符直接写入,比 openOutputStream 更稳定,
            // 在用户选择位置后重新进入应用时也能继续写入。
            android.os.ParcelFileDescriptor pfd =
                    ctx.getContentResolver().openFileDescriptor(uri, "wt");
            if (pfd == null) {
                throw new IllegalStateException("无法打开文件");
            }
            String json = Backup.buildJson(ctx);
            try (java.io.FileOutputStream out =
                         new java.io.FileOutputStream(pfd.getFileDescriptor())) {
                out.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                out.flush();
            } finally {
                pfd.close();
            }
            prefs(ctx).edit().putLong(KEY_TIME, System.currentTimeMillis()).apply();
            return true;
        } catch (Exception e) {
            clear(ctx);
            return false;
        }
    }

    /** 自动保存目标是否仍然可读(用于判断"找不到数据文件")。 */
    public static boolean targetReadable(Context ctx) {
        String uriString = prefs(ctx).getString(KEY_URI, null);
        if (uriString == null) {
            return false;
        }
        try (java.io.InputStream in = ctx.getContentResolver()
                .openInputStream(Uri.parse(uriString))) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }
}
