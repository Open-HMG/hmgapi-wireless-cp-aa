package hmgapi.mods.wireless;

import java.util.ArrayList;
import java.util.List;

/** Stand-in for GPM's HfDeviceBTCMManager: records each connectivity status call. */
public final class FakeBtcm {
    public static final List<String> calls = new ArrayList<String>();
    public void connectivity(int type, boolean connected, int reason) { calls.add(type + " " + connected + " " + reason); }
}
