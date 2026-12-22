// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: nothing is drawn in the runtime, so there is no surface to draw on.
package android.view;

public class Surface {
    public static final int ROTATION_0 = 0, ROTATION_90 = 1, ROTATION_180 = 2, ROTATION_270 = 3;

    public Surface() {}

    public Surface(android.graphics.SurfaceTexture surfaceTexture) {}

    public boolean isValid() { return false; }
    public void release() {}

    public android.graphics.Canvas lockCanvas(android.graphics.Rect inOutDirty) {
        throw org.csweb.compat.Unsupported.of("Surface drawing");
    }

    public android.graphics.Canvas lockHardwareCanvas() {
        throw org.csweb.compat.Unsupported.of("Surface drawing");
    }

    public void unlockCanvasAndPost(android.graphics.Canvas canvas) {}
}
