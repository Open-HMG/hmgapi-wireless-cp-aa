package hmgapi.mods.wireless.dipo;

import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.os.Handler;

import com.broadcom.bt.hfdevice.hfbtcm.HfDeviceBTCMManager;
import com.broadcom.bt.hfdevice.hfbtcm.HfDeviceStatusListener;

import hmgapi.hook.Wifi;

/** Bridge.again and the marks Reconnect reads: the real Bridge, a fake Bluetooth manager and clock. */
public final class BridgeAgainTest {
    static int fail, oks;
    static final String PHONE = "CP:01";

    static void check(String what, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + what);
        if (ok) oks++;
        else fail = 1;
    }

    static void eq(String what, Object want, Object got) {
        check(what + (want.equals(got) ? "" : " (wanted " + want + ", got " + got + ")"), want.equals(got));
    }

    /** the car's Bluetooth manager: the data link opens and closes 1 s after it's asked to */
    static final class Btcm extends HfDeviceBTCMManager {
        BluetoothDevice phone = new BluetoothDevice(PHONE);
        final Handler later = new Handler(null);
        HfDeviceStatusListener listener;
        boolean link, closes = true, takesClose = true, lacksClose;
        /** how long the data link takes to close */
        long closing = 1000;
        int opened, closed;
        /** Bluetooth itself, "disconnect" and "connect"; how long each takes */
        final java.util.List<String> bluetooth = new java.util.ArrayList<String>();
        long takes = 3000;
        /** something that happens while the car is asked for its phone */
        Runnable asked;

        @Override
        public boolean IbtcmDisconnect(String a) {
            bluetooth.add("disconnect " + a);
            later.postDelayed(new Runnable() {
                public void run() {
                    phone = null;
                    link = false;
                }
            }, takes);
            return false;   // the car's own says so whatever came of it
        }

        @Override
        public boolean IbtcmConnect(final String a) {
            bluetooth.add("connect " + a);
            later.postDelayed(new Runnable() {
                public void run() {
                    phone = new BluetoothDevice(a);
                }
            }, takes);
            return true;
        }

        @Override
        public void registerHfDeviceStatusListener(HfDeviceStatusListener l) {
            listener = l;
        }

        @Override
        public BluetoothDevice IbtcmGetHfpConnectedDevice() {
            if (asked != null) asked.run();
            return phone;
        }

        @Override
        public boolean IbtcmIsSppConnectedDevice(String a) {
            return link;
        }

        @Override
        public boolean IbtcmSppConnect(String a) {
            opened++;
            link(true, 1000);
            return true;
        }

        @Override
        public boolean IbtcmSppDisconnect(String a) {
            if (lacksClose) throw new NoSuchMethodError("IbtcmSppDisconnect");
            closed++;
            if (closes) link(false, closing);
            return takesClose;
        }

        void link(final boolean up, long ms) {
            later.postDelayed(new Runnable() {
                public void run() {
                    link = up;
                    listener.onBTCMSppStatusChanged(phone, up ? Bridge.SPP_CONNECTED : Bridge.SPP_DISCONNECTED);
                }
            }, ms);
        }
    }

    static Btcm btcm;
    static Context context;

    /** an iPhone connected for calls: its data link 4 s later, attached at once */
    static void connected(boolean hotspot) {
        Handler.run(100000);
        Bridge.sAddr = null;
        Bridge.sSession = Bridge.sUsb = Bridge.sCpClient = Bridge.sCpWireless = Bridge.sNoHotspot = false;
        Wifi.on = true;   // asking for the hotspot goes well: it isn't on for that
        Bridge.hotspot(hotspot);
        Bridge.context = context = new Context();
        Bridge.onBtcmReady(btcm = new Btcm());
        Handler.run(20000);
        Bridge.hotspot(true);
        clear();
    }

    static void clear() {
        context.sent.clear();
        context.start = Handler.now;
        btcm.opened = btcm.closed = 0;
    }

    static String did() {
        return context.sent + " " + btcm.closed + "/" + btcm.opened;
    }

    public static void main(String[] a) {
        connected(true);
        check("an attach with the hotspot on isn't marked", !Bridge.sNoHotspot && !Bridge.starting());
        Handler.run(100000);
        Wifi.on = false;
        Bridge.sSession = false;
        Bridge.onSppUp(PHONE);
        Handler.run(1);
        check("one that HMG-API gave no hotspot (home Wi-Fi) is", Bridge.sNoHotspot);
        connected(false);
        check("so is one with the hotspot asked for but not on yet", Bridge.sNoHotspot);
        Bridge.again(PHONE, false);
        Handler.run(2000);
        eq("again: detached", "[0:DETACHED] 0/0", did());
        Handler.run(2000);
        eq("...attached 3 s later over the open link", "[0:DETACHED, 3:ATTACHED] 0/0", did());
        check("...no longer marked, and it's starting", !Bridge.sNoHotspot && Bridge.starting());
        Handler.run(12000);
        check("...for 12 s", !Bridge.starting());

        connected(true);
        Bridge.hotspot(false);
        Bridge.again(PHONE, false);
        Handler.run(4000);
        check("an attach waiting for the hotspot isn't starting", Bridge.sNoHotspot && !Bridge.starting());
        Handler.run(7000);
        Bridge.hotspot(true);
        Handler.run(11000);
        check("...the hotspot comes on 8 s after it: the iPhone gets its 12 s from there", Bridge.sNoHotspot && Bridge.starting());
        Handler.run(2000);
        check("...and no more", !Bridge.starting());

        connected(true);
        Bridge.again(PHONE, true);
        Handler.run(20000);
        eq("a new link: closed, detached, opened, attached", "[1:DETACHED, 5:ATTACHED] 1/1", did());

        connected(true);
        btcm.lacksClose = true;
        Bridge.again(PHONE, true);
        Handler.run(20000);
        eq("a car without the close call: detach and attach", "[0:DETACHED, 3:ATTACHED] 0/0", did());
        check("...logged", Dipo.errors.size() == 1 && Dipo.errors.get(0).contains("NoSuchMethodError"));
        Dipo.errors.clear();
        connected(true);
        btcm.takesClose = btcm.closes = false;
        Bridge.again(PHONE, true);
        Handler.run(20000);
        eq("the close is refused: detach and attach", "[0:DETACHED, 3:ATTACHED] 1/0", did());
        connected(true);
        btcm.closes = false;
        Bridge.again(PHONE, true);
        Handler.run(20000);
        eq("the link doesn't close in 5 s: detach and attach", "[5:DETACHED, 8:ATTACHED] 1/0", did());
        connected(true);
        btcm.closing = 6500;
        Bridge.again(PHONE, true);
        Handler.run(20000);
        eq("...it closes at 6.5 s after all: opened again, attached", "[5:DETACHED, 12:ATTACHED] 1/1", did());
        connected(true);
        btcm.takesClose = false;
        Bridge.again(PHONE, true);
        Handler.run(20000);
        eq("the close is refused but happens: opened again, attached", "[0:DETACHED, 7:ATTACHED] 1/1", did());
        connected(true);
        Bridge.again(PHONE, false);
        Handler.run(1000);
        Bridge.sCpWireless = true;
        Handler.run(20000);
        eq("CarPlay came up before the attach: not attached over it", "[0:DETACHED] 0/0", did());

        connected(true);
        btcm.link = false;   // gone, and no status callback
        Bridge.again(PHONE, false);
        Handler.run(20000);
        eq("the link is down: opened, attached", "[0:DETACHED, 4:ATTACHED] 0/1", did());

        for (int k = 0; k < 3; k++) {
            connected(true);
            if (k == 0) Bridge.sCpWireless = true;
            if (k == 1) Bridge.sCpClient = true;
            if (k == 2) Bridge.sUsb = true;
            Bridge.again(PHONE, false);
            Bridge.again(PHONE, true);
            Handler.run(20000);
            eq(new String[] { "wireless CarPlay", "CarPlay's own channel", "a wired phone" }[k] + " is up: nothing touched", "[] 0/0", did());
        }

        connected(true);
        Bridge.hotspot(false);
        check("the hotspot goes off under an attach: marked", Bridge.sNoHotspot);
        Bridge.onCpSessionStarted(1);
        check("...a CarPlay session clears it", !Bridge.sNoHotspot);
        connected(false);
        btcm.link(false, 1000);
        Handler.run(2000);
        check("...so does the data link's end", !Bridge.sNoHotspot);
        eq("no errors", "[]", Dipo.errors.toString());
        System.out.println(oks + " ok, " + (fail == 0 ? "0 failed" : "FAILED"));
        System.exit(fail);
    }
}
