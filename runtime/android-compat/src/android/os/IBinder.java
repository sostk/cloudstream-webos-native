// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: there is no binder IPC in the runtime. A window's token (View.getWindowToken) is a Binder,
// compared by identity.
package android.os;

public interface IBinder {
    boolean isBinderAlive();
}
