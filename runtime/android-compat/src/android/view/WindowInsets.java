// SPDX-License-Identifier: GPL-3.0-or-later
// Space a window gives up at its edges. The TV app's dialogs have no system bars or on-screen keyboard
// over them, so every inset is none.
package android.view;

import android.graphics.Insets;

public final class WindowInsets {
    public static final WindowInsets CONSUMED = new WindowInsets();

    public static final class Type {
        private Type() {}

        public static int statusBars() { return 1; }
        public static int navigationBars() { return 1 << 1; }
        public static int captionBar() { return 1 << 2; }
        public static int systemBars() { return statusBars() | navigationBars() | captionBar(); }
        public static int ime() { return 1 << 3; }
        public static int displayCutout() { return 1 << 7; }
    }

    public Insets getInsets(int typeMask) { return Insets.NONE; }
    public boolean isVisible(int typeMask) { return false; }
    public int getSystemWindowInsetTop() { return 0; }
    public int getSystemWindowInsetBottom() { return 0; }
    public int getSystemWindowInsetLeft() { return 0; }
    public int getSystemWindowInsetRight() { return 0; }
}
