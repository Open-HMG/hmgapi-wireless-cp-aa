package hmgapi.hook;

public final class ModContext {
    public boolean on = true;
    public int errors;

    public boolean enabled() { return on; }
    public void log(String m) {}
    public void error(String m, Throwable t) { errors++; }
}
