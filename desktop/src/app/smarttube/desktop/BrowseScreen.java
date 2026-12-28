package app.smarttube.desktop;

import com.liskovsoft.mediaserviceinterfaces.data.*;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

import app.smarttube.desktop.Draw.Icon;

/** The main page: sections on the left, videos on the right */
final class BrowseScreen extends Screen {
    private static final double SIDE = 330;
    private static final double SIDE_CLOSED = 96;
    private static final double ROW = 70;
    private static final long REFRESH_MS = 30 * 60 * 1_000L;

    private static final class Section {
        final String title;
        final Icon icon;
        final boolean isSignedOnly;
        final boolean isGrid;
        final ContentScreen.Source source;
        Shelves shelves;
        boolean isLoading;
        String error;
        long loadedMs;
        int generation;

        Section(String title, Icon icon, boolean isSignedOnly, boolean isGrid, ContentScreen.Source source) {
            this.title = title;
            this.icon = icon;
            this.isSignedOnly = isSignedOnly;
            this.isGrid = isGrid;
            this.source = source;
        }
    }

    private final List<Section> mSections = new ArrayList<>();
    private int mSelected = 1;
    private boolean mIsSide = true;
    private double mSideWidth = SIDE;
    private long mOpenAtMs;
    private long mLastNs;

    BrowseScreen(App app) {
        super(app);
        mSections.add(new Section("Search", Icon.SEARCH, false, false, null));
        rows("Home", Icon.HOME, false, on -> Yt.rows(Yt.content().getHomeObserve(), r -> r.forEach(on)));
        grid("Subscriptions", Icon.SUBSCRIPTIONS, true, on -> on.accept(Yt.content().getSubscriptions()));
        grid("Channels", Icon.CHANNELS, true, on -> on.accept(Yt.content().getSubscribedChannels()));
        grid("History", Icon.HISTORY, true, on -> on.accept(Yt.content().getHistory()));
        rows("Playlists", Icon.PLAYLISTS, true, on -> Yt.rows(Yt.content().getPlaylistRowsObserve(), r -> r.forEach(on)));
        grid("Shorts", Icon.SHORTS, false, on -> Yt.content().getShortsObserve().timeout(60, java.util.concurrent.TimeUnit.SECONDS).blockingIterable().forEach(on));
        rows("Trending", Icon.TRENDING, false, on -> Yt.rows(Yt.content().getTrendingObserve(), r -> r.forEach(on)));
        rows("Music", Icon.MUSIC, false, on -> Yt.rows(Yt.content().getMusicObserve(), r -> r.forEach(on)));
        rows("Gaming", Icon.GAMING, false, on -> Yt.rows(Yt.content().getGamingObserve(), r -> r.forEach(on)));
        rows("News", Icon.NEWS, false, on -> Yt.rows(Yt.content().getNewsObserve(), r -> r.forEach(on)));
        rows("Live", Icon.LIVE, false, on -> Yt.rows(Yt.content().getLiveObserve(), r -> r.forEach(on)));
        rows("Sports", Icon.SPORTS, false, on -> Yt.rows(Yt.content().getSportsObserve(), r -> r.forEach(on)));
        mSections.add(new Section("Settings", Icon.SETTINGS, false, false, null));
        load(current());
    }

    private void rows(String title, Icon icon, boolean isSignedOnly, ContentScreen.Source source) {
        mSections.add(new Section(title, icon, isSignedOnly, false, source));
    }

    private void grid(String title, Icon icon, boolean isSignedOnly, ContentScreen.Source source) {
        mSections.add(new Section(title, icon, isSignedOnly, true, source));
    }

    private Section current() {
        return mSections.get(mSelected);
    }

    private void load(Section section) {
        if (section.source == null) {
            return;
        }

        int generation = ++section.generation;
        section.shelves = new Shelves(app, section.isGrid);
        section.error = null;
        section.loadedMs = System.currentTimeMillis();

        if (section.isSignedOnly && !Yt.isSigned()) {
            section.isLoading = false;
            section.error = "Sign in to see this";
            return;
        }

        section.isLoading = true;
        Shelves shelves = section.shelves;
        app.load(() -> {
            section.source.load((MediaGroup group) -> app.post(() -> {
                shelves.add(group);
                app.redraw();
            }));
            return null;
        }, r -> finish(section, generation, null), e -> finish(section, generation, Log.describe(e)));
    }

    private void finish(Section section, int generation, String error) {
        if (generation == section.generation) {
            section.isLoading = false;
            section.error = error;
            app.redraw();
        }
    }

    /** Another account */
    void reload() {
        for (Section section : mSections) {
            section.shelves = null;
        }
        load(current());
        app.redraw();
    }

    @Override
    void onShown() {
        Section section = current();
        if (section.shelves != null && !section.isLoading && System.currentTimeMillis() - section.loadedMs > REFRESH_MS) {
            load(section);
        }
    }

