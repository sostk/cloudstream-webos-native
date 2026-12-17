// SPDX-License-Identifier: GPL-3.0-or-later
package org.csweb.compat;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Notices when a site answers a plugin with Cloudflare's check for a person, so that an operation which
 * finds nothing can say why. Nothing here tries to pass the check.
 *
 * Requests do not say which operation they are for: a check counts for the running operations only while
 * they are all the same provider's.
 */
public final class SiteChecks {
    public static final String MESSAGE = "This site asks for a Cloudflare check, which the TV cannot complete";

    private static final List<Operation> RUNNING = new ArrayList<>();

    private SiteChecks() {}

    /** A running operation of a provider; close it when it ends. */
    public static final class Operation implements AutoCloseable {
        private final String provider;
        private final Runnable onCheck;
        private boolean checked;

        private Operation(String provider, Runnable onCheck) {
            this.provider = provider;
            this.onCheck = onCheck;
            synchronized (RUNNING) {
                RUNNING.add(this);
            }
        }

        /** Whether a site asked for a check meanwhile. */
        public boolean checked() {
            synchronized (RUNNING) {
                return checked;
            }
        }

        @Override public void close() {
            synchronized (RUNNING) {
                RUNNING.remove(this);
            }
        }
    }

    /** onCheck runs once, when the first check is seen, on the thread that saw it. */
    public static Operation begin(String provider, Runnable onCheck) {
        return new Operation(provider, onCheck);
    }

    /** A request of a WebView's page: the check's own pages and scripts tell. */
    public static void requested(String url) {
        if (isCheck(url)) seen();
    }

    /** An HTTP response's cf-mitigated header (null: none). */
    public static void answered(String mitigated) {
        if ("challenge".equalsIgnoreCase(mitigated)) seen();
    }

    static boolean isCheck(String url) {
        try {
            URI u = new URI(url.replaceAll("[?#].*", ""));
            if ("challenges.cloudflare.com".equalsIgnoreCase(u.getHost())) return true;
            // Not /cdn-cgi/challenge-platform/scripts/: ordinary pages have those.
            String path = u.getPath();
            return path != null && path.startsWith("/cdn-cgi/challenge-platform/") && path.contains("/orchestrate/chl_");
        } catch (Exception e) {
            return false;
        }
    }

    private static void seen() {
        List<Operation> first = new ArrayList<>();
        synchronized (RUNNING) {
            for (Operation o : RUNNING) {
                if (!o.provider.equals(RUNNING.get(0).provider)) return;
            }
            for (Operation o : RUNNING) {
                if (!o.checked) first.add(o);
                o.checked = true;
            }
        }
        for (Operation o : first) o.onCheck.run();
    }
}
