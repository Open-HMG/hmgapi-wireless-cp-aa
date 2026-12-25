package android.content;

import android.os.Handler;

import java.util.ArrayList;
import java.util.List;

/** "<seconds>:<last word of the action>" for each broadcast */
public class Context {
    public final List<String> sent = new ArrayList<String>();
    public long start = Handler.now;

    public void sendBroadcast(Intent i) {
        sent.add((Handler.now - start) / 1000 + ":" + i.action.replaceAll(".*_", ""));
    }
}
