package android.content.res;


public class Resources {
    public static class NotFoundException extends RuntimeException {}
    public static class Theme {}
    private final Configuration c = new Configuration();
    private static final Resources SYSTEM = new Resources();
    public static Resources getSystem() { return SYSTEM; }
    public Configuration getConfiguration() { return c; }
    public android.util.DisplayMetrics getDisplayMetrics() { return new android.util.DisplayMetrics(); }
    public void updateConfiguration(Configuration v, android.util.DisplayMetrics m) { c.locale = v.locale; }
    public String getString(int id) { return ""; }
    public String getString(int id, Object... args) { return ""; }
    public String[] getStringArray(int id) { return new String[0]; }
    public int getInteger(int id) { return 0; }
    public float getDimension(int id) { return 0; }
    public int getIdentifier(String n, String t, String p) { return 0; }
}
