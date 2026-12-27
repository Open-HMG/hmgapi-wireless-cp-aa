package android.provider;

import android.content.ContentResolver;

import java.util.HashMap;
import java.util.Map;

public final class Settings {
    public static final class System {
        public static final Map<String, Integer> values = new HashMap<String, Integer>();

        public static int getInt(ContentResolver r, String key, int fallback) {
            return values.containsKey(key) ? values.get(key) : fallback;
        }
    }
}
