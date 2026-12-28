package app.smarttube.desktop;

import java.awt.Graphics2D;

/** One page. All methods are called on the interface thread. */
abstract class Screen {
    final App app;

    Screen(App app) {
        this.app = app;
    }

    /** The height is always 1080 */
    abstract void draw(Graphics2D g, double width);

    /** @return false to go back when it's {@link Key#BACK} */
    abstract boolean key(Key key, String text);

    void hover(double x, double y) {
    }

    void click(double x, double y) {
    }

    /** Redrawn all the time, e.g. while something moves */
    boolean isMoving() {
        return false;
    }

    /** False for a dialog */
    boolean isOpaque() {
        return true;
    }

    /** Nothing to draw, so mpv has the whole picture */
    boolean isEmpty() {
        return false;
    }

    void onShown() {
    }

    void onClosed() {
    }

    /** About 4 times a second */
    void tick() {
    }

    void property(String name, com.google.gson.JsonElement value) {
    }

    void event(String name, com.google.gson.JsonObject event) {
    }
}
