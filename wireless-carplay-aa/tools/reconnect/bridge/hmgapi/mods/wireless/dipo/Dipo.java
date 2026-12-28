package hmgapi.mods.wireless.dipo;

import java.util.ArrayList;
import java.util.List;

/** what Bridge and Reconnect's host need of Dipo */
final class Dipo {
    static final List<String> errors = new ArrayList<String>(), logs = new ArrayList<String>();
    static RgWatch rgWatch;

    static void log(String m) { logs.add(m); }
    static void error(String m, Throwable t) { errors.add(m + ": " + t); }
    static void wirelessUp(boolean up) {}
    static void rgSessionEnd() {}
    static void rgSessionUp() {}
    static void rgLinkDown(String why) {}
    static void rgAsk(String how) {}
}
