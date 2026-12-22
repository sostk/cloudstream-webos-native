// SPDX-License-Identifier: GPL-3.0-or-later
// Editable text with spans, as Android's: spans move with edits by their mark/point flags, the
// text's input filters see each replacement, and spans of inserted Spanned text come with it.
package android.text;

import org.csweb.compat.text.Spans;

public class SpannableStringBuilder implements Editable, Appendable, GetChars {
    private final StringBuilder text;
    private final Spans spans;
    private InputFilter[] filters = new InputFilter[0];

    public SpannableStringBuilder() {
        this("");
    }

    public SpannableStringBuilder(CharSequence text) {
        this(text, 0, text == null ? 0 : text.length());
    }

    public SpannableStringBuilder(CharSequence text, int start, int end) {
        CharSequence t = text == null ? "" : text;
        this.text = new StringBuilder(t.subSequence(start, end).toString());
        this.spans = new Spans(t, start, end);
    }

    public static SpannableStringBuilder valueOf(CharSequence source) {
        return source instanceof SpannableStringBuilder ? (SpannableStringBuilder) source : new SpannableStringBuilder(source);
    }

    @Override public SpannableStringBuilder replace(int st, int en, CharSequence source) {
        return replace(st, en, source, 0, source.length());
    }

    @Override public SpannableStringBuilder replace(int st, int en, CharSequence source, int start, int end) {
        if (st < 0 || en < st || en > text.length()) throw new IndexOutOfBoundsException("replace (" + st + " ... " + en + ") of length " + text.length());
        for (InputFilter f : filters) {
            CharSequence out = f.filter(source, start, end, this, st, en);
            if (out != null) {
                source = out;
                start = 0;
                end = out.length();
            }
        }
        int inserted = end - start;
        text.replace(st, en, source.subSequence(start, end).toString());
        spans.replaced(st, en, inserted);
        if (source instanceof Spanned && inserted > 0) spans.copyFrom((Spanned) source, start, end, st);
        return this;
    }

    @Override public SpannableStringBuilder insert(int where, CharSequence s) {
        return replace(where, where, s, 0, s.length());
    }

    public SpannableStringBuilder insert(int where, CharSequence s, int start, int end) {
        return replace(where, where, s, start, end);
    }

    @Override public SpannableStringBuilder delete(int st, int en) {
        return replace(st, en, "", 0, 0);
    }

    @Override public SpannableStringBuilder append(CharSequence s) {
        CharSequence t = s == null ? "null" : s;
        return replace(text.length(), text.length(), t, 0, t.length());
    }

    @Override public SpannableStringBuilder append(CharSequence s, int start, int end) {
        CharSequence t = s == null ? "null" : s;
        return replace(text.length(), text.length(), t, start, end);
    }

    @Override public SpannableStringBuilder append(char c) {
        return append(String.valueOf(c));
    }

    public SpannableStringBuilder append(CharSequence s, Object what, int flags) {
        int start = text.length();
        append(s);
        setSpan(what, start, text.length(), flags);
        return this;
    }

    @Override public void clear() {
        replace(0, text.length(), "", 0, 0);
    }

    @Override public void clearSpans() {
        spans.clear();
    }

    @Override public void setSpan(Object what, int start, int end, int flags) {
        spans.set(what, start, end, flags, text.length());
    }

    @Override public void removeSpan(Object what) {
        spans.remove(what);
    }

    @Override public <T> T[] getSpans(int start, int end, Class<T> kind) {
        return spans.get(start, end, kind);
    }

    @Override public int getSpanStart(Object what) { return spans.start(what); }
    @Override public int getSpanEnd(Object what) { return spans.end(what); }
    @Override public int getSpanFlags(Object what) { return spans.flags(what); }

    @SuppressWarnings("rawtypes")
    @Override public int nextSpanTransition(int start, int limit, Class kind) {
        return spans.nextTransition(start, limit, kind);
    }

    @Override public void setFilters(InputFilter[] filters) {
        if (filters == null) throw new IllegalArgumentException();
        this.filters = filters.clone();
    }

    @Override public InputFilter[] getFilters() {
        return filters.clone();
    }

    @Override public void getChars(int start, int end, char[] dest, int destoff) {
        text.getChars(start, end, dest, destoff);
    }

    @Override public int length() {
        return text.length();
    }

    @Override public char charAt(int index) {
        return text.charAt(index);
    }

    @Override public CharSequence subSequence(int start, int end) {
        return new SpannableStringBuilder(this, start, end);
    }

    @Override public String toString() {
        return text.toString();
    }
}
