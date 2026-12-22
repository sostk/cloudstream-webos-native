// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.text.TextPaint;

public class LocaleSpan extends MetricAffectingSpan {
    private final android.os.LocaleList locales;

    public LocaleSpan(java.util.Locale locale) {
        this(locale == null ? android.os.LocaleList.getEmptyLocaleList() : new android.os.LocaleList(locale));
    }

    public LocaleSpan(android.os.LocaleList locales) {
        this.locales = locales;
    }

    public java.util.Locale getLocale() { return locales.get(0); }
    public android.os.LocaleList getLocales() { return locales; }

    @Override
    public void updateDrawState(TextPaint ds) {
        updateMeasureState(ds);
    }

    @Override
    public void updateMeasureState(TextPaint paint) {
        paint.setTextLocales(locales);
    }
}
