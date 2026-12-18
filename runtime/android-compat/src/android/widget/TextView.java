// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

public class TextView extends View {
    private CharSequence text = "";
    private CharSequence hint;
    private int inputType;
    private android.graphics.Typeface typeface;
    private android.text.TextUtils.TruncateAt ellipsize;
    private android.text.method.TransformationMethod transformation;

    public TextView(Context context) {
        super(context);
    }

    public TextView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public TextView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public CharSequence getText() {
        return text;
    }

    public void setText(CharSequence text) {
        CharSequence next = text == null ? "" : text;
        if (watchers.isEmpty()) {
            this.text = next;
            return;
        }
        // As Android: with watchers the text is kept Editable, and they hear of the whole text replaced.
        if (!(next instanceof android.text.Editable)) next = new android.text.SpannableStringBuilder(next);
        CharSequence old = this.text;
        for (android.text.TextWatcher w : new java.util.ArrayList<>(watchers)) w.beforeTextChanged(old, 0, old.length(), next.length());
        this.text = next;
        for (android.text.TextWatcher w : new java.util.ArrayList<>(watchers)) w.onTextChanged(next, 0, old.length(), next.length());
        for (android.text.TextWatcher w : new java.util.ArrayList<>(watchers)) w.afterTextChanged((android.text.Editable) next);
    }

    private final java.util.List<android.text.TextWatcher> watchers = new java.util.ArrayList<>();

    /** Called when the text is set, by the plugin or by the user's answer in the native dialog. */
    public void addTextChangedListener(android.text.TextWatcher watcher) {
        if (watcher != null) watchers.add(watcher);
    }

    public void removeTextChangedListener(android.text.TextWatcher watcher) {
        watchers.remove(watcher);
    }

    public final void setText(int resid) {
        setText(getContext().getText(resid));
    }

    public CharSequence getHint() {
        return hint;
    }

    public void setHint(CharSequence hint) {
        this.hint = hint;
    }

    public final void setHint(int resid) {
        setHint(getContext().getText(resid));
    }

    public int getInputType() {
        return inputType;
    }

    public void setInputType(int type) {
        inputType = type;
    }

    public int length() {
        return text.length();
    }

    public void setTextSize(float size) {}

    private boolean allCaps;

    /** Stored only: the app shows the text as given (Material buttons set it false anyway). */
    public void setAllCaps(boolean allCaps) {
        this.allCaps = allCaps;
    }

    public boolean isAllCaps() {
        return allCaps;
    }

    public void setTextColor(int color) {}

    public void setHintTextColor(int color) {}

    // Font, line spacing, ellipsizing and transformations are kept or ignored: the native app sets
    // its own text style, and the dialog protocol sends the text itself.
    public void setTypeface(android.graphics.Typeface tf) {
        typeface = tf;
    }

    public void setTypeface(android.graphics.Typeface tf, int style) {
        typeface = android.graphics.Typeface.create(tf, style);
    }

    public android.graphics.Typeface getTypeface() {
        return typeface;
    }

    public void setLineSpacing(float add, float mult) {}

    public void setEllipsize(android.text.TextUtils.TruncateAt where) {
        ellipsize = where;
    }

    public android.text.TextUtils.TruncateAt getEllipsize() {
        return ellipsize;
    }

    public final void setTransformationMethod(android.text.method.TransformationMethod method) {
        transformation = method;
    }

    public final android.text.method.TransformationMethod getTransformationMethod() {
        return transformation;
    }

    public void setSingleLine(boolean singleLine) {}

    public void setSingleLine() {}

    public void setMaxLines(int maxLines) {}

    public void setGravity(int gravity) {}

    private float letterSpacing;

    public void setLetterSpacing(float spacing) {
        letterSpacing = spacing;
    }

    public float getLetterSpacing() {
        return letterSpacing;
    }

    public void setMinWidth(int minPixels) {}

    public void setMaxWidth(int maxPixels) {}

    public void setMinHeight(int minPixels) {}

    public void setMinLines(int minLines) {}
}
