// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public abstract class WebResourceError {
    public abstract int getErrorCode();

    public abstract CharSequence getDescription();
}
