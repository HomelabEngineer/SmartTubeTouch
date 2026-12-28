package app.smarttube.desktop;

import java.io.*;
import java.nio.channels.*;

public final class Main {
    private static FileLock sLock;

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true"); // the window belongs to mpv
        FileChannel lock = new RandomAccessFile(new File(Dirs.DATA, "lock"), "rw").getChannel();
        sLock = lock.tryLock();
        if (sLock == null) {
            System.err.println("SmartTube Desktop is already running");
            System.exit(1);
        }

        if (Boolean.getBoolean("smarttube.selftest")) {
            System.exit(SelfTest.run() ? 0 : 1);
        }

        if (!Boolean.getBoolean("smarttube.debug")) { // there's no console on Windows
            PrintStream log = new PrintStream(new FileOutputStream(new File(Dirs.DATA, "app.log")), true, "UTF-8");
            System.setOut(log);
            System.setErr(log);
        }

        Yt.init();
        App app = new App();
        app.background(Tools::updateYtDlp);
        app.open(new BrowseScreen(app));
        Updater.checkInBackground(app);
        app.loop();
        System.exit(0); // RxJava keeps its threads
    }
}
