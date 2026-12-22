// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

/** Mutable text with spans, as returned by EditText.getText(). */
public interface Editable extends CharSequence, GetChars, Spannable, Appendable {
    Editable replace(int st, int en, CharSequence source);

    Editable insert(int where, CharSequence text);

    Editable delete(int st, int en);

    @Override
    Editable append(CharSequence text);

    @Override
    Editable append(CharSequence text, int start, int end);

    @Override
    Editable append(char text);

    void clear();

    void clearSpans();

    default Editable replace(int st, int en, CharSequence source, int start, int end) {
        return replace(st, en, source.subSequence(start, end));
    }

    default void setFilters(InputFilter[] filters) {}

    default InputFilter[] getFilters() {
        return new InputFilter[0];
    }

    class Factory {
        private static final Factory INSTANCE = new Factory();

        public static Factory getInstance() {
            return INSTANCE;
        }

        public Editable newEditable(CharSequence source) {
            return new SpannableStringBuilder(source);
        }
    }
}
