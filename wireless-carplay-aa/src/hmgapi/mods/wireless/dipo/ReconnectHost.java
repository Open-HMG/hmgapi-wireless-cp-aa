package hmgapi.mods.wireless.dipo;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import com.broadcom.bt.hfdevice.hfbtcm.HfDeviceBTCMManager;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import hmgapi.hook.LoadedApp;
import hmgapi.hook.MethodHook;
import hmgapi.hook.ModContext;
import hmgapi.hook.Notices;
import hmgapi.hook.Wifi;

/**
 * Reconnect's Android side, in DiPO for both phones: DiPO always runs, as the system user, and
 * can reach the hotspot, the Bluetooth manager, Phone Projection's manager and the CarPlay
 * bridge; the popup's own app can't. Everything runs on one thread of its own, since a call
 * into the Bluetooth manager can take 12 s while it looks for phones that aren't there.
 *
 * The popup (popup.ReconnectPopup, in com.mobis.system) asks with ASK and gets ANSWER back; its
 * button sends PRESS. Plain broadcasts, not an ordered one with a result: Android would count
 * our wait for the Bluetooth manager against DiPO.
 */
final class ReconnectHost implements Reconnect.Host {
    /** the same words in popup.ReconnectPopup (an app part can't refer to another part's classes) */
    static final String ASK = "hmgapi.mods.wireless.RECONNECT_ASK", ANSWER = "hmgapi.mods.wireless.RECONNECT_ANSWER",
            PRESS = "hmgapi.mods.wireless.RECONNECT", TEXT = "text", BUTTON = "button";
    static final String POPUP_APP = "com.mobis.system";
    /** ASK and PRESS only from an app that holds this (the popup's does) */
    static final String FROM_POPUP = "android.permission.BLUETOOTH";

    private static final String WHO = "wireless-carplay-aa";
    private static final String AP_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED", AP_STATE = "wifi_state";
    private static final int AP_DISABLING = 10, AP_ENABLING = 12, AP_ENABLED = 13, MODE_PROJECTION = 2;
    /** home Wi-Fi's state, from HMG-API's keeper: rewritten at least every 20 s, old news after 60 s (not final: the host test has its own) */
    static File HOME_WIFI = new File("/data/hmgapi/public/wifi.json");
    private static final long HOME_FRESH_MS = 60000;
    /** the car's word on calls over Bluetooth: STATUS 0 is none, but one put on hold in the car has STATUS 0 and HOLD 1; its end comes as HOLDING 0 */
    private static final String CALL = "com.broadcom.bt.hfdevice.profile.action.MOBIS_BT_CALL_STATUS", CALL_STATUS = "STATUS", CALL_HOLD = "HOLD",
            HOLD = "com.broadcom.bt.hfdevice.profile.action.MOBIS_BT_HOLD_CALL", HOLDING = "HOLDING";
    /** Bluetooth again (relink): looked at every second; this long to disconnect, this long to connect, each asked for every 5 s */
    private static final long RELINK_LOOK_MS = 1000, RELINK_OFF_MS = 15000, RELINK_ON_MS = 45000, RELINK_ASK_MS = 5000;

    private final ModContext mod;
    private final Context context;
    private final Handler handler;
    private final PhoneProjection projection;
    private final boolean carPlay;
    private final Method take;
    private final Reconnect logic = new Reconnect(this);
    private volatile HfDeviceBTCMManager btcm;
    /** any CarPlay session DiPO has, a wired one included (the bridge may be off and not know) */
    private volatile boolean carPlayUp;
    private volatile boolean calling, held;
    private boolean relinking;

    /** Dipo.start, with the setting on */
    static void start(ModContext mod, LoadedApp app, boolean bridge) {
        try {
            if (app.context == null) throw new IllegalStateException("DiPO has no context yet");
            new ReconnectHost(mod, app, bridge).listen(app.classLoader);
        } catch (Throwable t) {
            mod.error("reconnect: off", t);
        }
    }

    private ReconnectHost(ModContext mod, LoadedApp app, boolean bridge) {
        this.mod = mod;
        context = app.context;
        carPlay = bridge;
        HandlerThread t = new HandlerThread("hmgapi-reconnect");
        t.start();
        handler = new Handler(t.getLooper());
        projection = new PhoneProjection(context);
        take = takeMethod();
    }

