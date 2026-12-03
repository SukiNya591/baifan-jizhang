package com.suqingyue.baifan;

import android.app.Application;

/** 应用入口:安装全局崩溃捕获。 */
public class BaifanApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        CrashHandler.install(this);
    }
}
