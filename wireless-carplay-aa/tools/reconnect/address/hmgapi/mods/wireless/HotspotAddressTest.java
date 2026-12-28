package hmgapi.mods.wireless;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Handler;

import java.net.Inet4Address;
import java.net.InetAddress;

import hmgapi.hook.LoadedApp;
import hmgapi.hook.ModContext;
import hmgapi.hook.Points;

/** HotspotAddress on stand-ins shaped like the Android Auto app's two classes: what it tells the phone after a move. */
public final class HotspotAddressTest {
    static int fail, oks;
    /** the car's network: the hotspot's address and MAC now (null: none yet) */
    static String address, mac;

    static void eq(String what, Object want, Object got) {
        boolean ok = want.equals(got);
        System.out.println((ok ? "ok    " : "FAIL  ") + what + (ok ? "" : " (wanted " + want + ", got " + got + ")"));
        if (ok) oks++;
        else fail = 1;
    }

    /** looks up once and keeps it; throws while there is nothing to find */
    static class Lookup {
        private static final String TAG = "a";
        private final WifiManager wifi;
        private volatile Inet4Address ip;
        private volatile String hw;

        public Lookup(WifiManager w) {
            wifi = w;
        }

        private void find() {
            if (address == null) throw new IllegalStateException("Failed to find host IP");
            try {
                ip = (Inet4Address) InetAddress.getByName(address);
            } catch (java.net.UnknownHostException e) {
                throw new IllegalStateException(e);
            }
            hw = mac;
        }

        public final String a() {
            if (ip == null) find();
            return ip.getHostAddress();
        }

        public final String b() {
            if (hw == null) find();
            return hw;
        }
    }

    static class Explorer {
        private static Explorer me;
        private final WifiManager wifi = new WifiManager();
        private Lookup lookup = new Lookup(wifi);
        private String other = "x";

        String told() {
            return lookup.b() + " " + lookup.a();
        }
    }

    /** a build whose class has no such lookup */
    static class Another {
        private static Another me = new Another();
        private String other = "x";
    }

    /** a build whose class doesn't keep its one object */
    static class NotKept {
        private Lookup lookup = new Lookup(new WifiManager());
    }

    static final class App extends Context {
        BroadcastReceiver receiver;

        @Override
        public Object getSystemService(String name) { return new WifiManager(); }

        @Override
        public Intent registerReceiver(BroadcastReceiver r, IntentFilter f, String permission, Handler h) {
            receiver = r;
            return null;
        }

        void hotspot(int state) {
            receiver.onReceive(this, new Intent("ap").putExtra("wifi_state", state));
        }

        void move(String ip, String hw) {
            hotspot(10);
            hotspot(11);
            address = ip;
            mac = hw;
            hotspot(12);
            hotspot(13);
        }
    }

    public static void main(String[] a) {
        Points.explorer = Explorer.class;
        ModContext mod = new ModContext();
        App app = new App();
        HotspotAddress.start(mod, new LoadedApp(app));
        app.hotspot(13);
        Handler.run(20000);
        eq("the app's wireless side isn't there yet: nothing", "[] []", mod.logs + " " + mod.errors);
        address = "10.1.1.1";
        mac = "A";
        Explorer.me = new Explorer();
        Lookup first = Explorer.me.lookup;
        app.hotspot(13);
        Handler.run(20000);
        eq("not looked up yet: left to the app", true, Explorer.me.lookup == first && first.ip == null);
        eq("the app's own first lookup", "A 10.1.1.1", Explorer.me.told());
        app.move("10.1.1.1", "A");
        Handler.run(20000);
        eq("off and on, the same address: the app's own object stays", true, Explorer.me.lookup == first);
        app.move("10.2.2.1", "A");
        eq("11:46:23, the hotspot has another range: the phone is told the new address, at once", "A 10.2.2.1", Explorer.me.told());
        eq("...logged once, without the address", 1, mod.logs.size());
        eq("......", false, mod.logs.get(0).contains("10."));
        app.move("10.2.2.1", "B");
        eq("another interface with the same address: its MAC", "B 10.2.2.1", Explorer.me.told());

        // "on" comes before the address does
        app.move(null, null);
        Lookup before = Explorer.me.lookup;
        Handler.run(1000);
        eq("no address yet: the app keeps what it has, and no lookup of its own can fail", "true B 10.2.2.1", (Explorer.me.lookup == before) + " " + Explorer.me.told());
        address = "10.3.3.1";
        mac = "B";
        Handler.run(1000);
        eq("...there a moment later", "B 10.3.3.1", Explorer.me.told());
        Handler.run(20000);
        address = "10.4.4.1";
        Handler.run(60000);
        eq("looked at for 10 s after \"on\", not for ever", "B 10.3.3.1", Explorer.me.told());

        // outside HMG-API's ap2 mode the interface it looks at is the car's own Wi-Fi client once the hotspot is off
        address = "192.168.1.20";
        mac = "HOME";
        before = Explorer.me.lookup;
        app.hotspot(10);
        app.hotspot(11);
        Handler.run(20000);
        eq("the hotspot goes off, home Wi-Fi has an address: not taken", "true B 10.3.3.1", (Explorer.me.lookup == before) + " " + Explorer.me.told());
        address = "10.3.3.1";
        mac = "B";
        app.hotspot(13);
        Handler.run(1000);
        address = "192.168.1.20";
        mac = "HOME";
        app.hotspot(10);
        app.hotspot(11);
        Handler.run(20000);
        eq("...off again 1 s after \"on\": the looks still to come are dropped", "true B 10.3.3.1", (Explorer.me.lookup == before) + " " + Explorer.me.told());

        mod.on = false;
        app.move("10.1.1.1", "A");
        Handler.run(20000);
        eq("the mod is off: nothing", "B 10.3.3.1", Explorer.me.told());
        mod.on = true;
        eq("no errors", "[]", mod.errors.toString());

        Points.explorer = Another.class;
        app.hotspot(13);
        Handler.run(20000);
        app.hotspot(13);
        Handler.run(20000);
        eq("a build without such a class: said once, left alone", 1, mod.errors.size());
        Points.explorer = NotKept.class;
        mod.errors.clear();
        app = new App();
        HotspotAddress.start(mod, new LoadedApp(app));
        app.hotspot(13);
        Handler.run(20000);
        app.hotspot(13);
        Handler.run(20000);
        eq("a build that doesn't keep its one object in the class: said once too", 1, mod.errors.size());
        Points.mapped = false;
        app = new App();
        HotspotAddress.start(mod, new LoadedApp(app));
        eq("...or without the point: not even listening", true, app.receiver == null);
        System.out.println(oks + " ok, " + (fail == 0 ? "0 failed" : "FAILED"));
        System.exit(fail);
    }
}
