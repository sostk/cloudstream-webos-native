// SPDX-License-Identifier: GPL-3.0-or-later
// Font faces as plugins set them on their settings text (Typeface.DEFAULT_BOLD). The style is kept;
// there are no fonts in the runtime and the native app chooses its own.
package android.graphics;

public class Typeface {
    public static final int NORMAL = 0, BOLD = 1, ITALIC = 2, BOLD_ITALIC = 3;
    public static final Typeface DEFAULT = new Typeface("sans-serif", NORMAL);
    public static final Typeface DEFAULT_BOLD = new Typeface("sans-serif", BOLD);
    public static final Typeface SANS_SERIF = new Typeface("sans-serif", NORMAL);
    public static final Typeface SERIF = new Typeface("serif", NORMAL);
    public static final Typeface MONOSPACE = new Typeface("monospace", NORMAL);

    private final String family;
    private final int style;

    private Typeface(String family, int style) {
        this.family = family;
        this.style = style;
    }

    public static Typeface create(String familyName, int style) {
        return new Typeface(familyName == null ? "sans-serif" : familyName, style);
    }

    public static Typeface create(Typeface family, int style) {
        return new Typeface(family == null ? "sans-serif" : family.family, style);
    }

    public static Typeface create(Typeface family, int weight, boolean italic) {
        return new Typeface(family == null ? "sans-serif" : family.family, (weight >= 600 ? BOLD : NORMAL) | (italic ? ITALIC : 0));
    }

    public static Typeface defaultFromStyle(int style) {
        return create(DEFAULT, style);
    }

    public int getStyle() { return style; }
    public final boolean isBold() { return (style & BOLD) != 0; }
    public final boolean isItalic() { return (style & ITALIC) != 0; }
}
