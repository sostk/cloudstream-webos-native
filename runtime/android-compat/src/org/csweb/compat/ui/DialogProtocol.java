// SPDX-License-Identifier: GPL-3.0-or-later
package org.csweb.compat.ui;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The dialog protocol between the runtime and the native app (docs/runtime/dialog-protocol.md).
 *
 * describe() turns a showing dialog into plain maps (title, message, buttons, list items and a view
 * tree of labels, text fields, checkboxes, switches, buttons and images, each with a stable "key"). The app
 * renders that with its own widgets and answers with a map:
 *
 *   {"dialog": id, "fields": {key: text | boolean}, "click": key, "item": n, "button": "positive" |
 *    "negative" | "neutral" | "cancel"}
 *
 * answer() applies it in that order, as the user's input would arrive on Android: field values first
 * (setText / setChecked, which fires OnCheckedChangeListener), then a click on a view button, then the
 * list pick, then the dialog button. Password field values are never included in a description.
 */
public final class DialogProtocol {
    private static final Map<View, String> NAMES = Collections.synchronizedMap(new WeakHashMap<View, String>());

    private DialogProtocol() {}

    /** Record the resource entry name of a view's id ("name_field"), used as its key. */
    public static void nameView(View v, String name) {
        if (name != null) NAMES.put(v, name);
    }

    // ---- describing ------------------------------------------------------------------------------

    public static Map<String, Object> describe(Dialog d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", str(d.getTitleText()));
        m.put("cancelable", d.isCancelable());
        View content = d.getContentView();
        if (d instanceof AlertDialog) {
            AlertDialog a = (AlertDialog) d;
            m.put("message", str(a.getMessage()));
            Map<String, Object> buttons = new LinkedHashMap<>();
            putButton(buttons, "positive", a, DialogInterface.BUTTON_POSITIVE);
            putButton(buttons, "negative", a, DialogInterface.BUTTON_NEGATIVE);
            putButton(buttons, "neutral", a, DialogInterface.BUTTON_NEUTRAL);
            m.put("buttons", buttons);
            CharSequence[] items = a.getItems();
            if (items != null) {
                List<String> list = new ArrayList<>();
                for (CharSequence s : items) list.add(str(s));
                m.put("items", list);
                switch (a.getChoiceMode()) {
                    case AlertDialog.CHOICE_SINGLE:
                        m.put("choice", "single");
                        m.put("checkedItem", a.getCheckedItem());
                        break;
                    case AlertDialog.CHOICE_MULTIPLE: {
                        m.put("choice", "multiple");
                        List<Integer> checked = new ArrayList<>();
                        boolean[] c = a.getCheckedItems();
                        for (int i = 0; i < c.length; i++) if (c[i]) checked.add(i);
                        m.put("checkedItems", checked);
                        break;
                    }
                    default:
                        m.put("choice", "items");
                }
            }
            if (a.getView() != null) content = a.getView();
        }
        if (content != null) {
            Object view = describeView(content, new int[]{0});
            if (view != null) m.put("view", view);
        }
        return m;
    }

    private static void putButton(Map<String, Object> buttons, String name, AlertDialog a, int which) {
        CharSequence t = a.getButtonText(which);
        if (t != null) buttons.put(name, str(t));
    }

    /** A view's key: its id's resource name, else "id<n>", else its position in the tree ("v<n>"). */
    static String key(View v, int index) {
        String name = NAMES.get(v);
        if (name != null) return name;
        return v.getId() != View.NO_ID ? "id" + v.getId() : "v" + index;
    }

