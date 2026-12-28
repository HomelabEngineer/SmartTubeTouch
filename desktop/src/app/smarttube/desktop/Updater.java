package app.smarttube.desktop;

import com.google.gson.*;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.regex.*;

/** Installs the newest release of the app from GitHub */
final class Updater {
    static final String REPO = "HomelabEngineer/SmartTubeTouch";
    private static final String API = "https://api.github.com/repos/" + REPO + "/releases?per_page=50";
    private static final String DOWNLOADS = "https://github.com/" + REPO + "/releases/download/";
    private static final Pattern VERSION = Pattern.compile("v?(\\d+)\\.(\\d+)-desktop(\\d+)");
    private static final long PERIOD_MS = 12 * 60 * 60 * 1_000L;

    static final class Release {
        String version;
        String url;
        String sha256;
    }

    private Updater() {
    }

    static int compare(String a, String b) {
        int[] x = parse(a), y = parse(b);
        for (int i = 0; i < 3; i++) {
            if (x[i] != y[i]) {
                return Integer.compare(x[i], y[i]);
            }
        }
        return 0;
    }

    private static int[] parse(String version) {
        Matcher m = VERSION.matcher(version != null ? version : "");
        return m.matches() ? new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))} : new int[] {-1, -1, -1};
    }

    /** Pre-releases and the phone app's releases in the same repository don't count */
    static Release findNewer(String json, String installed, String suffix) {
        Release result = null;
        for (JsonElement e : new JsonParser().parse(json).getAsJsonArray()) {
            JsonObject release = e.getAsJsonObject();
            String tag = Json.string(release.get("tag_name"));
            if (Json.isTrue(release.get("draft")) || Json.isTrue(release.get("prerelease")) || parse(tag)[0] < 0 || compare(tag, installed) <= 0
                    || result != null && compare(tag, result.version) <= 0) {
                continue;
            }
            for (JsonElement a : release.getAsJsonArray("assets")) {
                JsonObject asset = a.getAsJsonObject();
                String url = Json.string(asset.get("browser_download_url"));
                if (String.valueOf(Json.string(asset.get("name"))).endsWith(suffix) && url != null && url.startsWith(DOWNLOADS)) {
                    result = new Release();
                    result.version = tag.replaceFirst("^v", "");
                    result.url = url;
                    String digest = Json.string(asset.get("digest"));
                    result.sha256 = digest != null && digest.startsWith("sha256:") ? digest.substring(7) : null;
                }
            }
        }
        return result;
    }

    private static final class Json {
        static String string(JsonElement e) {
            return e != null && e.isJsonPrimitive() ? e.getAsString() : null;
        }

        static boolean isTrue(JsonElement e) {
            return e != null && e.isJsonPrimitive() && e.getAsBoolean();
        }
    }

    /** What's replaced on Linux, null if it isn't an AppImage */
    private static File appImage() {
        String path = System.getenv("APPIMAGE");
        return path != null ? new File(path) : null;
    }

    private static boolean canInstall() {
        return Dirs.WINDOWS ? Boolean.getBoolean("smarttube.installed") || new File(Dirs.BUNDLED.getAbsoluteFile().getParentFile(), "unins000.exe").exists()
                : appImage() != null && appImage().getAbsoluteFile().getParentFile().canWrite();
    }

    static void checkInBackground(App app) {
        long last = Long.parseLong(Settings.get("update_checked", "0"));
        if (parse(App.VERSION)[0] >= 0 && System.currentTimeMillis() - last > PERIOD_MS) {
            check(app, false);
        }
    }

    static void check(App app, boolean isAsked) {
        if (isAsked) {
            app.toast("Checking for updates…");
        }
        app.load(() -> {
            HttpURLConnection connection = open(API);
            try (InputStream in = connection.getInputStream()) {
                return findNewer(new String(in.readAllBytes(), "UTF-8"), App.VERSION, Dirs.WINDOWS ? "_windows-setup.exe" : "_linux-x86_64.AppImage");
            }
        }, release -> {
            Settings.set("update_checked", System.currentTimeMillis());
            if (release == null) {
                if (isAsked) {
                    app.toast("You have the latest version, " + App.VERSION);
                }
            } else if (isAsked || app.find(PlayerScreen.class) == null) {
                offer(app, release);
            }
        }, e -> {
            if (isAsked) {
                app.toast(Log.describe(e).replace("YouTube", "GitHub"));
            }
        });
    }

    private static void offer(App app, Release release) {
        MenuScreen menu = new MenuScreen(app, "Version " + release.version + " is available");
        if (canInstall()) {
            menu.add("Install and restart", () -> install(app, release));
        } else {
            menu.add("Get it from github.com/" + REPO, () -> {});
        }
        menu.add("Later", () -> {});
        app.open(menu);
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(20_000);
        connection.setReadTimeout(30_000);
        connection.setRequestProperty("User-Agent", "SmartTubeDesktop");
        return connection;
    }

    private static void install(App app, Release release) {
        app.toast("Downloading " + release.version + "…");
        app.load(() -> {
            File image = appImage();
            File file = Dirs.WINDOWS ? new File(Dirs.sub("update"), "setup.exe") : new File(image.getPath() + ".new");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            HttpURLConnection connection = open(release.url);
            try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(file)) {
                byte[] buffer = new byte[1 << 16];
                int size;
                while ((size = in.read(buffer)) != -1) {
                    digest.update(buffer, 0, size);
                    out.write(buffer, 0, size);
                }
            }
            StringBuilder hash = new StringBuilder();
            for (byte b : digest.digest()) {
                hash.append(String.format("%02x", b));
            }
            if (release.sha256 == null || !release.sha256.equalsIgnoreCase(hash.toString())) {
                file.delete();
                throw new IOException("The download is damaged. Try again.");
            }
            if (!Dirs.WINDOWS) {
                file.setExecutable(true);
                Files.move(file.toPath(), image.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return image;
            }
            return file;
        }, file -> {
            try {
                ProcessBuilder builder = Dirs.WINDOWS ? new ProcessBuilder(file.getPath(), "/SILENT", "/CLOSEAPPLICATIONS", "/RELAUNCH")
                        // The old one has to be gone first
                        : new ProcessBuilder("sh", "-c", "sleep 2; exec \"$0\"", file.getPath());
                builder.environment().remove("APPIMAGE");
                builder.environment().remove("APPDIR");
                builder.start();
                app.quit();
            } catch (IOException e) {
                app.toast(Log.describe(e));
            }
        }, e -> app.toast(Log.describe(e).replace("YouTube", "GitHub")));
    }
}
