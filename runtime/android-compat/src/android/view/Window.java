// SPDX-License-Identifier: GPL-3.0-or-later
// A dialog's window (Dialog.getWindow). There is no window: the native app shows the dialog as its own
// card, so flags, size, background and keyboard mode are kept and change nothing.
package android.view;

import android.graphics.drawable.Drawable;

public class Window {
    private int flags, softInputMode, width = -2, height = -2, gravity;
    private Drawable background;
    private boolean decorFitsSystemWindows = true;
    private float dimAmount = 0.6f;

    public void addFlags(int flags) { this.flags |= flags; }
    public void clearFlags(int flags) { this.flags &= ~flags; }
    public void setFlags(int flags, int mask) { this.flags = (this.flags & ~mask) | (flags & mask); }
    public int getFlags() { return flags; }

    public void setLayout(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public void setBackgroundDrawable(Drawable drawable) { background = drawable; }
    public void setBackgroundDrawableResource(int resId) {}
    public void setSoftInputMode(int mode) { softInputMode = mode; }
    public void setDecorFitsSystemWindows(boolean fits) { decorFitsSystemWindows = fits; }
    public void setGravity(int gravity) { this.gravity = gravity; }
    public void setDimAmount(float amount) { dimAmount = amount; }
    public void setWindowAnimations(int resId) {}
    public void setStatusBarColor(int color) {}
    public void setNavigationBarColor(int color) {}
}
