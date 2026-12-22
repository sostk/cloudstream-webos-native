// SPDX-License-Identifier: GPL-3.0-or-later
// Space a window gives up at its edges, as Android's: insets per type (system bars, the keyboard, the
// cutout...), each visible or not, with the legacy system-window and stable views of them. The TV
// app's dialogs have no system bars or on-screen keyboard over them, so the view root gives CONSUMED,
// all none; views and AndroidX may still build and inset their own.
package android.view;

import android.graphics.Insets;
import android.graphics.Rect;

public final class WindowInsets {
    public static final WindowInsets CONSUMED = new WindowInsets(new Insets[Type.SIZE], new Insets[Type.SIZE], new boolean[Type.SIZE], null, true);

    public static final class Type {
        static final int FIRST = 1, STATUS_BARS = 1, NAVIGATION_BARS = 1 << 1, CAPTION_BAR = 1 << 2, IME = 1 << 3,
                SYSTEM_GESTURES = 1 << 4, MANDATORY_SYSTEM_GESTURES = 1 << 5, TAPPABLE_ELEMENT = 1 << 6,
                DISPLAY_CUTOUT = 1 << 7, WINDOW_DECOR = 1 << 8, SYSTEM_OVERLAYS = 1 << 9, LAST = SYSTEM_OVERLAYS;
        static final int SIZE = 10;

        private Type() {}

        static int indexOf(int type) {
            return Integer.numberOfTrailingZeros(type);
        }

        public static int statusBars() { return STATUS_BARS; }
        public static int navigationBars() { return NAVIGATION_BARS; }
        public static int captionBar() { return CAPTION_BAR; }
        public static int ime() { return IME; }
        public static int systemGestures() { return SYSTEM_GESTURES; }
        public static int mandatorySystemGestures() { return MANDATORY_SYSTEM_GESTURES; }
        public static int tappableElement() { return TAPPABLE_ELEMENT; }
        public static int displayCutout() { return DISPLAY_CUTOUT; }
        public static int systemOverlays() { return SYSTEM_OVERLAYS; }
        public static int systemBars() { return STATUS_BARS | NAVIGATION_BARS | CAPTION_BAR | SYSTEM_OVERLAYS; }
    }

    /** The types the legacy "system window" insets are made of, as Android's. */
    private static final int SYSTEM_WINDOW = Type.STATUS_BARS | Type.NAVIGATION_BARS | Type.CAPTION_BAR | Type.IME;

    private final Insets[] insets;
    private final Insets[] ignoringVisibility;
    private final boolean[] visible;
    private final DisplayCutout cutout;
    private final boolean consumed;

    private WindowInsets(Insets[] insets, Insets[] ignoringVisibility, boolean[] visible, DisplayCutout cutout, boolean consumed) {
        this.insets = insets;
        this.ignoringVisibility = ignoringVisibility;
        this.visible = visible;
        this.cutout = cutout;
        this.consumed = consumed;
    }

    public WindowInsets(WindowInsets src) {
        this(src.insets.clone(), src.ignoringVisibility.clone(), src.visible.clone(), src.cutout, src.consumed);
    }

    private static Insets union(Insets[] all, int typeMask) {
        Insets out = Insets.NONE;
        for (int i = 0; i < Type.SIZE; i++) {
            if ((typeMask & (1 << i)) != 0 && all[i] != null) out = Insets.max(out, all[i]);
        }
        return out;
    }

    public Insets getInsets(int typeMask) { return union(insets, typeMask); }

    public Insets getInsetsIgnoringVisibility(int typeMask) {
        if ((typeMask & Type.IME) != 0) throw new IllegalArgumentException("Unable to query the maximum insets for IME");
        return union(ignoringVisibility, typeMask);
    }

    public boolean isVisible(int typeMask) {
        for (int i = 0; i < Type.SIZE; i++) {
            if ((typeMask & (1 << i)) != 0 && !visible[i]) return false;
        }
        return true;
    }

