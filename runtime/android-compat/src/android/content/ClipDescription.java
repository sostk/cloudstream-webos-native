// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

public class ClipDescription {
    public static final String MIMETYPE_TEXT_PLAIN = "text/plain", MIMETYPE_TEXT_HTML = "text/html",
            MIMETYPE_TEXT_URILIST = "text/uri-list", MIMETYPE_TEXT_INTENT = "text/vnd.android.intent";

    private final CharSequence label;
    private final String[] mimeTypes;

    public ClipDescription(CharSequence label, String[] mimeTypes) {
        if (mimeTypes == null) throw new NullPointerException("mimeTypes is null");
        this.label = label;
        this.mimeTypes = mimeTypes.clone();
    }

    public ClipDescription(ClipDescription o) {
        this(o.label, o.mimeTypes);
    }

    public CharSequence getLabel() { return label; }
    public int getMimeTypeCount() { return mimeTypes.length; }
    public String getMimeType(int index) { return mimeTypes[index]; }

    public static boolean compareMimeTypes(String concreteType, String desiredType) {
        if (desiredType.equals("*/*") || desiredType.equals(concreteType)) return true;
        int slash = desiredType.indexOf('/');
        return desiredType.endsWith("/*") && concreteType.regionMatches(0, desiredType, 0, slash + 1);
    }

    public boolean hasMimeType(String mimeType) {
        for (String t : mimeTypes) if (compareMimeTypes(t, mimeType)) return true;
        return false;
    }
}
