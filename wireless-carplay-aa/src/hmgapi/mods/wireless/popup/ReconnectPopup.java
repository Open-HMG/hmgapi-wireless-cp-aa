package hmgapi.mods.wireless.popup;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import java.lang.reflect.Field;

import hmgapi.hook.LoadedApp;
import hmgapi.hook.ModContext;

/**
 * The car's "connect a phone" popup (the home screen's Phone Projection tile, nothing
 * connected), in its own app: when the owner's phone is on Bluetooth but Android Auto or CarPlay
 * isn't running, it says so and has a Reconnect button next to its OK.
 *
 * Only the words and the button are here. What to show comes from the mod's part in DiPO
 * (dipo.ReconnectHost: this app may not touch the hotspot), asked for while the popup is up:
 * again every AGAIN_MS, since things change and the car builds its dialog again when day turns to
 * night. No answer, or a dialog that isn't as expected: the car's own popup, unchanged. The
 * dialog stays the car's, so everything that closes it still does. The popup's other form, with
 * two buttons (projection is off in the owner's settings), is left alone.
 */
public final class ReconnectPopup {
    /** the same words in dipo.ReconnectHost (an app part can't refer to another part's classes) */
    private static final String ASK = "hmgapi.mods.wireless.RECONNECT_ASK", ANSWER = "hmgapi.mods.wireless.RECONNECT_ANSWER",
            PRESS = "hmgapi.mods.wireless.RECONNECT", TEXT = "text", BUTTON = "button";
    private static final String DIPO = "com.daudio.app.dipo", POPUP = "com.mobis.system.MicomSystemPopup";
    /** answers only from an app that holds this, as DiPO does */
    private static final String FROM_DIPO = "android.permission.BLUETOOTH_PRIVILEGED";
    private static final String LABEL = "Reconnect";
    private static final long SOON_MS = 500, AGAIN_MS = 2000;

    private final ModContext mod;
    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Activity popup;
    /** the dialog we changed, and the car's own sentence in it */
    private AlertDialog ours;
    private CharSequence stock;
    private boolean logged;

    private final Runnable again = new Runnable() {
        @Override
        public void run() {
            if (!mod.enabled()) {   // turned off meanwhile: DiPO doesn't answer any more
                try {
                    show(null, false);
                } catch (Throwable t) {
                    once("the car's own words back", t);
                }
                return;
            }
            ask();
            main.postDelayed(this, AGAIN_MS);
        }
    };

    private final BroadcastReceiver answers = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (popup == null) return;
            try {
                show(i.getStringExtra(TEXT), i.getBooleanExtra(BUTTON, false));
            } catch (Throwable t) {
                once("the car's popup stays as it is", t);
            }
        }
    };

    /** Wireless.appLoaded, in the popup's app */
    public static void start(ModContext mod, LoadedApp app) {
        if (!(app.context instanceof Application)) {
            mod.log("reconnect: no application here, the car's popup stays as it is");
            return;
        }
        new ReconnectPopup(mod, app.context).watch((Application) app.context);
    }

    private ReconnectPopup(ModContext mod, Context app) {
        this.mod = mod;
        this.app = app;
    }

    private void watch(Application a) {
        a.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityResumed(Activity act) {
                if (!POPUP.equals(act.getClass().getName()) || !mod.enabled()) return;
                if (popup == null) app.registerReceiver(answers, new IntentFilter(ANSWER), FROM_DIPO, main);
                popup = act;
                main.removeCallbacks(again);
                ask();
                main.postDelayed(again, SOON_MS);   // the first answer can be there before the dialog is
            }

            @Override
            public void onActivityPaused(Activity act) {
                if (popup != act) return;
                popup = null;
                ours = null;
                stock = null;
                main.removeCallbacks(again);
                app.unregisterReceiver(answers);
            }

            @Override
            public void onActivityCreated(Activity act, Bundle b) {}

            @Override
            public void onActivityStarted(Activity act) {}

            @Override
            public void onActivityStopped(Activity act) {}

            @Override
            public void onActivitySaveInstanceState(Activity act, Bundle b) {}

            @Override
            public void onActivityDestroyed(Activity act) {}
        });
        mod.log("reconnect: the car's \"connect a phone\" popup is watched");
    }

    private void ask() {
        send(ASK);
    }

    private void send(String action) {
        try {
            Intent i = new Intent(action);
            i.setPackage(DIPO);
            i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND | Intent.FLAG_RECEIVER_REGISTERED_ONLY);
            app.sendBroadcast(i);
        } catch (Throwable t) {
            once(action, t);
        }
    }

    /** text null: nothing to say (any more), the car's own words */
    private void show(String text, boolean button) throws Exception {
        AlertDialog d = dialog(popup);
        if (d == null || !d.isShowing()) return;
        Button ok = d.getButton(DialogInterface.BUTTON_NEGATIVE), extra = d.getButton(DialogInterface.BUTTON_POSITIVE);
        TextView message = (TextView) d.findViewById(android.R.id.message);
        if (ok == null || extra == null || message == null) {
            once("the car's popup isn't as expected, it stays as it is", null);
            return;
        }
        if (d != ours) {
            // the one-button form only: its OK is the negative button
            if (text == null || ok.getVisibility() != View.VISIBLE || extra.getVisibility() == View.VISIBLE) return;
            ours = d;
            stock = message.getText();
        }
        CharSequence want = text == null ? stock : text;
        if (!want.toString().contentEquals(message.getText())) d.setMessage(want);
        boolean has = extra.getVisibility() == View.VISIBLE;
        if (button == has) return;
        if (button) {
            d.setButton(DialogInterface.BUTTON_POSITIVE, LABEL, new DialogInterface.OnClickListener() {
                private boolean sent;

                @Override
                public void onClick(DialogInterface dialog, int which) {
                    if (sent) return;   // a double tap's second click
                    sent = true;
                    send(PRESS);   // the dialog then closes as for its own buttons
                }
            });
            extra.setText(LABEL);
        }
        extra.setVisibility(button ? View.VISIBLE : View.GONE);
        // the gap the car's two-button form has between them
        int id = popup.getResources().getIdentifier("button1RightSpacer", "id", "android");
        View gap = id == 0 ? null : d.findViewById(id);
        if (gap != null) gap.setVisibility(button ? View.VISIBLE : View.GONE);
    }

    /** the activity's one field of type AlertDialog, whatever its name in this build */
    private static AlertDialog dialog(Activity a) throws Exception {
        for (Field f : a.getClass().getDeclaredFields()) {
            if (f.getType() != AlertDialog.class) continue;
            f.setAccessible(true);
            return (AlertDialog) f.get(a);
        }
        return null;
    }

    private void once(String what, Throwable t) {
        if (logged) return;
        logged = true;
        if (t == null) mod.log("reconnect: " + what);
        else mod.error("reconnect: " + what, t);
    }
}
