// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

/** Android's AbsSavedState: a view's saved state, chaining its superclass's. It never leaves the process. */
public abstract class AbsSavedState implements android.os.Parcelable {
    public static final AbsSavedState EMPTY_STATE = new AbsSavedState() {};

    private final android.os.Parcelable superState;

    private AbsSavedState() {
        superState = null;
    }

    protected AbsSavedState(android.os.Parcelable superState) {
        if (superState == null) throw new IllegalArgumentException("superState must not be null");
        this.superState = superState != EMPTY_STATE ? superState : null;
    }

    protected AbsSavedState(android.os.Parcel source) {
        this(source, null);
    }

    protected AbsSavedState(android.os.Parcel source, ClassLoader loader) {
        throw org.csweb.compat.Unsupported.of("Parcel");
    }

    public final android.os.Parcelable getSuperState() {
        return superState;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(android.os.Parcel dest, int flags) {
        throw org.csweb.compat.Unsupported.of("Parcel");
    }
}
