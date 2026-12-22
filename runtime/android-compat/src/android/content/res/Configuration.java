// SPDX-License-Identifier: GPL-3.0-or-later
// Configuration of the TV UI plane: landscape, television UI mode, 960x540 dp at xhdpi (1920x1080 px,
// the drawable measured on the reference TV, see docs/research/platform-capability-matrix.md).
package android.content.res;

import java.util.Locale;

public final class Configuration {
    public static final int ORIENTATION_UNDEFINED = 0, ORIENTATION_PORTRAIT = 1, ORIENTATION_LANDSCAPE = 2;
    public static final int UI_MODE_TYPE_MASK = 0x0f, UI_MODE_TYPE_NORMAL = 1, UI_MODE_TYPE_TELEVISION = 4;
    public static final int UI_MODE_NIGHT_MASK = 0x30, UI_MODE_NIGHT_NO = 0x10, UI_MODE_NIGHT_YES = 0x20;
    public static final int TOUCHSCREEN_NOTOUCH = 1;
    public static final int SCREENLAYOUT_SIZE_MASK = 0x0f, SCREENLAYOUT_SIZE_XLARGE = 4;

    public int orientation;
    public int uiMode;
    public int screenWidthDp;
    public int screenHeightDp;
    public int smallestScreenWidthDp;
    public int densityDpi;
    public int touchscreen;
    public int screenLayout;
    public float fontScale;
    public Locale locale;

    public void setToDefaults() {
        orientation = ORIENTATION_LANDSCAPE;
        uiMode = UI_MODE_TYPE_TELEVISION | UI_MODE_NIGHT_YES;
        screenWidthDp = 960;
        screenHeightDp = 540;
        smallestScreenWidthDp = 540;
        densityDpi = 320;
        touchscreen = TOUCHSCREEN_NOTOUCH;
        screenLayout = SCREENLAYOUT_SIZE_XLARGE;
        fontScale = 1f;
        setLocales(android.os.LocaleList.getDefault());
        screenLayout |= SCREENLAYOUT_LAYOUTDIR_LTR;
    }

    public static final int UI_MODE_TYPE_UNDEFINED = 0, UI_MODE_NIGHT_UNDEFINED = 0;
    public static final int KEYBOARD_NOKEYS = 1, KEYBOARDHIDDEN_NO = 1, KEYBOARDHIDDEN_YES = 2;
    public static final int NAVIGATION_DPAD = 2, NAVIGATIONHIDDEN_NO = 1;
    public static final int COLOR_MODE_UNDEFINED = 0;
    public static final int FONT_WEIGHT_ADJUSTMENT_UNDEFINED = Integer.MAX_VALUE;
    public static final int SCREENLAYOUT_LAYOUTDIR_MASK = 0xc0, SCREENLAYOUT_LAYOUTDIR_SHIFT = 6,
            SCREENLAYOUT_LAYOUTDIR_LTR = 0x40, SCREENLAYOUT_LAYOUTDIR_RTL = 0x80;

    /** The TV has a remote: d-pad navigation, no keyboard. */
    public int keyboard = KEYBOARD_NOKEYS, keyboardHidden = KEYBOARDHIDDEN_YES, hardKeyboardHidden = KEYBOARDHIDDEN_YES,
            navigation = NAVIGATION_DPAD, navigationHidden = NAVIGATIONHIDDEN_NO, mcc, mnc, colorMode,
            fontWeightAdjustment = FONT_WEIGHT_ADJUSTMENT_UNDEFINED;
    private android.os.LocaleList locales = android.os.LocaleList.getDefault();

    public Configuration() {
        setToDefaults();
    }

    public Configuration(Configuration o) {
        setTo(o);
    }

    public void setTo(Configuration o) {
        orientation = o.orientation; uiMode = o.uiMode; screenWidthDp = o.screenWidthDp; screenHeightDp = o.screenHeightDp;
        smallestScreenWidthDp = o.smallestScreenWidthDp; densityDpi = o.densityDpi; touchscreen = o.touchscreen;
        screenLayout = o.screenLayout; fontScale = o.fontScale; locale = o.locale; locales = o.locales;
        keyboard = o.keyboard; keyboardHidden = o.keyboardHidden; hardKeyboardHidden = o.hardKeyboardHidden;
        navigation = o.navigation; navigationHidden = o.navigationHidden; mcc = o.mcc; mnc = o.mnc;
        colorMode = o.colorMode; fontWeightAdjustment = o.fontWeightAdjustment;
    }

    /** Which fields differ, as ActivityInfo.CONFIG_* bits (only the ones that can differ here). */
    public int diff(Configuration o) {
        int d = 0;
        if (o.fontScale != fontScale) d |= 0x40000000;
        if (!java.util.Objects.equals(o.locales, locales)) d |= 0x0004;
        if (o.orientation != orientation) d |= 0x0080;
        if (o.uiMode != uiMode) d |= 0x0200;
        if (o.screenWidthDp != screenWidthDp || o.screenHeightDp != screenHeightDp) d |= 0x0400;
        if (o.smallestScreenWidthDp != smallestScreenWidthDp) d |= 0x0800;
        if (o.densityDpi != densityDpi) d |= 0x1000;
        if (o.screenLayout != screenLayout) d |= 0x2000;
        if (o.fontWeightAdjustment != fontWeightAdjustment) d |= 0x10000000;
        return d;
    }

    public int updateFrom(Configuration o) {
        int d = diff(o);
        setTo(o);
        return d;
    }

    public static boolean needNewResources(int configChanges, int interestingChanges) {
        return (configChanges & (interestingChanges | 0x40000000)) != 0;
    }

    public android.os.LocaleList getLocales() {
        return locales;
    }

    public void setLocales(android.os.LocaleList locales) {
        this.locales = locales == null ? android.os.LocaleList.getEmptyLocaleList() : locales;
        locale = this.locales.isEmpty() ? null : this.locales.get(0);
    }

    public void setLocale(Locale loc) {
        setLocales(loc == null ? android.os.LocaleList.getEmptyLocaleList() : new android.os.LocaleList(loc));
    }

    public int getLayoutDirection() {
        return (screenLayout & SCREENLAYOUT_LAYOUTDIR_MASK) == SCREENLAYOUT_LAYOUTDIR_RTL ? 1 : 0;
    }

    public void setLayoutDirection(Locale loc) {
        int rtl = loc != null && android.text.TextUtils.getLayoutDirectionFromLocale(loc) == 1 ? SCREENLAYOUT_LAYOUTDIR_RTL : SCREENLAYOUT_LAYOUTDIR_LTR;
        screenLayout = (screenLayout & ~SCREENLAYOUT_LAYOUTDIR_MASK) | rtl;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Configuration && diff((Configuration) o) == 0;
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(orientation, uiMode, screenWidthDp, screenHeightDp, densityDpi, fontScale, locales);
    }
}
