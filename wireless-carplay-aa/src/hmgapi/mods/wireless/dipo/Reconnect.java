package hmgapi.mods.wireless.dipo;

/**
 * Reconnect wireless Android Auto and CarPlay (setting "reconnect"): when to try, what to say.
 *
 * By itself: a phone asks for its projection once, when its Bluetooth data link comes up. With
 * the car's hotspot off at that moment (it starts late, or home Wi-Fi has the radio) that one
 * try is lost, and nothing asks again when the hotspot comes on. So each time the hotspot turns
 * on, the phone connected for calls gets one more try, SETTLE_MS later, if its own was lost: an
 * Android phone had asked before the hotspot was on, an iPhone's attach had gone out before. An
 * iPhone whose attach may still work (Phone.starting) is waited for first. AUTO_TRIES tries that
 * bring nothing, and that's it for QUIET_MS: on a car whose hotspot runs on a USB Wi-Fi adapter, a
 * failed CarPlay start power-cycles that port, so a try can itself turn the hotspot off and on.
 *
 * By hand: the car's "connect a phone" popup (the home screen's Phone Projection tile with
 * nothing connected) says what is going on and has a Reconnect button (popup.ReconnectPopup).
 * A press starts the hotspot first when it's off. When home Wi-Fi has the radio, a press takes
 * it back (HMG-API's Wifi.takeForProjection, where HMG-API has it). Every press asks for that:
 * with the car just switched off, home Wi-Fi would otherwise take it while the phone connects. A
 * try made by itself never does, home Wi-Fi is the owner's choice too.
 *
 * Nothing about phones is remembered: only the phone connected right now is looked at, and a
 * phone's first connection is never held back. (Remembering a chosen phone once locked iPhones
 * out, issue 91.) Nothing happens while any projection runs.
 *
 * An iPhone's way back depends on what went wrong (way):
 *  - its attach went out while the hotspot was off: detach and attach again over the open data
 *    link. A Santa Fe's logs show that working each time once the hotspot was back.
 *  - its attach went out with the hotspot on, and CarPlay still didn't start: a new data link.
 *    A car's log of such a stall has the attach over the open link failing 5 times out of 5, and
 *    CarPlay starting within 3 s each of the 3 times the link came up new. A failed attach can
 *    also restart the car's USB port. Only for a press: closing the link from the car's side
 *    hasn't been seen on a car yet.
 *  - a press whose attach hasn't worked after RELINK_MS: a new data link too, once.
 *
 * No Android here (host-tested): ReconnectHost is the host. Every method is synchronized; the
 * host runs the timers on one thread.
 */
final class Reconnect {
    static final int ANDROID_AUTO = 1, CARPLAY = 2;
    /** the radio: ON is the projection hotspot, OTHER a plain hotspot, CHANGING on its way up or down */
    static final int OFF = 0, ON = 1, OTHER = 2, CHANGING = 3;
    /** connect(): Android Auto's lost request again; the call Bluetooth settings' own connect makes */
    static final int AA_READY = 1, AA_CONNECT = 2;
    /** connect(): the bridge's detach and attach; a new data link; open the data link, which is down */
    static final int CP_ATTACH = 3, CP_RELINK = 4, CP_DIAL = 5;

    /** the phone connected for calls, as it is now */
    static final class Phone {
        final String addr;
        final int kind;
        /** the car knows it for wireless projection */
        boolean known;
        /** a connect can work: Android's data link is up and it asked for projection; the iPhone bridge is on */
        boolean ready;
        /** a try without a press is right: the owner's settings connect it by themselves (Android), its attach was lost (iPhone) */
        boolean wanted;
        /** iPhone: its attach may still bring CarPlay up: leave it alone */
        boolean starting;
        /** iPhone: its data link is up; its last attach went out before the hotspot was on, or lost it */
        boolean linkUp, refused;

        Phone(String addr, int kind) {
            this.addr = addr;
            this.kind = kind;
        }
    }

    /** what the popup shows instead of the car's sentence, and whether it gets the Reconnect button */
    static final class Answer {
        final String text;
        final boolean button;

        Answer(String text, boolean button) {
            this.text = text;
            this.button = button;
        }
    }

    interface Host {
        /** a monotonic clock, ms */
        long now();

        void schedule(Runnable r, long delayMs);

        /** the phone connected for calls, or null */
        Phone phone();

        /** OFF, ON, OTHER or CHANGING */
        int hotspot();

        /** home Wi-Fi has the radio (or is looking for its network) */
        boolean homeWifi();

        /** HMG-API can take the radio back from home Wi-Fi */
        boolean canTake();

