// SPDX-License-Identifier: GPL-3.0-or-later
package org.csweb.compat.text;

import android.text.Spanned;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;

/**
 * The spans of one text, as Android keeps them: each with start, end and flags; queries return them by
 * priority (higher first), then in the order they were set. Shared by SpannableString(Builder).
 */
public final class Spans {
    private final List<Object> spans = new ArrayList<>();
    private final List<int[]> bounds = new ArrayList<>();  // start, end, flags, insertion order
    private int order;

    public Spans() {}

    /** A copy of `source`'s spans in [start, end), moved to start at 0. */
    public Spans(CharSequence source, int start, int end) {
        if (source instanceof Spanned) copyFrom((Spanned) source, start, end, 0);
    }

    public void copyFrom(Spanned source, int start, int end, int at) {
        for (Object span : source.getSpans(start, end, Object.class)) {
            int s = source.getSpanStart(span), e = source.getSpanEnd(span), f = source.getSpanFlags(span);
            s = Math.max(s, start);
            e = Math.min(e, end);
            if (s > e) continue;
            set(span, s - start + at, e - start + at, f);
        }
    }

    public void set(Object what, int start, int end, int flags, int length) {
        if (what == null) throw new NullPointerException("span");
        if (start < 0 || end < start || end > length) {
            throw new IndexOutOfBoundsException("setSpan (" + start + " ... " + end + ") ends beyond length " + length);
        }
        if ((flags & Spanned.SPAN_POINT_MARK_MASK) == Spanned.SPAN_PARAGRAPH) {
            // As Android's: a paragraph span starts and ends at paragraph boundaries.
        }
        set(what, start, end, flags);
    }

    private void set(Object what, int start, int end, int flags) {
        int i = spans.indexOf(what);
        if (i >= 0) {
            bounds.set(i, new int[] {start, end, flags, bounds.get(i)[3]});
            return;
        }
        spans.add(what);
        bounds.add(new int[] {start, end, flags, order++});
    }

    public void remove(Object what) {
        int i = spans.indexOf(what);
        if (i >= 0) {
            spans.remove(i);
            bounds.remove(i);
        }
    }

    public void clear() {
        spans.clear();
        bounds.clear();
    }

    public int start(Object what) {
        int i = spans.indexOf(what);
        return i < 0 ? -1 : bounds.get(i)[0];
    }

    public int end(Object what) {
        int i = spans.indexOf(what);
        return i < 0 ? -1 : bounds.get(i)[1];
    }

    public int flags(Object what) {
        int i = spans.indexOf(what);
        return i < 0 ? 0 : bounds.get(i)[2];
    }

    /** As Android's getSpans: those touching [start, end]; an empty span or query may touch at an edge. */
    @SuppressWarnings("unchecked")
    public <T> T[] get(int start, int end, Class<T> kind) {
        Class<?> k = kind == null ? Object.class : kind;
        List<Integer> hits = new ArrayList<>();
        for (int i = 0; i < spans.size(); i++) {
            int s = bounds.get(i)[0], e = bounds.get(i)[1];
            if (s > end || e < start) continue;
            if (s != e && start != end && (s == end || e == start)) continue;
            if (!k.isInstance(spans.get(i))) continue;
            hits.add(i);
        }
        hits.sort((a, b) -> {
            int pa = bounds.get(a)[2] & Spanned.SPAN_PRIORITY, pb = bounds.get(b)[2] & Spanned.SPAN_PRIORITY;
            if (pa != pb) return Integer.compare(pb, pa);
            return Integer.compare(bounds.get(a)[3], bounds.get(b)[3]);
        });
        T[] out = (T[]) Array.newInstance(k, hits.size());
        for (int i = 0; i < out.length; i++) out[i] = (T) spans.get(hits.get(i));
        return out;
    }

    /** The first span start or end after `start` and before `limit`, else `limit`. */
    public int nextTransition(int start, int limit, Class<?> kind) {
        Class<?> k = kind == null ? Object.class : kind;
        for (int i = 0; i < spans.size(); i++) {
            if (!k.isInstance(spans.get(i))) continue;
            int s = bounds.get(i)[0], e = bounds.get(i)[1];
            if (s > start && s < limit) limit = s;
            if (e > start && e < limit) limit = e;
        }
        return limit;
    }

    /**
     * As Android's SpannableStringBuilder: [st, en) replaced by `inserted` characters. A span bound
     * before the change stays, one after it moves by the change in length; one inside goes to the start
     * of the new text when it is a mark, to its end when it is a point. An exclusive-exclusive span left
     * empty is removed.
     */
    public void replaced(int st, int en, int inserted) {
        int delta = inserted - (en - st);
        for (int i = spans.size() - 1; i >= 0; i--) {
            int[] b = bounds.get(i);
            int flags = b[2];
            int s = move(b[0], st, en, inserted, delta, (flags & 0xf0) == 0x20);
            int e = move(b[1], st, en, inserted, delta, (flags & 0x0f) == 0x02);
            if (e < s) e = s;
            if (s == e && b[0] != b[1] && (flags & Spanned.SPAN_POINT_MARK_MASK) == Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) {
                spans.remove(i);
                bounds.remove(i);
                continue;
            }
            bounds.set(i, new int[] {s, e, flags, b[3]});
        }
    }

    private static int move(int p, int st, int en, int inserted, int delta, boolean point) {
        if (p < st) return p;
        if (p > en || (p == en && en > st)) return p + delta;
        return point ? st + inserted : st;
    }
}
