// SPDX-License-Identifier: GPL-3.0-or-later
// As Android's (android.text.Selection): the selection is kept as two spans on the text.
package android.text;

public final class Selection {
    private static final class Point implements NoCopySpan {
        private final String name;

        Point(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static final Object SELECTION_START = new Point("SELECTION_START");
    public static final Object SELECTION_END = new Point("SELECTION_END");

    private Selection() {}

    public static int getSelectionStart(CharSequence text) {
        return text instanceof Spanned ? ((Spanned) text).getSpanStart(SELECTION_START) : -1;
    }

    public static int getSelectionEnd(CharSequence text) {
        return text instanceof Spanned ? ((Spanned) text).getSpanStart(SELECTION_END) : -1;
    }

    public static void setSelection(Spannable text, int start, int stop) {
        text.setSpan(SELECTION_START, start, start, Spanned.SPAN_POINT_POINT | Spanned.SPAN_INTERMEDIATE);
        text.setSpan(SELECTION_END, stop, stop, Spanned.SPAN_POINT_POINT);
    }

    public static void setSelection(Spannable text, int index) {
        setSelection(text, index, index);
    }

    public static void selectAll(Spannable text) {
        setSelection(text, 0, text.length());
    }

    public static void extendSelection(Spannable text, int index) {
        int start = getSelectionStart(text);
        setSelection(text, start < 0 ? index : start, index);
    }

    public static void removeSelection(Spannable text) {
        text.removeSpan(SELECTION_START);
        text.removeSpan(SELECTION_END);
    }
}