        /** Wifi.takeForProjection: "switching", "held", "busy" or "no: why" */
        String take(boolean anyway);

        /** ask for the projection hotspot; false when it was left alone */
        boolean startHotspot();

        /** any CarPlay, Android Auto or USB session */
        boolean session();

        void connect(Phone p, int way);

        /** the car's own short notice */
        void tell(String text);

        void log(String m);
    }

    /** after the hotspot turns on: the phone's own first connection comes before ours */
    static final long SETTLE_MS = 5000;
    /** a press with the hotspot off: looked at every POLL_MS, this long at most (home Wi-Fi lets go slower) */
    static final long POLL_MS = 1000, HOTSPOT_MS = 20000, TAKE_MS = 75000;
    /** the hotspot must have been on this long; asked for again this often while it's off */
    static final long STEADY_MS = 2000, ASK_MS = 5000;
    /** a try: looked at every LOOK_MS; given up after TRY_MS (the car's own Android Auto connect timer is 65 s) */
    static final long LOOK_MS = 5000, TRY_MS = 75000;
    /** a press: this long for Android's data link to come up; for an iPhone's attach before a new data link */
    static final long READY_MS = 20000, RELINK_MS = 20000;
    /** "busy": a second press within this time switches anyway */
    static final long BUSY_MS = 60000;
    /** the notice of a failed try nobody pressed for: at most this often */
    static final long QUIET_MS = 3600000;
    /** tries nobody pressed for, for one phone in QUIET_MS; a session starts the count again */
    static final int AUTO_TRIES = 3;

    // every word the owner sees, %s = "Android Auto" or "CarPlay"
    static final String POPUP = "Your phone is connected by Bluetooth, but %s isn't running. Tap Reconnect if it doesn't start by itself.",
            POPUP_HOME = "The car is using your home Wi-Fi. Tap Reconnect to switch back and start %s.",
            POPUP_TRYING = "%s is connecting. This can take a minute.",
            NO_LINK = "%s can't reach your phone. Turn Bluetooth off and on again on the phone.",
            HOME = "The car is using your home Wi-Fi, so %s can't connect now. It reconnects when the car leaves home Wi-Fi.",
            POPUP_BUSY = "HMG-API is busy with updates over your home Wi-Fi. Tap Reconnect again to switch anyway and start %s.",
            BUSY = "HMG-API is busy with updates over your home Wi-Fi. To switch anyway, tap Phone Projection, then Reconnect again.",
            SWITCHING = "Switching from home Wi-Fi…",
            CONNECTING = "Connecting %s…",
            NO_HOTSPOT = "The car's hotspot didn't start, so %s can't connect.",
            FAILED_AUTO = "%s didn't start. To try again, tap Phone Projection on the home screen.",
            FAILED = "%s didn't connect. Turn Bluetooth off and on again on the phone.";

    private static final int IDLE = 0, SETTLE = 1, HOTSPOT = 2, TRYING = 3;

    private final Host host;
    private int state;
    /** bumped for every step, so a stale timer does nothing */
    private int gen;
    /** the hotspot as last heard: one try each time it turns on */
    private boolean on;
    /** this try was pressed for; the phone was asked; the iPhone's new data link was used up */
    private boolean pressed, asked, relinked;
    private int kind;
    private long until, onAt, hotspotAsked, askedAt;
    /** the last "busy" and the last quiet failure (0: none) */
    private long busyAt, failedAt;
    /** the popup has said "busy", so the next press means it */
    private boolean busySaid;
    /** the Android phone that had asked before the hotspot came on: that request is lost */
    private String early;
    /** AUTO_TRIES' count, for which phone, and since when */
    private int tries;
    private String triesFor;
    private long triesAt;

    Reconnect(Host host) {
        this.host = host;
    }

    static String words(String text, int kind) {
        return text.replace("%s", kind == CARPLAY ? "CarPlay" : "Android Auto");
    }

    /** the hotspot's state when we started listening: not news */
    synchronized void hotspotWas(boolean up) {
        on = up;
    }

    /** the projection hotspot turned on or off */
    synchronized void hotspot(boolean up) {
        if (up == on) return;
        on = up;
        if (host.session()) tries = 0;
        if (up) {
            if (state != IDLE) return;   // a press is waiting for it
            Phone p = host.phone();
            early = p != null && p.kind == ANDROID_AUTO && p.ready ? p.addr : null;
            settle(SETTLE_MS);
        } else if (state == SETTLE || state == TRYING) {
            host.log("the hotspot went off: this try ends");
            boolean tell = state == TRYING && pressed;
            idle();
            if (tell) host.tell(words(NO_HOTSPOT, kind));
        }
    }

