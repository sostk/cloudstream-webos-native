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
        this.text = text == null ? "" : text;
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
}
