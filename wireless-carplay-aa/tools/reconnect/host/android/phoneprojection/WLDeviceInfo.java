package android.phoneprojection;

public class WLDeviceInfo {
    public final String address;
    public boolean automatic = true, on = true;
    /** 0: over the cable */
    public int transfer = 1;

    public WLDeviceInfo(String address) {
        this.address = address;
    }

    public int getWLTransferType() { return transfer; }
    public boolean getWLDAutoConnection() { return automatic; }
    public boolean getWLDOnOff() { return on; }
    public boolean getWLDInitPopup() { return true; }
}
