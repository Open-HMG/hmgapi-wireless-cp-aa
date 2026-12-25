package hmgapi.hook;

import android.content.Context;

public final class Wifi {
    public static boolean on = true;

    public static boolean projectionAp(Context c, String who) { return on; }
}
