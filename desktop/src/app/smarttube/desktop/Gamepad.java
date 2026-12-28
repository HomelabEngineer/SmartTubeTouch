package app.smarttube.desktop;

import com.sun.jna.*;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Buttons of any connected gamepad. Uses SDL (comes with the app on Windows), which knows Xbox, PlayStation, Switch and most other pads.
 * Linux without SDL: the kernel's own events, which name the buttons for the common pads.
 */
final class Gamepad {
    /** The numbers are the same as in SDL */
    enum Button {
        A, B, X, Y, BACK, GUIDE, START, LEFT_STICK, RIGHT_STICK, LEFT_SHOULDER, RIGHT_SHOULDER, UP, DOWN, LEFT, RIGHT, LEFT_TRIGGER, RIGHT_TRIGGER
    }

    private static final long REPEAT_DELAY_MS = 380;
    private static final long REPEAT_PERIOD_MS = 95;
    private static final float STICK_ON = 0.6f;
    private static final float STICK_OFF = 0.4f;
    private final Consumer<Key> mListener;
    private final EnumMap<Button, Long> mNextRepeat = new EnumMap<>(Button.class);
    private volatile boolean mIsEnabled = true;
    volatile String name;
    /** For the self test */
    static volatile String sLibrary = "none";

    Gamepad(Consumer<Key> listener) {
        mListener = listener;
    }

    void start() {
        Thread thread = new Thread(() -> {
            try {
                runSdl();
            } catch (UnsatisfiedLinkError | NoClassDefFoundError e) {
                if (Dirs.WINDOWS) {
                    System.err.println("No gamepad support: " + e.getMessage());
                } else {
                    runLinux();
                }
            }
        }, "gamepad");
        thread.setDaemon(true);
        thread.start();
    }

    /** The pad must not control the app while a game is in front */
    void setEnabled(boolean enabled) {
        mIsEnabled = enabled;
    }

    static Key map(Button button) {
        switch (button) {
            case A: return Key.OK;
            case B: return Key.BACK;
            case X: return Key.SEARCH;
            case Y: return Key.MENU;
            case START: return Key.PLAY_PAUSE;
            case BACK: return Key.FULLSCREEN;
            case LEFT_SHOULDER: return Key.SEEK_BACK;
            case RIGHT_SHOULDER: return Key.SEEK_FORWARD;
            case LEFT_TRIGGER: return Key.PREVIOUS;
            case RIGHT_TRIGGER: return Key.NEXT;
            case UP: return Key.UP;
            case DOWN: return Key.DOWN;
            case LEFT: return Key.LEFT;
            case RIGHT: return Key.RIGHT;
            default: return null;
        }
    }

    private static boolean isRepeated(Button b) {
        return b == Button.UP || b == Button.DOWN || b == Button.LEFT || b == Button.RIGHT || b == Button.LEFT_SHOULDER || b == Button.RIGHT_SHOULDER;
    }

    /** @param pressed everything that's down right now */
    void update(Set<Button> pressed, long nowMs) {
        for (Button b : Button.values()) {
            Long next = mNextRepeat.get(b);
            if (!pressed.contains(b)) {
                mNextRepeat.remove(b);
            } else if (next == null) {
                mNextRepeat.put(b, nowMs + REPEAT_DELAY_MS);
                send(b);
            } else if (isRepeated(b) && nowMs >= next) {
                mNextRepeat.put(b, nowMs + REPEAT_PERIOD_MS);
                send(b);
            }
        }
    }

    private void send(Button b) {
        Key key = map(b);
        if (key != null && mIsEnabled) {
            mListener.accept(key);
        }
    }

    /** The left stick works as the d-pad. Released a bit later than pressed, so it doesn't flicker on the border. */
    void addStick(Set<Button> pressed, float x, float y) {
        add(pressed, Button.LEFT, -x);
        add(pressed, Button.RIGHT, x);
        add(pressed, Button.UP, -y);
        add(pressed, Button.DOWN, y);
    }

    private void add(Set<Button> pressed, Button b, float value) {
        if (value > (mNextRepeat.containsKey(b) ? STICK_OFF : STICK_ON)) {
            pressed.add(b);
        }
    }

    // SDL

