package android.content;

public class Intent {
    public static final int FLAG_RECEIVER_FOREGROUND = 1;
    final String action;

    public Intent(String action) {
        this.action = action;
    }

    public Intent setPackage(String p) { return this; }
    public Intent addFlags(int f) { return this; }
    public Intent putExtra(String k, String v) { return this; }
    public Intent putExtra(String k, int v) { return this; }
}
