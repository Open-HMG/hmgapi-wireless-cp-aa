package com.mobis.system;

import android.app.Activity;
import android.app.AlertDialog;

/** a stand-in with what the mod looks for: the name, and one field of type AlertDialog */
public class MicomSystemPopup extends Activity {
    private AlertDialog x;

    public void show(AlertDialog d) {
        x = d;
    }
}
