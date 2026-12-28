package app.smarttube.desktop;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

final class Settings {
    private static final File FILE = new File(Dirs.DATA, "settings.properties");
    private static final Properties VALUES = new Properties();
    static final String[] SPONSOR_CATEGORIES = {"sponsor", "selfpromo", "interaction", "intro", "outro", "preview", "music_offtopic", "filler"};
    static final String[] SPONSOR_NAMES = {"Sponsor", "Self promotion", "Reminders to like and subscribe", "Intro", "End credits", "Preview or recap", "Non-music part of a music video", "Filler and jokes"};

    static {
        if (FILE.exists()) {
            try (Reader in = Files.newBufferedReader(FILE.toPath())) {
                VALUES.load(in);
            } catch (IOException | IllegalArgumentException e) {
                System.err.println("Can't read the settings: " + e);
            }
        }
    }

    private Settings() {
    }

    static synchronized String get(String name, String def) {
        return VALUES.getProperty(name, def);
    }

    static synchronized void set(String name, Object value) {
        VALUES.setProperty(name, String.valueOf(value));
        Path temp = Paths.get(FILE.getPath() + ".tmp");
        try {
            try (Writer out = Files.newBufferedWriter(temp)) {
                VALUES.store(out, null);
            }
            Files.move(temp, FILE.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("Can't save the settings: " + e);
        }
    }

    static boolean is(String name, boolean def) {
        return Boolean.parseBoolean(get(name, "" + def));
    }

    static int number(String name, int def) {
        try {
            return Integer.parseInt(get(name, "" + def));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    static int maxHeight() {
        return number("max_height", 2160);
    }

    static boolean hdr() {
        return is("hdr", true);
    }

    static boolean sponsorBlock() {
        return is("sponsorblock", true);
    }

    static boolean skips(String category) {
        return is("sponsorblock." + category, !category.equals("filler") && !category.equals("preview"));
    }
}
