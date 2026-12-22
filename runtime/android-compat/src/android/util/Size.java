// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** Android's immutable width and height in pixels (Compose's saved state lists it among the Bundle types). */
public final class Size {
    private final int width;
    private final int height;

    public Size(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public int getWidth() { return width; }

    public int getHeight() { return height; }

    @Override public boolean equals(Object o) {
        return o instanceof Size && ((Size) o).width == width && ((Size) o).height == height;
    }

    @Override public int hashCode() {
        return height ^ ((width << (Integer.SIZE / 2)) | (width >>> (Integer.SIZE / 2)));
    }

    @Override public String toString() { return width + "x" + height; }

    /** "WxH" or "W*H", as Android parses it. */
    public static Size parseSize(String s) throws NumberFormatException {
        if (s == null) throw new NullPointerException("string must not be null");
        int sep = s.indexOf('*');
        if (sep < 0) sep = s.indexOf('x');
        if (sep < 0) throw new NumberFormatException("Invalid Size: \"" + s + "\"");
        try {
            return new Size(Integer.parseInt(s.substring(0, sep)), Integer.parseInt(s.substring(sep + 1)));
        } catch (NumberFormatException e) {
            throw new NumberFormatException("Invalid Size: \"" + s + "\"");
        }
    }
}
