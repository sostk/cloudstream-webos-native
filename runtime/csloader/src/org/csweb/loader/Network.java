// SPDX-License-Identifier: GPL-3.0-or-later
package org.csweb.loader;

import java.lang.reflect.Method;

/**
 * CloudStream's "DNS over HTTPS" setting (dns_key, SettingsGeneral) for the clients plugins use: as
 * CloudStream's initClient does when the setting changes, `app` (and `insecureApp`) get a client whose
 * resolver is the chosen DoH provider, built by CloudStream's own DohProviders.kt. Useful where an ISP
 * blocks a provider's site by DNS. The value is CloudStream's (dns_pref_values): 0 none (the system
 * resolver), 1 Google, 2 Cloudflare, 4 AdGuard, 5 DNS.WATCH, 6 Quad9, 7 DNS.SB, 8 Canadian Shield.
 *
 * OkHttp and nicehttp are on the runtime's class path (cloudstream.jar) but not on its compile class path,
 * so they are reached by reflection. Each client keeps its other settings (newBuilder); only the resolver
 * changes. Plugins that copied a client earlier keep its resolver, as on Android.
 */
final class Network {
    private Network() {}

    /** The DohProviders.kt function for a dns_key value; null for 0 (system resolver). */
    static String provider(int dns) {
        switch (dns) {
            case 0: return null;
            case 1: return "addGoogleDns";
            case 2: return "addCloudFlareDns";
            case 4: return "addAdGuardDns";
            case 5: return "addDNSWatchDns";
            case 6: return "addQuad9Dns";
            case 7: return "addDnsSbDns";
            case 8: return "addCanadianShieldDns";
            default: throw new IllegalArgumentException("unknown dns value " + dns + " (CloudStream's dns_pref_values)");
        }
    }

    /** Applies a dns_key value to app and insecureApp; returns how many clients changed. */
    static int apply(int dns) throws Exception {
        String add = provider(dns);
        Class<?> holder = Class.forName("com.lagradost.cloudstream3.MainActivityKt");
        Class<?> clientType = Class.forName("okhttp3.OkHttpClient");
        Class<?> builderType = Class.forName("okhttp3.OkHttpClient$Builder");
        Method doh = add == null ? null
                : Class.forName("com.lagradost.cloudstream3.network.DohProvidersKt").getMethod(add, builderType);
        Class<?> dnsType = Class.forName("okhttp3.Dns");
        int changed = 0;
        for (String getter : new String[]{"getApp", "getInsecureApp"}) {
            Object requests = holder.getMethod(getter).invoke(null);
            if (requests == null) continue;
            Object client = requests.getClass().getMethod("getBaseClient").invoke(requests);
            Object builder = clientType.getMethod("newBuilder").invoke(client);
            if (doh == null) {
                builderType.getMethod("dns", dnsType).invoke(builder, dnsType.getField("SYSTEM").get(null));
            } else {
                doh.invoke(null, builder);
            }
            Object built = builderType.getMethod("build").invoke(builder);
            requests.getClass().getMethod("setBaseClient", clientType).invoke(requests, built);
            changed++;
            if (getter.equals("getApp")) webViewsToo(doh == null ? null : clientType.getMethod("dns").invoke(built), dnsType);
        }
        return changed;
    }

    /** Plugins' requests report when the site answers with Cloudflare's check (SiteChecks); the answer stays as it is. */
    static void noticeChecks() throws Exception {
        Class<?> holder = Class.forName("com.lagradost.cloudstream3.MainActivityKt");
        Class<?> clientType = Class.forName("okhttp3.OkHttpClient");
        Class<?> builderType = Class.forName("okhttp3.OkHttpClient$Builder");
        Class<?> interceptorType = Class.forName("okhttp3.Interceptor");
        Class<?> chainType = Class.forName("okhttp3.Interceptor$Chain");
        Method request = chainType.getMethod("request");
        Method proceed = chainType.getMethod("proceed", Class.forName("okhttp3.Request"));
        Method header = Class.forName("okhttp3.Response").getMethod("header", String.class);
        Object interceptor = java.lang.reflect.Proxy.newProxyInstance(interceptorType.getClassLoader(), new Class<?>[]{interceptorType}, (self, m, args) -> {
            switch (m.getName()) {
                case "intercept": break;
                case "equals": return self == args[0];
                case "hashCode": return System.identityHashCode(self);
                default: return "SiteChecks";
            }
            Object response;
            try {
                response = proceed.invoke(args[0], request.invoke(args[0]));
            } catch (java.lang.reflect.InvocationTargetException e) {
                throw e.getCause();  // the plugin's own IOException
            }
            org.csweb.compat.SiteChecks.answered((String) header.invoke(response, "cf-mitigated"));
            return response;
        });
        for (String getter : new String[]{"getApp", "getInsecureApp"}) {
            Object requests = holder.getMethod(getter).invoke(null);
            if (requests == null) continue;
            Object builder = clientType.getMethod("newBuilder").invoke(requests.getClass().getMethod("getBaseClient").invoke(requests));
            builderType.getMethod("addInterceptor", interceptorType).invoke(builder, interceptor);
            requests.getClass().getMethod("setBaseClient", clientType).invoke(requests, builderType.getMethod("build").invoke(builder));
        }
    }

    /** WebView pages look names up with the same resolver; null: the system's. */
    private static void webViewsToo(Object dns, Class<?> dnsType) throws Exception {
        Method lookup = dnsType.getMethod("lookup", String.class);
        org.csweb.compat.WebDns.set(dns == null ? null : host -> {
            @SuppressWarnings("unchecked")
            java.util.List<java.net.InetAddress> found = (java.util.List<java.net.InetAddress>) lookup.invoke(dns, host);
            return found;
        });
    }
}
