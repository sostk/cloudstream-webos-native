// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public class WebStorage {
    private static final WebStorage INSTANCE = new WebStorage();

    WebStorage() {}

    public static WebStorage getInstance() { return INSTANCE; }

    public void deleteAllData() {}

    public void deleteOrigin(String origin) {}
}
