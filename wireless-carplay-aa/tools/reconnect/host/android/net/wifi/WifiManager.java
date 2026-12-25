package android.net.wifi;

/** the hotspot's state and mode, hidden calls on the car */
public class WifiManager {
    public int state = 11, mode;

    public int getWifiApState() { return state; }
    public int getWifiApMode() { return mode; }
}
