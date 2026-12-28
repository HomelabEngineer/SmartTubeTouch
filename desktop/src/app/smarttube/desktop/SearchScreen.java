package app.smarttube.desktop;

import java.awt.*;
import java.util.*;
import java.util.List;

import app.smarttube.desktop.Draw.Icon;

/** On-screen keyboard for a gamepad. A real keyboard works too. */
final class SearchScreen extends Screen {
    private static final String[] LETTERS = {"1234567890", "qwertyuiop", "asdfghjkl'", "zxcvbnm,.-"};
    private static final double KEY = 84;
    private static final double LEFT = 110;
    private static final double TOP = 230;
    private String mText = "";
    private List<String> mTags = Collections.emptyList();
    private int mRow = 1;
    private int mColumn;
    private int mTag = -1;
    private long mTagsAtMs;
    /** Enter starts the search after typing on a real keyboard */
    private boolean mIsTyping;

    SearchScreen(App app) {
        super(app);
        loadTags();
    }

    private void loadTags() {
        String text = mText;
        app.load(() -> Yt.content().getSearchTags(text), tags -> {
            if (text.equals(mText)) {
                mTags = tags != null ? tags.subList(0, Math.min(9, tags.size())) : Collections.emptyList();
                mTag = Math.min(mTag, mTags.size() - 1);
                app.redraw();
            }
        }, e -> {});
    }

    private void setText(String text) {
        mText = text;
        mTagsAtMs = System.currentTimeMillis() + 300;
    }

    @Override
    void tick() {
        if (mTagsAtMs > 0 && System.currentTimeMillis() > mTagsAtMs) {
            mTagsAtMs = 0;
            loadTags();
        }
    }

    private void submit(String text) {
        if (!text.trim().isEmpty()) {
            app.open(ContentScreen.search(app, text.trim()));
        }
    }

    @Override
    void draw(Graphics2D g, double width) {
        Draw.rect(g, Draw.BACKGROUND, 0, 0, width, 1080, 0);
        Draw.rect(g, new Color(0x282828), LEFT, 90, width - LEFT * 2, 90, 45);
        Icon.SEARCH.draw(g, LEFT + 28, 115, 40, Draw.TEXT_DIM);
        String shown = mText;
        while (Draw.width(g, shown, 38, false) > width - LEFT * 2 - 140) {
            shown = shown.substring(1);
        }
        Draw.text(g, mText.isEmpty() ? "Search YouTube" : shown + "|", LEFT + 90, 149, 38, false, mText.isEmpty() ? Draw.TEXT_DIM : Color.WHITE);

        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 10; c++) {
                button(g, LETTERS[r].substring(c, c + 1), null, LEFT + c * KEY, TOP + r * KEY, KEY, mTag < 0 && mRow == r && mColumn == c);
            }
        }
        button(g, "Space", null, LEFT, TOP + 4 * KEY, KEY * 4, isWide(0));
        button(g, null, Icon.BACKSPACE, LEFT + KEY * 4, TOP + 4 * KEY, KEY * 2, isWide(1));
        button(g, "Search", null, LEFT + KEY * 6, TOP + 4 * KEY, KEY * 4, isWide(2));
        Draw.text(g, "X: delete a letter     Start: search", LEFT + 6, TOP + 5 * KEY + 50, 24, false, Draw.TEXT_DIM);

        double x = LEFT + 10 * KEY + 50;
        for (int i = 0; i < mTags.size(); i++) {
            boolean isSelected = i == mTag;
            if (isSelected) {
                Draw.rect(g, Draw.SELECTED, x, TOP + i * 72 + 4, width - LEFT - x, 64, 8);
            }
            Draw.text(g, Draw.cut(g, mTags.get(i), width - LEFT - x - 40, 28, false), x + 20, TOP + i * 72 + 46, 28, false, isSelected ? Color.BLACK : Draw.TEXT);
        }
    }

    private int wide() {
        return mColumn < 4 ? 0 : mColumn < 6 ? 1 : 2;
    }

    private boolean isWide(int index) {
        return mTag < 0 && mRow == 4 && wide() == index;
    }

    private static void button(Graphics2D g, String text, Icon icon, double x, double y, double w, boolean isSelected) {
        Draw.rect(g, isSelected ? Draw.SELECTED : new Color(0x282828), x + 4, y + 4, w - 8, KEY - 8, 8);
        Color color = isSelected ? Color.BLACK : Draw.TEXT;
        if (icon != null) {
            icon.draw(g, x + w / 2 - 18, y + KEY / 2 - 18, 36, color);
        } else {
            Draw.centered(g, text, x + w / 2, y + KEY / 2 + 11, 32, false, color);
        }
    }

    @Override
    boolean key(Key key, String text) {
        boolean isTyping = mIsTyping;
        mIsTyping = key == Key.TEXT || key == Key.DELETE;

        switch (key) {
            case TEXT: setText(mText + text); return true;
            case DELETE: case SEARCH: if (!mText.isEmpty()) setText(mText.substring(0, mText.offsetByCodePoints(mText.length(), -1))); return true;
            case PLAY_PAUSE: submit(mText); return true;
            case LEFT:
                if (mTag >= 0) {
                    mTag = -1;
                } else if (mRow == 4) {
                    mColumn = wide() == 2 ? 4 : 0;
                } else {
                    mColumn = Math.max(0, mColumn - 1);
                }
                return true;
            case RIGHT:
                if (mTag < 0) {
                    boolean isEnd = mRow == 4 ? wide() == 2 : mColumn == 9;
                    if (!isEnd) {
                        mColumn = mRow == 4 ? wide() == 0 ? 4 : 6 : mColumn + 1;
                    } else if (!mTags.isEmpty()) {
                        mTag = Math.min(mTags.size() - 1, mRow);
                    }
                }
                return true;
            case UP:
                if (mTag >= 0) mTag = Math.max(0, mTag - 1); else mRow = Math.max(0, mRow - 1);
                return true;
            case DOWN:
                if (mTag >= 0) mTag = Math.min(mTags.size() - 1, mTag + 1); else mRow = Math.min(4, mRow + 1);
                return true;
            case OK:
                if (isTyping) submit(mText); else press();
                return true;
            default:
                return false;
        }
    }

    private void press() {
        if (mTag >= 0) {
            mText = mTags.get(mTag);
            submit(mText);
        } else if (mRow < 4) {
            setText(mText + LETTERS[mRow].charAt(mColumn));
        } else if (wide() == 0) {
            setText(mText + " ");
        } else if (wide() == 1) {
            key(Key.DELETE, null);
        } else {
            submit(mText);
        }
    }

    private boolean point(double x, double y) {
        double column = (x - LEFT) / KEY, row = (y - TOP) / KEY;
        if (column >= 0 && column < 10 && row >= 0 && row < 5) {
            mTag = -1;
            mRow = (int) row;
            mColumn = (int) column;
            return true;
        }
        int tag = (int) Math.floor((y - TOP) / 72);
        if (column > 10.5 && tag >= 0 && tag < mTags.size()) {
            mTag = tag;
            return true;
        }
        return false;
    }

    @Override
    void hover(double x, double y) {
        if (point(x, y)) {
            app.redraw();
        }
    }

    @Override
    void click(double x, double y) {
        if (point(x, y)) {
            press();
        }
    }
}
