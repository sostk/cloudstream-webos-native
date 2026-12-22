// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.util.Locale;

/** Android's LocaleList: the user's locales in order. The runtime has one, the JVM default. */
public final class LocaleList {
    private final Locale[] list;

    public LocaleList(Locale... list) {
        this.list = list.clone();
    }

    public static LocaleList getDefault() {
        return new LocaleList(Locale.getDefault());
    }

    public static LocaleList getAdjustedDefault() {
        return getDefault();
    }

    /** As Android's: sets the JVM default locale to the first. */
    public static void setDefault(LocaleList locales) {
        if (locales != null && !locales.isEmpty()) Locale.setDefault(locales.get(0));
    }

    public static LocaleList getEmptyLocaleList() {
        return new LocaleList();
    }

    public static LocaleList forLanguageTags(String tags) {
        if (tags == null || tags.isEmpty()) return getEmptyLocaleList();
        String[] parts = tags.split(",");
        Locale[] out = new Locale[parts.length];
        for (int i = 0; i < parts.length; i++) out[i] = Locale.forLanguageTag(parts[i].trim());
        return new LocaleList(out);
    }

    public Locale get(int index) {
        return index >= 0 && index < list.length ? list[index] : null;
    }

    public int size() {
        return list.length;
    }

    public boolean isEmpty() {
        return list.length == 0;
    }

    public String toLanguageTags() {
        StringBuilder b = new StringBuilder();
        for (Locale l : list) b.append(b.length() == 0 ? "" : ",").append(l.toLanguageTag());
        return b.toString();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof LocaleList && java.util.Arrays.equals(list, ((LocaleList) o).list);
    }

    @Override
    public int hashCode() {
        return java.util.Arrays.hashCode(list);
    }
}
