package hmgapi.mods.wireless.dipo;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.phoneprojection.PPManager;
import android.phoneprojection.WLDeviceInfo;
import android.provider.Settings;

import com.hkmc.gpm.GpmManager;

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
        final AudioManager audio = new AudioManager();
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
            GpmManager.starts();
            Dipo.logs.clear();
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
            return "wifi".equals(name) ? wifi : "audio".equals(name) ? audio : "phoneprojection".equals(name) ? pp : null;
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

        /** another channel or interface: off and on again within milliseconds */
        Car moves() {
            hotspot(10, 2);
            hotspot(11, 2);
            run(0.005);
            hotspot(12, 2);
            run(0.005);
            hotspot(13, 2);
            return this;
        }

        Car run(double seconds) {
            Handler.run((long) (seconds * 1000));
            return this;
        }

        /** Android Auto is up, or its session is over: the app says so, and the address is there or cleared */
        void aa(boolean up) {
            GpmManager.session(up);
            pp.projecting = up ? PIXEL : "";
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
        if (a.length > 1) {
            lacks(a[1]);
        } else if (a.length > 0) {
            Car c = new Car(PIXEL, true);
            homeWifi("up");
            eq("an HMG-API without takeForProjection: text only", TO + "The car is using your home Wi-Fi, so Android Auto can't connect now."
                    + " It reconnects when the car leaves home Wi-Fi.", c.popup());
            c.press();
            eq("...and so for a press", 1, Notices.told.size());
        } else {
            iphone();
            android();
            hotspotMoves();
            movesTwice();
            appDies();
            appSaysNo();
            cable();
            relinking();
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
        c.btcm.link = c.pp.ready = true;
        c.run(19).on().run(100);
        eq("an Android phone that asked before the hotspot was on: its ready once more, through Phone Projection", "[ready AA:01 1]", c.pp.calls.toString());
        eq("...the failure is said", "[Android Auto didn't start. To try again, tap Phone Projection on the home screen.]", Notices.told.toString());
        c = new Car(PIXEL, true).on().run(2);
        c.btcm.link = c.pp.ready = true;
        c.run(100);
        eq("one that asks 2 s after the hotspot came on: left alone", "[] []", c.pp.calls + " " + Notices.told);
        c.press();
        eq("...a press makes Bluetooth settings' own call", "[connect AA:01 null]", c.pp.calls.toString());
        c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.aa(true);
        c.on().run(100).press();
        eq("Android Auto is up: nothing, not even for a press", "[] []", c.pp.calls + " " + Notices.told);
        eq("...the car's own popup", TO + "null", c.popup());
        c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.carPlay(true);
        Bridge.sCpWireless = false;   // a wired session
        c.on().run(100).press();
        eq("a wired CarPlay session: the same", "[]", c.pp.calls.toString());

        c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.pp.info.automatic = false;
        c.on().run(100);
        eq("the owner connects this phone by hand: no try", "[]", c.pp.calls.toString());
        c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        Settings.System.values.put("phoneprojection_setting_enable_wireless", 0);
        c.on().run(100);
        eq("wireless projection off in the car's settings: no try", "[]", c.pp.calls.toString());
        c = new Car(PIXEL, false);
        c.btcm.link = c.pp.ready = true;
        c.mod.profile = 2;
        c.on().run(20);
        eq("driver 2, whose settings don't allow it: no try", "[] 2", c.pp.calls + " " + c.pp.user);
        c.off();
        Settings.System.values.put("androidauto_information_dr2", 1);
        c.on().run(20);
        eq("...they do, and with wireless CarPlay off: one", "[ready AA:01 1]", c.pp.calls.toString());
        none(c);

        // #91: whichever phone came first, the other gets its own try
        c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.on().run(100).off();
        c.btcm.phone = new BluetoothDevice(IPHONE);
        c.btcm.link = false;   // the Android phone's
        Bridge.scheduleSppConnect(IPHONE);
        c.run(20).on();
        c.sent.clear();
        c.run(20);
        eq("#91: an iPhone after an Android phone", "[125:DETACHED, 128:ATTACHED]", c.sent.toString());
        c.off();
        c.btcm.phone = new BluetoothDevice(PIXEL);
        c.btcm.link = true;
        c.pp.calls.clear();
        c.run(100).on().run(20);
        eq("...and the Android phone after the iPhone", "[ready AA:01 1]", c.pp.calls.toString());
        none(c);
    }

    static final String FRESH = "status AA:01 4, ready AA:01 1", TRYING = "Android Auto is connecting. This can take a minute.",
            LOST = "Android Auto lost its link to your phone. ", AGAIN = "Tap Reconnect to connect Bluetooth again. Music stops for a moment. [Reconnect]",
            CALL = "com.broadcom.bt.hfdevice.profile.action.MOBIS_BT_CALL_STATUS", HOLD = "com.broadcom.bt.hfdevice.profile.action.MOBIS_BT_HOLD_CALL";

    /** Android Auto has been up for a while; its link drops and comes back while the old session isn't over */
    static Car running() {
        Car c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.on().run(3);
        c.aa(true);
        c.run(60);
        c.pp.ready = c.btcm.link = false;
        c.run(0.7);
        c.btcm.link = true;   // ...and the car never hears "ready" for it
        c.pp.calls.clear();
        return c;
    }

    /** what a US Ioniq 5 did on 28 December 2026 (its log's times), HMG-API moving the hotspot under Android Auto */
    static void hotspotMoves() throws Exception {
        homeWifi("up", ", \"beside\": true");
        // 11:22:44: the phone had asked before the hotspot was on
        Car c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.run(10).on().run(6);
        eq("11:22:44, the phone asked before the hotspot was on: its ready once more", "[ready AA:01 1]", c.pp.calls.toString());
        c.aa(true);
        c.run(100);
        eq("...it's up: nothing more", "1 []", c.pp.calls.size() + " " + Notices.told);

        // 11:23:25-11:23:34 and 11:42:25-11:42:31: the car's own new start came while the hotspot was off
        for (double[] t : new double[][] { { 2, 7 }, { 2.4, 4 } }) {
            String when = t[1] > 5 ? "11:23:25" : "11:42:25";
            c = running().off().run(t[0]);
            c.aa(false);
            c.run(t[1]).on().run(4);
            eq(when + ", the hotspot moves: nothing in the first 5 s", "[]", c.pp.calls.toString());
            eq("...the popup says it's connecting", TO + TRYING, c.popup());
            c.run(2);
            eq("...then Android Auto from the start", "[" + FRESH + "]", c.pp.calls.toString());
            c.aa(true);
            c.run(300);
            eq("...it's up: nothing more", "2 [] []", c.pp.calls.size() + " " + Notices.told + " " + c.btcm.bluetooth);
        }
        c = running().off().run(2.4);
        c.aa(false);
        c.run(4).on().run(300);
        eq("...it isn't: one try, one notice, Bluetooth left alone", "2 1 []", c.pp.calls.size() + " " + Notices.told.size() + " " + c.btcm.bluetooth);

        // 11:46:20-11:46:23: back within 3 s of the session's end, so the car's own new start had a hotspot
        c = running().off().run(2.8);
        c.aa(false);
        c.run(1.1).on().run(44);
        eq("11:46:23, the hotspot is back in time for the car's own start: that one gets its time", "[] " + TO + TRYING, c.pp.calls + " " + c.popup());
        // 11:47:11: the car gives up after 45 s, closes the data link and doesn't listen for another
        c.btcm.link = false;
        c.run(15);
        eq("11:47:11, it gave up and closed the link: nothing at once", "[] [] []", c.pp.calls + " " + c.btcm.bluetooth + " " + Notices.told);

        // the popup, as at 11:48:22-11:48:35, before anything happens by itself
        eq("the popup then: what a press does, and the button", TO + LOST + AGAIN, c.popup());
        c.press().run(9);
        eq("...a press: the phone may still open its link itself", "[]", c.btcm.bluetooth.toString());
        c.run(3);
        eq("...it doesn't: Bluetooth disconnects", "[disconnect AA:01]", c.btcm.bluetooth.toString());
        c.run(3);
        eq("...and connects once it's gone", "[disconnect AA:01, connect AA:01]", c.btcm.bluetooth.toString());
        c.run(4);
        c.btcm.link = c.pp.ready = true;   // the car listens again, the phone has called
        c.run(6);
        eq("...the link is back: asked for", "[connect AA:01 null]", c.pp.calls.toString());
        c.aa(true);
        c.run(100);
        eq("...it's up: the car's own popup, no more words", TO + "null 1 2", c.popup() + " " + Notices.told.size() + " " + c.btcm.bluetooth.size());
        none(c);

        // nobody presses: the same, by itself
        c = gaveUp().run(17);
        eq("it gave up, nobody presses: the phone gets 20 s to open its link itself", "[]", c.btcm.bluetooth.toString());
        c.run(13);
        eq("...then Bluetooth, once, and why the music stops", BLUETOOTH + " [Android Auto lost its link to your phone. Connecting Bluetooth again, music stops for a moment.]",
                c.btcm.bluetooth + " " + Notices.told);
        c.btcm.link = c.pp.ready = true;
        c.run(6);
        eq("...the phone asks for itself then: not asked as well", "[]", c.pp.calls.toString());
        c.aa(true);
        c.run(1000);
        eq("...it's up: nothing more", "2 1", c.btcm.bluetooth.size() + " " + Notices.told.size());
        none(c);
        calls();

        // the same popup with the data link up, as between 11:42:36 and 11:43:35
        c = new Car(PIXEL, true);
        c.on().run(1);
        c.btcm.link = true;
        c.run(20);
        eq("the link is up, the car has the phone as not ready: the button", TO + STOPPED + "Android Auto" + BUTTON, c.popup());
        c.press().run(15);
        eq("...a press never closes that link", "[" + FRESH + "] [] 0", c.pp.calls + " " + c.btcm.bluetooth + " " + c.btcm.closed);

        c = new Car(PIXEL, true);
        c.on().run(20);
        c.receivers.get(CALL).onReceive(c, new Intent(CALL).putExtra("STATUS", 1));
        eq("in a call: no button", TO + LOST + "After your call, tap Phone Projection, then Reconnect.", c.popup());
        c.press().run(60);
        eq("...and no press ends it", "[]", c.btcm.bluetooth.toString());
        c.receivers.get(CALL).onReceive(c, new Intent(CALL).putExtra("STATUS", 0));
        eq("...after it, the button", TO + LOST + AGAIN, c.popup());
        c.receivers.get(CALL).onReceive(c, new Intent(CALL).putExtra("STATUS", 0).putExtra("HOLD", 1));
        eq("a call on hold is a call: no button", TO + LOST + "After your call, tap Phone Projection, then Reconnect.", c.popup());
        c.press().run(60);
        eq("...and no press ends it", "[]", c.btcm.bluetooth.toString());
        if (c.receivers.get(HOLD) != null) c.receivers.get(HOLD).onReceive(c, new Intent(HOLD).putExtra("HOLDING", 0));
        eq("...it's over, which the car only says in its word on held calls: the button", TO + LOST + AGAIN, c.popup());

        // the phone is ready again, but the car's own new start came with the hotspot off: "connecting" for ever
        c = running().off().run(3.3);
        c.aa(false);
        c.btcm.link = c.pp.ready = true;
        c.run(3);
        c.pp.connecting = true;
        c.run(4);
        eq("the car hangs in \"connecting\" with the hotspot off: the button", TO + STOPPED + "Android Auto" + BUTTON, c.popup());
        c.press().run(3).on().run(4);
        eq("...a press: \"not connected\" first, then Bluetooth settings' own call", "[status AA:01 4, connect AA:01 null]", c.pp.calls.toString());
        c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.on().run(6);
        c.pp.connecting = true;
        c.run(2).off().run(5).on().run(6);
        eq("...it hangs after a try of ours: from the start", "[ready AA:01 1, " + FRESH + "]", c.pp.calls.toString());
        none(c);

        // Android Auto turned off by the owner: the car wouldn't start it, so no button, and a press drops no Bluetooth
        for (int k = 0; k < 6; k++) {
            c = new Car(PIXEL, true);
            if (k % 3 == 0) Settings.System.values.put("androidauto_information", 0);
            else if (k % 3 == 1) c.pp.info.on = false;
            else Settings.System.values.put("phoneprojection_setting_enable_wireless", 0);
            c.btcm.link = k > 2;
            c.on().run(20);
            String popup = c.popup();
            c.press().run(100);
            eq(new String[] { "Android Auto", "this phone's Android Auto", "wireless projection" }[k % 3] + " turned off, the link " + (k > 2 ? "up" : "down")
                    + ": the car's own popup, a press does nothing", TO + "null [] [] []", popup + " " + c.pp.calls + " " + c.btcm.bluetooth + " " + Notices.told);
        }

        // Bluetooth is slow, or the phone stays away
        c = new Car(PIXEL, true);
        c.btcm.takes = 100000;
        c.on().press().run(80);
        eq("Bluetooth doesn't disconnect: asked every 5 s for 15 s, not asked to connect", "[disconnect AA:01, disconnect AA:01, disconnect AA:01]", c.btcm.bluetooth.toString());
        c = new Car(PIXEL, true);
        c.btcm.takes = 100000;
        c.on().press().run(12);
        c.receivers.get(CALL).onReceive(c, new Intent(CALL).putExtra("STATUS", 2));
        c.run(68);
        eq("...a call comes in: not asked again", "[disconnect AA:01]", c.btcm.bluetooth.toString());

        c = running();
        c.pp.info.automatic = false;
        c.off().run(2.4);
        c.aa(false);
        c.run(4).on().run(300);
        eq("the owner connects this phone by hand: nothing by itself", "[] []", c.pp.calls + " " + Notices.told);
        c = running();
        Settings.System.values.put("phoneprojection_setting_enable_wireless", 0);
        c.off().run(2.4);
        c.aa(false);
        c.run(4).on().run(300);
        eq("wireless projection turned off: nothing by itself", "[] []", c.pp.calls + " " + Notices.told);
        c = running();
        c.pp.info.transfer = 0;
        c.off().run(4).on().run(20);
        c.aa(false);   // unplugged
        c.run(300);
        eq("Android Auto over the cable while the hotspot moves, unplugged later: nothing", "[] []", c.pp.calls + " " + Notices.told);
        c = running().off().run(4).on().run(300);
        eq("the session goes on through it all: not touched", "[] []", c.pp.calls + " " + Notices.told);
        none(c);
        homeWifi("waiting");
    }

    /** the car's own new start brought nothing: it has just closed the data link and doesn't listen for another */
    static Car gaveUp() {
        Car c = running().off().run(2.8);
        c.aa(false);
        c.run(1.1).on().run(47);
        c.btcm.link = false;
        return c;
    }

    static void call(Car c, int status, int hold) {
        c.receivers.get(CALL).onReceive(c, new Intent(CALL).putExtra("STATUS", status).putExtra("HOLD", hold));
    }

    static void holding(Car c, int on) {
        c.receivers.get(HOLD).onReceive(c, new Intent(HOLD).putExtra("HOLDING", on));
    }

    /** no Bluetooth by itself in a call, whatever kind, and a held one isn't forgotten */
    static void calls() {
        Car c = gaveUp();
        call(c, 1, 0);
        c.run(60);
        call(c, 2, 0);
        c.run(600);
        eq("a call comes in and goes on: Bluetooth stays", "[]", c.btcm.bluetooth.toString());
        call(c, 0, 0);
        c.run(9);
        eq("...it's over: not at once", "[]", c.btcm.bluetooth.toString());
        c.run(10);
        eq("...but soon", "disconnect AA:01", c.btcm.bluetooth.get(0));

        // three-way: one is on hold, the word on the other one says HOLD 0
        c = gaveUp();
        call(c, 2, 0);
        holding(c, 1);
        call(c, 2, 0);
        call(c, 0, 0);
        c.run(300);
        eq("three-way, one ends, the other is still on hold: Bluetooth stays", "[]", c.btcm.bluetooth.toString());
        c.press().run(60);
        eq("...for a press too", "[]", c.btcm.bluetooth.toString());
        c = gaveUp();
        call(c, 0, 1);
        call(c, 2, 0);
        call(c, 0, 0);
        c.run(300);
        eq("...the same when only a call's own word told of the hold", "[]", c.btcm.bluetooth.toString());
        holding(c, 0);
        c.run(20);
        eq("...it's over: Bluetooth", "disconnect AA:01", c.btcm.bluetooth.get(0));
        c = gaveUp();
        c.audio.sco = true;
        c.run(300);
        eq("a call from before we listened, known by its sound only: Bluetooth stays", "[]", c.btcm.bluetooth.toString());

        // it begins just as Bluetooth is to be disconnected
        c = new Car(PIXEL, true);
        c.on().press().run(9);
        final Car k = c;
        c.btcm.asked = new Runnable() {
            public void run() {
                call(k, 1, 0);
            }
        };
        c.run(3);
        eq("a call that begins while the phone is looked at: not touched", "[]", c.btcm.bluetooth.toString());
        none(c);

        // a new connection is under way already, and a press asks for another
        c = gaveUp();
        c.btcm.takes = 100000;
        while (c.btcm.bluetooth.isEmpty()) c.run(0.5);
        eq("(Bluetooth is slow to disconnect)", "[disconnect AA:01]", c.btcm.bluetooth.toString());
        c.moves().press().run(12);
        String log = c.mod.logs.toString();
        check("a press while Bluetooth is disconnecting already: refused, and the log doesn't say it disconnects again",
                log.contains("Bluetooth isn't disconnected: it's doing that already") && log.indexOf("Bluetooth disconnects") == log.lastIndexOf("Bluetooth disconnects"));
        eq("...the try is over at once, with its notice", "Android Auto didn't start. To try again, tap Phone Projection on the home screen.", Notices.told.get(Notices.told.size() - 1));
        check("...the button is still there", c.popup().endsWith("[Reconnect]"));
        none(c);
    }

    static final String BLUETOOTH = "[disconnect AA:01, connect AA:01]";

    /**
     * A US EV6 (firmware 260903, HMG-API's ap2 mode): the hotspot went from channel 36 to 6 and back
     * under Android Auto. The data link closed, the car stopped listening for it, and only Bluetooth
     * off and on helped. Then the same with the Android Auto app dying over it: the car goes on saying
     * that the phone projects, and may go on calling it ready, since only that app ever takes that back.
     */
    static void movesTwice() throws Exception {
        homeWifi("up", ", \"beside\": true");
        for (int k = 0; k < 3; k++) {
            String when = "36 to 6 to 36" + (k == 0 ? ": " : k == 1 ? ", the Android Auto app dies: " : ", it dies and the phone stays \"ready\": ");
            Car c = running().moves().run(1);
            c.btcm.link = false;   // closed, and the car doesn't listen for another
            c.pp.ready = k == 2;
            c.moves().run(1.8);
            if (k == 0) c.aa(false);
            else GpmManager.dies();
            c.run(5);
            if (k > 0) GpmManager.starts();
            c.run(43);
            eq(when + "the car's own new start comes first", "[] []", c.pp.calls + " " + c.btcm.bluetooth);
            c.run(60);
            eq(when + "...then Bluetooth once more, by itself", BLUETOOTH, c.btcm.bluetooth.toString());
            check(when + "...the log says why", c.mod.logs.toString().contains("the phone's data link is down: Bluetooth again (1 of 3)")
                    && Dipo.logs.toString().contains("has died") == k > 0);
            c.btcm.link = c.pp.ready = true;   // the car listens again, the phone has called
            c.run(5);
            c.aa(true);
            c.run(600);
            eq(when + "...it's up: once was enough", BLUETOOTH, c.btcm.bluetooth.toString());
            none(c);
        }
        homeWifi("waiting");
    }

    /** the Android Auto app dies some time after the hotspot moved, its address stays */
    static void appDies() throws Exception {
        homeWifi("up", ", \"beside\": true");
        for (int after : new int[] { 10, 45, 59 }) {
            Car c = running().moves().run(1);
            c.btcm.link = false;
            c.run(after - 1);
            GpmManager.dies();
            c.run(4);
            GpmManager.starts();
            c.run(100);
            eq("the app dies " + after + " s after the hotspot moved: Bluetooth once more, by itself", BLUETOOTH, c.btcm.bluetooth.toString());
            none(c);
        }
        Car c = running().moves().run(1);
        c.btcm.link = false;
        c.run(100);
        GpmManager.dies();
        eq("it dies long after: the button, at once", TO + LOST + AGAIN, c.popup());
        GpmManager.starts();
        eq("...and once it's back", TO + LOST + AGAIN, c.popup());
        c.press().run(20);
        eq("...a press works", BLUETOOTH, c.btcm.bluetooth.toString());
        c.btcm.link = c.pp.ready = true;
        c.run(3);
        c.aa(true);
        eq("...it's up: the car's own popup", TO + "null", c.popup());
        none(c);

        // ready is left from before, the link is down: a press gets what that needs
        c = new Car(PIXEL, true);
        c.pp.ready = true;
        c.on().run(20);
        eq("still \"ready\" with its data link down: the popup knows", TO + LOST + AGAIN, c.popup());
        c.press().run(20);
        eq("...and a press connects Bluetooth again", "[] " + BLUETOOTH, c.pp.calls + " " + c.btcm.bluetooth);
        none(c);
        homeWifi("waiting");
    }

    /** the app says "no session" while its session runs: no version answer from the phone in 25 s does that, and it stays so */
    static void appSaysNo() throws Exception {
        homeWifi("up", ", \"beside\": true");
        for (int k = 0; k < 2; k++) {
            Car c = running().moves().run(1);
            c.btcm.link = k == 1;
            c.run(24);
            GpmManager.saysNo();
            c.run(600);
            eq("the app says no while its session runs, the link " + (k == 0 ? "down" : "up") + ": not touched", "[] [] []", c.pp.calls + " " + c.btcm.bluetooth + " " + Notices.told);
            check("...the log says both", c.mod.logs.toString().contains("goes on") && Dipo.logs.toString().contains("says it has no session"));
            eq("...the car's own popup", TO + "null", c.popup());
            c.press().run(60);
            eq("...a press changes nothing", "[] []", c.pp.calls + " " + c.btcm.bluetooth);
            none(c);
        }
        Car c = running().moves().run(1);
        GpmManager.session(false);   // it counts none either, but it has the address and hasn't died
        c.run(600);
        eq("the app says no in every way: not touched", "[] []", c.pp.calls + " " + c.btcm.bluetooth);
        none(c);

        // the process that had the last session has died, and nobody asked during the next one
        c = running().moves().run(1);
        GpmManager.dies();
        c.run(4);
        GpmManager.starts();
        GpmManager.starting();
        eq("a new start hangs after the app has died: that's no session", TO + TRYING, c.popup());
        GpmManager.session(true);
        GpmManager.saysNo();
        c.run(600);
        eq("...a new session that says no from the start: not touched", "[] []", c.pp.calls + " " + c.btcm.bluetooth);
        none(c);

        c = running().moves().run(1);
        c.btcm.link = false;
        c.run(600);
        eq("a session that goes on with its data link down: not touched", "[] [] []", c.pp.calls + " " + c.btcm.bluetooth + " " + Notices.told);
        check("...the log says so", c.mod.logs.toString().contains("goes on"));
        c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.on().run(3);
        c.pp.projecting = PIXEL;   // a build whose app never says yes
        c.run(60);
        c.pp.ready = c.btcm.link = false;
        c.moves().run(5);
        GpmManager.dies();
        c.run(600);
        eq("...nor on a build where its word was never yes", "[] []", c.pp.calls + " " + c.btcm.bluetooth);
        c.press().run(60);
        eq("......and a press changes nothing there", "[]", c.btcm.bluetooth.toString());
        none(c);
        homeWifi("waiting");
    }

    /** Android Auto stays away, so the driver plugs the phone in: over the cable the address comes only when the phone asks to pair */
    static void cable() throws Exception {
        homeWifi("up", ", \"beside\": true");
        for (int k = 0; k < 2; k++) {
            Car c = gaveUp().run(3);
            c.btcm.link = k == 1;
            GpmManager.session(true);
            c.run(120);
            eq("the cable while we wait, no address yet, the link " + (k == 0 ? "down" : "up") + ": not touched", "[] [] []", c.pp.calls + " " + c.btcm.bluetooth + " " + Notices.told);
            eq("...the car's own popup", TO + "null", c.popup());
            c.press().run(30);
            eq("...a press changes nothing", "[] []", c.pp.calls + " " + c.btcm.bluetooth);
            c.pp.info.transfer = 0;
            c.aa(true);
            c.off().run(4).on().run(100);
            eq("...nor does the hotspot, once the address is there", "[] []", c.pp.calls + " " + c.btcm.bluetooth);
            c.aa(false);
            check("...unplugged: the button", c.popup().endsWith("[Reconnect]"));
            none(c);
        }
        Car c = gaveUp().run(3);
        GpmManager.session(true);
        c.off().run(100);
        eq("...the hotspot goes off at the same moment: nothing", "[] []", c.pp.calls + " " + c.btcm.bluetooth);
        none(c);
        homeWifi("waiting");
    }

    /** a session, or a call's sound, begins while the car hasn't disconnected Bluetooth yet */
    static void relinking() {
        for (int k = 0; k < 2; k++) {
            Car c = new Car(PIXEL, true);
            c.btcm.takes = 100000;
            c.on().press().run(13);
            eq("(asked to disconnect, the car was busy)", "[disconnect AA:01]", c.btcm.bluetooth.toString());
            if (k == 0) GpmManager.session(true);
            else c.audio.sco = true;
            c.run(30);
            eq((k == 0 ? "a session" : "the hands-free sound") + " begins before Bluetooth has disconnected: not asked again", "[disconnect AA:01]", c.btcm.bluetooth.toString());
            none(c);
        }
        Car c = new Car(PIXEL, true);
        c.btcm.takes = 6000;
        c.on().press().run(13);
        c.btcm.takes = 1000;   // from now on
        GpmManager.session(true);
        c.run(20);
        eq("...it disconnects after all: connected again, not left without Bluetooth", BLUETOOTH, c.btcm.bluetooth.toString());
        none(c);
        c = new Car(PIXEL, true);
        c.audio.sco = true;
        c.on().press().run(60);
        eq("a press while the hands-free sound is open: Bluetooth stays", "[]", c.btcm.bluetooth.toString());
        none(c);
    }

    /** PPManager without this call (test.sh renames it): a start that takes two calls makes both or neither */
    static void lacks(String call) throws Exception {
        final PPManager pp = new PPManager();
        final WLDeviceInfo pixel = new WLDeviceInfo(PIXEL);
        PhoneProjection p = new PhoneProjection(new Context() {
            @Override
            public Object getSystemService(String name) { return pp; }
        });
        boolean status = call.contains("ConnectStatus"), ready = call.contains("ReadyStatus");
        boolean fresh = p.fresh(pixel);
        eq("no " + call + ": from the start", status || ready ? "false []" : "true [" + FRESH + "]", fresh + " " + pp.calls);
        pp.calls.clear();
        boolean again = p.connectAgain(pixel, PIXEL);
        eq("...not connected, then connect", ready ? "true [status AA:01 4, connect AA:01 null]" : "false []", again + " " + pp.calls);
        p.fresh(pixel);
        p.connectAgain(pixel, PIXEL);
        eq("...said once", 1, Dipo.errors.size());
    }

    static void popupAndPress() throws Exception {
        Car c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.on().run(20).off().on().run(200);
        eq("the popup's answer goes to its app only", TO + STOPPED + "Android Auto" + BUTTON, c.popup());
        eq("asking and pressing need the popup's permission", "android.permission.BLUETOOTH android.permission.BLUETOOTH",
                c.permissions.get(ASK) + " " + c.permissions.get(PRESS));
        c.mod.on = false;
        c.sent.clear();
        c.press().run(1);
        eq("the mod is off: no answer, no connect", "null 3", c.popup() + " " + c.pp.calls.size());
        c = new Car(PIXEL, true);
        c.pp = null;
        eq("a car without the Phone Projection manager: its own popup", TO + "null", c.popup());

        c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
        c.hotspot(13, 1);
        Wifi.asked = 0;
        c.press().run(3);
        eq("a press with a plain hotspot: the projection one is asked for", "1 []", Wifi.asked + " " + c.pp.calls);
        c.on().run(4);
        eq("...then the phone", "[connect AA:01 null]", c.pp.calls.toString());
        none(c);

        c = new Car(PIXEL, true);
        c.btcm.link = c.pp.ready = true;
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
        c.btcm.link = c.pp.ready = true;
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
        c.btcm.link = c.pp.ready = true;
        eq("...the plain popup then", TO + STOPPED + "Android Auto" + BUTTON, c.popup());
        none(c);

        // HMG-API's ap2 mode: home Wi-Fi is up or searching while the projection hotspot runs beside it
        for (String state : new String[] {"up", "searching"}) {
            homeWifi(state, ", \"rssi\": -50, \"freq\": 5180, \"beside\": true");
            c = new Car(PIXEL, true);
            c.btcm.link = c.pp.ready = true;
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