    interface Sdl extends Library {
        int INIT_GAMECONTROLLER = 0x2000;
        int SDL_SetHint(String name, String value);
        int SDL_Init(int flags);
        void SDL_GameControllerUpdate();
        int SDL_NumJoysticks();
        int SDL_IsGameController(int index);
        Pointer SDL_GameControllerOpen(int index);
        void SDL_GameControllerClose(Pointer pad);
        int SDL_GameControllerGetAttached(Pointer pad);
        String SDL_GameControllerName(Pointer pad);
        byte SDL_GameControllerGetButton(Pointer pad, int button);
        short SDL_GameControllerGetAxis(Pointer pad, int axis);
        Pointer SDL_GameControllerGetJoystick(Pointer pad);
        int SDL_JoystickInstanceID(Pointer joystick);
        int SDL_JoystickGetDeviceInstanceID(int index);
    }

    private static Sdl loadSdl() {
        if (Dirs.WINDOWS) {
            return Native.load(new File(Dirs.BUNDLED, "SDL2.dll").getAbsolutePath(), Sdl.class);
        }
        try {
            return Native.load("libSDL2-2.0.so.0", Sdl.class);
        } catch (UnsatisfiedLinkError e) {
            return Native.load("SDL2", Sdl.class);
        }
    }

    private void runSdl() {
        Sdl sdl = loadSdl();
        sdl.SDL_SetHint("SDL_JOYSTICK_ALLOW_BACKGROUND_EVENTS", "1"); // the window belongs to mpv
        sdl.SDL_SetHint("SDL_JOYSTICK_THREAD", "1");
        sdl.SDL_SetHint("SDL_GAMECONTROLLER_USE_BUTTON_LABELS", "0"); // by position: the bottom button is always OK
        sdl.SDL_SetHint("SDL_NO_SIGNAL_HANDLERS", "1");

        if (sdl.SDL_Init(Sdl.INIT_GAMECONTROLLER) != 0) {
            throw new UnsatisfiedLinkError("SDL can't start");
        }

        sLibrary = "SDL";
        Map<Integer, Pointer> pads = new LinkedHashMap<>();
        long nextScanMs = 0;

        while (true) {
            long now = System.nanoTime() / 1_000_000;
            sdl.SDL_GameControllerUpdate();

            if (now >= nextScanMs) {
                nextScanMs = now + 1_000;
                pads.values().removeIf(pad -> {
                    boolean isGone = sdl.SDL_GameControllerGetAttached(pad) == 0;
                    if (isGone) {
                        sdl.SDL_GameControllerClose(pad);
                    }
                    return isGone;
                });
                for (int i = 0; i < sdl.SDL_NumJoysticks(); i++) {
                    if (sdl.SDL_IsGameController(i) != 0 && !pads.containsKey(sdl.SDL_JoystickGetDeviceInstanceID(i))) {
                        Pointer pad = sdl.SDL_GameControllerOpen(i);
                        if (pad != null) {
                            pads.put(sdl.SDL_JoystickInstanceID(sdl.SDL_GameControllerGetJoystick(pad)), pad);
                        }
                    }
                }
                name = pads.isEmpty() ? null : sdl.SDL_GameControllerName(pads.values().iterator().next());
            }

            Set<Button> pressed = EnumSet.noneOf(Button.class);
            for (Pointer pad : pads.values()) {
                for (int i = 0; i <= Button.RIGHT.ordinal(); i++) {
                    if (sdl.SDL_GameControllerGetButton(pad, i) != 0) {
                        pressed.add(Button.values()[i]);
                    }
                }
                addStick(pressed, sdl.SDL_GameControllerGetAxis(pad, 0) / 32767f, sdl.SDL_GameControllerGetAxis(pad, 1) / 32767f);
                add(pressed, Button.LEFT_TRIGGER, sdl.SDL_GameControllerGetAxis(pad, 4) / 32767f);
                add(pressed, Button.RIGHT_TRIGGER, sdl.SDL_GameControllerGetAxis(pad, 5) / 32767f);
            }

            update(pressed, now);
            sleep(8);
        }
    }

    // Linux: https://docs.kernel.org/input/gamepad.html

    private static final class Pad {
        final Set<Button> buttons = Collections.synchronizedSet(EnumSet.noneOf(Button.class));
        final boolean isSony;
        volatile float x;
        volatile float y;
        volatile float lt;
        volatile float rt;

        Pad(boolean isSony) {
            this.isSony = isSony;
        }

