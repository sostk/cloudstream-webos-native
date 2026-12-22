// SPDX-License-Identifier: GPL-3.0-or-later
// Styled attributes (Theme.obtainStyledAttributes): one value per requested attribute, resolved through
// the XML, styles and theme as on Android. An attribute nothing sets is empty, and reads give the default.
package android.content.res;

import org.csweb.compat.res.ResourceTable;
import org.csweb.compat.res.TypedValues;

public class TypedArray implements AutoCloseable {
    private final Resources resources;
    private final ResourceTable.Value[] values;
    private final int[] resourceIds;

    TypedArray(Resources resources, ResourceTable.Value[] values, int[] resourceIds) {
        this.resources = resources;
        this.values = values;
        this.resourceIds = resourceIds;
    }

    TypedArray(Resources resources, int length) {
        this(resources, new ResourceTable.Value[length], new int[length]);
    }

    private ResourceTable.Value v(int index) {
        return index >= 0 && index < values.length ? values[index] : null;
    }

    private boolean isFile(ResourceTable.Value v) {
        return v.type == TypedValues.TYPE_STRING && v.string != null && v.string.startsWith("res/");
    }

    public int length() { return values.length; }
    public Resources getResources() { return resources; }
    public boolean hasValue(int index) { return v(index) != null; }
    public boolean hasValueOrEmpty(int index) { return v(index) != null; }
    public int getType(int index) { ResourceTable.Value v = v(index); return v == null ? android.util.TypedValue.TYPE_NULL : v.type; }

    public int getIndexCount() {
        int n = 0;
        for (ResourceTable.Value v : values) if (v != null) n++;
        return n;
    }

    public int getIndex(int at) {
        for (int i = 0, n = 0; i < values.length; i++) {
            if (values[i] != null && n++ == at) return i;
        }
        throw new IndexOutOfBoundsException(String.valueOf(at));
    }

    public boolean getValue(int index, android.util.TypedValue outValue) {
        ResourceTable.Value v = v(index);
        if (v == null) return false;
        outValue.type = v.type;
        outValue.data = v.data;
        outValue.string = v.string;
        outValue.resourceId = resourceIds[index];
        return true;
    }

    public android.util.TypedValue peekValue(int index) {
        android.util.TypedValue out = new android.util.TypedValue();
        return getValue(index, out) ? out : null;
    }

    public CharSequence getText(int index) {
        ResourceTable.Value v = v(index);
        if (v == null) return null;
        return v.type == TypedValues.TYPE_STRING ? v.string : TypedValues.coerceToString(v.type, v.data, v.string);
    }

    public String getString(int index) {
        CharSequence t = getText(index);
        return t == null ? null : t.toString();
    }

    public String getNonResourceString(int index) {
        ResourceTable.Value v = v(index);
        return v != null && v.type == TypedValues.TYPE_STRING && resourceIds[index] == 0 ? v.string : null;
    }

    public CharSequence[] getTextArray(int index) {
        return resourceIds[index] != 0 ? resources.getTextArray(resourceIds[index]) : null;
    }

    public boolean getBoolean(int index, boolean defValue) {
        ResourceTable.Value v = v(index);
        return v != null && TypedValues.isInt(v.type) ? v.data != 0 : defValue;
    }

    public int getInt(int index, int defValue) {
        ResourceTable.Value v = v(index);
        return v != null && TypedValues.isInt(v.type) ? v.data : defValue;
    }

    public int getInteger(int index, int defValue) {
        return getInt(index, defValue);
    }

    public float getFloat(int index, float defValue) {
        ResourceTable.Value v = v(index);
        if (v == null) return defValue;
        if (v.type == TypedValues.TYPE_FLOAT) return Float.intBitsToFloat(v.data);
        if (TypedValues.isInt(v.type)) return v.data;
        return defValue;
    }

    /** A colour, or a colour list's default colour, as Android's. */
    public int getColor(int index, int defValue) {
        ResourceTable.Value v = v(index);
        if (v == null) return defValue;
        if (TypedValues.isColor(v.type) || TypedValues.isInt(v.type)) return v.data;
        if (isFile(v) && resourceIds[index] != 0) return resources.getColorStateList(resourceIds[index], null).getDefaultColor();
        return defValue;
    }

    public ColorStateList getColorStateList(int index) {
        ResourceTable.Value v = v(index);
        if (v == null) return null;
        if (TypedValues.isColor(v.type)) return ColorStateList.valueOf(v.data);
        if (isFile(v) && resourceIds[index] != 0) return resources.getColorStateList(resourceIds[index], null);
        return null;
    }

    public float getDimension(int index, float defValue) {
        ResourceTable.Value v = v(index);
        return v != null && v.type == TypedValues.TYPE_DIMENSION ? TypedValues.complexToDimension(v.data, resources.getDisplayMetrics()) : defValue;
    }

    public int getDimensionPixelOffset(int index, int defValue) {
        ResourceTable.Value v = v(index);
        return v != null && v.type == TypedValues.TYPE_DIMENSION ? (int) TypedValues.complexToDimension(v.data, resources.getDisplayMetrics()) : defValue;
    }

    public int getDimensionPixelSize(int index, int defValue) {
        ResourceTable.Value v = v(index);
        return v != null && v.type == TypedValues.TYPE_DIMENSION ? TypedValues.complexToDimensionPixelSize(v.data, resources.getDisplayMetrics()) : defValue;
    }

    /** As getDimensionPixelSize, but MATCH_PARENT and WRAP_CONTENT (integers) are returned as they are. */
    public int getLayoutDimension(int index, int defValue) {
        ResourceTable.Value v = v(index);
        if (v == null) return defValue;
        if (TypedValues.isInt(v.type)) return v.data;
        return getDimensionPixelSize(index, defValue);
    }

    public int getLayoutDimension(int index, String name) {
        ResourceTable.Value v = v(index);
        if (v == null) throw new UnsupportedOperationException("Binary XML file: You must supply a " + name + " attribute.");
        return getLayoutDimension(index, 0);
    }

    public float getFraction(int index, int base, int pbase, float defValue) {
        ResourceTable.Value v = v(index);
        if (v == null || v.type != TypedValues.TYPE_FRACTION) return defValue;
        float f = TypedValues.complexToFloat(v.data);
        return (v.data & 0xf) == 0 ? f * base : f * pbase;
    }

    public int getResourceId(int index, int defValue) {
        ResourceTable.Value v = v(index);
        if (v == null) return defValue;
        return resourceIds[index] != 0 ? resourceIds[index] : v.type == TypedValues.TYPE_REFERENCE ? v.data : defValue;
    }

    public int getSourceResourceId(int index, int defValue) {
        return getResourceId(index, defValue);
    }

    public android.graphics.drawable.Drawable getDrawable(int index) {
        ResourceTable.Value v = v(index);
        if (v == null) return null;
        if (TypedValues.isColor(v.type)) return new android.graphics.drawable.ColorDrawable(v.data);
        return resourceIds[index] != 0 ? resources.getDrawable(resourceIds[index]) : null;
    }

    public android.graphics.Typeface getFont(int index) {
        return null;
    }

    public int getChangingConfigurations() { return 0; }
    public String getPositionDescription() { return "<internal>"; }
    public void recycle() {}
    @Override public void close() {}
}
