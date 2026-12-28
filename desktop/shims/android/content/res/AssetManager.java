package android.content.res;


import java.io.*;
public class AssetManager {
    public InputStream open(String name) throws IOException { InputStream in = AssetManager.class.getResourceAsStream("/assets/" + name); if (in == null) throw new FileNotFoundException(name); return in; }
    public InputStream open(String name, int mode) throws IOException { return open(name); }
    public String[] list(String dir) { return new String[0]; }
}
