package hmgapi.hook;

public final class Points {
    public static boolean mapped = true;
    public static Class<?> explorer;

    public static boolean has(String point) { return mapped && "androidauto.WirelessExplorer".equals(point); }
    public static Class<?> cls(ClassLoader cl, String point) { return explorer; }
}
