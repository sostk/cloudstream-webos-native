// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.SpanWatcher).
package android.text;

public interface SpanWatcher extends NoCopySpan {
    void onSpanAdded(Spannable text, Object what, int start, int end);

    void onSpanRemoved(Spannable text, Object what, int start, int end);

    void onSpanChanged(Spannable text, Object what, int ostart, int oend, int nstart, int nend);
}
