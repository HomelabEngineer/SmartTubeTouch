package app.smarttube.desktop;

import com.google.gson.*;

import java.io.*;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * mpv draws the video and owns the window. It's a separate process that is controlled by JSON messages.<br/>
 * Two connections: requests with their answers and events. A named pipe of Windows can't be read and written at once.
 */
final class Mpv {
    interface Listener {
        void onEvent(JsonObject event);
        void onClosed();
    }

    private interface Pipe {
        void write(byte[] data) throws IOException;
        /** One line, null at the end */
        String read() throws IOException;
    }

    private final Process mProcess;
    private final Pipe mCommands;
    private final Pipe mEvents;
    private final String mAddress;
    private int mRequestId;
    final boolean canScaleOverlay;

    Mpv(File exe, List<String> options, Map<String, String> env, String[] properties, Listener listener) throws IOException {
        String id = "smarttube-" + ProcessHandle.current().pid();
        mAddress = Dirs.WINDOWS ? "\\\\.\\pipe\\" + id : runtimeDir() + "/" + id + ".sock";
        List<String> command = new ArrayList<>();
        command.add(exe.getPath());
        command.addAll(options);
        command.add("--input-ipc-server=" + mAddress);
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.environment().putAll(env);
        builder.redirectOutput(new File(Dirs.DATA, "mpv.log"));
        mProcess = builder.start();
        mProcess.getOutputStream().close();
        Runtime.getRuntime().addShutdownHook(new Thread(mProcess::destroy));
        mCommands = connect();
        send("disable_event", "all");
        mEvents = connect();
        int[] version = version(string("mpv-version"));
        canScaleOverlay = version[0] > 0 || version[1] >= 40;

        for (int i = 0; i < properties.length; i++) {
            mEvents.write(line(i + 1, "observe_property", i + 1, properties[i]));
        }

        Thread reader = new Thread(() -> {
            try {
                String line;
                while ((line = mEvents.read()) != null) {
                    JsonObject message = new JsonParser().parse(line).getAsJsonObject();
                    if (message.has("event")) {
                        listener.onEvent(message);
                    }
                }
            } catch (IOException | RuntimeException e) {
                // closed
            }
            listener.onClosed();
        }, "mpv-events");
        reader.setDaemon(true);
        reader.start();

        // keys.lua closes the window when this stops, so a crash doesn't leave it behind
        Timer timer = new Timer("mpv-alive", true);
        timer.schedule(new TimerTask() {
            @Override
            public void run() {
                try {
                    send("script-message", "st-alive");
                } catch (RuntimeException e) {
                    cancel();
                }
            }
        }, 1_000, 4_000);
    }

    private static String runtimeDir() {
        String dir = System.getenv("XDG_RUNTIME_DIR");
        return dir != null && new File(dir).canWrite() ? dir : System.getProperty("java.io.tmpdir");
    }

    /** "mpv v0.42.0" or "mpv v0.41.0-123-gabc" */
    static int[] version(String text) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)\\.(\\d+)").matcher(text != null ? text : "");
        return m.find() ? new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : new int[] {0, 40}; // a nightly build
    }

    private Pipe connect() throws IOException {
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (true) {
            try {
                return Dirs.WINDOWS ? new WindowsPipe(mAddress) : new UnixPipe(mAddress);
            } catch (IOException e) {
                if (!mProcess.isAlive() || System.nanoTime() > deadline) {
                    throw new IOException("mpv didn't start. See " + new File(Dirs.DATA, "mpv.log"), e);
                }
                try {
                    Thread.sleep(30);
                } catch (InterruptedException i) {
                    throw new IOException(i);
                }
            }
        }
    }

    private static final class WindowsPipe implements Pipe {
        private final RandomAccessFile mFile;
        private final InputStream mIn;

        WindowsPipe(String address) throws IOException {
            mFile = new RandomAccessFile(address, "rw");
            mIn = new BufferedInputStream(new FileInputStream(mFile.getFD()), 65536);
        }

        @Override
        public void write(byte[] data) throws IOException {
            mFile.write(data);
        }

        @Override
        public String read() throws IOException {
            return readLine(mIn);
        }
    }

    private static final class UnixPipe implements Pipe {
        private final SocketChannel mChannel;
        private final InputStream mIn;

        UnixPipe(String address) throws IOException {
            mChannel = SocketChannel.open(StandardProtocolFamily.UNIX);
            try {
                mChannel.connect(UnixDomainSocketAddress.of(address));
            } catch (IOException e) {
                mChannel.close();
                throw e;
            }
            mIn = new BufferedInputStream(Channels.newInputStream(mChannel), 65536);
        }

        @Override
        public void write(byte[] data) throws IOException {
            ByteBuffer buffer = ByteBuffer.wrap(data);
            while (buffer.hasRemaining()) {
                mChannel.write(buffer);
            }
        }

        @Override
        public String read() throws IOException {
            return readLine(mIn);
        }
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != '\n') {
            if (c == -1) {
                return null;
            }
            line.write(c);
        }
        return line.toString("UTF-8");
    }

    private static byte[] line(int id, Object... command) {
        JsonObject message = new JsonObject();
        message.add("command", new Gson().toJsonTree(command));
        message.addProperty("request_id", id);
        return (message + "\n").getBytes(StandardCharsets.UTF_8);
    }

    /** @return the data of the answer or null */
    synchronized JsonElement send(Object... command) {
        int id = ++mRequestId;
        try {
            mCommands.write(line(id, command));
            String line;
            while ((line = mCommands.read()) != null) {
                JsonObject answer = new JsonParser().parse(line).getAsJsonObject();
                if (answer.has("request_id") && !answer.has("event") && answer.get("request_id").getAsInt() == id) {
                    String error = answer.has("error") ? answer.get("error").getAsString() : null;
                    if (!"success".equals(error) && Boolean.getBoolean("smarttube.debug")) {
                        System.err.println("mpv: " + error + ": " + Arrays.toString(command));
                    }
                    return answer.get("data");
                }
            }
        } catch (IOException | JsonParseException e) {
            // The window is closed, see Listener#onClosed
        }
        return null;
    }

    void set(String property, Object value) {
        send("set_property", property, value);
    }

    String string(String property) {
        JsonElement value = send("get_property", property);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
    }

    double number(String property, double def) {
        JsonElement value = send("get_property", property);
        return value != null && value.isJsonPrimitive() ? value.getAsDouble() : def;
    }

    void quit() {
        send("quit");
        try {
            if (!mProcess.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) {
                mProcess.destroy();
            }
            if (!Dirs.WINDOWS) {
                Files.deleteIfExists(Paths.get(mAddress));
            }
        } catch (InterruptedException | IOException e) {
            mProcess.destroy();
        }
    }
}
