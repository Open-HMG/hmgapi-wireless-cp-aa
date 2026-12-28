package hmgapi.mods.wireless;

import hmgapi.hook.LoadedApp;
import hmgapi.hook.ModContext;

/** its own test is tools/reconnect's */
final class HotspotAddress {
    static int starts;

    static void start(ModContext mod, LoadedApp app) { starts++; }
}
