package hmgapi.mods.wireless;

/**
 * The car's Bluetooth manager calls that GPM makes and needs nothing back from, run one at a time,
 * in the order made, on a thread of their own (AaBtcm has the car's side). Plain Java, so the
 * host test can run it with a slow fake call.
 *
 * offer() is the hook's whole decision: true means the call is queued and the caller goes on at
 * once; false means let the original run here, which is what happens on the worker itself (the
 * queued call re-enters the hooked method through reflection) and when nothing could be queued.
 */
final class BtcmQueue {
    /** a call taking this long or more gets a log line */
    static final long SLOW_MS = 1000;

    /** where the calls run: a single FIFO thread */
    interface Worker {
        /** false when it can't take the call (the caller then runs it itself) */
        boolean post(Runnable r);

        boolean onWorker();
    }

    /** the real call, made on the worker */
    interface Call {
        void run(Object self, Object[] args) throws Throwable;
    }

    interface Out {
        long now();

        void log(String line);

        void error(String what, Throwable t);
    }

    private final Worker worker;
    private final Out out;
    private final Call call;
    private final Object lock = new Object();
    /** queued or running */
    private int waiting;

    BtcmQueue(Worker worker, Call call, Out out) {
        this.worker = worker;
        this.call = call;
        this.out = out;
    }

    /** "connected=true, reason 0" for IbtcmSetupConnectivityConnectionStatus(type, status, reason) */
    static String describe(Object[] a) {
        if (a == null || a.length < 3) return "?";
        return "connected=" + a[1] + ", reason " + a[2];
    }

    boolean offer(final Object self, Object[] args) {
        if (worker.onWorker()) return false;   // the queued call itself: the original runs
        final Object[] a = args.clone();
        synchronized (lock) {
            waiting++;
        }
        boolean posted;
        try {
            posted = worker.post(new Runnable() {
                @Override
                public void run() {
                    runNow(self, a);
                }
            });
        } catch (Throwable t) {
            posted = false;
        }
        if (!posted) {
            synchronized (lock) {
                waiting--;
            }
        }
        return posted;
    }

    private void runNow(Object self, Object[] a) {
        String what = describe(a);
        long t0 = out.now();
        try {
            call.run(self, a);
        } catch (Throwable t) {
            out.error("Android Auto: the Bluetooth manager's connectivity status (" + what + ")", t);
        } finally {
            long ms = out.now() - t0;
            int left;
            synchronized (lock) {
                left = --waiting;
            }
            if (ms >= SLOW_MS) {
                out.log("Android Auto: the car's Bluetooth manager took " + ms + " ms for the connectivity status ("
                        + what + "), off GPM's reader thread" + (left > 0 ? "; " + left + " more queued" : ""));
            }
        }
    }

    /** queued or running (for the test) */
    int waiting() {
        synchronized (lock) {
            return waiting;
        }
    }
}
