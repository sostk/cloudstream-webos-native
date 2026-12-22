// SPDX-License-Identifier: GPL-3.0-or-later
// The lines of a StaticLayout or BoringLayout, as Android breaks them: paragraphs at '\n', lines at the
// last break opportunity (java.text.BreakIterator's) that fits the width, trailing spaces hanging;
// metric-affecting spans (size, style, replacement) measured per run, line heights from the tallest
// run, line-height spans applied, spacing (mult, add) between lines, maxLines and END ellipsizing.
// Widths come from Paint's approximate metrics (the runtime has no fonts), so they are estimates.
package android.text;

import android.graphics.Paint;
import android.text.style.LineHeightSpan;
import android.text.style.MetricAffectingSpan;
import android.text.style.ReplacementSpan;

abstract class LineLayout extends Layout {
    private int lineCount;
    private int[] starts = new int[2], tops = new int[2], descents = new int[2], ellipsisStart = new int[1], ellipsisCount = new int[1];
    private boolean[] rtl = new boolean[1];
    private int topPadding, bottomPadding;
    private final int ellipsizedWidth;
    private float[] widths;  // per character of the text, by its run's paint
    private final int textStart;

    LineLayout(CharSequence text, int start, int end, TextPaint paint, int width, Alignment align, TextDirectionHeuristic dir,
               float spacingMult, float spacingAdd, boolean includePad, TextUtils.TruncateAt ellipsize, int ellipsizedWidth,
               int maxLines, int[] leftIndents, int[] rightIndents, boolean breakLines) {
        super(text, paint, width, align, spacingMult, spacingAdd);
        this.textStart = start;
        this.ellipsizedWidth = ellipsizedWidth;
        measure(text, start, end, paint);
        Paint.FontMetricsInt base = paint.getFontMetricsInt();
        int v = 0;
        int lineStart = start;
        boolean truncated = false;
        java.text.BreakIterator breaks = java.text.BreakIterator.getLineInstance(paint.getTextLocale());
        breaks.setText(text.subSequence(start, end).toString());
        for (int paraStart = start; paraStart <= end && !truncated; ) {
            int paraEnd = indexOf(text, '\n', paraStart, end);
            int paraNext = paraEnd < end ? paraEnd + 1 : end;
            boolean paraRtl = dir != null && dir.isRtl(text, paraStart, paraEnd - paraStart);
            int s = paraStart;
            do {
                int line = lineCount;
                int avail = width - indent(leftIndents, line) - indent(rightIndents, line);
                int e = breakLines ? fit(text, s, paraEnd, avail, breaks, start) : paraEnd;
                int next = e;
                if (e == paraEnd) next = paraNext;
                boolean last = next >= end && (paraEnd == end);
                if (maxLines > 0 && line == maxLines - 1 && !(next >= end)) {
                    truncated = true;
                    if (ellipsize == TextUtils.TruncateAt.END || ellipsize == TextUtils.TruncateAt.MARQUEE) next = end;
                    else next = e == paraEnd ? paraNext : e;
                    last = true;
                }
                Paint.FontMetricsInt fm = lineMetrics(text, s, Math.max(s + 1, next), paint, base);
                if (includePad && line == 0) {
                    topPadding = fm.top - fm.ascent;
                    fm.ascent = fm.top;
                }
                if (includePad && last) {
                    bottomPadding = fm.bottom - fm.descent;
                    fm.descent = fm.bottom;
                }
                if (text instanceof Spanned) {
                    for (LineHeightSpan h : ((Spanned) text).getSpans(s, next, LineHeightSpan.class)) {
                        int spanStart = ((Spanned) text).getSpanStart(h);
                        int spanV = spanStart < s ? tops[lineFor(spanStart)] : v;
                        h.chooseHeight(text, s, next, spanV, v, fm);
                    }
                }
                int extra = last ? 0 : Math.round((fm.descent - fm.ascent) * (spacingMult - 1) + spacingAdd);
                ensure(line + 2);
                starts[line] = s;
                tops[line] = v;
                descents[line] = fm.descent + extra;
                rtl[line] = paraRtl;
                v += fm.descent - fm.ascent + extra;
                if (ellipsize != null && (truncated || (!breakLines && width(s, e) > ellipsizedWidth)) && last) {
                    ellipsize(text, s, next, paint, line);
                }
                lineCount++;
                starts[lineCount] = next;
                tops[lineCount] = v;
                s = next;
                if (truncated) break;
            } while (s < paraEnd);
            if (paraEnd >= end) {
                // A text ending with '\n' has an empty last line, as on Android.
                if (paraEnd < end || end == start || text.charAt(end - 1) != '\n' || truncated) break;
                int line = lineCount;
                Paint.FontMetricsInt fm = lineMetrics(text, end, end, paint, base);
                ensure(line + 2);
                starts[line] = end;
                tops[line] = v;
                descents[line] = fm.descent;
                v += fm.descent - fm.ascent;
                lineCount++;
                starts[lineCount] = end;
                tops[lineCount] = v;
                break;
            }
            paraStart = paraNext;
        }
        if (lineCount == 0) {
            Paint.FontMetricsInt fm = lineMetrics(text, start, start, paint, base);
            if (includePad) {
                topPadding = fm.top - fm.ascent;
                bottomPadding = fm.bottom - fm.descent;
                fm.ascent = fm.top;
                fm.descent = fm.bottom;
            }
            starts[0] = start;
            tops[0] = 0;
            descents[0] = fm.descent;
            lineCount = 1;
            starts[1] = end;
            tops[1] = fm.descent - fm.ascent;
        }
    }

