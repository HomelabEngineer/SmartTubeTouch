package android.content.pm;


public class ApplicationInfo { public String dataDir, packageName, sourceDir = ""; public int targetSdkVersion = 30, flags; public CharSequence loadLabel(PackageManager m) { return "SmartTube Desktop"; } }
