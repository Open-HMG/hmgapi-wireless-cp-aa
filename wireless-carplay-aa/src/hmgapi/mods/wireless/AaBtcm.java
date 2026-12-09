package hmgapi.mods.wireless;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import hmgapi.hook.LoadedApp;
import hmgapi.hook.MethodHook;
import hmgapi.hook.ModContext;
import hmgapi.hook.Points;

/**
 * Android Auto's Bluetooth pairing request no longer holds up the wireless session (#132).
 *
 * About 2 minutes into each wireless session the phone sends Android Auto's routine Bluetooth
 * pairing request. Stock GPM answers it on the session's reader thread (the one that also reads
 * the phone's ping replies, audio and video): BluetoothEndpoint.onPairingRequest, then
 * GalReceiverService.pairingRequestFromBluetoothExplorer, then the Bluetooth helper's
 * IbtcmSetupConnectivityConnectionStatus(1, true, 0), a synchronous binder call into the car's
 * Bluetooth manager (com.android.bluetooth). When the manager is busy paging phones that aren't
 * there, that call took 5.7 to 12.5 s on a Creta Electric; the ping reply sat unread and GPM's
 * own 3 s ping timer ended the session. The call is void and GPM reads nothing back from it: the
 * "delayed pairing" answer GPM sends 1 s later is a fixed message, and the manager's own answer
 * comes later as a broadcast. At the session's end GPM makes the same call with false from its
 * main thread, which then waited for the stuck true call as well.
 *
 * So each call goes to one thread of its own (BtcmQueue: in order, so true then false stay in
 * order) and GPM's thread goes on at once. A log line when a call takes 1 s or more. The worker
 * makes the call through reflection, which comes back through this hook: on the worker the hook
 * lets the original run. A car whose map lacks the point keeps GPM's own behaviour.
 */
final class AaBtcm {
    static final String POINT = "gpm.btcm.connectivity_status";

    private AaBtcm() {}

    static void gpm(final ModContext mod, LoadedApp app) {
        if (!Wireless.GPM.equals(app.processName)) return;
        if (!Points.has(POINT)) {
            mod.log("Android Auto: this car's map has no " + POINT + ", so GPM waits for the Bluetooth manager as stock");
            return;
        }
        final HandlerThread thread = new HandlerThread("hmgapi-aa-btcm");
        try {
            final Method real = Points.method(app.classLoader, POINT);
            if (real.getReturnType() != void.class) throw new IllegalStateException(POINT + " isn't void here");
            thread.start();
            final Handler h = new Handler(thread.getLooper());
            final BtcmQueue q = new BtcmQueue(new BtcmQueue.Worker() {
                @Override
                public boolean post(Runnable r) {
                    return h.post(r);
                }

                @Override
                public boolean onWorker() {
                    return Thread.currentThread() == thread;
                }
            }, new BtcmQueue.Call() {
                @Override
                public void run(Object self, Object[] args) throws Throwable {
                    try {
                        real.invoke(self, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                }
            }, new BtcmQueue.Out() {
                @Override
                public long now() {
                    return SystemClock.elapsedRealtime();
                }

                @Override
                public void log(String line) {
                    mod.log(line);
                }

                @Override
                public void error(String what, Throwable t) {
                    mod.error(what, t);
                }
            });
            mod.hook(app.classLoader, POINT, new MethodHook() {
                @Override
                protected void beforeHookedMethod(Param p) {
                    if (q.offer(p.thisObject, p.args)) p.setResult(null);
                }
            });
        } catch (Throwable t) {
            thread.quit();
            mod.error("Android Auto: the Bluetooth manager's connectivity status stays on GPM's thread", t);
            return;
        }
        mod.log("Android Auto: the Bluetooth manager's connectivity status runs on its own thread (GPM doesn't wait for it)");
    }
}
