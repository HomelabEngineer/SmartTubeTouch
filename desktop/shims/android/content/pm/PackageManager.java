package android.content.pm;


public class PackageManager {
    public static class NameNotFoundException extends Exception {}
    public static final int PERMISSION_GRANTED = 0;
    public PackageInfo getPackageInfo(String n, int f) throws NameNotFoundException { if (!android.content.Context.PACKAGE.equals(n)) throw new NameNotFoundException(); PackageInfo i = new PackageInfo(); i.packageName = n; i.versionName = System.getProperty("smarttube.version", "0"); i.versionCode = 1; i.applicationInfo = new ApplicationInfo(); return i; }
    public int checkPermission(String p, String n) { return -1; }
    public java.util.List<ApplicationInfo> getInstalledApplications(int f) { return new java.util.ArrayList<>(); }
    public boolean hasSystemFeature(String f) { return false; }
    public java.util.List<PackageInfo> getInstalledPackages(int f) { return new java.util.ArrayList<>(); }
}
