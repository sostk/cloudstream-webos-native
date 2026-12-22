// SPDX-License-Identifier: GPL-3.0-or-later
// Immutable text with spans, as Android's (SpannedString).
package android.text;

import org.csweb.compat.text.Spans;

public final class SpannedString implements Spanned, GetChars {
    private final String text;
    private final Spans spans;

    public SpannedString(CharSequence source) {
        text = source.toString();
        spans = new Spans(source, 0, text.length());
    }

    private SpannedString(CharSequence source, int start, int end) {
        text = source.toString().substring(start, end);
        spans = new Spans(source, start, end);
    }

    public static SpannedString valueOf(CharSequence source) {
        return source instanceof SpannedString ? (SpannedString) source : new SpannedString(source);
    }

    @Override public <T> T[] getSpans(int start, int end, Class<T> type) { return spans.get(start, end, type); }
    @Override public int getSpanStart(Object tag) { return spans.start(tag); }
    @Override public int getSpanEnd(Object tag) { return spans.end(tag); }
    @Override public int getSpanFlags(Object tag) { return spans.flags(tag); }
    @SuppressWarnings("rawtypes")
    @Override public int nextSpanTransition(int start, int limit, Class type) { return spans.nextTransition(start, limit, type); }
    @Override public void getChars(int start, int end, char[] dest, int destoff) { text.getChars(start, end, dest, destoff); }
    @Override public int length() { return text.length(); }
    @Override public char charAt(int i) { return text.charAt(i); }
    @Override public CharSequence subSequence(int start, int end) { return new SpannedString(this, start, end); }
    @Override public String toString() { return text; }
}