    private static int indent(int[] indents, int line) {
        if (indents == null || indents.length == 0) return 0;
        return indents[Math.min(line, indents.length - 1)];
    }

    private static int indexOf(CharSequence text, char c, int from, int end) {
        for (int i = from; i < end; i++) if (text.charAt(i) == c) return i;
        return end;
    }

    private int lineFor(int offset) {
        for (int i = 0; i < lineCount; i++) if (offset < starts[i + 1]) return i;
        return Math.max(0, lineCount - 1);
    }

    private void ensure(int n) {
        if (starts.length >= n + 1) return;
        int size = Math.max(n + 1, starts.length * 2);
        starts = java.util.Arrays.copyOf(starts, size);
        tops = java.util.Arrays.copyOf(tops, size);
        descents = java.util.Arrays.copyOf(descents, size);
        ellipsisStart = java.util.Arrays.copyOf(ellipsisStart, size);
        ellipsisCount = java.util.Arrays.copyOf(ellipsisCount, size);
        rtl = java.util.Arrays.copyOf(rtl, size);
    }

    /** Each character's width, with the metric-affecting spans over it; a replacement span's on its first. */
    private void measure(CharSequence text, int start, int end, TextPaint paint) {
        widths = new float[end - start];
        Spanned spanned = text instanceof Spanned ? (Spanned) text : null;
        TextPaint work = new TextPaint();
        for (int run = start; run < end; ) {
            int runEnd = spanned == null ? end : spanned.nextSpanTransition(run, end, MetricAffectingSpan.class);
            work.set(paint);
            ReplacementSpan replacement = null;
            if (spanned != null) {
                for (MetricAffectingSpan s : spanned.getSpans(run, runEnd, MetricAffectingSpan.class)) {
                    if (s instanceof ReplacementSpan) replacement = (ReplacementSpan) s;
                    else s.updateMeasureState(work);
                }
            }
            if (replacement != null) {
                int rs = Math.max(run, spanned.getSpanStart(replacement)), re = Math.min(runEnd, spanned.getSpanEnd(replacement));
                widths[rs - start] = replacement.getSize(work, text, rs, re, null);
            } else {
                work.getTextWidths(text, run, runEnd, scratch(runEnd - run));
                System.arraycopy(scratch, 0, widths, run - start, runEnd - run);
            }
            run = runEnd;
        }
    }

    private float[] scratch = new float[0];

    private float[] scratch(int n) {
        if (scratch.length < n) scratch = new float[n];
        return scratch;
    }

    private float width(int from, int to) {
        float w = 0;
        for (int i = from; i < to; i++) w += widths[i - textStart];
        return w;
    }

