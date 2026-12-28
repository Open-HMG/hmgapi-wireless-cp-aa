package com.broadcom.bt.hfdevice.hfbtcm;

import android.bluetooth.BluetoothDevice;

public class HfDeviceBTCMManager {
    public void registerHfDeviceStatusListener(HfDeviceStatusListener listener) {}

    public BluetoothDevice IbtcmGetHfpConnectedDevice() {
        return null;
    }

    public boolean IbtcmConnect(String address) {
        return false;
    }

    public boolean IbtcmDisconnect(String address) {
        return false;
    }

    public boolean IbtcmIsSppConnectedDevice(String address) {
        return false;
    }

    public boolean IbtcmSppConnect(String address) {
        return false;
    }

    public boolean IbtcmSppDisconnect(String address) {
        return false;
    }

    public boolean IbtcmSppOutPutStreamWrite(String address, byte[] buffer) {
        return false;
    }
}