    private void settle(long ms) {
        state = SETTLE;
        after(ms, new Runnable() {
            @Override
            public void run() {
                settled();
            }
        });
    }

    private void settled() {
        idle();
        if (host.session()) {
            tries = 0;
            return;
        }
        if (host.hotspot() != ON) return;
        Phone p = host.phone();
        if (p == null || !lost(p)) return;
        if (p.starting) {
            settle(POLL_MS);
            return;
        }
        long now = host.now();
        if (!p.addr.equals(triesFor) || now - triesAt >= QUIET_MS) tries = 0;
        if (tries >= AUTO_TRIES) {
            host.log("the hotspot is on again, but " + tries + " tries for " + words("%s", p.kind) + " brought nothing: left to the button");
            failedQuietly(p.kind);
            return;
        }
        if (tries++ == 0) {
            triesFor = p.addr;
            triesAt = now;
        }
        host.log("the hotspot is on and " + words("%s", p.kind) + " lost its try: once more (" + tries + " of " + AUTO_TRIES + ")");
        begin(p, false);
    }

    /** this phone's own try came before the hotspot; one that asks with the hotspot on needs nothing from us */
    private boolean lost(Phone p) {
        return p.known && p.ready && p.wanted && (p.kind == CARPLAY || p.addr.equals(early));
    }

    /** Reconnect was tapped */
    synchronized void press() {
        if (state == HOTSPOT || state == TRYING) {
            host.log("Reconnect tapped: already trying");
            return;
        }
        idle();   // a press comes before a try that is still settling
        if (host.session()) {
            host.log("Reconnect tapped: a phone is already projecting");
            return;
        }
        Phone p = host.phone();
        if (p == null || !p.known) {
            host.log("Reconnect tapped: no phone to connect");
            if (kind != 0) host.tell(words(FAILED, kind));
            return;
        }
        kind = p.kind;
        host.log("Reconnect tapped for " + words("%s", kind));
        boolean home = host.homeWifi();
        if (home && !host.canTake()) {
            host.tell(words(HOME, kind));
            return;
        }
        host.tell(home ? SWITCHING : words(CONNECTING, kind));
        if (host.canTake() && !takeRadio()) return;
        if (host.hotspot() == ON && !host.homeWifi()) begin(p, true);
        else startAndWait();
    }

    /**
     * The owner wants the phone: home Wi-Fi lets go of the radio, or, with the car just switched off,
     * doesn't take it while the phone is still connecting. So on every press, and only ever from one.
     * True: go on now ("held" with home Wi-Fi off the radio, or "no: ...": then the hotspot itself says whether it can be on).
     */
    private boolean takeRadio() {
        // only once the popup has said so: the second click of a double tap waits behind take() and comes right after it
        boolean anyway = busySaid && host.now() - busyAt <= BUSY_MS;
        busyAt = 0;
        busySaid = false;
        String r = host.take(anyway);
        host.log("the radio from home Wi-Fi" + (anyway ? " (anyway)" : "") + ": " + r);
        if ("switching".equals(r) || "held".equals(r) && host.homeWifi()) {   // or held, but the hotspot isn't back yet
            waitForHotspot(TAKE_MS, false);
            return false;
        }
        if ("busy".equals(r)) {
            busyAt = host.now();
            host.tell(BUSY);
            return false;
        }
        return true;
    }

    private void startAndWait() {
        if (host.startHotspot()) waitForHotspot(HOTSPOT_MS, true);
        else host.tell(words(host.homeWifi() ? HOME : NO_HOTSPOT, kind));
    }

    private void waitForHotspot(long ms, boolean askedNow) {
        state = HOTSPOT;
        until = host.now() + ms;
        onAt = -1;
        hotspotAsked = askedNow ? host.now() : -1;
        nextPoll();
    }

    private void nextPoll() {
        after(POLL_MS, new Runnable() {
            @Override
            public void run() {
                poll();
            }
        });
    }

    private void poll() {
        long now = host.now();
        if (host.session()) {
            idle();
            return;
        }
        int h = host.hotspot();
        if (h == ON && !host.homeWifi()) {   // home Wi-Fi was just taking it: still on, but about to go off
            if (onAt < 0) onAt = now;
            if (now - onAt >= STEADY_MS) {
                Phone p = host.phone();
                if (p == null || !p.known) {
                    idle();
                    host.tell(words(FAILED, kind));
                } else {
                    begin(p, true);
                }
                return;
            }
        } else {
            onAt = -1;
            if (now >= until) {
                boolean home = host.homeWifi();
                host.log("the hotspot didn't come on" + (home ? " (home Wi-Fi still has the radio)" : ""));
                idle();
                host.tell(words(home ? HOME : NO_HOTSPOT, kind));
                return;
            }
            if (h != CHANGING && (hotspotAsked < 0 || now - hotspotAsked >= ASK_MS) && !host.homeWifi()) {
                hotspotAsked = now;
                host.startHotspot();
            }
        }
        nextPoll();
    }

