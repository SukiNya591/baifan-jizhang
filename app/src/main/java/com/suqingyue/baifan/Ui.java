package com.suqingyue.baifan;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.view.View;
import android.widget.ImageView;

/** 背景应用与日期选择相关的小工具。 */
public final class Ui {

    /** 记中文农历/日历选择结果:MaterialDatePicker 用的是 UTC 零点毫秒。 */
    public static long toUtcMillis(String date) {
        java.util.Calendar c = Dates.parse(date);
        java.util.Calendar utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH),
                c.get(java.util.Calendar.DAY_OF_MONTH));
        return utc.getTimeInMillis();
    }

    public static String fromUtcMillis(long millis) {
        java.util.Calendar utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        utc.setTimeInMillis(millis);
        java.util.Calendar local = java.util.Calendar.getInstance();
        local.clear();
        local.set(utc.get(java.util.Calendar.YEAR), utc.get(java.util.Calendar.MONTH),
                utc.get(java.util.Calendar.DAY_OF_MONTH));
        return Dates.format(local);
    }

    /** 给页面套上自定义背景(带一层半透明遮罩保证文字可读)。 */
    public static void applyBackground(Context ctx, ImageView image, View scrim, String key) {
        android.graphics.Bitmap bmp = BgManager.load(ctx, key);
        if (bmp == null) {
            image.setVisibility(View.GONE);
            scrim.setVisibility(View.GONE);
            return;
        }
        image.setImageBitmap(bmp);
        image.setVisibility(View.VISIBLE);
        scrim.setVisibility(View.VISIBLE);
        // 遮罩不透明度由用户在设置里调整:1 = 完全遮住背景(纯色),越小背景越清楚
        scrim.setAlpha(BgManager.getScrimAlpha(ctx));
    }

    public static void openImagePicker(androidx.fragment.app.Fragment fragment, int requestCode) {
        android.content.Intent intent = new android.content.Intent(
                android.content.Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            fragment.startActivityForResult(intent, requestCode);
        } catch (Exception e) {
            android.content.Intent fallback = new android.content.Intent(
                    android.content.Intent.ACTION_GET_CONTENT);
            fallback.setType("image/*");
            fragment.startActivityForResult(fallback, requestCode);
        }
    }

    /**
     * 给任意视图的自带背景设置不透明度。
     *
     * 卡片的背景是一个 MaterialShapeDrawable(它实现了 Alpha 接口),
     * 对它 setAlpha 即可让卡片半透明,而不会影响里面的文字。
     */
    public static void applyViewAlpha(View view, float alpha) {
        if (view == null || view.getBackground() == null) {
            return;
        }
        // 卡片的背景是 MaterialShapeDrawable(实现了 Alpha),
        // setAlpha 只作用于背景,不会让里面的文字一起变淡。
        view.getBackground().setAlpha(
                Math.round(Math.max(0f, Math.min(1f, alpha)) * 255));
    }

    /** 按用户设置统一处理一批卡片的透明度。 */
    public static void applyCardAlpha(Context ctx, View... cards) {
        if (cards == null || cards.length == 0) {
            return;
        }
        float alpha = BgManager.getCardAlpha(ctx);
        for (View v : cards) {
            applyViewAlpha(v, alpha);
        }
    }

    public static void toast(Context ctx, String msg) {
        android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show();
    }

    private Ui() {
    }
}
