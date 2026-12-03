package com.suqingyue.baifan;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Process;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 全局未捕获异常处理。
 *
 * 把崩溃信息写入应用私有目录,并跳到一个可复制的展示页,
 * 方便把异常原文反馈出来定位问题。所有操作都做了防御,自身绝不抛异常。
 */
public final class CrashHandler implements Thread.UncaughtExceptionHandler {

    private static final String TAG = "BaifanCrash";
    private static final String FILE_NAME = "last_crash.txt";

    private final Context appContext;
    private final Thread.UncaughtExceptionHandler previous;

    private CrashHandler(Context ctx, Thread.UncaughtExceptionHandler previous) {
        this.appContext = ctx.getApplicationContext();
        this.previous = previous;
    }

    public static void install(Context ctx) {
        try {
            Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
            if (prev instanceof CrashHandler) {
                return;
            }
            Thread.setDefaultUncaughtExceptionHandler(new CrashHandler(ctx, prev));
        } catch (Throwable ignored) {
        }
    }

    public static File reportFile(Context ctx) {
        return new File(ctx.getFilesDir(), FILE_NAME);
    }

    public static void clear(Context ctx) {
        try {
            File f = reportFile(ctx);
            if (f.exists()) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean hasReport(Context ctx) {
        try {
            File f = reportFile(ctx);
            return f.exists() && f.length() > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String read(Context ctx) {
        try {
            File f = reportFile(ctx);
            if (!f.exists()) {
                return "";
            }
            byte[] buf = new byte[(int) f.length()];
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                int off = 0;
                while (off < buf.length) {
                    int n = in.read(buf, off, buf.length - off);
                    if (n < 0) {
                        break;
                    }
                    off += n;
                }
            }
            return new String(buf, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        try {
            writeReport(thread, throwable);
        } catch (Throwable ignored) {
        }

        try {
            Intent intent = new Intent(appContext, CrashActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK
                    | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            appContext.startActivity(intent);
        } catch (Throwable t) {
            // 连展示页都起不来时,交回系统默认处理
            if (previous != null) {
                previous.uncaughtException(thread, throwable);
            }
        }

        try {
            Process.killProcess(Process.myPid());
        } catch (Throwable ignored) {
        }
        try {
            System.exit(10);
        } catch (Throwable ignored) {
        }
    }

    private void writeReport(Thread thread, Throwable throwable) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        try {
            pw.println("白饭记账 " + AppInfo.VERSION + " 崩溃报告");
            pw.println("时间: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
                    .format(new Date()));
            pw.println("线程: " + (thread == null ? "?" : thread.getName()));
            pw.println("机型: " + Build.MANUFACTURER + " " + Build.MODEL);
            pw.println("Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
            pw.println();
            pw.println("===== 异常信息 =====");
            throwable.printStackTrace(pw);
            pw.flush();

            byte[] data = sw.toString().getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream out = new FileOutputStream(reportFile(appContext), false)) {
                out.write(data);
                out.flush();
            }
        } catch (Throwable ignored) {
            // 写日志失败也不能影响崩溃流程
        } finally {
            try {
                pw.close();
            } catch (Throwable ignored) {
            }
            Log.e(TAG, sw.toString());
        }
    }
}
