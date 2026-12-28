package android.os;

public class Process { public static int myPid() { return (int) ProcessHandle.current().pid(); } public static int myUid() { return 0; } public static void setThreadPriority(int p) {} public static final int THREAD_PRIORITY_BACKGROUND = 10; }
