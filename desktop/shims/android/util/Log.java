package android.util;


/** Android's log on stderr. Quiet unless -Dsmarttube.debug=true. */
public final class Log {
    public static final int VERBOSE = 2, DEBUG = 3, INFO = 4, WARN = 5, ERROR = 6, ASSERT = 7;
    private static final boolean DEBUG_ON = Boolean.getBoolean("smarttube.debug");
    private static int out(String level, String tag, String msg, Throwable e) {
        if (DEBUG_ON || level.equals("E")) System.err.println(level + "/" + tag + ": " + msg);
        if (e != null && DEBUG_ON) e.printStackTrace();
        return 0;
    }
    public static int v(String t, String m) { return out("V", t, m, null); }
    public static int d(String t, String m) { return out("D", t, m, null); }
    public static int i(String t, String m) { return out("I", t, m, null); }
    public static int w(String t, String m) { return out("W", t, m, null); }
    public static int w(String t, String m, Throwable e) { return out("W", t, m, e); }
    public static int w(String t, Throwable e) { return out("W", t, "" + e, e); }
    public static int e(String t, String m) { return out("E", t, m, null); }
    public static int e(String t, String m, Throwable e) { return out("E", t, m + " " + e, e); }
    public static int d(String t, String m, Throwable e) { return out("D", t, m, e); }
    public static int i(String t, String m, Throwable e) { return out("I", t, m, e); }
    public static int v(String t, String m, Throwable e) { return out("V", t, m, e); }
    public static boolean isLoggable(String t, int l) { return DEBUG_ON; }
    public static int println(int p, String t, String m) { return out("I", t, m, null); }
    public static String getStackTraceString(Throwable e) {
        java.io.StringWriter w = new java.io.StringWriter();
        if (e != null) e.printStackTrace(new java.io.PrintWriter(w));
        return w.toString();
    }
}
