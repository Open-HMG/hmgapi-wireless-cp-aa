package android.content;

import android.os.Handler;

import java.util.ArrayList;
import java.util.List;

/** "<seconds>:<last word of the action>" for each broadcast */
public class Context {
    public static final String WIFI_SERVICE = "wifi", AUDIO_SERVICE = "audio";
    public final List<String> sent = new ArrayList<String>();
    public Intent last;
    public long start = Handler.now;

    public void sendBroadcast(Intent i) {
        last = i;
        sent.add((Handler.now - start) / 1000 + ":" + i.action.replaceAll(".*_", ""));
    }

    public Object getSystemService(String name) { return null; }
    public ContentResolver getContentResolver() { return null; }
    public Intent registerReceiver(BroadcastReceiver r, IntentFilter f, String permission, Handler h) { return null; }
}
