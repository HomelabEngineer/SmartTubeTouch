package app.smarttube.desktop;

import com.google.gson.*;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;

import java.awt.*;
import java.io.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** The window, the pages and the interface thread */
final class App {
    static final String VERSION = System.getProperty("smarttube.version", "dev");
    private static final long FRAME_NS = 16_000_000;
    private static final long TOAST_MS = 4_000;
    private static final long TICK_MS = 250;
    private final BlockingQueue<Runnable> mTasks = new LinkedBlockingQueue<>();
    private final ExecutorService mBackground = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "background");
        t.setDaemon(true);
        return t;
    });
    private final ArrayDeque<Screen> mScreens = new ArrayDeque<>();
    final Images images = new Images(() -> post(this::redraw));
    final Mpv mpv;
    final Gamepad gamepad;
    private final Surface mSurface;
    private int mFrames;
    private boolean mIsDirty = true;
    private boolean mIsRunning = true;
    private boolean mIsFocused = true;
    private double mMouseX;
    private double mMouseY;
    private boolean mIsMouseUsed;
    private String mToast;
    private long mToastEndMs;
    private int mWindowWidth;
    private int mWindowHeight;

    App() throws IOException {
        List<String> options = new ArrayList<>(Arrays.asList("--idle=yes", "--msg-level=all=warn", "--force-window=immediate", "--osc=no", "--osd-level=0", "--osd-bar=no",
                "--input-default-bindings=no", "--input-builtin-bindings=no", "--title=SmartTube Desktop",
                "--config-dir=" + Dirs.sub("mpv").getPath(), "--script=" + keysScript(), "--hwdec=auto-safe",
                "--keep-open=no", "--cursor-autohide=2000", "--geometry=1280x720", "--save-position-on-quit=no",
                "--demuxer-max-bytes=200MiB", "--script-opts-append=ytdl_hook-ytdl_path=" + Tools.ytDlp().getPath(), "--sub-auto=no"));
        if (!Dirs.WINDOWS) { // unknown there, and mpv doesn't start with an unknown option
            options.addAll(Arrays.asList("--wayland-app-id=smarttube-desktop", "--x11-name=smarttube-desktop"));
        }
        options.add("--fullscreen=" + (Settings.is("fullscreen", true) ? "yes" : "no"));
        options.add("--volume=" + Settings.get("volume", "100"));
        String extra = System.getProperty("smarttube.mpv.options");
        if (extra != null) {
            options.addAll(Arrays.asList(extra.split(" ")));
        }

        mpv = new Mpv(Tools.mpv(), options, Tools.env(), new String[] {"osd-dimensions", "mouse-pos", "focused", "time-pos", "duration", "pause", "paused-for-cache",
                "demuxer-cache-time", "fullscreen", "seeking"}, new Mpv.Listener() {
            @Override
            public void onEvent(JsonObject event) {
                post(() -> App.this.onEvent(event));
            }

            @Override
            public void onClosed() {
                post(() -> mIsRunning = false);
            }
        });
        mpv.set("background-color", "#131313"); // the newer versions only
        mSurface = new Surface(mpv);
        gamepad = new Gamepad(key -> post(() -> onKey(key, null)));
    }

    /** mpv reads it from a file */
    private static String keysScript() throws IOException {
        File file = new File(Dirs.sub("bin"), "keys.lua");
        try (InputStream in = App.class.getResourceAsStream("/keys.lua")) {
            java.nio.file.Files.copy(in, file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        return file.getPath();
    }

    // Threads

    void post(Runnable task) {
        mTasks.add(task);
    }

    <T> void load(Callable<T> work, Consumer<T> onDone, Consumer<Throwable> onError) {
        mBackground.execute(() -> {
            try {
                T result = work.call();
                post(() -> onDone.accept(result));
            } catch (Throwable e) {
                Log.debug("Background", e);
                post(() -> onError.accept(e));
            }
        });
    }

    /** For changes: tells the user if it failed */
    void run(Runnable work, String done) {
        load(() -> {
            work.run();
            return null;
        }, r -> {
            if (done != null) {
                toast(done);
            }
        }, e -> toast(Log.describe(e)));
    }

    void background(Runnable work) {
        mBackground.execute(() -> {
            try {
                work.run();
            } catch (Throwable e) {
                Log.debug("Background", e);
            }
        });
    }

    void loop() {
        gamepad.start();
        long nextTickMs = 0;
        long lastFrame = 0;

        while (mIsRunning) {
            long now = System.nanoTime();
            boolean isMoving = isMoving();
            long wait = isMoving || mIsDirty ? Math.max(0, FRAME_NS - (now - lastFrame)) : TICK_MS * 1_000_000;

            try {
                Runnable task = mTasks.poll(wait, TimeUnit.NANOSECONDS);
                while (task != null) {
                    try {
                        task.run();
                    } catch (RuntimeException e) {
                        e.printStackTrace();
                        toast(Log.describe(e));
                    }
                    task = mTasks.poll();
                }
            } catch (InterruptedException e) {
                break;
            }

            long nowMs = System.nanoTime() / 1_000_000;
            if (nowMs >= nextTickMs) {
                nextTickMs = nowMs + TICK_MS;
                for (Screen screen : new ArrayList<>(mScreens)) {
                    screen.tick();
                }
                if (mToast != null && nowMs > mToastEndMs) {
                    mToast = null;
                    redraw();
                }
            }

            if ((mIsDirty || isMoving()) && System.nanoTime() - lastFrame >= FRAME_NS - 2_000_000) {
                lastFrame = System.nanoTime();
                mIsDirty = false;
                draw();
            }
        }

        while (!mScreens.isEmpty()) {
            mScreens.pop().onClosed();
        }
        mSurface.close();
        mpv.quit();
    }

    // Pages

    void open(Screen screen) {
        mScreens.push(screen);
        screen.onShown();
        redraw();
    }

    void close(Screen screen) {
        boolean isTop = mScreens.peek() == screen;
        if (mScreens.remove(screen)) {
            screen.onClosed();
            if (isTop && !mScreens.isEmpty()) {
                mScreens.peek().onShown();
            }
        }
        if (mScreens.isEmpty()) {
            mIsRunning = false;
        }
        redraw();
    }

    <T extends Screen> T find(Class<T> type) {
        for (Screen screen : mScreens) {
            if (type.isInstance(screen)) {
                return type.cast(screen);
            }
        }
        return null;
    }

    boolean isTop(Screen screen) {
        return mScreens.peek() == screen;
    }

    void quit() {
        mIsRunning = false;
    }

    void redraw() {
        mIsDirty = true;
    }

    void toast(String text) {
        mToast = text;
        mToastEndMs = System.nanoTime() / 1_000_000 + TOAST_MS;
        redraw();
    }

    /** A video starts to play, anything else is opened as a page */
    void openItem(MediaItem item) {
        if (item.getVideoId() != null && !item.getVideoId().isEmpty()) {
            PlayerScreen player = find(PlayerScreen.class);
            if (player != null) {
                while (mScreens.peek() != player) {
                    close(mScreens.peek());
                }
                player.play(item);
            } else {
                open(new PlayerScreen(this, item));
            }
        } else if (item.getChannelId() != null && item.getPlaylistId() == null) {
            open(ContentScreen.channel(this, item));
        } else {
            open(ContentScreen.group(this, item));
        }
    }

    // Input

    private void onEvent(JsonObject event) {
        String name = event.get("event").getAsString();

        if (name.equals("property-change")) {
            onProperty(event.get("name").getAsString(), event.has("data") ? event.get("data") : JsonNull.INSTANCE);
        } else if (name.equals("client-message")) {
            JsonArray args = event.getAsJsonArray("args");
            if (args.size() >= 4 && args.get(0).getAsString().equals("st-key")) {
                onMpvKey(args.get(1).getAsString(), args.get(2).getAsString(), args.get(3).getAsString());
            }
        } else if (name.equals("shutdown")) {
            mIsRunning = false;
        } else {
            for (Screen screen : new ArrayList<>(mScreens)) {
                screen.event(name, event);
            }
        }
    }

    private void onProperty(String name, JsonElement value) {
        switch (name) {
            case "osd-dimensions":
                if (value instanceof JsonObject) {
                    mWindowWidth = (int) number((JsonObject) value, "w");
                    mWindowHeight = (int) number((JsonObject) value, "h");
                    try {
                        mSurface.resize(mWindowWidth, mWindowHeight);
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                    redraw();
                }
                break;
            case "mouse-pos":
                if (value instanceof JsonObject && mWindowHeight > 0) {
                    double x = number((JsonObject) value, "x") * 1080 / mWindowHeight;
                    double y = number((JsonObject) value, "y") * 1080 / mWindowHeight;
                    boolean isMoved = mIsMouseUsed ? Math.hypot(x - mMouseX, y - mMouseY) > 1 : mMouseX != 0 && Math.hypot(x - mMouseX, y - mMouseY) > 8;
                    if (isMoved || !mIsMouseUsed && mMouseX == 0) {
                        mMouseX = x;
                        mMouseY = y;
                    }
                    if (isMoved && !mScreens.isEmpty()) {
                        mIsMouseUsed = true;
                        mScreens.peek().hover(x, y);
                    }
                }
                break;
            case "focused":
                if (value.isJsonPrimitive()) {
                    mIsFocused = value.getAsBoolean();
                    gamepad.setEnabled(mIsFocused);
                }
                break;
            default:
                for (Screen screen : new ArrayList<>(mScreens)) {
                    screen.property(name, value);
                }
        }
    }

    private static double number(JsonObject o, String name) {
        return o.has(name) && o.get(name).isJsonPrimitive() ? o.get(name).getAsDouble() : 0;
    }

    private void onMpvKey(String event, String name, String text) {
        boolean isRepeat = event.equals("repeat");
        switch (name) {
            case "UP": case "WHEEL_UP": onKey(Key.UP, null); break;
            case "DOWN": case "WHEEL_DOWN": onKey(Key.DOWN, null); break;
            case "LEFT": onKey(Key.LEFT, null); break;
            case "RIGHT": onKey(Key.RIGHT, null); break;
            case "PGUP": onKey(Key.PAGE_UP, null); break;
            case "PGDWN": onKey(Key.PAGE_DOWN, null); break;
            case "BS": case "DEL": onKey(Key.DELETE, null); break;
            case "NEXT": onKey(Key.NEXT, null); break;
            case "PREV": onKey(Key.PREVIOUS, null); break;
            case "FORWARD": onKey(Key.SEEK_FORWARD, null); break;
            case "REWIND": onKey(Key.SEEK_BACK, null); break;
            default:
                if (isRepeat && text.isEmpty()) {
                    return;
                }
                switch (name) {
                    case "ENTER": case "KP_ENTER": onKey(Key.OK, null); break;
                    case "ESC": case "MBTN_BACK": case "GO_BACK": onKey(Key.BACK, null); break;
                    case "MENU": case "TAB": case "MBTN_RIGHT": onKey(Key.MENU, null); break;
                    case "F11": case "Alt+ENTER": onKey(Key.FULLSCREEN, null); break;
                    case "F1": case "Ctrl+f": case "SEARCH": onKey(Key.SEARCH, null); break;
                    case "Ctrl+q": quit(); break;
                    case "PLAYPAUSE": case "PLAY": case "PAUSE": case "PLAYONLY": case "PAUSEONLY": onKey(Key.PLAY_PAUSE, null); break;
                    case "STOP": onKey(Key.BACK, null); break;
                    case "MBTN_LEFT":
                        mIsMouseUsed = true;
                        if (!mScreens.isEmpty()) {
                            mScreens.peek().click(mMouseX, mMouseY);
                            redraw();
                        }
                        break;
                    default:
                        if (!text.isEmpty() && text.codePointAt(0) >= 32) {
                            onKey(Key.TEXT, text);
                        }
                }
        }
    }

    void onKey(Key key, String text) {
        Screen top = mScreens.peek();

        if (top == null) {
            return;
        }

        redraw();

        if (key == Key.FULLSCREEN) {
            mpv.send("cycle", "fullscreen");
            Settings.set("fullscreen", !Settings.is("fullscreen", true));
            return;
        }

        if (top.key(key, text)) {
            return;
        }

        if (key == Key.SEARCH && !(top instanceof SearchScreen) && top.isOpaque()) {
            open(new SearchScreen(this));
        } else if (key == Key.BACK) {
            if (mScreens.size() > 1) {
                close(top);
            } else {
                MenuScreen menu = new MenuScreen(this, "Close SmartTube?");
                menu.add("Close", this::quit);
                menu.add("Cancel", () -> {});
                open(menu);
            }
        }
    }

    // Picture

    private boolean isMoving() {
        for (Screen screen : mScreens) {
            if (screen.isMoving()) {
                return true;
            }
            if (screen.isOpaque()) {
                break;
            }
        }
        return false;
    }

    private void draw() {
        if (!mSurface.isReady() || mScreens.isEmpty()) {
            return;
        }

        List<Screen> visible = new ArrayList<>();
        for (Screen screen : mScreens) {
            visible.add(0, screen);
            if (screen.isOpaque()) {
                break;
            }
        }

        if (mToast == null && visible.size() == 1 && visible.get(0).isEmpty()) {
            mSurface.hide();
            return;
        }

        Graphics2D g = mSurface.begin();
        double width = mSurface.width() / mSurface.scale();
        for (Screen screen : visible) {
            screen.draw(g, width);
        }

        if (mToast != null) {
            double w = Math.min(width - 200, Draw.width(g, mToast, 28, false) + 64);
            List<String> lines = Draw.lines(g, mToast, w - 60, 28, false, 3);
            double h = 28 + lines.size() * 38;
            Draw.rect(g, Draw.PANEL, (width - w) / 2, 1000 - h, w, h, 14);
            for (int i = 0; i < lines.size(); i++) {
                Draw.centered(g, lines.get(i), width / 2, 1000 - h + 46 + i * 38, 28, false, Draw.TEXT);
            }
        }
        g.dispose();
        mSurface.show();
        mFrames++;
    }

    int frames() {
        return mFrames;
    }

    double width() {
        return mSurface.isReady() ? mSurface.width() / mSurface.scale() : 1920;
    }

    /** Device pixels for the images */
    int pixels(double units) {
        return (int) Math.round(units * (mSurface.isReady() ? mSurface.scale() : 1));
    }
}
