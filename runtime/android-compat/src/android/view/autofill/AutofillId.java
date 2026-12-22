// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.view.autofill.AutofillId): a view's id for autofill, with
// an optional virtual child id; equal when both ids are.
package android.view.autofill;

public final class AutofillId implements android.os.Parcelable {
    private static final int NO_VIRTUAL = -1;
    private static final java.util.concurrent.atomic.AtomicInteger NEXT = new java.util.concurrent.atomic.AtomicInteger(1073741824);

    private final int viewId;
    private final long virtualId;

    private AutofillId(int viewId, long virtualId) {
        this.viewId = viewId;
        this.virtualId = virtualId;
    }

    /** A new view's id, as View.getAutofillId makes one (not part of Android's API). */
    public static AutofillId cswebNext() {
        return new AutofillId(NEXT.getAndIncrement(), NO_VIRTUAL);
    }

    public static AutofillId create(android.view.View host, int virtualId) {
        return new AutofillId(host.getAutofillId().viewId, virtualId);
    }

    public boolean isVirtualInt() { return virtualId != NO_VIRTUAL; }
    public int getVirtualChildIntId() { return (int) virtualId; }
    public long getVirtualChildLongId() { return virtualId; }

    @Override public boolean equals(Object o) {
        return o instanceof AutofillId && ((AutofillId) o).viewId == viewId && ((AutofillId) o).virtualId == virtualId;
    }

    @Override public int hashCode() { return 31 * viewId + Long.hashCode(virtualId); }

    @Override public String toString() { return virtualId == NO_VIRTUAL ? String.valueOf(viewId) : viewId + ":" + virtualId; }

    @Override public int describeContents() { return 0; }

    @Override public void writeToParcel(android.os.Parcel dest, int flags) {
        throw org.csweb.compat.Unsupported.of("Parcel");
    }
}
