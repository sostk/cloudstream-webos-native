// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view;

public class GestureDetector {
    public GestureDetector(android.content.Context p0, android.view.GestureDetector.OnGestureListener p1) {}
    public GestureDetector(android.content.Context p0, android.view.GestureDetector.OnGestureListener p1, android.os.Handler p2) {}
    public boolean isLongpressEnabled() { return false; }
    public boolean onTouchEvent(android.view.MotionEvent p0) { return false; }
    public void setIsLongpressEnabled(boolean p0) {}
    public void setOnDoubleTapListener(android.view.GestureDetector.OnDoubleTapListener p0) {}
    public GestureDetector() {}

    public static class OnDoubleTapListener {
        public OnDoubleTapListener() {}
    }

    public static interface OnGestureListener {
    }
}
