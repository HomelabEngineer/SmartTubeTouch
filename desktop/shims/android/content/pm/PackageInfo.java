package android.content.pm;


public class PackageInfo { public String versionName, packageName; public int versionCode; public long getLongVersionCode() { return versionCode; } public ApplicationInfo applicationInfo; public long firstInstallTime, lastUpdateTime; }