    public Insets getSystemWindowInsets() { return getInsets(SYSTEM_WINDOW); }
    public int getSystemWindowInsetLeft() { return getSystemWindowInsets().left; }
    public int getSystemWindowInsetTop() { return getSystemWindowInsets().top; }
    public int getSystemWindowInsetRight() { return getSystemWindowInsets().right; }
    public int getSystemWindowInsetBottom() { return getSystemWindowInsets().bottom; }
    public boolean hasSystemWindowInsets() { return !getSystemWindowInsets().equals(Insets.NONE); }

    public Insets getStableInsets() { return union(ignoringVisibility, Type.systemBars()); }
    public int getStableInsetLeft() { return getStableInsets().left; }
    public int getStableInsetTop() { return getStableInsets().top; }
    public int getStableInsetRight() { return getStableInsets().right; }
    public int getStableInsetBottom() { return getStableInsets().bottom; }
    public boolean hasStableInsets() { return !getStableInsets().equals(Insets.NONE); }

    public Insets getSystemGestureInsets() { return getInsets(Type.SYSTEM_GESTURES); }
    public Insets getMandatorySystemGestureInsets() { return getInsets(Type.MANDATORY_SYSTEM_GESTURES); }
    public Insets getTappableElementInsets() { return getInsets(Type.TAPPABLE_ELEMENT); }
    public boolean hasInsets() { return hasSystemWindowInsets() || cutout != null; }

    public DisplayCutout getDisplayCutout() { return cutout; }
    public RoundedCorner getRoundedCorner(int position) { return null; }
    public Rect getPrivacyIndicatorBounds() { return null; }
    public java.util.List<Rect> getBoundingRects(int typeMask) { return java.util.Collections.emptyList(); }
    public java.util.List<Rect> getBoundingRectsIgnoringVisibility(int typeMask) { return java.util.Collections.emptyList(); }
    public boolean isRound() { return false; }
    public boolean isConsumed() { return consumed; }

    private WindowInsets without(int typeMask, boolean all) {
        Insets[] in = insets.clone();
        for (int i = 0; i < Type.SIZE; i++) if ((typeMask & (1 << i)) != 0) in[i] = null;
        return new WindowInsets(in, ignoringVisibility, visible, all ? null : cutout, all || consumed);
    }

    public WindowInsets consumeSystemWindowInsets() { return without(SYSTEM_WINDOW, false); }
    public WindowInsets consumeStableInsets() { return this; }
    public WindowInsets consumeDisplayCutout() { return new WindowInsets(insets, ignoringVisibility, visible, null, consumed); }

    public WindowInsets replaceSystemWindowInsets(int left, int top, int right, int bottom) {
        return new Builder(this).setSystemWindowInsets(Insets.of(left, top, right, bottom)).build();
    }

    public WindowInsets replaceSystemWindowInsets(Rect r) {
        return replaceSystemWindowInsets(r.left, r.top, r.right, r.bottom);
    }

    /** Each type's insets reduced by the given amounts (as a child placed inside them sees them). */
    public WindowInsets inset(int left, int top, int right, int bottom) {
        Insets by = Insets.of(left, top, right, bottom);
        Insets[] in = insets.clone(), ign = ignoringVisibility.clone();
        for (int i = 0; i < Type.SIZE; i++) {
            if (in[i] != null) in[i] = Insets.max(Insets.NONE, Insets.subtract(in[i], by));
            if (ign[i] != null) ign[i] = Insets.max(Insets.NONE, Insets.subtract(ign[i], by));
        }
        return new WindowInsets(in, ign, visible, cutout, consumed);
    }

