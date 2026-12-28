package android.app;

public class ActivityManager {
    public static class MemoryInfo { public long totalMem, availMem, threshold; public boolean lowMemory; }
    public static class RunningAppProcessInfo { public static final int IMPORTANCE_FOREGROUND = 100; public int importance = 100; }
    public void getMemoryInfo(MemoryInfo i) { i.totalMem = i.availMem = 8L << 30; }
    public static void getMyMemoryState(RunningAppProcessInfo i) {}
    public boolean isLowRamDevice() { return false; }
    public int getMemoryClass() { return 512; }
}
