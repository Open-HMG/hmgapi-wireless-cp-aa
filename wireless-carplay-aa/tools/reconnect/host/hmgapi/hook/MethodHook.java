package hmgapi.hook;

public abstract class MethodHook {
    protected void beforeHookedMethod(Param p) throws Throwable {}
    protected void afterHookedMethod(Param p) throws Throwable {}

    public final void run(Object target) {
        Param p = new Param();
        p.thisObject = target;
        try {
            beforeHookedMethod(p);
            afterHookedMethod(p);
        } catch (Throwable t) {
            throw new AssertionError(t);
        }
    }

    public static final class Param {
        public Object thisObject;
    }
}
