// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

/** The TV plane: the whole display, with no system bars. */
public class WindowMetrics {
    private final android.graphics.Rect bounds;
    private final WindowInsets insets;

    public WindowMetrics(android.graphics.Rect bounds, WindowInsets windowInsets) {
        this.bounds = bounds;
        this.insets = windowInsets;
    }

    public android.graphics.Rect getBounds() { return new android.graphics.Rect(bounds); }
    public WindowInsets getWindowInsets() { return insets; }
    public float getDensity() { return 2f; }
}
