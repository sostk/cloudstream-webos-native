// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;
import android.content.res.Resources;

/**
 * As Android's: a context with a theme of its own, made from its base context's theme with a style
 * applied, and a layout inflater of its own (so factories set on it stay with it).
 */
public class ContextThemeWrapper extends android.content.ContextWrapper {
    private int themeResource;
    private Resources.Theme theme;
    private LayoutInflater inflater;
    private android.content.res.Configuration overrideConfiguration;

    public ContextThemeWrapper() {
        super(null);
    }

    public ContextThemeWrapper(Context base, int themeResId) {
        super(base);
        themeResource = themeResId;
    }

    public ContextThemeWrapper(Context base, Resources.Theme theme) {
        super(base);
        this.theme = theme;
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(newBase);
    }

    /** The runtime has one configuration (the TV plane's): an override is kept and changes nothing. */
    public void applyOverrideConfiguration(android.content.res.Configuration overrideConfiguration) {
        if (this.overrideConfiguration != null) throw new IllegalStateException("Override configuration has already been set");
        this.overrideConfiguration = new android.content.res.Configuration(overrideConfiguration);
    }

    public android.content.res.Configuration getOverrideConfiguration() {
        return overrideConfiguration;
    }

    @Override
    public void setTheme(int resid) {
        if (themeResource != resid) {
            themeResource = resid;
            initializeTheme();
        }
    }

    public void setTheme(Resources.Theme theme) {
        this.theme = theme;
    }

    public int getThemeResId() {
        return themeResource;
    }

    @Override
    public Resources.Theme getTheme() {
        if (theme != null) return theme;
        initializeTheme();
        return theme;
    }

    @Override
    public Object getSystemService(String name) {
        if (LAYOUT_INFLATER_SERVICE.equals(name)) {
            if (inflater == null) inflater = LayoutInflater.from(getBaseContext()).cloneInContext(this);
            return inflater;
        }
        return getBaseContext().getSystemService(name);
    }

    protected void onApplyThemeResource(Resources.Theme theme, int resId, boolean first) {
        theme.applyStyle(resId, true);
    }

    private void initializeTheme() {
        boolean first = theme == null;
        if (first) {
            theme = getResources().newTheme();
            Context base = getBaseContext();
            Resources.Theme baseTheme = base == null ? null : base.getTheme();
            if (baseTheme != null) theme.setTo(baseTheme);
        }
        onApplyThemeResource(theme, themeResource, first);
    }
}
