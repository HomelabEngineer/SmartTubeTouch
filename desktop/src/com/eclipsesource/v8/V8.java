package com.eclipsesource.v8;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Takes the place of J2V8's class, whose native library in the APK is for Android only: Deno runs the scripts.
 * It has no access to files, network or other programs. Only what SmartTube's video lookup calls is here.
 */
public class V8 extends V8Object {
    private static final Gson GSON = new Gson();
    private final Process mDeno;
    private final Writer mOut;
    private final BufferedReader mIn;
    private final V8Locker mLocker;

    private V8() throws IOException {
        File bundled = new File(System.getProperty("smarttube.bundled", "bundled"), File.separatorChar == '\\' ? "deno.exe" : "deno");
        try (InputStream script = V8.class.getResourceAsStream("/v8.js")) {
            mDeno = new ProcessBuilder(bundled.exists() ? bundled.getPath() : "deno", "run", "--no-prompt", "--no-config", "--no-remote", "--v8-flags=--optimize-for-size",
                    "data:text/javascript;base64," + Base64.getEncoder().encodeToString(script.readAllBytes()))
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        }
        mOut = new OutputStreamWriter(mDeno.getOutputStream(), StandardCharsets.UTF_8);
        mIn = new BufferedReader(new InputStreamReader(mDeno.getInputStream(), StandardCharsets.UTF_8));
        mLocker = new V8Locker(this);
    }

    public static V8 createV8Runtime() {
        try {
            return new V8();
        } catch (IOException e) {
            throw new IllegalStateException("Can't start deno", e);
        }
    }

    /** One line of JSON each way. @return null if the result isn't text */
    private synchronized String run(String script) {
        try {
            mOut.write(GSON.toJson(script) + "\n");
            mOut.flush();
            String line = mIn.readLine();
            if (line == null) {
                throw new IOException("Deno has ended");
            }
            JsonObject answer = GSON.fromJson(line, JsonObject.class);
            if (answer.has("error")) {
                throw new V8ScriptExecutionException("script", 0, answer.get("error").getAsString(), "", 0, 0, null, null);
            }
            return answer.has("text") ? answer.get("text").getAsString() : null;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String variable(String name) {
        return "globalThis[" + new JsonPrimitive(name) + "]";
    }

    public String executeStringScript(String script) {
        String result = run(script);
        if (result == null) {
            throw new V8ResultUndefined("The script gave no text");
        }
        return result;
    }

    @Override
    public V8Object add(String name, String value) {
        run(variable(name) + " = " + GSON.toJson(value));
        return this;
    }

    @Override
    public V8Object addUndefined(String name) {
        run(variable(name) + " = undefined");
        return this;
    }

    @Override
    public String getString(String name) {
        return executeStringScript(variable(name));
    }

    @Override
    public int getType(String name) {
        return run(variable(name)) != null ? STRING : UNDEFINED;
    }

    public V8Locker getLocker() {
        return mLocker;
    }

    public void release(boolean reportLeaks) {
        mDeno.destroyForcibly();
    }

    // For V8Locker
    void checkThread() {
    }

    long getV8RuntimePtr() {
        return 0;
    }

    void acquireLock(long runtime) {
    }

    void releaseLock(long runtime) {
    }
}
