package hmgapi.mods.wireless.dipo;

import android.os.Handler;
import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

final class TxWatchTest {
    public static void main(String[] args) throws Exception {
        Method start = Bridge.class.getDeclaredMethod("txWatch");
        start.setAccessible(true);
        Bridge.sCpClient = true;
        start.invoke(null);
        Runnable tick = Handler.queued.remove();
        Bridge.sCpClient = false;
        AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
        Thread old = new Thread(tick, "old sender watch");
        old.setUncaughtExceptionHandler((thread, error) -> failure.set(error));
        synchronized (Bridge.class) {
            old.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (old.isAlive() && old.getState() != Thread.State.BLOCKED && System.nanoTime() < deadline) {
                Thread.yield();
            }
            check(old.getState() == Thread.State.BLOCKED, "old watch reaches the retirement monitor");
            Bridge.sCpClient = true;
            start.invoke(null);
        }
        old.join(3000);
        check(!old.isAlive() && failure.get() == null, "old watch finishes its scheduling decision");
        check(Handler.queued.size() == 1, "the replacement client must have exactly one scheduled watch");
        start.invoke(null);
        check(Handler.queued.size() == 1, "repeated admission does not start duplicate watches");
        Bridge.sCpClient = false;
        Handler.queued.remove().run();
        check(Handler.queued.isEmpty(), "idle watch retires without reposting");
        Bridge.sCpClient = true;
        start.invoke(null);
        check(Handler.queued.size() == 1, "a client can start a fresh watch after retirement");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        System.out.println("ok    " + message);
    }
}
