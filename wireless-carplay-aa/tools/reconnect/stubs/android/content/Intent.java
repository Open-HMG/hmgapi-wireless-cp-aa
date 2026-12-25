package android.content;

import java.util.HashMap;
import java.util.Map;

public class Intent {
    public static final int FLAG_RECEIVER_FOREGROUND = 1, FLAG_RECEIVER_REGISTERED_ONLY = 2;
    public final Map<String, Object> extras = new HashMap<String, Object>();
    public String to;
    final String action;

    public Intent(String action) {
        this.action = action;
    }

    public String getAction() { return action; }
    public Intent setPackage(String p) { to = p; return this; }
    public Intent addFlags(int f) { return this; }
    public Intent putExtra(String k, String v) { extras.put(k, v); return this; }
    public Intent putExtra(String k, int v) { extras.put(k, v); return this; }
    public Intent putExtra(String k, boolean v) { extras.put(k, v); return this; }
    public int getIntExtra(String k, int fallback) { return extras.containsKey(k) ? (Integer) extras.get(k) : fallback; }
}