        void on(int type, int code, int value) {
            if (type == 1) {
                Button b = button(code);
                if (b != null) {
                    if (value != 0) buttons.add(b); else buttons.remove(b);
                }
            } else if (type == 3) {
                float axis = isSony ? (value - 127.5f) / 127.5f : value / 32767f;
                switch (code) {
                    case 0: x = axis; break;
                    case 1: y = axis; break;
                    case 2: lt = isSony ? value / 255f : value / (value > 255 ? 1023f : 255f); break;
                    case 5: rt = isSony ? value / 255f : value / (value > 255 ? 1023f : 255f); break;
                    case 16: hat(value, Button.LEFT, Button.RIGHT); break;
                    case 17: hat(value, Button.UP, Button.DOWN); break;
                }
            }
        }

        private void hat(int value, Button negative, Button positive) {
            buttons.remove(negative);
            buttons.remove(positive);
            if (value != 0) {
                buttons.add(value < 0 ? negative : positive);
            }
        }

        private Button button(int code) {
            switch (code) {
                case 0x130: return Button.A;
                case 0x131: return Button.B;
                case 0x133: return isSony ? Button.Y : Button.X; // named by position there and by letter here
                case 0x134: return isSony ? Button.X : Button.Y;
                case 0x136: return Button.LEFT_SHOULDER;
                case 0x137: return Button.RIGHT_SHOULDER;
                case 0x13a: return Button.BACK;
                case 0x13b: return Button.START;
                case 0x220: return Button.UP;
                case 0x221: return Button.DOWN;
                case 0x222: return Button.LEFT;
                case 0x223: return Button.RIGHT;
                default: return null;
            }
        }
    }

    /** @return event device: is Sony */
    static Map<String, Boolean> findPads(String devices) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (String device : devices.split("\n\n")) {
            java.util.regex.Matcher event = java.util.regex.Pattern.compile("H: Handlers=.*\\b(event\\d+)").matcher(device);
            java.util.regex.Matcher keys = java.util.regex.Pattern.compile("B: KEY=([0-9a-f ]+)").matcher(device);
            if (event.find() && keys.find()) {
                String[] words = keys.group(1).trim().split(" ");
                int index = words.length - 1 - 0x130 / 64;
                if (index >= 0 && (Long.parseUnsignedLong(words[index], 16) >>> 0x130 % 64 & 1) != 0) { // has the A button
                    result.put(event.group(1), device.contains("Vendor=054c"));
                }
            }
        }
        return result;
    }

    private void runLinux() {
        sLibrary = "Linux events";
        Map<String, Pad> pads = new ConcurrentHashMap<>();
        long nextScanMs = 0;

        while (true) {
            long now = System.nanoTime() / 1_000_000;

            if (now >= nextScanMs) {
                nextScanMs = now + 2_000;
                try {
                    String devices = new String(Files.readAllBytes(Paths.get("/proc/bus/input/devices")), "UTF-8");
                    for (Map.Entry<String, Boolean> found : findPads(devices).entrySet()) {
                        if (!pads.containsKey(found.getKey())) {
                            read(found.getKey(), new Pad(found.getValue()), pads);
                        }
                    }
                } catch (IOException e) {
                    // no access
                }
            }

            Set<Button> pressed = EnumSet.noneOf(Button.class);
            for (Pad pad : pads.values()) {
                synchronized (pad.buttons) {
                    pressed.addAll(pad.buttons);
                }
                addStick(pressed, pad.x, pad.y);
                add(pressed, Button.LEFT_TRIGGER, pad.lt);
                add(pressed, Button.RIGHT_TRIGGER, pad.rt);
            }
            name = pads.isEmpty() ? null : "Gamepad";
            update(pressed, now);
            sleep(8);
        }
    }

    private static void read(String device, Pad pad, Map<String, Pad> pads) throws IOException {
        InputStream in = new FileInputStream("/dev/input/" + device);
        pads.put(device, pad);
        Thread thread = new Thread(() -> {
            byte[] event = new byte[24]; // struct input_event: time (16), type (2), code (2), value (4)
            try (DataInputStream data = new DataInputStream(in)) {
                while (true) {
                    data.readFully(event);
                    ByteBuffer b = ByteBuffer.wrap(event).order(ByteOrder.nativeOrder());
                    pad.on(b.getShort(16), b.getShort(18) & 0xFFFF, b.getInt(20));
                }
            } catch (IOException e) {
                pads.remove(device); // unplugged
            }
        }, "gamepad-" + device);
        thread.setDaemon(true);
        thread.start();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
