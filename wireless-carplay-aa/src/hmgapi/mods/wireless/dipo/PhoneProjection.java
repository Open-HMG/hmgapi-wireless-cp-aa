package hmgapi.mods.wireless.dipo;

import android.content.ContentResolver;
import android.content.Context;
import android.os.SystemClock;
import android.provider.Settings;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashSet;

/**
 * Phone Projection's framework manager (android.phoneprojection.PPManager), for Reconnect's
 * Android Auto half: what the car knows about a phone, whether it asked for projection, and the
 * calls that ask the car to connect it. By reflection: it's the car's own class, on the boot
 * class path. A method this build lacks is logged once, and Android Auto is then left alone.
 */
final class PhoneProjection {
    private static final String MANAGER = "android.phoneprojection.PPManager", INFO = "android.phoneprojection.WLDeviceInfo";
    /** the car's way to ask the Android Auto app about its session; DiPO's own code uses it too */
    private static final String ANDROID_AUTO = "com.hkmc.gpm.GpmManager";
    /** the manager's own constants, PHONEPROJECTION_DEVICE_READY and PHONEPROJECTION_CONNECT_STATE_DISCONNECTED: ready for wireless projection; not projecting, nor connecting */
    private static final int READY = 1, DISCONNECTED = 4;
    /** the Android Auto app has said "no session" this long, asked at least every LOOKED_MS: the address it left behind is old */
    static final long GONE_MS = 20000, LOOKED_MS = 10000;

    private final Context context;
    private final HashSet<String> missing = new HashSet<String>();
    private Object manager;
    private boolean usable;
    private Object app;
    /** the Android Auto app's word has been "a session" once while there was one: this build's can be trusted */
    private boolean told;
    /** since when, and when last, it said "no session" with an address still there (-1: it doesn't) */
    private long goneSince = -1, goneLast;
    private boolean gone;

    PhoneProjection(Context context) {
        this.context = context;
    }

    /** the calls Reconnect needs are all here */
    boolean usable() {
        if (usable) return true;
        try {
            Object m = manager();
            if (m == null) {
                once("no Phone Projection manager on this build", null);
                return false;
            }
            Class<?> c = m.getClass(), info = Class.forName(INFO);
            c.getMethod("getWLDeviceInfo", String.class, String.class, int.class);
            c.getMethod("isWLDeviceReadyState", String.class, String.class);
            c.getMethod("requestWLDeviceReadyStatusUpdate", info, int.class);
            c.getMethod("sendConnectPPFromBT", String.class, String.class);
            c.getMethod("getAAConnectedBTAddress");
            return usable = true;
        } catch (Throwable t) {
            once("this build's Phone Projection manager lacks a call", t);
            return false;
        }
    }

    /** the phone as the car stored it for wireless projection, or null when it never set it up */
    Object info(String addr, int user) {
        return call("getWLDeviceInfo", new Class<?>[] { String.class, String.class, int.class }, addr, null, user);
    }

    /** Android Auto runs over the cable with this phone, or did last */
    boolean wired(Object info) throws Exception {
        return Integer.valueOf(0).equals(info.getClass().getMethod("getWLTransferType").invoke(info));
    }

    /** its data link is up and it asked for projection */
    boolean ready(String addr) {
        return Boolean.TRUE.equals(call("isWLDeviceReadyState", new Class<?>[] { String.class, String.class }, addr, null));
    }

    /**
     * Android Auto is up, wired or wireless: the car has the address of its phone. That address stays
     * when the Android Auto app dies in the middle of a session, so the app is asked too. Only its
     * "no" for GONE_MS on end counts, and only where it has said "yes" before: anything less is a
     * session that runs, and isn't touched.
     */
    boolean androidAuto() {
        if (androidAutoPhone() == null) {
            goneSince = -1;
            return gone = false;
        }
        Boolean up = appConnected();
        if (up == null || up || !told) {
            if (up != null && up) told = true;
            goneSince = -1;
            gone = false;
            return true;
        }
        long now = SystemClock.uptimeMillis();
        if (goneSince < 0 || !gone && now - goneLast > LOOKED_MS) goneSince = now;
        goneLast = now;
        if (!gone && now - goneSince >= GONE_MS) {
            gone = true;
            Dipo.log("reconnect: the car still has a phone on Android Auto, but the Android Auto app has had no session for " + GONE_MS / 1000 + " s: taken as ended");
        }
        return !gone;
    }

