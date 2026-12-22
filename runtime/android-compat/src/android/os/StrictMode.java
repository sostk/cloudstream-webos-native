// SPDX-License-Identifier: GPL-3.0-or-later
// No StrictMode policy is ever installed in the headless runtime, so, as on Android without a policy,
// these calls have no effect.
package android.os;

public final class StrictMode {
    private StrictMode() {}

    public static void noteSlowCall(String name) {}

    public static final class VmPolicy {
        public static final VmPolicy LAX = new VmPolicy();

        private VmPolicy() {}
    }

    public static final class ThreadPolicy {
        public static final ThreadPolicy LAX = new ThreadPolicy();

        private ThreadPolicy() {}
    }

    public static VmPolicy getVmPolicy() { return VmPolicy.LAX; }
    public static void setVmPolicy(VmPolicy policy) {}
    public static ThreadPolicy getThreadPolicy() { return ThreadPolicy.LAX; }
    public static void setThreadPolicy(ThreadPolicy policy) {}
    public static ThreadPolicy allowThreadDiskReads() { return ThreadPolicy.LAX; }
    public static ThreadPolicy allowThreadDiskWrites() { return ThreadPolicy.LAX; }
}
