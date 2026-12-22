// SPDX-License-Identifier: GPL-3.0-or-later
package org.csweb.compat;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Activity objects for plugins whose load(Context) insists on an Activity type (CloudStream passes its
 * MainActivity there on Android). The instance is a genuine object of the requested class, e.g.
 * androidx.appcompat.app.AppCompatActivity, created without running its constructors (there is no
 * window, lifecycle or fragment host on webOS), with its base context attached. Context methods work
 * through the base context; the activity's own UI machinery is absent, so anything that tries to show
 * a screen fails, and Activity reports itself as finishing and destroyed so well-behaved UI code skips.
 * The exception is a FragmentActivity's fragment manager (attachFragmentHost), which lets settings
 * screens built as Material bottom sheets be shown through the dialog protocol.
 */
public final class HeadlessActivities {
    private HeadlessActivities() {}

    private static final ThreadLocal<Boolean> CONSTRUCTING = new ThreadLocal<>();

    /** Whether createLive is constructing an Activity (android.app.Activity() refuses otherwise). */
    public static boolean constructing() {
        return Boolean.TRUE.equals(CONSTRUCTING.get());
    }

    /**
     * An activity of `type` built by its own constructors and brought to RESUMED as Android brings
     * CloudStream's MainActivity there: saved state restored, fragment host attached, then the
     * activity's lifecycle and its fragments created, started and resumed. Its fragment manager then runs
     * transactions, so a DialogFragment's show() creates and shows its dialog (StreamPlay's settings,
     * issue #62). There is still no window: what is shown reaches the app through the dialog protocol.
     * The AppCompat delegate (themes, action bar, view inflation) is not started. Call on the main looper:
     * AndroidX's lifecycle and fragment code checks it, and their Handlers use it.
     */
    public static Activity createLive(Class<?> type, Context base, android.app.Application app) throws ReflectiveOperationException {
        if (!Activity.class.isAssignableFrom(type)) throw new IllegalArgumentException(type + " is not an Activity");
        Activity a;
        CONSTRUCTING.set(true);
        try {
            a = (Activity) type.getDeclaredConstructor().newInstance();
        } finally {
            CONSTRUCTING.remove();
        }
        Field mBase = ContextWrapper.class.getDeclaredField("mBase");
        mBase.setAccessible(true);
        mBase.set(a, base);
        set(Activity.class, a, "application", app);
        // Activity.attach sets the activity's theme before onCreate: CloudStream's MainActivity declares
        // none, so it is the application's (AppAssets.applicationTheme).
        int theme = AppAssets.applicationTheme();
        if (theme != 0) a.setTheme(theme);
        ClassLoader loader = type.getClassLoader();
        Object restore = fieldOfType(a, "androidx.savedstate.SavedStateRegistryController", loader);
        if (restore != null) restore.getClass().getMethod("performRestore", android.os.Bundle.class).invoke(restore, (Object) null);
        Class<?> fragmentActivity = Class.forName("androidx.fragment.app.FragmentActivity", false, loader);
        Object fragments = null;
        Object fragmentLifecycle = null;
        if (fragmentActivity.isInstance(a)) {
            Field f = fragmentActivity.getDeclaredField("mFragments");
            f.setAccessible(true);
            fragments = f.get(a);
            fragmentLifecycle = fieldOfType(a, "androidx.lifecycle.LifecycleRegistry", loader);
            Class<?> fragment = Class.forName("androidx.fragment.app.Fragment", false, loader);
            fragments.getClass().getMethod("attachHost", fragment).invoke(fragments, (Object) null);
        }
        Object lifecycle = a.getClass().getMethod("getLifecycle").invoke(a);
        Class<?> event = Class.forName("androidx.lifecycle.Lifecycle$Event", false, loader);
        String[][] steps = {{"ON_CREATE", "dispatchCreate", "dispatchActivityCreated"}, {"ON_START", "dispatchStart"}, {"ON_RESUME", "dispatchResume"}};
        String[] phases = {"created", "started", "resumed"};
        for (int s = 0; s < steps.length; s++) {
            String[] step = steps[s];
            a.cswebDispatchLifecycle(phases[s]);
            Object e = event.getMethod("valueOf", String.class).invoke(null, step[0]);
            Method handle = lifecycle.getClass().getMethod("handleLifecycleEvent", event);
            handle.invoke(lifecycle, e);
            if (fragmentLifecycle != null && fragmentLifecycle != lifecycle) handle.invoke(fragmentLifecycle, e);
            if (fragments != null) {
                for (int i = 1; i < step.length; i++) fragments.getClass().getMethod(step[i]).invoke(fragments);
            }
        }
        if (fragments != null) fragments.getClass().getMethod("execPendingActions").invoke(fragments);
        return a;
    }

