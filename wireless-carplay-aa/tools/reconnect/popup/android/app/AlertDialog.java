package android.app;

import android.content.DialogInterface;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

/** the car's dialog: OK is the negative button, the positive one is hidden in its one-button form */
public class AlertDialog implements DialogInterface {
    public final TextView message = new TextView();
    public final Button ok = new Button(), extra = new Button();
    public final View gap = new View();
    public DialogInterface.OnClickListener press;
    public boolean showing = true;
    public int set;

    public AlertDialog(String text, boolean twoButtons) {
        message.setText(text);
        extra.setVisibility(twoButtons ? View.VISIBLE : View.GONE);
        gap.setVisibility(twoButtons ? View.VISIBLE : View.GONE);
    }

    public boolean isShowing() { return showing; }
    public Button getButton(int which) { return which == BUTTON_POSITIVE ? extra : ok; }
    public View findViewById(int id) { return id == android.R.id.message ? message : id == 2 ? gap : null; }

    public void setMessage(CharSequence text) {
        message.setText(text);
        set++;
    }

    public void setButton(int which, CharSequence label, DialogInterface.OnClickListener l) {
        press = l;
    }
}
