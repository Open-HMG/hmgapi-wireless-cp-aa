package hmgapi.mods.wireless;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.Inet4Address;
import java.util.ArrayList;
import java.util.List;

import hmgapi.hook.LoadedApp;
import hmgapi.hook.ModContext;
import hmgapi.hook.Points;

/**
 * The hotspot's address in the Android Auto app (HKMC_GPM), which tells the phone where to
 * connect. The app looks its own address and MAC up once and keeps them for as long as it runs.
 * On a stock car they never change. HMG-API's second hotspot moves the projection hotspot to
 * an interface of its own, and to another address range when home Wi-Fi has the same one; from then
 * on the phone joins the hotspot, calls the old address, and the car says "phone not responding", at every try
 * until the app starts again.
 *
 * So each time the hotspot has come on, the app's lookup is done anew: a second object of its own
 * lookup class, made as the app makes the first one, and only put in the first one's place once it
 * has found an address and that address or MAC is another. Nothing of a running session is touched
 * (what the phone was told is long used), and a lookup that fails changes nothing: the app's own
 * throws when there is no address yet, so it's never left with an empty one.
 *
 * The lookup class has no name to go by; it's the type of the one field in WirelessExplorer that is
 * made from a WifiManager and keeps an Inet4Address. A build without one is left alone.
 */
final class HotspotAddress {
    static final String EXPLORER = "androidauto.WirelessExplorer";
    private static final String AP_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED", AP_STATE = "wifi_state";
    private static final int AP_ENABLED = 13;
    /** after "on": the address can come, or change once more, a moment later */
    static final long[] LOOK_MS = { 0, 500, 1500, 4000, 10000 };

    private final ModContext mod;
    private final Context app;
    private final ClassLoader cl;
    private final Handler main = new Handler(Looper.getMainLooper());
    private int look;
    private boolean logged;

    private final Runnable next = new Runnable() {
        @Override
        public void run() {
            if (mod.enabled()) {
                try {
                    refresh();
                } catch (Throwable t) {
                    if (!logged) mod.error("the hotspot's address for Android Auto stays as the app has it", t);
                    logged = true;
                }
            }
            if (++look < LOOK_MS.length) main.postDelayed(this, LOOK_MS[look] - LOOK_MS[look - 1]);
        }
    };

    /** Wireless.appLoaded, in the Android Auto app */
    static void start(ModContext mod, LoadedApp a) {
        if (a.context == null || !Points.has(EXPLORER)) {
            mod.log("the hotspot's address for Android Auto: left to the app on this build");
            return;
        }
        final HotspotAddress h = new HotspotAddress(mod, a);
        a.context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                h.main.removeCallbacks(h.next);
                if (i.getIntExtra(AP_STATE, -1) != AP_ENABLED) return;
                h.look = 0;
                h.next.run();
            }
        }, new IntentFilter(AP_CHANGED), null, h.main);
    }

    private HotspotAddress(ModContext mod, LoadedApp a) {
        this.mod = mod;
        app = a.context;
        cl = a.classLoader;
    }

    private void refresh() throws Exception {
        Class<?> c = Points.cls(cl, EXPLORER);
        Object explorer = null;
        Field own = null, place = null;
        for (Field f : c.getDeclaredFields()) {
            boolean isStatic = Modifier.isStatic(f.getModifiers());
            if (isStatic && f.getType() == c && explorer == null) {
                own = f;
                f.setAccessible(true);
                explorer = f.get(null);
            } else if (!isStatic && isLookup(f.getType())) {
                if (place != null) throw new IllegalStateException("two address lookups in " + c.getName());
                place = f;
            }
        }
        if (place == null) throw new IllegalStateException("no address lookup in " + c.getName());
        if (own == null) throw new IllegalStateException(c.getName() + " doesn't keep its one object");
        if (explorer == null) return;   // the app hasn't started its wireless side yet: its first lookup is still to come
        place.setAccessible(true);
        Object old = place.get(explorer);
        if (old == null || found(old).isEmpty()) return;   // nothing looked up yet, so nothing old
        Constructor<?> k = old.getClass().getDeclaredConstructor(WifiManager.class);
        k.setAccessible(true);
        Object fresh = k.newInstance(app.getSystemService(Context.WIFI_SERVICE));
        if (!lookUp(fresh) || found(fresh).equals(found(old))) return;
        place.set(explorer, fresh);
        mod.log("the hotspot has another address or interface: Android Auto tells the phone the new one");
    }

    private static boolean isLookup(Class<?> t) {
        if (t.isPrimitive() || t.isInterface() || t.getName().startsWith("android.") || t.getName().startsWith("java.")) return false;
        try {
            t.getDeclaredConstructor(WifiManager.class);
        } catch (NoSuchMethodException e) {
            return false;
        }
        for (Field f : t.getDeclaredFields()) if (f.getType() == Inet4Address.class) return true;
        return false;
    }

    /** its own getters (public, no arguments, a String) look the address and MAC up; false: there is none yet */
    private static boolean lookUp(Object o) throws Exception {
        for (Method m : o.getClass().getDeclaredMethods()) {
            if (!Modifier.isPublic(m.getModifiers()) || Modifier.isStatic(m.getModifiers()) || m.getReturnType() != String.class
                    || m.getParameterTypes().length != 0) continue;
            m.setAccessible(true);
            try {
                if (m.invoke(o) == null) return false;
            } catch (java.lang.reflect.InvocationTargetException e) {
                return false;
            }
        }
        return !found(o).isEmpty();
    }

    /** what it holds: the address, and the MAC as text; empty before its first lookup */
    private static List<Object> found(Object o) throws Exception {
        List<Object> l = new ArrayList<Object>();
        boolean address = false;
        for (Field f : o.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.getType() != Inet4Address.class && f.getType() != String.class) continue;
            f.setAccessible(true);
            Object v = f.get(o);
            l.add(v);
            if (v instanceof Inet4Address) address = true;
        }
        return address ? l : new ArrayList<Object>();
    }
}
