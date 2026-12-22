// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

/**
 * Android's Parcel, as a type only: the runtime does not marshal state between processes (see
 * Parcelable). Obtaining one works; reading or writing says it is not supported.
 */
public final class Parcel {
    private Parcel() {}

    public static Parcel obtain() {
        return new Parcel();
    }

    public void recycle() {}

    public int dataSize() {
        return 0;
    }

    public void writeInt(int val) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void writeLong(long val) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void writeFloat(float val) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void writeString(String val) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void writeBundle(Bundle val) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void writeParcelable(Parcelable p, int flags) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public int readInt() { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public long readLong() { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public float readFloat() { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public String readString() { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public Bundle readBundle() { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public Bundle readBundle(ClassLoader loader) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public <T extends Parcelable> T readParcelable(ClassLoader loader) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public int dataAvail() { return 0; }
    public void setDataPosition(int pos) {}
    public byte[] marshall() { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void unmarshall(byte[] data, int offset, int length) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void writeByte(byte val) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void writeDouble(double val) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void writeValue(Object v) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public void writeStringList(java.util.List<String> val) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public <T extends Parcelable> void writeTypedList(java.util.List<T> val) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public <T extends Parcelable> void writeTypedArray(T[] val, int flags) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public byte readByte() { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public double readDouble() { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public Object readValue(ClassLoader loader) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public java.util.ArrayList<String> createStringArrayList() { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public <T> T[] createTypedArray(Parcelable.Creator<T> c) { throw org.csweb.compat.Unsupported.of("Parcel"); }
    public <T> java.util.ArrayList<T> createTypedArrayList(Parcelable.Creator<T> c) { throw org.csweb.compat.Unsupported.of("Parcel"); }
}
