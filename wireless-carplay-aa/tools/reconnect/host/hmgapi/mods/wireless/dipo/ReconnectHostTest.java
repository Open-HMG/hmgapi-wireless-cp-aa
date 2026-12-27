package hmgapi.mods.wireless.dipo;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.phoneprojection.PPManager;
import android.phoneprojection.WLDeviceInfo;
import android.provider.Settings;

import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import hmgapi.hook.LoadedApp;
import hmgapi.hook.ModContext;
import hmgapi.hook.Notices;
import hmgapi.hook.Wifi;

/** ReconnectHost, PhoneProjection, Reconnect and Bridge together, all real: only the car is made up. */
public final class ReconnectHostTest {
    static final String IPHONE = "CP:01", PIXEL = "AA:01", ASK = "hmgapi.mods.wireless.RECONNECT_ASK", PRESS = "hmgapi.mods.wireless.RECONNECT",
            ACTION_AP = "android.net.wifi.WIFI_AP_STATE_CHANGED";
    static int fail, oks;

    static void check(String what, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + what);
        if (ok) oks++;
        else fail = 1;
    }

    static void eq(String what, Object want, Object got) {
        check(what + (want.equals(got) ? "" : " (wanted " + want + ", got " + got + ")"), want.equals(got));
    }

    /** a car that has just started: the hotspot is off, the phone connects for calls now */
    static final class Car extends Context {
        final Map<String, BroadcastReceiver> receivers = new HashMap<String, BroadcastReceiver>();
        final Map<String, String> permissions = new HashMap<String, String>();
        final WifiManager wifi = new WifiManager();
        final ModContext mod = new ModContext();
        final BridgeAgainTest.Btcm btcm = new BridgeAgainTest.Btcm();
        PPManager pp = new PPManager();

        Car(String phone, boolean bridge) {
            Handler.run(100000);
            Handler.clear();
            Bridge.sAddr = null;
            Bridge.sSession = Bridge.sUsb = Bridge.sCpClient = Bridge.sCpWireless = Bridge.sNoHotspot = false;
            Bridge.sAttachAt = 0;
            Bridge.sHotspot = true;
            Bridge.sBtcm = null;
            Bridge.context = this;
            Notices.told.clear();
            Settings.System.values.clear();
            Settings.System.values.put("androidauto_information", 1);
            start = Handler.now;
            btcm.phone = new BluetoothDevice(phone);
            pp.info = new WLDeviceInfo(phone);
            ReconnectHost.start(mod, new LoadedApp(this), bridge);
            mod.hooks.get("dipo.btcm.register_listener").run(btcm);
            if (bridge) Bridge.onBtcmReady(btcm);
        }

        @Override
        public Object getSystemService(String name) {
            return "wifi".equals(name) ? wifi : "phoneprojection".equals(name) ? pp : null;
        }

        public ContentResolver getContentResolver() {
            return new ContentResolver();
        }

        public Intent registerReceiver(BroadcastReceiver r, IntentFilter f, String permission, Handler h) {
            if (h == null) throw new AssertionError("on the main thread: " + f.actions);
            for (String a : f.actions) {
                receivers.put(a, r);
                permissions.put(a, permission);
            }
            return null;
        }

        void hotspot(int state, int mode) {
            wifi.state = state;
            wifi.mode = mode;
            receivers.get(ACTION_AP).onReceive(this, new Intent(ACTION_AP).putExtra("wifi_state", state));
        }

        Car on() {
            hotspot(12, 2);
            hotspot(13, 2);
            return this;
        }

        Car off() {
            hotspot(10, 2);
            hotspot(11, 2);
            return this;
        }

        Car run(double seconds) {
            Handler.run((long) (seconds * 1000));
            return this;
        }

        void carPlay(boolean up) {
            mod.hooks.get("dipo.carplay.session_" + (up ? "started" : "finalized")).run(null);
            if (up) Bridge.onCpSessionStarted(1);
            else Bridge.onCpSessionFinalized(0);
        }

        Car press() {
            receivers.get(PRESS).onReceive(this, new Intent(PRESS));
            return this;
        }

        /** what the popup gets: null when nothing answers */
        String popup() {
            last = null;
            receivers.get(ASK).onReceive(this, new Intent(ASK));
            Handler.run(1);
            if (last == null) return null;
            sent.remove(sent.size() - 1);
            Object text = last.extras.get("text");
            return last.to + " " + last.getAction().replaceAll(".*_", "") + ": " + text + (Boolean.TRUE.equals(last.extras.get("button")) ? " [Reconnect]" : "");
        }
    }

    static void homeWifi(String state) throws Exception {
        homeWifi(state, "");
    }

    static void homeWifi(String state, String more) throws Exception {
        FileWriter w = new FileWriter(ReconnectHost.HOME_WIFI);
        w.write("{\"state\": \"" + state + "\"" + more + "}");
        w.close();
    }

    static final String TO = "com.mobis.system ANSWER: ", BUTTON = " isn't running. Tap Reconnect if it doesn't start by itself. [Reconnect]",
            STOPPED = "Your phone is connected by Bluetooth, but ";

    public static void main(String[] a) throws Exception {
        ReconnectHost.HOME_WIFI = File.createTempFile("wifi", ".json");
        ReconnectHost.HOME_WIFI.deleteOnExit();
        if (a.length > 0) {
            Car c = new Car(PIXEL, true);
            homeWifi("up");
            eq("an HMG-API without takeForProjection: text only", TO + "The car is using your home Wi-Fi, so Android Auto can't connect now."
                    + " It reconnects when the car leaves home Wi-Fi.", c.popup());
            c.press();
            eq("...and so for a press", 1, Notices.told.size());
        } else {
            iphone();
            android();
            popupAndPress();
        }
        System.out.println(oks + " ok, " + (fail == 0 ? "0 failed" : "FAILED"));
        System.exit(fail);
    }

    static void iphone() {
        Wifi.on = true;
        Car c = new Car(IPHONE, true).run(19);
        eq("an iPhone, the hotspot asked for but not on yet: attached all the same", "[4:ATTACHED]", c.sent.toString());
        c.hotspot(13, 2);
        c.run(100);
        eq("...on 15 s after that: detached 5 s later, attached 3 s after", "[4:ATTACHED, 24:DETACHED, 27:ATTACHED]", c.sent.toString());
        eq("...the failure is said once", "[CarPlay didn't start. To try again, tap Phone Projection on the home screen.]", Notices.told.toString());

        c = new Car(IPHONE, true).run(6).on().run(9);
        eq("on 2 s after the attach: the iPhone gets its time", "[4:ATTACHED]", c.sent.toString());
        eq("...the popup says it's connecting", TO + "CarPlay is connecting. This can take a minute.", c.popup());
        c.carPlay(true);
        c.run(100);
        eq("...CarPlay comes up: nothing more", "[4:ATTACHED] []", c.sent + " " + Notices.told);
        c = new Car(IPHONE, true).run(6).on().run(20);
        eq("...it doesn't: one more, 12 s after the hotspot", "[4:ATTACHED, 18:DETACHED, 21:ATTACHED]", c.sent.toString());

        c = new Car(IPHONE, true).on().run(200);
        eq("on before the attach: left alone", "[4:ATTACHED] []", c.sent + " " + Notices.told);
        eq("...a stall has the button", TO + STOPPED + "CarPlay" + BUTTON, c.popup());
        c.press().run(10);
        eq("...a press opens a new data link", "[4:ATTACHED, 201:DETACHED, 205:ATTACHED] 1", c.sent + " " + c.btcm.closed);

        // home Wi-Fi takes over: the hotspot goes, CarPlay ends, and its own new attach 3 s later is as lost
        c = new Car(IPHONE, true).on().run(20);
        c.carPlay(true);
        c.run(20).off().run(1);
        Bridge.sSession = false;   // the iAP2 server's word that its Bluetooth session is over
        c.carPlay(false);
        c.sent.clear();
        c.run(59);
        eq("home Wi-Fi took the radio in the middle of CarPlay: attached with no hotspot", "[44:ATTACHED]", c.sent.toString());
        c.on().run(20);
        eq("...the hotspot is back: once more", "[44:ATTACHED, 105:DETACHED, 108:ATTACHED]", c.sent.toString());

        // a USB Wi-Fi adapter's hotspot, gone 10 s after each attach for 2.5 s (DiPO's USB reset)
        c = new Car(IPHONE, true);
        int seen = 0;
        for (int k = 0; k < 1200; k++) {
            c.run(0.5);
            int n = 0;
            for (String s : c.sent) if (s.endsWith(":ATTACHED")) n++;
            if (n == seen) continue;
            seen = n;
            c.on().run(10).off().run(2.5).on();
        }
        eq("a hotspot that each failed start takes away: 3 tries of ours in 10 minutes, one notice", "4 1", seen + " " + Notices.told.size());

        c = new Car(IPHONE, true).run(19);
        c.mod.on = false;
        c.on().run(100);
        eq("the mod is off: nothing", "[4:ATTACHED]", c.sent.toString());
        c = new Car(IPHONE, true).run(19);
        c.hotspot(13, 1);
        c.run(100);
        eq("a plain hotspot isn't the projection one", "[4:ATTACHED]", c.sent.toString());
        c = new Car(IPHONE, true);
        c.hotspot(13, 1);
        c.run(19).hotspot(13, 2);
        c.run(20);
        eq("...an attach over one is lost too", "[4:ATTACHED, 24:DETACHED, 27:ATTACHED]", c.sent.toString());
        c = new Car(IPHONE, true).run(19);
        c.receivers.get(ACTION_AP).sticky = true;
        c.on();
        c.receivers.get(ACTION_AP).sticky = false;
        c.run(100);
        eq("the broadcast kept from before we listened isn't news", "[4:ATTACHED]", c.sent.toString());
        c = new Car(IPHONE, false).on();
        eq("wireless CarPlay off in the settings: the car's own popup", TO + "null", c.popup());
        none(c);
    }

    static void android() {
        Car c = new Car(PIXEL, true);
        c.pp.ready = true;
        c.run(19).on().run(100);
        eq("an Android phone that asked before the hotspot was on: its ready once more, through Phone Projection", "[ready AA:01 1]", c.pp.calls.toString());
        eq("...the failure is said", "[Android Auto didn't start. To try again, tap Phone Projection on the home screen.]", Notices.told.toString());
        c = new Car(PIXEL, true).on().run(2);
        c.pp.ready = true;
        c.run(100);
        eq("one that asks 2 s after the hotspot came on: left alone", "[] []", c.pp.calls + " " + Notices.told);
        c.press();
        eq("...a press makes Bluetooth settings' own call", "[connect AA:01 null]", c.pp.calls.toString());
        c = new Car(PIXEL, true);
        c.pp.ready = true;
        c.pp.projecting = PIXEL;
        c.on().run(100).press();
        eq("Android Auto is up: nothing, not even for a press", "[] []", c.pp.calls + " " + Notices.told);
        eq("...the car's own popup", TO + "null", c.popup());
        c = new Car(PIXEL, true);
        c.pp.ready = true;
        c.carPlay(true);
        Bridge.sCpWireless = false;   // a wired session
        c.on().run(100).press();
        eq("a wired CarPlay session: the same", "[]", c.pp.calls.toString());

        c = new Car(PIXEL, true);
        c.pp.ready = true;
        c.pp.info.automatic = false;
        c.on().run(100);
        eq("the owner connects this phone by hand: no try", "[]", c.pp.calls.toString());
        c = new Car(PIXEL, true);
        c.pp.ready = true;
        Settings.System.values.put("phoneprojection_setting_enable_wireless", 0);
        c.on().run(100);
        eq("wireless projection off in the car's settings: no try", "[]", c.pp.calls.toString());
        c = new Car(PIXEL, false);
        c.pp.ready = true;
        c.mod.profile = 2;
        c.on().run(20);
        eq("driver 2, whose settings don't allow it: no try", "[] 2", c.pp.calls + " " + c.pp.user);
        Settings.System.values.put("androidauto_information_dr2", 1);
        c.off().on().run(20);
        eq("...they do, and with wireless CarPlay off: one", "[ready AA:01 1]", c.pp.calls.toString());
        none(c);

        // #91: whichever phone came first, the other gets its own try
        c = new Car(PIXEL, true);
        c.pp.ready = true;
        c.on().run(100).off();
        c.btcm.phone = new BluetoothDevice(IPHONE);
        Bridge.scheduleSppConnect(IPHONE);
        c.run(20).on();
        c.sent.clear();
        c.run(20);
        eq("#91: an iPhone after an Android phone", "[125:DETACHED, 128:ATTACHED]", c.sent.toString());
        c.off();
        c.btcm.phone = new BluetoothDevice(PIXEL);
        c.pp.calls.clear();
        c.run(100).on().run(20);
        eq("...and the Android phone after the iPhone", "[ready AA:01 1]", c.pp.calls.toString());
        none(c);
    }

    static void popupAndPress() throws Exception {
        Car c = new Car(PIXEL, true);
        c.pp.ready = true;
        c.on().run(20).off().on().run(200);
        eq("the popup's answer goes to its app only", TO + STOPPED + "Android Auto" + BUTTON, c.popup());
        eq("asking and pressing need the popup's permission", "android.permission.BLUETOOTH android.permission.BLUETOOTH",
                c.permissions.get(ASK) + " " + c.permissions.get(PRESS));
        c.mod.on = false;
        c.sent.clear();
        c.press().run(1);
        eq("the mod is off: no answer, no connect", "null 2", c.popup() + " " + c.pp.calls.size());
        c = new Car(PIXEL, true);
        c.pp = null;
        eq("a car without the Phone Projection manager: its own popup", TO + "null", c.popup());

        c = new Car(PIXEL, true);
        c.pp.ready = true;
        c.hotspot(13, 1);
        Wifi.asked = 0;
        c.press().run(3);
        eq("a press with a plain hotspot: the projection one is asked for", "1 []", Wifi.asked + " " + c.pp.calls);
        c.on().run(4);
        eq("...then the phone", "[connect AA:01 null]", c.pp.calls.toString());
        none(c);

        c = new Car(PIXEL, true);
        c.pp.ready = true;
        homeWifi("searching");
        eq("home Wi-Fi has the radio", TO + "The car is using your home Wi-Fi. Tap Reconnect to switch back and start Android Auto. [Reconnect]", c.popup());
        Wifi.take = "busy";
        Wifi.takes.clear();
        c.press().press();
        eq("...a double tap never means \"anyway\"", "[wireless-carplay-aa, wireless-carplay-aa]", Wifi.takes.toString());
        c.popup();
        c.press();
        eq("...a press after the popup said it's busy does", "wireless-carplay-aa anyway", Wifi.takes.get(2));
        Wifi.take = "switching";
        c = new Car(PIXEL, true);
        c.pp.ready = true;
        Wifi.asked = 0;
        c.press().run(5);
        eq("...switching: the hotspot isn't asked for while home Wi-Fi has the radio", 0, Wifi.asked);
        homeWifi("waiting");
        c.on().run(4);
        eq("...it's back: the phone", "[connect AA:01 null]", c.pp.calls.toString());
        Wifi.take = "held";
        homeWifi("up");
        check("home Wi-Fi's state is old news after a minute", ReconnectHost.HOME_WIFI.setLastModified(System.currentTimeMillis() - 61000));
        c = new Car(PIXEL, true);
        c.pp.ready = true;
        eq("...the plain popup then", TO + STOPPED + "Android Auto" + BUTTON, c.popup());
        none(c);

        // HMG-API's ap2 mode: home Wi-Fi is up or searching while the projection hotspot runs beside it
        for (String state : new String[] {"up", "searching"}) {
            homeWifi(state, ", \"rssi\": -50, \"freq\": 5180, \"beside\": true");
            c = new Car(PIXEL, true);
            c.pp.ready = true;
            eq("home Wi-Fi " + state + " beside the hotspot: the plain popup", TO + STOPPED + "Android Auto" + BUTTON, c.popup());
            Wifi.asked = 0;
            c.press().run(3);
            eq("...a press with the hotspot off asks for it", "1 []", Wifi.asked + " " + c.pp.calls);
            c.on().run(4);
            eq("...then the phone", "[connect AA:01 null]", c.pp.calls.toString());
            none(c);
        }
        homeWifi("up", ", \"beside\": false");
        eq("beside false: home Wi-Fi has the radio", true, new Car(PIXEL, true).popup().contains("home Wi-Fi"));
    }

    static void none(Car c) {
        eq("no errors", "[] []", c.mod.errors + " " + Dipo.errors);
    }
}
