// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;

/** Android's default UI timings and distances (ViewConfiguration's constants), scaled by the TV plane's density. */
public class ViewConfiguration {
    private final float density;

    private ViewConfiguration(float density) {
        this.density = density;
    }

    public ViewConfiguration() {
        this(2f);
    }

    public static ViewConfiguration get(Context context) {
        return new ViewConfiguration(context.getResources().getDisplayMetrics().density);
    }

    private int dp(float v) {
        return (int) (v * density + 0.5f);
    }

    public static int getTapTimeout() { return 100; }
    public static int getDoubleTapTimeout() { return 300; }
    public static int getDoubleTapMinTime() { return 40; }
    public static int getLongPressTimeout() { return 400; }
    public static int getKeyRepeatTimeout() { return 400; }
    public static int getKeyRepeatDelay() { return 50; }
    public static int getPressedStateDuration() { return 64; }
    public static int getScrollBarFadeDuration() { return 250; }
    public static int getScrollDefaultDelay() { return 300; }
    public static float getScrollFriction() { return 0.015f; }
    public static long getZoomControlsTimeout() { return 3000; }
    public static long getGlobalActionKeyTimeout() { return 500; }
    public static int getMultiPressTimeout() { return 300; }
    public static int getEdgeSlop() { return 12; }
    public static int getTouchSlop() { return 8; }
    public static int getMinimumFlingVelocity() { return 50; }
    public static int getMaximumFlingVelocity() { return 8000; }

    public int getScaledTouchSlop() { return dp(8); }
    public int getScaledHoverSlop() { return dp(4); }
    public int getScaledPagingTouchSlop() { return dp(16); }
    public int getScaledDoubleTapSlop() { return dp(100); }
    public int getScaledWindowTouchSlop() { return dp(16); }
    public int getScaledEdgeSlop() { return dp(12); }
    public int getScaledMinimumFlingVelocity() { return dp(50); }
    public int getScaledMaximumFlingVelocity() { return dp(8000); }
    public int getScaledMinimumFlingVelocity(int inputDeviceId, int axis, int source) { return getScaledMinimumFlingVelocity(); }
    public int getScaledMaximumFlingVelocity(int inputDeviceId, int axis, int source) { return getScaledMaximumFlingVelocity(); }
    public float getScaledHorizontalScrollFactor() { return dp(64); }
    public float getScaledVerticalScrollFactor() { return dp(64); }
    public int getScaledHandwritingSlop() { return dp(2); }
    public int getScaledHandwritingGestureLineMargin() { return dp(16); }
    public int getScaledOverscrollDistance() { return 0; }
    public int getScaledOverflingDistance() { return dp(6); }
    public int getScaledScrollBarSize() { return dp(4); }
    public boolean hasPermanentMenuKey() { return false; }
    public boolean shouldShowMenuShortcutsWhenKeyboardPresent() { return false; }
}
