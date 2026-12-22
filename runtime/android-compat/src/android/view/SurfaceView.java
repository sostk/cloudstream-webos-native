// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: nothing is drawn in the runtime, so this view has no surface (and none is ever available).
package android.view;

public class SurfaceView extends View {
    public SurfaceView(android.content.Context context) {
        super(context);
    }

    public SurfaceView(android.content.Context context, android.util.AttributeSet attrs) {
        super(context, attrs);
    }


    public SurfaceHolder getHolder() { return null; }
    public void setZOrderOnTop(boolean onTop) {}
    public void setZOrderMediaOverlay(boolean isMediaOverlay) {}
}