    /** the Android Auto app has a session, wired or wireless; null: can't tell */
    private Boolean appConnected() {
        try {
            if (app == null) app = Class.forName(ANDROID_AUTO).getConstructor(Context.class).newInstance(context);
            return (Boolean) app.getClass().getMethod("isGpmConnected").invoke(app);
        } catch (Throwable t) {
            once("the Android Auto app can't be asked about its session", t);
            return null;
        }
    }

    /** the Bluetooth address of the phone Android Auto is up with, wired or wireless, or null */
    String androidAutoPhone() {
        if (!usable()) return null;
        Object a = call("getAAConnectedBTAddress", new Class<?>[0]);
        return a instanceof String && !((String) a).isEmpty() ? (String) a : null;
    }

    /**
     * The owner has Android Auto on, for this phone too (user: 0 guest or no profiles, 1, 2). With one
     * of these off the car starts nothing, whoever asks.
     */
    boolean on(Object info, int user) {
        String profile = user == 1 ? "_dr1" : user == 2 ? "_dr2" : "";
        ContentResolver r = context.getContentResolver();
        return yes(info, "getWLDOnOff")
                && Settings.System.getInt(r, "androidauto_information" + profile, 0) == 1
                && Settings.System.getInt(r, "phoneprojection_setting_enable_wireless" + profile, -1) != 0;
    }

    /** ...and the owner's settings connect this phone by themselves */
    boolean automatic(Object info) {
        return yes(info, "getWLDAutoConnection") && yes(info, "getWLDInitPopup");
    }

    /** the phone's own "ready" once more: the car then goes through its own checks and the owner's choices again; false, as below: not asked, this build lacks a call */
    boolean readyAgain(Object info) throws Exception {
        return send(info, null, ready());
    }

    /**
     * What Android Auto itself says of a phone whose data link has just come up: not connected,
     * then ready. It doesn't say so when the link came back while the old session was still being
     * given up, and Phone Projection then waits for ever: for the phone's ready, or for a
     * "connecting" that nobody works on. Both calls or neither.
     */
    boolean fresh(Object info) throws Exception {
        Method status = status(), ready = ready();
        return status != null && send(info, status, ready);
    }

    /** connect, for a "connecting" that nobody works on: Phone Projection ignores a connect until that is over */
    boolean connectAgain(Object info, String addr) throws Exception {
        Method status = status(), connect = connect();
        if (status == null || connect == null) return false;
        status.invoke(manager, info, DISCONNECTED);
        connect.invoke(manager, addr, null);
        return true;
    }

    /**
     * What Bluetooth settings calls when the owner connects a phone there. Only for a phone that is
     * ready: for another one the car closes its data link and doesn't listen for a new one.
     */
    boolean connect(String addr) throws Exception {
        Method connect = connect();
        if (connect == null) return false;
        connect.invoke(manager, addr, null);
        return true;
    }

    /** "not connected" where status is given, then "ready" */
    private boolean send(Object info, Method status, Method ready) throws Exception {
        if (ready == null) return false;
        if (status != null) status.invoke(manager, info, DISCONNECTED);
        ready.invoke(manager, info, READY);
        return true;
    }

    private Method status() throws Exception {
        return method("requestWLDeviceConnectStatusUpdate", Class.forName(INFO), int.class);
    }

    private Method ready() throws Exception {
        return method("requestWLDeviceReadyStatusUpdate", Class.forName(INFO), int.class);
    }

    private Method connect() {
        return method("sendConnectPPFromBT", String.class, String.class);
    }

    private Object manager() throws Exception {
        if (manager == null) {
            Object m = context.getSystemService("phoneprojection");
            if (m != null && MANAGER.equals(m.getClass().getName())) manager = m;
        }
        return manager;
    }

    private static boolean yes(Object info, String getter) {
        try {
            return Boolean.TRUE.equals(info.getClass().getMethod(getter).invoke(info));
        } catch (Throwable t) {
            return false;   // can't tell: no try without a press
        }
    }

    private Object call(String name, Class<?>[] types, Object... args) {
        Method f = method(name, types);
        try {
            return f == null ? null : f.invoke(manager, args);
        } catch (Throwable t) {
            once(name, t);
            return null;
        }
    }

    /** null: this build's manager hasn't got it, which is logged once */
    private Method method(String name, Class<?>... types) {
        try {
            return manager().getClass().getMethod(name, types);
        } catch (Throwable t) {
            once(name, t);
            return null;
        }
    }

    private synchronized void once(String what, Throwable t) {
        if (!missing.add(what)) return;
        if (t == null) Dipo.log("reconnect: " + what);
        else Dipo.error("reconnect: " + what, t instanceof InvocationTargetException ? t.getCause() : t);
    }
}
