// SPDX-License-Identifier: GPL-3.0-or-later
// Host tests for the Android compat layer (plain JVM; run by runtime/build.sh). Expected values follow
// the Android SDK documentation for each API.
import android.content.SharedPreferences;
import android.net.Uri;

import org.csweb.compat.HeadlessContext;
import org.csweb.compat.MiniJson;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;

public final class CompatTest {
    private static int passed, failed;

    private static void eq(String name, Object want, Object got) {
        if (want == null ? got == null : want.equals(got)) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL " + name + ": want <" + want + "> got <" + got + ">");
        }
    }

    private static void webDns() throws Exception {
        org.csweb.compat.WebDns.set(null);
        eq("no resolver chosen: the system's", "system", org.csweb.compat.WebDns.lookup("a.example"));
        java.net.InetAddress v4 = java.net.InetAddress.getByAddress(new byte[] {10, 0, 0, 1});
        java.net.InetAddress v6 = java.net.InetAddress.getByName("2001:db8::1");
        org.csweb.compat.WebDns.set(h -> java.util.Arrays.asList(v6, v4, v4));
        eq("IPv4 first", "10.0.0.1,10.0.0.1", org.csweb.compat.WebDns.lookup("a.example"));
        org.csweb.compat.WebDns.set(h -> java.util.Arrays.asList(v6));
        eq("IPv6 in brackets", "[2001:db8:0:0:0:0:0:1]", org.csweb.compat.WebDns.lookup("a.example"));
        org.csweb.compat.WebDns.set(h -> { throw new java.net.UnknownHostException(h); });
        eq("a failed lookup never asks the system", "none", org.csweb.compat.WebDns.lookup("a.example"));
        org.csweb.compat.WebDns.set(null);
    }

    private static void colors() {
        eq("#RRGGBB is opaque", 0xFF123456, android.graphics.Color.parseColor("#123456"));
        eq("#AARRGGBB", 0x80123456, android.graphics.Color.parseColor("#80123456"));
        eq("a named colour", 0xFF888888, android.graphics.Color.parseColor("Grey"));
        eq("from parts", 0x40010203, android.graphics.Color.argb(0x40, 1, 2, 3));
        eq("from fractions", 0xFFFF8000, android.graphics.Color.rgb(1f, 0.5f, 0f));
        eq("alpha", 0x80, android.graphics.Color.alpha(0x80123456));
        String failed = "";
        for (String bad : new String[] {"#123", "nocolour", "#zzzzzz"}) {
            try {
                android.graphics.Color.parseColor(bad);
                failed += bad;
            } catch (IllegalArgumentException e) { /* as on Android */ }
        }
        eq("bad colours are refused", "", failed);
    }

    static void deviceMemory() throws Exception {
        Object am = new HeadlessContext(Files.createTempDirectory("am").toFile(), "t").getSystemService("activity");
        Object ui = new HeadlessContext(Files.createTempDirectory("ui").toFile(), "t").getSystemService("uimode");
        eq("a television", 4, ((android.app.UiModeManager) ui).getCurrentModeType());
        eq("activity service", true, am instanceof android.app.ActivityManager);
        android.app.ActivityManager.MemoryInfo m = new android.app.ActivityManager.MemoryInfo();
        ((android.app.ActivityManager) am).getMemoryInfo(m);
        eq("device memory is read", true, m.totalMem > 64L << 20 && m.availMem > 0 && m.availMem <= m.totalMem);
        java.lang.reflect.Method read = android.app.ActivityManager.class.getDeclaredMethod("read", java.io.Reader.class, android.app.ActivityManager.MemoryInfo.class);
        read.setAccessible(true);
        read.invoke(null, new java.io.StringReader("MemTotal:        2678508 kB\nMemFree: x\nMemAvailable:     102400 kB\n"), m);
        eq("total memory", 2678508L * 1024, m.totalMem);
        eq("available memory", 102400L * 1024, m.availMem);
        eq("low on memory", true, m.lowMemory);
        read.invoke(null, new java.io.StringReader("MemTotal:\nMemAvailable: x kB\n"), m);
        eq("unreadable memory", 0L, m.totalMem);
        eq("unreadable is not low", false, m.lowMemory);
    }

    static void base64() {
        byte[] hello = "hello".getBytes();
        eq("b64 default ends with newline", "aGVsbG8=\n", android.util.Base64.encodeToString(hello, android.util.Base64.DEFAULT));
        eq("b64 no wrap", "aGVsbG8=", android.util.Base64.encodeToString(hello, android.util.Base64.NO_WRAP));
        eq("b64 no padding", "aGVsbG8", android.util.Base64.encodeToString(hello, android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING));
        eq("b64 url safe", "-_8=", android.util.Base64.encodeToString(new byte[]{(byte) 0xfb, (byte) 0xff}, android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE));
        eq("b64 crlf", "aGk=\r\n", android.util.Base64.encodeToString("hi".getBytes(), android.util.Base64.CRLF));
        byte[] big = new byte[60];
        String wrapped = android.util.Base64.encodeToString(big, android.util.Base64.DEFAULT);
        eq("b64 wraps at 76", 76, wrapped.indexOf('\n'));
        eq("b64 matches JDK when unwrapped", java.util.Base64.getEncoder().encodeToString(big), wrapped.replace("\n", ""));
        eq("b64 decode skips whitespace", "hello", new String(android.util.Base64.decode(" aGVs\nbG8= ", 0)));
        eq("b64 decode missing padding", "hello", new String(android.util.Base64.decode("aGVsbG8", 0)));
        eq("b64 decode url", "fbff", String.format("%02x%02x", android.util.Base64.decode("-_8", android.util.Base64.URL_SAFE)[0], android.util.Base64.decode("-_8", android.util.Base64.URL_SAFE)[1]));
        boolean threw = false;
        try {
            android.util.Base64.decode("aGVs=bG8", 0);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        eq("b64 misplaced padding throws", true, threw);
        threw = false;
        try {
            android.util.Base64.decode("a", 0);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        eq("b64 dangling char throws", true, threw);
        java.util.Random r = new java.util.Random(1);
        for (int n = 0; n < 50; n++) {
            byte[] b = new byte[r.nextInt(300)];
            r.nextBytes(b);
            eq("b64 roundtrip " + n, true, java.util.Arrays.equals(b, android.util.Base64.decode(android.util.Base64.encode(b, 0), 0)));
        }
    }

    static void resources() throws Exception {
        java.io.File cs3 = new java.io.File(System.getProperty("conformance", ""));
        if (!cs3.isFile()) {
            System.out.println("SKIP resources: conformance plugin not built (test-plugins/conformance/build.sh)");
            return;
        }
        android.content.res.AssetManager am = android.content.res.AssetManager.class.getDeclaredConstructor().newInstance();
        eq("addAssetPath cookie", 1, am.getClass().getMethod("addAssetPath", String.class).invoke(am, cs3.getPath()));
        android.content.res.Resources sys = android.content.res.Resources.getSystem();
        android.content.res.Resources r = new android.content.res.Resources(am, sys.getDisplayMetrics(), sys.getConfiguration());
        String pkg = "org.csweb.conformance";
        int name = r.getIdentifier("provider_name", "string", pkg);
        eq("identifier found", true, name != 0);
        eq("identifier forms agree", name, r.getIdentifier(pkg + ":string/provider_name", null, null));
        eq("identifier type/name", name, r.getIdentifier("string/provider_name", null, pkg));
        eq("other package -> 0", 0, r.getIdentifier("provider_name", "string", "android"));
        eq("missing -> 0", 0, r.getIdentifier("nope", "string", pkg));
        eq("string", "Conformance", r.getString(name));
        eq("escaped apostrophe", true, r.getString(r.getIdentifier("plot", "string", pkg)).contains("plugin's"));
        eq("format", "Conformance!", r.getString(name) + "!");
        eq("resource name", pkg + ":string/provider_name", r.getResourceName(name));
        eq("string array", Arrays.asList("Conformance Alpha", "Conformance Beta", "Conformance Gamma"),
                Arrays.asList(r.getStringArray(r.getIdentifier("titles", "array", pkg))));
        eq("color", 0xFF2F8F5B, r.getColor(r.getIdentifier("accent", "color", pkg)));
        int pad = r.getIdentifier("padding", "dimen", pkg);
        eq("dimension 16dp at xhdpi", 32.0f, r.getDimension(pad));
        eq("dimension pixel size", 32, r.getDimensionPixelSize(pad));
        boolean threw = false;
        try {
            r.getString(0x7f7f0000);
        } catch (android.content.res.Resources.NotFoundException e) {
            threw = true;
        }
        eq("unknown id throws NotFoundException", true, threw);
        // No graphics stack: a drawable resource is kept by name, never drawn (PlayFy's settings set one
        // as a background and as its save button's icon). A <vector> file is a VectorDrawable, as on
        // Android (AppCompat checks the class), with its size.
        android.graphics.drawable.Drawable icon = r.getDrawable(r.getIdentifier("icon", "drawable", pkg));
        eq("drawable kept by name", "drawable/icon",
                icon instanceof org.csweb.compat.res.ResourceDrawable ? ((org.csweb.compat.res.ResourceDrawable) icon).name()
                        : icon instanceof android.graphics.drawable.VectorDrawable ? ((android.graphics.drawable.VectorDrawable) icon).cswebName() : null);
        eq("vector drawable class", "android.graphics.drawable.VectorDrawable", icon.getClass().getName());
        eq("vector drawable width (24dp at xhdpi)", 48, icon.getIntrinsicWidth());
        threw = false;
        try {
            r.getDrawable(r.getIdentifier("settings", "layout", pkg));
        } catch (android.content.res.Resources.NotFoundException e) {
            threw = true;
        }
        eq("a layout is not a drawable", true, threw);

        android.content.res.XmlResourceParser x = r.getLayout(r.getIdentifier("settings", "layout", pkg));
        String android = "http://schemas.android.com/apk/res/android";
        java.util.List<String> tags = new java.util.ArrayList<>();
        String orientation = null, text = null, inputType = null, padding = null;
        int textRes = 0, idRes = 0;
        for (int ev = x.getEventType(); ev != org.xmlpull.v1.XmlPullParser.END_DOCUMENT; ev = x.next()) {
            if (ev != org.xmlpull.v1.XmlPullParser.START_TAG) continue;
            tags.add(x.getName() + "@" + x.getDepth());
            if (x.getName().equals("LinearLayout")) {
                orientation = x.getAttributeValue(android, "orientation");
                padding = x.getAttributeValue(android, "padding");
            }
            if (x.getName().equals("TextView")) {
                text = x.getAttributeValue(android, "text");
                textRes = x.getAttributeResourceValue(android, "text", 0);
                idRes = x.getIdAttributeResourceValue(0);
            }
            if (x.getName().equals("EditText")) inputType = x.getAttributeValue(android, "inputType");
        }
        eq("layout tags", Arrays.asList("LinearLayout@1", "TextView@2", "EditText@2", "CheckBox@2"), tags);
        eq("enum attribute as int text", "1", orientation);
        eq("reference attribute text", "@" + r.getIdentifier("label_name", "string", pkg), text);
        eq("reference attribute value", r.getIdentifier("label_name", "string", pkg), textRes);
        eq("id attribute", r.getIdentifier("label_name", "id", pkg), idRes);
        eq("padding attribute references dimen", "@" + pad, padding);
        eq("flag attribute", "0x1", inputType);
    }

    static final class TestUi extends org.csweb.compat.ui.UiHost {
        final java.util.List<android.app.Dialog> shown = new java.util.ArrayList<>();
        final java.util.List<String> toasts = new java.util.ArrayList<>();

        @Override public void shown(android.app.Dialog d) { shown.add(d); }
        @Override public void dismissed(android.app.Dialog d) { shown.remove(d); }
        @Override public void toast(CharSequence text, int duration) { toasts.add(text + "/" + duration); }
        final java.util.List<String> urls = new java.util.ArrayList<>();
        @Override public void openUrl(String url) { urls.add(url); }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> answer(String json) {
        return (Map<String, Object>) MiniJson.decode(json);
    }

    static void ui() throws Exception {
        File dir = Files.createTempDirectory("csweb-ui").toFile();
        HeadlessContext ctx = new HeadlessContext(dir, "test.app");
        boolean threw = false;
        try {
            new android.app.AlertDialog.Builder(ctx).setTitle("x").show();
        } catch (org.csweb.compat.Unsupported e) {
            threw = true;
        }
        eq("show without UI host is unsupported", true, threw);
        TestUi ui = new TestUi();
        org.csweb.compat.ui.UiHost.install(ui);

        // programmatic view + dialog, as many plugin settings screens are written
        android.widget.LinearLayout col = new android.widget.LinearLayout(ctx);
        col.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.EditText user = new android.widget.EditText(ctx);
        user.setHint("User");
        android.widget.EditText pass = new android.widget.EditText(ctx);
        pass.setInputType(0x81);  // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_PASSWORD
        pass.setText("old-secret");
        android.widget.Switch sw = new android.widget.Switch(ctx);
        sw.setText("Enable");
        final boolean[] changed = {false};
        sw.setOnCheckedChangeListener((b, c) -> changed[0] = c);
        android.widget.TextView gone = new android.widget.TextView(ctx);
        gone.setVisibility(android.view.View.GONE);
        col.addView(user);
        col.addView(pass);
        col.addView(sw);
        col.addView(gone);
        eq("findViewById none", null, col.findViewById(42));
        user.setId(42);
        eq("findViewById", user, col.findViewById(42));
        final String[] saved = new String[3];
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(ctx)
                .setTitle("Login").setMessage("Account").setView(col)
                .setPositiveButton("Save", (dlg, which) -> {
                    saved[0] = user.getText().toString();
                    saved[1] = pass.getText().toString();
                    saved[2] = String.valueOf(which);
                })
                .setNegativeButton("Cancel", null)
                .show();
        eq("shown", true, d.isShowing() && ui.shown.contains(d));
        String desc = MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(d));
        eq("describe", "{\"title\":\"Login\",\"cancelable\":true,\"message\":\"Account\",\"buttons\":{\"positive\":\"Save\",\"negative\":\"Cancel\"},"
                + "\"view\":{\"key\":\"v0\",\"type\":\"column\",\"children\":["
                + "{\"key\":\"id42\",\"type\":\"text-field\",\"input\":\"text\",\"hint\":\"User\",\"value\":\"\"},"
                + "{\"key\":\"v2\",\"type\":\"text-field\",\"input\":\"password\",\"hasValue\":true},"
                + "{\"key\":\"v3\",\"type\":\"switch\",\"text\":\"Enable\",\"checked\":false}]}}", desc);
        eq("password never described", false, desc.contains("old-secret"));
        threw = false;
        try {
            org.csweb.compat.ui.DialogProtocol.answer(d, answer("{\"fields\":{\"v4\":\"x\"}}"));
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        eq("hidden view not answerable", true, threw);
        threw = false;
        try {
            org.csweb.compat.ui.DialogProtocol.answer(d, answer("{\"fields\":{\"v3\":\"yes\"}}"));
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        eq("wrong value type rejected", true, threw);
        org.csweb.compat.ui.DialogProtocol.answer(d, answer(
                "{\"dialog\":1,\"fields\":{\"id42\":\"alice\",\"v2\":\"s3cret\",\"v3\":true},\"button\":\"positive\"}"));
        eq("listener saw fields", "alice|s3cret|-1", saved[0] + "|" + saved[1] + "|" + saved[2]);
        eq("checked listener fired", true, changed[0]);
        eq("positive dismisses", false, d.isShowing() || ui.shown.contains(d));

        // getButton() override keeps the dialog open, as plugins use it for validation
        android.app.AlertDialog v = new android.app.AlertDialog.Builder(ctx).setPositiveButton("OK", null).create();
        eq("getButton before create", null, v.getButton(android.content.DialogInterface.BUTTON_POSITIVE));
        v.show();
        final int[] clicks = {0};
        v.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(b -> clicks[0]++);
        org.csweb.compat.ui.DialogProtocol.answer(v, answer("{\"button\":\"positive\"}"));
        eq("button override ran, dialog stays", "1 true", clicks[0] + " " + v.isShowing());
        v.dismiss();

        // lists
        final java.util.List<String> events = new java.util.ArrayList<>();
        android.app.AlertDialog items = new android.app.AlertDialog.Builder(ctx)
                .setItems(new CharSequence[]{"a", "b"}, (dlg, w) -> events.add("item" + w))
                .setOnDismissListener(dlg -> events.add("dismiss")).show();
        eq("items described", true, MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(items)).contains("\"items\":[\"a\",\"b\"],\"choice\":\"items\""));
        org.csweb.compat.ui.DialogProtocol.answer(items, answer("{\"item\":1}"));
        eq("item pick dismisses", Arrays.asList("item1", "dismiss"), events);
        events.clear();
        android.app.AlertDialog single = new android.app.AlertDialog.Builder(ctx)
                .setSingleChoiceItems(new CharSequence[]{"x", "y", "z"}, 0, (dlg, w) -> events.add("single" + w))
                .setPositiveButton("OK", (dlg, w) -> events.add("ok")).show();
        org.csweb.compat.ui.DialogProtocol.answer(single, answer("{\"item\":2}"));
        eq("single choice stays open", true, single.isShowing());
        eq("single choice described", true, MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(single)).contains("\"checkedItem\":2"));
        org.csweb.compat.ui.DialogProtocol.answer(single, answer("{\"button\":\"positive\"}"));
        eq("single then ok", Arrays.asList("single2", "ok"), events);
        events.clear();
        boolean[] flags = {true, false};
        android.app.AlertDialog multi = new android.app.AlertDialog.Builder(ctx)
                .setMultiChoiceItems(new CharSequence[]{"p", "q"}, flags, (dlg, w, c) -> events.add(w + "=" + c)).show();
        org.csweb.compat.ui.DialogProtocol.answer(multi, answer("{\"item\":1}"));
        eq("multi toggles", "[1=true] [true, true]", events + " " + Arrays.toString(flags));
        eq("multi described", true, MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(multi)).contains("\"checkedItems\":[0,1]"));
        events.clear();
        multi.setOnCancelListener(dlg -> events.add("cancel"));
        multi.setOnDismissListener(dlg -> events.add("dismiss"));
        org.csweb.compat.ui.DialogProtocol.answer(multi, answer("{\"button\":\"cancel\"}"));
        eq("cancel then dismiss", Arrays.asList("cancel", "dismiss"), events);
        android.app.AlertDialog fixed = new android.app.AlertDialog.Builder(ctx).setCancelable(false).show();
        org.csweb.compat.ui.DialogProtocol.answer(fixed, answer("{\"button\":\"cancel\"}"));
        eq("non-cancelable ignores cancel", true, fixed.isShowing());
        fixed.dismiss();
        final java.util.List<String> back = new java.util.ArrayList<>();
        android.app.Dialog own = new android.app.Dialog(ctx) {
            @Override public void onBackPressed() { back.add("back"); }  // as a ComponentDialog's dispatcher
        };
        own.show();
        org.csweb.compat.ui.DialogProtocol.answer(own, answer("{\"button\":\"cancel\"}"));
        eq("cancel is the dialog's Back", Arrays.asList("back"), back);
        eq("its Back decides", true, own.isShowing());
        own.dismiss();

        android.widget.Toast.makeText(ctx, "hello", android.widget.Toast.LENGTH_LONG).show();
        eq("toast", Arrays.asList("hello/1"), ui.toasts);
        android.text.Editable e = new android.text.SpannableStringBuilder("abc");
        e.append("d").insert(0, ">").delete(1, 2);
        eq("editable", ">bcd", e.toString());

        // the conformance plugin's compiled layout
        java.io.File cs3 = new java.io.File(System.getProperty("conformance", ""));
        if (!cs3.isFile()) {
            System.out.println("SKIP layout inflation: conformance plugin not built");
            return;
        }
        android.content.res.AssetManager am = android.content.res.AssetManager.class.getDeclaredConstructor().newInstance();
        am.getClass().getMethod("addAssetPath", String.class).invoke(am, cs3.getPath());
        android.content.res.Resources sys = android.content.res.Resources.getSystem();
        android.content.res.Resources r = new android.content.res.Resources(am, sys.getDisplayMetrics(), sys.getConfiguration());
        String pkg = "org.csweb.conformance";
        android.view.View root = android.view.LayoutInflater.from(ctx).inflate(r.getLayout(r.getIdentifier("settings", "layout", pkg)), null, false);
        eq("inflated root", android.widget.LinearLayout.class, root.getClass());
        eq("vertical", android.widget.LinearLayout.VERTICAL, ((android.widget.LinearLayout) root).getOrientation());
        eq("children", 3, ((android.view.ViewGroup) root).getChildCount());
        android.widget.EditText name = root.findViewById(r.getIdentifier("name_field", "id", pkg));
        eq("edit text by id", true, name != null);
        android.widget.TextView label = root.findViewById(r.getIdentifier("label_name", "id", pkg));
        eq("label text from @string", r.getString(r.getIdentifier("label_name", "string", pkg)), label.getText().toString());
        android.app.AlertDialog s = new android.app.AlertDialog.Builder(ctx).setView(root).show();
        String sd = MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(s));
        eq("keys are id names", true, sd.contains("\"key\":\"name_field\"") && sd.contains("\"key\":\"enabled_box\""));
        org.csweb.compat.ui.DialogProtocol.answer(s, answer("{\"fields\":{\"name_field\":\"Mine\",\"enabled_box\":true}}"));
        android.widget.CheckBox box = root.findViewById(r.getIdentifier("enabled_box", "id", pkg));
        eq("answer applied by key", "Mine true", name.getText() + " " + box.isChecked());
        s.dismiss();
        threw = false;
        try {
            android.view.LayoutInflater.from(ctx).inflate(r.getIdentifier("settings", "layout", pkg), null);
        } catch (android.content.res.Resources.NotFoundException ex) {
            threw = true;
        }
        eq("plugin layout id via app context not found (as on Android)", true, threw);
    }

    /** Settings views built and styled in code (LiveTGTV + M3U PLAYER, issue #55): the styling is kept or ignored, the content described. */
    static void styledViews() {
        HeadlessContext ctx = new HeadlessContext(new File(System.getProperty("java.io.tmpdir")), "styled");
        android.widget.LinearLayout root = new android.widget.LinearLayout(ctx);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable card = new android.graphics.drawable.GradientDrawable();
        card.setColor(0xFF1F1F26);
        card.setCornerRadius(16f);
        card.setStroke(1, 0xFF2A2A33);
        card.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        root.setBackground(card);
        eq("gradient kept", android.graphics.drawable.GradientDrawable.OVAL,
                ((android.graphics.drawable.GradientDrawable) root.getBackground()).getShape());
        android.widget.TextView title = new android.widget.TextView(ctx);
        title.setText("Playlists");
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setLineSpacing(2f, 1f);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        eq("bold typeface", true, title.getTypeface().isBold());
        eq("ellipsize kept", android.text.TextUtils.TruncateAt.END, title.getEllipsize());
        root.addView(title);
        android.widget.EditText url = new android.widget.EditText(ctx);
        url.setHint("M3U URL");
        url.setHintTextColor(0xFF6E6E78);
        root.addView(url, new android.widget.LinearLayout.LayoutParams(-1, -2, 1.0f));
        android.widget.Button add = new android.widget.Button(ctx);
        add.setText("Add playlist");
        add.setTransformationMethod(null);
        add.setStateListAnimator(null);
        add.setOnClickListener(v -> {});
        add.setOnFocusChangeListener((v, focused) -> {});
        root.addView(add);
        android.app.Dialog d = new android.app.Dialog(ctx);
        d.setContentView(root);
        eq("styled sheet described", "{\"title\":null,\"cancelable\":true,\"view\":{\"key\":\"v0\",\"type\":\"column\",\"children\":["
                + "{\"key\":\"v1\",\"type\":\"label\",\"text\":\"Playlists\",\"bold\":true},"
                + "{\"key\":\"v2\",\"type\":\"text-field\",\"input\":\"text\",\"hint\":\"M3U URL\",\"value\":\"\"},"
                + "{\"key\":\"v3\",\"type\":\"button\",\"text\":\"Add playlist\",\"fill\":true}]}}",
                MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(d)));
        eq("TextUtils.isEmpty", true, android.text.TextUtils.isEmpty(""));
    }

    /** What the app needs to lay a screen out as the plugin meant it: widths in rows, text styles, menu parts. */
    static void dialogLayout() throws Exception {
        HeadlessContext ctx = new HeadlessContext(Files.createTempDirectory("csweb-layout").toFile(), "test.app");
        android.widget.LinearLayout row = new android.widget.LinearLayout(ctx);
        android.widget.TextView name = new android.widget.TextView(ctx);
        name.setText("Torrentio");
        name.setTextSize(22);
        row.addView(name, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
        android.widget.LinearLayout box = new android.widget.LinearLayout(ctx);
        box.addView(new android.widget.Switch(ctx), new android.widget.LinearLayout.LayoutParams(-2, -2));
        row.addView(box, new android.widget.LinearLayout.LayoutParams(-2, -2));
        android.app.Dialog d = new android.app.Dialog(ctx);
        d.setContentView(row);
        eq("weight, size and a wrapped box in a row", "{\"title\":null,\"cancelable\":true,\"view\":{\"key\":\"v0\",\"type\":\"row\",\"children\":["
                + "{\"key\":\"v1\",\"type\":\"label\",\"text\":\"Torrentio\",\"size\":22,\"weight\":1.0},"
                + "{\"key\":\"v2\",\"type\":\"row\",\"children\":[{\"key\":\"v3\",\"type\":\"switch\",\"text\":\"\",\"checked\":false}]}]}}",
                MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(d)));

        // A switch that leaves taps to its row (CineStream's): the row's listener hears of the change.
        android.widget.Switch sw = (android.widget.Switch) box.getChildAt(0);
        eq("a switch is clickable by default", true, sw.isClickable());
        final int[] taps = {0};
        box.setOnClickListener(v -> {
            taps[0]++;
            sw.setChecked(!sw.isChecked());
        });
        org.csweb.compat.ui.DialogProtocol.answer(d, answer("{\"fields\":{\"v3\":true}}"));
        eq("a clickable switch takes the tap itself", "0 true", taps[0] + " " + sw.isChecked());
        sw.setClickable(false);
        org.csweb.compat.ui.DialogProtocol.answer(d, answer("{\"fields\":{\"v3\":true}}"));
        eq("no change, no tap", 0, taps[0]);
        org.csweb.compat.ui.DialogProtocol.answer(d, answer("{\"fields\":{\"v3\":false}}"));
        eq("the row around an unclickable switch is tapped", "1 false", taps[0] + " " + sw.isChecked());

        android.widget.LinearLayout menu = new android.widget.LinearLayout(ctx);
        for (String t : new String[] {"\uD83C\uDF10 Cloudflare Bypass", "\u25BC"}) {
            android.widget.TextView v = new android.widget.TextView(ctx);
            v.setText(t);
            menu.addView(v);
        }
        menu.setOnClickListener(v -> {});
        d.setContentView(menu);
        eq("menu row in parts, the icon out of the title", true, MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(d)).contains(
                "\"icon\":\"\uD83C\uDF10\",\"title\":\"Cloudflare Bypass\",\"trail\":\"\u25BC\""));
    }

    public static void main(String[] args) throws Exception {
        resources();
        ui();
        dialogLayout();
        settingsSheetViews();
        styledViews();
        settingsWidgets();
        themesAndLayouts();
        textLayout();
        viewState();
        sizes();
        deviceSettings();
        windowAttributes();
        looper();
        bitmaps();
        deviceLoginSheet();
        studioSettings();
        base64();
        deviceMemory();
        webDns();
        colors();
        uri();
        json();
        prefs();
        siteChecks();
        missingPlatform();
        tlsSessions();  // last: it changes the JVM's provider list
        System.out.println("compat tests: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    /** A context with a plugin's resources and a theme from them (as AppCompat's ContextThemeWrapper). */
    static final class ThemedContext extends android.view.ContextThemeWrapper {
        private final android.content.res.Resources resources;

        ThemedContext(android.content.Context base, android.content.res.Resources resources, int theme) {
            super(base, 0);
            this.resources = resources;
            setTheme(theme);
        }

        @Override public android.content.res.Resources getResources() { return resources; }
    }

    /**
     * Themes, styled attributes, colour lists and layouts from the conformance plugin's compiled
     * resources (styles.xml, color/state_text.xml, layout/wrapper.xml, layout/custom.xml).
     */
    static void themesAndLayouts() throws Exception {
        java.io.File cs3 = new java.io.File(System.getProperty("conformance", ""));
        if (!cs3.isFile()) {
            System.out.println("SKIP themes: conformance plugin not built");
            return;
        }
        android.content.res.AssetManager am = android.content.res.AssetManager.class.getDeclaredConstructor().newInstance();
        am.getClass().getMethod("addAssetPath", String.class).invoke(am, cs3.getPath());
        android.content.res.Resources sys = android.content.res.Resources.getSystem();
        android.content.res.Resources r = new android.content.res.Resources(am, sys.getDisplayMetrics(), sys.getConfiguration());
        String pkg = "org.csweb.conformance";
        float density = r.getDisplayMetrics().density;
        int textSize = 0x01010095, textColor = 0x01010098, minHeight = 0x01010140;
        int cardColor = r.getIdentifier("cardColor", "attr", pkg), cardStyle = r.getIdentifier("cardStyle", "attr", pkg);
        int accent = r.getColor(r.getIdentifier("accent", "color", pkg));
        int themeId = r.getIdentifier("ConformanceTheme", "style", pkg);

        android.content.res.Resources.Theme theme = r.newTheme();
        theme.applyStyle(themeId, true);
        android.content.res.TypedArray a = theme.obtainStyledAttributes(new int[] {textSize, cardColor, minHeight});
        eq("theme: the child's value wins", Math.round(20 * density), a.getDimensionPixelSize(0, -1));
        eq("theme: the parent's value", accent, a.getColor(1, 0));
        eq("theme: unset attribute", false, a.hasValue(2));
        eq("theme: unset gives the default", 7, a.getDimensionPixelSize(2, 7));
        a.recycle();
        android.util.TypedValue tv = new android.util.TypedValue();
        eq("resolveAttribute found", true, theme.resolveAttribute(cardStyle, tv, true));
        eq("resolveAttribute: a style stays a reference", r.getIdentifier("ConformanceCard", "style", pkg), tv.data);
        eq("resolveAttribute unknown", false, theme.resolveAttribute(minHeight, tv, true));

        // defStyleAttr: the style the theme names; its ?attr/cardColor is looked up in the theme
        a = theme.obtainStyledAttributes(null, new int[] {textColor, minHeight, textSize}, cardStyle, 0);
        eq("defStyleAttr: ?attr through the theme", accent, a.getColor(0, 0));
        eq("defStyleAttr: the style's dimension", Math.round(16 * density), a.getDimensionPixelSize(1, -1));
        eq("defStyleAttr: else the theme", Math.round(20 * density), a.getDimensionPixelSize(2, -1));
        a.recycle();
        android.content.res.Resources.Theme copy = r.newTheme();
        copy.setTo(theme);
        eq("setTo copies", true, copy.resolveAttribute(cardStyle, tv, false));

        android.content.res.ColorStateList states = r.getColorStateList(r.getIdentifier("state_text", "color", pkg), theme);
        eq("selector: enabled", 0xFF102030, states.getColorForState(new int[] {0x0101009e}, 0));
        eq("selector: disabled, with alpha", 0x802F8F5B, states.getColorForState(new int[0], 0));
        eq("selector: default is the stateless entry", 0xFF102030, states.getDefaultColor());

        HeadlessContext base = new HeadlessContext(Files.createTempDirectory("themes").toFile(), "themes");
        ThemedContext ctx = new ThemedContext(base, r, themeId);
        android.widget.TextView styled = new android.widget.TextView(ctx);
        styled.setTextColor(states);
        styled.setEnabled(false);
        eq("text colour follows the view's state", 0x802F8F5B, styled.getCurrentTextColor());
        styled.setEnabled(true);
        eq("and back", 0xFF102030, styled.getCurrentTextColor());

        android.view.ViewGroup wrapper = (android.view.ViewGroup) android.view.LayoutInflater.from(ctx)
                .inflate(r.getIdentifier("wrapper", "layout", pkg), null);
        eq("include: children", 2, wrapper.getChildCount());
        android.view.View included = wrapper.findViewById(r.getIdentifier("included", "id", pkg));
        eq("include: its id on the included root", android.widget.LinearLayout.class, included == null ? null : included.getClass());
        eq("include: the layout's own views", true, included != null && included.findViewById(r.getIdentifier("name_field", "id", pkg)) != null);
        eq("include: its size", android.view.ViewGroup.LayoutParams.MATCH_PARENT, included.getLayoutParams().width);
        android.view.View footer = wrapper.findViewById(r.getIdentifier("footer", "id", pkg));
        android.widget.FrameLayout.LayoutParams fp = (android.widget.FrameLayout.LayoutParams) footer.getLayoutParams();
        eq("layout params from XML", Math.round(40 * density) + " " + Math.round(16 * density) + " 80",
                fp.height + " " + fp.topMargin + " " + fp.gravity);
        eq("inflater: one per context", android.view.LayoutInflater.from(ctx), android.view.LayoutInflater.from(ctx));

        android.view.ViewGroup custom = (android.view.ViewGroup) android.view.LayoutInflater.from(ctx)
                .inflate(r.getIdentifier("custom", "layout", pkg), null);
        android.view.View surface = custom.findViewById(r.getIdentifier("surface", "id", pkg));
        eq("reflected view class", android.view.SurfaceView.class, surface == null ? null : surface.getClass());
        eq("reflected view remembered", true, android.view.LayoutInflater.reflected(surface));
        android.app.AlertDialog shown = new android.app.AlertDialog.Builder(ctx).setView(custom).show();
        boolean reported = false;
        try {
            org.csweb.compat.ui.DialogProtocol.describe(shown);
        } catch (org.csweb.compat.Unsupported e) {
            reported = e.getMessage().contains("android.view.SurfaceView");
        }
        eq("a view the protocol cannot show is reported", true, reported);
        shown.dismiss();
    }

    /** Spans, input filters, selection, and the lines StaticLayout and BoringLayout break text into. */
    static void textLayout() {
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder("abcdefg");
        Object ee = new Object(), ii = new Object();
        b.setSpan(ee, 2, 5, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(ii, 2, 5, android.text.Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        b.insert(2, "XX");
        eq("exclusive start moves past an insert", "4 7", b.getSpanStart(ee) + " " + b.getSpanEnd(ee));
        eq("inclusive start stays", "2 7", b.getSpanStart(ii) + " " + b.getSpanEnd(ii));
        b.insert(7, "Y");
        eq("exclusive end stays before an insert", 7, b.getSpanEnd(ee));
        eq("inclusive end grows", 8, b.getSpanEnd(ii));
        b.delete(4, 7);
        eq("emptied exclusive span removed", -1, b.getSpanStart(ee));
        eq("text", "abXXYfg", b.toString());
        Object high = new Object();
        b.setSpan(high, 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE | (5 << android.text.Spanned.SPAN_PRIORITY_SHIFT));
        Object[] all = b.getSpans(0, b.length(), Object.class);
        eq("higher priority first", high, all[0]);
        android.text.SpannableString sub = (android.text.SpannableString) new android.text.SpannableString(b).subSequence(1, 6);
        eq("subSequence keeps spans", 1, sub.getSpans(0, sub.length(), Object.class).length);
        android.text.SpannableStringBuilder limited = new android.text.SpannableStringBuilder();
        limited.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(3)});
        limited.append("abcdef");
        eq("length filter", "abc", limited.toString());
        android.text.Selection.setSelection(limited, 1, 2);
        eq("selection", "1 2", android.text.Selection.getSelectionStart(limited) + " " + android.text.Selection.getSelectionEnd(limited));

        android.text.TextPaint p = new android.text.TextPaint();
        p.setTextSize(20);  // 10 px a character, ascent -19, descent 5 (Paint's approximate metrics); 85 px fit 8
        android.text.StaticLayout l = android.text.StaticLayout.Builder.obtain("aaaa bbbb cccc", 0, 14, p, 85).setIncludePad(false).build();
        eq("lines", 3, l.getLineCount());
        eq("break after the space", "5 10", l.getLineStart(1) + " " + l.getLineStart(2));
        eq("line height", 24, l.getLineTop(1));
        eq("baseline", 19, l.getLineBaseline(0));
        eq("width without the trailing space", 40f, l.getLineWidth(0));
        android.text.StaticLayout two = android.text.StaticLayout.Builder.obtain("aaaa bbbb cccc", 0, 14, p, 85)
                .setMaxLines(2).setEllipsize(android.text.TextUtils.TruncateAt.END).build();
        eq("max lines", 2, two.getLineCount());
        eq("last line runs to the end, ellipsized", true, two.getLineEnd(1) == 14 && two.getEllipsisCount(1) > 0);
        android.text.SpannableString big = new android.text.SpannableString("ab");
        big.setSpan(new android.text.style.AbsoluteSizeSpan(40), 1, 2, 0);
        android.text.StaticLayout styled = new android.text.StaticLayout(big, p, 500, android.text.Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false);
        eq("a size span widens its characters", 30f, styled.getLineWidth(0));
        eq("and makes the line taller", 47, styled.getLineTop(1));
        android.text.BoringLayout.Metrics m = android.text.BoringLayout.isBoring("hello", p);
        eq("boring width", 50, m == null ? -1 : m.width);
        eq("a line break is not boring", null, android.text.BoringLayout.isBoring("a\nb", p));
        eq("right-to-left is not boring", null, android.text.BoringLayout.isBoring("\u05d0\u05d1", p));
        eq("first strong direction", true, android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl("1 \u05d0b", 0, 4));
    }

    /** Drawable state, insets, autofill ids, a dialog's window content, and waiting for the main looper. */
    /** Size and SizeF, which Compose's saved state names among the types a Bundle holds (StreamPlay's text fields). */
    static void sizes() {
        android.util.Size a = android.util.Size.parseSize("1920x1080");
        eq("size parsed", "1920x1080", a.getWidth() + "x" + a.getHeight());
        eq("size equal", true, a.equals(new android.util.Size(1920, 1080)) && a.hashCode() == new android.util.Size(1920, 1080).hashCode());
        eq("size star", "3x4", android.util.Size.parseSize("3*4").toString());
        boolean threw = false;
        try { android.util.Size.parseSize("3-4"); } catch (NumberFormatException e) { threw = true; }
        eq("size bad", true, threw);
        threw = false;
        try { new android.util.SizeF(-1f, 2f); } catch (IllegalArgumentException e) { threw = true; }
        eq("sizef negative", true, threw);
        android.os.Bundle b = new android.os.Bundle();
        b.putSize("s", a);
        b.putSizeF("f", new android.util.SizeF(1.5f, 2f));
        eq("bundle size", a, b.getSize("s"));
        eq("bundle sizef", 1.5f, b.getSizeF("f").getWidth());
        eq("bundle size missing", null, b.getSize("f"));
    }

    /** Device settings: nothing set, so reads with a default give it and others throw, as on Android. */
    static void deviceSettings() {
        eq("animation scale", 1f, android.provider.Settings.Global.getFloat(null, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f));
        boolean threw = false;
        try { android.provider.Settings.System.getInt(null, android.provider.Settings.System.TEXT_SHOW_PASSWORD); }
        catch (android.provider.Settings.SettingNotFoundException e) { threw = true; }
        eq("unset setting", true, threw);
        eq("setting uri", "content://settings/global/animator_duration_scale",
                String.valueOf(android.provider.Settings.Global.getUriFor("animator_duration_scale")));
        eq("settings read-only", false, android.provider.Settings.Global.putInt(null, "x", 1));
    }

    /** A window's attributes are its flags, size and dim, as Compose's dialogs read and write them. */
    static void windowAttributes() throws Exception {
        android.view.Window w = new android.view.Window(new HeadlessContext(Files.createTempDirectory("win").toFile(), "t"));
        eq("window wraps", -2, w.getAttributes().width);
        w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        eq("flags in attributes", android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND, w.getAttributes().flags);
        android.view.WindowManager.LayoutParams a = new android.view.WindowManager.LayoutParams();
        a.width = 600;
        a.dimAmount = 0.3f;
        w.setAttributes(a);
        eq("attributes set", 600, w.layoutWidth());
        eq("attributes copied", 0.3f, w.getAttributes().dimAmount);
        eq("window manager", true, w.getWindowManager() != null);
        android.graphics.Rect r = new android.graphics.Rect();
        r.set(new android.graphics.Rect(10, 20, 30, 61));
        eq("rect centre", "20,40", r.centerX() + "," + r.centerY());
    }

    static void viewState() throws Exception {
        HeadlessContext ctx = new HeadlessContext(Files.createTempDirectory("state").toFile(), "state");
        final java.util.List<String> seen = new java.util.ArrayList<>();
        android.graphics.drawable.Drawable stateful = new android.graphics.drawable.Drawable() {
            @Override public boolean isStateful() { return true; }
            @Override protected boolean onStateChange(int[] state) {
                seen.add(Arrays.toString(state));
                return true;
            }
        };
        android.widget.CheckBox box = new android.widget.CheckBox(ctx);
        box.setBackground(stateful);
        box.setChecked(true);
        boolean checked = false;
        for (int st : box.getDrawableState()) if (st == 0x010100a0) checked = true;
        eq("checked in the drawable state", true, checked);
        eq("background told", true, seen.size() >= 2 && seen.get(seen.size() - 1).contains(String.valueOf(0x010100a0)));
        box.setEnabled(false);
        boolean enabled = false;
        for (int st : box.getDrawableState()) if (st == 0x0101009e) enabled = true;
        eq("disabled leaves the state", false, enabled);

        android.view.WindowInsets in = new android.view.WindowInsets.Builder()
                .setInsets(android.view.WindowInsets.Type.systemBars(), android.graphics.Insets.of(0, 10, 0, 20)).build();
        eq("system window insets", "10 20", in.getSystemWindowInsetTop() + " " + in.getSystemWindowInsetBottom());
        eq("inset", "5 15", in.inset(0, 5, 0, 5).getSystemWindowInsetTop() + " " + in.inset(0, 5, 0, 5).getSystemWindowInsetBottom());
        eq("consumed", 0, in.consumeSystemWindowInsets().getSystemWindowInsetTop());
        eq("legacy builder", 7, new android.view.WindowInsets.Builder().setSystemWindowInsets(android.graphics.Insets.of(0, 7, 0, 0)).build()
                .getInsets(android.view.WindowInsets.Type.statusBars()).top);
        eq("CONSUMED", true, android.view.WindowInsets.CONSUMED.isConsumed());

        android.view.View v = new android.view.View(ctx);
        eq("autofill id made once", v.getAutofillId(), v.getAutofillId());
        eq("autofill ids differ", false, v.getAutofillId().equals(new android.view.View(ctx).getAutofillId()));
        eq("autofill service (disabled)", false, ctx.getSystemService(android.view.autofill.AutofillManager.class).isEnabled());

        android.app.Dialog d = new android.app.Dialog(ctx);
        android.widget.TextView content = new android.widget.TextView(ctx);
        d.getWindow().setContentView(content);
        eq("content set through the window", content, d.getContentView());

        // settle(): work the plugin's UI posts, and what that posts in turn, runs before the answer is read
        final java.util.List<String> ran = new java.util.ArrayList<>();
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        main.post(() -> {
            ran.add("first");
            main.postDelayed(() -> ran.add("second"), 10);
        });
        eq("main looper idle", true, android.os.Looper.awaitMainIdle(20, 2000));
        eq("both ran", Arrays.asList("first", "second"), android.os.Looper.runOnMain(() -> new java.util.ArrayList<>(ran)));
        final Runnable[] again = new Runnable[1];
        again[0] = () -> main.postDelayed(again[0], 5);
        main.post(again[0]);
        eq("busy until the time limit", false, android.os.Looper.awaitMainIdle(20, 200));
        main.removeCallbacks(again[0]);
    }

    /** Failures from Android parts the runtime lacks are named; other missing classes are not. */
    static void missingPlatform() {
        // NTV's stream sniffer: withContext(Dispatchers.Main) without android.os.Looper.
        Throwable ntv = new IllegalStateException("Module with the Main dispatcher had failed to initialize",
                new NoClassDefFoundError("Failed resolution of: Landroid/os/Looper;"));
        eq("looper", "android.os.Looper", org.csweb.compat.Unsupported.missingPlatformClass(ntv.getCause()));
        eq("webview", "android.webkit.CookieManager",
                org.csweb.compat.Unsupported.missingPlatformClass(new ClassNotFoundException("android.webkit.CookieManager")));
        eq("feature named", true, org.csweb.compat.Unsupported.missingFeature("android.webkit.WebView").contains("WebView"));
        eq("plugin class is not platform", null,
                org.csweb.compat.Unsupported.missingPlatformClass(new ClassNotFoundException("com.example.Missing")));
        eq("android class we have is not reported", null,
                org.csweb.compat.Unsupported.missingPlatformClass(new NoClassDefFoundError("Failed resolution of: Landroid/widget/Foo;")));
        eq("other errors ignored", null, org.csweb.compat.Unsupported.missingPlatformClass(new RuntimeException("Landroid/os/Looper;")));
    }

    /** TlsSessions: every SSLContext comes from the original provider, with its client session cache off. */
    static void tlsSessions() throws Exception {
        String base = javax.net.ssl.SSLContext.getInstance("TLS").getProvider().getName();
        javax.net.ssl.SSLContext plain = javax.net.ssl.SSLContext.getInstance("TLS");
        plain.init(null, null, null);
        eq("cache on before", true, plain.getClientSessionContext().getSessionCacheSize() != 0);
        eq("wraps the TLS provider", base, org.csweb.compat.TlsSessions.install());
        eq("installed once", base, org.csweb.compat.TlsSessions.install());
        eq("first provider", org.csweb.compat.TlsSessions.PROVIDER, java.security.Security.getProviders()[0].getName());
        javax.net.ssl.SSLContext c = javax.net.ssl.SSLContext.getInstance("TLS");
        eq("context from the wrapper", org.csweb.compat.TlsSessions.PROVIDER, c.getProvider().getName());
        c.init(null, null, null);
        eq("client cache off", 0, c.getClientSessionContext().getSessionCacheSize());
        eq("protocols of the original", java.util.Arrays.asList(plain.getSupportedSSLParameters().getProtocols()),
                java.util.Arrays.asList(c.getSupportedSSLParameters().getProtocols()));
        eq("socket factory works", true, c.getSocketFactory().getDefaultCipherSuites().length > 0);
        eq("TLSv1.3 wrapped too", 0, initialised("TLSv1.3").getClientSessionContext().getSessionCacheSize());
        eq("default context cache off", 0, javax.net.ssl.SSLContext.getDefault().getClientSessionContext().getSessionCacheSize());
    }

    static javax.net.ssl.SSLContext initialised(String protocol) throws Exception {
        javax.net.ssl.SSLContext c = javax.net.ssl.SSLContext.getInstance(protocol);
        c.init(null, null, null);
        return c;
    }

    /** android.os.Looper/Handler: the main looper's thread, order by time then posting, removal, messages. */
    /** What CineStream's settings screen (#66) uses: collapsible sections, text watchers, tints, animations. */
    static void settingsWidgets() throws Exception {
        HeadlessContext ctx = new HeadlessContext(new File(System.getProperty("java.io.tmpdir")), "widgets");
        android.widget.LinearLayout root = new android.widget.LinearLayout(ctx);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        // A section: a clickable header row (title, count, arrow) that shows its body.
        android.widget.LinearLayout header = new android.widget.LinearLayout(ctx);
        android.widget.TextView title = new android.widget.TextView(ctx), count = new android.widget.TextView(ctx),
                arrow = new android.widget.TextView(ctx);
        title.setText("Providers");
        count.setText(" 60 / 63 on ");
        arrow.setText("\u25bc");
        header.addView(new android.view.View(ctx));
        header.addView(title);
        header.addView(count);
        header.addView(arrow);
        final android.widget.EditText token = new android.widget.EditText(ctx);
        token.setVisibility(android.view.View.GONE);
        final String[] typed = {null};
        token.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) { typed[0] = s.toString(); }
        });
        header.setOnClickListener(v -> {
            token.setVisibility(android.view.View.VISIBLE);
            arrow.setText("\u25b2");
        });
        android.widget.Switch sw = new android.widget.Switch(ctx);
        sw.setText("Enabled");
        sw.setThumbTintList(android.content.res.ColorStateList.valueOf(0xFF00FF00));
        root.addView(header);
        root.addView(token);
        root.addView(sw);
        android.app.Dialog d = new android.app.Dialog(ctx);
        d.setContentView(root);
        d.getWindow().setLayout(-1, -2);
        d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        d.show();
        eq("clickable row described as a button", "{\"title\":null,\"cancelable\":true,\"view\":{\"key\":\"v0\",\"type\":\"column\",\"children\":["
                + "{\"key\":\"v1\",\"type\":\"button\",\"text\":\"Providers  60 / 63 on  \u25bc\",\"title\":\"Providers\",\"detail\":\"60 / 63 on\",\"trail\":\"\u25bc\",\"fill\":true},"
                + "{\"key\":\"v7\",\"type\":\"switch\",\"text\":\"Enabled\",\"checked\":false}]}}",
                MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(d)));
        org.csweb.compat.ui.DialogProtocol.answer(d, answer("{\"fields\":{\"v7\":true},\"click\":\"v1\"}"));
        eq("keys after the row still answer", true, sw.isChecked());
        String open = MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(d));
        eq("section opened", true, open.contains("\"Providers  60 / 63 on  \u25b2\"") && open.contains("\"key\":\"v6\",\"type\":\"text-field\""));
        org.csweb.compat.ui.DialogProtocol.answer(d, answer("{\"fields\":{\"v6\":\"abc\"}}"));
        eq("text watcher hears the typed answer", "abc", typed[0]);
        eq("text stays editable", true, token.getText() instanceof android.text.Editable);

        // Back through a dialog's own key handling cancels it, as on Android.
        final boolean[] cancelled = {false};
        d.setOnCancelListener(x -> cancelled[0] = true);
        eq("back down handled", true, d.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BACK)));
        eq("back up cancels", true, d.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_BACK)) && cancelled[0] && !d.isShowing());

        // animate(): the end values at once, the end action on the main thread afterwards.
        final java.util.concurrent.CountDownLatch ended = new java.util.concurrent.CountDownLatch(1);
        final android.view.View card = new android.view.View(ctx);
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> card.animate().alpha(0.5f).translationY(12f)
                .setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()).withEndAction(ended::countDown));
        eq("end action ran", true, ended.await(5, java.util.concurrent.TimeUnit.SECONDS));
        eq("end values", "0.5 12.0", card.getAlpha() + " " + card.getTranslationY());
        eq("decelerate", 0.75f, new android.view.animation.DecelerateInterpolator().getInterpolation(0.5f));

        android.util.DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        eq("dp to px", 2 * 16f, android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_DIP, 16, dm));
        android.content.res.ColorStateList states = new android.content.res.ColorStateList(
                new int[][] {{16842912 /* android.R.attr.state_checked */}, {}}, new int[] {1, 2});
        eq("state colour", 1, states.getColorForState(new int[] {16842912 /* android.R.attr.state_checked */}, 0));
        eq("default state colour", 2, states.getColorForState(new int[0], 0));
        android.content.ClipboardManager clip = (android.content.ClipboardManager) ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        clip.setPrimaryClip(android.content.ClipData.newPlainText("cookie", "a=b"));
        eq("clipboard in the runtime", "a=b", clip.getPrimaryClip().getItemAt(0).coerceToText(ctx).toString());
        eq("no soft keyboard", false, ((android.view.inputmethod.InputMethodManager) ctx.getSystemService(
                android.content.Context.INPUT_METHOD_SERVICE)).showSoftInput(token, 0));
        eq("no insets", android.graphics.Insets.NONE, android.view.WindowInsets.CONSUMED.getInsets(android.view.WindowInsets.Type.ime()));
    }

    static void looper() throws Exception {
        android.os.Looper main = android.os.Looper.getMainLooper();
        eq("main looper is a singleton", true, main == android.os.Looper.getMainLooper());
        eq("main looper thread", "csweb-main", main.getThread().getName());
        eq("caller is not on it", false, main.isCurrentThread());
        eq("no looper on this thread", null, android.os.Looper.myLooper());
        boolean threw = false;
        try {
            new android.os.Handler();
        } catch (RuntimeException e) {
            threw = true;
        }
        eq("Handler() without a looper throws", true, threw);

        android.os.Handler h = new android.os.Handler(main);
        final java.util.List<String> order = java.util.Collections.synchronizedList(new java.util.ArrayList<String>());
        final java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
        Runnable never = () -> order.add("removed");
        h.postDelayed(() -> { order.add("late"); done.countDown(); }, 80);
        h.postDelayed(never, 40);
        h.post(() -> order.add("first:" + (android.os.Looper.myLooper() == main)));
        h.post(() -> order.add("second"));
        eq("has callbacks", true, h.hasCallbacks(never));
        h.removeCallbacks(never);
        eq("removed", false, h.hasCallbacks(never));
        done.await(5, java.util.concurrent.TimeUnit.SECONDS);
        eq("run in order, on the main looper", java.util.Arrays.asList("first:true", "second", "late"), new java.util.ArrayList<>(order));

        final java.util.concurrent.atomic.AtomicInteger what = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.CountDownLatch got = new java.util.concurrent.CountDownLatch(1);
        android.os.Handler withCallback = new android.os.Handler(main, m -> {
            what.set(m.what * 10 + m.arg1);
            got.countDown();
            return true;
        });
        withCallback.sendMessage(withCallback.obtainMessage(4, 2, 0));
        got.await(5, java.util.concurrent.TimeUnit.SECONDS);
        eq("message to callback", 42, what.get());

        // A throwing callback is reported; the loop keeps serving.
        h.post(() -> { throw new IllegalStateException("plugin bug (expected in this test)"); });
        eq("runOnMain after a throwing callback", "csweb-main", android.os.Looper.runOnMain(() -> Thread.currentThread().getName()));
        threw = false;
        try {
            android.os.Looper.runOnMain(() -> { throw new IllegalArgumentException("x"); });
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        eq("runOnMain rethrows", true, threw);
        eq("createAsync", main, android.os.Handler.createAsync(main).getLooper());
    }

    /** A PNG IHDR, a GIF and a JPEG SOF0 header of the given size (enough for BitmapFactory's sniffing). */
    static byte[] png(int w, int h) {
        byte[] b = new byte[33];
        byte[] head = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};
        System.arraycopy(head, 0, b, 0, head.length);
        for (int i = 0; i < 4; i++) {
            b[16 + i] = (byte) (w >>> (24 - 8 * i));
            b[20 + i] = (byte) (h >>> (24 - 8 * i));
        }
        return b;
    }

    static void bitmaps() {
        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(png(300, 200), 0, 33);
        eq("png size", "300x200 image/png", bm.getWidth() + "x" + bm.getHeight() + " " + bm.mimeType());
        eq("bytes kept", 33, bm.encodedBytes().length);
        byte[] gif = {'G', 'I', 'F', '8', '9', 'a', 10, 0, 5, 0};
        eq("gif size", 10 * 5, android.graphics.BitmapFactory.decodeByteArray(gif, 0, gif.length).getWidth() * 5);
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 4, 0, 0,
                (byte) 0xFF, (byte) 0xC0, 0, 11, 8, 0, 64, 0, (byte) 128, 3, 0, 0, 0, 0, 0};
        android.graphics.Bitmap j = android.graphics.BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
        eq("jpeg size past APP0", "128x64 image/jpeg", j.getWidth() + "x" + j.getHeight() + " " + j.mimeType());
        eq("not an image gives null", null, android.graphics.BitmapFactory.decodeByteArray(new byte[]{1, 2, 3, 4}, 0, 4));
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        eq("bounds only returns null", null, android.graphics.BitmapFactory.decodeByteArray(png(7, 9), 0, 33, o));
        eq("bounds filled", "7x9 image/png", o.outWidth + "x" + o.outHeight + " " + o.outMimeType);
        boolean threw = false;
        try {
            android.graphics.BitmapFactory.decodeByteArray(new byte[4], 2, 3);
        } catch (ArrayIndexOutOfBoundsException e) {
            threw = true;
        }
        eq("range checked", true, threw);
        eq("stream", 300, android.graphics.BitmapFactory.decodeStream(new java.io.ByteArrayInputStream(png(300, 1))).getWidth());
    }

    /**
     * A device-code login sheet built like Kartoons' (issue #38): a BottomSheetDialog expanded through its
     * behaviour, a button that fetches a code on the main looper later (Handler.postDelayed, as its
     * polling does), a QR bitmap shown in an ImageView that was hidden, a link opened with ACTION_VIEW,
     * and the sheet closing itself when the login completes. Built and changed on the main looper.
     */
    /**
     * CNC Verse's settings (built in code): MaterialButtons added to a layout, a dialog of them that the
     * app describes and clicks, the WebView cookie store cleared, then "restart the app".
     */
    static void studioSettings() throws Exception {
        File dir = Files.createTempDirectory("csweb-studios").toFile();
        HeadlessContext ctx = new HeadlessContext(dir, "test.app");
        TestUi ui = new TestUi();
        org.csweb.compat.ui.UiHost.install(ui);

        com.google.android.material.button.MaterialButton save = new com.google.android.material.button.MaterialButton(ctx);
        save.setText("Save");
        save.setAllCaps(false);
        eq("material button is a framework button", true, save instanceof android.widget.Button);
        eq("material button is checkable", true, save instanceof android.widget.Checkable);
        eq("all caps stored", false, save.isAllCaps());
        final int[] clicks = {0};
        save.setOnClickListener(v -> clicks[0]++);
        save.setChecked(true);
        eq("not checkable unless asked", false, save.isChecked());
        save.setCheckable(true);
        save.performClick();
        eq("checkable button toggles on click", true, save.isChecked());
        eq("and its click listener runs", 1, clicks[0]);

        android.widget.LinearLayout root = new android.widget.LinearLayout(ctx);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.CheckBox netflix = new android.widget.CheckBox(ctx);
        netflix.setText("Netflix");
        root.addView(netflix);
        root.addView(save);
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(ctx).setView(root).create();
        d.show();
        @SuppressWarnings("unchecked")
        Map<String, Object> view = (Map<String, Object>) org.csweb.compat.ui.DialogProtocol.describe(d).get("view");
        @SuppressWarnings("unchecked")
        java.util.List<Map<String, Object>> kids = (java.util.List<Map<String, Object>>) view.get("children");
        eq("material button described as a button", "button", kids.get(1).get("type"));
        eq("with its text", "Save", kids.get(1).get("text"));
        Map<String, Object> answer = new java.util.HashMap<>();
        answer.put("click", kids.get(1).get("key"));
        org.csweb.compat.ui.DialogProtocol.answer(d, answer);
        eq("app's click reaches it", 2, clicks[0]);
        d.dismiss();

        final Boolean[] cleared = {null};
        android.webkit.CookieManager.getInstance().removeAllCookies(ok -> cleared[0] = ok);
        android.webkit.CookieManager.getInstance().flush();
        eq("cookie store cleared", Boolean.TRUE, cleared[0]);

        android.content.Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        android.content.Intent restart = android.content.Intent.makeRestartActivityTask(launch == null ? null : launch.getComponent());
        eq("restart intent", true, restart.isRestartTask());
        ctx.startActivity(restart);  // done: the app loads the plugin again when its settings close
        boolean threw = false;
        try {
            ctx.startActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN));
        } catch (RuntimeException e) {
            threw = true;
        }
        eq("other activities still unsupported", true, threw);
    }

    static void deviceLoginSheet() throws Exception {
        File dir = Files.createTempDirectory("csweb-login").toFile();
        final HeadlessContext ctx = new HeadlessContext(dir, "test.app");
        final TestUi ui = new TestUi();
        org.csweb.compat.ui.UiHost.install(ui);
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        final com.google.android.material.bottomsheet.BottomSheetDialog[] sheet = {null};
        final android.widget.TextView[] status = {null};
        final java.util.concurrent.CountDownLatch codeShown = new java.util.concurrent.CountDownLatch(1);
        android.os.Looper.runOnMain(() -> {
            android.widget.LinearLayout root = new android.widget.LinearLayout(ctx);
            root.setOrientation(android.widget.LinearLayout.VERTICAL);
            android.widget.TextView text = new android.widget.TextView(ctx);
            text.setText("Click below to get a login code");
            final android.widget.ImageView qr = new android.widget.ImageView(ctx);
            qr.setVisibility(android.view.View.GONE);
            final android.widget.Button get = new android.widget.Button(ctx);
            get.setText("Get Login Code");
            get.setOnClickListener(v -> {
                get.setEnabled(false);
                text.setText("Generating code...");
                main.postDelayed(() -> {
                    text.setText("Enter this code at https://example.test/link: ABCD");
                    qr.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(png(4, 4), 0, 33));
                    qr.setVisibility(android.view.View.VISIBLE);
                    codeShown.countDown();
                }, 50);
            });
            root.addView(text);
            root.addView(qr);
            root.addView(get);
            com.google.android.material.bottomsheet.BottomSheetDialog d =
                    new com.google.android.material.bottomsheet.BottomSheetDialog(ctx);
            d.setContentView(root);
            d.show();
            d.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
            d.getBehavior().setSkipCollapsed(true);
            d.getBehavior().setDraggable(false);
            sheet[0] = d;
            status[0] = text;
            return null;
        });
        com.google.android.material.bottomsheet.BottomSheetBehavior<?> behavior = sheet[0].getBehavior();
        eq("behaviour kept", "3 true false", behavior.getState() + " " + behavior.getSkipCollapsed() + " " + behavior.isDraggable());
        boolean threw = false;
        try {
            behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_DRAGGING);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        eq("dragging cannot be set", true, threw);
        String before = MiniJson.encode(android.os.Looper.runOnMain(() -> org.csweb.compat.ui.DialogProtocol.describe(sheet[0])));
        eq("hidden image left out", "{\"title\":null,\"cancelable\":true,\"view\":{\"key\":\"v0\",\"type\":\"column\",\"children\":["
                + "{\"key\":\"v1\",\"type\":\"label\",\"text\":\"Click below to get a login code\"},"
                + "{\"key\":\"v3\",\"type\":\"button\",\"text\":\"Get Login Code\",\"fill\":true}]}}", before);
        android.os.Looper.runOnMain(() -> {
            org.csweb.compat.ui.DialogProtocol.answer(sheet[0], answer("{\"click\":\"v3\"}"));
            return null;
        });
        eq("click handled at once", "Generating code...", android.os.Looper.runOnMain(() -> status[0].getText().toString()));
        codeShown.await(5, java.util.concurrent.TimeUnit.SECONDS);
        String after = MiniJson.encode(android.os.Looper.runOnMain(() -> org.csweb.compat.ui.DialogProtocol.describe(sheet[0])));
        String data = java.util.Base64.getEncoder().encodeToString(png(4, 4));
        eq("code, QR image and disabled button described", "{\"title\":null,\"cancelable\":true,\"view\":{\"key\":\"v0\",\"type\":\"column\",\"children\":["
                + "{\"key\":\"v1\",\"type\":\"label\",\"text\":\"Enter this code at https://example.test/link: ABCD\"},"
                + "{\"key\":\"v2\",\"type\":\"image\",\"mime\":\"image/png\",\"width\":4,\"height\":4,\"data\":\"" + data + "\"},"
                + "{\"key\":\"v3\",\"enabled\":false,\"type\":\"button\",\"text\":\"Get Login Code\",\"fill\":true}]}}", after);

        // Kartoons wraps its controls in a MaterialCardView: a container, described as a column.
        com.google.android.material.card.MaterialCardView card = new com.google.android.material.card.MaterialCardView(ctx);
        android.widget.TextView inCard = new android.widget.TextView(ctx);
        inCard.setText("Login");
        card.addView(inCard);
        card.setCheckable(true);
        card.toggle();
        eq("card checked state", true, card.isChecked());
        eq("card is a CardView and a FrameLayout", true,
                card instanceof androidx.cardview.widget.CardView && card instanceof android.widget.FrameLayout);
        android.app.Dialog carded = new android.app.Dialog(ctx);
        carded.setContentView(card);
        eq("card described as a column", "{\"title\":null,\"cancelable\":true,\"view\":{\"key\":\"v0\",\"type\":\"column\",\"children\":["
                + "{\"key\":\"v1\",\"type\":\"label\",\"text\":\"Login\"}]}}",
                MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(carded)));

        // ACTION_VIEW of a web link reaches the UI host; other intents stay unsupported.
        ctx.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://example.test/link?code=ABCD")));
        eq("link shown by the app", java.util.Collections.singletonList("https://example.test/link?code=ABCD"), ui.urls);
        threw = false;
        try {
            ctx.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("market://details?id=x")));
        } catch (org.csweb.compat.Unsupported e) {
            threw = true;
        }
        eq("other intents unsupported", true, threw);

        final java.util.concurrent.CountDownLatch closed = new java.util.concurrent.CountDownLatch(1);
        sheet[0].setOnDismissListener(d -> closed.countDown());
        main.postDelayed(() -> sheet[0].dismiss(), 10);  // login complete: the plugin closes its sheet
        closed.await(5, java.util.concurrent.TimeUnit.SECONDS);
        eq("closed by main-thread work", false, sheet[0].isShowing());
        eq("host told", true, ui.shown.isEmpty());
    }

    /**
     * The views and dialogs of a settings screen built like CNCVerse PlayFy's (issue #21): a RelativeLayout
     * row per choice with a CheckBox and a clickable TextView that toggles it, an ImageButton that saves,
     * and an AppCompat AlertDialog after saving. Run after ui(), which installs the UI host.
     */
    static void settingsSheetViews() throws Exception {
        File dir = Files.createTempDirectory("csweb-sheet").toFile();
        HeadlessContext ctx = new HeadlessContext(dir, "test.app");
        int a = android.view.View.generateViewId(), b = android.view.View.generateViewId();
        eq("generated ids positive and distinct", true, a > 0 && b > 0 && a != b && b < 0x01000000);

        android.widget.LinearLayout root = new android.widget.LinearLayout(ctx);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.ImageButton save = new android.widget.ImageButton(ctx);
        save.setContentDescription("Save");
        save.setPadding(1, 2, 3, 4);
        eq("padding kept", 2 + 4, save.getPaddingTop() + save.getPaddingBottom());
        android.widget.RelativeLayout row = new android.widget.RelativeLayout(ctx);
        android.widget.CheckBox box = new android.widget.CheckBox(ctx);
        box.setId(a);
        android.widget.TextView label = new android.widget.TextView(ctx);
        label.setText("Sports");
        android.widget.RelativeLayout.LayoutParams lp = new android.widget.RelativeLayout.LayoutParams(-2, -2);
        lp.addRule(android.widget.RelativeLayout.END_OF, a);
        lp.addRule(android.widget.RelativeLayout.CENTER_VERTICAL);
        lp.setMarginStart(16);
        label.setLayoutParams(lp);
        eq("relative rule kept", a, lp.getRule(android.widget.RelativeLayout.END_OF));
        eq("rule TRUE", android.widget.RelativeLayout.TRUE, lp.getRule(android.widget.RelativeLayout.CENTER_VERTICAL));
        label.setOnClickListener(v -> box.setChecked(!box.isChecked()));
        row.addView(box);
        row.addView(label);
        final java.util.List<String> enabled = new java.util.ArrayList<>();
        box.setOnCheckedChangeListener((c, on) -> {
            if (on) enabled.add("Sports"); else enabled.remove("Sports");
        });
        final boolean[] saved = {false};
        save.setOnClickListener(v -> saved[0] = true);
        root.addView(save);
        root.addView(row);
        android.app.Dialog sheet = new android.app.Dialog(ctx);
        sheet.setContentView(root);
        sheet.show();
        String desc = MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(sheet));
        eq("sheet described", "{\"title\":null,\"cancelable\":true,\"view\":{\"key\":\"v0\",\"type\":\"column\",\"children\":["
                + "{\"key\":\"v1\",\"type\":\"button\",\"text\":\"Save\",\"fill\":true},"
                + "{\"key\":\"v2\",\"type\":\"column\",\"children\":["
                + "{\"key\":\"id" + a + "\",\"type\":\"checkbox\",\"text\":\"Sports\",\"checked\":false}]}]}}", desc);
        org.csweb.compat.ui.DialogProtocol.answer(sheet, answer("{\"fields\":{\"id" + a + "\":true},\"click\":\"v1\"}"));
        eq("checkbox answered through its listener", java.util.Collections.singletonList("Sports"), enabled);
        eq("image button clicked", true, saved[0]);
        org.csweb.compat.ui.DialogProtocol.answer(sheet, answer("{\"click\":\"v4\"}"));  // the label toggles the box
        eq("clickable label clicked", false, box.isChecked());
        sheet.dismiss();

        // AppCompat's builder: same API and types as androidx, shown through the dialog protocol.
        final String[] pressed = {null};
        androidx.appcompat.app.AlertDialog restart = new androidx.appcompat.app.AlertDialog.Builder(ctx)
                .setTitle("Restart Required").setMessage("Changes have been saved.")
                .setPositiveButton("Yes", (d, w) -> pressed[0] = "yes")
                .setNegativeButton("No", (d, w) -> pressed[0] = "no")
                .show();
        eq("appcompat dialog shown", true, restart.isShowing());
        eq("appcompat dialog described", "{\"title\":\"Restart Required\",\"cancelable\":true,\"message\":\"Changes have been saved.\","
                + "\"buttons\":{\"positive\":\"Yes\",\"negative\":\"No\"}}",
                MiniJson.encode(org.csweb.compat.ui.DialogProtocol.describe(restart)));
        org.csweb.compat.ui.DialogProtocol.answer(restart, answer("{\"button\":\"negative\"}"));
        eq("appcompat button", "no", pressed[0]);

        android.os.Bundle args = new android.os.Bundle();
        args.putInt("n", 3);
        args.putString("s", "x");
        eq("bundle int", 3, args.getInt("n"));
        eq("bundle wrong type gives default", 7, args.getInt("s", 7));
        eq("bundle missing string default", "d", args.getString("none", "d"));

        // No launcher: a plugin's "restart the app" finds no intent and so never calls Runtime.exit.
        eq("no launch intent", null, ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName()));
    }

    static void uri() {
        Uri u = Uri.parse("https://user@Example.com:8443/a%20b/c.m3u8?x=1&q=hello+world%21&x=2#frag%20x");
        eq("scheme", "https", u.getScheme());
        eq("host", "Example.com", u.getHost());
        eq("port", 8443, u.getPort());
        eq("userInfo", "user", u.getUserInfo());
        eq("path decoded", "/a b/c.m3u8", u.getPath());
        eq("encoded path", "/a%20b/c.m3u8", u.getEncodedPath());
        eq("last segment", "c.m3u8", u.getLastPathSegment());
        eq("segments", Arrays.asList("a b", "c.m3u8"), u.getPathSegments());
        eq("query param plus", "hello world!", u.getQueryParameter("q"));
        eq("first of repeated", "1", u.getQueryParameter("x"));
        eq("all repeated", Arrays.asList("1", "2"), u.getQueryParameters("x"));
        eq("missing param", null, u.getQueryParameter("nope"));
        eq("names", new LinkedHashSet<>(Arrays.asList("x", "q")), u.getQueryParameterNames());
        eq("fragment", "frag x", u.getFragment());
        eq("toString unchanged", "https://user@Example.com:8443/a%20b/c.m3u8?x=1&q=hello+world%21&x=2#frag%20x", u.toString());
        eq("no port", -1, Uri.parse("http://h/p").getPort());
        eq("relative", null, Uri.parse("/just/path").getScheme());
        eq("relative path", "/just/path", Uri.parse("/just/path").getPath());
        eq("opaque", true, Uri.parse("mailto:a@b.c").isOpaque());
        eq("opaque ssp", "a@b.c", Uri.parse("mailto:a@b.c").getSchemeSpecificPart());
        eq("lenient garbage", "not a uri at all", Uri.parse("not a uri at all").toString());
        eq("ipv6 host", "[::1]", Uri.parse("http://[::1]:80/").getHost());
        eq("ipv6 port", 80, Uri.parse("http://[::1]:80/").getPort());
        eq("encode", "a%20b%2Fc%3F%C3%A9_-!.~'()*", Uri.encode("a b/c?é_-!.~'()*"));
        eq("encode allow", "a/b%20c", Uri.encode("a/b c", "/"));
        eq("decode", "a b/é", Uri.decode("a%20b%2F%C3%A9"));
        eq("decode keeps plus", "a+b", Uri.decode("a+b"));
        eq("decode bad escape kept", "100%", Uri.decode("100%"));
        Uri built = new Uri.Builder().scheme("https").authority("api.example.com").appendPath("v1")
                .appendPath("search items").appendQueryParameter("q", "a&b c").appendQueryParameter("page", "2").build();
        eq("builder", "https://api.example.com/v1/search%20items?q=a%26b%20c&page=2", built.toString());
        eq("builder roundtrip", "a&b c", built.getQueryParameter("q"));
        eq("buildUpon keeps", "https://h/p?a=1&b=2", Uri.parse("https://h/p?a=1").buildUpon().appendQueryParameter("b", "2").build().toString());
        eq("equals", Uri.parse("x:y"), Uri.parse("x:y"));
    }

    @SuppressWarnings("unchecked")
    static void json() {
        Object v = MiniJson.decode("{\"a\":[1,2.5,\"x\\n\\u00e9\",true,null,{}],\"b\":-3}");
        Map<String, Object> m = (Map<String, Object>) v;
        eq("json array", Arrays.asList(1, 2.5, "x\né", true, null, Collections.emptyMap()), m.get("a"));
        eq("json int", -3, m.get("b"));
        eq("json roundtrip", "{\"k\":\"q\\\"\\\\\\n\",\"n\":[1,true]}",
                MiniJson.encode(new java.util.LinkedHashMap<String, Object>() {{ put("k", "q\"\\\n"); put("n", Arrays.asList(1, true)); }}));
        boolean threw = false;
        try {
            MiniJson.decode("{\"a\":1} trailing");
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        eq("json rejects trailing", true, threw);
        StringBuilder deep = new StringBuilder();
        for (int i = 0; i < 200; i++) deep.append('[');
        threw = false;
        try {
            MiniJson.decode(deep.toString());
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        eq("json rejects deep nesting", true, threw);
    }

    static void siteChecks() {
        java.util.concurrent.atomic.AtomicInteger told = new java.util.concurrent.atomic.AtomicInteger();
        try (org.csweb.compat.SiteChecks.Operation o = org.csweb.compat.SiteChecks.begin("A", told::incrementAndGet)) {
            org.csweb.compat.SiteChecks.requested("https://a.example/cdn-cgi/challenge-platform/scripts/jsd/main.js");
            org.csweb.compat.SiteChecks.requested("https://a.example/page?next=https://challenges.cloudflare.com/x");
            org.csweb.compat.SiteChecks.requested("not a url");
            org.csweb.compat.SiteChecks.answered(null);
            eq("ordinary pages are no check", false, o.checked());
            eq("nothing to tell yet", 0, told.get());
            try (org.csweb.compat.SiteChecks.Operation same = org.csweb.compat.SiteChecks.begin("A", told::incrementAndGet)) {
                org.csweb.compat.SiteChecks.requested("https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit");
                eq("a check counts for one provider's operations", true, o.checked() && same.checked());
                eq("each operation is told", 2, told.get());
                org.csweb.compat.SiteChecks.answered("challenge");
                eq("and told once", 2, told.get());
            }
        }
        try (org.csweb.compat.SiteChecks.Operation o = org.csweb.compat.SiteChecks.begin("A", told::incrementAndGet)) {
            eq("the next operation starts anew", false, o.checked());
            try (org.csweb.compat.SiteChecks.Operation other = org.csweb.compat.SiteChecks.begin("B", told::incrementAndGet)) {
                org.csweb.compat.SiteChecks.answered("challenge");
                eq("no guess between providers", false, o.checked() || other.checked());
            }
            org.csweb.compat.SiteChecks.requested("https://a.example/cdn-cgi/challenge-platform/h/g/orchestrate/chl_page/v1?ray=1");
            eq("the check's page", true, o.checked());
        }
        try (org.csweb.compat.SiteChecks.Operation o = org.csweb.compat.SiteChecks.begin("A", told::incrementAndGet)) {
            org.csweb.compat.SiteChecks.answered("challenge");
            eq("an answer that is a check", true, o.checked());
        }
    }

    static void prefs() throws Exception {
        File dir = Files.createTempDirectory("csweb-prefs").toFile();
        HeadlessContext ctx = new HeadlessContext(dir, "test");
        SharedPreferences p = ctx.getSharedPreferences("my/prefs", 0);
        p.edit().putString("s", "v").putInt("i", 7).putLong("l", 1L << 40).putFloat("f", 1.5f)
                .putBoolean("b", true).putStringSet("set", new LinkedHashSet<>(Arrays.asList("x", "y"))).commit();
        eq("file name sanitised", true, new File(dir, "shared_prefs/my_prefs.json").isFile());
        // a fresh process sees the same values with the same types
        java.lang.reflect.Field open = org.csweb.compat.JsonSharedPreferences.class.getDeclaredField("OPEN");
        open.setAccessible(true);
        ((Map<?, ?>) open.get(null)).clear();
        SharedPreferences q = ctx.getSharedPreferences("my/prefs", 0);
        eq("string", "v", q.getString("s", null));
        eq("int", 7, q.getInt("i", 0));
        eq("long", 1L << 40, q.getLong("l", 0));
        eq("float", 1.5f, q.getFloat("f", 0));
        eq("bool", true, q.getBoolean("b", false));
        eq("set", new LinkedHashSet<>(Arrays.asList("x", "y")), q.getStringSet("set", null));
        eq("default", "d", q.getString("missing", "d"));
        boolean threw = false;
        try {
            q.getInt("s", 0);
        } catch (ClassCastException e) {
            threw = true;
        }
        eq("wrong type throws like Android", true, threw);
        q.edit().remove("s").apply();
        eq("removed", false, q.contains("s"));
        String[] seen = new String[1];
        q.registerOnSharedPreferenceChangeListener((sp, key) -> seen[0] = key);
        q.edit().putString("z", "1").apply();
        eq("listener", "z", seen[0]);
    }
}