    /**
     * A view the inflater built by reflection (a library's or plugin's class) is described through what
     * it is: text (TextView and its kinds), an image, or a container whose children are described. Any
     * other view (a SurfaceView, a custom-drawn one) has nothing the protocol can show, so it is reported
     * rather than shown as empty.
     */
    private static void requireDescribable(View v) {
        if (!android.view.LayoutInflater.reflected(v)) return;
        if (v instanceof TextView || v instanceof ImageView || v instanceof ViewGroup) return;
        throw org.csweb.compat.Unsupported.of("view " + v.getClass().getName() + " (only framework widgets are rendered on webOS)");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> describeView(View v, int[] counter) {
        int index = counter[0]++;
        if (v.getVisibility() != View.VISIBLE) return null;
        if (ComposeSemantics.isComposeView(v)) return ComposeSemantics.describe(v);
        requireDescribable(v);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key(v, index));
        if (!v.isEnabled()) m.put("enabled", false);
        if (v instanceof ViewGroup && v.hasOnClickListeners() && !hasControls((ViewGroup) v)) {
            // A clickable row of labels (a section header that opens its section, a card): one button
            // named by its text. Its views are counted as index() counts them, so later keys stay the same.
            ViewGroup g = (ViewGroup) v;
            List<String> texts = new ArrayList<>();
            for (int i = 0; i < g.getChildCount(); i++) counter[0] += labelText(g.getChildAt(i), texts);
            m.put("type", "button");
            m.put("text", texts.isEmpty() ? (isBlank(v.getContentDescription()) ? "Button" : str(v.getContentDescription())) : String.join("  ", texts));
            putParts(m, texts);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            boolean row = v instanceof LinearLayout && ((LinearLayout) v).getOrientation() == LinearLayout.HORIZONTAL;
            m.put("type", row ? "row" : "column");
            List<Object> children = new ArrayList<>();
            for (int i = 0; i < g.getChildCount(); i++) {
                View child = g.getChildAt(i);
                Object c = describeView(child, counter);
                if (c == null) continue;
                // A check box or switch without text followed by a plain label (a RelativeLayout row of
                // CheckBox + TextView, the label toggling the box): one labelled control, as a TV shows it.
                View next = g.getChildAt(i + 1);
                putWidth((Map<String, Object>) c, child, row);
                if (child instanceof CompoundButton && isBlank(((TextView) child).getText()) && isLabel(next)) {
                    ((Map<String, Object>) c).put("text", str(((TextView) next).getText()));
                    putWidth((Map<String, Object>) c, next, row);
                    counter[0]++;  // the label keeps its index, so keys stay those of index()
                    i++;
                }
                children.add(c);
            }
            m.put("children", children);
        } else if (v instanceof EditText) {
            EditText e = (EditText) v;
            m.put("type", "text-field");
            String kind = inputKind(e.getInputType());
            m.put("input", kind);
            if (e.getInputType() != 0 && (e.getInputType() & 0x00020000) != 0) m.put("multiline", true);
            if (e.getHint() != null) m.put("hint", str(e.getHint()));
            if (kind.equals("password")) m.put("hasValue", e.length() > 0);
            else m.put("value", e.getText().toString());
        } else if (v instanceof CompoundButton) {
            m.put("type", v instanceof Switch ? "switch" : v instanceof CheckBox ? "checkbox" : "toggle");
            m.put("text", str(((TextView) v).getText()));
            m.put("checked", ((CompoundButton) v).isChecked());
        } else if (v instanceof Button) {
            m.put("type", "button");
            m.put("text", str(((TextView) v).getText()));
        } else if (v.hasOnClickListeners()) {
            // Clickable labels and image buttons: buttons named by their text, else their content description.
            m.put("type", "button");
            CharSequence text = v instanceof TextView ? ((TextView) v).getText() : null;
            if (isBlank(text)) text = v.getContentDescription();
            m.put("text", isBlank(text) ? (v instanceof ImageView ? "Image button" : "Button") : str(text));
        } else if (v instanceof ImageView && ((ImageView) v).getImageBitmap() != null) {
            // A bitmap the plugin made (a login QR code): its encoded bytes, which the app draws.
            android.graphics.Bitmap bm = ((ImageView) v).getImageBitmap();
            m.put("type", "image");
            m.put("mime", bm.mimeType());
            m.put("width", bm.getWidth());
            m.put("height", bm.getHeight());
            m.put("data", java.util.Base64.getEncoder().encodeToString(bm.encodedBytes()));
            if (!isBlank(v.getContentDescription())) m.put("text", str(v.getContentDescription()));
        } else if (v instanceof TextView) {
            m.put("type", "label");
            m.put("text", str(((TextView) v).getText()));
            TextView t = (TextView) v;
            putTextStyle(m, t.getTextSize() / t.getResources().getDisplayMetrics().scaledDensity,
                    t.getTypeface() != null && t.getTypeface().isBold());
        } else {
            m.put("type", "space");
        }
        return m;
    }

