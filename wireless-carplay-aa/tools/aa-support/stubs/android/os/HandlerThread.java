package android.os;

/** No host thread: tests explicitly drain the posted work in FIFO order. */
public final class HandlerThread extends Thread {
    private final Looper looper = new Looper();
    public HandlerThread(String name) { super(name); }
    @Override public void start() {}
    public Looper getLooper() { return looper; }
    public boolean quit() { return true; }
}
