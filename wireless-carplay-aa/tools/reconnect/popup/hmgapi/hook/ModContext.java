package hmgapi.hook;

public final class ModContext {
    public boolean on = true;
    public int errors, profile = -2;

    public int profile() { return profile; }
    public boolean enabled() { return on; }
    public void log(String m) {}
    public void error(String m, Throwable t) { errors++; }
}
