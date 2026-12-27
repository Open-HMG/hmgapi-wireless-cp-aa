package hmgapi.hook;

public final class LoadedApp {
    public final ClassLoader classLoader = LoadedApp.class.getClassLoader();
    public final android.content.Context context;

    public LoadedApp(android.content.Context context) {
        this.context = context;
    }
}
