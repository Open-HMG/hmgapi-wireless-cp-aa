package android.bluetooth;

public final class BluetoothDevice {
    private final String address;

    public BluetoothDevice(String address) {
        this.address = address;
    }

    public String getAddress() { return address; }
    public String getName() { return address.startsWith("CP") ? "iPhone" : "Pixel"; }
    public int getVendor() { return address.startsWith("CP") ? 76 : 224; }
}
