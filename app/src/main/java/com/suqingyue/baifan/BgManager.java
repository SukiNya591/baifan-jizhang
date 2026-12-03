package com.suqingyue.baifan;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;

import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * 自定义背景管理。
 * 记账页与统计页可各设一张背景图。图片被复制到应用私有目录并限制尺寸,
 * 这样导出时可以直接内嵌到 JSON 里,换机也能恢复。
 */
public final class BgManager {

    public static final String KEY_RECORD = "record";
    public static final String KEY_STATS = "stats";
    public static final String KEY_SETTINGS = "settings";

    private static final String PREF = "baifan_bg";
    private static final int MAX_EDGE = 1600;

    /** 背景透明度百分比(0~70):数值越大,背景图越清楚、文字对比度越低。 */
    private static final String KEY_TRANSPARENCY = "scrim_transparency";
    private static final int DEFAULT_TRANSPARENCY = 5;
    private static final int MAX_TRANSPARENCY = 70;

    private BgManager() {
    }

    /** 用户可调的透明度百分比。 */
    public static int getTransparency(Context ctx) {
        int v = prefs(ctx).getInt(KEY_TRANSPARENCY, DEFAULT_TRANSPARENCY);
        return Math.max(0, Math.min(MAX_TRANSPARENCY, v));
    }

    public static void setTransparency(Context ctx, int percent) {
        int clamped = Math.max(0, Math.min(MAX_TRANSPARENCY, percent));
        prefs(ctx).edit().putInt(KEY_TRANSPARENCY, clamped).apply();
    }

    public static int defaultTransparency() {
        return DEFAULT_TRANSPARENCY;
    }

    public static int maxTransparency() {
        return MAX_TRANSPARENCY;
    }

    /** 文本框(卡片)透明度百分比:数值越大,卡片越透明,背景越透出来。 */
    private static final String KEY_CARD_TRANSPARENCY = "card_transparency";
    private static final int DEFAULT_CARD_TRANSPARENCY = 10;
    private static final int MAX_CARD_TRANSPARENCY = 90;

    public static int getCardTransparency(Context ctx) {
        int v = prefs(ctx).getInt(KEY_CARD_TRANSPARENCY, DEFAULT_CARD_TRANSPARENCY);
        return Math.max(0, Math.min(MAX_CARD_TRANSPARENCY, v));
    }

    public static void setCardTransparency(Context ctx, int percent) {
        int clamped = Math.max(0, Math.min(MAX_CARD_TRANSPARENCY, percent));
        prefs(ctx).edit().putInt(KEY_CARD_TRANSPARENCY, clamped).apply();
    }

    public static int defaultCardTransparency() {
        return DEFAULT_CARD_TRANSPARENCY;
    }

    public static int maxCardTransparency() {
        return MAX_CARD_TRANSPARENCY;
    }

    /** 卡片背景应使用的不透明度(1 = 完全不透明)。 */
    public static float getCardAlpha(Context ctx) {
        return 1f - getCardTransparency(ctx) / 100f;
    }

    /**
     * 遮罩不透明度 = 1 - 透明度。
     * 遮罩视图为纯白,所以 setAlpha 的取值与"透明度"严格一一对应,
     * 界面显示的数字与视觉效果不会出现偏差。
     */
    public static float getScrimAlpha(Context ctx) {
        return 1f - getTransparency(ctx) / 100f;
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static File fileOf(Context ctx, String key) {
        return new File(ctx.getFilesDir(), "bg_" + key + ".jpg");
    }

    @Nullable
    public static Bitmap load(Context ctx, String key) {
        File f = fileOf(ctx, key);
        if (!f.exists()) {
            return null;
        }
        try {
            // 先探测尺寸,再按需要降采样,避免低内存机型 OOM
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, MAX_EDGE);
            return BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
        } catch (Throwable t) {
            return null;
        }
    }

    private static int sampleSizeFor(int w, int h, int maxEdge) {
        int sample = 1;
        if (w <= 0 || h <= 0) {
            return 1;
        }
        while (Math.max(w, h) / (sample * 2) >= maxEdge) {
            sample *= 2;
        }
        return sample;
    }

    public static boolean has(Context ctx, String key) {
        return fileOf(ctx, key).exists();
    }

    /** 从相册/文件选择器返回的 Uri 设置背景。成功返回 true。 */
    public static boolean setFromUri(Context ctx, String key, Uri uri) {
        InputStream in = null;
        Bitmap raw = null;
        Bitmap scaled = null;
        try {
            // 第一步:只读尺寸,过大就先降采样,避免直接解码原图导致 OOM
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) {
                return false;
            }
            BitmapFactory.decodeStream(in, null, bounds);
            in.close();
            in = null;

            int sample = sampleSizeFor(bounds.outWidth, bounds.outHeight, MAX_EDGE);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;

            in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) {
                return false;
            }
            raw = BitmapFactory.decodeStream(in, null, opts);
            if (raw == null) {
                return false;
            }
            scaled = scaleDown(raw, MAX_EDGE);

            File f = fileOf(ctx, key);
            FileOutputStream out = new FileOutputStream(f);
            try {
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out);
            } finally {
                out.close();
            }
            prefs(ctx).edit().putBoolean(key, true).apply();
            return true;
        } catch (Throwable e) {
            return false;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                }
            }
            if (scaled != null && scaled != raw) {
                scaled.recycle();
            }
            if (raw != null) {
                raw.recycle();
            }
        }
    }

    private static Bitmap scaleDown(Bitmap src, int maxEdge) {
        int w = src.getWidth();
        int h = src.getHeight();
        int edge = Math.max(w, h);
        if (edge <= maxEdge) {
            return src;
        }
        float ratio = (float) maxEdge / edge;
        return Bitmap.createScaledBitmap(src, Math.round(w * ratio), Math.round(h * ratio), true);
    }

    public static void clear(Context ctx, String key) {
        File f = fileOf(ctx, key);
        if (f.exists()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        prefs(ctx).edit().remove(key).apply();
    }

    /** 导出为 base64(失败返回 null)。 */
    @Nullable
    public static String exportBase64(Context ctx, String key) {
        File f = fileOf(ctx, key);
        if (!f.exists()) {
            return null;
        }
        try {
            byte[] data = new byte[(int) f.length()];
            try (InputStream in = new java.io.FileInputStream(f)) {
                int off = 0;
                while (off < data.length) {
                    int read = in.read(data, off, data.length - off);
                    if (read < 0) {
                        break;
                    }
                    off += read;
                }
            }
            return Base64.encodeToString(data, Base64.NO_WRAP);
        } catch (IOException e) {
            return null;
        }
    }

    /** 从 base64 恢复背景。 */
    public static boolean importBase64(Context ctx, String key, @Nullable String b64) {
        if (b64 == null || b64.trim().isEmpty()) {
            return false;
        }
        try {
            byte[] data = Base64.decode(b64, Base64.DEFAULT);
            Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (bmp == null) {
                return false;
            }
            File f = fileOf(ctx, key);
            FileOutputStream out = new FileOutputStream(f);
            try {
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out);
            } finally {
                out.close();
            }
            bmp.recycle();
            prefs(ctx).edit().putBoolean(key, true).apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String describe(Context ctx, String key) {
        File f = fileOf(ctx, key);
        if (!f.exists()) {
            return null;
        }
        return Math.max(1, f.length() / 1024) + " KB";
    }
}
