// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: nothing is drawn in the runtime, so this view has no surface (and none is ever available).
package android.view;

public class TextureView extends View {
    public TextureView(android.content.Context context) {
        super(context);
    }

    public TextureView(android.content.Context context, android.util.AttributeSet attrs) {
        super(context, attrs);
    }

    public interface SurfaceTextureListener {
        void onSurfaceTextureAvailable(android.graphics.SurfaceTexture surface, int width, int height);
        void onSurfaceTextureSizeChanged(android.graphics.SurfaceTexture surface, int width, int height);
        boolean onSurfaceTextureDestroyed(android.graphics.SurfaceTexture surface);
        void onSurfaceTextureUpdated(android.graphics.SurfaceTexture surface);
    }

    public void setSurfaceTextureListener(SurfaceTextureListener listener) {}
    public boolean isAvailable() { return false; }
    public android.graphics.SurfaceTexture getSurfaceTexture() { return null; }

}
