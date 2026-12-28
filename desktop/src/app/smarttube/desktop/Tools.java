package app.smarttube.desktop;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** mpv and yt-dlp: the ones that come with the app or, when built without them, installed in the system */
final class Tools {
    private static final long UPDATE_PERIOD_MS = 24 * 60 * 60 * 1_000L;

    private Tools() {
    }

    static File mpv() {
        String custom = System.getProperty("smarttube.mpv");
        if (custom != null) {
            return new File(custom);
        }
        File file = new File(Dirs.BUNDLED, Dirs.WINDOWS ? "mpv/mpv.exe" : "mpv/AppRun");
        return file.exists() ? file : new File(Dirs.exe("mpv"));
    }

    /** A copy that can update itself: YouTube changes often and the app's own folder may be read only */
    static File ytDlp() {
        File bundled = new File(Dirs.BUNDLED, Dirs.exe("yt-dlp"));
        File copy = new File(Dirs.sub("bin"), Dirs.exe("yt-dlp"));

        if (bundled.exists() && (!copy.exists() || copy.lastModified() < bundled.lastModified())) {
            try {
                Path temp = Paths.get(copy.getPath() + ".tmp");
                Files.copy(bundled.toPath(), temp, StandardCopyOption.REPLACE_EXISTING);
                temp.toFile().setExecutable(true);
                Files.move(temp, copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                Log.debug("Can't copy yt-dlp", e);
            }
        }

        return copy.exists() ? copy : bundled.exists() ? bundled : new File(Dirs.exe("yt-dlp"));
    }

    /** deno is found by yt-dlp through PATH */
    static Map<String, String> env() {
        String name = "PATH";
        String path = "";
        for (Map.Entry<String, String> e : System.getenv().entrySet()) {
            if (e.getKey().equalsIgnoreCase("PATH")) {
                name = e.getKey();
                path = e.getValue();
            }
        }
        return Collections.singletonMap(name, Dirs.BUNDLED.getAbsolutePath() + File.pathSeparator + path);
    }

    static void updateYtDlp() {
        File file = ytDlp();
        long last = Long.parseLong(Settings.get("ytdlp_checked", "0"));

        if (!file.getPath().startsWith(Dirs.DATA.getPath()) || System.currentTimeMillis() - last < UPDATE_PERIOD_MS) {
            return;
        }

        try {
            Process process = new ProcessBuilder(file.getPath(), "-U").redirectErrorStream(true).redirectOutput(new File(Dirs.DATA, "yt-dlp.log")).start();
            if (process.waitFor(5, TimeUnit.MINUTES) && process.exitValue() == 0) {
                Settings.set("ytdlp_checked", System.currentTimeMillis());
            }
        } catch (IOException e) {
            Log.debug("Can't update yt-dlp", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
