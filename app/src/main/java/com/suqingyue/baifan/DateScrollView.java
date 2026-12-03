package com.suqingyue.baifan;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.HorizontalScrollView;

/**
 * 在程序化定位期间禁止惯性滚动与触摸的横向 ScrollView。
 *
 * 背景:松手后的 fling 会在之后继续改变滚动位置,把代码刚设好的对齐覆盖掉,
 * 表现为"滑动过程中点回到今天不生效"。仅调用 fling(0) 不足以彻底阻止,
 * 因此这里提供一个开关,在定位期间直接拒绝响应。
 */
public class DateScrollView extends HorizontalScrollView {

    private boolean suppressScroll;
    /** 不为 0 时,每帧把滚动位置强行压回该值,用来压住尚未耗尽的惯性滚动 */
    private int pinnedScrollX;
    private long pinUntil;

    public DateScrollView(Context context) {
        super(context);
    }

    public DateScrollView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public DateScrollView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    /** 开启后忽略 fling 与触摸,直到重新关闭。 */
    public void setSuppressScroll(boolean suppress) {
        this.suppressScroll = suppress;
        if (suppress) {
            abortScrolling();
        }
    }

    /**
     * 彻底中止当前滚动。
     *
     * 仅调用 fling(0) 是不够的:HorizontalScrollView 内部有正在运行的
     * fling/拖拽状态与上一次手势的坐标记录,如果不清掉,它会在后续帧里
     * 继续自行推进,把外部设置的位置覆盖掉。
     */
    public void abortScrolling() {
        fling(0);
        // smoothScrollBy(0,0) 会取消当前正在运行的平滑滚动/fling,
        // 比直接操作被隐藏的动画方法更稳妥
        smoothScrollBy(0, 0);
        // 合成一个取消事件,让父类清空拖拽相关状态
        android.view.MotionEvent cancel = android.view.MotionEvent.obtain(
                android.os.SystemClock.uptimeMillis(), android.os.SystemClock.uptimeMillis(),
                android.view.MotionEvent.ACTION_CANCEL, 0f, 0f, 0);
        try {
            super.onTouchEvent(cancel);
        } catch (Throwable ignored) {
        }
        cancel.recycle();
    }

    public boolean isSuppressScroll() {
        return suppressScroll;
    }

    /**
     * 在接下来的一段时间内,把滚动位置锁死在 target 上。
     *
     * 单次 scrollTo 抵不过尚未耗尽的 fling:松手后惯性可能在之后若干帧里
     * 继续推进,把设定值覆盖掉。这里用逐帧校正的方式彻底压住它。
     */
    public void pinScrollTo(int target, long durationMs) {
        pinnedScrollX = target;
        pinUntil = android.os.SystemClock.uptimeMillis() + durationMs;
        abortScrolling();
        scrollTo(target, 0);
        removeCallbacks(pinRunnable);
        post(pinRunnable);
    }

    /** 结束锁定;不改变当前位置。 */
    public void stopPinning() {
        pinUntil = 0L;
        removeCallbacks(pinRunnable);
    }

    public boolean isPinning() {
        return pinUntil != 0L;
    }

    private final Runnable pinRunnable = new Runnable() {
        @Override
        public void run() {
            if (pinUntil == 0L) {
                return;
            }
            if (android.os.SystemClock.uptimeMillis() >= pinUntil) {
                pinUntil = 0L;
                return;
            }
            if (getScrollX() != pinnedScrollX) {
                scrollTo(pinnedScrollX, 0);
            }
            post(this);
        }
    };

    @Override
    public void fling(int velocityX) {
        if (suppressScroll || pinUntil != 0L) {
            return;
        }
        super.fling(velocityX);
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent ev) {
        if (suppressScroll || pinUntil != 0L) {
            return true; // 吞掉事件,避免用户操作打断定位
        }
        return super.onTouchEvent(ev);
    }

    @Override
    public boolean onInterceptTouchEvent(android.view.MotionEvent ev) {
        if (suppressScroll || pinUntil != 0L) {
            return true;
        }
        return super.onInterceptTouchEvent(ev);
    }
}
