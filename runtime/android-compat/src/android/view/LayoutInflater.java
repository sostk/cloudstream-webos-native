// SPDX-License-Identifier: GPL-3.0-or-later
// Builds view trees from compiled layout XML, as Android's: a factory set on the inflater is asked first
// (AppCompat's makes its own widgets); the framework views of android.widget that the native app renders
// are the runtime's own (see VIEWS); any other class is constructed by reflection with (Context,
// AttributeSet), as on Android. Views made that way are remembered (reflected()), so the dialog protocol
// reports the ones it cannot describe rather than approximating them. <include> and <merge> work;
// <fragment> is reported as unsupported.
package android.view;

import android.content.Context;
import android.content.res.Resources;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.csweb.compat.Unsupported;
import org.csweb.compat.res.BinaryXmlParser;
import org.csweb.compat.res.ResourceTable;
import org.csweb.compat.res.TypedValues;
import org.csweb.compat.ui.DialogProtocol;
import org.xmlpull.v1.XmlPullParser;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class LayoutInflater {
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";
    private static final Set<String> VIEWS = new HashSet<>(Arrays.asList(
            "View", "Space", "LinearLayout", "FrameLayout", "RelativeLayout", "ScrollView", "TextView", "EditText",
            "Button", "CheckBox", "Switch", "ImageView", "ImageButton",
            "com.google.android.material.button.MaterialButton"));
    private static final Set<String> CARDS = new HashSet<>(Arrays.asList(
            "androidx.cardview.widget.CardView", "com.google.android.material.card.MaterialCardView"));

    /**
     * Factories are kept as on Android (AndroidX sets one for its fragment tags), but inflation here builds
     * only framework widgets, so they are not asked.
     */
    public interface Factory {
        View onCreateView(String name, Context context, android.util.AttributeSet attrs);
    }

    public interface Factory2 extends Factory {
        View onCreateView(View parent, String name, Context context, android.util.AttributeSet attrs);
    }

    private final Context context;

    protected LayoutInflater(Context context) {
        this.context = context;
    }

    /** As Android's: the context's own inflater (Context.LAYOUT_INFLATER_SERVICE). */
    public static LayoutInflater from(Context context) {
        if (context == null) throw new NullPointerException("context");
        LayoutInflater inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        if (inflater == null) throw new AssertionError("LayoutInflater not found.");
        return inflater;
    }

    /** A context's inflater, made once by Context.getSystemService (not part of Android's API). */
    public static LayoutInflater cswebCreate(Context context) {
        return new LayoutInflater(context);
    }

    public Context getContext() {
        return context;
    }

    public LayoutInflater cloneInContext(Context newContext) {
        LayoutInflater clone = new LayoutInflater(newContext);
        clone.factory = factory;
        clone.factory2 = factory2;
        return clone;
    }

    private Factory factory;
    private Factory2 factory2;

    public final Factory getFactory() {
        return factory;
    }

    public final Factory2 getFactory2() {
        return factory2;
    }

    /** As Android's: a factory can be set once. */
    public void setFactory(Factory factory) {
        if (this.factory != null) throw new IllegalStateException("A factory has already been set on this LayoutInflater");
        if (factory == null) throw new NullPointerException("Given factory can not be null");
        this.factory = factory;
    }

    public void setFactory2(Factory2 factory) {
        if (this.factory != null) throw new IllegalStateException("A factory has already been set on this LayoutInflater");
        if (factory == null) throw new NullPointerException("Given factory can not be null");
        this.factory = factory;
        this.factory2 = factory;
    }

    public View inflate(int resource, ViewGroup root) {
        return inflate(resource, root, root != null);
    }

    public View inflate(int resource, ViewGroup root, boolean attachToRoot) {
        Resources res = context.getResources();
        return inflate(res.getLayout(resource), root, attachToRoot);
    }

    public View inflate(XmlPullParser parser, ViewGroup root) {
        return inflate(parser, root, root != null);
    }

    public View inflate(XmlPullParser parser, ViewGroup root, boolean attachToRoot) {
        try {
            int type;
            while ((type = parser.next()) != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) {
                // skip to the root element
            }
            if (type != XmlPullParser.START_TAG) throw new InflateException(parser.getPositionDescription() + ": No start tag found!");
            if ("merge".equals(parser.getName())) {
                if (root == null || !attachToRoot) {
                    throw new InflateException("<merge /> can be used only with a valid ViewGroup root and attachToRoot=true");
                }
                inflateChildren(parser, root);
                return root;
            }
            View view = createView(parser, root);
            ViewGroup.LayoutParams params = root != null ? layoutParams(root, parser) : null;
            if (params != null && !attachToRoot) view.setLayoutParams(params);
            if (view instanceof ViewGroup) inflateChildren(parser, (ViewGroup) view);
            else skipChildren(parser);
            if (root != null && attachToRoot) {
                root.addView(view, params);
                return root;
            }
            return view;
        } catch (InflateException | Unsupported e) {
            throw e;
        } catch (Exception e) {
            throw new InflateException(parser.getPositionDescription() + ": " + e.getMessage(), e);
        }
    }

    private void inflateChildren(XmlPullParser parser, ViewGroup parent) throws Exception {
        int depth = parser.getDepth();
        int type;
        while (((type = parser.next()) != XmlPullParser.END_TAG || parser.getDepth() > depth) && type != XmlPullParser.END_DOCUMENT) {
            if (type != XmlPullParser.START_TAG) continue;
            String name = parser.getName();
            if ("requestFocus".equals(name) || "tag".equals(name)) {
                skipChildren(parser);
                continue;
            }
            if ("include".equals(name)) {
                include(parser, parent);
                continue;
            }
            if ("merge".equals(name) || "fragment".equals(name)) {
                throw Unsupported.of("layout <" + name + "> (" + parser.getPositionDescription() + ")");
            }
            View child = createView(parser, parent);
            ViewGroup.LayoutParams params = layoutParams(parent, parser);
            if (child instanceof ViewGroup) inflateChildren(parser, (ViewGroup) child);
            else skipChildren(parser);
            parent.addView(child, params);
        }
    }

    private static final int ATTR_ID = 0x010100d0, ATTR_LAYOUT_WIDTH = 0x010100f4, ATTR_LAYOUT_HEIGHT = 0x010100f5,
            ATTR_VISIBILITY = 0x010100dc;

    /** <include layout="@layout/x">: x's root (or its <merge>d children) in `parent`, with the tag's id and size. */
    private void include(XmlPullParser parser, ViewGroup parent) throws Exception {
        int layout = 0, id = View.NO_ID, visibility = -1;
        boolean sized = false;
        if (parser instanceof android.util.AttributeSet) {
            android.util.AttributeSet a = (android.util.AttributeSet) parser;
            layout = a.getAttributeResourceValue(null, "layout", 0);
            for (int i = 0; i < a.getAttributeCount(); i++) {
                int name = a.getAttributeNameResource(i);
                if (name == ATTR_ID) id = a.getAttributeResourceValue(i, View.NO_ID);
                if (name == ATTR_LAYOUT_WIDTH || name == ATTR_LAYOUT_HEIGHT) sized = true;
                if (name == ATTR_VISIBILITY) visibility = a.getAttributeIntValue(i, -1);
            }
        }
        if (layout == 0) throw new InflateException(parser.getPositionDescription() + ": You must specify a valid layout reference in <include>");
        ViewGroup.LayoutParams includeParams = sized ? layoutParams(parent, parser) : null;
        skipChildren(parser);
        XmlPullParser child = context.getResources().getLayout(layout);
        int type;
        while ((type = child.next()) != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) {
            // skip to the root element
        }
        if (type != XmlPullParser.START_TAG) throw new InflateException(child.getPositionDescription() + ": No start tag found!");
        if ("merge".equals(child.getName())) {
            inflateChildren(child, parent);
            return;
        }
        View view = createView(child, parent);
        ViewGroup.LayoutParams params = includeParams != null ? includeParams : layoutParams(parent, child);
        if (view instanceof ViewGroup) inflateChildren(child, (ViewGroup) view);
        else skipChildren(child);
        if (id != View.NO_ID) view.setId(id);
        if (visibility >= 0) view.setVisibility(visibility == 2 ? View.GONE : visibility == 1 ? View.INVISIBLE : View.VISIBLE);
        parent.addView(view, params);
    }

    /** The layout params `parent` makes from the tag's layout_* attributes, as Android's. */
    private static ViewGroup.LayoutParams layoutParams(ViewGroup parent, XmlPullParser parser) {
        return parser instanceof android.util.AttributeSet ? parent.generateLayoutParams((android.util.AttributeSet) parser) : null;
    }

    private static final java.util.Map<View, Boolean> REFLECTED = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** Whether `v` was built by reflection from a tag (a class that is not one of the runtime's widgets). */
    public static boolean reflected(View v) {
        return REFLECTED.containsKey(v);
    }

    private static final Class<?>[] CONSTRUCTOR = {Context.class, android.util.AttributeSet.class};

    /** A view of a class the runtime has no widget for, built as Android builds it. */
    private View reflect(String name, XmlPullParser parser) {
        ClassLoader loader = context.getClassLoader();
        if (loader == null) loader = LayoutInflater.class.getClassLoader();
        String[] candidates = name.indexOf('.') >= 0 ? new String[] {name}
                : new String[] {"android.widget." + name, "android.view." + name, "android.webkit." + name};
        for (String c : candidates) {
            Class<?> type;
            try {
                type = Class.forName(c, false, loader);
            } catch (ClassNotFoundException e) {
                continue;
            }
            if (!View.class.isAssignableFrom(type)) throw new InflateException(parser.getPositionDescription() + ": " + c + " is not a View");
            try {
                java.lang.reflect.Constructor<?> k = type.getConstructor(CONSTRUCTOR);
                View v = (View) k.newInstance(context, parser instanceof android.util.AttributeSet ? parser : null);
                REFLECTED.put(v, Boolean.TRUE);
                return v;
            } catch (java.lang.reflect.InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof RuntimeException) throw (RuntimeException) cause;
                if (cause instanceof Error) throw (Error) cause;
                throw new InflateException(parser.getPositionDescription() + ": Error inflating class " + c, cause);
            } catch (ReflectiveOperationException e) {
                throw new InflateException(parser.getPositionDescription() + ": Error inflating class " + c, e);
            }
        }
        throw Unsupported.of("view <" + name + "> (no such class)");
    }

    private static void skipChildren(XmlPullParser parser) throws Exception {
        int depth = parser.getDepth();
        int type;
        while (((type = parser.next()) != XmlPullParser.END_TAG || parser.getDepth() > depth) && type != XmlPullParser.END_DOCUMENT) {
            if (type == XmlPullParser.START_TAG && parser.getDepth() == depth + 1 && !"requestFocus".equals(parser.getName())) {
                throw new InflateException(parser.getPositionDescription() + ": a " + parser.getName() + " inside a view that is not a ViewGroup");
            }
        }
    }

    private View createView(XmlPullParser parser, ViewGroup parent) {
        String tag = parser.getName();
        if ("view".equals(tag)) tag = parser.getAttributeValue(null, "class");
        if (factory != null && parser instanceof android.util.AttributeSet) {
            android.util.AttributeSet attrs = (android.util.AttributeSet) parser;
            View made = factory2 != null ? factory2.onCreateView(parent, tag, context, attrs) : factory.onCreateView(tag, context, attrs);
            if (made != null) return withAttributes(made, parser);
        }
        String simple = tag == null ? "" : tag;
        if (simple.startsWith("android.widget.") || simple.startsWith("android.view.")) {
            simple = simple.substring(simple.lastIndexOf('.') + 1);
        }
        // Cards are containers (Kartoons' settings, issue #38); the app draws its own panels.
        if (CARDS.contains(simple)) simple = simple.endsWith("MaterialCardView") ? "MaterialCardView" : "CardView";
        else if (!VIEWS.contains(simple)) return withAttributes(reflect(tag == null ? "" : tag, parser), parser);
        View v;
        switch (simple) {
            case "MaterialCardView": v = new com.google.android.material.card.MaterialCardView(context); break;
            case "CardView": v = new androidx.cardview.widget.CardView(context); break;
            case "LinearLayout": v = new LinearLayout(context); break;
            case "FrameLayout": v = new FrameLayout(context); break;
            case "RelativeLayout": v = new RelativeLayout(context); break;
            case "ImageView": v = new ImageView(context); break;
            case "ImageButton": v = new ImageButton(context); break;
            case "ScrollView": v = new ScrollView(context); break;
            case "TextView": v = new TextView(context); break;
            case "EditText": v = new EditText(context); break;
            case "Button": v = new Button(context); break;
            case "com.google.android.material.button.MaterialButton":
                v = new com.google.android.material.button.MaterialButton(context);
                break;
            case "CheckBox": v = new CheckBox(context); break;
            case "Switch": v = new Switch(context); break;
            default: v = new View(context);
        }
        return withAttributes(v, parser);
    }

    /** The framework attributes the runtime's views keep (Android's View constructors read them). */
    private View withAttributes(View v, XmlPullParser parser) {
        for (int i = 0; i < parser.getAttributeCount(); i++) {
            if (!ANDROID.equals(parser.getAttributeNamespace(i))) continue;
            apply(v, parser, i);
        }
        return v;
    }

    private void apply(View v, XmlPullParser parser, int i) {
        String name = parser.getAttributeName(i);
        switch (name) {
            case "id": {
                int id = parser instanceof android.util.AttributeSet
                        ? ((android.util.AttributeSet) parser).getAttributeResourceValue(i, View.NO_ID) : View.NO_ID;
                v.setId(id);
                if (parser instanceof BinaryXmlParser && ((BinaryXmlParser) parser).resourceTable() != null) {
                    DialogProtocol.nameView(v, ((BinaryXmlParser) parser).resourceTable().entryName(id));
                }
                break;
            }
            case "text":
                if (v instanceof TextView) ((TextView) v).setText(text(parser, i));
                break;
            case "contentDescription":
                v.setContentDescription(text(parser, i));
                break;
            case "hint":
                if (v instanceof TextView) ((TextView) v).setHint(text(parser, i));
                break;
            case "inputType":
                if (v instanceof TextView) ((TextView) v).setInputType(integer(parser, i, 0));
                break;
            case "checked":
                if (v instanceof CompoundButton) ((CompoundButton) v).setChecked("true".equals(String.valueOf(text(parser, i))));
                break;
            case "clickable":
                v.setClickable(!"false".equals(String.valueOf(text(parser, i))));
                break;
            case "orientation":
                if (v instanceof LinearLayout) ((LinearLayout) v).setOrientation(integer(parser, i, LinearLayout.HORIZONTAL));
                break;
            case "visibility": {
                int x = integer(parser, i, 0);  // XML enum: visible=0, invisible=1, gone=2
                v.setVisibility(x == 2 ? View.GONE : x == 1 ? View.INVISIBLE : View.VISIBLE);
                break;
            }
            case "enabled":
                v.setEnabled(!"false".equals(String.valueOf(text(parser, i))));
                break;
            default:
                break;  // layout and styling attributes: the native app lays dialogs out itself
        }
    }

    /** An attribute's text with resource references resolved against the plugin's table, or its context. */
    private CharSequence text(XmlPullParser parser, int i) {
        if (parser instanceof BinaryXmlParser) {
            ResourceTable.Value v = ((BinaryXmlParser) parser).getAttributeTypedValue(i);
            if (v.type == TypedValues.TYPE_STRING) return v.string;
            if (v.type == TypedValues.TYPE_REFERENCE) {
                try {
                    return context.getText(v.data);
                } catch (Resources.NotFoundException e) {
                    throw new InflateException(parser.getPositionDescription() + ": unresolved reference @0x" + Integer.toHexString(v.data), e);
                }
            }
            return TypedValues.coerceToString(v.type, v.data, v.string);
        }
        return parser.getAttributeValue(i);
    }

    private static int integer(XmlPullParser parser, int i, int def) {
        if (parser instanceof BinaryXmlParser) {
            ResourceTable.Value v = ((BinaryXmlParser) parser).getAttributeTypedValue(i);
            return TypedValues.isInt(v.type) ? v.data : def;
        }
        String s = parser.getAttributeValue(i);
        try {
            return s.startsWith("0x") ? (int) Long.parseLong(s.substring(2), 16) : Integer.parseInt(s);
        } catch (RuntimeException e) {
            return def;
        }
    }
}
