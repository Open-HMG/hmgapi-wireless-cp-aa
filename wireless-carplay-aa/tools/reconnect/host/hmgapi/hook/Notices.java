package hmgapi.hook;

import java.util.ArrayList;
import java.util.List;

public final class Notices {
    public static final List<String> told = new ArrayList<String>();

    public static void toast(android.content.Context c, String text) { told.add(text); }
}
