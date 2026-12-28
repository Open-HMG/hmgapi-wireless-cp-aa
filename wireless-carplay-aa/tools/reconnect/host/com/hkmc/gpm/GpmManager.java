package com.hkmc.gpm;

import android.content.Context;
import android.os.Binder;
import android.os.ServiceManager;

/**
 * What the car's apps ask about the Android Auto app: only the calls the mod makes. The app's own
 * word, apart from the address Phone Projection's manager keeps (PPManager.projecting).
 */
public class GpmManager {
    private static Binder app;
    /** 1 nothing, 3 a start under way, 4 to 6 a session; and whether one is there or starts (0: neither) */
    private static int status, mode;

    public GpmManager(Context c) {}

    /** a new process: no session yet, whatever address the old one left behind */
    public static void starts() {
        session(false);
        ServiceManager.services.put("gpm", app = new Binder());
    }

    public static void dies() {
        session(false);
        app.dead = true;
        ServiceManager.services.remove("gpm");
    }

    public static void session(boolean up) {
        status = up ? 6 : 1;
        mode = up ? 2 : 0;
    }

    /** a start that hangs, before there is a session */
    public static void starting() {
        status = 3;
        mode = 2;
    }

    /** its session goes on, but it says no from now on */
    public static void saysNo() { status = 1; }

    public boolean isGpmConnected() { return status >= 4; }
    public int getGpmStatus() { return status; }
    public int getGPMConnectedMode() { return mode; }
}
