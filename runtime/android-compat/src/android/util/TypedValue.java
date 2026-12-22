// SPDX-License-Identifier: GPL-3.0-or-later
// Dimension units, converted as Android converts them, with the TV plane's DisplayMetrics.
package android.util;

public class TypedValue {
    public static final int COMPLEX_UNIT_PX = 0, COMPLEX_UNIT_DIP = 1, COMPLEX_UNIT_SP = 2, COMPLEX_UNIT_PT = 3,
            COMPLEX_UNIT_IN = 4, COMPLEX_UNIT_MM = 5;

    public static final int TYPE_NULL = 0, TYPE_REFERENCE = 1, TYPE_ATTRIBUTE = 2, TYPE_STRING = 3, TYPE_FLOAT = 4,
            TYPE_DIMENSION = 5, TYPE_FRACTION = 6, TYPE_INT_DEC = 0x10, TYPE_INT_HEX = 0x11, TYPE_INT_BOOLEAN = 0x12,
            TYPE_INT_COLOR_ARGB8 = 0x1c, TYPE_INT_COLOR_RGB8 = 0x1d, TYPE_INT_COLOR_ARGB4 = 0x1e, TYPE_INT_COLOR_RGB4 = 0x1f,
            TYPE_FIRST_INT = 0x10, TYPE_LAST_INT = 0x1f, TYPE_FIRST_COLOR_INT = 0x1c, TYPE_LAST_COLOR_INT = 0x1f;

    /** What a resource lookup filled in. The runtime has no resource table (Resources), so lookups leave it empty. */
    public int type, data, assetCookie, resourceId, changingConfigurations, density;
    public CharSequence string;

    public float getFloat() { return Float.intBitsToFloat(data); }

    // The packed format of a dimension, as Android's: 24-bit mantissa, 2-bit radix, 4-bit unit.
    private static final float[] RADIX_MULTS = {1.0f / (1 << 8), 1.0f / (1 << 15), 1.0f / (1 << 23), 1.0f / (1 << 31)};

    public static float complexToFloat(int complex) {
        return (complex & 0xffffff00) * RADIX_MULTS[(complex >> 4) & 3];
    }

    public static float complexToDimension(int data, DisplayMetrics metrics) {
        return applyDimension(data & 0xf, complexToFloat(data), metrics);
    }

    public static int complexToDimensionPixelSize(int data, DisplayMetrics metrics) {
        float f = complexToDimension(data, metrics);
        int res = (int) (f >= 0 ? f + 0.5f : f - 0.5f);
        if (res != 0) return res;
        return f == 0 ? 0 : f > 0 ? 1 : -1;
    }

    public static int complexToDimensionPixelOffset(int data, DisplayMetrics metrics) {
        return (int) complexToDimension(data, metrics);
    }

    public static float applyDimension(int unit, float value, DisplayMetrics metrics) {
        switch (unit) {
            case COMPLEX_UNIT_PX: return value;
            case COMPLEX_UNIT_DIP: return value * metrics.density;
            case COMPLEX_UNIT_SP: return value * metrics.scaledDensity;
            case COMPLEX_UNIT_PT: return value * metrics.xdpi * (1.0f / 72);
            case COMPLEX_UNIT_IN: return value * metrics.xdpi;
            case COMPLEX_UNIT_MM: return value * metrics.xdpi * (1.0f / 25.4f);
            default: return 0;
        }
    }
}
