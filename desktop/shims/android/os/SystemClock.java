package android.os;


public class SystemClock {
    public static long elapsedRealtime() { return System.nanoTime() / 1_000_000; }
    public static long uptimeMillis() { return elapsedRealtime(); }
    public static long elapsedRealtimeNanos() { return System.nanoTime(); }
    public static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
}
