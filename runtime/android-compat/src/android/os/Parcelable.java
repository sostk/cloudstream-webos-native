// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

/**
 * Android's Parcelable. AndroidX keeps state in Bundles of Parcelables (a fragment's saved state, an
 * activity result). The runtime never saves state across processes, so nothing is ever written to a
 * Parcel; the types exist for the classes that implement or name them.
 */
public interface Parcelable {
    int CONTENTS_FILE_DESCRIPTOR = 0x0001;
    int PARCELABLE_WRITE_RETURN_VALUE = 0x0001;

    int describeContents();

    void writeToParcel(Parcel dest, int flags);

    interface Creator<T> {
        T createFromParcel(Parcel source);

        T[] newArray(int size);
    }

    interface ClassLoaderCreator<T> extends Creator<T> {
        T createFromParcel(Parcel source, ClassLoader loader);
    }
}
