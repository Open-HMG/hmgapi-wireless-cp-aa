package hmgapi.mods.wireless.dipo;

import android.content.ContentResolver;
import android.content.Context;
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
    /** "the phone is ready for wireless projection" */
    private static final int READY = 1;
    /** "the phone isn't projecting" (nor connecting) */
    private static final int DISCONNECTED = 4;

    private final Context context;
    private final HashSet<String> missing = new HashSet<String>();
    private Object manager;
    private boolean usable;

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
     * Android Auto is up, wired or wireless. The address stays when the Android Auto app dies in the
     * middle of a session: nothing is done then until its next session ends or the car restarts,
     * rather than risk touching one that runs.
     */
    boolean androidAuto() {
        return androidAutoPhone() != null;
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

    /** the phone's own "ready" once more: the car then goes through its own checks and the owner's choices again */
    void readyAgain(Object info) throws Exception {
        Object m = manager();
        m.getClass().getMethod("requestWLDeviceReadyStatusUpdate", Class.forName(INFO), int.class).invoke(m, info, READY);
    }

    /**
     * What Android Auto itself says of a phone whose data link has just come up: not connected,
     * then ready. It doesn't say so when the link came back while the old session was still being
     * given up, and Phone Projection then waits for ever: for the phone's ready, or for a
     * "connecting" that nobody works on.
     */
    void fresh(Object info) throws Exception {
        notConnected(info);
        readyAgain(info);
    }

    /** connect, for a "connecting" that nobody works on: Phone Projection ignores a connect until that is over */
    void connectAgain(Object info, String addr) throws Exception {
        notConnected(info);
        connect(addr);
    }

    private void notConnected(Object info) throws Exception {
        Object m = manager();
        m.getClass().getMethod("requestWLDeviceConnectStatusUpdate", Class.forName(INFO), int.class).invoke(m, info, DISCONNECTED);
    }

    /**
     * What Bluetooth settings calls when the owner connects a phone there. Only for a phone that is
     * ready: for another one the car closes its data link and doesn't listen for a new one.
     */
    void connect(String addr) throws Exception {
        Object m = manager();
        m.getClass().getMethod("sendConnectPPFromBT", String.class, String.class).invoke(m, addr, null);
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
        try {
            Method f = manager().getClass().getMethod(name, types);
            return f.invoke(manager, args);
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
