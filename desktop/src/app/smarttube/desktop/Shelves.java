package app.smarttube.desktop;

import com.liskovsoft.mediaserviceinterfaces.data.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

/** Rows of cards, or one row that's wrapped to a grid */
final class Shelves {
    static final double CARD = 368;
    static final double IMAGE = CARD * 9 / 16;
    private static final double INFO = 104;
    private static final double GAP = 28;
    private static final double TITLE = 58;

    private static final class Row {
        String title;
        MediaGroup group;
        final List<MediaItem> items = new ArrayList<>();
        int selected;
        double scroll;
        boolean isLoading;
        boolean isEnd;
    }

    private final App mApp;
    private final boolean mIsGrid;
    private final List<Row> mRows = new ArrayList<>();
    private int mRow;
    private double mScroll;
    private double mX;
    private double mY;
    private double mWidth;
    private double mHeight;
    private boolean mIsMoving;
    private long mLastNs;

    Shelves(App app, boolean isGrid) {
        mApp = app;
        mIsGrid = isGrid;
    }

    void add(MediaGroup group) {
        List<MediaItem> items = group != null ? group.getMediaItems() : null;
        if (items == null || items.isEmpty()) {
            return;
        }
        if (mIsGrid && !mRows.isEmpty()) {
            append(mRows.get(0), items);
            mRows.get(0).group = group;
            return;
        }
        Row row = new Row();
        row.title = group.getTitle();
        row.group = group;
        append(row, items);
        if (!row.items.isEmpty()) {
            mRows.add(row);
        }
    }

    private static boolean append(Row row, List<MediaItem> items) {
        int before = row.items.size();
        for (MediaItem item : items) {
            if (item != null && (item.getTitle() != null || item.getCardImageUrl() != null)) {
                row.items.add(item);
            }
        }
        return row.items.size() > before;
    }

    boolean isEmpty() {
        return mRows.isEmpty();
    }

    MediaItem selected() {
        return mRows.isEmpty() ? null : mRows.get(mRow).items.get(mRows.get(mRow).selected);
    }

    void remove(MediaItem item) {
        for (Row row : mRows) {
            if (row.items.size() > 1 && row.items.remove(item)) {
                row.selected = Math.min(row.selected, row.items.size() - 1);
            }
        }
    }

    private int columns() {
        return Math.max(1, (int) ((mWidth + GAP) / (CARD + GAP)));
    }

    /** @return false when there is nothing in this direction */
    boolean key(Key key) {
        if (mRows.isEmpty()) {
            return false;
        }

        Row row = mRows.get(mRow);
        int columns = columns();

        switch (key) {
            case LEFT:
                if (mIsGrid ? row.selected % columns == 0 : row.selected == 0) {
                    return false;
                }
                row.selected--;
                return true;
            case RIGHT:
                if (row.selected < row.items.size() - 1 && !(mIsGrid && row.selected % columns == columns - 1)) {
                    row.selected++;
                }
                loadMore(row);
                return true;
            case UP:
            case PAGE_UP: {
                int times = key == Key.UP ? 1 : 3;
                boolean isMoved = false;
                for (int i = 0; i < times; i++) {
                    if (mIsGrid && row.selected >= columns) {
                        row.selected -= columns;
                        isMoved = true;
                    } else if (!mIsGrid && mRow > 0) {
                        mRow--;
                        isMoved = true;
                    }
                }
                return isMoved;
            }
            case DOWN:
            case PAGE_DOWN: {
                int times = key == Key.DOWN ? 1 : 3;
                for (int i = 0; i < times; i++) {
                    if (mIsGrid) {
                        if (row.selected / columns < (row.items.size() - 1) / columns) {
                            row.selected = Math.min(row.selected + columns, row.items.size() - 1);
                        }
                        loadMore(row);
                    } else if (mRow < mRows.size() - 1) {
                        mRow++;
                    }
                }
                return true;
            }
            case OK:
                mApp.openItem(selected());
                return true;
            case MENU:
                ItemMenu.open(mApp, selected(), () -> remove(selected()));
                return true;
            default:
                return false;
        }
    }

