// SPDX-License-Identifier: GPL-3.0-or-later
// What plugins ask the activity manager for: how much memory the device has (StreamPlay picks how many
// sources it asks at a time from it). The numbers are the TV's own, from /proc/meminfo.
package android.app;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

public class ActivityManager {
    /** Package-private as on Android, where only Context.getSystemService makes one. */
    ActivityManager() {}

    private static final ActivityManager INSTANCE = new ActivityManager();

    /** For Context.getSystemService (not an Android method). */
    public static ActivityManager csweb() {
        return INSTANCE;
    }

    /** Android's fields, in bytes; all 0 when the system does not say. */
    public static class MemoryInfo {
        public long availMem;
        public long totalMem;
        public long threshold;
        public boolean lowMemory;

        public MemoryInfo() {}
    }

    public void getMemoryInfo(MemoryInfo outInfo) {
        try (Reader r = new InputStreamReader(new FileInputStream("/proc/meminfo"), StandardCharsets.US_ASCII)) {
            read(r, outInfo);
        } catch (IOException | SecurityException e) {
            outInfo.totalMem = outInfo.availMem = outInfo.threshold = 0;
            outInfo.lowMemory = false;
        }
    }

    /** Parses /proc/meminfo ("MemTotal:  2678508 kB"); lines it does not know or cannot read are skipped. */
    static void read(Reader meminfo, MemoryInfo out) throws IOException {
        long total = 0, available = 0;
        BufferedReader lines = new BufferedReader(meminfo);
        for (String line; (line = lines.readLine()) != null; ) {
            if (line.startsWith("MemTotal:")) total = bytes(line);
            else if (line.startsWith("MemAvailable:")) available = bytes(line);
        }
        out.totalMem = total;
        out.availMem = available;
        out.threshold = total / 16;
        out.lowMemory = total > 0 && available < out.threshold;
    }

    private static long bytes(String line) {
        String[] parts = line.trim().split("\\s+");
        try {
            return parts.length < 2 ? 0 : Long.parseLong(parts[1]) * 1024;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** The heap a plugin may use, in MB: the runtime's own limit. */
    public int getMemoryClass() {
        return (int) (Runtime.getRuntime().maxMemory() >> 20);
    }

    public int getLargeMemoryClass() {
        return getMemoryClass();
    }

    /** Android's rule: devices with about 1 GB or less. */
    public boolean isLowRamDevice() {
        MemoryInfo m = new MemoryInfo();
        getMemoryInfo(m);
        return m.totalMem > 0 && m.totalMem <= 1L << 30;
    }
}
