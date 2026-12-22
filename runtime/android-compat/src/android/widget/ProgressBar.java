// SPDX-License-Identifier: GPL-3.0-or-later
// A progress bar: kept with its values and never drawn (the dialog protocol does not describe it).
package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.AttributeSet;
import android.view.View;

public class ProgressBar extends View {
    private int min, max = 100, progress, secondary;
    private boolean indeterminate;
    private ColorStateList tint, backgroundTint;

    public ProgressBar(Context context) {
        super(context);
    }

    public ProgressBar(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public ProgressBar(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public synchronized void setMax(int max) {
        if (max < min) max = min;
        this.max = max;
        if (progress > max) progress = max;
    }

    public synchronized void setMin(int min) {
        if (min > max) min = max;
        this.min = min;
        if (progress < min) progress = min;
    }

    public synchronized int getMax() { return max; }
    public synchronized int getMin() { return min; }

    public synchronized void setProgress(int progress) {
        this.progress = Math.max(min, Math.min(max, progress));
    }

    public void setProgress(int progress, boolean animate) {
        setProgress(progress);
    }

    public synchronized int getProgress() { return indeterminate ? 0 : progress; }

    public synchronized void setSecondaryProgress(int p) { secondary = Math.max(min, Math.min(max, p)); }
    public synchronized int getSecondaryProgress() { return indeterminate ? 0 : secondary; }

    public synchronized void setIndeterminate(boolean indeterminate) { this.indeterminate = indeterminate; }
    public synchronized boolean isIndeterminate() { return indeterminate; }

    public void setProgressTintList(ColorStateList tint) { this.tint = tint; }
    public ColorStateList getProgressTintList() { return tint; }
    public void setProgressBackgroundTintList(ColorStateList tint) { backgroundTint = tint; }
    public void setIndeterminateTintList(ColorStateList tint) {}

    private android.graphics.drawable.Drawable progressDrawable, indeterminateDrawable;

    public void setProgressDrawable(android.graphics.drawable.Drawable d) { progressDrawable = d; }
    public android.graphics.drawable.Drawable getProgressDrawable() { return progressDrawable; }
    public void setIndeterminateDrawable(android.graphics.drawable.Drawable d) { indeterminateDrawable = d; }
    public android.graphics.drawable.Drawable getIndeterminateDrawable() { return indeterminateDrawable; }
}
