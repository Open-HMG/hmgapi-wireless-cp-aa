package android.os;

import java.util.ArrayList;
import java.util.List;

/** one queue on a fake clock */
public final class Handler {
    public static long now = 1000000;
    private static final List<Object[]> queue = new ArrayList<Object[]>();

    public Handler(Looper looper) {}

    public boolean post(Runnable r) {
        return postDelayed(r, 0);
    }

    public boolean postDelayed(Runnable r, long ms) {
        return queue.add(new Object[] { now + ms, r });
    }

    public void removeCallbacks(Runnable r) {
        for (int k = queue.size(); k-- > 0; ) if (queue.get(k)[1] == r) queue.remove(k);
    }

    public static void clear() {
        queue.clear();
    }

    public static void run(long ms) {
        long end = now + ms;
        while (true) {
            Object[] next = null;
            for (Object[] t : queue) if ((Long) t[0] <= end && (next == null || (Long) t[0] < (Long) next[0])) next = t;
            if (next == null) break;
            queue.remove(next);
            now = Math.max(now, (Long) next[0]);
            ((Runnable) next[1]).run();
        }
        now = end;
    }
}
