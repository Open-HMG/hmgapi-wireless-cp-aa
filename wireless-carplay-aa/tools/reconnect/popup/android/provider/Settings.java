package android.provider;

import android.content.ContentResolver;

import java.util.HashMap;
import java.util.Map;

/** read only: the mod must never write the owner's settings */
public final class Settings {
    public static final class System {
        public static final Map<String, String> values = new HashMap<String, String>();

        public static String getString(ContentResolver r, String key) { return values.get(key); }
    }
}
