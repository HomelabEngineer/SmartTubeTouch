package app.smarttube.desktop;

import java.io.File;

final class Dirs {
    static final boolean WINDOWS = System.getProperty("os.name").toLowerCase().contains("win");
    /** Settings, the account and the cache */
    static final File DATA = data();
    /** mpv, yt-dlp and deno that come with the app */
    static final File BUNDLED = new File(System.getProperty("smarttube.bundled", "bundled"));

    private Dirs() {
    }

    private static File data() {
        String custom = System.getProperty("smarttube.data");
        String base = WINDOWS ? System.getenv("APPDATA") : System.getenv("XDG_CONFIG_HOME");
        File dir = custom != null ? new File(custom) :
                new File(base != null && !base.isEmpty() ? base : System.getProperty("user.home") + (WINDOWS ? "" : "/.config"), "SmartTubeDesktop");
        dir.mkdirs();
        System.setProperty("smarttube.data", dir.getPath()); // for the Android classes
        return dir;
    }

    static File sub(String name) {
        File dir = new File(DATA, name);
        dir.mkdirs();
        return dir;
    }

    static String exe(String name) {
        return WINDOWS ? name + ".exe" : name;
    }
}
