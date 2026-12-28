package hmgapi.hook;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ModContext {
    public final Map<String, MethodHook> hooks = new HashMap<String, MethodHook>();
    public final List<String> errors = new ArrayList<String>(), logs = new ArrayList<String>();
    public boolean on = true;
    public int profile;

    public void hook(ClassLoader cl, String point, MethodHook h) { hooks.put(point, h); }
    public boolean enabled() { return on; }
    public int profile() { return profile; }
    public void log(String m) { logs.add(m); }
    public void error(String m, Throwable t) { errors.add(m + ": " + t); }
}
