package com.suqingyue.baifan;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/**
 * 崩溃展示页:显示最近一次崩溃的异常原文,并支持一键复制。
 * 界面用代码构建,尽量不依赖可能出问题的资源文件。
 */
public class CrashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String report = CrashHandler.read(this);
        if (report == null || report.trim().isEmpty()) {
            report = getString(R.string.crash_none);
        }

        float dp = getResources().getDisplayMetrics().density;
        int pad = (int) (16 * dp);
        int half = pad / 2;

        ScrollView scroll = new ScrollView(this);
        scroll.setPadding(pad, pad, pad, pad);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(R.string.crash_hint);
        title.setTextSize(17f);
        title.setPadding(0, 0, 0, half);

        final String payload = report;
        MaterialButton copy = new MaterialButton(this);
        copy.setText(R.string.crash_copy);
        copy.setOnClickListener(v -> copyToClipboard(payload));

        TextView body = new TextView(this);
        body.setText(payload);
        body.setTextSize(11.5f);
        body.setTextIsSelectable(true);
        body.setGravity(Gravity.START);
        body.setPadding(0, half, 0, pad);

        MaterialButton close = new MaterialButton(this);
        close.setText(R.string.crash_close);
        close.setOnClickListener(v -> {
            CrashHandler.clear(this);
            finish();
        });

        root.addView(title);
        root.addView(copy);
        root.addView(body);
        root.addView(close);
        scroll.addView(root);
        setContentView(scroll);

        new AlertDialog.Builder(this)
                .setTitle(R.string.crash_dialog_title)
                .setMessage(R.string.crash_dialog_msg)
                .setPositiveButton(R.string.crash_ok, null)
                .show();
    }

    private void copyToClipboard(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("crash", text));
                Ui.toast(this, getString(R.string.crash_copied));
            }
        } catch (Exception e) {
            Ui.toast(this, getString(R.string.crash_copy_failed));
        }
    }
}
