package android.os;


public class Looper {
    private static final Looper MAIN = new Looper();
    static volatile Thread thread;
    final java.util.concurrent.ScheduledExecutorService executor = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "main-looper"); t.setDaemon(true); thread = t; return t;
    });
    public static Looper getMainLooper() { return MAIN; }
    public static Looper myLooper() { return Thread.currentThread() == thread ? MAIN : null; }
    public Thread getThread() { if (thread == null) try { executor.submit(() -> {}).get(); } catch (Exception e) { throw new IllegalStateException(e); } return thread; }
    public boolean isCurrentThread() { return Thread.currentThread() == thread; }
    public static void prepare() {}
    public static void loop() {}
    public void quit() {}
}