    /** Wifi.takeForProjection(String, boolean): newer than the SDK this mod builds with, and than some 2.0 betas */
    private static Method takeMethod() {
        try {
            return Wifi.class.getMethod("takeForProjection", String.class, boolean.class);
        } catch (Throwable t) {
            return null;
        }
    }

    private void listen(ClassLoader cl) {
        // next to the bridge's own hooks on these points: with the bridge off they're the only ones
        mod.hook(cl, "dipo.btcm.register_listener", new MethodHook() {
            @Override
            protected void afterHookedMethod(Param p) {
                btcm = (HfDeviceBTCMManager) p.thisObject;
            }
        });
        mod.hook(cl, "dipo.carplay.session_started", new MethodHook() {
            @Override
            protected void beforeHookedMethod(Param p) {
                carPlayUp = true;
            }
        });
        mod.hook(cl, "dipo.carplay.session_finalized", new MethodHook() {
            @Override
            protected void beforeHookedMethod(Param p) {
                carPlayUp = false;
            }
        });
        Bridge.hotspot(hotspot() == Reconnect.ON);   // no broadcast is kept from before the hotspot's first start
        context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                boolean up = i.getIntExtra(AP_STATE, -1) == AP_ENABLED && mode() == MODE_PROJECTION;
                Bridge.hotspot(up);
                if (isInitialStickyBroadcast()) {
                    logic.hotspotWas(up);
                    return;
                }
                if (mod.enabled()) logic.hotspot(up);
                else logic.hotspotWas(up);
            }
        }, new IntentFilter(AP_CHANGED), null, handler);
        IntentFilter calls = new IntentFilter(CALL);
        calls.addAction(HOLD);
        context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                if (CALL.equals(i.getAction())) {
                    calling = i.getIntExtra(CALL_STATUS, 0) != 0;
                    if (i.getIntExtra(CALL_HOLD, 0) == 1) held = true;   // 0 may be about the other call: only HOLDING ends it
                } else {
                    held = i.getIntExtra(HOLDING, 0) == 1;
                }
            }
        }, calls, null, handler);
        final Runnable answer = new Runnable() {
            @Override
            public void run() {
                answer();
            }
        };
        IntentFilter f = new IntentFilter(ASK);
        f.addAction(PRESS);
        context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                if (!mod.enabled()) return;
                if (PRESS.equals(i.getAction())) {
                    try {
                        logic.press();
                    } catch (Throwable t) {
                        mod.error("reconnect: press", t);
                    }
                    return;
                }
                handler.removeCallbacks(answer);   // asks that queued up while we waited get one answer
                handler.post(answer);
            }
        }, f, FROM_POPUP, handler);
        mod.log("reconnect: on (" + (carPlay ? "Android Auto and CarPlay" : "Android Auto; wireless CarPlay is off")
                + (take != null ? ")" : "; this HMG-API can't switch back from home Wi-Fi)"));
    }

    private void answer() {
        try {
            Reconnect.Answer a = logic.answer();
            Intent i = new Intent(ANSWER);
            i.setPackage(POPUP_APP);
            i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND | Intent.FLAG_RECEIVER_REGISTERED_ONLY);
            if (a != null) {
                i.putExtra(TEXT, a.text);
                i.putExtra(BUTTON, a.button);
            }
            context.sendBroadcast(i);
        } catch (Throwable t) {
            mod.error("reconnect: the popup's answer", t);
        }
    }

    @Override
    public long now() {
        return SystemClock.uptimeMillis();   // the handler's own clock: it stands still while the car sleeps
    }

    @Override
    public void schedule(final Runnable r, long delayMs) {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    r.run();
                } catch (Throwable t) {
                    mod.error("reconnect", t);
                }
            }
        }, delayMs);
    }

    @Override
    public Reconnect.Phone phone() {
        HfDeviceBTCMManager m = btcm;
        if (m == null) return null;
        try {
            BluetoothDevice d = m.IbtcmGetHfpConnectedDevice();
            if (d == null) {
                calling = held = false;   // no call without a phone
                return null;
            }
            String addr = d.getAddress();
            if (Bridge.isApple(d)) {
                Reconnect.Phone p = new Reconnect.Phone(addr, Reconnect.CARPLAY);
                p.known = p.ready = carPlay && Bridge.enabled();
                if (!p.known) return p;
                p.linkUp = m.IbtcmIsSppConnectedDevice(addr);
                p.refused = p.wanted = Bridge.sNoHotspot;
                p.starting = p.linkUp && Bridge.starting();   // a first attach under way isn't ours to touch
                return p;
            }
            Reconnect.Phone p = new Reconnect.Phone(addr, Reconnect.ANDROID_AUTO);
            int user = user();
            Object info = projection.usable() ? projection.info(addr, user) : null;
            if (info == null || !projection.on(info, user)) return p;
            p.known = true;
            p.linkUp = m.IbtcmIsSppConnectedDevice(addr);
            p.ready = p.linkUp && projection.ready(addr);   // the car's "ready" outlives the link when the Android Auto app has died
            p.wanted = projection.automatic(info);
            p.calling = calling || held;
            p.voice = voice();
            return p;
        } catch (Throwable t) {
            mod.error("reconnect: the connected phone", t);
            return null;
        }
    }

    /** the car's hands-free sound is open; tells of a call too that began before we listened (DiPO started again in the middle of it) */
    private boolean voice() {
        Object a = context.getSystemService(Context.AUDIO_SERVICE);
        return a instanceof AudioManager && ((AudioManager) a).isBluetoothScoOn();
    }

    /** the driver profile Phone Projection keeps its phones by: 0 for the guest and for cars without profiles */
    private int user() {
        try {
            int p = (Integer) ModContext.class.getMethod("profile").invoke(mod);   // not in the SDK this mod builds with
            return p == 1 || p == 2 ? p : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    private Object wifi(String getter) {
        try {
            Object w = context.getSystemService(Context.WIFI_SERVICE);
            return WifiManager.class.getMethod(getter).invoke(w);   // hidden, as is the mode the car added
        } catch (Throwable t) {
            return null;
        }
    }

    private int mode() {
        Object m = wifi("getWifiApMode");
        return m instanceof Integer ? (Integer) m : -1;
    }

    @Override
    public int hotspot() {
        Object s = wifi("getWifiApState");
        int state = s instanceof Integer ? (Integer) s : -1;
        if (state == AP_ENABLED) return mode() == MODE_PROJECTION ? Reconnect.ON : Reconnect.OTHER;
        return state == AP_ENABLING || state == AP_DISABLING ? Reconnect.CHANGING : Reconnect.OFF;
    }

    @Override
    public boolean homeWifi() {
        try {
            if (!HOME_WIFI.isFile() || System.currentTimeMillis() - HOME_WIFI.lastModified() > HOME_FRESH_MS) return false;
            byte[] b = new byte[4096];
            int n;
            try (FileInputStream in = new FileInputStream(HOME_WIFI)) {
                n = in.read(b);
            }
            JSONObject j = new JSONObject(n > 0 ? new String(b, 0, n, "UTF-8") : "{}");
            if (j.optBoolean("beside")) return false;   // HMG-API's ap2 mode: the hotspot runs beside home Wi-Fi
            String s = j.optString("state");
            return "up".equals(s) || "searching".equals(s);
        } catch (Throwable t) {
            return false;   // projectionAp still says no when home Wi-Fi has the radio
        }
    }

    @Override
    public boolean canTake() {
        return take != null;
    }

    @Override
    public String take(boolean anyway) {
        try {
            return String.valueOf(take.invoke(null, WHO, anyway));
        } catch (Throwable t) {
            return "no: " + (t instanceof InvocationTargetException ? t.getCause() : t);
        }
    }

    @Override
    public boolean startHotspot() {
        return Wifi.projectionAp(context, WHO);
    }

    @Override
    public boolean session() {
        return carPlayUp || Bridge.sCpClient || Bridge.sCpWireless || Bridge.sUsb || projection.androidAuto();
    }

    @Override
    public Reconnect.Phone live() {
        if (Bridge.sUsb) return null;
        if (Bridge.sCpClient || Bridge.sCpWireless || carPlayUp) {
            String a = Bridge.sAddr != null ? Bridge.sAddr : Bridge.sLastBtId;
            return a == null ? null : new Reconnect.Phone(a, Reconnect.CARPLAY);
        }
        String a = projection.androidAutoPhone();
        if (a == null) return null;
        try {
            Object info = projection.info(a, user());
            return info == null || projection.wired(info) ? null : new Reconnect.Phone(a, Reconnect.ANDROID_AUTO);
        } catch (Throwable t) {
            mod.error("reconnect: wired or wireless", t);
            return null;
        }
    }

    /**
     * The phone's Bluetooth connection once more, as from Bluetooth settings: disconnect, wait until
     * it's gone, connect. The car then listens for the phone's data link again. Once begun it's
     * seen through whatever else happens, or the phone would stay disconnected. False: not begun.
     */
    private boolean relink(String addr) {
        HfDeviceBTCMManager m = btcm;
        String no = m == null ? "no Bluetooth manager yet" : relinking ? "it's doing that already" : calling || held ? "a call is on" : voice() ? "the hands-free sound is open" : session() ? "a phone projects" : null;
        if (no != null) {
            log("Bluetooth isn't disconnected: " + no);
            return false;
        }
        log("Bluetooth disconnects and connects again for " + addr);
        relinking = true;
        m.IbtcmDisconnect(addr);   // says false whatever came of it
        relinkLook(m, addr, now(), false, now());
        return true;
    }

    private void relinkLook(final HfDeviceBTCMManager m, final String addr, final long since, final boolean gone, final long asked) {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!relinkStep(m, addr, since, gone, asked)) relinking = false;
                } catch (Throwable t) {
                    relinking = false;
                    mod.error("reconnect: Bluetooth again", t);
                }
            }
        }, RELINK_LOOK_MS);
    }

    /** gone: it has disconnected; asked: when it was last asked to disconnect, then to connect (0: not yet); false: over, one way or the other */
    private boolean relinkStep(HfDeviceBTCMManager m, String addr, long since, boolean gone, long asked) {
        BluetoothDevice d = m.IbtcmGetHfpConnectedDevice();
        boolean here = d != null && addr.equals(d.getAddress());
        if (!gone && here) {
            if (now() - since >= RELINK_OFF_MS) {
                log("Bluetooth didn't disconnect: left as it is");
                return false;
            }
            // the car may have been busy. Asked or not, it's looked at until then: it may still disconnect, and then has to connect again
            if (now() - asked >= RELINK_ASK_MS && !calling && !held && !voice() && !session()) {
                m.IbtcmDisconnect(addr);
                asked = now();
            }
            relinkLook(m, addr, since, false, asked);
            return true;
        }
        if (!gone) {
            since = now();
            asked = 0;
        }
        if (here) {
            log("Bluetooth is connected again");
            return false;
        }
        if (d != null || now() - since >= RELINK_ON_MS) {
            log(d != null ? "another phone is on Bluetooth now" : "Bluetooth didn't connect again");
            return false;
        }
        if (gone && (asked == 0 || now() - asked >= RELINK_ASK_MS) && m.IbtcmConnect(addr)) asked = now();
        relinkLook(m, addr, since, true, asked);
        return true;
    }

    @Override
    public boolean connect(Reconnect.Phone p, int way) {
        if (!mod.enabled()) return false;
        try {
            boolean asked = true;
            switch (way) {
                case Reconnect.AA_READY:
                    asked = projection.readyAgain(projection.info(p.addr, user()));
                    break;
                case Reconnect.AA_CONNECT:
                    asked = projection.connect(p.addr);
                    break;
                case Reconnect.AA_FRESH:
                    asked = projection.fresh(projection.info(p.addr, user()));
                    break;
                case Reconnect.AA_AGAIN:
                    asked = projection.connectAgain(projection.info(p.addr, user()), p.addr);
                    break;
                case Reconnect.AA_RELINK:
                    return relink(p.addr);
                default:   // the bridge looks at the data link itself: down is dialled either way
                    Bridge.again(p.addr, way == Reconnect.CP_RELINK);
            }
            if (!asked) return false;   // said by PhoneProjection
            log(p.kind == Reconnect.ANDROID_AUTO ? "asked Phone Projection for " + p.addr + (way == Reconnect.AA_CONNECT ? " (connect)" : way == Reconnect.AA_AGAIN ? " (not connected, then connect)" : way == Reconnect.AA_FRESH ? " (from the start)" : " (ready again)")
                    : "asked the CarPlay bridge for " + p.addr);
            return true;
        } catch (Throwable t) {
            mod.error("reconnect: asking for " + p.addr, t instanceof InvocationTargetException ? t.getCause() : t);
            return false;
        }
    }

    @Override
    public void tell(String text) {
        if (!mod.enabled()) return;
        try {
            Notices.toast(context, text);
        } catch (Throwable t) {
            mod.error("reconnect: notice", t);
        }
    }

    @Override
    public void log(String m) {
        mod.log("reconnect: " + m);
    }
}
