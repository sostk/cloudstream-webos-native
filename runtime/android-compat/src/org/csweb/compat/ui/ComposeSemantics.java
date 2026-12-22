// SPDX-License-Identifier: GPL-3.0-or-later
// A Jetpack Compose screen described for the dialog protocol from its semantics tree: what Android's
// accessibility services (TalkBack) read, built by Compose itself from the plugin's real UI. Each node
// is keyed by its semantics id ("c<id>"), stable while the node lives. Answers act through the same
// semantics actions TalkBack uses: OnClick for buttons, switches and check boxes, SetText for fields.
//
// Compose is CloudStream's (cloudstream.jar), not the runtime's, so it is reached by reflection; its
// names are kept in CloudStream's minified APK. A node this cannot describe is reported, not guessed.
package org.csweb.compat.ui;

import android.view.View;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ComposeSemantics {
    private static final String COMPOSE_VIEW = "androidx.compose.ui.platform.AndroidComposeView";

    private ComposeSemantics() {}

    /** Whether `v` is Compose's own view (the child an AbstractComposeView adds). */
    public static boolean isComposeView(View v) {
        for (Class<?> c = v.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals(COMPOSE_VIEW)) return true;
        }
        return false;
    }

    private static Object call(Object target, String name, Object... args) {
        try {
            Method m = find(target.getClass(), name, args.length);
            return m.invoke(target, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable c = e.getCause();
            if (c instanceof RuntimeException) throw (RuntimeException) c;
            if (c instanceof Error) throw (Error) c;
            throw new IllegalStateException(c);
        } catch (ReflectiveOperationException e) {
            throw org.csweb.compat.Unsupported.of("Compose semantics (" + target.getClass().getName() + "." + name + ": " + e + ")");
        }
    }

    private static final Map<String, Method> METHODS = new java.util.concurrent.ConcurrentHashMap<>();

    private static Method find(Class<?> type, String name, int arity) throws NoSuchMethodException {
        String key = type.getName() + "#" + name + "/" + arity;
        Method cached = METHODS.get(key);
        if (cached != null) return cached;
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == arity) {
                    m.setAccessible(true);
                    METHODS.put(key, m);
                    return m;
                }
            }
        }
        for (Class<?> i : type.getInterfaces()) {
            for (Method m : i.getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == arity) {
                    METHODS.put(key, m);
                    return m;
                }
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }

    private static Object root(View composeView) {
        Object owner = call(composeView, "getSemanticsOwner");
        return call(owner, "getRootSemanticsNode");
    }

    /** A node's semantics properties by name ("Text", "OnClick", ...). */
    private static Map<String, Object> props(Object node) {
        Map<String, Object> out = new LinkedHashMap<>();
        Object config = call(node, "getConfig");
        for (Iterator<?> it = ((Iterable<?>) config).iterator(); it.hasNext(); ) {
            Map.Entry<?, ?> e = (Map.Entry<?, ?>) it.next();
            out.put((String) call(e.getKey(), "getName"), e.getValue());
        }
        return out;
    }

    private static int id(Object node) {
        return (Integer) call(node, "getId");
    }

    private static List<?> children(Object node) {
        return (List<?>) call(node, "getChildren");
    }

    private static String joined(Object list) {
        if (!(list instanceof List)) return null;
        List<String> texts = texts(list);
        return texts.isEmpty() ? null : String.join("  ", texts);
    }

    private static List<String> texts(Object list) {
        List<String> out = new ArrayList<>();
        for (Object o : (List<?>) list) {
            String s = String.valueOf(o).trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    /** A text's size and weight from its layout (the GetTextLayoutResult action); nothing if it has none. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void putTextStyle(Map<String, Object> m, Map<String, Object> p) {
        Object action = p.get("GetTextLayoutResult");
        if (action == null) return;
        try {
            List<Object> results = new ArrayList<>();
            ((kotlin.jvm.functions.Function1) call(action, "getAction")).invoke(results);
            if (results.isEmpty()) return;
            Object style = call(call(results.get(0), "getLayoutInput"), "getStyle");
            float sp = Float.intBitsToFloat((int) (long) (Long) call(style, "getFontSize-XSAIIZE"));  // a packed TextUnit
            Object weight = call(style, "getFontWeight");
            DialogProtocol.putTextStyle(m, Float.isNaN(sp) ? 0 : sp, weight != null && (Integer) call(weight, "getWeight") >= 600);
        } catch (RuntimeException e) {
            // Another Compose: the text without its style.
        }
    }

    /**
     * Left, top, right, bottom in the root, not clipped: a lazy list's row half scrolled out keeps its
     * size, so its parts still read as one line. Compose's packed Offset and IntSize, else (another
     * Compose) the clipped bounds.
     */
    private static float[] bounds(Object node) {
        try {
            long pos = (Long) node.getClass().getMethod("getPositionInRoot-F1C5BW0").invoke(node);
            long size = (Long) node.getClass().getMethod("getSize-YbymL2g").invoke(node);
            float x = Float.intBitsToFloat((int) (pos >> 32)), y = Float.intBitsToFloat((int) pos);
            return new float[] {x, y, x + (int) (size >> 32), y + (int) size};
        } catch (ReflectiveOperationException | ClassCastException e) {
            // below
        }
        Object r = call(node, "getBoundsInRoot");
        return new float[] {(Float) call(r, "getLeft"), (Float) call(r, "getTop"), (Float) call(r, "getRight"), (Float) call(r, "getBottom")};
    }

    /** The screen's description: its root's, or a column of nothing while Compose has not laid it out. */
    public static Map<String, Object> describe(View composeView) {
        Map<String, Object> m = node(root(composeView));
        if (m != null) return m;
        Map<String, Object> empty = new LinkedHashMap<>();
        empty.put("key", "c-root");
        empty.put("type", "column");
        empty.put("children", new ArrayList<>());
        return empty;
    }

    private static Map<String, Object> node(Object node) {
        Map<String, Object> p = props(node);
        if (p.containsKey("InvisibleToUser") || p.containsKey("HideFromAccessibility")) return null;
        List<Object> kids = new ArrayList<>();
        List<float[]> kidBounds = new ArrayList<>();
        for (Object c : children(node)) {
            Map<String, Object> d = node(c);
            if (d != null) {
                kids.add(d);
                kidBounds.add(bounds(c));
            }
        }
        String text = joined(p.get("Text"));
        String description = joined(p.get("ContentDescription"));
        String label = text != null ? text : description;
        String state = p.get("StateDescription") == null ? null : String.valueOf(p.get("StateDescription"));
        Object role = p.get("Role");
        String roleName = role == null ? null : role.toString();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", "c" + id(node));
        if (p.containsKey("Disabled")) m.put("enabled", false);
        if (p.containsKey("SetText") || p.containsKey("EditableText")) {
            m.put("type", "text-field");
            boolean password = p.containsKey("Password");
            m.put("input", password ? "password" : "text");
            if (label != null) m.put("hint", label);
            String value = p.get("EditableText") == null ? "" : String.valueOf(p.get("EditableText"));
            if (password) m.put("hasValue", !value.isEmpty());
            else m.put("value", value);
        } else if (p.containsKey("ToggleableState")) {
            m.put("type", "Switch".equals(roleName) ? "switch" : "Checkbox".equals(roleName) ? "checkbox" : "toggle");
            m.put("text", label);
            m.put("checked", "On".equals(String.valueOf(p.get("ToggleableState"))));
        } else if (p.containsKey("Selected") && p.containsKey("OnClick")) {
            // A radio button or tab: on when selected, chosen by clicking it.
            m.put("type", "toggle");
            m.put("text", label);
            m.put("checked", Boolean.TRUE.equals(p.get("Selected")));
        } else if (p.containsKey("OnClick")) {
            m.put("type", "button");
            m.put("text", label != null ? label : "Image".equals(roleName) ? "Image button" : "Button");
            if (text != null) DialogProtocol.putParts(m, texts(p.get("Text")));
        } else if (!kids.isEmpty()) {
            m.put("type", isRow(node) ? "row" : "column");
            if (label != null) {
                Map<String, Object> heading = new LinkedHashMap<>();
                heading.put("key", "c" + id(node) + "-label");
                heading.put("type", "label");
                heading.put("text", label);
                kids.add(0, heading);
            }
            if (p.containsKey("ScrollBy")) m.put("scrollable", true);
        } else if (label != null || state != null) {
            m.put("type", "label");
            m.put("text", label != null ? (state != null ? label + "  " + state : label) : state);
            if (p.containsKey("Heading")) m.put("heading", true);
            if (text != null) putTextStyle(m, p);
        } else if (p.containsKey("ProgressBarRangeInfo")) {
            m.put("type", "label");
            m.put("text", "Loading…");
        } else {
            return null;
        }
        if (m.get("type").equals("row")) {
            if (kids.size() == kidBounds.size()) markWeights(kids, kidBounds, bounds(node));
            Map<String, Object> labelled = labelledControl(kids);
            if (labelled != null) return labelled;
        } else if (m.get("type").equals("column")) {
            markFill(kids, kidBounds, bounds(node));
            kids = lines(m.get("key") + "-r", kids, kidBounds, bounds(node));
        }
        if (m.get("type").equals("row") || m.get("type").equals("column")) m.put("children", kids);
        return m;
    }

    private static final java.util.Set<String> CONTROLS = new java.util.HashSet<>(java.util.Arrays.asList("switch", "checkbox", "toggle"));

    /**
     * A row's switch, check box or toggle without text of its own (a settings row), named by the labels
     * beside it, as a TV shows it: the control alone when the row held only labels, else the row with
     * the labels folded into the control (a provider's check box and its Test button). Null when the
     * row has no such control or no labels.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> labelledControl(List<Object> kids) {
        Map<String, Object> control = null;
        StringBuilder text = new StringBuilder();
        List<Object> rest = new ArrayList<>();
        for (Object o : kids) {
            Map<String, Object> k = (Map<String, Object>) o;
            String type = (String) k.get("type");
            if (CONTROLS.contains(type) && k.get("text") == null && control == null) {
                control = k;
                rest.add(k);
            } else if ("label".equals(type)) {
                if (text.length() > 0) text.append("  ");
                text.append(k.get("text"));
            } else if (CONTROLS.contains(type) || "text-field".equals(type)) {
                return null;  // another input in the row: which one the labels name is not clear
            } else {
                rest.add(k);
            }
        }
        if (control == null || text.length() == 0) return null;
        control.put("text", text.toString());
        if (rest.size() == 1) return control;
        kids.clear();
        kids.addAll(rest);
        return null;
    }

    /**
     * A column's children, those on one line grouped into a row: Compose gives a Row without semantics
     * of its own no node, so a header's back button, title and Save come as separate children of the
     * column around them. Children are on one line when each starts right of the one before and their
     * heights overlap.
     */
    @SuppressWarnings("unchecked")
    private static List<Object> lines(String keyPrefix, List<Object> kids, List<float[]> b, float[] column) {
        if (kids.size() < 2) return kids;
        List<Object> out = new ArrayList<>();
        int i = 0, n = 0;
        while (i < kids.size()) {
            if (titled(kids, b, i)) {
                Map<String, Object> control = (Map<String, Object>) kids.get(i + 2);
                control.put("text", ((Map<String, Object>) kids.get(i)).get("text"));
                control.put("detail", ((Map<String, Object>) kids.get(i + 1)).get("text"));
                out.add(control);
                i += 3;
                continue;
            }
            int j = i + 1;
            while (j < kids.size() && sideBySide(b.get(j - 1), b.get(j))) j++;
            if (j - i < 2 || (i == 0 && j == kids.size())) {
                if (j - i >= 2) return kids;  // the whole column on one line: its bounds are not trusted
                out.add(kids.get(i));
                i++;
                continue;
            }
            List<Object> line = new ArrayList<>(kids.subList(i, j));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("key", keyPrefix + n++);
            row.put("type", "row");
            markWeights(line, b.subList(i, j), column);
            Map<String, Object> labelled = labelledControl(line);
            if (labelled != null) {
                out.add(labelled);
            } else {
                row.put("children", line);
                out.add(row);
            }
            i = j;
        }
        return out;
    }

    /**
     * A setting's name, its explanation under it, and an unnamed control beside both (centred on the
     * two, not on the lower one alone, which would leave the upper one a heading of its own).
     */
    private static boolean titled(List<Object> kids, List<float[]> b, int i) {
        if (i + 2 >= kids.size()) return false;
        Map<?, ?> control = (Map<?, ?>) kids.get(i + 2);
        if (!"label".equals(((Map<?, ?>) kids.get(i)).get("type")) || !"label".equals(((Map<?, ?>) kids.get(i + 1)).get("type"))) return false;
        if (!CONTROLS.contains(control.get("type")) || control.get("text") != null) return false;
        float[] title = b.get(i), detail = b.get(i + 1), c = b.get(i + 2);
        if (detail[1] < title[3] - 1 || c[0] < Math.max(title[2], detail[2]) - 1) return false;
        float at = (c[1] + c[3]) / 2, both = (title[1] + detail[3]) / 2, lower = (detail[1] + detail[3]) / 2;
        return Math.abs(at - both) < Math.abs(at - lower);
    }

    /** "fill" on a column's buttons drawn across it (StreamPlay's menu rows), so a TV draws them so too. */
    @SuppressWarnings("unchecked")
    private static void markFill(List<Object> kids, List<float[]> b, float[] column) {
        float width = column[2] - column[0];
        if (width <= 0) return;
        for (int i = 0; i < kids.size(); i++) {
            Map<String, Object> k = (Map<String, Object>) kids.get(i);
            float w = b.get(i)[2] - b.get(i)[0];
            if ("button".equals(k.get("type")) && w >= width * 0.9f) k.put("fill", true);
        }
    }

    /**
     * "weight" on what takes the spare room of a row that reaches across `box`: the children with the most
     * room up to the next one (a header's title beside its Save; two buttons of half the width each).
     * A row ending before that is packed to the left, each child as wide as its content.
     */
    @SuppressWarnings("unchecked")
    private static void markWeights(List<Object> kids, List<float[]> b, float[] box) {
        int n = kids.size();
        float width = box[2] - box[0];
        if (n < 2 || width <= 0 || b.get(n - 1)[2] < box[2] - width * 0.1f) return;
        float[] room = new float[n];
        float most = 0;
        for (int i = 0; i < n; i++) {
            room[i] = (i + 1 < n ? b.get(i + 1)[0] : b.get(i)[2]) - b.get(i)[0];
            most = Math.max(most, room[i]);
        }
        for (int i = 0; i < n; i++) {
            if (room[i] >= most * 0.8f) ((Map<String, Object>) kids.get(i)).put("weight", 1.0);
        }
    }

    private static boolean sideBySide(float[] prev, float[] b) {
        return b[0] >= prev[2] - 1 && b[1] < prev[3] && b[3] > prev[1];
    }

    /** Children side by side (each starting right of the one before, their heights overlapping). */
    private static boolean isRow(Object node) {
        List<?> kids = children(node);
        if (kids.size() < 2) return false;
        float[] prev = bounds(kids.get(0));
        for (int i = 1; i < kids.size(); i++) {
            float[] b = bounds(kids.get(i));
            if (!sideBySide(prev, b)) return false;
            prev = b;
        }
        return true;
    }

    private static Object byKey(Object node, String key) {
        if (key.equals("c" + id(node))) return node;
        for (Object c : children(node)) {
            Object found = byKey(c, key);
            if (found != null) return found;
        }
        return null;
    }

    /** Whether `key` names a node of the screen in `composeView`. */
    public static boolean has(View composeView, String key) {
        return key.startsWith("c") && byKey(root(composeView), key) != null;
    }

    private static Object action(Map<String, Object> p, String name, String key) {
        Object a = p.get(name);
        if (a == null) throw new IllegalArgumentException(key + ": no " + name + " action");
        return call(a, "getAction");
    }

    /** A field's answer: a String for a text field, a Boolean for a switch, check box or toggle. */
    public static void set(View composeView, String key, Object value) {
        Object node = byKey(root(composeView), key);
        if (node == null) throw new IllegalArgumentException("field " + key + ": no such input");
        Map<String, Object> p = props(node);
        if (p.containsKey("Disabled")) throw new IllegalArgumentException("field " + key + ": disabled");
        if (value instanceof String && p.containsKey("EditableText") && value.equals(String.valueOf(p.get("EditableText")))) {
            return;  // the text it has: nothing to set (the app answers with every field, read-only ones too)
        } else if (value instanceof String && p.containsKey("SetText")) {
            Object setText = action(p, "SetText", key);
            Object annotated;
            try {
                Class<?> type = Class.forName("androidx.compose.ui.text.AnnotatedString", true, setText.getClass().getClassLoader());
                annotated = type.getConstructor(String.class, List.class, List.class)
                        .newInstance(value, new ArrayList<>(), new ArrayList<>());
            } catch (ReflectiveOperationException e) {
                throw org.csweb.compat.Unsupported.of("Compose text input (" + e + ")");
            }
            call(setText, "invoke", annotated);
        } else if (value instanceof Boolean && (p.containsKey("ToggleableState") || p.containsKey("Selected"))) {
            boolean on = p.containsKey("ToggleableState") ? "On".equals(String.valueOf(p.get("ToggleableState"))) : Boolean.TRUE.equals(p.get("Selected"));
            if (on != (Boolean) value) call(action(p, "OnClick", key), "invoke");
        } else {
            if (value instanceof String && Boolean.FALSE.equals(p.get("IsEditable"))) {
                throw new IllegalArgumentException("field " + key + ": the plugin made this text read-only");
            }
            throw new IllegalArgumentException("field " + key + ": no such input or wrong value type");
        }
    }

    public static void click(View composeView, String key) {
        Object node = byKey(root(composeView), key);
        if (node == null) throw new IllegalArgumentException("click: no button " + key);
        Map<String, Object> p = props(node);
        if (p.containsKey("Disabled")) throw new IllegalArgumentException("click: " + key + " is disabled");
        call(action(p, "OnClick", key), "invoke");
    }
}
