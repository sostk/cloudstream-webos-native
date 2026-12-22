// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/**
 * Android's Paint: the drawing state is kept (nothing is drawn). Text is measured approximately, with
 * no font: each character advances half the text size, and the font metrics are Roboto's proportions.
 * Only layout depends on these numbers (how a headless Compose screen wraps text, which the native app
 * then draws with its own font), so close is enough.
 */
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 0x01, FILTER_BITMAP_FLAG = 0x02, DITHER_FLAG = 0x04,
            UNDERLINE_TEXT_FLAG = 0x08, STRIKE_THRU_TEXT_FLAG = 0x10, FAKE_BOLD_TEXT_FLAG = 0x20,
            LINEAR_TEXT_FLAG = 0x40, SUBPIXEL_TEXT_FLAG = 0x80, EMBEDDED_BITMAP_TEXT_FLAG = 0x400;
    public static final int HINTING_OFF = 0, HINTING_ON = 1;
    public static final int CURSOR_AFTER = 0, CURSOR_AT_OR_AFTER = 1, CURSOR_BEFORE = 2, CURSOR_AT_OR_BEFORE = 3, CURSOR_AT = 4;

    /** Advance of one character, in text sizes. */
    static final float ADVANCE = 0.5f;
    static final float ASCENT = -0.928f, DESCENT = 0.244f, TOP = -1.057f, BOTTOM = 0.271f;

    public enum Cap { BUTT, ROUND, SQUARE }

    public enum Join { MITER, ROUND, BEVEL }

    public enum Style { FILL, STROKE, FILL_AND_STROKE }

    public enum Align { LEFT, CENTER, RIGHT }

    public static class FontMetrics {
        public float top, ascent, descent, bottom, leading;
    }

    public static class FontMetricsInt {
        public int top, ascent, descent, bottom, leading;

        @Override
        public String toString() {
            return "FontMetricsInt: top=" + top + " ascent=" + ascent + " descent=" + descent + " bottom=" + bottom + " leading=" + leading;
        }
    }

    private int flags, hinting, color = 0xff000000;
    private float textSize = 12, textScaleX = 1, textSkewX, letterSpacing, strokeWidth, strokeMiter = 4;
    private Style style = Style.FILL;
    private Cap cap = Cap.BUTT;
    private Join join = Join.MITER;
    private Align align = Align.LEFT;
    private Typeface typeface;
    private Shader shader;
    private ColorFilter colorFilter;
    private PathEffect pathEffect;
    private MaskFilter maskFilter;
    private Xfermode xfermode;
    private BlendMode blendMode;
    private java.util.Locale locale = java.util.Locale.getDefault();
    private String fontFeatureSettings, fontVariationSettings;

    public Paint() {}

    public Paint(int flags) {
        this.flags = flags;
    }

    public Paint(Paint p) {
        set(p);
    }

    // Decoration metrics as fractions of the text size (Roboto's): no fonts are read in the runtime.
    private boolean elegantTextHeight;
    public boolean isElegantTextHeight() { return elegantTextHeight; }
    public void setElegantTextHeight(boolean elegant) { elegantTextHeight = elegant; }

    public float getUnderlinePosition() { return textSize * 0.1f; }
    public float getUnderlineThickness() { return textSize / 18f; }
    public float getStrikeThruPosition() { return -textSize * 0.25f; }
    public float getStrikeThruThickness() { return textSize / 18f; }

    public void set(Paint p) {
        if (p == null || p == this) return;
        flags = p.flags; hinting = p.hinting; color = p.color; textSize = p.textSize; textScaleX = p.textScaleX;
        textSkewX = p.textSkewX; letterSpacing = p.letterSpacing; strokeWidth = p.strokeWidth; strokeMiter = p.strokeMiter;
        style = p.style; cap = p.cap; join = p.join; align = p.align; typeface = p.typeface; shader = p.shader;
        colorFilter = p.colorFilter; pathEffect = p.pathEffect; maskFilter = p.maskFilter; xfermode = p.xfermode;
        blendMode = p.blendMode; locale = p.locale; fontFeatureSettings = p.fontFeatureSettings;
        fontVariationSettings = p.fontVariationSettings;
    }

    public void reset() {
        set(new Paint());
    }

    public int getFlags() { return flags; }
    public void setFlags(int flags) { this.flags = flags; }
    public int getHinting() { return hinting; }
    public void setHinting(int mode) { hinting = mode; }
    private void flag(int f, boolean on) { flags = on ? flags | f : flags & ~f; }
    public boolean isAntiAlias() { return (flags & ANTI_ALIAS_FLAG) != 0; }
    public void setAntiAlias(boolean aa) { flag(ANTI_ALIAS_FLAG, aa); }
    public boolean isFilterBitmap() { return (flags & FILTER_BITMAP_FLAG) != 0; }
    public void setFilterBitmap(boolean filter) { flag(FILTER_BITMAP_FLAG, filter); }
    public void setDither(boolean dither) { flag(DITHER_FLAG, dither); }
    public void setUnderlineText(boolean on) { flag(UNDERLINE_TEXT_FLAG, on); }
    public void setStrikeThruText(boolean on) { flag(STRIKE_THRU_TEXT_FLAG, on); }
    public void setFakeBoldText(boolean on) { flag(FAKE_BOLD_TEXT_FLAG, on); }
    public boolean isUnderlineText() { return (flags & UNDERLINE_TEXT_FLAG) != 0; }
    public boolean isStrikeThruText() { return (flags & STRIKE_THRU_TEXT_FLAG) != 0; }

    public int getColor() { return color; }
    public void setColor(int color) { this.color = color; }
    public long getColorLong() { return ((long) color & 0xffffffffL) << 32; }
    public void setColor(long color) { this.color = (int) (color >>> 32); }
    public int getAlpha() { return color >>> 24; }
    public void setAlpha(int a) { color = (color & 0x00ffffff) | ((a & 0xff) << 24); }
    public void setARGB(int a, int r, int g, int b) { color = (a << 24) | (r << 16) | (g << 8) | b; }

    public Style getStyle() { return style; }
    public void setStyle(Style style) { this.style = style; }
    public Cap getStrokeCap() { return cap; }
    public void setStrokeCap(Cap cap) { this.cap = cap; }
    public Join getStrokeJoin() { return join; }
    public void setStrokeJoin(Join join) { this.join = join; }
    public float getStrokeWidth() { return strokeWidth; }
    public void setStrokeWidth(float width) { strokeWidth = width; }
    public float getStrokeMiter() { return strokeMiter; }
    public void setStrokeMiter(float miter) { strokeMiter = miter; }
    public Align getTextAlign() { return align; }
    public void setTextAlign(Align align) { this.align = align; }

    public Shader getShader() { return shader; }
    public Shader setShader(Shader shader) { return this.shader = shader; }
    public ColorFilter getColorFilter() { return colorFilter; }
    public ColorFilter setColorFilter(ColorFilter filter) { return colorFilter = filter; }
    public PathEffect getPathEffect() { return pathEffect; }
    public PathEffect setPathEffect(PathEffect effect) { return pathEffect = effect; }
    public MaskFilter getMaskFilter() { return maskFilter; }
    public MaskFilter setMaskFilter(MaskFilter filter) { return maskFilter = filter; }
    public Xfermode getXfermode() { return xfermode; }
    public Xfermode setXfermode(Xfermode mode) { return xfermode = mode; }
    public BlendMode getBlendMode() { return blendMode; }
    public void setBlendMode(BlendMode mode) { blendMode = mode; }
    public void setShadowLayer(float radius, float dx, float dy, int shadowColor) {}
    public void clearShadowLayer() {}

    public Typeface getTypeface() { return typeface; }
    public Typeface setTypeface(Typeface typeface) { return this.typeface = typeface; }
    public float getTextSize() { return textSize; }
    public void setTextSize(float size) { if (size > 0) textSize = size; }
    public float getTextScaleX() { return textScaleX; }
    public void setTextScaleX(float scaleX) { textScaleX = scaleX; }
    public float getTextSkewX() { return textSkewX; }
    public void setTextSkewX(float skewX) { textSkewX = skewX; }
    public float getLetterSpacing() { return letterSpacing; }
    public void setLetterSpacing(float spacing) { letterSpacing = spacing; }
    public java.util.Locale getTextLocale() { return locale; }
    public void setTextLocale(java.util.Locale locale) { if (locale != null) this.locale = locale; }
    public void setTextLocales(android.os.LocaleList locales) {
        if (locales != null && !locales.isEmpty()) locale = locales.get(0);
    }
    public String getFontFeatureSettings() { return fontFeatureSettings; }
    public void setFontFeatureSettings(String settings) { fontFeatureSettings = settings; }
    public String getFontVariationSettings() { return fontVariationSettings; }
    public boolean setFontVariationSettings(String settings) { fontVariationSettings = settings; return true; }

    // --- text metrics (approximate, see above) ---

    /** Width of one character (code unit), with letter spacing and horizontal scale. */
    float advance() {
        return textSize * (ADVANCE + letterSpacing) * textScaleX;
    }

    public float ascent() { return textSize * ASCENT; }
    public float descent() { return textSize * DESCENT; }

    public float getFontMetrics(FontMetrics m) {
        if (m != null) {
            m.top = textSize * TOP; m.ascent = ascent(); m.descent = descent(); m.bottom = textSize * BOTTOM; m.leading = 0;
        }
        return descent() - ascent();
    }

    public FontMetrics getFontMetrics() {
        FontMetrics m = new FontMetrics();
        getFontMetrics(m);
        return m;
    }

    public int getFontMetricsInt(FontMetricsInt m) {
        if (m != null) {
            m.top = (int) Math.floor(textSize * TOP); m.ascent = Math.round(ascent()); m.descent = Math.round(descent());
            m.bottom = (int) Math.ceil(textSize * BOTTOM); m.leading = 0;
        }
        return Math.round(descent()) - Math.round(ascent());
    }

    public FontMetricsInt getFontMetricsInt() {
        FontMetricsInt m = new FontMetricsInt();
        getFontMetricsInt(m);
        return m;
    }

    public float getFontSpacing() { return getFontMetrics(null); }

    public float measureText(String text) { return text == null ? 0 : text.length() * advance(); }
    public float measureText(String text, int start, int end) { return (end - start) * advance(); }
    public float measureText(CharSequence text, int start, int end) { return (end - start) * advance(); }
    public float measureText(char[] text, int index, int count) { return count * advance(); }

    public int getTextWidths(CharSequence text, int start, int end, float[] widths) {
        for (int i = 0; i < end - start; i++) widths[i] = advance();
        return end - start;
    }

    public int getTextWidths(String text, float[] widths) { return getTextWidths(text, 0, text.length(), widths); }

    public float getRunAdvance(CharSequence text, int start, int end, int contextStart, int contextEnd, boolean isRtl, int offset) {
        return (offset - start) * advance();
    }

    public float getRunAdvance(char[] text, int start, int end, int contextStart, int contextEnd, boolean isRtl, int offset) {
        return (offset - start) * advance();
    }

    public int getOffsetForAdvance(CharSequence text, int start, int end, int contextStart, int contextEnd, boolean isRtl, float advance) {
        return Math.max(start, Math.min(end, start + Math.round(advance / Math.max(advance(), 1e-3f))));
    }

    public int getTextRunCursor(CharSequence text, int contextStart, int contextEnd, boolean isRtl, int offset, int cursorOpt) {
        return Math.max(contextStart, Math.min(contextEnd, offset));
    }

    public void getTextBounds(String text, int start, int end, Rect bounds) {
        bounds.set(0, Math.round(ascent()), Math.round((end - start) * advance()), Math.round(descent()));
    }

    public void getTextBounds(CharSequence text, int start, int end, Rect bounds) {
        bounds.set(0, Math.round(ascent()), Math.round((end - start) * advance()), Math.round(descent()));
    }

    public boolean hasGlyph(String string) { return true; }
}
