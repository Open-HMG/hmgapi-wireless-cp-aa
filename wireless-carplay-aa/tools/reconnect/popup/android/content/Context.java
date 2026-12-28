package android.content;

import android.content.res.Resources;
import android.os.Handler;

import java.util.ArrayList;
import java.util.List;

public class Context {
    public final List<String> sent = new ArrayList<String>();
    public BroadcastReceiver receiver;
    public String action, permission;

    public Intent registerReceiver(BroadcastReceiver r, IntentFilter f, String permission, Handler h) {
        if (receiver != null) throw new IllegalStateException("registered twice");
        receiver = r;
        action = f.action;
        this.permission = permission;
        return null;
    }

    public void unregisterReceiver(BroadcastReceiver r) {
        if (receiver != r) throw new IllegalArgumentException("not registered");
        receiver = null;
    }

    public void sendBroadcast(Intent i) {
        sent.add(i.to + " " + i.action);
    }

    public ContentResolver getContentResolver() { return new ContentResolver(); }
    public Resources getResources() { return new Resources(); }
}
