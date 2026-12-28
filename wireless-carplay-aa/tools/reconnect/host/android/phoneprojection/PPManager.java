package android.phoneprojection;

import java.util.ArrayList;
import java.util.List;

/** only the calls the mod makes, as the car declares them */
public class PPManager {
    public WLDeviceInfo info;
    public boolean ready;
    public String projecting = "";
    /** the driver profile last asked with */
    public int user = -1;
    public final List<String> calls = new ArrayList<String>();

    public WLDeviceInfo getWLDeviceInfo(String address, String serial, int user) {
        this.user = user;
        return info != null && info.address.equals(address) ? info : null;
    }

    public boolean isWLDeviceReadyState(String address, String serial) { return ready && info.address.equals(address); }
    public void requestWLDeviceConnectStatusUpdate(WLDeviceInfo i, int status) { calls.add("status " + i.address + " " + status); }
    public void requestWLDeviceReadyStatusUpdate(WLDeviceInfo i, int status) { calls.add("ready " + i.address + " " + status); }
    public void sendConnectPPFromBT(String address, String serial) { calls.add("connect " + address + " " + serial); }
    public String getAAConnectedBTAddress() { return projecting; }
}
