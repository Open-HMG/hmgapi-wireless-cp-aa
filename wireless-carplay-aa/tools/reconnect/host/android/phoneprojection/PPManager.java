package android.phoneprojection;

import java.util.ArrayList;
import java.util.List;

/** only the calls the mod makes, as the car declares them */
public class PPManager {
    public WLDeviceInfo info;
    public boolean ready;
    /** the car says "connecting": it ignores a connect and a ready until it hears "not connected" */
    public boolean connecting;
    public String projecting = "";
    /** the driver profile last asked with */
    public int user = -1;
    public final List<String> calls = new ArrayList<String>();

    public WLDeviceInfo getWLDeviceInfo(String address, String serial, int user) {
        this.user = user;
        return info != null && info.address.equals(address) ? info : null;
    }

    public boolean isWLDeviceReadyState(String address, String serial) { return ready && info.address.equals(address); }
    public void requestWLDeviceConnectStatusUpdate(WLDeviceInfo i, int status) {
        if (status == 4) connecting = false;
        calls.add("status " + i.address + " " + status);
    }

    private String ignored() { return connecting ? "ignored: " : ""; }

    public void requestWLDeviceReadyStatusUpdate(WLDeviceInfo i, int status) { calls.add(ignored() + "ready " + i.address + " " + status); }
    public void sendConnectPPFromBT(String address, String serial) { calls.add(ignored() + "connect " + address + " " + serial); }
    public String getAAConnectedBTAddress() { return projecting; }
}