    /** ask the phone, then look until it's there */
    private void begin(Phone p, boolean byHand) {
        state = TRYING;
        pressed = byHand;
        kind = p.kind;
        asked = false;
        relinked = false;
        askedAt = host.now();
        until = askedAt + TRY_MS;
        ask(p);
        nextLook();
    }

    private void ask(Phone p) {
        if (p.kind == ANDROID_AUTO && !p.ready) {
            host.log("Android Auto: waiting for the phone's data link");
            return;
        }
        asked = true;
        askedAt = host.now();
        if (p.starting) {
            host.log("CarPlay was asked for a moment ago: waiting for that first");
            return;
        }
        connect(p, way(p, pressed));
    }

    private void connect(Phone p, int way) {
        if (way == CP_RELINK || way == CP_DIAL) relinked = true;
        host.connect(p, way);
    }

    static int way(Phone p, boolean pressed) {
        if (p.kind == ANDROID_AUTO) return pressed ? AA_CONNECT : AA_READY;
        if (!p.linkUp) return CP_DIAL;
        return pressed && !p.refused ? CP_RELINK : CP_ATTACH;
    }

    private void nextLook() {
        after(LOOK_MS, new Runnable() {
            @Override
            public void run() {
                look();
            }
        });
    }

    private void look() {
        if (host.session()) {
            host.log(words("%s", kind) + " is up");
            tries = 0;
            idle();
            return;
        }
        long now = host.now();
        Phone p = host.phone();
        if (p != null && p.kind != kind) {   // another phone took over: it has its own connection to make
            host.log("another phone is connected now: this try ends");
            idle();
            return;
        }
        if (now >= until) {
            failed(p);
            return;
        }
        if (pressed && p != null && p.known) {
            if (!asked) {
                if (p.ready) {
                    ask(p);
                } else if (now - askedAt >= READY_MS) {
                    host.log("Android Auto: the phone's data link stayed down");
                    idle();
                    host.tell(words(NO_LINK, kind));
                    return;
                }
            } else if (kind == CARPLAY && !p.starting && now - askedAt >= RELINK_MS && !(relinked && p.linkUp)) {
                // one new link; a link that's down is opened each time (it can close long after it was asked to)
                askedAt = now;
                connect(p, p.linkUp ? CP_RELINK : CP_DIAL);
            }
        }
        nextLook();
    }

    private void failed(Phone p) {
        host.log(words("%s", kind) + " didn't start in " + TRY_MS / 1000 + " s");
        boolean byHand = pressed;
        idle();
        if (byHand) {
            host.tell(words(FAILED, kind));
        } else if (p != null) {   // no phone: it left, nothing to say
            failedQuietly(kind);
        }
    }

    private void failedQuietly(int kind) {
        if (failedAt != 0 && host.now() - failedAt < QUIET_MS) return;
        failedAt = host.now();
        host.tell(words(FAILED_AUTO, kind));
    }

    /** the popup asks what to show; null: the car's own popup, unchanged */
    synchronized Answer answer() {
        if (host.session()) return null;
        Phone p = host.phone();
        if (p == null || !p.known) return null;
        if (state == HOTSPOT || state == TRYING || state == SETTLE && lost(p)) return say(POPUP_TRYING, p, false);
        if (host.homeWifi()) {
            if (!host.canTake()) return say(HOME, p, false);
            busySaid = busyAt != 0 && host.now() - busyAt <= BUSY_MS;
            return say(busySaid ? POPUP_BUSY : POPUP_HOME, p, true);
        }
        if (p.starting) return say(POPUP_TRYING, p, false);
        if (!p.ready) return say(NO_LINK, p, false);
        return say(POPUP, p, true);
    }

    private static Answer say(String text, Phone p, boolean button) {
        return new Answer(words(text, p.kind), button);
    }

    private void idle() {
        state = IDLE;
        gen++;
    }

    private void after(long ms, final Runnable step) {
        final int g = ++gen;
        host.schedule(new Runnable() {
            @Override
            public void run() {
                synchronized (Reconnect.this) {
                    if (g == gen) step.run();
                }
            }
        }, ms);
    }
}
