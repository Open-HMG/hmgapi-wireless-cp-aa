package hmgapi.mods.wireless.popup;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Intent;
import android.os.Handler;
import android.view.View;

import com.mobis.system.MicomSystemPopup;

import hmgapi.hook.LoadedApp;
import hmgapi.hook.ModContext;

/** popup/ReconnectPopup: what it does to the car's dialog, and what it leaves alone. */
public final class PopupTest {
    static final String STOCK = "Connect a phone", ASK = "com.daudio.app.dipo hmgapi.mods.wireless.RECONNECT_ASK";
    static int fail, oks;

    static void eq(String what, Object want, Object got) {
        boolean ok = want.equals(got);
        System.out.println((ok ? "ok    " : "FAIL  ") + what + (ok ? "" : " (wanted " + want + ", got " + got + ")"));
        if (ok) oks++;
        else fail = 1;
    }

    static final Application app = new Application();
    static final ModContext mod = new ModContext();

    static void answer(String text, boolean button) {
        app.receiver.onReceive(app, text == null ? new Intent("x") : new Intent("x").putExtra("text", text).putExtra("button", button));
    }

    static String look(AlertDialog d) {
        boolean two = d.extra.getVisibility() == View.VISIBLE;
        return d.message.getText() + (two ? " [" + d.extra.getText() + "]" : "") + (two == (d.gap.getVisibility() == View.VISIBLE) ? "" : " gap?");
    }

    public static void main(String[] a) {
        ReconnectPopup.start(mod, new LoadedApp(app));
        app.callbacks.onActivityResumed(new Activity());
        eq("another screen of that app: nothing asked", "[]", app.sent.toString());
        MicomSystemPopup p = new MicomSystemPopup();
        app.callbacks.onActivityResumed(p);
        eq("the popup: asks at once", "[" + ASK + "]", app.sent.toString());
        eq("...answers only from an app with DiPO's permission", "hmgapi.mods.wireless.RECONNECT_ANSWER android.permission.BLUETOOTH_PRIVILEGED",
                app.action + " " + app.permission);
        answer("early", true);
        eq("an answer before the dialog: no harm", 0, mod.errors);
        Handler.run(4600);
        eq("...asked again at 0.5 s, then every 2 s", 4, app.sent.size());
        AlertDialog d = new AlertDialog(STOCK, false);
        p.show(d);
        answer(null, false);
        eq("nothing to say: the car's popup", STOCK + " 0", look(d) + " " + d.set);
        answer("Tap it", true);
        eq("text and button", "Tap it [Reconnect]", look(d));
        answer("Tap it", true);
        eq("the same again: not drawn again", 1, d.set);
        app.sent.clear();
        d.press.onClick(d, -1);
        d.press.onClick(d, -1);
        eq("the button asks DiPO, once for a double tap", "[com.daudio.app.dipo hmgapi.mods.wireless.RECONNECT]", app.sent.toString());
        answer("Trying", false);
        eq("text without a button", "Trying", look(d));
        answer("Tap it", true);
        answer(null, false);
        eq("nothing to say any more: the car's words back", STOCK, look(d));
        AlertDialog night = new AlertDialog(STOCK, false);
        p.show(night);
        answer("Tap it", true);
        eq("a dialog built again (day to night): changed too", "Tap it [Reconnect]", look(night));
        AlertDialog two = new AlertDialog(STOCK, true);
        p.show(two);
        answer("Tap it", true);
        eq("the car's own two-button form: left alone", STOCK + " [] 0", look(two) + " " + two.set);
        AlertDialog gone = new AlertDialog(STOCK, false);
        gone.showing = false;
        p.show(gone);
        answer("Tap it", true);
        eq("a closed dialog: left alone", STOCK, look(gone));
        AlertDialog off = new AlertDialog(STOCK, false);
        p.show(off);
        answer("Tap it", true);
        mod.on = false;
        app.sent.clear();
        Handler.run(4000);
        eq("the mod is turned off under an open popup: the car's words back, no more asking", STOCK + " []", look(off) + " " + app.sent);
        mod.on = true;
        app.callbacks.onActivityPaused(p);
        app.callbacks.onActivityResumed(p);
        app.callbacks.onActivityPaused(p);
        app.sent.clear();
        Handler.run(20000);
        eq("closed: no more asking, no receiver", "[] true", app.sent + " " + (app.receiver == null));
        app.callbacks.onActivityResumed(p);
        app.callbacks.onActivityPaused(p);
        mod.on = false;
        app.sent.clear();
        app.callbacks.onActivityResumed(p);
        app.callbacks.onActivityPaused(p);
        eq("the mod is off: nothing", "[]", app.sent.toString());
        eq("no errors", 0, mod.errors);
        System.out.println(oks + " ok, " + (fail == 0 ? "0 failed" : "FAILED"));
        System.exit(fail);
    }
}