    boolean isTop() {
        return mRows.isEmpty() || (mIsGrid ? mRows.get(0).selected < columns() : mRow == 0);
    }

    private void loadMore(Row row) {
        int left = row.items.size() - 1 - row.selected;

        if (row.isLoading || row.isEnd || row.group == null || left > (mIsGrid ? columns() * 2 : 4)) {
            return;
        }

        row.isLoading = true;
        mApp.load(() -> Yt.content().continueGroup(row.group), next -> {
            row.isLoading = false;
            if (next == null || next.getMediaItems() == null || !append(row, next.getMediaItems())) {
                row.isEnd = true;
            } else {
                row.group = next;
            }
            mApp.redraw();
        }, e -> {
            row.isLoading = false;
            row.isEnd = true;
        });
    }

    boolean isMoving() {
        return mIsMoving;
    }

    private double rowHeight(Row row) {
        return (row.title != null && !row.title.isEmpty() ? TITLE : 0) + IMAGE + INFO + GAP;
    }

    void draw(Graphics2D g, double x, double y, double width, double height, boolean isFocused) {
        mX = x;
        mY = y;
        mWidth = width;
        mHeight = height;
        long now = System.nanoTime();
        double step = Math.min(0.05, (now - mLastNs) / 1e9);
        mLastNs = now;
        mIsMoving = false;
        Shape clip = g.getClip();
        g.clip(new Rectangle((int) x - 24, (int) y, (int) width + 48, (int) height));

        if (mIsGrid) {
            drawGrid(g, step, isFocused);
        } else {
            drawRows(g, step, isFocused);
        }

        g.setClip(clip);
    }

    private double move(double from, double to, double step) {
        if (Math.abs(to - from) < 0.5) {
            return to;
        }
        mIsMoving = true;
        return from + (to - from) * (1 - Math.exp(-step * 16));
    }

    private void drawGrid(Graphics2D g, double step, boolean isFocused) {
        if (mRows.isEmpty()) {
            return;
        }
        Row row = mRows.get(0);
        int columns = columns();
        double cell = IMAGE + INFO + GAP;
        double target = Math.max(0, row.selected / columns * cell - (mHeight - cell) / 3);
        double end = ((row.items.size() - 1) / columns + 1) * cell - mHeight + 16;
        mScroll = move(mScroll, Math.min(target, Math.max(0, end)), step);

        for (int pass = 0; pass < 2; pass++) { // the selected one is above the others
            for (int i = 0; i < row.items.size(); i++) {
                double y = mY + 16 + i / columns * cell - mScroll;
                boolean isSelected = isFocused && i == row.selected;
                if (y < mY + mHeight && y + cell > mY && isSelected == (pass == 1)) {
                    card(g, row.items.get(i), mX + i % columns * (CARD + GAP), y, isSelected);
                }
            }
        }
    }

    private void drawRows(Graphics2D g, double step, boolean isFocused) {
        double target = 0;
        double total = 0;
        for (int i = 0; i < mRows.size(); i++) {
            if (i < mRow) {
                target += rowHeight(mRows.get(i));
            }
            total += rowHeight(mRows.get(i));
        }
        mScroll = move(mScroll, Math.max(0, Math.min(target, total - mHeight + 40)), step);
        double y = mY - mScroll;

        for (int r = 0; r < mRows.size(); r++) {
            Row row = mRows.get(r);
            double height = rowHeight(row);

            if (y < mY + mHeight && y + height > mY) {
                double top = y + 8;
                if (row.title != null && !row.title.isEmpty()) {
                    Draw.text(g, Draw.cut(g, row.title, mWidth, 30, true), mX, y + 42, 30, true, r == mRow && isFocused ? Color.WHITE : Draw.TEXT_DIM);
                    top = y + TITLE;
                }
                double cell = CARD + GAP;
                double end = Math.max(0, row.items.size() * cell - GAP - mWidth);
                row.scroll = move(row.scroll, Math.min(end, Math.max(0, (row.selected - 1) * cell)), step);

                for (int pass = 0; pass < 2; pass++) {
                    for (int i = 0; i < row.items.size(); i++) {
                        double x = mX + i * cell - row.scroll;
                        boolean isSelected = isFocused && r == mRow && i == row.selected;
                        if (x < mX + mWidth + 24 && x + CARD > mX - 24 && isSelected == (pass == 1)) {
                            card(g, row.items.get(i), x, top, isSelected);
                        }
                    }
                }
            }
            y += height;
        }
    }

