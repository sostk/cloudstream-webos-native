// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/**
 * Android's colour spaces, as names: nothing is drawn, so no conversion is done. get() gives one instance
 * per name, as Android's does, because Compose maps them to its own colour spaces by comparing them.
 */
public abstract class ColorSpace {
    public enum Named {
        SRGB, LINEAR_SRGB, EXTENDED_SRGB, LINEAR_EXTENDED_SRGB, BT709, BT2020, DCI_P3, DISPLAY_P3, NTSC_1953,
        SMPTE_C, ADOBE_RGB, PRO_PHOTO_RGB, ACES, ACESCG, CIE_XYZ, CIE_LAB, BT2020_HLG, BT2020_PQ, OK_LAB
    }

    private static final ColorSpace[] NAMED = new ColorSpace[Named.values().length];

    private final String name;
    private final int id;

    ColorSpace(String name, int id) {
        this.name = name;
        this.id = id;
    }

    public static synchronized ColorSpace get(Named name) {
        int i = name.ordinal();
        if (NAMED[i] == null) {
            NAMED[i] = name == Named.CIE_XYZ || name == Named.CIE_LAB || name == Named.OK_LAB
                    ? new ColorSpace(name.name(), i) {} : new Rgb(name.name(), i);
        }
        return NAMED[i];
    }

    public String getName() {
        return name;
    }

    public int getId() {
        return id;
    }

    public boolean isSrgb() {
        return id == Named.SRGB.ordinal();
    }

    public float getMinValue(int component) {
        return 0f;
    }

    public float getMaxValue(int component) {
        return 1f;
    }

    @Override
    public String toString() {
        return name + " (id=" + id + ")";
    }

    public static class Rgb extends ColorSpace {
        public static class TransferParameters {
            public final double a, b, c, d, e, f, g;

            public TransferParameters(double a, double b, double c, double d, double g) {
                this(a, b, c, d, 0, 0, g);
            }

            public TransferParameters(double a, double b, double c, double d, double e, double f, double g) {
                this.a = a; this.b = b; this.c = c; this.d = d; this.e = e; this.f = f; this.g = g;
            }
        }

        private static final float[] SRGB_PRIMARIES = {0.640f, 0.330f, 0.300f, 0.600f, 0.150f, 0.060f};
        private static final float[] D65 = {0.31271f, 0.32902f};
        private final float[] primaries, whitePoint;
        private final TransferParameters transfer;
        private final java.util.function.DoubleUnaryOperator oetf, eotf;
        private final float min, max;

        Rgb(String name, int id) {
            super(name, id);
            primaries = SRGB_PRIMARIES;
            whitePoint = D65;
            transfer = new TransferParameters(1 / 1.055, 0.055 / 1.055, 1 / 12.92, 0.04045, 2.4);
            oetf = eotf = java.util.function.DoubleUnaryOperator.identity();
            min = 0;
            max = 1;
        }

        public Rgb(String name, float[] toXYZ, TransferParameters function) {
            this(name, SRGB_PRIMARIES, D65, function);
        }

        public Rgb(String name, float[] primaries, float[] whitePoint, TransferParameters function) {
            super(name, -1);
            this.primaries = primaries.clone();
            this.whitePoint = whitePoint.clone();
            transfer = function;
            oetf = eotf = java.util.function.DoubleUnaryOperator.identity();
            min = 0;
            max = 1;
        }

        public Rgb(String name, float[] primaries, float[] whitePoint, java.util.function.DoubleUnaryOperator oetf,
                   java.util.function.DoubleUnaryOperator eotf, float min, float max) {
            super(name, -1);
            this.primaries = primaries.clone();
            this.whitePoint = whitePoint.clone();
            transfer = null;
            this.oetf = oetf;
            this.eotf = eotf;
            this.min = min;
            this.max = max;
        }

        public float[] getPrimaries() { return primaries.clone(); }
        public float[] getWhitePoint() { return whitePoint.clone(); }
        public float[] getTransform() { return new float[] {1, 0, 0, 0, 1, 0, 0, 0, 1}; }
        public TransferParameters getTransferParameters() { return transfer; }
        public java.util.function.DoubleUnaryOperator getOetf() { return oetf; }
        public java.util.function.DoubleUnaryOperator getEotf() { return eotf; }
        @Override public float getMinValue(int component) { return min; }
        @Override public float getMaxValue(int component) { return max; }
    }
}
