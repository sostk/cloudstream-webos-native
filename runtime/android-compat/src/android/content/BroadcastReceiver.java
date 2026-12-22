// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: no broadcasts reach the runtime (Context.registerReceiver delivers nothing).
package android.content;

public abstract class BroadcastReceiver {
    public BroadcastReceiver() {}

    public abstract void onReceive(Context context, Intent intent);
}
