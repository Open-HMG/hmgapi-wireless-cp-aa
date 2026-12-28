package hmgapi.mods.wireless.dipo;

import java.util.ArrayList;
import java.util.List;

/** Reconnect on a fake clock: one phone, a hotspot, home Wi-Fi; no Android. */
public final class ReconnectTest {
    static int fail, oks;

    static void check(String what, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + what);
        if (ok) oks++;
        else fail = 1;
    }

    static void eq(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        check(what + (ok ? "" : " (wanted " + want + ", got " + got + ")"), ok);
    }

    static final String[] WAYS = { "", "ready", "connect", "attach", "relink", "dial", "fresh", "bluetooth", "again" };

    static final class Fake implements Reconnect.Host {
        final Reconnect r = new Reconnect(this);
        final List<Object[]> timers = new ArrayList<Object[]>();
        /** "<seconds>:<way>" for each connect; the notices; takes and hotspot starts */
        final List<String> connects = new ArrayList<String>(), told = new ArrayList<String>(), takes = new ArrayList<String>();
        long now = 1000000, start = now;
        Reconnect.Phone phone;
        int hotspot = Reconnect.OFF, starts;
        boolean home, canTake, letGoOnTake, session, wired, startOk = true;
        String takeAnswer = "switching";
        /** the hotspot turns on this long after it was asked for (-1: never) */
        long hotspotAfter = 3000;

        public long now() {
            return now;
        }

        public void schedule(Runnable run, long ms) {
            timers.add(new Object[] { now + ms, run });
        }

        public Reconnect.Phone phone() {
            return phone;
        }

        public int hotspot() {
            return hotspot;
        }

        public boolean homeWifi() {
            return home;
        }

        public boolean canTake() {
            return canTake;
        }

        public String take(boolean anyway) {
            takes.add(anyway ? "anyway" : "take");
            if (letGoOnTake) home = false;
            return anyway ? "switching" : takeAnswer;
        }

        public boolean startHotspot() {
            starts++;
            if (!startOk || home) return false;
            if (hotspot != Reconnect.ON && hotspotAfter >= 0) {
                hotspot = Reconnect.CHANGING;
                at(hotspotAfter, new Runnable() {
                    public void run() {
                        up();
                    }
                });
            }
            return true;
        }

        public boolean session() {
            return session;
        }

        /** the phone whose session runs: phone, unless the test says otherwise (wired: none) */
        public Reconnect.Phone live() {
            return session && !wired ? phone : null;
        }

        public boolean linked(String addr) {
            return phone != null && phone.addr.equals(addr) && (phone.linkUp || phone.ready);
        }

        public void connect(Reconnect.Phone p, int way) {
            connects.add((now - start) / 1000 + ":" + WAYS[way]);
        }

        public void tell(String text) {
            told.add(text);
        }

        public void log(String m) {}

        void at(long ms, Runnable run) {
            schedule(run, ms);
        }

        void up() {
            hotspot = Reconnect.ON;
            r.hotspot(true);
        }

        void down() {
            hotspot = Reconnect.OFF;
            r.hotspot(false);
        }

        void run(long seconds) {
            long end = now + seconds * 1000;
            while (true) {
                Object[] next = null;
                for (Object[] t : timers) if ((Long) t[0] <= end && (next == null || (Long) t[0] < (Long) next[0])) next = t;
                if (next == null) break;
                timers.remove(next);
                now = Math.max(now, (Long) next[0]);
                ((Runnable) next[1]).run();
            }
            now = end;
        }

        String popup() {
            Reconnect.Answer a = r.answer();
            return a == null ? null : a.text + (a.button ? " [Reconnect]" : "");
        }

        Fake press() {
            r.press();
            return this;
        }
    }

    static Reconnect.Phone android() {
        Reconnect.Phone p = new Reconnect.Phone("AA:01", Reconnect.ANDROID_AUTO);
        p.known = p.ready = p.wanted = p.linkUp = true;
        return p;
    }

    /** refused: its attach went out with the hotspot off */
    static Reconnect.Phone iphone(boolean refused) {
        Reconnect.Phone p = new Reconnect.Phone("CP:01", Reconnect.CARPLAY);
        p.known = p.ready = p.linkUp = true;
        p.refused = p.wanted = refused;
        return p;
    }

    static Fake with(Reconnect.Phone p) {
        Fake f = new Fake();
        f.phone = p;
        return f;
    }

    static Fake on(Reconnect.Phone p) {
        Fake f = with(p);
        f.hotspot = Reconnect.ON;
        f.r.hotspotWas(true);
        return f;
    }

    static Fake home(Reconnect.Phone p, boolean canTake) {
        Fake f = with(p);
        f.home = true;
        f.canTake = canTake;
        return f;
    }

    static final String CONNECTING_AA = "Connecting Android Auto…", SWITCHING = "Switching from home Wi-Fi…",
            NO_LINK_AA = "Android Auto can't reach your phone. Turn Bluetooth off and on again on the phone.",
            AUTO_AA = "Android Auto didn't start. To try again, tap Phone Projection on the home screen.",
            HOME_AA = "The car is using your home Wi-Fi, so Android Auto can't connect now. It reconnects when the car leaves home Wi-Fi.",
            BUSY = "HMG-API is busy with updates over your home Wi-Fi. To switch anyway, tap Phone Projection, then Reconnect again.";

    public static void main(String[] a) {
        byItself();
        cut();
        stuck();
        bluetoothAgain();
        flapping();
        press();
        homeWifi();
        carPlay();
        twoPhones();
        popup();
        System.out.println(oks + " ok, " + (fail == 0 ? "0 failed" : "FAILED"));
        System.exit(fail);
    }

    static void byItself() {
        Fake f = with(android());
        f.up();
        f.run(4);
        eq("the hotspot turns on: the phone's own connection comes first", "[]", f.connects.toString());
        f.run(66);
        eq("...then one try, at 5 s, and no other", "[5:ready]", f.connects.toString());
        eq("...quiet while it runs", "[]", f.told.toString());
        f.run(20);
        eq("not up 75 s later: one notice, naming the button's place", "[" + AUTO_AA + "]", f.told.toString());
        f.run(600);
        eq("...and no more tries while the hotspot stays on", 1, f.connects.size());
        f.r.hotspot(true);
        f.run(100);
        eq("the same \"on\" said again isn't news", 1, f.connects.size());
        f.down();
        f.up();
        f.run(100);
        eq("off and on again: one new try", 2, f.connects.size());
        eq("...its failure within the hour stays quiet", 1, f.told.size());
        f.press().run(100);
        eq("...a pressed one doesn't", AUTO_AA + " 3", f.told.get(f.told.size() - 1) + " " + f.told.size());
        f.run(3600);
        f.down();
        f.up();
        f.run(100);
        eq("an hour later: a notice again", AUTO_AA, f.told.get(f.told.size() - 1));

        f = with(android());
        f.up();
        f.run(3);
        f.session = true;
        f.run(100);
        eq("connected by itself while we wait: nothing", "[] []", f.connects + " " + f.told);
        f = with(android());
        f.up();
        f.run(8);
        f.session = true;
        f.run(100);
        eq("connected by our try: no notice", "[5:ready] []", f.connects + " " + f.told);

        Reconnect.Phone p = android();
        p.ready = p.linkUp = false;
        eq("its data link is down: nothing", "[] []", quiet(p));
        p = android();
        p.wanted = false;
        eq("the owner connects it by hand only: nothing", "[] []", quiet(p));
        p = android();
        p.known = false;
        eq("a phone never set up: nothing", "[] []", quiet(p));
        eq("no phone: nothing", "[] []", quiet(null));
        eq("an iPhone whose attach had its hotspot: left alone", "[] []", quiet(iphone(false)));

        final Fake late = with(android());
        late.phone.ready = late.phone.linkUp = false;
        late.up();
        late.at(2000, new Runnable() {
            public void run() {
                late.phone.ready = true;
            }
        });
        late.run(100);
        eq("a phone that asks once the hotspot is on: a normal first connection, left alone", "[] []", late.connects + " " + late.told);
        check("...the button is there meanwhile", late.popup().endsWith("[Reconnect]"));
        f = with(android());
        f.up();
        f.run(3);
        f.phone = new Reconnect.Phone("AA:02", Reconnect.ANDROID_AUTO);
        f.phone.known = f.phone.ready = f.phone.wanted = true;
        f.run(100);
        eq("another Android phone came meanwhile: it asked with the hotspot on, left alone", "[] []", f.connects + " " + f.told);

        f = with(android());
        f.up();
        f.run(2);
        f.down();
        f.run(100);
        eq("off again before the try: nothing", "[] []", f.connects + " " + f.told);
        f = with(android());
        f.up();
        f.run(10);
        f.down();
        f.run(20);
        eq("off in the middle of a try: it ends without a word", "[5:ready] []", f.connects + " " + f.told);
        f.up();
        f.run(60);
        eq("...on again: exactly one new try, the old one's timers do nothing; the car may still say \"connecting\", so from the start", "[5:ready, 35:fresh] []", f.connects + " " + f.told);
        f.phone = null;
        f.run(60);
        eq("the phone left during a try: no notice", "[]", f.told.toString());

        f = with(android());
        f.r.hotspotWas(true);
        f.hotspot = Reconnect.ON;
        f.run(100);
        eq("on since before we listened: not news", "[]", f.connects.toString());

        f = home(android(), true);
        f.up();
        f.run(100);
        f.down();
        f.run(100);
        f.up();
        f.run(100);
        eq("a try by itself never takes the radio from home Wi-Fi", "[] 0", f.takes + " " + f.starts);
    }

    /** off, and on again after ms, under a session that ends endsAfter ms after "off" */
    static Fake move(final Fake f, long ms, long endsAfter) {
        f.session = true;
        f.hotspot = Reconnect.ON;
        f.r.hotspotWas(true);
        f.run(100);
        f.start = f.now;
        f.phone.ready = f.phone.kind == Reconnect.CARPLAY;   // its data link has dropped and come back already
        f.down();
        f.at(endsAfter, new Runnable() {
            public void run() {
                f.session = false;
            }
        });
        f.at(ms, new Runnable() {
            public void run() {
                f.up();
            }
        });
        return f;
    }

    /** the hotspot goes off under a session, as when HMG-API moves it */
    static void cut() {
        Fake f = move(with(android()), 6500, 2000);
        f.run(9);
        String trying = "Android Auto is connecting. This can take a minute.";
        eq("the hotspot moves under Android Auto: nothing at once", "[]", f.connects.toString());
        eq("...the popup says it's connecting", trying, f.popup());
        f.run(60);
        eq("...5 s after it's back, and the car's own start was lost: from the start, once", "[11:fresh] []", f.connects + " " + f.told);
        f = move(with(android()), 6500, 2000);
        f.run(14);
        f.session = true;
        f.run(100);
        eq("...it's up: no notice", "[11:fresh] []", f.connects + " " + f.told);

        f = move(with(android()), 3900, 2900);
        f.run(48);
        eq("back before the car's own start: that one gets its time", "[] " + trying, f.connects + " " + f.popup());
        f.run(20);
        eq("...then ours", "[54:fresh]", f.connects.toString());
        f = move(with(android()), 3900, 2900);
        f.run(20);
        f.session = true;
        f.run(200);
        eq("...the car's own start works: nothing from us", "[] []", f.connects + " " + f.told);
        f = move(with(android()), 3900, 2900);
        f.run(47);
        f.phone.linkUp = false;   // the car gave up and closed the link
        f.run(100);
        eq("...it doesn't, and the car closed the data link: said once, nothing disconnected by itself", "[] [" + AUTO_AA + "]", f.connects + " " + f.told);
        check("...the popup has the button", f.popup().endsWith("[Reconnect]"));

        f = move(with(android()), 2000, 6000);
        f.run(9);
        eq("the hotspot is back while the old session is still up: not touched", "[]", f.connects.toString());
        f.run(47);
        eq("...after it has ended, the car's own start first", "[]", f.connects.toString());
        f.run(5);
        eq("...then ours", "[57:fresh]", f.connects.toString());
        f = move(with(android()), 2000, 100000);
        f.run(300);
        eq("the session lives through it: never touched, not even when it ends later", "[] []", f.connects + " " + f.told);
        f = with(android());
        f.wired = true;
        move(f, 2000, 100000).run(300);
        eq("a wired session isn't the hotspot's", "[] []", f.connects + " " + f.told);

        f = with(android());
        f.phone.wanted = false;
        move(f, 6500, 2000).run(200);
        eq("the owner turned projection or automatic connection off: nothing", "[] []", f.connects + " " + f.told);
        f = move(with(android()), 6500, 2000);
        f.run(3);
        f.phone.wanted = false;
        f.run(200);
        eq("...the same when that comes after the hotspot went off", "[] []", f.connects + " " + f.told);
        f = move(with(android()), 6500, 2000);
        f.run(3);
        f.phone = null;
        f.run(200);
        eq("the phone left with it: nothing, no notice", "[] []", f.connects + " " + f.told);

        final Fake own = move(with(android()), 6500, 2000);
        own.at(7500, new Runnable() {
            public void run() {
                own.phone.ready = true;
            }
        });
        own.run(100);
        eq("the phone's data link comes up anew once the hotspot is back: its own try isn't disturbed", "[] []", own.connects + " " + own.told);
        final Fake drive = with(android());
        drive.phone.ready = false;
        drive.up();
        drive.at(700, new Runnable() {
            public void run() {
                drive.phone.ready = true;
            }
        });
        drive.run(100);
        eq("an ordinary drive, the phone gets ready just after the hotspot: its own try isn't disturbed", "[] []", drive.connects + " " + drive.told);

        final Fake night = move(with(android()), 36000000, 2000);
        night.run(100);
        night.phone.linkUp = false;
        night.run(35901);
        night.phone.linkUp = night.phone.ready = true;   // its own first connection of the next drive
        night.run(100);
        eq("the car was off in between: the phone's own first connection is left alone", "[] []", night.connects + " " + night.told);

        // home Wi-Fi had the radio, or the hotspot just took long: the link was up all the time
        f = move(with(android()), 200000, 2000);
        f.run(190);
        eq("a hotspot that stays off: waits for it", "[] []", f.connects + " " + f.told);
        f.run(20);
        eq("...then the try", "[205:fresh]", f.connects.toString());

        f = move(with(android()), 6500, 2000);
        f.run(12);
        for (int k = 0; k < 20; k++) {
            f.down();
            f.run(5);
            f.up();
            f.run(20);
        }
        eq("a hotspot that keeps moving: 3 tries, then left to the button", "3 [" + AUTO_AA + "]", f.connects.size() + " " + f.told);

        f = move(with(android()), 6500, 2000);
        f.run(8);
        f.press().run(20);
        eq("a press meanwhile: ours, at once, not twice", "[18:fresh]", f.connects.toString());
        f = move(with(android()), 6500, 5000);
        f.run(3);
        f.press().run(200);
        eq("a press while the old session is still up changes nothing", "[56:fresh] [" + AUTO_AA + "]", f.connects + " " + f.told);

        f = move(with(iphone(true)), 6500, 8000);
        f.run(60);
        eq("CarPlay, its session still up when the hotspot is back: attached again once it has ended", "[13:attach]", f.connects.toString());
        f = move(with(iphone(false)), 6500, 8000);
        f.run(100);
        eq("...an iPhone that attached again by itself, with the hotspot on: left alone", "[] []", f.connects + " " + f.told);
    }

    /** the car still says "connecting" for a start that lost its hotspot, and ignores a plain request */
    static void stuck() {
        Fake f = move(with(android()), 200000, 3300);
        f.run(4);
        f.phone.ready = true;   // its data link came back after the session had ended
        f.run(6);
        f.press().run(20);
        eq("a press before the hotspot is back, the phone ready: \"not connected\" first", "[15:again]", f.connects.toString());
        final Fake own = move(with(android()), 200000, 3300);
        own.run(10);
        own.press();
        own.at(3500, new Runnable() {
            public void run() {
                own.phone.ready = true;
            }
        });
        own.run(20);
        eq("...ready only once the hotspot is on: it's starting by itself, a plain request", "[15:connect]", own.connects.toString());

        f = with(android());
        f.up();
        f.run(8);
        f.down();
        f.run(5);
        f.up();
        f.run(20);
        eq("the hotspot moves again during a first start: from the start", "[5:ready, 18:fresh]", f.connects.toString());
        f = with(null);
        f.up();
        f.run(20);
        f.phone = android();   // starts by itself
        f.run(3);
        f.down();
        f.run(5);
        f.up();
        f.run(20);
        eq("...the phone's own start: the same", "[33:fresh]", f.connects.toString());
        f.down();
        f.run(2);
        f.up();
        f.run(1);
        f.press();
        eq("...a press", "again", last(f));
        f = with(android());
        f.up();
        f.run(8);
        f.down();
        f.run(80);
        f.up();
        f.run(20);
        eq("...the car has given that start up by then: its ready is enough", "[5:ready, 93:ready]", f.connects.toString());
    }

    /** a press for an Android phone the car doesn't listen for any more */
    static void bluetoothAgain() {
        Reconnect.Phone p = android();
        p.ready = p.linkUp = false;
        Fake f = on(p);
        String lost = "Android Auto lost its link to your phone. ";
        eq("popup: the data link is down", lost + "Tap Reconnect to connect Bluetooth again. Music stops for a moment. [Reconnect]", f.popup());
        f.press().run(11);
        eq("a press: Bluetooth again, after 10 s for the phone's own link", "[10:bluetooth]", f.connects.toString());
        f.phone = null;   // disconnected
        f.run(15);
        eq("...quiet while it's away", "[" + CONNECTING_AA + "]", f.told.toString());
        f.phone = p;
        p.linkUp = p.ready = true;
        f.run(5);
        eq("...the link is back: asked, as any press", "[10:bluetooth, 30:connect]", f.connects.toString());
        f.session = true;
        f.run(100);
        eq("...no word more", 1, f.told.size());

        p = android();
        p.ready = p.linkUp = false;
        f = on(p).press();
        f.run(100);
        eq("Bluetooth again brings no link: only then is it off and on, on the phone", NO_LINK_AA, f.told.get(1));
        eq("...in the popup too, with no button", NO_LINK_AA, f.popup());
        f.run(300);
        check("...for 5 minutes", f.popup().endsWith("[Reconnect]"));
        p.linkUp = true;
        check("...or until the link is back", f.popup().endsWith("[Reconnect]"));

        p = android();
        p.ready = p.linkUp = false;
        p.calling = true;
        f = on(p);
        eq("popup: in a call, no button that would end it", lost + "After your call, tap Phone Projection, then Reconnect.", f.popup());
        f.press().run(100);
        eq("...a call that began after the press: said, nothing disconnected", "[] " + lost + "After your call, tap Phone Projection, then Reconnect.", f.connects + " " + f.told.get(1));

        p = android();
        p.ready = false;
        f = on(p).press();
        f.run(9);
        eq("the link is up, the phone not ready: it gets 10 s", "[]", f.connects.toString());
        f.run(5);
        eq("...then from the start, Bluetooth stays", "[10:fresh]", f.connects.toString());
    }

    /** a hotspot that goes off and on for ever, as when each failed CarPlay start power-cycles its USB adapter */
    static void flapping() {
        for (Reconnect.Phone p : new Reconnect.Phone[] { android(), iphone(true) }) {
            String name = p.kind == Reconnect.CARPLAY ? "CarPlay" : "Android Auto";
            Fake f = with(p);
            for (int k = 0; k < 30; k++) flap(f);
            eq(name + ", the hotspot goes off in every try: 3 tries in 10 minutes", 3, f.connects.size());
            eq("...then the notice, once", "[" + name + " didn't start. To try again, tap Phone Projection on the home screen.]", f.told.toString());
            f.up();
            f.run(1);
            f.press();
            eq("...a press still works", 4, f.connects.size());
            f.down();
            f.run(3600);
            flap(f);
            eq("...an hour later it tries by itself again", 5, f.connects.size());
        }
        Fake f = with(android());
        flap(f);
        flap(f);
        f.up();
        f.run(8);
        f.session = true;
        f.run(20);
        f.session = false;
        f.down();
        for (int k = 0; k < 5; k++) flap(f);
        eq("a session starts the count again", 6, f.connects.size());
        f.phone = iphone(true);
        flap(f);
        eq("...and another phone has its own (#91)", "attach", last(f));
    }

    static void flap(Fake f) {
        f.up();
        f.run(15);
        f.down();
        f.run(5);
    }

    static String quiet(Reconnect.Phone p) {
        Fake f = with(p);
        f.up();
        f.run(200);
        return f.connects + " " + f.told;
    }

    static void press() {
        Fake f = on(android()).press();
        eq("a press with the hotspot on: at once, as Bluetooth settings connects", "[0:connect] [" + CONNECTING_AA + "]", f.connects + " " + f.told);
        f.press().press();
        eq("...pressed again while trying: nothing more", "[0:connect] [" + CONNECTING_AA + "]", f.connects + " " + f.told);
        f.run(80);
        eq("...75 s later: the failure is said", "[" + CONNECTING_AA + ", " + AUTO_AA + "]", f.told.toString());
        f.press();
        eq("...and it can be pressed again", 2, f.connects.size());

        f = with(android()).press();
        f.run(30);
        eq("the hotspot off: started, on for 2 s, then the phone", "[5:connect] 1", f.connects + " " + f.starts);
        eq("...one try only, though the hotspot just turned on", "[" + CONNECTING_AA + "]", f.told.toString());
        f = with(android());
        f.hotspot = Reconnect.OTHER;
        f.press().run(30);
        eq("a plain hotspot: the projection one is asked for first", "[5:connect] 1", f.connects + " " + f.starts);
        f = with(android());
        f.hotspotAfter = -1;
        f.press().run(19);
        eq("it never comes on: still waiting at 19 s, asked for every 5 s", "1 4", f.told.size() + " " + f.starts);
        f.run(3);
        eq("...given up at 20 s", "[] The car's hotspot didn't start, so Android Auto can't connect.", f.connects + " " + f.told.get(1));
        f = with(android());
        f.startOk = false;
        f.press().run(1);
        eq("the hotspot can't be asked for: said at once", "The car's hotspot didn't start, so Android Auto can't connect.", f.told.get(1));

        f = with(android());
        f.up();
        f.run(3);
        f.press();
        eq("a press while a try settles: now, not later", "[3:connect]", f.connects.toString());
        f.run(60);
        eq("...instead of it", 1, f.connects.size());
        f = on(android());
        f.session = true;
        f.press().run(100);
        eq("a press with a phone projecting: nothing at all", "[] [] 0", f.connects + " " + f.told + " " + f.starts);
        f = on(null).press();
        eq("a press with no phone: nothing", "[] []", f.connects + " " + f.told);

        Reconnect.Phone p = android();
        p.wanted = false;
        eq("automatic connection off: the button works all the same", "[0:connect]", on(p).press().connects.toString());
        p = android();
        p.ready = p.linkUp = false;
        f = on(p).press();
        f.run(7);
        eq("the data link is down: not asked yet", "[]", f.connects.toString());
        p.ready = true;
        f.run(5);
        eq("...asked once it's up", "[10:connect]", f.connects.toString());
        p.ready = false;
        f = on(p).press();
        f.run(100);
        eq("...it stays down, and Bluetooth again doesn't help: what to do about it",
                "[10:bluetooth] [" + CONNECTING_AA + ", " + NO_LINK_AA + "]", f.connects + " " + f.told);

        f = on(android()).press();
        f.run(10);
        f.down();
        f.run(100);
        eq("the hotspot goes off in a pressed try: said once", "The car's hotspot didn't start, so Android Auto can't connect. 2", f.told.get(1) + " " + f.told.size());
    }

    static void homeWifi() {
        final Fake f = home(android(), true);
        f.press();
        eq("home Wi-Fi: the press takes the radio", "[take] [" + SWITCHING + "] 0", f.takes + " " + f.told + " " + f.starts);
        f.at(25000, new Runnable() {
            public void run() {
                f.home = false;
            }
        });
        f.run(24);
        eq("...no hotspot asked for while home Wi-Fi still has it", 0, f.starts);
        f.run(16);
        eq("...it lets go at 25 s: the hotspot, 2 s, the phone", "[30:connect] 1", f.connects + " " + f.starts);
        eq("...one word about it", "[" + SWITCHING + "]", f.told.toString());

        Fake g = home(android(), true).press();
        g.run(74);
        eq("it doesn't let go: still waiting at 74 s", 1, g.told.size());
        g.run(3);
        eq("...said at 75 s", "[" + SWITCHING + ", " + HOME_AA + "] []", g.told + " " + g.connects);

        g = home(android(), true);
        g.takeAnswer = "busy";
        g.press();
        eq("HMG-API is checking for or downloading updates: asked first", "[take] [" + SWITCHING + ", " + BUSY + "]", g.takes + " " + g.told);
        g.run(30);
        eq("...nothing switched", "[] 0", g.connects + " " + g.starts);
        check("...the popup says so", g.popup().startsWith("HMG-API is busy with updates"));
        g.press();
        eq("...a second press within a minute switches anyway", "[take, anyway]", g.takes.toString());
        g = home(android(), true);
        g.takeAnswer = "busy";
        g.press().press();
        eq("a double tap: the second click came before anyone could read that", "[take, take]", g.takes.toString());
        g.popup();
        g.press();
        eq("...a press after the popup said it does switch", "[take, take, anyway]", g.takes.toString());
        g = home(android(), true);
        g.takeAnswer = "busy";
        g.press().popup();
        g.run(61);
        g.press();
        eq("...after a minute it asks again", "[take, take]", g.takes.toString());

        g = home(android(), true);
        g.takeAnswer = "no: the screen is off";
        g.press().run(60);
        eq("HMG-API says no: the text without a button", "[] [" + SWITCHING + ", " + HOME_AA + "]", g.connects + " " + g.told);
        g = home(android(), false).press();
        g.run(60);
        eq("an HMG-API that can't: the same, nothing taken", "[] [] [" + HOME_AA + "]", g.takes + " " + g.connects + " " + g.told);
        // home Wi-Fi let go between the popup and the press: "held", then as any press
        final Fake h = home(android(), true);
        h.takeAnswer = "held";
        h.letGoOnTake = true;
        h.press().run(20);
        eq("the radio is free already: the hotspot, then the phone", "[take] 1 [5:connect]", h.takes + " " + h.starts + " " + h.connects);
        // the car just switched on: "held" (an earlier HMG-API), but home Wi-Fi is still giving the radio back
        final Fake w = home(android(), true);
        w.takeAnswer = "held";
        w.press();
        w.at(8000, new Runnable() {
            public void run() {
                w.home = false;
                w.up();
            }
        });
        w.run(7);
        eq("held while home Wi-Fi still has it: waits, no failure said", "0 [] [" + SWITCHING + "]", w.starts + " " + w.connects + " " + w.told);
        w.run(10);
        eq("...then the phone", "[10:connect] [" + SWITCHING + "]", w.connects + " " + w.told);
        final Fake n = home(android(), true);
        n.takeAnswer = "no: home Wi-Fi is off";
        n.letGoOnTake = true;
        n.press().run(20);
        eq("...the same when HMG-API says so with a no", "1 [5:connect]", n.starts + " " + n.connects);
        // home Wi-Fi doesn't have the radio, but would take it with the car just off: asked on every press
        Fake k = on(android());
        k.canTake = true;
        k.takeAnswer = "held";
        k.press();
        eq("the hotspot is on: held for the phone, which is asked at once", "[take] [0:connect] [" + CONNECTING_AA + "] 0",
                k.takes + " " + k.connects + " " + k.told + " " + k.starts);
        k = with(android());
        k.canTake = true;
        k.takeAnswer = "no: home Wi-Fi is off";
        k.press().run(20);
        eq("home Wi-Fi is off: the press goes on as without it", "[take] 1 [5:connect] [" + CONNECTING_AA + "]",
                k.takes + " " + k.starts + " " + k.connects + " " + k.told);
        k = on(android());
        k.press();
        eq("an HMG-API that can't hold it: not asked, the phone all the same", "[] [0:connect]", k.takes + " " + k.connects);
        // pressed just as home Wi-Fi takes it: the hotspot is still on, goes off, and comes back
        final Fake m = on(android());
        m.home = m.canTake = true;
        m.press();
        m.at(6000, new Runnable() {
            public void run() {
                m.down();
            }
        });
        m.at(30000, new Runnable() {
            public void run() {
                m.home = false;
                m.up();
            }
        });
        m.run(29);
        eq("home Wi-Fi is just taking it: the phone isn't asked over a hotspot about to go off", "[] [" + SWITCHING + "]", m.connects + " " + m.told);
        m.run(10);
        eq("...but once it's back", "[32:again] [" + SWITCHING + "]", m.connects + " " + m.told);
    }

    static void carPlay() {
        Fake f = with(iphone(true));
        f.up();
        f.run(70);
        eq("an iPhone whose attach had no hotspot: detach and attach, once", "[5:attach]", f.connects.toString());
        f.run(20);
        eq("...its failure names CarPlay", "[CarPlay didn't start. To try again, tap Phone Projection on the home screen.]", f.told.toString());

        f = on(iphone(false)).press();
        f.run(70);
        eq("a press after a stall: a new data link, once", "[0:relink]", f.connects.toString());
        f = on(iphone(true)).press();
        f.run(70);
        eq("a press after an attach with no hotspot: attach first, a new link 20 s later", "[0:attach, 20:relink]", f.connects.toString());
        f = on(iphone(true)).press();
        f.run(12);
        f.session = true;
        f.run(100);
        eq("...not when the attach worked", "[0:attach]", f.connects.toString());
        f = on(iphone(true));
        f.press().run(1);
        f.phone.starting = true;
        f.run(22);
        eq("...and not into an attach that is still starting", "[0:attach]", f.connects.toString());
        f.phone.starting = false;
        f.run(5);
        eq("...but after it", "[0:attach, 25:relink]", f.connects.toString());

        Reconnect.Phone p = iphone(false);
        p.starting = true;
        f = on(p).press();
        f.run(8);
        eq("a press while the first attach is starting: it's left to finish", "[]", f.connects.toString());
        p = iphone(false);
        p.linkUp = false;
        eq("the data link is down: opened", "[0:dial]", on(p).press().connects.toString());
        p = iphone(false);
        p.known = p.ready = false;
        eq("wireless CarPlay is off in the settings: nothing", "[]", on(p).press().connects.toString());

        p = iphone(true);
        p.starting = true;
        final Fake j = with(p);
        j.up();
        j.at(12000, new Runnable() {
            public void run() {
                j.phone.starting = false;
            }
        });
        j.run(11);
        eq("an iPhone that may be joining the late hotspot: not cut off at 5 s", "[]", j.connects.toString());
        eq("...the popup says it's connecting", "CarPlay is connecting. This can take a minute.", j.popup());
        j.run(20);
        eq("...asked again once that's over", "[12:attach]", j.connects.toString());
        final Fake q = with(iphone(true));
        q.phone.starting = true;
        q.up();
        q.run(8);
        q.session = true;
        q.run(100);
        eq("...not when CarPlay came up", "[] []", q.connects + " " + q.told);

        final Fake l = on(iphone(false)).press();
        l.phone.linkUp = false;
        l.run(24);
        eq("the new link never opened: opened again 20 s later", "[0:relink, 20:dial]", l.connects.toString());
        l.phone.linkUp = true;
        l.run(50);
        eq("...no second new link once it's up", "[0:relink, 20:dial]", l.connects.toString());

        f = home(iphone(true), true).press();
        f.home = false;
        f.run(10);
        eq("home Wi-Fi and an iPhone: the radio, then attach", "[take] attach", f.takes + " " + f.connects.get(0).replaceAll(".*:", ""));
    }

    /** #91: a remembered Android phone must never keep an iPhone out, nor the other way round */
    static void twoPhones() {
        Fake f = with(android());
        f.up();
        f.run(100);
        f.phone = iphone(true);
        f.down();
        f.up();
        f.run(20);
        eq("#91: after an Android phone's try, the iPhone gets its own", "attach", last(f));
        f.phone = android();
        f.down();
        f.up();
        f.run(20);
        eq("...and the Android phone after the iPhone", "fresh", last(f));
        f = on(android()).press();
        f.run(100);
        f.phone = iphone(false);
        eq("...the popup talks about the phone that is here", "Your phone is connected by Bluetooth, but CarPlay isn't running. Tap Reconnect if it doesn't start by itself. [Reconnect]", f.popup());
        f.press();
        eq("...and so does the button", "relink", last(f));
        f = on(android()).press();
        f.run(3);
        f.phone = iphone(false);
        f.run(100);
        eq("the iPhone comes in the middle of the Android phone's try: the try ends, the iPhone is left to connect", "[0:connect] 1", f.connects + " " + f.told.size());
        f = on(iphone(false)).press();
        f.run(3);
        f.phone = android();
        f.run(100);
        eq("...the other way round too", "[0:relink] 1", f.connects + " " + f.told.size());
        Reconnect.Phone p = android();
        p.ready = p.linkUp = false;
        f = on(p).press();
        f.run(11);
        f.phone = null;   // Bluetooth again
        f.run(5);
        f.phone = new Reconnect.Phone("AA:02", Reconnect.ANDROID_AUTO);
        f.phone.known = f.phone.ready = f.phone.linkUp = true;   // connected by hand only
        f.run(200);
        eq("another Android phone comes instead of the pressed one: not asked, the try ends", "[10:bluetooth] 1", f.connects + " " + f.told.size());
    }

    static String last(Fake f) {
        return f.connects.isEmpty() ? null : f.connects.get(f.connects.size() - 1).replaceAll(".*:", "");
    }

    static void popup() {
        String trying = "Android Auto is connecting. This can take a minute.";
        eq("popup: no phone, the car's own", null, on(null).popup());
        Reconnect.Phone p = android();
        p.known = false;
        eq("popup: a phone never set up, the car's own", null, on(p).popup());
        Fake f = on(android());
        eq("popup: connected but not running", "Your phone is connected by Bluetooth, but Android Auto isn't running. Tap Reconnect if it doesn't start by itself. [Reconnect]", f.popup());
        eq("...the same with the hotspot off", f.popup(), with(android()).popup());
        f.press();
        eq("popup: trying", trying, f.popup());
        f.run(80);
        check("...the button is back after a failure", f.popup().endsWith("[Reconnect]"));
        f.session = true;
        eq("popup: a phone projects, the car's own", null, f.popup());
        f = with(android()).press();
        eq("popup: waiting for the hotspot", trying, f.popup());
        f = with(android());
        f.up();
        eq("popup: about to try by itself", trying, f.popup());
        f.phone.wanted = false;
        check("...not for a phone that is only connected by hand", f.popup().endsWith("[Reconnect]"));
        p = android();
        p.ready = false;
        check("popup: the data link is up, but the car has the phone as not ready: the button", on(p).popup().endsWith("[Reconnect]"));
        p = iphone(false);
        p.starting = true;
        eq("popup: CarPlay asked for a moment ago", "CarPlay is connecting. This can take a minute.", on(p).popup());

        f = home(android(), true);
        eq("popup: home Wi-Fi", "The car is using your home Wi-Fi. Tap Reconnect to switch back and start Android Auto. [Reconnect]", f.popup());
        eq("popup: home Wi-Fi, an HMG-API that can't switch back", HOME_AA, home(android(), false).popup());
        eq("...CarPlay's name", "The car is using your home Wi-Fi. Tap Reconnect to switch back and start CarPlay. [Reconnect]", home(iphone(true), true).popup());
        f.takeAnswer = "busy";
        f.press();
        eq("popup: HMG-API is checking for or downloading updates", "HMG-API is busy with updates over your home Wi-Fi. Tap Reconnect again to switch anyway and start Android Auto. [Reconnect]", f.popup());
        f.run(61);
        check("...for a minute", f.popup().startsWith("The car is using your home Wi-Fi."));
        f.press().popup();
        f.press();
        eq("popup: switching", trying, f.popup());
    }
}
