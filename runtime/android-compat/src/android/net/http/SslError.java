// SPDX-License-Identifier: GPL-3.0-or-later
package android.net.http;

public class SslError {
    private final String url;

    SslError(String url) { this.url = url; }

    public String getUrl() { return url; }
}
