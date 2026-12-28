package com.hkmc.gpm;

import android.content.Context;
import android.phoneprojection.PPManager;

/** what the car's apps ask about the Android Auto app: only the call the mod makes */
public class GpmManager {
    /** the Android Auto app has died, or lost its session without telling Phone Projection */
    public static boolean gone;
    private final Context context;

    public GpmManager(Context c) {
        context = c;
    }

    public boolean isGpmConnected() {
        return !gone && !((PPManager) context.getSystemService("phoneprojection")).projecting.isEmpty();
    }
}