    /** The value of the field of type `typeName` declared by a class of `o`'s (first found from the bottom). */
    private static Object fieldOfType(Object o, String typeName, ClassLoader loader) throws ReflectiveOperationException {
        Class<?> want = Class.forName(typeName, false, loader);
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getType() == want && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    return f.get(o);
                }
            }
        }
        return null;
    }


    public static Activity create(Class<?> type, Context base) throws ReflectiveOperationException {
        if (!Activity.class.isAssignableFrom(type)) throw new IllegalArgumentException(type + " is not an Activity");
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field f;
        try {
            f = unsafeClass.getDeclaredField("theUnsafe");
        } catch (NoSuchFieldException e) {
            f = unsafeClass.getDeclaredField("THE_ONE");  // Android's libcore name
        }
        f.setAccessible(true);
        Object unsafe = f.get(null);
        Method allocate = unsafeClass.getMethod("allocateInstance", Class.class);
        Activity a = (Activity) allocate.invoke(unsafe, type);
        Field mBase = ContextWrapper.class.getDeclaredField("mBase");
        mBase.setAccessible(true);
        mBase.set(a, base);
        attachFragmentHost(a, unsafe, allocate);
        return a;
    }

    /**
     * For a FragmentActivity (AppCompatActivity included): getSupportFragmentManager() returns
     * mFragments.getSupportFragmentManager(), the host callback's fragment manager. The constructor that
     * builds them did not run, so build the host here (also without its constructor, which needs a
     * Handler on a main Looper) holding a HeadlessFragmentManager. Activities of other types, or an APK
     * whose fragment classes differ, are left as they were.
     */
    private static void attachFragmentHost(Activity a, Object unsafe, Method allocate) {
        ClassLoader loader = a.getClass().getClassLoader();
        try {
            Class<?> fragmentActivity = Class.forName("androidx.fragment.app.FragmentActivity", false, loader);
            if (!fragmentActivity.isInstance(a)) return;
            Class<?> callbacks = Class.forName("androidx.fragment.app.FragmentActivity$HostCallbacks", false, loader);
            Class<?> hostCallback = Class.forName("androidx.fragment.app.FragmentHostCallback", false, loader);
            Class<?> controller = Class.forName("androidx.fragment.app.FragmentController", false, loader);
            Object host = allocate.invoke(unsafe, callbacks);
            set(hostCallback, host, "fragmentManager", new HeadlessFragmentManager(a));
            set(hostCallback, host, "context", a);
            set(hostCallback, host, "activity", a);
            set(callbacks, host, "this$0", a);
            Object fragments = controller.getMethod("createController", hostCallback).invoke(null, host);
            set(fragmentActivity, a, "mFragments", fragments);
        } catch (ReflectiveOperationException | LinkageError e) {
            System.err.println("csweb: no fragment host for " + a.getClass().getName() + ": " + e);
        }
    }

    /**
     * While `showing`, the activity is live as CloudStream's MainActivity is when a plugin opens its
     * settings: not finishing, not destroyed (StreamPlay's settings check isFinishing first).
     */
    public static void setShowing(Activity a, boolean showing) {
        try {
            set(Activity.class, a, "showing", showing);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Class<?> owner, Object target, String name, Object value) throws ReflectiveOperationException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
