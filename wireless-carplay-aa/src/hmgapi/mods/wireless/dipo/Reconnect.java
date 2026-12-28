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
 * A hotspot that goes off under a running session (HMG-API moves it to another interface, or to
 * another address range) ends that session, but not at once: Android Auto notices about 3 s after
 * the hotspot has gone, by when the hotspot can be back. So that phone is kept in mind (cut), its
 * session is watched until it has ended, and then it gets a try too, within the same AUTO_TRIES:
 *  - Android Auto starts itself again CAR_AGAIN_MS after its session ended, once. With the hotspot
 *    on by then, that start gets its time (CAR_START_MS). With the hotspot off it is dropped, and
 *    the car says "connecting" for ever.
 *  - the phone's data link has long been up again, but the car counts it as not ready: it came
 *    back while the old session wasn't over. So the try is AA_FRESH, not AA_READY.
 * A session that goes on through all this is never touched. Each way out of it is logged.
 *
 * A start that loses its hotspot before there is a session hangs the same way, until the car gives
 * it up. While it can (stuck), a try is AA_FRESH and a press AA_AGAIN: both say "not connected"
 * first. Not for a phone that got ready with the hotspot on: that one is starting by itself.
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
 * An Android phone opens its data link itself, to a car that listens for it. The car listens when
 * Bluetooth connects and when the phone closes the link, but not after closing it itself, which it
 * does when a start brought nothing for 45 s. From then on only a new Bluetooth connection helps,
 * and a press makes one (AA_RELINK). Music and spoken directions stop for that moment, so it's made
 * without a press only when all of this is true (linkDown):
 *  - the hotspot cut this phone's Android Auto off, and the car's own new start had its time;
 *  - the phone was connected for calls all the while (a phone that left makes its own connection when
 *    it's back) and the owner has neither turned it off nor disconnected it;
 *  - no session, and no call for LINK_MS: a call is waited for, however long it takes;
 *  - it's one of the AUTO_TRIES. A session starts their count again, so there is a second limit that
 *    it doesn't: one for each cut, AUTO_TRIES in QUIET_MS, and after one that brought no session
 *    none for QUIET_MS.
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
    /** connect(): Android Auto from the start, over a data link that is up; the phone's Bluetooth connection again */
    static final int AA_FRESH = 6, AA_RELINK = 7;
    /** connect(): AA_CONNECT for a car that may still say "connecting" for a start that lost its hotspot, and ignores a plain one */
    static final int AA_AGAIN = 8;
    /** connect(): the bridge's detach and attach; a new data link; open the data link, which is down */
    static final int CP_ATTACH = 3, CP_RELINK = 4, CP_DIAL = 5;

    /** the phone connected for calls, as it is now */
    static final class Phone {
        final String addr;
        final int kind;
        /** the car knows it for wireless projection, and the owner has that on: only then is there anything to do or say */
        boolean known;
        /** a connect can work: Android's data link is up and it asked for projection; the iPhone bridge is on */
        boolean ready;
        /** a try without a press is right: the owner's settings connect it by themselves (Android), its attach was lost (iPhone) */
        boolean wanted;
        /** iPhone: its attach may still bring CarPlay up: leave it alone */
        boolean starting;
        /** its data link is up */
        boolean linkUp;
        /** iPhone: its last attach went out before the hotspot was on, or lost it */
        boolean refused;
        /** Android: a call is on, over the car's Bluetooth */
        boolean calling;
        /** Android: the car's hands-free sound is open: a call, or the phone's assistant */
        boolean voice;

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

        /** the phone that projects over Wi-Fi now (its address and kind are all that counts), or null */
        Phone live();

        /** false: nothing was asked for (a call or a session is on, it's under way already, this car lacks the call) */
        boolean connect(Phone p, int way);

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
    /** a press: this long for the phone to open its data link itself; then for a new Bluetooth connection to bring it */
    static final long LINK_MS = 10000, BLUETOOTH_MS = 60000;
    /** the hotspot went off under a session: looked at every CUT_POLL_MS; one that still runs after CUT_MS goes on */
    static final long CUT_POLL_MS = 500, CUT_MS = 60000;
    /** the car's own new start of Android Auto after a session ended; given up by the car 45 s later */
    static final long CAR_AGAIN_MS = 3000, CAR_START_MS = 48000;
    /** a new Bluetooth connection that brought no data link: the button doesn't offer it again for this long */
    static final long NO_LINK_MS = 300000;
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
            POPUP_LINK = "%s lost its link to your phone. Tap Reconnect to connect Bluetooth again. Music stops for a moment.",
            RELINKING = "%s lost its link to your phone. Connecting Bluetooth again, music stops for a moment.",
            IN_CALL = "%s lost its link to your phone. After your call, tap Phone Projection, then Reconnect.",
            NO_LINK = "%s can't reach your phone. Turn Bluetooth off and on again on the phone.",
            HOME = "The car is using your home Wi-Fi, so %s can't connect now. It reconnects when the car leaves home Wi-Fi.",
            POPUP_BUSY = "HMG-API is busy with updates over your home Wi-Fi. Tap Reconnect again to switch anyway and start %s.",
            BUSY = "HMG-API is busy with updates over your home Wi-Fi. To switch anyway, tap Phone Projection, then Reconnect again.",
            SWITCHING = "Switching from home Wi-Fi…",
            CONNECTING = "Connecting %s…",
            NO_HOTSPOT = "The car's hotspot didn't start, so %s can't connect.",
            FAILED_AUTO = "%s didn't start. To try again, tap Phone Projection on the home screen.",
            FAILED = "%s didn't connect. Turn Bluetooth off and on again on the phone.";

    private static final int IDLE = 0, SETTLE = 1, HOTSPOT = 2, TRYING = 3, CUT = 4;

    private final Host host;
    private int state;
    /** bumped for every step, so a stale timer does nothing */
    private int gen;
    /** the hotspot as last heard: one try each time it turns on */
    private boolean on;
    /** this try was pressed for; the phone was asked; the new data link (iPhone) or Bluetooth connection (Android) was used up */
    private boolean pressed, asked, relinked;
    private int kind;
    /** the phone this try is for */
    private String addr;
    private long until, onAt, hotspotAsked, askedAt;
    /** the last "busy" and the last quiet failure (0: none) */
    private long busyAt, failedAt;
    /** the popup has said "busy", so the next press means it */
    private boolean busySaid;
    /** the Android phone whose data link was up before the hotspot came on: what it asked for then is lost */
    private String early;
    /** ...the same phone, also when its data link has closed since: told, once, that Android Auto didn't start */
    private String waiting;
    private long waitingAt;
    /** the phone whose session the hotspot went off under, until it projects again or its try is over */
    private Phone cut;
    /** when that session was seen to have ended (-1: not yet), when the hotspot came back, since when we watch */
    private long endedAt, backAt, cutAt;
    /** the car's own new start had a hotspot */
    private boolean ownStart;
    /** the cut phone wasn't connected all the while, its owner stopped it, or we stopped looking; it has had its new Bluetooth connection */
    private boolean left, cutRelinked;
    /** the cut phone is in a call; when that was last so, and when its data link was last seen down (-1: not yet) */
    private boolean inCall;
    private long callAt, downAt;
    /** new Bluetooth connections nobody pressed for, and since when; unlike tries, a session doesn't clear them */
    private int relinks;
    private long relinksAt;
    /** a start for an Android phone that the hotspot went off under may hang until then */
    private long stuckUntil;
    /** the Android phone was ready when the hotspot came back: one that got ready since then asked with the hotspot on */
    private boolean readyThen;
    /** the Android phone a new Bluetooth connection didn't help, and when */
    private String noLink;
    private long noLinkAt;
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
        boolean live = host.session();
        if (live) {
            tries = 0;
            if (cut != null && endedAt >= 0) {   // an old story
                drop("%s is up again");
                if (state == CUT) idle();
            }
        }
        if (up) {
            Phone p = host.phone();
            readyThen = p != null && p.ready;
            if (state != IDLE && state != CUT) return;   // a press is waiting for it
            backAt = host.now();
            if (cut != null && p != null && !p.addr.equals(cut.addr)) drop("another phone is connected now: %s isn't started again");
            if (cut != null) {   // kept with its data link down too: watched() says what becomes of it
                watch();
                return;
            }
            early = p != null && p.kind == ANDROID_AUTO && (p.ready || p.linkUp) ? p.addr : null;
            if (early != null) waiting = early;
            else if (p == null || !p.addr.equals(waiting) || backAt - waitingAt >= CUT_MS) waiting = null;
            settle(SETTLE_MS);
            return;
        }
        Phone here = live ? null : host.phone();
        if (here != null && here.kind == ANDROID_AUTO && here.ready && (here.wanted || state == TRYING)) stuckUntil = host.now() + TRY_MS;
        if (state == HOTSPOT) return;
        waitingAt = host.now();
        if (live || state != SETTLE && (state != TRYING || pressed)) waiting = null;
        if (state == SETTLE || state == TRYING) {
            host.log("the hotspot went off: this try ends");
            boolean tell = state == TRYING && pressed && !live;
            idle();
            if (tell) host.tell(words(NO_HOTSPOT, kind));
        }
        Phone p = live ? host.live() : null;
        if (p != null) {
            cut = p;
            endedAt = callAt = downAt = -1;
            ownStart = left = cutRelinked = inCall = false;
        }
        if (cut != null) watch();
    }

    /** the hotspot went off under this phone's session, or is back after that */
    private void watch() {
        state = CUT;
        cutAt = host.now();
        nextWatch();
    }

    private void nextWatch() {
        nextWatch(CUT_POLL_MS);
    }

    private void nextWatch(long ms) {
        after(ms, new Runnable() {
            @Override
            public void run() {
                watched();
            }
        });
    }

    /** the cut phone needs nothing more from us, or gets nothing more: always with the reason */
    private void drop(String why) {
        host.log(words(why, cut.kind));
        cut = null;
    }

    /** what a later look can't tell any more: the cut phone was away or its owner stopped it, was in a call, had its link down */
    private void seen(Phone p, long now) {
        if (p == null || !p.addr.equals(cut.addr)) {
            left = true;
        } else if (cut.kind == ANDROID_AUTO) {
            if (!p.known || !p.wanted) left = true;   // the car's own next request may set it again
            boolean call = p.calling || p.voice;
            if (call || inCall) callAt = now;
            inCall = call;
            if (!p.linkUp) downAt = now;
        }
    }

    private void watched() {
        long now = host.now();
        Phone p = host.phone();
        boolean aa = cut.kind == ANDROID_AUTO, same = p != null && p.addr.equals(cut.addr);
        seen(p, now);
        if (same && aa && !(p.known && p.wanted)) {
            drop("%s is turned off, or this phone is connected by hand: nothing by itself");
            idle();
            return;
        }
        if (host.session()) {
            if (endedAt < 0 && now - cutAt < CUT_MS) {
                nextWatch();
                return;
            }
            drop(endedAt < 0 ? "%s goes on, " + CUT_MS / 1000 + " s after the hotspot moved: left alone" : "%s is up again by itself");
            tries = 0;
            idle();
            return;
        }
        if (endedAt < 0) {
            endedAt = now;
            host.log(words("%s", cut.kind) + " ended with the hotspot: it's started again once that is back");
        }
        if (!on) {   // hotspot(true) goes on from here, however much later
            if (now - cutAt >= CUT_MS) {
                host.log("the hotspot stays off: waiting for it");
                left = true;   // nobody looks from now on
                idle();
            } else {
                nextWatch();
            }
            return;
        }
        long again = endedAt + CAR_AGAIN_MS;
        if (aa && now >= again && again >= backAt) ownStart = true;
        long due = Math.max(backAt, endedAt) + SETTLE_MS;
        if (aa && (ownStart || again >= backAt)) due = Math.max(due, again + CAR_START_MS);
        if (now < due) {
            nextWatch();
            return;
        }
        if (p == null || p.kind == ANDROID_AUTO && !p.ready && !p.linkUp) {   // the phone may be on its way back
            if (now - due < READY_MS) nextWatch();
            else linkDown(p, now);
            return;
        }
        if (p.starting || same && aa && !p.ready && downAt >= 0 && now - downAt < LINK_MS) {   // or its link has only just come up
            nextWatch();
            return;
        }
        idle();
        if (!same) {
            drop("another phone is connected now: no try for %s");
            return;
        }
        if (aa && p.ready && !readyThen) {
            drop("the phone asked for %s again by itself: left alone");
            return;
        }
        if (host.hotspot() != ON) {
            drop("the hotspot isn't on any more: no try for %s");
            return;
        }
        if (!aa && !lost(p)) {
            drop("%s was asked for again with the hotspot on: left alone");
            return;
        }
        byItself(p);
    }

    /** the hotspot is on again, but the cut phone's data link isn't back: a new Bluetooth connection, or the button */
    private void linkDown(Phone p, long now) {
        String down = "the hotspot is on again, but the phone's data link is down";
        if (left || p == null) {   // it connects by itself when it's back, and the car listens for it then
            idle();
            drop(down + ": it was away, its own connection comes first");
            return;
        }
        if (cut.kind == ANDROID_AUTO && callAt >= 0 && now - callAt < LINK_MS) {
            nextWatch(inCall ? LOOK_MS : CUT_POLL_MS);
            return;
        }
        idle();
        if (host.hotspot() != ON || host.homeWifi()) {
            drop(host.homeWifi() ? "home Wi-Fi has the radio: no try for %s" : "the hotspot isn't on any more: no try for %s");
            return;
        }
        if (now - relinksAt >= QUIET_MS) relinks = 0;
        if (cutRelinked || relinks >= AUTO_TRIES) {
            drop(down + ", and Bluetooth was connected again not long ago: left to the button");
            failedQuietly(p.kind);
            return;
        }
        if (!mayTry(p)) return;
        host.log(down + ": Bluetooth again (" + tries + " of " + AUTO_TRIES + ")");
        start(p, false);
        until = askedAt + BLUETOOTH_MS + TRY_MS;
        cutRelinked = true;
        if (!connect(p, AA_RELINK)) {
            refused(p);
            return;
        }
        if (relinks++ == 0) relinksAt = now;
        host.tell(words(RELINKING, kind));
        nextLook();
    }

    /** the new Bluetooth connection wasn't made, nothing was touched: this try ends here, not after a wait for it */
    private void refused(Phone p) {
        host.log("Bluetooth stays as it is: this try ends");
        boolean byHand = pressed;
        idle();
        cut = null;
        if (host.session()) return;
        if (byHand) host.tell(words(p.calling ? IN_CALL : FAILED_AUTO, kind));
        else failedQuietly(kind);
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
        Phone p = host.phone();
        boolean first = p != null && p.kind == ANDROID_AUTO && p.known && p.wanted && p.addr.equals(waiting);
        if (host.hotspot() != ON) {
            if (first) host.log("the hotspot isn't on any more: no try for Android Auto");
            return;
        }
        if (first && !p.linkUp) {
            early = null;   // from now on it asks with the hotspot on
            if (host.now() - backAt < SETTLE_MS + READY_MS) {   // it may open its data link again
                settle(POLL_MS);
                return;
            }
            host.log("the phone's data link closed before Android Auto was up, and stays down: left to the button");
            failedQuietly(p.kind);
            return;
        }
        if (first && early == null) host.log("the phone's data link is back: it asks for itself");
        if (p == null || !lost(p)) return;
        if (p.starting) {
            settle(POLL_MS);
            return;
        }
        byItself(p);
    }

    private void byItself(Phone p) {
        if (!mayTry(p)) return;
        host.log("the hotspot is on and " + words("%s", p.kind) + " lost its try: once more (" + tries + " of " + AUTO_TRIES + ")");
        begin(p, false);
    }

    /** one more of AUTO_TRIES for this phone, or none left */
    private boolean mayTry(Phone p) {
        long now = host.now();
        if (!p.addr.equals(triesFor) || now - triesAt >= QUIET_MS) tries = 0;
        if (tries >= AUTO_TRIES) {
            host.log("the hotspot is on again, but " + tries + " tries for " + words("%s", p.kind) + " brought nothing: left to the button");
            cut = null;
            failedQuietly(p.kind);
            return false;
        }
        if (tries++ == 0) {
            triesFor = p.addr;
            triesAt = now;
        }
        return true;
    }

    /**
     * This phone's own try came before the hotspot; one that asks with the hotspot on needs nothing
     * from us. Android: ready before the hotspot, or its data link up all the while and still not ready.
     */
    private boolean lost(Phone p) {
        return p.known && p.wanted && (p.kind == CARPLAY ? p.ready : p.addr.equals(early) && (readyThen ? p.ready : p.linkUp && !p.ready));
    }

    /** Reconnect was tapped */
    synchronized void press() {
        if (state == HOTSPOT || state == TRYING) {
            host.log("Reconnect tapped: already trying");
            return;
        }
        if (host.session()) {
            host.log("Reconnect tapped: a phone is already projecting");
            return;
        }
        idle();   // a press comes before a try that is still settling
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
            cut = null;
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
        start(p, byHand);
        if (!byHand && p.kind == ANDROID_AUTO && (stuck() || !p.ready)) ask(p, AA_FRESH);
        else if (p.kind == ANDROID_AUTO && !p.ready) host.log("Android Auto: waiting for the phone's data link");
        else if (p.kind == ANDROID_AUTO && byHand && stuck()) ask(p, AA_AGAIN);
        else ask(p, way(p, pressed));
        nextLook();
    }

    private void start(Phone p, boolean byHand) {
        state = TRYING;
        pressed = byHand;
        kind = p.kind;
        addr = p.addr;
        asked = false;
        relinked = false;
        askedAt = host.now();
        until = askedAt + TRY_MS;
    }

    /** the car may still say "connecting" for a start that came to nothing without the hotspot */
    private boolean stuck() {
        return readyThen && (cut != null || host.now() < stuckUntil);
    }

    private void ask(Phone p, int way) {
        asked = true;
        askedAt = host.now();
        until = askedAt + TRY_MS;
        if (p.starting) {
            host.log("CarPlay was asked for a moment ago: waiting for that first");
            return;
        }
        if (!connect(p, way)) until = askedAt;   // nothing was asked: the next look ends this try
    }

    private boolean connect(Phone p, int way) {
        if (way == CP_RELINK || way == CP_DIAL || way == AA_RELINK) relinked = true;
        return host.connect(p, way);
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
            cut = null;
            noLink = null;
            idle();
            return;
        }
        long now = host.now();
        Phone p = host.phone();
        if (p != null && !p.addr.equals(addr)) {   // another phone took over: it has its own connection to make
            host.log("another phone is connected now: this try ends");
            cut = null;
            idle();
            return;
        }
        if (cut != null) seen(p, now);
        if (now >= until) {
            if (closed(p)) return;
            failed(p);
            return;
        }
        if ((pressed || relinked && kind == ANDROID_AUTO) && !asked) {
            if (!link(p, now)) return;
        } else if (pressed && p != null && p.known && kind == CARPLAY && !p.starting && now - askedAt >= RELINK_MS && !(relinked && p.linkUp)) {
            // one new link; a link that's down is opened each time (it can close long after it was asked to)
            askedAt = now;
            connect(p, p.linkUp ? CP_RELINK : CP_DIAL);
        }
        nextLook();
    }

    /** an Android phone that isn't ready, after a press or a new Bluetooth connection: its data link (p null: Bluetooth is connecting again); false: this try is over */
    private boolean link(Phone p, long now) {
        boolean known = p != null && p.known;
        if (known && p.ready) {
            if (pressed) {
                ask(p, AA_CONNECT);
            } else {   // as on any drive
                host.log("Android Auto: the phone's data link is back, it asks for itself");
                asked = true;
                until = now + TRY_MS;
            }
            return true;
        }
        if (now - askedAt < (relinked ? BLUETOOTH_MS : known ? LINK_MS : READY_MS)) return true;
        if (known && p.linkUp) {
            ask(p, AA_FRESH);
            return true;
        }
        if (known && !relinked && !p.calling) {
            host.log("Android Auto: the phone's data link is down: Bluetooth again");
            askedAt = now;
            until = now + BLUETOOTH_MS + TRY_MS;
            if (connect(p, AA_RELINK)) return true;
            refused(p);
            return false;
        }
        host.log("Android Auto: the phone's data link stayed down");
        idle();
        cut = null;
        if (relinked && known) {
            noLink = p.addr;
            noLinkAt = now;
        }
        if (!pressed) {
            relinkFailed();
            if (p != null && !known) return false;   // turned off meanwhile
        }
        host.tell(words(known && !relinked ? IN_CALL : NO_LINK, kind));
        return false;
    }

    /** our own try after a cut brought nothing, and the car has closed the data link over it: the same as a link that never came back */
    private boolean closed(Phone p) {
        if (cut == null || pressed || relinked || left || kind != ANDROID_AUTO || p == null || p.ready || p.linkUp) return false;
        host.log("Android Auto didn't start in " + TRY_MS / 1000 + " s, and its data link is down now");
        watch();
        return true;
    }

    private void failed(Phone p) {
        host.log(words("%s", kind) + " didn't start in " + TRY_MS / 1000 + " s");
        boolean byHand = pressed;
        idle();
        cut = null;
        if (byHand) {
            // the button has more to offer an Android phone: a new Bluetooth connection
            host.tell(words(kind == ANDROID_AUTO && !relinked ? FAILED_AUTO : FAILED, kind));
        } else if (p != null) {   // no phone: it left, nothing to say
            if (relinked && kind == ANDROID_AUTO) relinkFailed();
            failedQuietly(kind);
        }
    }

    /** a new Bluetooth connection didn't help: none by itself for QUIET_MS */
    private void relinkFailed() {
        relinks = AUTO_TRIES;
        relinksAt = host.now();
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
        boolean link = p.kind == CARPLAY || p.ready || p.linkUp;
        if (state == HOTSPOT || state == TRYING || state == SETTLE && lost(p)
                || state == CUT && on && link && p.wanted && p.addr.equals(cut.addr)) return say(POPUP_TRYING, p, false);
        if (host.homeWifi()) {
            if (!host.canTake()) return say(HOME, p, false);
            busySaid = busyAt != 0 && host.now() - busyAt <= BUSY_MS;
            return say(busySaid ? POPUP_BUSY : POPUP_HOME, p, true);
        }
        if (p.starting) return say(POPUP_TRYING, p, false);
        if (link) {
            if (p.addr.equals(noLink)) noLink = null;
            return say(POPUP, p, true);
        }
        if (p.calling) return say(IN_CALL, p, false);
        if (p.addr.equals(noLink) && host.now() - noLinkAt < NO_LINK_MS) return say(NO_LINK, p, false);
        return say(POPUP_LINK, p, true);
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
