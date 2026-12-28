package android.content;

public interface DialogInterface {
    int BUTTON_POSITIVE = -1, BUTTON_NEGATIVE = -2, BUTTON_NEUTRAL = -3;

    interface OnClickListener {
        void onClick(DialogInterface d, int which);
    }
}
