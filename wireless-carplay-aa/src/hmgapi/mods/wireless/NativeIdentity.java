package hmgapi.mods.wireless;

/** JNI boundary for the verified libiap2session.so identification serializer hook. */
final class NativeIdentity {
    private NativeIdentity() {}
    /** Load through Runtime so HMG-API can apply the queued in-memory recipe. */
    static void loadTarget() { System.load("/system/lib/libiap2session.so"); }
    static void load() { System.load("/system/lib/libcarplayidentity.so"); }
    static native int configure(byte[] displayName, int engineType, int dcConnector,
            int dcPowerW, int acConnector, int acPowerW, byte[] themeIdentity);
    static native void shutdown();
    /** After configure with a theme: the encoded CarPlayStartSession (0x4301), or empty for off. */
    static native int startSession(byte[] message);
    /** 0 offers from the phone, 1 answers sent, 2 last send result, 3 offer length, 16+i offer byte i. */
    static native int startSessionStatus(int which);
}
