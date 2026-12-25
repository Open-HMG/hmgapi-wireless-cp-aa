package android.phoneprojection;

public class WLDeviceInfo {
    public final String address;
    public boolean automatic = true;

    public WLDeviceInfo(String address) {
        this.address = address;
    }

    public boolean getWLDAutoConnection() { return automatic; }
    public boolean getWLDOnOff() { return true; }
    public boolean getWLDInitPopup() { return true; }
}
