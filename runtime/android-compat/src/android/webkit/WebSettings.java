// SPDX-License-Identifier: GPL-3.0-or-later
// Kept for what the engine (Lightwebview) can be told: the user agent. It always runs scripts, keeps DOM
// storage and leaves images alone.
package android.webkit;

public class WebSettings {
    public static final int LOAD_DEFAULT = -1, LOAD_CACHE_ELSE_NETWORK = 1, LOAD_NO_CACHE = 2, LOAD_CACHE_ONLY = 3;
    public static final int MIXED_CONTENT_ALWAYS_ALLOW = 0, MIXED_CONTENT_NEVER_ALLOW = 1, MIXED_CONTENT_COMPATIBILITY_MODE = 2;
    static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36";

    private String userAgent = USER_AGENT;
    private boolean javaScript;

    WebSettings() {}

    public static String getDefaultUserAgent(android.content.Context context) {
        return USER_AGENT;
    }

    public String getUserAgentString() {
        return userAgent;
    }

    public void setUserAgentString(String ua) {
        userAgent = ua == null || ua.isEmpty() ? USER_AGENT : ua;
    }

    public void setJavaScriptEnabled(boolean flag) { javaScript = flag; }
    public boolean getJavaScriptEnabled() { return javaScript; }
    public boolean getDomStorageEnabled() { return true; }
    private int cacheMode = LOAD_DEFAULT;
    public void setCacheMode(int mode) { cacheMode = mode; }
    public int getCacheMode() { return cacheMode; }
    public void setMixedContentMode(int mode) {}
    public void setTextZoom(int percent) {}
    public void setAllowContentAccess(boolean v) {}
    public void setAllowFileAccess(boolean v) {}
    public void setBlockNetworkImage(boolean v) {}
    public void setBlockNetworkLoads(boolean v) {}
    public void setDatabaseEnabled(boolean v) {}
    public void setDomStorageEnabled(boolean v) {}
    public void setLoadsImagesAutomatically(boolean v) {}
    public void setMediaPlaybackRequiresUserGesture(boolean v) {}
    public void setJavaScriptCanOpenWindowsAutomatically(boolean v) {}
    public void setSupportZoom(boolean v) {}
    public void setBuiltInZoomControls(boolean v) {}
    public void setDisplayZoomControls(boolean v) {}
    public void setUseWideViewPort(boolean v) {}
    public void setLoadWithOverviewMode(boolean v) {}
    public void setSupportMultipleWindows(boolean v) {}
    public void setGeolocationEnabled(boolean v) {}
    public void setSafeBrowsingEnabled(boolean v) {}
    public void setAllowFileAccessFromFileURLs(boolean v) {}
    public void setAllowUniversalAccessFromFileURLs(boolean v) {}
    public void setOffscreenPreRaster(boolean v) {}
}
