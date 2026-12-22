// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

public class URLSpan extends ClickableSpan implements ParcelableSpan {
    private final String url;

    public URLSpan(String url) {
        this.url = url;
    }

    public String getURL() {
        return url;
    }

    /** Android opens the link in a browser; the TV app does not open plugin links from text. */
    @Override
    public void onClick(android.view.View widget) {
        throw org.csweb.compat.Unsupported.of("opening a link from text (" + url + ")");
    }

    @Override public int getSpanTypeId() { return 11; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) { throw org.csweb.compat.Unsupported.of("Parcel"); }
}
