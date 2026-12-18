// SPDX-License-Identifier: GPL-3.0-or-later
// Android's WebView for pages nobody sees: plugins load a player or challenge page, watch its requests and
// run scripts in it. The engine is Lightwebview, one process per WebView (lwv-host, its path in the
// system property csweb.webview.host), so a page cannot take the runtime down. Nothing is drawn and touches do nothing.
package android.webkit;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.Log;
import android.view.ViewGroup;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class WebView extends ViewGroup {
    /** onCreateWindow's message carries one: the plugin puts the new window's WebView in it. */
    public class WebViewTransport {
        private WebView webview;

        public synchronized void setWebView(WebView webview) {
            this.webview = webview;
        }

        public synchronized WebView getWebView() {
            return webview;
        }
    }

    private static final String TAG = "WebView";
    private static final List<WebView> LIVE = new CopyOnWriteArrayList<>();

    private static final int MAX_LIVE = 8;

    private final WebSettings settings = new WebSettings();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Object> interfaces = new LinkedHashMap<>();
    private final Map<Integer, ValueCallback<String>> evals = new ConcurrentHashMap<>();
    private final Map<Integer, SynchronousQueue<String>> asked = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(1);
    // shouldInterceptRequest may block on the network and run coroutines: not on the reader thread.
    private final ExecutorService intercepts = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "webview-intercept");
        t.setDaemon(true);
        return t;
    });
    private volatile WebViewClient client = new WebViewClient();
    private volatile WebChromeClient chrome = new WebChromeClient();
    private volatile String url, title;
    private volatile int progress = 100;
    private volatile boolean destroyed;
    private Process process;
    private OutputStream in;

    public WebView(Context context) {
        super(context);
        if (System.getProperty("csweb.webview.host") == null) throw org.csweb.compat.Unsupported.of("WebView (no engine in this package)");
    }

    public WebView(Context context, AttributeSet attrs) {
        this(context);
    }

    public WebView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context);
    }

    public static void setWebContentsDebuggingEnabled(boolean enabled) {}

    public WebSettings getSettings() { return settings; }
    public void setWebViewClient(WebViewClient client) { this.client = client == null ? new WebViewClient() : client; }
    public WebViewClient getWebViewClient() { return client; }
    public void setWebChromeClient(WebChromeClient client) { chrome = client == null ? new WebChromeClient() : client; }
    public WebChromeClient getWebChromeClient() { return chrome; }
    public String getUrl() { return url; }
    public String getOriginalUrl() { return url; }
    public String getTitle() { return title; }
    public int getProgress() { return progress; }
    public boolean canGoBack() { return false; }
    public void goBack() {}
    public void onPause() {}
    public void onResume() {}
    public void pauseTimers() {}
    public void resumeTimers() {}
    public void clearCache(boolean includeDiskFiles) {}
    public void clearHistory() {}
    public void clearFormData() {}

    public void addJavascriptInterface(Object object, String name) {
        synchronized (this) {
            interfaces.put(name, object);
        }
    }

    public void removeJavascriptInterface(String name) {
        synchronized (this) {
            interfaces.remove(name);
        }
    }

    public void loadUrl(String url) {
        loadUrl(url, Collections.emptyMap());
    }

    public void loadUrl(String url, Map<String, String> additionalHttpHeaders) {
        if (url.startsWith("javascript:")) {
            evaluateJavascript(url.substring(11), null);
            return;
        }
        this.url = url;
        send("user " + b64(interfaceScript()));
        send("load " + b64(url) + " " + b64(lines(additionalHttpHeaders)));
    }

    public void loadData(String data, String mimeType, String encoding) {
        loadDataWithBaseURL("about:blank", data, mimeType, encoding, null);
    }

    public void loadDataWithBaseURL(String baseUrl, String data, String mimeType, String encoding, String historyUrl) {
        url = baseUrl;
        send("user " + b64(interfaceScript()));
        send("html " + b64(baseUrl == null ? "" : baseUrl) + " " + b64(data));
    }

    public void evaluateJavascript(String script, ValueCallback<String> resultCallback) {
        int id = nextId.getAndIncrement();
        if (resultCallback != null) evals.put(id, resultCallback);
        send("eval " + id + " " + b64(script));
    }

    public void reload() { send("reload"); }

    public void stopLoading() {
        if (in != null) send("stop");
    }

    public void destroy() {
        Process p;
        synchronized (this) {
            if (destroyed) return;
            destroyed = true;
            p = process;
        }
        LIVE.remove(this);
        intercepts.shutdown();
        if (p == null) return;
        write("quit");
        Thread t = new Thread(() -> {
            try {
                if (!p.waitFor(2, TimeUnit.SECONDS)) p.destroyForcibly();
            } catch (InterruptedException e) {
                p.destroyForcibly();
            }
        }, "webview-end");
        t.setDaemon(true);
        t.start();
    }

    // ---- the engine process ------------------------------------------------------------------------

    private static String b64(String s) {
        return b64(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String b64(byte[] b) {
        return b.length == 0 ? "-" : java.util.Base64.getEncoder().encodeToString(b);
    }

    private static String text(String field) {
        return "-".equals(field) ? "" : new String(java.util.Base64.getDecoder().decode(field), StandardCharsets.UTF_8);
    }

    private static String lines(Map<String, String> headers) {
        StringBuilder b = new StringBuilder();
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getKey() == null || e.getValue() == null || (e.getKey() + e.getValue()).indexOf('\n') >= 0) continue;
                b.append(e.getKey()).append('\n').append(e.getValue()).append('\n');
            }
        }
        return b.toString();
    }

    private void send(String line) {
        synchronized (this) {
            if (destroyed) return;
            if (process == null && !start()) return;
        }
        write(line);
    }

    private void write(String line) {
        OutputStream o = in;
        if (o == null) return;
        synchronized (o) {
            try {
                o.write((line + "\n").getBytes(StandardCharsets.US_ASCII));
                o.flush();
            } catch (IOException e) {
                Log.w(TAG, "the page's engine has gone");
            }
        }
    }

    private boolean start() {
        try {
            ProcessBuilder b = new ProcessBuilder(System.getProperty("csweb.webview.host"), "--ua", settings.getUserAgentString());
            // Sites' files for the next pages, as Android's WebView keeps them for an app.
            String cache = System.getProperty("csweb.webview.cache");
            if (cache != null && settings.getCacheMode() != WebSettings.LOAD_NO_CACHE) Collections.addAll(b.command(), "--cache", cache);
            b.redirectError(ProcessBuilder.Redirect.INHERIT);
            process = b.start();
        } catch (IOException e) {
            Log.e(TAG, "cannot start the engine: " + e);
            main.post(() -> {
                if (!destroyed) client.onPageFinished(this, url);
            });
            return false;
        }
        in = process.getOutputStream();
        // A plugin cancelled half-way may never call destroy(): the oldest page ends when there are too many.
        while (LIVE.size() >= MAX_LIVE) LIVE.get(0).destroy();
        LIVE.add(this);
        for (String[] c : CookieManager.getInstance().given()) write("cookie " + b64(c[0]) + " " + b64(c[1]));
        BufferedReader out = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.US_ASCII));
        Thread t = new Thread(() -> {
            try {
                for (String line; (line = out.readLine()) != null; ) event(line.split(" "));
            } catch (IOException e) {
                // destroyed
            }
        }, "webview-events");
        t.setDaemon(true);
        t.start();
        return true;
    }

    private void event(String[] f) {
        switch (f[0]) {
            case "req": request(f); break;
            case "dns": {
                String host = text(f[2]);
                Thread t = new Thread(() -> write("ans " + f[1] + " " + org.csweb.compat.WebDns.lookup(host)), "webview-dns");
                t.setDaemon(true);
                t.start();
                break;
            }
            case "nav": {
                Request r = new Request(text(f[2]), "GET", true, Collections.emptyMap());
                main.post(() -> {
                    boolean stop = false;
                    try {
                        stop = !destroyed && client.shouldOverrideUrlLoading(this, r);
                    } finally {
                        write("ans " + f[1] + (stop ? " block" : " allow"));
                    }
                });
                break;
            }
            case "start": {
                String u = text(f[1]);
                url = u;
                progress = 10;
                onMain(() -> {
                    client.onPageStarted(this, u, null);
                    chrome.onProgressChanged(this, 10);
                });
                break;
            }
            case "title": {
                title = text(f[1]);
                onMain(() -> chrome.onReceivedTitle(this, title));
                break;
            }
            case "finish": {
                String u = text(f[1]);
                url = u;
                progress = 100;
                if (!text(f[3]).isEmpty()) CookieManager.getInstance().keep(u, text(f[3]));
                onMain(() -> {
                    chrome.onProgressChanged(this, 100);
                    client.onPageFinished(this, u);
                });
                break;
            }
            case "eval": {
                ValueCallback<String> c = evals.remove(Integer.parseInt(f[1]));
                String v = text(f[2]);
                if (c != null) onMain(() -> c.onReceiveValue(v.startsWith("Error:") ? "null" : v));
                break;
            }
            case "cookies": {
                SynchronousQueue<String> q = asked.remove(Integer.parseInt(f[1]));
                if (q != null) q.offer(text(f[2]));
                break;
            }
            case "msg": call(text(f[1])); break;
            case "console": {
                String m = text(f[2]);
                onMain(() -> chrome.onConsoleMessage(new ConsoleMessage(m, "", 0, ConsoleMessage.MessageLevel.LOG)));
                break;
            }
            default: break;
        }
    }

    private void onMain(Runnable r) {
        main.post(() -> {
            if (!destroyed) r.run();
        });
    }

    private void request(String[] f) {
        org.csweb.compat.SiteChecks.requested(text(f[4]));
        Map<String, String> headers = new LinkedHashMap<>();
        String[] h = text(f[6]).split("\n", -1);
        for (int i = 0; i + 1 < h.length; i += 2) headers.put(h[i], h[i + 1]);
        headers.put("User-Agent", settings.getUserAgentString());
        Request r = new Request(text(f[4]), f[3], "document".equals(f[2]), headers);
        try {
            intercepts.execute(() -> answer(f[1], r));
        } catch (java.util.concurrent.RejectedExecutionException e) {
            write("ans " + f[1] + " block");
        }
    }

    private void answer(String id, Request r) {
        String say = " allow";
        try {
            WebResourceResponse own = destroyed ? null : client.shouldInterceptRequest(this, r);
            if (destroyed) say = " block";
            else if (own != null) say = " serve " + own.getStatusCode() + " " + b64(String.valueOf(own.getMimeType())) + " " + b64(bytes(own.getData()));
        } catch (Throwable t) {
            Log.w(TAG, "shouldInterceptRequest: " + t);
        } finally {
            write("ans " + id + say);
        }
    }

    private static byte[] bytes(InputStream s) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        if (s == null) return new byte[0];
        byte[] b = new byte[16384];
        try (InputStream c = s) {
            for (int n; (n = c.read(b)) > 0 && o.size() < 32 << 20; ) o.write(b, 0, n);
        }
        return o.toByteArray();
    }

    /** Cookies a live page would send to url; null when no page runs. */
    static String liveCookies(String url) {
        for (WebView w : LIVE) {
            SynchronousQueue<String> q = new SynchronousQueue<>(true);
            int id = w.nextId.getAndIncrement();
            w.asked.put(id, q);
            w.write("cookies " + id + " " + b64(url));
            try {
                String c = q.poll(2, TimeUnit.SECONDS);
                if (c != null && !c.isEmpty()) return c;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }

    static void giveCookie(String url, String value) {
        for (WebView w : LIVE) w.write("cookie " + b64(url) + " " + b64(value));
    }

    // ---- addJavascriptInterface ---------------------------------------------------------------------
    // A call reaches Java without waiting for it: what the method returns is lost (undefined in the page).

    private synchronized String interfaceScript() {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Object> e : interfaces.entrySet()) {
            b.append("window[").append(org.csweb.compat.MiniJson.quote(e.getKey())).append("]={");
            for (Method m : e.getValue().getClass().getMethods()) {
                if (!m.isAnnotationPresent(JavascriptInterface.class)) continue;
                b.append(m.getName()).append(":function(){lwvHost.postMessage(JSON.stringify([")
                        .append(org.csweb.compat.MiniJson.quote(e.getKey())).append(',')
                        .append(org.csweb.compat.MiniJson.quote(m.getName())).append(",Array.from(arguments)]))},");
            }
            b.append("};");
        }
        return b.toString();
    }

    private void call(String json) {
        try {
            List<?> a = (List<?>) org.csweb.compat.MiniJson.decode(json);
            List<?> args = (List<?>) a.get(2);
            Object target;
            synchronized (this) {
                target = interfaces.get(a.get(0));
            }
            if (target == null || destroyed) return;
            for (Method m : target.getClass().getMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (!m.getName().equals(a.get(1)) || t.length != args.size() || !m.isAnnotationPresent(JavascriptInterface.class)) continue;
                Object[] v = new Object[t.length];
                for (int i = 0; i < t.length; i++) v[i] = as(args.get(i), t[i]);
                m.setAccessible(true);
                m.invoke(target, v);
                return;
            }
        } catch (java.lang.reflect.InvocationTargetException e) {
            Log.w(TAG, "a page's call failed: " + e.getCause());
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(TAG, "a page's call failed: " + e);
        }
    }

    private static Object as(Object v, Class<?> t) {
        if (t == String.class) return v == null ? null : String.valueOf(v);
        if (t == boolean.class) return Boolean.TRUE.equals(v);
        Number n = v instanceof Number ? (Number) v : 0;
        if (t == int.class) return n.intValue();
        if (t == long.class) return n.longValue();
        if (t == double.class) return n.doubleValue();
        if (t == float.class) return n.floatValue();
        return null;
    }

    private static final class Request implements WebResourceRequest {
        private final String url, method;
        private final boolean mainFrame;
        private final Map<String, String> headers;

        Request(String url, String method, boolean mainFrame, Map<String, String> headers) {
            this.url = url;
            this.method = method;
            this.mainFrame = mainFrame;
            this.headers = headers;
        }

        @Override public Uri getUrl() { return Uri.parse(url); }
        @Override public boolean isForMainFrame() { return mainFrame; }
        @Override public boolean isRedirect() { return false; }
        @Override public boolean hasGesture() { return false; }
        @Override public String getMethod() { return method; }
        @Override public Map<String, String> getRequestHeaders() { return headers; }
    }
}
