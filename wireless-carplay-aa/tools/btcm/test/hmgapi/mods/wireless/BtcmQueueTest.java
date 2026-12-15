package hmgapi.mods.wireless;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * BtcmQueue with a fake slow Bluetooth manager. The fake "hooked method" is what the car runs: the
 * hook's offer(), and the original when offer() says no; the worker's real call goes through it
 * again, as Method.invoke on a hooked method does on the car.
 */
public final class BtcmQueueTest {
    static int pass, fail;

    static void check(boolean ok, String what) {
        if (ok) { pass++; System.out.println("ok    " + what); } else { fail++; System.out.println("FAIL  " + what); }
    }

    /** a single FIFO thread, like the car's HandlerThread */
    static final class FifoWorker implements BtcmQueue.Worker {
        final LinkedBlockingQueue<Runnable> q = new LinkedBlockingQueue<Runnable>();
        final Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    while (true) q.take().run();
                } catch (InterruptedException e) {
                    // test over
                }
            }
        }, "fake-btcm-worker");
        boolean refuse;

        FifoWorker() {
            t.setDaemon(true);
            t.start();
        }

        @Override
        public boolean post(Runnable r) {
            return !refuse && q.offer(r);
        }

        @Override
        public boolean onWorker() {
            return Thread.currentThread() == t;
        }
    }

    /** the fake BTCM: how long each call takes, what ran, on which thread */
    static final List<String> ran = Collections.synchronizedList(new ArrayList<String>());
    static final List<Thread> ranOn = Collections.synchronizedList(new ArrayList<Thread>());
    static final List<String> logs = Collections.synchronizedList(new ArrayList<String>());
    static final List<String> errors = Collections.synchronizedList(new ArrayList<String>());
    static volatile long delayMs;

    static void original(Object[] a) throws Exception {
        if (Integer.valueOf(99).equals(a[2])) throw new IllegalStateException("fake binder failure");
        Thread.sleep(delayMs);
        ran.add(String.valueOf(a[1]));
        ranOn.add(Thread.currentThread());
    }

    static BtcmQueue q;

    /** the hooked method on the car: the hook first, the original when the hook lets it through */
    static void hooked(Object self, Object[] a) throws Throwable {
        if (q.offer(self, a)) return;   // p.setResult(null): GPM's thread goes on
        original(a);
    }

    /** stock GPM: no hook, the caller waits */
    static void stock(Object self, Object[] a) throws Throwable {
        original(a);
    }

    interface Target {
        void call(Object self, Object[] a) throws Throwable;
    }

    /** how long the caller (GPM's reader thread) was held */
    static long held(Target t, boolean status) throws Throwable {
        long t0 = System.nanoTime();
        t.call(new Object(), new Object[] {1, status, 0});
        return (System.nanoTime() - t0) / 1000000;
    }

    static boolean drain(long ms) throws InterruptedException {
        long end = System.currentTimeMillis() + ms;
        while (q.waiting() > 0 && System.currentTimeMillis() < end) Thread.sleep(10);
        return q.waiting() == 0;
    }

    static final long AT_ONCE_MS = 200, SLOW = 1200;

    public static void main(String[] args) throws Throwable {
        final FifoWorker w = new FifoWorker();
        q = new BtcmQueue(w, new BtcmQueue.Call() {
            @Override
            public void run(Object self, Object[] a) throws Throwable {
                hooked(self, a);   // reflection on a hooked method comes back through the hook
            }
        }, new BtcmQueue.Out() {
            @Override
            public long now() {
                return System.nanoTime() / 1000000;
            }

            @Override
            public void log(String line) {
                logs.add(line);
            }

            @Override
            public void error(String what, Throwable t) {
                errors.add(what + ": " + t);
            }
        });

        // a slow call: the hook returns at once, the call still running
        delayMs = SLOW;
        long t1 = held(new Target() { public void call(Object s, Object[] a) throws Throwable { hooked(s, a); } }, true);
        check(t1 < AT_ONCE_MS, "the hook returns at once while a " + SLOW + " ms call runs (" + t1 + " ms)");
        check(ran.isEmpty() && q.waiting() == 1, "the call is still running when the hook has returned");
        // the session's end (false) while true still runs: also at once, and after true
        long t2 = held(new Target() { public void call(Object s, Object[] a) throws Throwable { hooked(s, a); } }, false);
        check(t2 < AT_ONCE_MS, "a second call while the first runs returns at once too (" + t2 + " ms)");
        check(q.waiting() == 2, "both queued or running");
        check(drain(4 * SLOW), "both done");
        check(ran.equals(java.util.Arrays.asList("true", "false")), "order kept: true then false (" + ran + ")");
        check(ranOn.size() == 2 && ranOn.get(0) == w.t && ranOn.get(1) == w.t, "the real call ran on the worker, once each (re-entry let through)");
        check(logs.size() == 2 && logs.get(0).contains("took ") && logs.get(0).contains("connected=true")
                && logs.get(0).contains("1 more queued"), "a call of 1 s or more: logged (" + (logs.isEmpty() ? "" : logs.get(0)) + ")");

        // a fast call: no line
        ran.clear(); ranOn.clear(); logs.clear();
        delayMs = 30;
        hooked(new Object(), new Object[] {1, true, 0});
        check(drain(2000) && ran.size() == 1 && logs.isEmpty(), "a call under 1 s: no line");

        // many calls in a row: all in order
        ran.clear(); ranOn.clear();
        delayMs = 5;
        for (int i = 0; i < 20; i++) hooked(new Object(), new Object[] {1, i % 2 == 0, 0});
        drain(3000);
        boolean alt = ran.size() == 20;
        for (int i = 0; alt && i < 20; i++) alt = ran.get(i).equals(String.valueOf(i % 2 == 0));
        check(alt, "20 calls in a row: all made, in the order made");

        // the binder failing: logged, the next call still made
        ran.clear(); errors.clear();
        hooked(new Object(), new Object[] {1, true, 99});
        hooked(new Object(), new Object[] {1, false, 0});
        check(drain(2000) && errors.size() == 1 && ran.equals(java.util.Arrays.asList("false")), "a call that throws: logged, the next one still made");

        // the worker refusing: the caller makes the call itself (stock), nothing left counted
        ran.clear();
        w.refuse = true;
        delayMs = 300;
        long t3 = held(new Target() { public void call(Object s, Object[] a) throws Throwable { hooked(s, a); } }, true);
        check(t3 >= 300 && ran.size() == 1 && ranOn.get(ranOn.size() - 1) == Thread.currentThread() && q.waiting() == 0,
                "the worker can't take it: the call is made here, as stock (" + t3 + " ms)");
        w.refuse = false;

        // must-fail control: stock GPM (no hook) holds the caller for the whole call, and the
        // check above catches it
        delayMs = SLOW;
        long t4 = held(new Target() { public void call(Object s, Object[] a) throws Throwable { stock(s, a); } }, true);
        check(!(t4 < AT_ONCE_MS), "control: stock (synchronous) fails the at-once check (held " + t4 + " ms)");

        System.out.println("BtcmQueue: " + pass + " ok, " + fail + " failed");
        if (fail > 0) throw new AssertionError("failed");
    }
}
