package hmgapi.mods.wireless.popup;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Intent;
import android.os.Handler;
import android.provider.Settings;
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

    static final String USB = "phoneprojection_setting_enable_usb_cable", WIRELESS = "phoneprojection_setting_enable_wireless";

    /** "Settings | Reconnect | Close", the buttons as shown, and the text */
    static String buttons(AlertDialog d) {
        String s = d.extra.getVisibility() == View.VISIBLE ? d.extra.getText() + (d.gap.getVisibility() == View.VISIBLE ? " | " : " ") : "";
        if (d.third.getVisibility() == View.VISIBLE) s += d.third.getText() + (d.thirdGap.getVisibility() == View.VISIBLE ? " | " : " ");
        return d.message.getText() + ": " + s + d.ok.getText();
    }

    /** the car's two-button popup, answered with text and button, for a profile with these settings (null: never written) */
    static AlertDialog two(MicomSystemPopup p, int profile, String suffix, String usb, String wireless) {
        Settings.System.values.clear();
        if (usb != null) Settings.System.values.put(USB + suffix, usb);
        if (wireless != null) Settings.System.values.put(WIRELESS + suffix, wireless);
        mod.profile = profile;
        AlertDialog d = new AlertDialog(STOCK, true);
        p.show(d);
        answer("Tap it", true);
        return d;
    }

    static void twoButtons(MicomSystemPopup p) {
        String ours = "Tap it: Settings | Reconnect | Close", car = STOCK + ": Settings | Close";
        AlertDialog d = two(p, -2, "", null, null);
        eq("the two-button form, its settings never written: Reconnect between the car's own", ours, buttons(d));
        eq("...neither of those is taken over", -3, d.place);
        app.sent.clear();
        d.press.onClick(d, -3);
        eq("...it asks DiPO", "[com.daudio.app.dipo hmgapi.mods.wireless.RECONNECT]", app.sent.toString());
        answer("Trying", false);
        eq("...text without a button: the car's two", "Trying: Settings | Close", buttons(d));
        answer(null, false);
        eq("...nothing to say any more: the car's popup", car, buttons(d));
        eq("driver 1's never written", ours, buttons(two(p, 1, "", "0", "0")));
        eq("one of them never written, the other on", ours, buttons(two(p, 0, "", "1", null)));
        eq("-1 is the car's own \"not set\", as after its settings were restored: the same", ours + " " + ours,
                buttons(two(p, 1, "_dr1", "-1", null)) + " " + buttons(two(p, 1, "_dr1", "-1", "-1")));
        eq("...one -1, the other off: left alone", car, buttons(two(p, 1, "_dr1", "-1", "0")));
        eq("the owner turned wireless off: left alone", car, buttons(two(p, 0, "", null, "0")));
        eq("...USB off: left alone", car, buttons(two(p, -2, "", "0", "1")));
        eq("...driver 2's: left alone", car, buttons(two(p, 2, "_dr2", "0", "0")));
        eq("...the driver isn't known yet: any driver's counts", car, buttons(two(p, -1, "_dr1", null, "0")));
        eq("both on, so something else is off: left alone", car, buttons(two(p, 0, "", "1", "1")));
        mod.profile = -2;
        Settings.System.values.clear();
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
        twoButtons(p);
        AlertDialog narrow = new AlertDialog(STOCK, false);
        narrow.hasThird = false;
        p.show(narrow);
        answer("Tap it", true);
        eq("a build whose dialog has no third place, one button: Reconnect all the same", "Tap it [Reconnect] -1", look(narrow) + " " + narrow.place);
        Settings.System.values.clear();
        mod.profile = -2;
        narrow = new AlertDialog(STOCK, true);
        narrow.hasThird = false;
        p.show(narrow);
        int logs = mod.logs;
        answer("Tap it", true);
        answer("Tap it", true);
        eq("...two buttons: no room, left alone, said once", STOCK + ": Settings | Close 1", buttons(narrow) + " " + (mod.logs - logs));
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