    private void card(Graphics2D g, MediaItem item, double x, double y, boolean isSelected) {
        double grow = isSelected ? 10 : 0;
        x -= grow;
        y -= grow * 0.7;
        double w = CARD + grow * 2;
        double h = IMAGE + grow * 2 * 9 / 16;
        Draw.rect(g, isSelected ? Draw.SELECTED : Draw.CARD, x, y, w, h + INFO, 0);
        boolean isRound = item.getType() == MediaItem.TYPE_CHANNEL;
        double iw = isRound ? h - 16 : w;
        BufferedImage image = mApp.images.get(item.getCardImageUrl(), mApp.pixels(isRound ? IMAGE - 16 : CARD), mApp.pixels(isRound ? IMAGE - 16 : IMAGE), isRound ? mApp.pixels(IMAGE / 2) : 0);
        Draw.rect(g, new Color(0x222222), x, y, w, h, 0);
        if (image != null) {
            g.drawImage(image, (int) Math.round(x + (w - iw) / 2), (int) Math.round(y + (isRound ? 8 : 0)), (int) Math.round(iw), (int) Math.round(isRound ? iw : h), null);
        }

        String badge = item.getBadgeText();
        if (badge == null && item.getDurationMs() > 0) {
            badge = time(item.getDurationMs() / 1000);
        }
        if (badge != null && !badge.isEmpty()) {
            double bw = Draw.width(g, badge, 20, true) + 16;
            Draw.rect(g, item.isLive() ? Draw.RED : new Color(0xCC000000, true), x + w - bw - 8, y + h - 40, bw, 30, 4);
            Draw.text(g, badge, x + w - bw, y + h - 18, 20, true, Color.WHITE);
        }
        if (item.getPercentWatched() > 0) {
            Draw.rect(g, new Color(0x99555555, true), x, y + h - 6, w, 6, 0);
            Draw.rect(g, Draw.RED, x, y + h - 6, w * Math.min(100, item.getPercentWatched()) / 100, 6, 0);
        }

        Color text = isSelected ? Color.BLACK : Draw.TEXT;
        List<String> lines = Draw.lines(g, item.getTitle(), w - 24, 23, false, 2);
        for (int i = 0; i < lines.size(); i++) {
            Draw.text(g, lines.get(i), x + 12, y + h + 31 + i * 28, 23, false, text);
        }
        if (item.getSecondTitle() != null) {
            Draw.text(g, Draw.cut(g, item.getSecondTitle().toString().replace('\n', ' '), w - 24, 18, false), x + 12, y + h + 90, 18, false,
                    isSelected ? new Color(0x343434) : Draw.TEXT_DIM);
        }
    }

    static String time(long seconds) {
        seconds = Math.max(0, seconds);
        return seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60) : String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    /** Selects the card under the mouse */
    boolean hover(double x, double y) {
        if (x < mX || x > mX + mWidth || y < mY || y > mY + mHeight || mRows.isEmpty()) {
            return false;
        }

        if (mIsGrid) {
            Row row = mRows.get(0);
            int columns = columns();
            int column = (int) ((x - mX) / (CARD + GAP));
            int i = (int) ((y - mY - 16 + mScroll) / (IMAGE + INFO + GAP)) * columns + column;
            if (column >= columns || i >= row.items.size()) {
                return false;
            }
            row.selected = i;
            return true;
        }

        double top = mY - mScroll;
        for (int r = 0; r < mRows.size(); r++) {
            Row row = mRows.get(r);
            if (y >= top && y < top + rowHeight(row)) {
                int i = (int) ((x - mX + row.scroll) / (CARD + GAP));
                if (i >= row.items.size()) {
                    return false;
                }
                mRow = r;
                row.selected = i;
                return true;
            }
            top += rowHeight(row);
        }
        return false;
    }
}
