package android.content;

import java.util.HashMap;
import java.util.Map;

public class Intent {
    public static final int FLAG_RECEIVER_FOREGROUND = 1, FLAG_RECEIVER_REGISTERED_ONLY = 2;
    public final String action;
    public String to;
    private final Map<String, Object> extras = new HashMap<String, Object>();

    public Intent(String action) {
        this.action = action;
    }

    public Intent setPackage(String p) { to = p; return this; }
    public Intent addFlags(int f) { return this; }
    public Intent putExtra(String k, Object v) { extras.put(k, v); return this; }
    public String getStringExtra(String k) { return (String) extras.get(k); }
    public boolean getBooleanExtra(String k, boolean fallback) { return extras.containsKey(k) ? (Boolean) extras.get(k) : fallback; }
}
