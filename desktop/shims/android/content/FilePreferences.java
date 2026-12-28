package android.content;


import java.io.*;
import java.nio.file.*;
import java.util.*;
class FilePreferences implements SharedPreferences {
    private final File file; private final Properties p = new Properties();
    FilePreferences(File f) { file = f; if (f.exists()) try (Reader r = Files.newBufferedReader(f.toPath())) { p.load(r); } catch (IOException | IllegalArgumentException e) { android.util.Log.e("Prefs", "Can't read " + f, e); } }
    private synchronized void save() {
        try {
            Path t = Paths.get(file.getPath() + ".tmp");
            try (Writer w = Files.newBufferedWriter(t)) { p.store(w, null); }
            Files.move(t, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { android.util.Log.e("Prefs", "Can't save " + file, e); }
    }
    public synchronized Map<String, ?> getAll() { Map<String, Object> r = new HashMap<>(); for (String k : p.stringPropertyNames()) r.put(k, p.getProperty(k)); return r; }
    public synchronized String getString(String k, String d) { return p.getProperty(k, d); }
    public Set<String> getStringSet(String k, Set<String> d) { String v = getString(k, null); return v == null ? d : v.isEmpty() ? new HashSet<>() : new HashSet<>(Arrays.asList(v.split("\u0001"))); }
    public int getInt(String k, int d) { try { return Integer.parseInt(getString(k, "" + d)); } catch (NumberFormatException e) { return d; } }
    public long getLong(String k, long d) { try { return Long.parseLong(getString(k, "" + d)); } catch (NumberFormatException e) { return d; } }
    public float getFloat(String k, float d) { try { return Float.parseFloat(getString(k, "" + d)); } catch (NumberFormatException e) { return d; } }
    public boolean getBoolean(String k, boolean d) { return Boolean.parseBoolean(getString(k, "" + d)); }
    public synchronized boolean contains(String k) { return p.containsKey(k); }
    public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    public Editor edit() {
        return new Editor() {
            private Editor put(String k, String v) { synchronized (FilePreferences.this) { if (v == null) p.remove(k); else p.setProperty(k, v); } return this; }
            public Editor putString(String k, String v) { return put(k, v); }
            public Editor putStringSet(String k, Set<String> v) { return put(k, v == null ? null : String.join("\u0001", v)); }
            public Editor putInt(String k, int v) { return put(k, "" + v); }
            public Editor putLong(String k, long v) { return put(k, "" + v); }
            public Editor putFloat(String k, float v) { return put(k, "" + v); }
            public Editor putBoolean(String k, boolean v) { return put(k, "" + v); }
            public Editor remove(String k) { return put(k, null); }
            public Editor clear() { synchronized (FilePreferences.this) { p.clear(); } return this; }
            public boolean commit() { save(); return true; }
            public void apply() { save(); }
        };
    }
}
