// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

/** CloudStream 4.x plugins use com.lagradost.cloudstream3.CloudStreamApp (getContext/setKey/getKey), which
 *  extends Application: without this class every plugin touching it fails with NoClassDefFoundError.
 *  Activity lifecycle callbacks are told about the runtime's live activities (HeadlessActivities.createLive). */
public class Application extends android.content.ContextWrapper {
    public interface ActivityLifecycleCallbacks {
        void onActivityCreated(Activity activity, android.os.Bundle savedInstanceState);
        void onActivityStarted(Activity activity);
        void onActivityResumed(Activity activity);
        void onActivityPaused(Activity activity);
        void onActivityStopped(Activity activity);
        void onActivitySaveInstanceState(Activity activity, android.os.Bundle outState);
        void onActivityDestroyed(Activity activity);
        default void onActivityPreCreated(Activity activity, android.os.Bundle savedInstanceState) {}
        default void onActivityPostCreated(Activity activity, android.os.Bundle savedInstanceState) {}
        default void onActivityPreStarted(Activity activity) {}
        default void onActivityPostStarted(Activity activity) {}
        default void onActivityPreResumed(Activity activity) {}
        default void onActivityPostResumed(Activity activity) {}
        default void onActivityPrePaused(Activity activity) {}
        default void onActivityPostPaused(Activity activity) {}
        default void onActivityPreStopped(Activity activity) {}
        default void onActivityPostStopped(Activity activity) {}
        default void onActivityPreDestroyed(Activity activity) {}
        default void onActivityPostDestroyed(Activity activity) {}
    }

    private final java.util.List<ActivityLifecycleCallbacks> callbacks = new java.util.concurrent.CopyOnWriteArrayList<>();

    public Application() { super(null); }
    public void onCreate() {}
    public void onTerminate() {}
    public void onLowMemory() {}
    public void onTrimMemory(int level) {}

    public void registerActivityLifecycleCallbacks(ActivityLifecycleCallbacks callback) {
        callbacks.add(callback);
    }

    public void unregisterActivityLifecycleCallbacks(ActivityLifecycleCallbacks callback) {
        callbacks.remove(callback);
    }

    java.util.List<ActivityLifecycleCallbacks> lifecycleCallbacks() {
        return callbacks;
    }
}
