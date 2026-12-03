package com.suqingyue.baifan;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomnavigation.BottomNavigationView;

/** 主界面:底部两个按键(记账、统计),设置放在第三个入口。 */
public class MainActivity extends AppCompatActivity {

    public static final String TAG_RECORD = "record";
    public static final String TAG_STATS = "stats";
    public static final String TAG_SETTINGS = "settings";

    private static final String STATE_TAB = "current_tab";

    private String currentTag = TAG_RECORD;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView nav = findViewById(R.id.bottom_nav);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_record) {
                show(TAG_RECORD);
            } else if (id == R.id.nav_stats) {
                show(TAG_STATS);
            } else if (id == R.id.nav_settings) {
                show(TAG_SETTINGS);
            }
            return true;
        });

        if (savedInstanceState != null) {
            currentTag = savedInstanceState.getString(STATE_TAB, TAG_RECORD);
        }
        nav.setSelectedItemId(tabIdOf(currentTag));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TAB, currentTag);
    }

    private int tabIdOf(String tag) {
        switch (tag) {
            case TAG_STATS:
                return R.id.nav_stats;
            case TAG_SETTINGS:
                return R.id.nav_settings;
            default:
                return R.id.nav_record;
        }
    }

    private void show(String tag) {
        if (tag.equals(currentTag) && getSupportFragmentManager().findFragmentByTag(tag) != null) {
            return;
        }
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction();
        for (String other : new String[]{TAG_RECORD, TAG_STATS, TAG_SETTINGS}) {
            if (!other.equals(tag)) {
                Fragment f = fm.findFragmentByTag(other);
                if (f != null) {
                    tx.hide(f);
                }
            }
        }
        Fragment target = fm.findFragmentByTag(tag);
        if (target == null) {
            tx.add(R.id.content_container, create(tag), tag);
        } else {
            tx.show(target);
        }
        tx.commitAllowingStateLoss();
        currentTag = tag;
    }

    private Fragment create(String tag) {
        switch (tag) {
            case TAG_STATS:
                return new StatsFragment();
            case TAG_SETTINGS:
                return new SettingsFragment();
            default:
                return new RecordFragment();
        }
    }

    /** 数据被导入/清空后,让记账页与统计页重新读取数据库。 */
    public void notifyDataChanged() {
        FragmentManager fm = getSupportFragmentManager();
        Fragment record = fm.findFragmentByTag(TAG_RECORD);
        if (record instanceof RecordFragment) {
            ((RecordFragment) record).refreshAll();
        }
        Fragment stats = fm.findFragmentByTag(TAG_STATS);
        if (stats instanceof StatsFragment) {
            ((StatsFragment) stats).refresh();
        }
    }

    /**
     * 只更新背景显示(例如调整了背景透明度)。
     * 不重建日期行,避免打乱用户当前的滑动位置与选中日期。
     */
    public void notifyBackgroundChanged() {
        FragmentManager fm = getSupportFragmentManager();
        Fragment record = fm.findFragmentByTag(TAG_RECORD);
        if (record instanceof RecordFragment) {
            ((RecordFragment) record).applyBackgroundOnly();
        }
        Fragment stats = fm.findFragmentByTag(TAG_STATS);
        if (stats instanceof StatsFragment) {
            ((StatsFragment) stats).applyBackgroundOnly();
        }
    }
}
