// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** Android's immutable floating-point width and height (Compose's saved state lists it among the Bundle types). */
public final class SizeF {
    private final float width;
    private final float height;

    public SizeF(float width, float height) {
        if (Float.isNaN(width) || width < 0) throw new IllegalArgumentException("width must be finite and >= 0");
        if (Float.isNaN(height) || height < 0) throw new IllegalArgumentException("height must be finite and >= 0");
        this.width = width;
        this.height = height;
    }

    public float getWidth() { return width; }

    public float getHeight() { return height; }

    @Override public boolean equals(Object o) {
        return o instanceof SizeF && ((SizeF) o).width == width && ((SizeF) o).height == height;
    }

    @Override public int hashCode() { return Float.floatToIntBits(width) ^ Float.floatToIntBits(height); }

    @Override public String toString() { return width + "x" + height; }

    /** "WxH" or "W*H", as Android parses it. */
    public static SizeF parseSizeF(String s) throws NumberFormatException {
        if (s == null) throw new NullPointerException("string must not be null");
        int sep = s.indexOf('*');
        if (sep < 0) sep = s.indexOf('x');
        if (sep < 0) throw new NumberFormatException("Invalid SizeF: \"" + s + "\"");
        try {
            return new SizeF(Float.parseFloat(s.substring(0, sep)), Float.parseFloat(s.substring(sep + 1)));
        } catch (IllegalArgumentException e) {
            throw new NumberFormatException("Invalid SizeF: \"" + s + "\"");
        }
    }
}
