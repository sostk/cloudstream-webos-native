// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view;

public class DisplayCutout {
    public DisplayCutout(android.graphics.Insets p0, android.graphics.Rect p1, android.graphics.Rect p2, android.graphics.Rect p3, android.graphics.Rect p4) {}
    public DisplayCutout(android.graphics.Insets p0, android.graphics.Rect p1, android.graphics.Rect p2, android.graphics.Rect p3, android.graphics.Rect p4, android.graphics.Insets p5) {}
    public DisplayCutout(android.graphics.Rect p0, java.util.List<android.graphics.Rect> p1) {}
    public java.util.List<android.graphics.Rect> getBoundingRects() { return new java.util.ArrayList<>(); }
    public android.graphics.Path getCutoutPath() { return null; }
    public int getSafeInsetBottom() { return 0; }
    public int getSafeInsetLeft() { return 0; }
    public int getSafeInsetRight() { return 0; }
    public int getSafeInsetTop() { return 0; }
    public android.graphics.Insets getWaterfallInsets() { return null; }
    public DisplayCutout() {}

    public static class Builder {
        public Builder() {}
        public android.view.DisplayCutout build() { return null; }
        public android.view.DisplayCutout.Builder setBoundingRectBottom(android.graphics.Rect p0) { return this; }
        public android.view.DisplayCutout.Builder setBoundingRectLeft(android.graphics.Rect p0) { return this; }
        public android.view.DisplayCutout.Builder setBoundingRectRight(android.graphics.Rect p0) { return this; }
        public android.view.DisplayCutout.Builder setBoundingRectTop(android.graphics.Rect p0) { return this; }
        public android.view.DisplayCutout.Builder setCutoutPath(android.graphics.Path p0) { return this; }
        public android.view.DisplayCutout.Builder setSafeInsets(android.graphics.Insets p0) { return this; }
        public android.view.DisplayCutout.Builder setWaterfallInsets(android.graphics.Insets p0) { return this; }
    }
}
