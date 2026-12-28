package app.smarttube.desktop;

import java.io.*;
import java.util.concurrent.TimeUnit;

/** Is everything in the package and does it start? The build runs it with -Dsmarttube.selftest=true. */
final class SelfTest {
    private static boolean sIsOk = true;

    private interface Check {
        /** @return what was found */
        String run() throws Exception;
    }

    private SelfTest() {
    }

    static boolean run() {
        System.setErr(new PrintStream(OutputStream.nullOutputStream())); // YouTube may be out of reach
        check("SmartTube's code", () -> {
            Yt.init();
            return Yt.content().getClass().getSimpleName();
        });
        check("Picture", () -> {
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(200, 50, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            return "text width " + (int) Draw.width(image.createGraphics(), "SmartTube", 28, false);
        });
        check("mpv", () -> {
            App app = new App();
            app.open(new BrowseScreen(app));
            Thread closer = new Thread(() -> {
                try {
                    Thread.sleep(6_000);
                } catch (InterruptedException e) {
                    // closes now
                }
                app.quit();
            });
            closer.start();
            String version = app.mpv.string("mpv-version");
            app.loop();
            if (version == null) {
                throw new IOException("No answer. See " + new File(Dirs.DATA, "mpv.log"));
            }
            return version + (app.frames() > 0 ? ", the window works" : ", no window (no screen here?)");
        });
        check("Gamepad library", () -> {
            if (!"SDL".equals(Gamepad.sLibrary) && Dirs.WINDOWS) {
                throw new IOException("SDL isn't loaded");
            }
            return Gamepad.sLibrary;
        });
        check("yt-dlp", () -> version(Tools.ytDlp()));
        check("deno", () -> version(new File(Dirs.BUNDLED, Dirs.exe("deno"))));
        return sIsOk;
    }

    private static String version(File file) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(file.getPath(), "--version").redirectErrorStream(true).start();
        String line = new BufferedReader(new InputStreamReader(process.getInputStream())).readLine();
        if (!process.waitFor(1, TimeUnit.MINUTES) || process.exitValue() != 0) {
            throw new IOException(file + " doesn't run: " + line);
        }
        return line;
    }

    private static void check(String name, Check check) {
        try {
            System.out.println("ok    " + name + ": " + check.run());
        } catch (Throwable e) {
            sIsOk = false;
            System.out.println("FAIL  " + name + ": " + e);
            e.printStackTrace(System.out);
        }
    }
}