    /**
     * The width the plugin gave a view, where the app cannot tell: in a row its "weight" (its share of the
     * room the others leave) or "fill" (all of it), in a column "fill" on a button drawn across it.
     * Without either a view is as wide as its content.
     */
    private static void putWidth(Map<String, Object> m, View v, boolean row) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp == null) return;
        float weight = lp instanceof LinearLayout.LayoutParams ? ((LinearLayout.LayoutParams) lp).weight : 0;
        if (row && weight > 0) m.put("weight", (double) weight);
        else if (lp.width == ViewGroup.LayoutParams.MATCH_PARENT && (row || "button".equals(m.get("type")))) m.put("fill", true);
    }

    /** A label's "size" in sp, unless it is TextView's own default, and "bold". */
    static void putTextStyle(Map<String, Object> m, float sp, boolean bold) {
        int size = Math.round(sp);
        if (size > 0 && size != DEFAULT_SP) m.put("size", size);
        if (bold) m.put("bold", true);
    }

    private static final int DEFAULT_SP = 15;

    /**
     * A button made of several texts (a menu row), in parts beside its whole "text": "title", "detail"
     * (the texts after it), and the symbols around them, "icon" before and "trail" after (an arrow).
     */
    static void putParts(Map<String, Object> m, List<String> texts) {
        if (texts.size() < 2) return;
        List<String> rest = new ArrayList<>(texts);
        String icon = isSymbol(rest.get(0)) ? rest.remove(0) : null;
        String trail = !rest.isEmpty() && isSymbol(rest.get(rest.size() - 1)) ? rest.remove(rest.size() - 1) : null;
        if (rest.isEmpty()) return;
        String title = rest.remove(0);
        int space = title.indexOf(' ');
        if (icon == null && space > 0 && title.charAt(0) > 0x7f && isSymbol(title.substring(0, space))) {
            icon = title.substring(0, space);  // "🌐 Cloudflare Bypass": the icon in the title's own text
            title = title.substring(space + 1).trim();
        }
        if (icon != null) m.put("icon", icon);
        m.put("title", title);
        if (!rest.isEmpty()) m.put("detail", String.join("  ", rest));
        if (trail != null) m.put("trail", trail);
    }

    /** One short sign without a letter or digit: an emoji, an arrow. */
    private static boolean isSymbol(String s) {
        // A loop, not codePoints().noneMatch(Character::isLetterOrDigit): the runtime's ART fails to link that.
        for (int i = 0; i < s.length(); i += Character.charCount(s.codePointAt(i))) {
            if (Character.isLetterOrDigit(s.codePointAt(i))) return false;
        }
        return s.length() <= 8;
    }

    /** An input, a button or anything else clickable inside a group, visible. */
    private static boolean hasControls(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) continue;
            if (c instanceof EditText || c instanceof CompoundButton || c instanceof Button || c.hasOnClickListeners()) return true;
            if (c instanceof ViewGroup && hasControls((ViewGroup) c)) return true;
        }
        return false;
    }

    /** Adds the visible texts under `v` to `out`; returns how many views index() counts there. */
    private static int labelText(View v, List<String> out) {
        int n = 1;
        if (v.getVisibility() != View.VISIBLE) return n;
        if (v instanceof TextView && !isBlank(((TextView) v).getText())) out.add(((TextView) v).getText().toString().trim());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += labelText(g.getChildAt(i), out);
        }
        return n;
    }

    /** A label that may name the control before it: text only, not itself an input or a button. */
    private static boolean isLabel(View v) {
        return v instanceof TextView && !(v instanceof Button) && !(v instanceof EditText)
                && v.getVisibility() == View.VISIBLE && !isBlank(((TextView) v).getText());
    }

    private static boolean isBlank(CharSequence s) {
        return s == null || s.toString().trim().isEmpty();
    }

    /** InputType class and variation: text, number, phone, datetime, email, uri or password. */
    static String inputKind(int t) {
        int cls = t & 0x0000000f, variation = t & 0x00000ff0;
        if (cls == 0x1) {
            if (variation == 0x80 || variation == 0x90 || variation == 0xe0) return "password";
            if (variation == 0x20 || variation == 0xd0) return "email";
            if (variation == 0x10) return "uri";
            return "text";
        }
        if (cls == 0x2) return variation == 0x10 ? "password" : "number";
        if (cls == 0x3) return "phone";
        if (cls == 0x4) return "datetime";
        return "text";
    }

    // ---- answering -------------------------------------------------------------------------------

    /** Apply the user's answer. Unknown keys and values of the wrong type are errors, not ignored. */
    public static void answer(Dialog d, Map<String, Object> answer) {
        View content = d.getContentView();
        if (d instanceof AlertDialog && ((AlertDialog) d).getView() != null) content = ((AlertDialog) d).getView();
        Map<String, View> byKey = new LinkedHashMap<>();
        if (content != null) index(content, new int[]{0}, byKey);

        Object fields = answer.get("fields");
        if (fields instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) fields).entrySet()) {
                View v = byKey.get(String.valueOf(e.getKey()));
                Object value = e.getValue();
                View compose = composeFor(byKey, String.valueOf(e.getKey()));
                if (compose != null) {
                    ComposeSemantics.set(compose, String.valueOf(e.getKey()), value);
                } else if (v instanceof EditText && value instanceof String) {
                    ((EditText) v).setText((String) value);
                } else if (v instanceof CompoundButton && value instanceof Boolean) {
                    setChecked((CompoundButton) v, (Boolean) value);
                } else {
                    throw new IllegalArgumentException("field " + e.getKey() + ": no such input or wrong value type");
                }
            }
        } else if (fields != null) {
            throw new IllegalArgumentException("fields must be an object");
        }
        Object click = answer.get("click");
        View clickCompose = click == null ? null : composeFor(byKey, String.valueOf(click));
        if (clickCompose != null) {
            ComposeSemantics.click(clickCompose, String.valueOf(click));
        } else if (click != null) {
            View v = byKey.get(String.valueOf(click));
            boolean button = v instanceof Button || (v != null && v.hasOnClickListeners());
            if (!button || v instanceof CompoundButton) throw new IllegalArgumentException("click: no button " + click);
            v.performClick();
        }
        Object item = answer.get("item");
        if (item != null) {
            if (!(d instanceof AlertDialog) || !(item instanceof Integer)) throw new IllegalArgumentException("item must be an index into the dialog's list");
            ((AlertDialog) d).pickItem((Integer) item);
        }
        Object button = answer.get("button");
        if (button != null && d.isShowing()) {
            switch (String.valueOf(button)) {
                case "cancel":
                    // The remote's Back, as Android delivers it: a ComponentDialog (Compose's) hands it to
                    // its back callbacks, which ask the plugin to close; a plain dialog cancels if cancelable.
                    d.onBackPressed();
                    break;
                case "positive": press(d, DialogInterface.BUTTON_POSITIVE); break;
                case "negative": press(d, DialogInterface.BUTTON_NEGATIVE); break;
                case "neutral": press(d, DialogInterface.BUTTON_NEUTRAL); break;
                default: throw new IllegalArgumentException("unknown button " + button);
            }
        }
    }

    /**
     * Turns a switch as a tap does. One that is not clickable itself (CineStream's) leaves the tap to the
     * clickable row around it, whose listener turns the switch and notes the change to save: turned
     * directly, the plugin would not hear of it.
     */
    private static void setChecked(CompoundButton b, boolean on) {
        if (b.isChecked() == on) return;
        if (!b.isClickable()) {
            for (android.view.ViewParent p = b.getParent(); p instanceof View; p = p.getParent()) {
                View row = (View) p;
                if (!row.isClickable()) continue;
                if (row.isEnabled() && row.hasOnClickListeners()) row.performClick();
                break;
            }
        }
        b.setChecked(on);  // no change if the row did it
    }

    /**
     * An answer naming a Compose node that is gone: the screen changed after it was described (StreamPlay
     * swaps its close button for Save once a section was opened). Not the app's error: the runtime
     * describes the screen again and waits for a new answer.
     */
    public static final class StaleAnswer extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        StaleAnswer(String key) {
            super("no node " + key + " on the screen now");
        }
    }

    /** The Compose view whose screen has a node keyed `key`; StaleAnswer if a Compose screen has none. */
    private static View composeFor(Map<String, View> byKey, String key) {
        if (!key.matches("c\\d+")) return null;
        boolean compose = false;
        for (View v : byKey.values()) {
            if (!ComposeSemantics.isComposeView(v)) continue;
            compose = true;
            if (ComposeSemantics.has(v, key)) return v;
        }
        if (compose) throw new StaleAnswer(key);
        return null;
    }

    private static void press(Dialog d, int which) {
        if (!(d instanceof AlertDialog)) throw new IllegalArgumentException("dialog has no buttons");
        ((AlertDialog) d).pressButton(which);
    }

    private static void index(View v, int[] counter, Map<String, View> out) {
        int i = counter[0]++;
        if (v.getVisibility() != View.VISIBLE) return;  // hidden views are not described, so not answerable
        if (v.isEnabled()) out.put(key(v, i), v);
        if (v instanceof ViewGroup && !ComposeSemantics.isComposeView(v)) {
            ViewGroup g = (ViewGroup) v;
            for (int c = 0; c < g.getChildCount(); c++) index(g.getChildAt(c), counter, out);
        }
    }

    private static String str(CharSequence s) {
        return s == null ? null : s.toString();
    }
}
