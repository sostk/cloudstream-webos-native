// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view;

public interface SurfaceHolder {
    void addCallback(android.view.SurfaceHolder.Callback p0);
    android.view.Surface getSurface();
    android.graphics.Rect getSurfaceFrame();
    void setFixedSize(int p0, int p1);
    void setFormat(int p0);
    void setSizeFromLayout();

    public static interface Callback {
    }
}
