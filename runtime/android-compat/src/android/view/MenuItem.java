// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view;

public interface MenuItem {
    boolean collapseActionView();
    boolean expandActionView();
    android.view.View getActionView();
    int getAlphabeticModifiers();
    java.lang.CharSequence getContentDescription();
    android.content.res.ColorStateList getIconTintList();
    android.graphics.PorterDuff.Mode getIconTintMode();
    int getItemId();
    int getNumericModifiers();
    java.lang.CharSequence getTooltipText();
    boolean isActionViewExpanded();
    android.view.MenuItem setActionView(int p0);
    android.view.MenuItem setActionView(android.view.View p0);
    android.view.MenuItem setAlphabeticShortcut(char p0, int p1);
    android.view.MenuItem setContentDescription(java.lang.CharSequence p0);
    android.view.MenuItem setIcon(android.graphics.drawable.Drawable p0);
    android.view.MenuItem setIconTintList(android.content.res.ColorStateList p0);
    android.view.MenuItem setIconTintMode(android.graphics.PorterDuff.Mode p0);
    android.view.MenuItem setNumericShortcut(char p0, int p1);
    android.view.MenuItem setOnActionExpandListener(android.view.MenuItem.OnActionExpandListener p0);
    android.view.MenuItem setOnMenuItemClickListener(android.view.MenuItem.OnMenuItemClickListener p0);
    android.view.MenuItem setShortcut(char p0, char p1, int p2, int p3);
    void setShowAsAction(int p0);
    android.view.MenuItem setTooltipText(java.lang.CharSequence p0);

    public static interface OnActionExpandListener {
    }

    public static interface OnMenuItemClickListener {
    }
}
