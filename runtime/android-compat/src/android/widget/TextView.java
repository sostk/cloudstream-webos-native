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
        readTextStyle(context, attrs, 0);
    }

    public TextView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        readTextStyle(context, attrs, defStyleAttr);
    }

    /** textSize and textStyle from the layout or its style: the app draws headings larger and bold. */
    private void readTextStyle(Context context, AttributeSet attrs, int defStyleAttr) {
        if (attrs == null) return;
        android.content.res.TypedArray a = context.obtainStyledAttributes(attrs, new int[] {0x01010095, 0x01010097}, defStyleAttr, 0);
        if (a.hasValue(0)) paint.setTextSize(a.getDimensionPixelSize(0, (int) paint.getTextSize()));
        if (a.hasValue(1)) typeface = android.graphics.Typeface.defaultFromStyle(a.getInt(1, 0));
        a.recycle();
    }

    public CharSequence getText() {
        return text;
    }

    public void setText(CharSequence text) {
        CharSequence next = text == null ? "" : text;
        for (android.text.InputFilter f : filters) {
            CharSequence out = f.filter(next, 0, next.length(), new android.text.SpannedString(""), 0, 0);
            if (out != null) next = out;
        }
        if (watchers.isEmpty()) {
            CharSequence old = this.text;
            this.text = next;
            onTextChanged(next, 0, old.length(), next.length());
            return;
        }
        // As Android: with watchers the text is kept Editable, and they hear of the whole text replaced.
        if (!(next instanceof android.text.Editable)) next = new android.text.SpannableStringBuilder(next);
        CharSequence old = this.text;
        for (android.text.TextWatcher w : new java.util.ArrayList<>(watchers)) w.beforeTextChanged(old, 0, old.length(), next.length());
        this.text = next;
        onTextChanged(next, 0, old.length(), next.length());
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

    /** Called when the text changes, before the watchers hear of it (subclasses override it). */
    protected void onTextChanged(CharSequence text, int start, int lengthBefore, int lengthAfter) {}

    private final android.text.TextPaint paint = new android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    { paint.setTextSize(15 * android.content.res.Resources.getSystem().getDisplayMetrics().scaledDensity); }

    public android.text.TextPaint getPaint() {
        return paint;
    }

    public void setTextSize(float size) {
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, size);
    }

    public void setTextSize(int unit, float size) {
        paint.setTextSize(android.util.TypedValue.applyDimension(unit, size, getContext().getResources().getDisplayMetrics()));
        requestLayout();
    }

    public float getTextSize() {
        return paint.getTextSize();
    }

    public float getTextScaleX() {
        return paint.getTextScaleX();
    }

    public void setTextScaleX(float size) {
        paint.setTextScaleX(size);
    }

    /** As Android's: textSize, textColor, textAllCaps and letterSpacing of a TextAppearance style. */
    public void setTextAppearance(Context context, int resId) {
        android.content.res.TypedArray a = context.obtainStyledAttributes(resId, new int[] {0x01010095, 0x01010098, 0x0101038c, 0x010104b6});
        if (a.hasValue(0)) paint.setTextSize(a.getDimensionPixelSize(0, (int) paint.getTextSize()));
        android.content.res.ColorStateList c = a.getColorStateList(1);
        if (c != null) setTextColor(c);
        if (a.hasValue(2)) setAllCaps(a.getBoolean(2, false));
        if (a.hasValue(3)) setLetterSpacing(a.getFloat(3, 0));
        a.recycle();
    }

    public void setTextAppearance(int resId) {
        setTextAppearance(getContext(), resId);
    }

    private android.content.res.ColorStateList textColor = android.content.res.ColorStateList.valueOf(0xff000000);
    private android.content.res.ColorStateList hintTextColor, linkTextColor;

    public void setTextColor(android.content.res.ColorStateList colors) {
        if (colors == null) throw new NullPointerException();
        textColor = colors;
        paint.setColor(colors.getColorForState(getDrawableState(), colors.getDefaultColor()));
    }

    public final android.content.res.ColorStateList getTextColors() { return textColor; }
    public final int getCurrentTextColor() { return paint.getColor(); }
    public void setHintTextColor(android.content.res.ColorStateList colors) { hintTextColor = colors; }
    public final android.content.res.ColorStateList getHintTextColors() { return hintTextColor; }
    public final void setLinkTextColor(int color) { linkTextColor = android.content.res.ColorStateList.valueOf(color); }
    public final void setLinkTextColor(android.content.res.ColorStateList colors) { linkTextColor = colors; }
    public final android.content.res.ColorStateList getLinkTextColors() { return linkTextColor; }
    public void setHighlightColor(int color) {}

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        paint.setColor(textColor.getColorForState(getDrawableState(), textColor.getDefaultColor()));
        int[] state = getDrawableState();
        for (android.graphics.drawable.Drawable d : compound) if (d != null && d.isStateful()) d.setState(state);
    }

    @Override
    protected boolean verifyDrawable(android.graphics.drawable.Drawable who) {
        if (super.verifyDrawable(who)) return true;
        for (android.graphics.drawable.Drawable d : compound) if (d == who) return true;
        return false;
    }

    // Compound drawables (left, top, right, bottom): kept and stateful, never drawn.
    private final android.graphics.drawable.Drawable[] compound = new android.graphics.drawable.Drawable[4];
    private int compoundPadding;

    public void setCompoundDrawables(android.graphics.drawable.Drawable left, android.graphics.drawable.Drawable top,
                                     android.graphics.drawable.Drawable right, android.graphics.drawable.Drawable bottom) {
        android.graphics.drawable.Drawable[] next = {left, top, right, bottom};
        for (int i = 0; i < 4; i++) {
            if (compound[i] != null && compound[i] != next[i]) compound[i].setCallback(null);
            compound[i] = next[i];
            if (next[i] != null) {
                next[i].setCallback(this);
                if (next[i].isStateful()) next[i].setState(getDrawableState());
            }
        }
        requestLayout();
    }

    public void setCompoundDrawablesRelative(android.graphics.drawable.Drawable start, android.graphics.drawable.Drawable top,
                                             android.graphics.drawable.Drawable end, android.graphics.drawable.Drawable bottom) {
        setCompoundDrawables(start, top, end, bottom);
    }

    public void setCompoundDrawablesWithIntrinsicBounds(android.graphics.drawable.Drawable left, android.graphics.drawable.Drawable top,
                                                        android.graphics.drawable.Drawable right, android.graphics.drawable.Drawable bottom) {
        for (android.graphics.drawable.Drawable d : new android.graphics.drawable.Drawable[] {left, top, right, bottom}) {
            if (d != null) d.setBounds(0, 0, Math.max(0, d.getIntrinsicWidth()), Math.max(0, d.getIntrinsicHeight()));
        }
        setCompoundDrawables(left, top, right, bottom);
    }

    public void setCompoundDrawablesRelativeWithIntrinsicBounds(android.graphics.drawable.Drawable start, android.graphics.drawable.Drawable top,
                                                                android.graphics.drawable.Drawable end, android.graphics.drawable.Drawable bottom) {
        setCompoundDrawablesWithIntrinsicBounds(start, top, end, bottom);
    }

    public void setCompoundDrawablesWithIntrinsicBounds(int left, int top, int right, int bottom) {
        Context c = getContext();
        setCompoundDrawablesWithIntrinsicBounds(left == 0 ? null : c.getDrawable(left), top == 0 ? null : c.getDrawable(top),
                right == 0 ? null : c.getDrawable(right), bottom == 0 ? null : c.getDrawable(bottom));
    }

    public android.graphics.drawable.Drawable[] getCompoundDrawables() { return compound.clone(); }
    public android.graphics.drawable.Drawable[] getCompoundDrawablesRelative() { return compound.clone(); }
    public void setCompoundDrawablePadding(int pad) { compoundPadding = pad; requestLayout(); }
    public int getCompoundDrawablePadding() { return compoundPadding; }
    public void setCompoundDrawableTintList(android.content.res.ColorStateList tint) {}
    public void setCompoundDrawableTintMode(android.graphics.PorterDuff.Mode mode) {}

    private int compoundSide(int i, int padding, boolean horizontal) {
        android.graphics.drawable.Drawable d = compound[i];
        if (d == null) return padding;
        android.graphics.Rect b = d.getBounds();
        return padding + compoundPadding + (horizontal ? b.width() : b.height());
    }

    public int getCompoundPaddingLeft() { return compoundSide(0, getPaddingLeft(), true); }
    public int getCompoundPaddingTop() { return compoundSide(1, getPaddingTop(), false); }
    public int getCompoundPaddingRight() { return compoundSide(2, getPaddingRight(), true); }
    public int getCompoundPaddingBottom() { return compoundSide(3, getPaddingBottom(), false); }
    public int getCompoundPaddingStart() { return getCompoundPaddingLeft(); }
    public int getCompoundPaddingEnd() { return getCompoundPaddingRight(); }
    public int getTotalPaddingLeft() { return getCompoundPaddingLeft(); }
    public int getTotalPaddingRight() { return getCompoundPaddingRight(); }
    public int getTotalPaddingTop() { return getCompoundPaddingTop(); }
    public int getTotalPaddingBottom() { return getCompoundPaddingBottom(); }

    private android.text.InputFilter[] filters = new android.text.InputFilter[0];

    /** As Android's for setText: each filter may replace the new text (the native dialog's answers too). */
    public void setFilters(android.text.InputFilter[] filters) {
        if (filters == null) throw new IllegalArgumentException();
        this.filters = filters.clone();
    }

    public android.text.InputFilter[] getFilters() { return filters.clone(); }

    // Auto-sizing: kept, never applied (the native app sizes its own text).
    public static final int AUTO_SIZE_TEXT_TYPE_NONE = 0, AUTO_SIZE_TEXT_TYPE_UNIFORM = 1;
    private int autoSizeType;
    private int[] autoSizeConfig = {-1, -1, -1};
    private int[] autoSizePresets = {};

    public void setAutoSizeTextTypeWithDefaults(int type) { autoSizeType = type; }
    public void setAutoSizeTextTypeUniformWithConfiguration(int min, int max, int step, int unit) {
        autoSizeType = AUTO_SIZE_TEXT_TYPE_UNIFORM;
        android.util.DisplayMetrics m = getContext().getResources().getDisplayMetrics();
        autoSizeConfig = new int[] {Math.round(android.util.TypedValue.applyDimension(unit, min, m)),
                Math.round(android.util.TypedValue.applyDimension(unit, max, m)), Math.round(android.util.TypedValue.applyDimension(unit, step, m))};
    }
    public void setAutoSizeTextTypeUniformWithPresetSizes(int[] presetSizes, int unit) {
        autoSizeType = AUTO_SIZE_TEXT_TYPE_UNIFORM;
        autoSizePresets = presetSizes.clone();
    }
    public int getAutoSizeTextType() { return autoSizeType; }
    public int getAutoSizeMinTextSize() { return autoSizeConfig[0]; }
    public int getAutoSizeMaxTextSize() { return autoSizeConfig[1]; }
    public int getAutoSizeStepGranularity() { return autoSizeConfig[2]; }
    public int[] getAutoSizeTextAvailableSizes() { return autoSizePresets.clone(); }

    private android.view.ActionMode.Callback selectionCallback, insertionCallback;
    public void setCustomSelectionActionModeCallback(android.view.ActionMode.Callback actionModeCallback) { selectionCallback = actionModeCallback; }
    public android.view.ActionMode.Callback getCustomSelectionActionModeCallback() { return selectionCallback; }
    public void setCustomInsertionActionModeCallback(android.view.ActionMode.Callback actionModeCallback) { insertionCallback = actionModeCallback; }
    public android.view.ActionMode.Callback getCustomInsertionActionModeCallback() { return insertionCallback; }

    private android.view.textclassifier.TextClassifier classifier;
    public void setTextClassifier(android.view.textclassifier.TextClassifier textClassifier) { classifier = textClassifier; }
    public android.view.textclassifier.TextClassifier getTextClassifier() {
        return classifier != null ? classifier : android.view.textclassifier.TextClassifier.NO_OP;
    }

    private int maxLines = Integer.MAX_VALUE, breakStrategy, hyphenation;
    private float spacingAdd, spacingMult = 1f;
    private boolean includeFontPadding = true, horizontallyScrolling;
    private java.util.Locale textLocale;

    public int getMaxLines() { return maxLines; }
    public int getBreakStrategy() { return breakStrategy; }
    public void setBreakStrategy(int breakStrategy) { this.breakStrategy = breakStrategy; }
    public int getHyphenationFrequency() { return hyphenation; }
    public void setHyphenationFrequency(int hyphenationFrequency) { hyphenation = hyphenationFrequency; }
    public float getLineSpacingExtra() { return spacingAdd; }
    public float getLineSpacingMultiplier() { return spacingMult; }
    public boolean getIncludeFontPadding() { return includeFontPadding; }
    public void setIncludeFontPadding(boolean includepad) { includeFontPadding = includepad; }
    public boolean isHorizontallyScrollable() { return horizontallyScrolling; }
    public void setHorizontallyScrolling(boolean whether) { horizontallyScrolling = whether; }
    public void setTextLocale(java.util.Locale locale) { textLocale = locale; paint.setTextLocale(locale); }
    public void setTextLocales(android.os.LocaleList locales) { setTextLocale(locales.get(0)); }
    public java.util.Locale getTextLocale() { return textLocale != null ? textLocale : java.util.Locale.getDefault(); }
    public void setFirstBaselineToTopHeight(int firstBaselineToTopHeight) {}
    public void setLastBaselineToBottomHeight(int lastBaselineToBottomHeight) {}
    public void setLineHeight(int lineHeight) {}
    public void setLineHeight(int unit, float lineHeight) {}
    public boolean setFontVariationSettings(String fontVariationSettings) { return paint.setFontVariationSettings(fontVariationSettings); }
    public void setElegantTextHeight(boolean elegant) {}
    public void setShadowLayer(float radius, float dx, float dy, int color) {}
    public void setPaintFlags(int flags) { paint.setFlags(flags); }
    public int getPaintFlags() { return paint.getFlags(); }

    /** No text layout before the native app shows the text (Android's is null until laid out, too). */
    public final android.text.Layout getLayout() { return null; }
    public int getOffsetForPosition(float x, float y) { return -1; }
    public android.text.TextDirectionHeuristic getTextDirectionHeuristic() { return android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR; }
    public void beginBatchEdit() {}
    public void endBatchEdit() {}
    public boolean onTextContextMenuItem(int id) { return false; }
    public final android.text.Editable getEditableText() { return text instanceof android.text.Editable ? (android.text.Editable) text : null; }

    private android.text.method.KeyListener keyListener;
    public void setKeyListener(android.text.method.KeyListener input) { keyListener = input; }
    public final android.text.method.KeyListener getKeyListener() { return keyListener; }
    public void setRawInputType(int type) { inputType = type; }
    public void setImeOptions(int imeOptions) {}

    private boolean allCaps;

    /** Stored only: the app shows the text as given (Material buttons set it false anyway). */
    public void setAllCaps(boolean allCaps) {
        this.allCaps = allCaps;
    }

    public boolean isAllCaps() {
        return allCaps;
    }

    public void setTextColor(int color) {
        setTextColor(android.content.res.ColorStateList.valueOf(color));
    }

    public void setHintTextColor(int color) {
        hintTextColor = android.content.res.ColorStateList.valueOf(color);
    }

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

    public void setLineSpacing(float add, float mult) {
        spacingAdd = add;
        spacingMult = mult;
    }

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

    public void setMaxLines(int maxLines) {
        this.maxLines = maxLines;
    }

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
