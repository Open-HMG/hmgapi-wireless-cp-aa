package android.os;

import java.util.HashMap;
import java.util.Map;

/** the car's list of services: hidden, so the mod reaches it by reflection */
public final class ServiceManager {
    public static final Map<String, IBinder> services = new HashMap<String, IBinder>();

    public static IBinder getService(String name) { return services.get(name); }
}
