package android.content;


import java.io.*;
import java.util.*;
import java.util.concurrent.*;
/** Files and settings live in the folder from -Dsmarttube.data */
public class Context {
    public static final int MODE_PRIVATE = 0;
    public static final String PACKAGE = "app.smarttube.desktop";
    public static final String ACTIVITY_SERVICE = "activity", POWER_SERVICE = "power", AUDIO_SERVICE = "audio", WINDOW_SERVICE = "window", DISPLAY_SERVICE = "display", USB_SERVICE = "usb";
    private final android.content.res.Resources res = new android.content.res.Resources();
    private final Map<String, SharedPreferences> prefs = new ConcurrentHashMap<>();
    private final File root = new File(System.getProperty("smarttube.data", "data"));
    private File dir(String n) { File f = n == null ? root : new File(root, n); f.mkdirs(); return f; }
    public Context getApplicationContext() { return this; }
    public Context createConfigurationContext(android.content.res.Configuration c) { return this; }
    public File getFilesDir() { return dir("files"); }
    public File getCacheDir() { return dir("cache"); }
    public File getNoBackupFilesDir() { return dir("files"); }
    public File getExternalFilesDir(String t) { return dir("files"); }
    public File getExternalCacheDir() { return dir("cache"); }
    public File[] getExternalFilesDirs(String t) { return new File[] {dir("files")}; }
    public File[] getExternalCacheDirs() { return new File[] {dir("cache")}; }
    public File[] getExternalMediaDirs() { return new File[0]; }
    public File getDir(String n, int m) { return dir(n); }
    public File getDataDir() { return dir(null); }
    public String getPackageName() { return PACKAGE; }
    public android.content.pm.PackageManager getPackageManager() { return new android.content.pm.PackageManager(); }
    public android.content.pm.ApplicationInfo getApplicationInfo() { android.content.pm.ApplicationInfo i = new android.content.pm.ApplicationInfo(); i.packageName = PACKAGE; i.dataDir = dir(null).getPath(); return i; }
    public android.content.res.Resources getResources() { return res; }
    public android.content.res.AssetManager getAssets() { return new android.content.res.AssetManager(); }
    public ClassLoader getClassLoader() { return Context.class.getClassLoader(); }
    public Object getSystemService(String n) { return ACTIVITY_SERVICE.equals(n) ? new android.app.ActivityManager() : null; }
    public String getString(int id) { return ""; }
    public ContentResolver getContentResolver() { return new ContentResolver(); }
    /** No to the shared storage: nothing is written outside of our folder */
    public int checkPermission(String p, int pid, int uid) { return -1; }
    public int checkCallingOrSelfPermission(String p) { return -1; }
    public int checkSelfPermission(String p) { return -1; }
    public String getString(int id, Object... args) { return ""; }
    public SharedPreferences getSharedPreferences(String n, int m) { return prefs.computeIfAbsent(n, k -> new FilePreferences(new File(dir("shared_prefs"), k.replaceAll("[^\\w.-]", "_") + ".properties"))); }
}
