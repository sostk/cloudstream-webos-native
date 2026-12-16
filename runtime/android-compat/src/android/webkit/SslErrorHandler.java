// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

/** Never called: the engine refuses bad certificates by itself. */
public class SslErrorHandler extends android.os.Handler {
    SslErrorHandler() {
        super(android.os.Looper.getMainLooper());
    }

    public void proceed() {}

    public void cancel() {}
}
