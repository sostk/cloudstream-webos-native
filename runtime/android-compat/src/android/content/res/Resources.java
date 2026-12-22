// SPDX-License-Identifier: GPL-3.0-or-later
// android.content.res.Resources. getSystem() describes the TV UI plane and has no resource table.
// Resources(AssetManager, DisplayMetrics, Configuration) is how CloudStream gives a plugin with
// requiresResources its own resources: the values come from the plugin's resources.arsc and res/ files.
// Drawables need a graphics stack and are reported unsupported.
package android.content.res;

import android.util.DisplayMetrics;

import org.csweb.compat.res.BinaryXmlParser;
import org.csweb.compat.res.ResourceTable;
import org.csweb.compat.res.TypedValues;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Resources {
    public static class NotFoundException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public NotFoundException() {}

        public NotFoundException(String name) {
            super(name);
        }
    }

    /**
     * A theme, as Android's: the attribute values of the styles applied to it (each style with its parent
     * chain; a later style wins when forced). Attributes of the framework (android:*) have values only
     * where the app's styles set them: the framework's own themes are not in the runtime.
     */
    public final class Theme {
        private final Map<Integer, ResourceTable.Value> values = new java.util.HashMap<>();

        public void applyStyle(int resId, boolean force) {
            for (Map.Entry<Integer, ResourceTable.Value> e : styleItems(resId).entrySet()) {
                if (force) values.put(e.getKey(), e.getValue());
                else values.putIfAbsent(e.getKey(), e.getValue());
            }
        }

        public void setTo(Theme other) {
            values.clear();
            if (other != null) values.putAll(other.values);
        }

        public void rebase() {}

        public int getChangingConfigurations() {
            return 0;
        }

        public Resources getResources() {
            return Resources.this;
        }

        /** The theme's value of attribute `attr`, with ?attr references followed; null if unset. */
        ResourceTable.Value lookup(int attr) {
            ResourceTable.Value v = values.get(attr);
            for (int n = 0; v != null && v.type == TypedValues.TYPE_ATTRIBUTE && n < 20; n++) v = values.get(v.data);
            return v == null || v.type == TypedValues.TYPE_ATTRIBUTE || v.type == TypedValues.TYPE_NULL ? null : v;
        }

        public boolean resolveAttribute(int resid, android.util.TypedValue outValue, boolean resolveRefs) {
            ResourceTable.Value v = lookup(resid);
            if (v == null) return false;
            int resourceId = 0;
            if (resolveRefs && v.type == TypedValues.TYPE_REFERENCE) {
                resourceId = v.data;
                ResourceTable.Value r = table == null ? null : table.value(v.data);
                if (r != null) v = r;
            }
            outValue.type = v.type;
            outValue.data = v.data;
            outValue.string = v.string;
            outValue.resourceId = resourceId;
            outValue.assetCookie = 0;
            outValue.changingConfigurations = 0;
            outValue.density = 0;
            return true;
        }

        public TypedArray obtainStyledAttributes(int[] attrs) {
            return obtainStyledAttributes(null, attrs, 0, 0);
        }

        public TypedArray obtainStyledAttributes(int resid, int[] attrs) {
            return obtainStyledAttributes(null, attrs, 0, resid);
        }

        /**
         * As Android's: each attribute from the XML (set), else its style= style, else the style the theme
         * names for defStyleAttr (or defStyleRes when the theme has none), else the theme itself. A ?attr
         * value is looked up in the theme; a reference to a simple value is followed, keeping its id.
         */
        public TypedArray obtainStyledAttributes(android.util.AttributeSet set, int[] attrs, int defStyleAttr, int defStyleRes) {
            Map<Integer, ResourceTable.Value> xml = new java.util.HashMap<>();
            int explicitStyle = 0;
            if (set instanceof BinaryXmlParser) {
                BinaryXmlParser p = (BinaryXmlParser) set;
                for (int i = 0; i < p.getAttributeCount(); i++) {
                    int name = p.getAttributeNameResource(i);
                    if (name != 0) xml.put(name, p.getAttributeTypedValue(i));
                }
                explicitStyle = p.getStyleAttribute();
            }
            Map<Integer, ResourceTable.Value> styleOf = explicitStyle != 0 ? styleItems(explicitStyle) : java.util.Collections.emptyMap();
            Map<Integer, ResourceTable.Value> defStyle = java.util.Collections.emptyMap();
            ResourceTable.Value named = defStyleAttr != 0 ? lookup(defStyleAttr) : null;
            if (named != null && named.type == TypedValues.TYPE_REFERENCE) defStyle = styleItems(named.data);
            else if (defStyleRes != 0) defStyle = styleItems(defStyleRes);
            ResourceTable.Value[] out = new ResourceTable.Value[attrs.length];
            int[] ids = new int[attrs.length];
            for (int i = 0; i < attrs.length; i++) {
                int a = attrs[i];
                ResourceTable.Value v = xml.get(a);
                if (v == null) v = styleOf.get(a);
                if (v == null) v = defStyle.get(a);
                if (v == null) v = values.get(a);
                for (int n = 0; v != null && v.type == TypedValues.TYPE_ATTRIBUTE && n < 20; n++) v = values.get(v.data);
                if (v != null && v.type == TypedValues.TYPE_REFERENCE) {
                    ids[i] = v.data;
                    ResourceTable.Value r = table == null ? null : table.value(v.data);
                    if (r != null) v = r;
                }
                out[i] = v == null || v.type == TypedValues.TYPE_ATTRIBUTE || v.type == TypedValues.TYPE_NULL ? null : v;
            }
            return new TypedArray(Resources.this, out, ids);
        }

        public android.graphics.drawable.Drawable getDrawable(int id) {
            return Resources.this.getDrawable(id, this);
        }
    }

    private final Map<Integer, Map<Integer, ResourceTable.Value>> styles = new java.util.HashMap<>();

    /** A style's items with its parents' (the nearest wins), or nothing for an unknown style. */
    synchronized Map<Integer, ResourceTable.Value> styleItems(int resId) {
        Map<Integer, ResourceTable.Value> cached = styles.get(resId);
        if (cached != null) return cached;
        Map<Integer, ResourceTable.Value> items = new java.util.HashMap<>();
        int id = resId;
        for (int depth = 0; id != 0 && table != null && depth < 64; depth++) {
            ResourceTable.Bag bag = table.bag(id);
            if (bag == null) break;
            for (Map.Entry<Integer, ResourceTable.Value> e : bag.items.entrySet()) items.putIfAbsent(e.getKey(), e.getValue());
            id = bag.parent;
        }
        styles.put(resId, items);
        return items;
    }

    private static final Resources SYSTEM = new Resources(null, null, null, true);
    private static final int ATTR_OTHER = 0x01000004, ATTR_ONE = 0x01000005;

    private final DisplayMetrics metrics = new DisplayMetrics();
    private final Configuration configuration = new Configuration();
    private final AssetManager assets;
    private final ResourceTable table;

    private Resources(AssetManager assets, DisplayMetrics m, Configuration c, boolean system) {
        metrics.setToDefaults();
        configuration.setToDefaults();
        this.assets = assets;
        this.table = assets == null ? null : assets.resourceTable();
    }

    public Resources(AssetManager assets, DisplayMetrics metrics, Configuration config) {
        this(assets, metrics, config, false);
        if (metrics != null) this.metrics.setTo(metrics);
        if (assets == null || table == null) throw new NotFoundException("AssetManager without a resource table");
    }

    public static Resources getSystem() {
        return SYSTEM;
    }

    public final AssetManager getAssets() {
        return assets;
    }

    public DisplayMetrics getDisplayMetrics() {
        return metrics;
    }

    public Configuration getConfiguration() {
        return configuration;
    }

    public final Theme newTheme() {
        return new Theme();
    }

    // ---- names and identifiers -------------------------------------------------------------------

    /** Accepts "name", "type/name" and "package:type/name", like Android; 0 when not found. */
    public int getIdentifier(String name, String defType, String defPackage) {
        if (table == null || name == null) return 0;
        String pkg = defPackage, type = defType, entry = name;
        int colon = entry.indexOf(':');
        if (colon >= 0) {
            pkg = entry.substring(0, colon);
            entry = entry.substring(colon + 1);
        }
        int slash = entry.indexOf('/');
        if (slash >= 0) {
            type = entry.substring(0, slash);
            entry = entry.substring(slash + 1);
        }
        if (type == null || (pkg != null && !pkg.equals(table.packageName()))) return 0;
        return table.identifier(type, entry);
    }

    public String getResourceName(int id) {
        return getResourcePackageName(id) + ":" + getResourceTypeName(id) + "/" + getResourceEntryName(id);
    }

    public String getResourcePackageName(int id) {
        require(id);
        return table.packageName();
    }

    public String getResourceTypeName(int id) {
        require(id);
        return table.typeName(id);
    }

    public String getResourceEntryName(int id) {
        require(id);
        return table.entryName(id);
    }

    // ---- values ----------------------------------------------------------------------------------

    private void require(int id) {
        if (table == null || table.typeName(id) == null) throw notFound(id);
    }

    private static NotFoundException notFound(int id) {
        return new NotFoundException("Resource ID #0x" + Integer.toHexString(id));
    }

    private ResourceTable.Value value(int id) {
        ResourceTable.Value v = table == null ? null : table.value(id);
        if (v == null) throw notFound(id);
        return v;
    }

    public CharSequence getText(int id) {
        ResourceTable.Value v = value(id);
        if (v.type == TypedValues.TYPE_STRING) return v.string;
        throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " type #0x" + Integer.toHexString(v.type) + " is not valid");
    }

    public CharSequence getText(int id, CharSequence def) {
        try {
            return getText(id);
        } catch (NotFoundException e) {
            return def;
        }
    }

    public String getString(int id) {
        return getText(id).toString();
    }

    public String getString(int id, Object... formatArgs) {
        return String.format(Locale.getDefault(), getString(id), formatArgs);
    }

    public String getQuantityString(int id, int quantity) {
        ResourceTable.Bag bag = bag(id);
        ResourceTable.Value v = bag.items.get(quantity == 1 && bag.items.containsKey(ATTR_ONE) ? ATTR_ONE : ATTR_OTHER);
        v = table.resolve(v);
        if (v == null || v.type != TypedValues.TYPE_STRING) throw notFound(id);
        return v.string;
    }

    public String getQuantityString(int id, int quantity, Object... formatArgs) {
        return String.format(Locale.getDefault(), getQuantityString(id, quantity), formatArgs);
    }

    private ResourceTable.Bag bag(int id) {
        ResourceTable.Bag b = table == null ? null : table.bag(id);
        if (b == null) throw notFound(id);
        return b;
    }

    private List<ResourceTable.Value> arrayItems(int id) {
        List<ResourceTable.Value> out = new ArrayList<>();
        for (Map.Entry<Integer, ResourceTable.Value> e : bag(id).items.entrySet()) out.add(table.resolve(e.getValue()));
        return out;
    }

    public String[] getStringArray(int id) {
        List<ResourceTable.Value> items = arrayItems(id);
        String[] out = new String[items.size()];
        for (int i = 0; i < out.length; i++) {
            ResourceTable.Value v = items.get(i);
            out[i] = v.type == TypedValues.TYPE_STRING ? v.string : TypedValues.coerceToString(v.type, v.data, v.string);
        }
        return out;
    }

    public CharSequence[] getTextArray(int id) {
        return getStringArray(id);
    }

    public int[] getIntArray(int id) {
        List<ResourceTable.Value> items = arrayItems(id);
        int[] out = new int[items.size()];
        for (int i = 0; i < out.length; i++) out[i] = items.get(i).data;
        return out;
    }

    public int getColor(int id) {
        ResourceTable.Value v = value(id);
        if (TypedValues.isColor(v.type) || TypedValues.isInt(v.type)) return v.data;
        if (v.type == TypedValues.TYPE_STRING) throw org.csweb.compat.Unsupported.of("color state list resources");
        throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " is not a color");
    }

    public int getColor(int id, Theme theme) {
        return getColor(id);
    }

    public float getDimension(int id) {
        ResourceTable.Value v = value(id);
        if (v.type != TypedValues.TYPE_DIMENSION) throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " is not a dimension");
        return TypedValues.complexToDimension(v.data, metrics);
    }

    public int getDimensionPixelSize(int id) {
        ResourceTable.Value v = value(id);
        if (v.type != TypedValues.TYPE_DIMENSION) throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " is not a dimension");
        return TypedValues.complexToDimensionPixelSize(v.data, metrics);
    }

    public int getDimensionPixelOffset(int id) {
        return (int) getDimension(id);
    }

    public int getInteger(int id) {
        ResourceTable.Value v = value(id);
        if (!TypedValues.isInt(v.type)) throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " is not an integer");
        return v.data;
    }

    public boolean getBoolean(int id) {
        ResourceTable.Value v = value(id);
        if (v.type != TypedValues.TYPE_INT_BOOLEAN) throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " is not a boolean");
        return v.data != 0;
    }

    public float getFraction(int id, int base, int pbase) {
        ResourceTable.Value v = value(id);
        if (v.type != TypedValues.TYPE_FRACTION) throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " is not a fraction");
        float f = TypedValues.complexToFloat(v.data);
        return (v.data & 0xf) == 0 ? f * base : f * pbase;
    }

    // ---- files -----------------------------------------------------------------------------------

    private byte[] file(int id) {
        ResourceTable.Value v = value(id);
        if (v.type != TypedValues.TYPE_STRING || v.string == null || !v.string.startsWith("res/")) {
            throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " is not a file");
        }
        try {
            byte[] b = assets.readEntry(v.string);
            if (b == null) throw new NotFoundException("File " + v.string + " from resource ID #0x" + Integer.toHexString(id));
            return b;
        } catch (IOException e) {
            throw new NotFoundException("File " + v.string + ": " + e.getMessage());
        }
    }

    public XmlResourceParser getXml(int id) {
        return new BinaryXmlParser(file(id), table);
    }

    public XmlResourceParser getLayout(int id) {
        return getXml(id);
    }

    public XmlResourceParser getAnimation(int id) {
        return getXml(id);
    }

    public InputStream openRawResource(int id) {
        return new ByteArrayInputStream(file(id));
    }

    /**
     * A drawable resource as a named placeholder: there is no graphics stack, and plugin UI only hands
     * drawables to views (backgrounds, icons), which the native app does not draw. Unknown ids and
     * resources of other types throw NotFoundException, as on Android.
     */
    public android.graphics.drawable.Drawable getDrawable(int id) {
        require(id);
        String type = table.typeName(id);
        if (!"drawable".equals(type) && !"mipmap".equals(type) && !"color".equals(type)) {
            throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " is a " + type + ", not a drawable");
        }
        String name = type + "/" + table.entryName(id);
        ResourceTable.Value v = table.value(id);
        if (v != null && (TypedValues.isColor(v.type) || TypedValues.isInt(v.type))) return new android.graphics.drawable.ColorDrawable(v.data);
        // A <vector> file is a VectorDrawable, as on Android (AppCompat checks the class); its size is kept.
        if (v != null && v.type == TypedValues.TYPE_STRING && v.string != null && v.string.endsWith(".xml")) {
            try {
                BinaryXmlParser p = new BinaryXmlParser(file(id), table);
                int t;
                while ((t = p.next()) != XmlResourceParser.START_TAG && t != XmlResourceParser.END_DOCUMENT) {
                    // the root element
                }
                if (t == XmlResourceParser.START_TAG && "vector".equals(p.getName())) {
                    int w = -1, h = -1;
                    for (int i = 0; i < p.getAttributeCount(); i++) {
                        ResourceTable.Value a = p.getAttributeTypedValue(i);
                        if (a.type != TypedValues.TYPE_DIMENSION) continue;
                        if (p.getAttributeNameResource(i) == 0x01010159) w = TypedValues.complexToDimensionPixelSize(a.data, metrics);
                        if (p.getAttributeNameResource(i) == 0x01010155) h = TypedValues.complexToDimensionPixelSize(a.data, metrics);
                    }
                    return new android.graphics.drawable.VectorDrawable(name, w, h);
                }
            } catch (Exception e) {
                // not readable as XML: the named placeholder below
            }
        }
        return new org.csweb.compat.res.ResourceDrawable(name);
    }

    public android.graphics.drawable.Drawable getDrawable(int id, Theme theme) {
        return getDrawable(id);
    }

    private static final int ATTR_COLOR = 0x010101a5, ATTR_ALPHA = 0x0101031f;

    /**
     * A colour resource as a list: a plain colour, or a selector file whose items give a colour (a value,
     * a reference or ?attr in `theme`) for a state set. Android's state attributes are kept as their ids,
     * negated when false.
     */
    public ColorStateList getColorStateList(int id, Theme theme) {
        ResourceTable.Value v = value(id);
        if (TypedValues.isColor(v.type) || TypedValues.isInt(v.type)) return ColorStateList.valueOf(v.data);
        if (v.type != TypedValues.TYPE_STRING || v.string == null || !v.string.startsWith("res/")) {
            throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + " is not a colour");
        }
        BinaryXmlParser p = new BinaryXmlParser(file(id), table);
        List<int[]> states = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        try {
            for (int type = p.next(); type != XmlResourceParser.END_DOCUMENT; type = p.next()) {
                if (type != XmlResourceParser.START_TAG || !"item".equals(p.getName())) continue;
                int color = 0xffff00ff;
                float alpha = 1f;
                List<Integer> set = new ArrayList<>();
                for (int i = 0; i < p.getAttributeCount(); i++) {
                    int name = p.getAttributeNameResource(i);
                    ResourceTable.Value a = p.getAttributeTypedValue(i);
                    if (a.type == TypedValues.TYPE_ATTRIBUTE && theme != null) {
                        ResourceTable.Value t = theme.lookup(a.data);
                        if (t != null) a = t;
                    }
                    if (a.type == TypedValues.TYPE_REFERENCE) {
                        ResourceTable.Value r = table.value(a.data);
                        if (r != null && r.type == TypedValues.TYPE_STRING && r.string != null && r.string.startsWith("res/") && a.data != id) {
                            if (name == ATTR_COLOR) color = getColorStateList(a.data, theme).getDefaultColor();
                            continue;
                        }
                        if (r != null) a = r;
                    }
                    if (name == ATTR_COLOR && (TypedValues.isColor(a.type) || TypedValues.isInt(a.type))) color = a.data;
                    else if (name == ATTR_ALPHA && a.type == TypedValues.TYPE_FLOAT) alpha = Float.intBitsToFloat(a.data);
                    else if ((name >>> 16) == 0x0101 && a.type == TypedValues.TYPE_INT_BOOLEAN) set.add(a.data != 0 ? name : -name);
                }
                int a8 = Math.round(((color >>> 24) & 0xff) * Math.max(0f, Math.min(1f, alpha)));
                colors.add((color & 0x00ffffff) | (a8 << 24));
                int[] st = new int[set.size()];
                for (int i = 0; i < st.length; i++) st[i] = set.get(i);
                states.add(st);
            }
        } catch (Exception e) {
            throw new NotFoundException("Colour list resource ID #0x" + Integer.toHexString(id) + ": " + e.getMessage());
        }
        int[] cs = new int[colors.size()];
        for (int i = 0; i < cs.length; i++) cs[i] = colors.get(i);
        return new ColorStateList(states.toArray(new int[0][]), cs);
    }

    public ColorStateList getColorStateList(int id) {
        return getColorStateList(id, null);
    }

    /** As Android's: the raw value of a resource (a reference is followed when resolveRefs). */
    public void getValue(int id, android.util.TypedValue outValue, boolean resolveRefs) {
        ResourceTable.Value v = value(id);
        if (resolveRefs) v = table.resolve(v);
        outValue.type = v.type;
        outValue.data = v.data;
        outValue.string = v.string;
        outValue.resourceId = id;
        outValue.assetCookie = 0;
        outValue.changingConfigurations = 0;
    }

    /** Fonts need a font stack, which the runtime does not have. */
    public android.graphics.Typeface getFont(int id) {
        throw org.csweb.compat.Unsupported.of("font resources");
    }

    /** The configuration and metrics are the TV plane's; an update changes nothing. */
    @Deprecated
    public void updateConfiguration(Configuration config, DisplayMetrics metrics) {}
}
