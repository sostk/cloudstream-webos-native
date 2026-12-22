// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.Layout). A laid-out text's lines; the runtime's
// layouts (StaticLayout, BoringLayout) measure with Paint's approximate metrics, as the runtime has
// no fonts: widths and line breaks are estimates, and nothing is drawn.
package android.text;

public abstract class Layout {
    public enum Alignment { ALIGN_NORMAL, ALIGN_OPPOSITE, ALIGN_CENTER, ALIGN_LEFT, ALIGN_RIGHT }

    public static final int DIR_LEFT_TO_RIGHT = 1, DIR_RIGHT_TO_LEFT = -1;
    public static final int BREAK_STRATEGY_SIMPLE = 0, BREAK_STRATEGY_HIGH_QUALITY = 1, BREAK_STRATEGY_BALANCED = 2;
    public static final int HYPHENATION_FREQUENCY_NONE = 0, HYPHENATION_FREQUENCY_NORMAL = 1, HYPHENATION_FREQUENCY_FULL = 2;
    public static final int JUSTIFICATION_MODE_NONE = 0, JUSTIFICATION_MODE_INTER_WORD = 1;

    private final CharSequence text;
    private final TextPaint paint;
    private final int width;
    private final Alignment alignment;
    private final float spacingMult, spacingAdd;

    protected Layout(CharSequence text, TextPaint paint, int width, Alignment align, float spacingMult, float spacingAdd) {
        if (width < 0) throw new IllegalArgumentException("Layout: " + width + " < 0");
        this.text = text;
        this.paint = paint;
        this.width = width;
        this.alignment = align;
        this.spacingMult = spacingMult;
        this.spacingAdd = spacingAdd;
    }

    public static float getDesiredWidth(CharSequence source, TextPaint paint) {
        return getDesiredWidth(source, 0, source.length(), paint);
    }

    /** The widest paragraph of source[start, end), as Android's. */
    public static float getDesiredWidth(CharSequence source, int start, int end, TextPaint paint) {
        float widest = 0;
        int lineStart = start;
        for (int i = start; i <= end; i++) {
            if (i == end || source.charAt(i) == '\n') {
                widest = Math.max(widest, paint.measureText(source, lineStart, i));
                lineStart = i + 1;
            }
        }
        return widest;
    }

    public final CharSequence getText() { return text; }
    public final TextPaint getPaint() { return paint; }
    public final int getWidth() { return width; }
    public int getEllipsizedWidth() { return width; }
    public final Alignment getAlignment() { return alignment; }
    public final float getSpacingMultiplier() { return spacingMult; }
    public final float getSpacingAdd() { return spacingAdd; }

    public abstract int getLineCount();
    public abstract int getLineTop(int line);
    public abstract int getLineDescent(int line);
    public abstract int getLineStart(int line);
    public abstract int getParagraphDirection(int line);
    public abstract boolean getLineContainsTab(int line);
    public abstract int getTopPadding();
    public abstract int getBottomPadding();
    public abstract int getEllipsisStart(int line);
    public abstract int getEllipsisCount(int line);

    public int getHeight() { return getLineTop(getLineCount()); }
    public final int getLineEnd(int line) { return getLineStart(line + 1); }
    public final int getLineBottom(int line) { return getLineTop(line + 1); }
    public final int getLineBaseline(int line) { return getLineTop(line + 1) - getLineDescent(line); }
    public final int getLineAscent(int line) { return getLineTop(line) - (getLineTop(line + 1) - getLineDescent(line)); }
    public int getLineVisibleEnd(int line) {
        int end = getLineEnd(line), start = getLineStart(line);
        while (end > start && Character.isWhitespace(text.charAt(end - 1))) end--;
        return end;
    }

    public float getLineWidth(int line) {
        return paint.measureText(text, getLineStart(line), getLineVisibleEnd(line));
    }

    public float getLineMax(int line) { return getLineWidth(line); }

    private float lineOffset(int line) {
        float free = width - getLineWidth(line);
        boolean rtl = getParagraphDirection(line) == DIR_RIGHT_TO_LEFT;
        Alignment a = getParagraphAlignment(line);
        if (a == Alignment.ALIGN_CENTER) return free / 2;
        boolean right = a == Alignment.ALIGN_RIGHT || (a == Alignment.ALIGN_OPPOSITE && !rtl) || (a == Alignment.ALIGN_NORMAL && rtl);
        return right ? free : 0;
    }

    public float getLineLeft(int line) { return lineOffset(line); }
    public float getLineRight(int line) { return lineOffset(line) + getLineWidth(line); }
    public Alignment getParagraphAlignment(int line) { return alignment; }
    public final int getParagraphLeft(int line) { return 0; }
    public final int getParagraphRight(int line) { return width; }
    public boolean isRtlCharAt(int offset) { return false; }

