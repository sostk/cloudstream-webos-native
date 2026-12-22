// SPDX-License-Identifier: GPL-3.0-or-later
// Android's systrace markers. There is no tracer in the runtime, so sections are not recorded.
package android.os;

public final class Trace {
    private Trace() {}

    public static boolean isEnabled() { return false; }
    public static void beginSection(String sectionName) {}
    public static void endSection() {}
    public static void beginAsyncSection(String methodName, int cookie) {}
    public static void endAsyncSection(String methodName, int cookie) {}
    public static void setCounter(String counterName, long counterValue) {}
}
