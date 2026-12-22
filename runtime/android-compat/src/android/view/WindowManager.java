// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

/**
 * The window manager (Context.WINDOW_SERVICE). The runtime has one display, the TV plane; windows of
 * their own (popups, overlays) are not supported, as there is no window system.
 */
public interface WindowManager extends ViewManager {
    Display getDefaultDisplay();

    void removeViewImmediate(View view);

    default WindowMetrics getCurrentWindowMetrics() {
        return new WindowMetrics(new android.graphics.Rect(0, 0, 1920, 1080), WindowInsets.CONSUMED);
    }

    default WindowMetrics getMaximumWindowMetrics() {
        return getCurrentWindowMetrics();
    }

    class LayoutParams extends ViewGroup.LayoutParams {
        public static final int TYPE_APPLICATION = 2, TYPE_APPLICATION_PANEL = 1000, TYPE_APPLICATION_SUB_PANEL = 1002;
        public static final int FLAG_DIM_BEHIND = 0x2, FLAG_NOT_FOCUSABLE = 0x8, FLAG_NOT_TOUCH_MODAL = 0x20,
                FLAG_KEEP_SCREEN_ON = 0x80, FLAG_LAYOUT_IN_SCREEN = 0x100, FLAG_FULLSCREEN = 0x400,
                FLAG_ALT_FOCUSABLE_IM = 0x20000, FLAG_SECURE = 0x2000, FLAG_HARDWARE_ACCELERATED = 0x01000000,
                FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS = 0x80000000;
        public static final int SOFT_INPUT_ADJUST_RESIZE = 0x10, SOFT_INPUT_ADJUST_PAN = 0x20, SOFT_INPUT_STATE_HIDDEN = 2;
        public static final int LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT = 0, LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES = 1;
        public int x, y, type = TYPE_APPLICATION, flags, format, gravity, windowAnimations, softInputMode,
                layoutInDisplayCutoutMode;
        public float dimAmount = 1f, alpha = 1f;
        public android.os.IBinder token;
        private CharSequence title = "";

        public LayoutParams() {
            super(MATCH_PARENT, MATCH_PARENT);
        }

        public LayoutParams(int type) {
            this();
            this.type = type;
        }

        public LayoutParams(int w, int h, int type, int flags, int format) {
            super(w, h);
            this.type = type;
            this.flags = flags;
            this.format = format;
        }

        public LayoutParams(int w, int h, int xpos, int ypos, int type, int flags, int format) {
            this(w, h, type, flags, format);
            x = xpos;
            y = ypos;
        }

        public final void setTitle(CharSequence title) { this.title = title == null ? "" : title; }
        public final CharSequence getTitle() { return title; }
        public void setFitInsetsTypes(int types) {}
        public void setFitInsetsSides(int sides) {}
    }

    /** The runtime's window manager. */
    static WindowManager csweb() {
        return Headless.INSTANCE;
    }

    final class Headless implements WindowManager {
        static final Headless INSTANCE = new Headless();

        @Override public Display getDefaultDisplay() { return Display.csweb(); }
        @Override public void addView(View view, ViewGroup.LayoutParams params) { throw org.csweb.compat.Unsupported.of("WindowManager.addView"); }
        @Override public void updateViewLayout(View view, ViewGroup.LayoutParams params) { throw org.csweb.compat.Unsupported.of("WindowManager.updateViewLayout"); }
        @Override public void removeView(View view) {}
        @Override public void removeViewImmediate(View view) {}
    }
}
