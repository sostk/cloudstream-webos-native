// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.util.AttributeSet;

public abstract class CompoundButton extends Button implements Checkable {
    public interface OnCheckedChangeListener {
        void onCheckedChanged(CompoundButton buttonView, boolean isChecked);
    }

    private boolean checked;
    private OnCheckedChangeListener listener;

    public CompoundButton(Context context) {
        super(context);
    }

    public CompoundButton(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public CompoundButton(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    private static final int[] CHECKED_STATE_SET = {0x010100a0};  // android:state_checked
    private android.graphics.drawable.Drawable buttonDrawable;

    public void setButtonDrawable(android.graphics.drawable.Drawable drawable) {
        if (buttonDrawable != null) buttonDrawable.setCallback(null);
        buttonDrawable = drawable;
        if (drawable != null) {
            drawable.setCallback(this);
            if (drawable.isStateful()) drawable.setState(getDrawableState());
        }
    }

    public void setButtonDrawable(int resId) {
        setButtonDrawable(resId == 0 ? null : getContext().getDrawable(resId));
    }

    public android.graphics.drawable.Drawable getButtonDrawable() {
        return buttonDrawable;
    }

    public void setButtonTintList(android.content.res.ColorStateList tint) {}

    @Override
    protected int[] onCreateDrawableState(int extraSpace) {
        int[] state = super.onCreateDrawableState(extraSpace + 1);
        if (isChecked()) mergeDrawableStates(state, CHECKED_STATE_SET);
        return state;
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (buttonDrawable != null && buttonDrawable.isStateful()) buttonDrawable.setState(getDrawableState());
    }

    @Override
    protected boolean verifyDrawable(android.graphics.drawable.Drawable who) {
        return who == buttonDrawable || super.verifyDrawable(who);
    }

    @Override
    public boolean isChecked() {
        return checked;
    }

    @Override
    public void setChecked(boolean checked) {
        if (this.checked == checked) return;
        this.checked = checked;
        refreshDrawableState();
        if (listener != null) listener.onCheckedChanged(this, checked);
    }

    @Override
    public void toggle() {
        setChecked(!checked);
    }

    @Override
    public boolean performClick() {
        toggle();
        return super.performClick();
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener listener) {
        this.listener = listener;
    }
}
