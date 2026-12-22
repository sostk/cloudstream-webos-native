// SPDX-License-Identifier: GPL-3.0-or-later
// The headless runtime has no graphics stack: a drawable keeps its state (bounds, state set, alpha,
// colour filter, callback) and draws nothing. Resources.getDrawable returns a named placeholder
// (org.csweb.compat.res.ResourceDrawable) that views keep.
package android.graphics.drawable;

import android.graphics.Rect;

public abstract class Drawable {
    public interface Callback {
        void invalidateDrawable(Drawable who);

        void scheduleDrawable(Drawable who, Runnable what, long when);

        void unscheduleDrawable(Drawable who, Runnable what);
    }

    public abstract static class ConstantState {
        public abstract Drawable newDrawable();

        public Drawable newDrawable(android.content.res.Resources res) {
            return newDrawable();
        }

        public Drawable newDrawable(android.content.res.Resources res, android.content.res.Resources.Theme theme) {
            return newDrawable(res);
        }

        public abstract int getChangingConfigurations();

        public boolean canApplyTheme() {
            return false;
        }
    }

    private static final int[] EMPTY_STATE = new int[0];
    private final Rect bounds = new Rect();
    private int[] state = EMPTY_STATE;
    private int changingConfigurations, alpha = 255, level;
    private boolean visible = true;
    private java.lang.ref.WeakReference<Callback> callback;
    private android.graphics.ColorFilter colorFilter;

    public void draw(android.graphics.Canvas canvas) {}

    public void setBounds(int left, int top, int right, int bottom) {
        if (bounds.left != left || bounds.top != top || bounds.right != right || bounds.bottom != bottom) {
            bounds.set(left, top, right, bottom);
            onBoundsChange(bounds);
        }
    }

    public void setBounds(Rect r) {
        setBounds(r.left, r.top, r.right, r.bottom);
    }

    public final Rect getBounds() {
        return new Rect(bounds);
    }

    public final void copyBounds(Rect bounds) {
        bounds.set(this.bounds.left, this.bounds.top, this.bounds.right, this.bounds.bottom);
    }

    protected void onBoundsChange(Rect bounds) {}

    public int getIntrinsicWidth() { return -1; }
    public int getIntrinsicHeight() { return -1; }
    public int getMinimumWidth() { return Math.max(0, getIntrinsicWidth()); }
    public int getMinimumHeight() { return Math.max(0, getIntrinsicHeight()); }
    public boolean getPadding(Rect padding) { padding.set(0, 0, 0, 0); return false; }

    public boolean isStateful() { return false; }

    public boolean setState(int[] stateSet) {
        if (!java.util.Arrays.equals(state, stateSet)) {
            state = stateSet == null ? EMPTY_STATE : stateSet;
            return onStateChange(state);
        }
        return false;
    }

    public int[] getState() { return state; }
    protected boolean onStateChange(int[] state) { return false; }
    public void jumpToCurrentState() {}
    public Drawable getCurrent() { return this; }

    public final boolean setLevel(int level) {
        if (this.level != level) {
            this.level = level;
            return onLevelChange(level);
        }
        return false;
    }

    public final int getLevel() { return level; }
    protected boolean onLevelChange(int level) { return false; }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = this.visible != visible;
        this.visible = visible;
        return changed;
    }

    public final boolean isVisible() { return visible; }

    public void setAlpha(int alpha) { this.alpha = alpha; }
    public int getAlpha() { return alpha; }
    public void setColorFilter(android.graphics.ColorFilter colorFilter) { this.colorFilter = colorFilter; }
    public void setColorFilter(int color, android.graphics.PorterDuff.Mode mode) {}
    public android.graphics.ColorFilter getColorFilter() { return colorFilter; }
    public void clearColorFilter() { colorFilter = null; }
    public void setTint(int tintColor) {}
    public void setTintList(android.content.res.ColorStateList tint) {}
    public void setTintMode(android.graphics.PorterDuff.Mode tintMode) {}
    public void setHotspot(float x, float y) {}
    public void setHotspotBounds(int left, int top, int right, int bottom) {}
    public void setAutoMirrored(boolean mirrored) {}
    public boolean isAutoMirrored() { return false; }
    public void setDither(boolean dither) {}
    public void setFilterBitmap(boolean filter) {}
    public boolean setLayoutDirection(int layoutDirection) { return false; }
    public int getLayoutDirection() { return 0; }
    /** PixelFormat.TRANSLUCENT: nothing is known to be opaque. */
    public int getOpacity() { return -3; }

    public void setChangingConfigurations(int configs) { changingConfigurations = configs; }
    public int getChangingConfigurations() { return changingConfigurations; }
    public ConstantState getConstantState() { return null; }
    public Drawable mutate() { return this; }

    public final void setCallback(Callback cb) { callback = cb == null ? null : new java.lang.ref.WeakReference<>(cb); }
    public Callback getCallback() { return callback == null ? null : callback.get(); }

    public void invalidateSelf() {
        Callback cb = getCallback();
        if (cb != null) cb.invalidateDrawable(this);
    }

    public void scheduleSelf(Runnable what, long when) {
        Callback cb = getCallback();
        if (cb != null) cb.scheduleDrawable(this, what, when);
    }

    public void unscheduleSelf(Runnable what) {
        Callback cb = getCallback();
        if (cb != null) cb.unscheduleDrawable(this, what);
    }
}
