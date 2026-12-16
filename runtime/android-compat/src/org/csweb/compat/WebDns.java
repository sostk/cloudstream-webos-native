// SPDX-License-Identifier: GPL-3.0-or-later
package org.csweb.compat;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.List;

/**
 * How WebView pages look host names up: through the resolver the user chose for plugins (csloader's Network,
 * CloudStream's "DNS over HTTPS" setting), or the system's when none is chosen. On a phone the WebView
 * always uses the system's resolver.
 */
public final class WebDns {
    public interface Resolver {
        List<InetAddress> lookup(String host) throws Exception;
    }

    private static volatile Resolver resolver;

    private WebDns() {}

    /** null: the system's resolver. */
    public static void set(Resolver r) {
        resolver = r;
    }

    /** Comma-separated addresses (IPv4 ones when there are any), "system", or "none" when there is no such host. */
    public static String lookup(String host) {
        Resolver r = resolver;
        if (r == null) return "system";
        try {
            StringBuilder v4 = new StringBuilder(), v6 = new StringBuilder();
            for (InetAddress a : r.lookup(host)) {
                StringBuilder b = a instanceof Inet4Address ? v4 : v6;
                if (b.length() > 0) b.append(',');
                b.append(a instanceof Inet4Address ? a.getHostAddress() : "[" + a.getHostAddress() + "]");
            }
            return v4.length() > 0 ? v4.toString() : v6.length() > 0 ? v6.toString() : "none";
        } catch (Exception e) {
            return "none"; // never the system's answer instead: the user chose not to use it
        }
    }
}