    public WindowInsets inset(Insets insets) {
        return inset(insets.left, insets.top, insets.right, insets.bottom);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof WindowInsets)) return false;
        WindowInsets w = (WindowInsets) o;
        for (int i = 0; i < Type.SIZE; i++) {
            if (!java.util.Objects.equals(insets[i], w.insets[i]) || visible[i] != w.visible[i]) return false;
        }
        return consumed == w.consumed && java.util.Objects.equals(cutout, w.cutout);
    }

    @Override
    public int hashCode() {
        return java.util.Arrays.hashCode(insets) * 31 + java.util.Arrays.hashCode(visible) + (consumed ? 1 : 0);
    }

    @Override
    public String toString() {
        return "WindowInsets{systemWindowInsets=" + getSystemWindowInsets() + (consumed ? " consumed" : "") + "}";
    }

    public static final class Builder {
        private final Insets[] insets;
        private final Insets[] ignoringVisibility;
        private final boolean[] visible;
        private DisplayCutout cutout;

        public Builder() {
            insets = new Insets[Type.SIZE];
            ignoringVisibility = new Insets[Type.SIZE];
            visible = new boolean[Type.SIZE];
            java.util.Arrays.fill(visible, true);
        }

        public Builder(WindowInsets src) {
            insets = src.insets.clone();
            ignoringVisibility = src.ignoringVisibility.clone();
            visible = src.visible.clone();
            cutout = src.cutout;
        }

        public Builder setInsets(int typeMask, Insets value) {
            for (int i = 0; i < Type.SIZE; i++) if ((typeMask & (1 << i)) != 0) insets[i] = value;
            return this;
        }

        public Builder setInsetsIgnoringVisibility(int typeMask, Insets value) {
            if ((typeMask & Type.IME) != 0) throw new IllegalArgumentException("Maximum inset not available for IME");
            for (int i = 0; i < Type.SIZE; i++) if ((typeMask & (1 << i)) != 0) ignoringVisibility[i] = value;
            return this;
        }

        public Builder setVisible(int typeMask, boolean v) {
            for (int i = 0; i < Type.SIZE; i++) if ((typeMask & (1 << i)) != 0) visible[i] = v;
            return this;
        }

        /** As Android's: the legacy system-window insets become the status (top) and navigation bars'. */
        public Builder setSystemWindowInsets(Insets value) {
            insets[Type.indexOf(Type.STATUS_BARS)] = Insets.of(0, value.top, 0, 0);
            insets[Type.indexOf(Type.NAVIGATION_BARS)] = Insets.of(value.left, 0, value.right, value.bottom);
            insets[Type.indexOf(Type.CAPTION_BAR)] = null;
            insets[Type.indexOf(Type.IME)] = null;
            return this;
        }

        public Builder setStableInsets(Insets value) {
            ignoringVisibility[Type.indexOf(Type.STATUS_BARS)] = Insets.of(0, value.top, 0, 0);
            ignoringVisibility[Type.indexOf(Type.NAVIGATION_BARS)] = Insets.of(value.left, 0, value.right, value.bottom);
            return this;
        }

        public Builder setSystemGestureInsets(Insets value) { return setInsets(Type.SYSTEM_GESTURES, value); }
        public Builder setMandatorySystemGestureInsets(Insets value) { return setInsets(Type.MANDATORY_SYSTEM_GESTURES, value); }
        public Builder setTappableElementInsets(Insets value) { return setInsets(Type.TAPPABLE_ELEMENT, value); }
        public Builder setDisplayCutout(DisplayCutout displayCutout) { cutout = displayCutout; return this; }
        public Builder setRoundedCorner(int position, RoundedCorner roundedCorner) { return this; }
        public Builder setPrivacyIndicatorBounds(Rect bounds) { return this; }
        public Builder setBoundingRects(int typeMask, java.util.List<Rect> rects) { return this; }
        public Builder setBoundingRectsIgnoringVisibility(int typeMask, java.util.List<Rect> rects) { return this; }

        public WindowInsets build() {
            return new WindowInsets(insets.clone(), ignoringVisibility.clone(), visible.clone(), cutout, false);
        }
    }
}
