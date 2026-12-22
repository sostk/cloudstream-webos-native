// SPDX-License-Identifier: GPL-3.0-or-later
// As Android's: segments are the text's grapheme clusters (java.text.BreakIterator's characters).
package android.text;

public class GraphemeClusterSegmentFinder extends SegmentFinder {
    private final java.text.BreakIterator breaks = java.text.BreakIterator.getCharacterInstance();
    private final int length;

    public GraphemeClusterSegmentFinder(CharSequence text, TextPaint textPaint) {
        breaks.setText(text.toString());
        length = text.length();
    }

    @Override public int previousStartBoundary(int offset) {
        if (offset <= 0) return DONE;
        int b = breaks.preceding(Math.min(offset, length));
        return b == java.text.BreakIterator.DONE ? DONE : b;
    }

    @Override public int previousEndBoundary(int offset) {
        if (offset <= 0) return DONE;
        int b = breaks.preceding(Math.min(offset, length));
        return b == java.text.BreakIterator.DONE || b == 0 ? DONE : b;
    }

    @Override public int nextStartBoundary(int offset) {
        if (offset >= length) return DONE;
        int b = breaks.following(Math.max(offset, 0));
        return b == java.text.BreakIterator.DONE || b == length ? DONE : b;
    }

    @Override public int nextEndBoundary(int offset) {
        if (offset >= length) return DONE;
        int b = breaks.following(Math.max(offset, 0));
        return b == java.text.BreakIterator.DONE ? DONE : b;
    }
}