    @Override
    void draw(Graphics2D g, double width) {
        long now = System.nanoTime();
        double target = mIsSide ? SIDE : SIDE_CLOSED;
        mSideWidth += (target - mSideWidth) * (1 - Math.exp(-Math.min(0.05, (now - mLastNs) / 1e9) * 18));
        mLastNs = now;
        if (Math.abs(target - mSideWidth) < 0.5) {
            mSideWidth = target;
        }

        Draw.rect(g, Draw.BACKGROUND, 0, 0, width, 1080, 0);
        Section section = current();
        double x = mSideWidth + 56;

        if (section.shelves != null) {
            section.shelves.draw(g, x, 30, width - SIDE_CLOSED - 112, 1050, !mIsSide);
            ContentScreen.message(g, (mSideWidth + width) / 2, section.shelves, section.isLoading, section.error);
        } else if (section.source == null) {
            Draw.centered(g, section.title, (mSideWidth + width) / 2, 540, 48, true, Draw.TEXT_DIM);
        }

        Draw.rect(g, Draw.BRAND, 0, 0, mSideWidth, 1080, 0);
        Shape clip = g.getClip();
        g.clip(new Rectangle(0, 0, (int) mSideWidth, 1080));
        com.liskovsoft.mediaserviceinterfaces.oauth.Account account = Yt.account();
        Draw.text(g, account != null && account.getName() != null ? Draw.cut(g, account.getName(), SIDE - 60, 26, true) : "SmartTube", 34, 58, 26, true,
                mSideWidth > SIDE - 60 ? Color.WHITE : new Color(0, true));

        for (int i = 0; i < mSections.size(); i++) {
            Section s = mSections.get(i);
            double y = 82 + i * ROW;
            boolean isSelected = i == mSelected;
            if (isSelected) {
                Draw.rect(g, mIsSide ? Draw.SELECTED : Draw.ACCENT, 14, y + 4, mSideWidth - 28, ROW - 8, 10);
            }
            Color color = isSelected && mIsSide ? Color.BLACK : isSelected ? Color.WHITE : Draw.TEXT_DIM;
            s.icon.draw(g, 32, y + 19, 32, color);
            if (mSideWidth > SIDE_CLOSED + 40) {
                Draw.text(g, s.title, 88, y + 44, 27, false, color);
            }
        }
        g.setClip(clip);
    }

    @Override
    boolean isMoving() {
        Section section = current();
        return mSideWidth != (mIsSide ? SIDE : SIDE_CLOSED) || section.shelves != null && (section.shelves.isMoving() || section.isLoading && section.shelves.isEmpty());
    }

    private void select(int index) {
        mSelected = index;
        // Not every section that's passed by
        mOpenAtMs = System.currentTimeMillis() + 350;
    }

    @Override
    void tick() {
        if (mOpenAtMs > 0 && System.currentTimeMillis() >= mOpenAtMs) {
            mOpenAtMs = 0;
            if (current().shelves == null) {
                load(current());
                app.redraw();
            }
        }
    }

    private void enter() {
        Section section = current();
        if (section.icon == Icon.SEARCH) {
            app.open(new SearchScreen(app));
        } else if (section.icon == Icon.SETTINGS) {
            SettingsMenu.open(app);
        } else if (section.shelves == null || section.error != null) {
            if (section.isSignedOnly && !Yt.isSigned()) {
                app.open(new SignInScreen(app));
            } else {
                load(section);
            }
        } else if (!section.shelves.isEmpty()) {
            mIsSide = false;
        }
    }

    @Override
    boolean key(Key key, String text) {
        if (mIsSide) {
            switch (key) {
                case UP: if (mSelected > 0) select(mSelected - 1); return true;
                case DOWN: if (mSelected < mSections.size() - 1) select(mSelected + 1); return true;
                case RIGHT: if (current().shelves != null && !current().shelves.isEmpty()) mIsSide = false; return true;
                case OK: enter(); return true;
                case MENU: case PLAY_PAUSE: if (current().source != null) load(current()); return true; // refresh
                default: return false;
            }
        }

        if (key == Key.BACK) {
            mIsSide = true;
            return true;
        }
        if (current().shelves.key(key)) {
            return true;
        }
        if (key == Key.LEFT) {
            mIsSide = true;
            return true;
        }
        return false;
    }

    @Override
    void hover(double x, double y) {
        if (x < mSideWidth) {
            int i = (int) Math.floor((y - 82) / ROW);
            if (mIsSide && i >= 0 && i < mSections.size() && i != mSelected) {
                app.redraw(); // selected with a click only: hovering would load everything
            }
        } else if (current().shelves != null && current().shelves.hover(x, y)) {
            mIsSide = false;
            app.redraw();
        }
    }

    @Override
    void click(double x, double y) {
        if (x < mSideWidth) {
            int i = (int) Math.floor((y - 82) / ROW);
            mIsSide = true;
            if (i >= 0 && i < mSections.size()) {
                mSelected = i;
                if (current().source == null || current().error != null) {
                    enter();
                } else if (current().shelves == null) {
                    load(current());
                }
            }
        } else if (current().shelves != null && current().shelves.hover(x, y)) {
            mIsSide = false;
            current().shelves.key(Key.OK);
        }
    }
}
