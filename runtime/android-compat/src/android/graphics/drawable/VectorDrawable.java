// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

/**
 * A <vector> drawable resource, by name and size only: nothing is drawn in the runtime. AppCompat checks
 * that vector resources load as this class (ResourceManagerInternal.checkVectorDrawableSetup).
 */
public class VectorDrawable extends Drawable {
    private final String name;
    private final int width, height;

    public VectorDrawable() {
        this(null, -1, -1);
    }

    /** The runtime's: a vector resource's name and its intrinsic size in px. */
    public VectorDrawable(String name, int width, int height) {
        this.name = name;
        this.width = width;
        this.height = height;
    }

    public String cswebName() {
        return name;
    }

    @Override public int getIntrinsicWidth() { return width; }
    @Override public int getIntrinsicHeight() { return height; }

    @Override
    public String toString() {
        return "VectorDrawable(" + name + ")";
    }
}
