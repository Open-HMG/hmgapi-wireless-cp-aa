package hmgapi.hook;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

public final class Wifi {
    /** projectionAp's answer: it could ask for the hotspot (which isn't on for that) */
    public static boolean on = true;
    public static int asked;
    public static String take = "switching";
    public static final List<String> takes = new ArrayList<String>();

    public static boolean projectionAp(Context c, String who) {
        asked++;
        return on;
    }

    public static String takeForProjection(String who, boolean anyway) {
        takes.add(who + (anyway ? " anyway" : ""));
        return take;
    }
}
