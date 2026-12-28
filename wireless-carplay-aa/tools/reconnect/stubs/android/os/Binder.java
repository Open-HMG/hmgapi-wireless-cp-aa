package android.os;

public class Binder implements IBinder {
    /** its process has died */
    public boolean dead;

    public boolean pingBinder() { return !dead; }
}
