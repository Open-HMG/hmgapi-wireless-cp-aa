package hmgapi.hook;

import java.util.ArrayList;
import java.util.List;

public final class ModContext {
    public final List<String> logs = new ArrayList<String>(), errors = new ArrayList<String>();
    public boolean on = true;

    public boolean enabled() { return on; }
    public void log(String m) { logs.add(m); }
    public void error(String m, Throwable t) { errors.add(m + ": " + t); }
}
