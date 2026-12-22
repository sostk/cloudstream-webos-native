// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class Binder implements IBinder {
    public Binder() {}

    public Binder(String descriptor) {}

    @Override
    public boolean isBinderAlive() {
        return true;
    }
}