    public int getLineForOffset(int offset) {
        int n = getLineCount();
        for (int i = 0; i < n; i++) if (offset < getLineEnd(i)) return i;
        return n - 1;
    }

    public int getLineForVertical(int vertical) {
        int n = getLineCount();
        for (int i = 0; i < n; i++) if (vertical < getLineBottom(i)) return i;
        return n - 1;
    }

    public float getPrimaryHorizontal(int offset) {
        int line = getLineForOffset(offset);
        return lineOffset(line) + paint.measureText(text, getLineStart(line), Math.max(getLineStart(line), Math.min(offset, getLineEnd(line))));
    }

    public float getSecondaryHorizontal(int offset) { return getPrimaryHorizontal(offset); }

    public int getOffsetForHorizontal(int line, float horiz) {
        int start = getLineStart(line), end = getLineVisibleEnd(line);
        float x = lineOffset(line);
        for (int i = start; i < end; i++) {
            float w = paint.measureText(text, i, i + 1);
            if (horiz < x + w / 2) return i;
            x += w;
        }
        return end;
    }

    public int getOffsetToLeftOf(int offset) { return Math.max(0, offset - 1); }
    public int getOffsetToRightOf(int offset) { return Math.min(text.length(), offset + 1); }

    public void getSelectionPath(int start, int end, android.graphics.Path dest) {
        dest.reset();
        if (start == end) return;
        int a = Math.min(start, end), b = Math.max(start, end);
        for (int line = getLineForOffset(a); line <= getLineForOffset(b); line++) {
            float l = getPrimaryHorizontal(Math.max(a, getLineStart(line)));
            float r = getPrimaryHorizontal(Math.min(b, getLineEnd(line)));
            dest.addRect(Math.min(l, r), getLineTop(line), Math.max(l, r), getLineBottom(line), android.graphics.Path.Direction.CW);
        }
    }

    public void getCursorPath(int point, android.graphics.Path dest, CharSequence editingBuffer) {
        dest.reset();
        int line = getLineForOffset(point);
        float x = getPrimaryHorizontal(point);
        dest.moveTo(x, getLineTop(line));
        dest.lineTo(x, getLineBottom(line));
    }

    public interface TextInclusionStrategy {
        boolean isSegmentInside(android.graphics.RectF segmentBounds, android.graphics.RectF area);
    }

    public static final TextInclusionStrategy INCLUSION_STRATEGY_ANY_OVERLAP = (s, a) -> android.graphics.RectF.intersects(s, a);
    public static final TextInclusionStrategy INCLUSION_STRATEGY_CONTAINS_CENTER = (s, a) -> a.contains(s.centerX(), s.centerY());
    public static final TextInclusionStrategy INCLUSION_STRATEGY_CONTAINS_ALL = (s, a) -> a.contains(s);

    /** As Android's: the text range [start, end) of the segments inside `area`, or null if none is. */
    public int[] getRangeForRect(android.graphics.RectF area, SegmentFinder segmentFinder, TextInclusionStrategy inclusionStrategy) {
        int start = -1, end = -1;
        for (int line = 0; line < getLineCount(); line++) {
            if (getLineBottom(line) <= area.top || getLineTop(line) >= area.bottom) continue;
            int s = getLineStart(line), lineEnd = getLineEnd(line);
            int segStart = segmentFinder.nextStartBoundary(s - 1 < 0 ? -1 : s - 1);
            if (s == 0) segStart = 0;
            while (segStart != SegmentFinder.DONE && segStart < lineEnd) {
                int segEnd = segmentFinder.nextEndBoundary(segStart);
                if (segEnd == SegmentFinder.DONE) break;
                float l = getPrimaryHorizontal(segStart), r = getPrimaryHorizontal(Math.min(segEnd, lineEnd));
                android.graphics.RectF bounds = new android.graphics.RectF(Math.min(l, r), getLineTop(line), Math.max(l, r), getLineBottom(line));
                if (inclusionStrategy.isSegmentInside(bounds, area)) {
                    if (start < 0) start = segStart;
                    end = Math.max(end, segEnd);
                }
                segStart = segmentFinder.nextStartBoundary(segStart);
            }
        }
        return start < 0 ? null : new int[] {start, end};
    }

    public void getLineBounds(int line, android.graphics.Rect bounds) {
        bounds.set(0, getLineTop(line), width, getLineBottom(line));
    }

    /** Nothing is drawn: the native app shows the text. */
    public void draw(android.graphics.Canvas canvas) {}

    public void draw(android.graphics.Canvas c, android.graphics.Path highlight, android.graphics.Paint highlightPaint, int cursorOffsetVertical) {}
}
