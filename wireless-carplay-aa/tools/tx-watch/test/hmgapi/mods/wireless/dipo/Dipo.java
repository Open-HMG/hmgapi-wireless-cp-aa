package hmgapi.mods.wireless.dipo;

final class Dipo {
    static RgWatch rgWatch;
    static void log(String message) {}
    static void error(String message, Throwable failure) { throw new AssertionError(message, failure); }
    static void wirelessUp(boolean up) {}
    static void rgSessionEnd() {}
    static void rgSessionUp() {}
    static void rgLinkDown(String reason) {}
    static void rgAsk(String reason) {}
}
