package hmgapi.mods.wireless.dipo;

/** what Bridge needs of Dipo */
final class Dipo {
    static RgWatch rgWatch;

    static void log(String m) {}
    static void error(String m, Throwable t) { BridgeAgainTest.errors.add(m + ": " + t); }
    static void wirelessUp(boolean up) {}
    static void rgSessionEnd() {}
    static void rgSessionUp() {}
    static void rgLinkDown(String why) {}
    static void rgAsk(String how) {}
}
