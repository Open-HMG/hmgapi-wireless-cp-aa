package android.os;

import java.util.concurrent.LinkedBlockingQueue;

public final class Handler {
    public static final LinkedBlockingQueue<Runnable> queued = new LinkedBlockingQueue<Runnable>();

    public Handler(Looper looper) {}
    public boolean post(Runnable task) { return queued.add(task); }
    public boolean postDelayed(Runnable task, long millis) { return queued.add(task); }
    public void removeCallbacks(Runnable task) { queued.remove(task); }
}