    /** The end of the line starting at `s`: the last break that fits, else as many characters as fit (one at least). */
    private int fit(CharSequence text, int s, int paraEnd, int avail, java.text.BreakIterator breaks, int base) {
        float w = 0;
        int lastBreak = -1;
        for (int i = s; i < paraEnd; i++) {
            char c = text.charAt(i);
            float cw = widths[i - textStart];
            if (w + cw > avail && !Character.isWhitespace(c) && i > s) {
                if (lastBreak > s) return lastBreak;
                return i;
            }
            w += cw;
            if (i + 1 < paraEnd && breaks.isBoundary(i + 1 - base)) lastBreak = i + 1;
        }
        return paraEnd;
    }

    /** The tallest run's metrics on [s, e) (the paint's on an empty line). */
    private static Paint.FontMetricsInt lineMetrics(CharSequence text, int s, int e, TextPaint paint, Paint.FontMetricsInt base) {
        Paint.FontMetricsInt fm = new Paint.FontMetricsInt();
        fm.top = base.top;
        fm.ascent = base.ascent;
        fm.descent = base.descent;
        fm.bottom = base.bottom;
        if (!(text instanceof Spanned) || s >= e) return fm;
        Spanned spanned = (Spanned) text;
        TextPaint work = new TextPaint();
        Paint.FontMetricsInt run = new Paint.FontMetricsInt();
        for (MetricAffectingSpan span : spanned.getSpans(s, e, MetricAffectingSpan.class)) {
            work.set(paint);
            if (span instanceof ReplacementSpan) {
                run.top = base.top;
                run.ascent = base.ascent;
                run.descent = base.descent;
                run.bottom = base.bottom;
                ((ReplacementSpan) span).getSize(work, text, spanned.getSpanStart(span), spanned.getSpanEnd(span), run);
            } else {
                span.updateMeasureState(work);
                work.getFontMetricsInt(run);
            }
            fm.top = Math.min(fm.top, run.top);
            fm.ascent = Math.min(fm.ascent, run.ascent);
            fm.descent = Math.max(fm.descent, run.descent);
            fm.bottom = Math.max(fm.bottom, run.bottom);
        }
        return fm;
    }

    /** END ellipsizing: the characters from where "…" no longer fits to the line's end are hidden. */
    private void ellipsize(CharSequence text, int s, int e, TextPaint paint, int line) {
        float avail = ellipsizedWidth - paint.measureText("…");
        float w = 0;
        int i = s;
        while (i < e && w + widths[i - textStart] <= avail) w += widths[i++ - textStart];
        if (i >= e) return;
        ellipsisStart[line] = i - s;
        ellipsisCount[line] = e - i;
    }

    @Override public int getLineCount() { return lineCount; }
    @Override public int getLineTop(int line) { return tops[line]; }
    @Override public int getLineDescent(int line) { return descents[line]; }
    @Override public int getLineStart(int line) { return starts[line]; }
    @Override public int getParagraphDirection(int line) { return rtl[line] ? DIR_RIGHT_TO_LEFT : DIR_LEFT_TO_RIGHT; }
    @Override public boolean getLineContainsTab(int line) { return indexOf(getText(), '\t', starts[line], starts[line + 1]) < starts[line + 1]; }
    @Override public int getTopPadding() { return topPadding; }
    @Override public int getBottomPadding() { return bottomPadding; }
    @Override public int getEllipsisStart(int line) { return ellipsisCount[line] == 0 ? 0 : ellipsisStart[line]; }
    @Override public int getEllipsisCount(int line) { return ellipsisCount[line]; }
    @Override public int getEllipsizedWidth() { return ellipsizedWidth; }

    @Override
    public float getLineWidth(int line) {
        int s = starts[line], e = getLineVisibleEnd(line);
        if (ellipsisCount[line] > 0) e = s + ellipsisStart[line];
        return width(s, Math.max(s, e)) + (ellipsisCount[line] > 0 ? getPaint().measureText("…") : 0);
    }

    @Override
    public float getPrimaryHorizontal(int offset) {
        int line = getLineForOffset(offset);
        int s = starts[line];
        return getLineLeft(line) + width(s, Math.max(s, Math.min(offset, starts[line + 1])));
    }

    public boolean isFallbackLineSpacingEnabled() {
        return false;
    }
}
