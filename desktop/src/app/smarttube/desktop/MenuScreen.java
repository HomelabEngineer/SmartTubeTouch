package app.smarttube.desktop;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;

/** SmartTube's side panel with choices */
final class MenuScreen extends Screen {
    private static final double WIDTH = 700;
    private static final double ROW = 74;

    private static final class Item {
        Supplier<String> title;
        Supplier<String> value;
        Boolean isChecked;
        Runnable action;
        boolean isKept;
    }

    private final String mTitle;
    private final List<Item> mItems = new ArrayList<>();
    private int mSelected;
    private double mScroll;
    private double mLeft;
    private double mTop;

    MenuScreen(App app, String title) {
        super(app);
        mTitle = title;
    }

    private Item item(Supplier<String> title, Supplier<String> value, Boolean isChecked, boolean isKept, Runnable action) {
        Item item = new Item();
        item.title = title;
        item.value = value;
        item.isChecked = isChecked;
        item.isKept = isKept;
        item.action = action;
        mItems.add(item);
        return item;
    }

    void add(String title, Runnable action) {
        item(() -> title, null, null, false, action);
    }

    /** One of several, the checked one is selected first */
    void addChecked(String title, boolean isChecked, Runnable action) {
        if (isChecked && mSelected == 0) {
            mSelected = mItems.size();
        }
        item(() -> title, null, isChecked, false, action);
    }

    /** The menu stays open, the value may change */
    void addValue(String title, Supplier<String> value, Runnable action) {
        item(() -> title, value, null, true, action);
    }

    void addSwitch(String title, Supplier<Boolean> value, Runnable action) {
        item(() -> title, () -> value.get() ? "On" : "Off", null, true, action);
    }

    @Override
    boolean isOpaque() {
        return false;
    }

    @Override
    void draw(Graphics2D g, double width) {
        mLeft = width - WIDTH;
        Draw.rect(g, new Color(0x66000000, true), 0, 0, width, 1080, 0);
        Draw.rect(g, Draw.PANEL, mLeft, 0, WIDTH, 1080, 0);
        List<String> title = Draw.lines(g, mTitle, WIDTH - 80, 34, true, 2);
        mTop = 60 + title.size() * 44;
        for (int i = 0; i < title.size(); i++) {
            Draw.text(g, title.get(i), mLeft + 40, 74 + i * 44, 34, true, Color.WHITE);
        }
        double visible = 1080 - mTop - 20;
        mScroll = Math.max(0, Math.min(mScroll, mItems.size() * ROW - visible));
        mScroll = Math.min(mScroll, mSelected * ROW);
        mScroll = Math.max(mScroll, (mSelected + 1) * ROW - visible);
        Shape clip = g.getClip();
        g.clip(new Rectangle((int) mLeft, (int) mTop, (int) WIDTH, (int) visible));

        for (int i = 0; i < mItems.size(); i++) {
            Item item = mItems.get(i);
            double y = mTop + i * ROW - mScroll;
            boolean isSelected = i == mSelected;
            if (isSelected) {
                Draw.rect(g, Draw.SELECTED, mLeft + 20, y + 4, WIDTH - 40, ROW - 8, 8);
            }
            Color color = isSelected ? Color.BLACK : Draw.TEXT;
            double x = mLeft + 40;
            if (item.isChecked != null) {
                Draw.rect(g, item.isChecked ? Draw.ACCENT : new Color(0x66888888, true), x, y + 26, 22, 22, 11);
                x += 42;
            }
            double valueWidth = 0;
            if (item.value != null) {
                String value = Draw.cut(g, item.value.get(), 300, 25, false);
                valueWidth = Draw.width(g, value, 25, false) + 20;
                Draw.text(g, value, mLeft + WIDTH - 20 - valueWidth, y + 46, 25, false, isSelected ? new Color(0x343434) : Draw.TEXT_DIM);
            }
            Draw.text(g, Draw.cut(g, item.title.get(), mLeft + WIDTH - 40 - valueWidth - x, 27, false), x, y + 47, 27, false, color);
        }
        g.setClip(clip);
    }

    @Override
    boolean key(Key key, String text) {
        switch (key) {
            case UP:
                mSelected = (mSelected + mItems.size() - 1) % mItems.size();
                return true;
            case DOWN:
                mSelected = (mSelected + 1) % mItems.size();
                return true;
            case PAGE_UP:
                mSelected = Math.max(0, mSelected - 10);
                return true;
            case PAGE_DOWN:
                mSelected = Math.min(mItems.size() - 1, mSelected + 10);
                return true;
            case OK: {
                Item item = mItems.get(mSelected);
                if (!item.isKept) {
                    app.close(this);
                }
                item.action.run();
                return true;
            }
            case LEFT:
            case MENU:
                app.close(this);
                return true;
            case BACK:
                return false;
            default:
                return true;
        }
    }

    private int at(double x, double y) {
        int i = (int) Math.floor((y - mTop + mScroll) / ROW);
        return x > mLeft && y > mTop && i < mItems.size() ? i : -1;
    }

    @Override
    void hover(double x, double y) {
        int i = at(x, y);
        if (i >= 0) {
            mSelected = i;
            app.redraw();
        }
    }

    @Override
    void click(double x, double y) {
        if (x < mLeft) {
            app.close(this);
        } else if (at(x, y) >= 0) {
            mSelected = at(x, y);
            key(Key.OK, null);
        }
    }
}
