package org.json;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** strings and true or false only */
public class JSONObject {
    private final String json;

    public JSONObject(String json) {
        this.json = json;
    }

    public String optString(String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : "";
    }

    public boolean optBoolean(String key) {
        return Pattern.compile("\"" + key + "\"\\s*:\\s*true\\b").matcher(json).find();
    }
}
