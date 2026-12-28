package app.smarttube.desktop;

import com.liskovsoft.mediaserviceinterfaces.data.*;

import java.awt.*;
import java.util.*;
import java.util.function.Consumer;

/** A channel, a playlist or search results */
class ContentScreen extends Screen {
    interface Source {
        /** Runs in the background */
        void load(Consumer<MediaGroup> onGroup);
    }

    private final String mTitle;
    private final Source mSource;
    private final Shelves mShelves;
    private boolean mIsLoading = true;
    private String mError;

    ContentScreen(App app, String title, boolean isGrid, Source source) {
        super(app);
        mTitle = title;
        mSource = source;
        mShelves = new Shelves(app, isGrid);
        load();
    }

    static ContentScreen channel(App app, MediaItem item) {
        String title = item.getType() == MediaItem.TYPE_CHANNEL || item.getAuthor() == null ? item.getTitle() : item.getAuthor();
        return channel(app, title, item.getChannelId());
    }

    static ContentScreen channel(App app, String title, String channelId) {
        return new ContentScreen(app, title, false, onGroup -> Yt.rows(Yt.content().getChannelObserve(channelId), rows -> rows.forEach(onGroup)));
    }

    static ContentScreen group(App app, MediaItem item) {
        return new ContentScreen(app, item.getTitle(), true, onGroup -> onGroup.accept(Yt.content().getGroup(item)));
    }

    static ContentScreen search(App app, String query) {
        return new ContentScreen(app, query, false, onGroup -> {
            java.util.List<MediaGroup> rows = Yt.content().getSearch(query);
            if (rows != null) {
                rows.forEach(onGroup);
            }
        });
    }

    private void load() {
        mIsLoading = true;
        mError = null;
        app.load(() -> {
            mSource.load(group -> app.post(() -> {
                mShelves.add(group);
                app.redraw();
            }));
            return null;
        }, r -> {
            mIsLoading = false;
            app.redraw();
        }, e -> {
            mIsLoading = false;
            mError = Log.describe(e);
            app.redraw();
        });
    }

    @Override
    void draw(Graphics2D g, double width) {
        Draw.rect(g, Draw.BACKGROUND, 0, 0, width, 1080, 0);
        Draw.text(g, Draw.cut(g, mTitle, width - 160, 44, true), 80, 84, 44, true, Color.WHITE);
        mShelves.draw(g, 80, 120, width - 160, 960, true);
        message(g, width / 2, mShelves, mIsLoading, mError);
    }

    static void message(Graphics2D g, double x, Shelves shelves, boolean isLoading, String error) {
        if (!shelves.isEmpty()) {
            return;
        }
        if (isLoading) {
            Draw.spinner(g, x, 540, 40);
        } else {
            java.util.List<String> lines = Draw.lines(g, error != null ? error : "Nothing here", 1000, 32, false, 3);
            for (int i = 0; i < lines.size(); i++) {
                Draw.centered(g, lines.get(i), x, 530 + i * 42, 32, false, Draw.TEXT);
            }
            if (error != null) {
                Draw.centered(g, error.startsWith("Sign in") ? "Press OK to sign in" : "Press OK to try again", x, 540 + lines.size() * 42, 26, false, Draw.TEXT_DIM);
            }
        }
    }

    @Override
    boolean isMoving() {
        return mShelves.isMoving() || mIsLoading && mShelves.isEmpty();
    }

    @Override
    boolean key(Key key, String text) {
        if (key == Key.BACK) {
            return false;
        }
        if (mShelves.isEmpty() && !mIsLoading && key == Key.OK) {
            load();
            return true;
        }
        return mShelves.key(key);
    }

    @Override
    void hover(double x, double y) {
        if (mShelves.hover(x, y)) {
            app.redraw();
        }
    }

    @Override
    void click(double x, double y) {
        if (mShelves.hover(x, y)) {
            mShelves.key(Key.OK);
        }
    }
}
