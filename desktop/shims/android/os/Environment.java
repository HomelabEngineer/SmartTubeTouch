package android.os;


public class Environment { public static final String DIRECTORY_DOWNLOADS = "Download"; public static java.io.File getExternalStoragePublicDirectory(String t) { return new java.io.File(System.getProperty("user.home"), t); } public static final String MEDIA_MOUNTED = "mounted"; public static java.io.File getExternalStorageDirectory() { return new java.io.File(System.getProperty("user.home")); } public static String getExternalStorageState() { return "removed"; } }
