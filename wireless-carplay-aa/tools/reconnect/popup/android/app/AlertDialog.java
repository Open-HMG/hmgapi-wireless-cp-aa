package android.app;

import android.content.DialogInterface;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

/**
 * the car's dialog: OK is the negative button, the positive one is hidden in its one-button form;
 * with two they are Settings (positive) and Close; it has a third place, never used
 */
public class AlertDialog implements DialogInterface {
    public final TextView message = new TextView();
    public final Button ok = new Button(), extra = new Button(), third = new Button();
    public final View gap = new View(), thirdGap = new View();
    public DialogInterface.OnClickListener press;
    public boolean showing = true, hasThird = true;
    public int set, place;

    public AlertDialog(String text, boolean twoButtons) {
        message.setText(text);
        ok.setText(twoButtons ? "Close" : "OK");
        if (twoButtons) extra.setText("Settings");
        third.setVisibility(View.GONE);
        thirdGap.setVisibility(View.GONE);
        extra.setVisibility(twoButtons ? View.VISIBLE : View.GONE);
        gap.setVisibility(twoButtons ? View.VISIBLE : View.GONE);
    }

    public boolean isShowing() { return showing; }
    public Button getButton(int which) { return which == BUTTON_POSITIVE ? extra : which == BUTTON_NEUTRAL ? hasThird ? third : null : ok; }
    public View findViewById(int id) { return id == android.R.id.message ? message : id == 2 ? gap : id == 3 ? thirdGap : null; }

    public void setMessage(CharSequence text) {
        message.setText(text);
        set++;
    }

    public void setButton(int which, CharSequence label, DialogInterface.OnClickListener l) {
        press = l;
        place = which;
    }
}
