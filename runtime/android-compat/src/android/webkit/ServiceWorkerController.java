// SPDX-License-Identifier: GPL-3.0-or-later
// The engine has no service workers: pages are told so and load without them.
package android.webkit;

public class ServiceWorkerController {
    private static final ServiceWorkerController INSTANCE = new ServiceWorkerController();

    ServiceWorkerController() {}

    public static ServiceWorkerController getInstance() { return INSTANCE; }

    public void setServiceWorkerClient(ServiceWorkerClient client) {}
}
