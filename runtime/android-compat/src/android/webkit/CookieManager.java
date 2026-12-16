// SPDX-License-Identifier: GPL-3.0-or-later
// The WebView cookie store: what plugins set, and what the pages of live and past WebViews held when asked
// or when they finished loading. Cookies of the plugin's own HTTP requests live in its HTTP client.
package android.webkit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CookieManager {
    private static final CookieManager INSTANCE = new CookieManager();

    private final Map<String, Map<String, String>> byHost = new LinkedHashMap<>();
    private final List<String[]> given = new ArrayList<>();

    protected CookieManager() {}

    public static CookieManager getInstance() {
        return INSTANCE;
    }

    private static String host(String url) {
        String s = url == null ? "" : url;
        int at = s.indexOf("://");
        if (at >= 0) s = s.substring(at + 3);
        for (int i = 0; i < s.length(); i++) if ("/:?#".indexOf(s.charAt(i)) >= 0) return s.substring(0, i).toLowerCase(java.util.Locale.ROOT);
        return s.toLowerCase(java.util.Locale.ROOT);
    }

    public String getCookie(String url) {
        String live = WebView.liveCookies(url);
        if (live != null) keep(url, live);
        synchronized (this) {
            Map<String, String> m = byHost.get(host(url));
            if (m == null || m.isEmpty()) return null;
            StringBuilder b = new StringBuilder();
            for (Map.Entry<String, String> e : m.entrySet()) {
                if (b.length() > 0) b.append("; ");
                b.append(e.getKey()).append('=').append(e.getValue());
            }
            return b.toString();
        }
    }

    synchronized void keep(String url, String header) {
        Map<String, String> m = byHost.computeIfAbsent(host(url), k -> new LinkedHashMap<>());
        for (String c : header.split(";")) {
            int eq = c.indexOf('=');
            if (eq > 0) m.put(c.substring(0, eq).trim(), c.substring(eq + 1).trim());
        }
    }

    synchronized List<String[]> given() {
        return new ArrayList<>(given);
    }

    public void setCookie(String url, String value) {
        if (url == null || value == null) return;
        synchronized (this) {
            given.add(new String[] {url, value});
            int semi = value.indexOf(';');
            keep(url, semi < 0 ? value : value.substring(0, semi));
        }
        WebView.giveCookie(url, value);
    }

    public void setCookie(String url, String value, ValueCallback<Boolean> callback) {
        setCookie(url, value);
        if (callback != null) callback.onReceiveValue(true);
    }

    private synchronized void clear() {
        byHost.clear();
        given.clear();
    }

    public boolean hasCookies() { return !byHost.isEmpty(); }

    public void removeAllCookies(ValueCallback<Boolean> callback) {
        clear();
        if (callback != null) callback.onReceiveValue(true);
    }

    public void removeSessionCookies(ValueCallback<Boolean> callback) {
        if (callback != null) callback.onReceiveValue(false);
    }

    public void removeAllCookie() { clear(); }

    public void setAcceptCookie(boolean accept) {}

    public boolean acceptCookie() { return true; }

    public void setAcceptThirdPartyCookies(WebView webview, boolean accept) {}

    public boolean acceptThirdPartyCookies(WebView webview) { return true; }

    public void flush() {}
}
