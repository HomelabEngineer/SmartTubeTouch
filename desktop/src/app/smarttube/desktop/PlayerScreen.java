package app.smarttube.desktop;

import com.google.gson.*;
import com.liskovsoft.mediaserviceinterfaces.data.*;

import java.awt.*;
import java.util.*;
import java.util.List;

import app.smarttube.desktop.Draw.Icon;

/** The video with the controls over it */
final class PlayerScreen extends Screen {
    private static final long HIDE_MS = 4_000;
    private static final int SEEK_SEC = 10;
    private static final double RESTART_PERCENT = 95;
    private static final long HISTORY_MS = 60_000;
    private static final Color LINE = new Color(0x66FFFFFF, true);
    private static final Color SEGMENT = new Color(0x00D400);

    /** Where the arrows go */
    private enum Focus { BAR, BUTTONS, SUGGESTIONS }

    private enum Button {
        PREVIOUS(Icon.PREVIOUS, "Previous"), PLAY(Icon.PLAY, "Play or pause"), NEXT(Icon.NEXT, "Next"), LIKE(Icon.LIKE, "Like"), DISLIKE(Icon.DISLIKE, "Dislike"),
        SUBSCRIBE(Icon.SUBSCRIBE, "Subscribe"), CHANNEL(Icon.CHANNELS, "Channel"), PLAYLIST(Icon.PLAYLISTS, "Save to a playlist"), QUALITY(Icon.QUALITY, "Quality"),
        SPEED(Icon.SPEED, "Speed"), SUBTITLES(Icon.SUBTITLES, "Subtitles"), SPONSOR(Icon.SHIELD, "SponsorBlock");

        final Icon icon;
        final String title;

        Button(Icon icon, String title) {
            this.icon = icon;
            this.title = title;
        }
    }

    private final Deque<MediaItem> mHistory = new ArrayDeque<>();
    private MediaItem mItem;
    private MediaItemFormatInfo mInfo;
    private MediaItemMetadata mMetadata;
    private List<SponsorSegment> mSegments = Collections.emptyList();
    private final Set<SponsorSegment> mSkipped = new HashSet<>();
    private Shelves mSuggestions;
    private int mGeneration;
    private boolean mIsYtDlp;
    private boolean mIsLoading;
    private boolean mIsBuffering;
    private boolean mIsPaused;
    private boolean mIsPausedByPage;
    private String mError;
    private double mPosition;
    private double mDuration;
    private double mCached;
    private double mSeekTarget = -1;
    private long mSeekMs;
    private int mHeight;
    private int mLike;
    private boolean mIsSubscribed;
    private String mSubtitle;
    private double mSpeed = 1;
    private Focus mFocus = Focus.BAR;
    private Button mButton = Button.PLAY;
    private long mHideAtMs;
    private long mHistoryMs;
    private String mStats = "";

    PlayerScreen(App app, MediaItem item) {
        super(app);
        play(item);
    }

    // Playback

    void play(MediaItem item) {
        saveHistory();
        if (mItem != null) {
            mHistory.push(mItem);
        }
        start(item);
    }

    private void start(MediaItem item) {
        int generation = ++mGeneration;
        mItem = item;
        mInfo = null;
        mMetadata = null;
        mSegments = Collections.emptyList();
        mSkipped.clear();
        mSuggestions = null;
        mError = null;
        mIsLoading = true;
        mIsYtDlp = false;
        mDuration = item.getDurationMs() > 0 ? item.getDurationMs() / 1000.0 : 0;
        mPosition = item.getStartTimeSeconds() > 0 ? item.getStartTimeSeconds() :
                item.getPercentWatched() < RESTART_PERCENT ? mDuration * item.getPercentWatched() / 100 : 0;
        mCached = 0;
        mSeekTarget = -1;
        mHeight = Settings.maxHeight();
        mLike = 0;
        mIsSubscribed = false;
        mSubtitle = null;
        mFocus = Focus.BAR;
        mStats = "";
        app.mpv.send("stop");
        show();
        String videoId = item.getVideoId();

        if (Settings.is("ytdlp_only", false)) {
            open();
        } else {
            app.load(() -> Yt.formats(videoId), info -> {
                if (generation == mGeneration) {
                    mInfo = info;
                    open();
                }
            }, e -> {
                if (generation == mGeneration) {
                    open();
                }
            });
        }

        app.load(() -> Yt.items().getMetadata(item), metadata -> {
            if (generation == mGeneration && metadata != null) {
                mMetadata = metadata;
                mLike = metadata.getLikeStatus();
                mIsSubscribed = metadata.isSubscribed();
                if (metadata.getSuggestions() != null) {
                    mSuggestions = new Shelves(app, false);
                    metadata.getSuggestions().forEach(mSuggestions::add);
                }
                app.redraw();
            }
        }, e -> {});

        app.load(() -> Yt.sponsorSegments(videoId), segments -> {
            if (generation == mGeneration) {
                mSegments = segments;
                app.redraw();
            }
        }, e -> {});
    }

    /** Starts from the current position, e.g. after another quality is chosen */
    private void open() {
        mIsLoading = true;
        mError = null;
        app.mpv.set("pause", false);
        app.mpv.set("speed", mSpeed);
        app.mpv.set("force-media-title", String.valueOf(mItem.getTitle()));
        app.mpv.set("start", mPosition > 1 ? String.valueOf((long) mPosition) : "none");
        boolean isLive = mInfo != null && mInfo.isLive();
        MediaFormat video = mInfo != null ? Streams.pickVideo(mInfo.getAdaptiveFormats(), mHeight, Settings.hdr()) : null;
        MediaFormat audio = mInfo != null ? Streams.pickAudio(mInfo.getAdaptiveFormats()) : null;
        // The plain links of a livestream end after a few seconds and its HLS link takes long to start
        mIsYtDlp = isLive || video == null || audio == null;

        if (mIsYtDlp) {
            app.mpv.set("ytdl", true);
            app.mpv.set("ytdl-format", Streams.ytdlFormat(mHeight, Settings.hdr()));
            app.mpv.set("ytdl-raw-options", Map.of("write-subs", "", "sub-langs", "all,-live_chat"));
            app.mpv.set("sid", "no");
            app.mpv.send("loadfile", "https://www.youtube.com/watch?v=" + mItem.getVideoId());
            mStats = isLive ? "Live" : "yt-dlp";
        } else {
            app.mpv.set("ytdl", false);
            if (mInfo.getClientInfo() != null) {
                app.mpv.set("user-agent", mInfo.getClientInfo().getUserAgent());
            }
            app.mpv.send("loadfile", Streams.join(video.getUrl(), audio.getUrl()));
            mStats = Streams.height(video) + "p" + (Streams.number(video.getFps()) > 30 ? Streams.number(video.getFps()) : "") + (Streams.isHdr(video) ? " HDR" : "");
        }
        app.redraw();
    }

    @Override
    void event(String name, JsonObject event) {
        if (name.equals("file-loaded")) {
            mIsLoading = false;
            if (mSubtitle != null && !mIsYtDlp) {
                addSubtitle(mSubtitle);
            }
            show();
        } else if (name.equals("end-file")) {
            String reason = event.has("reason") ? event.get("reason").getAsString() : "";
            if (reason.equals("eof")) {
                finish();
            } else if (reason.equals("error")) {
                if (!mIsYtDlp) { // the link is refused or expired
                    mInfo = null;
                    open();
                } else {
                    mIsLoading = false;
                    mError = "This video can't be played" + (event.has("file_error") ? " (" + event.get("file_error").getAsString() + ")" : "");
                    if (mInfo == null) {
                        explain();
                    }
                    app.redraw();
                }
            }
        }
    }

    /** YouTube's own words are better, e.g. "Private video" */
    private void explain() {
        int generation = mGeneration;
        String videoId = mItem.getVideoId();
        app.load(() -> Yt.items().getFormatInfo(videoId), info -> {
            if (generation == mGeneration && mError != null && info != null && info.isUnplayable() && info.getPlayabilityReason() != null) {
                mError = info.getPlayabilityReason();
                app.redraw();
            }
        }, e -> {});
    }

    private void finish() {
        saveHistory();
        MediaItem next = mMetadata != null ? mMetadata.getNextVideo() : null;
        if (Settings.is("autoplay", true) && next != null && next.getVideoId() != null) {
            play(next);
        } else {
            app.close(this);
        }
    }

    private void next() {
        MediaItem next = mMetadata != null ? mMetadata.getNextVideo() : null;
        if (next != null && next.getVideoId() != null) {
            play(next);
        } else {
            app.toast("There is no next video");
        }
    }

    private void previous() {
        if (mHistory.isEmpty()) {
            seekTo(0);
        } else {
            saveHistory();
            start(mHistory.pop());
        }
    }

    private void saveHistory() {
        mHistoryMs = System.currentTimeMillis();
        if (mItem != null && mPosition > 5 && Yt.isSigned()) {
            String videoId = mItem.getVideoId();
            float position = (float) mPosition;
            app.background(() -> Yt.items().updateHistoryPosition(videoId, position));
        }
    }

    private void seekTo(double seconds) {
        mSeekTarget = Math.max(0, mDuration > 0 ? Math.min(seconds, mDuration - 1) : seconds);
        mSeekMs = System.currentTimeMillis();
        app.mpv.send("seek", mSeekTarget, "absolute");
        show();
    }

    private void seekBy(double seconds) {
        if (!mIsLoading) {
            seekTo((mSeekTarget >= 0 ? mSeekTarget : mPosition) + seconds);
        }
    }

    private void togglePause() {
        app.mpv.send("cycle", "pause");
        show();
    }

    @Override
    void property(String name, JsonElement value) {
        boolean isNumber = value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber();
        switch (name) {
            case "time-pos":
                if (isNumber && !mIsLoading) {
                    mPosition = value.getAsDouble();
                    if (mSeekTarget >= 0 && System.currentTimeMillis() - mSeekMs > 700) {
                        mSeekTarget = -1;
                    }
                    skipSegments();
                    if (isControlsShown()) {
                        app.redraw();
                    }
                }
                break;
            case "duration":
                if (isNumber && value.getAsDouble() > 0) {
                    mDuration = value.getAsDouble();
                }
                break;
            case "demuxer-cache-time":
                mCached = isNumber ? value.getAsDouble() : 0;
                break;
            case "pause":
                mIsPaused = value.isJsonPrimitive() && value.getAsBoolean();
                show();
                break;
            case "paused-for-cache":
                mIsBuffering = value.isJsonPrimitive() && value.getAsBoolean();
                app.redraw();
                break;
        }
    }

    private void skipSegments() {
        if (mSeekTarget >= 0) {
            return;
        }
        long ms = (long) (mPosition * 1000);
        for (SponsorSegment s : mSegments) {
            boolean isSkip = s.getAction() == null || s.getAction().equals(SponsorSegment.ACTION_SKIP);
            // Once: going back to a skipped part plays it
            if (isSkip && ms >= s.getStartMs() && ms < s.getEndMs() - 500 && mSkipped.add(s)) {
                int i = Arrays.asList(Settings.SPONSOR_CATEGORIES).indexOf(s.getCategory());
                if (mDuration > 0 && s.getEndMs() / 1000.0 > mDuration - 1) {
                    finish();
                    return;
                }
                app.mpv.send("seek", s.getEndMs() / 1000.0, "absolute+exact");
                app.toast("Skipped: " + (i >= 0 ? Settings.SPONSOR_NAMES[i] : s.getCategory()));
                return;
            }
        }
    }

    @Override
    void tick() {
        if (mHideAtMs > 0 && System.currentTimeMillis() > mHideAtMs && isControlsShown() && !mIsPaused && mFocus != Focus.SUGGESTIONS && app.isTop(this)) {
            mHideAtMs = 0;
            mFocus = Focus.BAR;
            app.redraw();
        }
        if (!mIsLoading && !mIsPaused && System.currentTimeMillis() - mHistoryMs > HISTORY_MS) {
            saveHistory();
        }
    }

    @Override
    void onShown() {
        if (mIsPausedByPage) {
            mIsPausedByPage = false;
            app.mpv.set("pause", false);
        }
    }

    private void openPage(Screen page) {
        if (!mIsPaused) {
            mIsPausedByPage = true;
            app.mpv.set("pause", true);
        }
        app.open(page);
    }

    @Override
    void onClosed() {
        saveHistory();
        mGeneration++;
        app.mpv.send("stop");
        app.mpv.set("speed", 1);
    }

    // Controls

    private boolean isControlsShown() {
        return mHideAtMs > 0;
    }

    private void show() {
        mHideAtMs = System.currentTimeMillis() + HIDE_MS;
        app.redraw();
    }

    @Override
    boolean isEmpty() {
        return !isControlsShown() && !mIsLoading && !mIsBuffering && mError == null;
    }

    @Override
    boolean isMoving() {
        return (mIsLoading || mIsBuffering) && mError == null || mFocus == Focus.SUGGESTIONS && mSuggestions != null && mSuggestions.isMoving();
    }

    @Override
    boolean key(Key key, String text) {
        switch (key) {
            case PLAY_PAUSE: togglePause(); return true;
            case SEEK_BACK: seekBy(-SEEK_SEC); return true;
            case SEEK_FORWARD: seekBy(SEEK_SEC); return true;
            case NEXT: next(); return true;
            case PREVIOUS: previous(); return true;
            case SEARCH: openPage(new SearchScreen(app)); return true;
            case TEXT:
                switch (text) {
                    case " ": case "k": togglePause(); break;
                    case "+": case "=": volume(5); break;
                    case "-": volume(-5); break;
                    case "m": app.mpv.send("cycle", "mute"); break;
                    case "f": app.onKey(Key.FULLSCREEN, null); break;
                }
                return true;
            case BACK:
                if (mFocus == Focus.SUGGESTIONS) {
                    mFocus = Focus.BUTTONS;
                    show();
                    return true;
                }
                if (isControlsShown() && !mIsLoading && !mIsPaused && mError == null) {
                    mHideAtMs = 0;
                    mFocus = Focus.BAR;
                    return true;
                }
                return false;
            default:
        }

        if (mFocus == Focus.SUGGESTIONS) {
            if (key == Key.UP && mSuggestions.isTop()) {
                mFocus = Focus.BUTTONS;
                show();
                return true;
            }
            return mSuggestions.key(key);
        }

        if (!isControlsShown()) {
            switch (key) {
                case OK: togglePause(); return true;
                case LEFT: seekBy(-SEEK_SEC); return true;
                case RIGHT: seekBy(SEEK_SEC); return true;
                default: show(); return true;
            }
        }

        show();
        switch (key) {
            case LEFT:
                if (mFocus == Focus.BAR) seekBy(-SEEK_SEC); else mButton = Button.values()[Math.max(0, mButton.ordinal() - 1)];
                return true;
            case RIGHT:
                if (mFocus == Focus.BAR) seekBy(SEEK_SEC); else mButton = Button.values()[Math.min(Button.values().length - 1, mButton.ordinal() + 1)];
                return true;
            case UP:
                mFocus = Focus.BAR;
                return true;
            case DOWN:
                if (mFocus == Focus.BAR) {
                    mFocus = Focus.BUTTONS;
                } else if (mSuggestions != null && !mSuggestions.isEmpty()) {
                    mFocus = Focus.SUGGESTIONS;
                }
                return true;
            case OK:
                if (mError != null) {
                    open();
                } else if (mFocus == Focus.BAR) {
                    togglePause();
                } else {
                    press(mButton);
                }
                return true;
            case MENU:
                mFocus = Focus.BUTTONS;
                mButton = Button.QUALITY;
                return true;
            default:
                return true;
        }
    }

    private void volume(int change) {
        double volume = Math.max(0, Math.min(100, app.mpv.number("volume", 100) + change));
        app.mpv.set("volume", volume);
        Settings.set("volume", (int) volume);
        app.toast("Volume " + (int) volume + "%");
    }

    private void press(Button button) {
        switch (button) {
            case PLAY: togglePause(); break;
            case NEXT: next(); break;
            case PREVIOUS: previous(); break;
            case LIKE: rate(MediaItemMetadata.LIKE_STATUS_LIKE); break;
            case DISLIKE: rate(MediaItemMetadata.LIKE_STATUS_DISLIKE); break;
            case SUBSCRIBE: subscribe(); break;
            case CHANNEL:
                if (channelId() != null) {
                    openPage(ContentScreen.channel(app, author(), channelId()));
                }
                break;
            case PLAYLIST:
                if (isSigned()) {
                    ItemMenu.openPlaylists(app, mItem.getVideoId());
                }
                break;
            case QUALITY: chooseQuality(); break;
            case SPEED: chooseSpeed(); break;
            case SUBTITLES: chooseSubtitles(); break;
            case SPONSOR: SettingsMenu.categories(app); break;
        }
    }

    private boolean isSigned() {
        if (!Yt.isSigned()) {
            app.toast("Sign in first: Settings > Account");
        }
        return Yt.isSigned();
    }

    private String channelId() {
        return mMetadata != null && mMetadata.getChannelId() != null ? mMetadata.getChannelId() : mItem.getChannelId();
    }

    private String author() {
        return mMetadata != null && mMetadata.getAuthor() != null ? mMetadata.getAuthor() : mItem.getAuthor();
    }

    private void rate(int status) {
        if (!isSigned()) {
            return;
        }
        int old = mLike;
        MediaItem item = mItem;
        mLike = old == status ? MediaItemMetadata.LIKE_STATUS_INDIFFERENT : status;
        app.run(() -> {
            if (status == MediaItemMetadata.LIKE_STATUS_LIKE) {
                if (old == status) Yt.items().removeLike(item); else Yt.items().setLike(item);
            } else {
                if (old == status) Yt.items().removeDislike(item); else Yt.items().setDislike(item);
            }
        }, null);
    }

    private void subscribe() {
        String channelId = channelId();
        if (channelId == null || !isSigned()) {
            return;
        }
        boolean isSubscribed = mIsSubscribed;
        mIsSubscribed = !isSubscribed;
        app.run(() -> {
            if (isSubscribed) Yt.items().unsubscribe(channelId); else Yt.items().subscribe(channelId);
        }, isSubscribed ? "Unsubscribed" : "Subscribed");
    }

    private void chooseQuality() {
        MenuScreen menu = new MenuScreen(app, "Quality");
        List<Integer> heights = mInfo != null ? Streams.heights(mInfo.getAdaptiveFormats()) : new ArrayList<>();
        if (heights.isEmpty()) {
            for (int height : SettingsMenu.HEIGHTS) {
                heights.add(height);
            }
        }
        int current = heights.stream().filter(h -> h <= mHeight).findFirst().orElse(heights.get(heights.size() - 1));
        for (int height : heights) {
            menu.addChecked(SettingsMenu.height(height), height == current, () -> {
                mHeight = height;
                open();
            });
        }
        app.open(menu);
    }

    private void chooseSpeed() {
        MenuScreen menu = new MenuScreen(app, "Speed");
        for (double speed : new double[] {0.25, 0.5, 0.75, 1, 1.25, 1.5, 1.75, 2, 2.5, 3}) {
            menu.addChecked(speed == 1 ? "Normal" : (speed == (int) speed ? "" + (int) speed : "" + speed) + "x", speed == mSpeed, () -> {
                mSpeed = speed;
                app.mpv.set("speed", speed);
            });
        }
        app.open(menu);
    }

    private void chooseSubtitles() {
        MenuScreen menu = new MenuScreen(app, "Subtitles");

        if (mIsYtDlp) {
            JsonElement tracks = app.mpv.send("get_property", "track-list");
            menu.add("Off", () -> app.mpv.set("sid", "no"));
            for (JsonElement track : tracks instanceof JsonArray ? (JsonArray) tracks : new JsonArray()) {
                JsonObject t = track.getAsJsonObject();
                if ("sub".equals(t.get("type").getAsString())) {
                    int id = t.get("id").getAsInt();
                    String title = t.has("title") ? t.get("title").getAsString() : t.has("lang") ? t.get("lang").getAsString() : "" + id;
                    menu.addChecked(title, t.has("selected") && t.get("selected").getAsBoolean(), () -> app.mpv.set("sid", id));
                }
            }
        } else {
            menu.addChecked("Off", mSubtitle == null, () -> {
                mSubtitle = null;
                app.mpv.set("sid", "no");
            });
            List<MediaSubtitle> subtitles = mInfo != null ? mInfo.getSubtitles() : null;
            for (MediaSubtitle s : subtitles != null ? subtitles : Collections.<MediaSubtitle>emptyList()) {
                menu.addChecked(s.getName() != null ? s.getName() : s.getLanguageCode(), s.getBaseUrl() != null && s.getBaseUrl().equals(mSubtitle), () -> {
                    mSubtitle = s.getBaseUrl();
                    addSubtitle(mSubtitle);
                });
            }
        }

        app.open(menu);
    }

    private void addSubtitle(String url) {
        app.mpv.send("sub-add", url.replaceAll("&fmt=[^&]*", "") + "&fmt=vtt", "select");
    }

    // Picture

    @Override
    void draw(Graphics2D g, double width) {
        if (mIsLoading || mError != null) {
            Draw.rect(g, Color.BLACK, 0, 0, width, 1080, 0);
        }

        if (mError != null) {
            List<String> lines = Draw.lines(g, mError, width - 400, 34, false, 4);
            for (int i = 0; i < lines.size(); i++) {
                Draw.centered(g, lines.get(i), width / 2, 480 + i * 44, 34, false, Draw.TEXT);
            }
            Draw.centered(g, "Press OK to try again", width / 2, 500 + lines.size() * 44, 26, false, Draw.TEXT_DIM);
        } else if (mIsLoading || mIsBuffering) {
            Draw.spinner(g, width / 2, 540, 44);
        }

        if (!isControlsShown() && mError == null && !mIsLoading) {
            return;
        }

        boolean isSuggestions = mFocus == Focus.SUGGESTIONS;
        double bottom = isSuggestions ? 560 : 1080;
        g.setPaint(new GradientPaint(0, 0, new Color(0xCC000000, true), 0, 240, new Color(0, true)));
        g.fill(new Rectangle(0, 0, (int) width + 1, 240));
        g.setPaint(new GradientPaint(0, (float) bottom - 380, new Color(0, true), 0, (float) bottom - 60, new Color(0xE6000000, true)));
        g.fill(new Rectangle(0, (int) bottom - 380, (int) width + 1, 1080 - (int) bottom + 380));

        String title = mMetadata != null && mMetadata.getTitle() != null ? mMetadata.getTitle() : mItem.getTitle();
        Draw.text(g, Draw.cut(g, title, width - 420, 40, true), 80, 90, 40, true, Color.WHITE);
        CharSequence second = mMetadata != null && mMetadata.getSecondTitle() != null ? mMetadata.getSecondTitle() : mItem.getSecondTitle();
        Draw.text(g, Draw.cut(g, second != null ? second.toString() : author(), width - 420, 26, false), 80, 134, 26, false, Draw.TEXT_DIM);
        String clock = new java.text.SimpleDateFormat("HH:mm").format(new Date());
        Draw.text(g, clock, width - 80 - Draw.width(g, clock, 34, false), 90, 34, false, Draw.TEXT);
        Draw.text(g, mStats, width - 80 - Draw.width(g, mStats, 22, false), 130, 22, false, Draw.TEXT_DIM);

        drawBar(g, width, bottom - 190);
        drawButtons(g, width, bottom - 140);

        if (isSuggestions && mSuggestions != null) {
            mSuggestions.draw(g, 80, bottom, width - 160, 1080 - bottom, true);
        } else if (mSuggestions != null && !mSuggestions.isEmpty() && mFocus != Focus.BUTTONS) {
            Draw.centered(g, "Suggestions below", width / 2, 1066, 20, false, Draw.TEXT_DIM);
        }
    }

    private void drawBar(Graphics2D g, double width, double y) {
        double position = mSeekTarget >= 0 ? mSeekTarget : mPosition;
        String left = Shelves.time((long) position);
        String right = mDuration > 0 ? Shelves.time((long) mDuration) : "";
        Draw.text(g, left, 80, y + 9, 26, false, Color.WHITE);
        Draw.text(g, right, width - 80 - Draw.width(g, right, 26, false), y + 9, 26, false, Color.WHITE);
        double x = barLeft();
        double w = barWidth(width);
        double h = mFocus == Focus.BAR ? 10 : 6;
        Draw.rect(g, LINE, x, y - h / 2, w, h, h / 2);

        if (mDuration > 0) {
            Draw.rect(g, LINE, x, y - h / 2, w * Math.min(1, mCached / mDuration), h, h / 2);
            Draw.rect(g, Draw.ACCENT, x, y - h / 2, w * Math.min(1, position / mDuration), h, h / 2);
            for (SponsorSegment s : mSegments) {
                double from = Math.min(1, s.getStartMs() / 1000.0 / mDuration), to = Math.min(1, s.getEndMs() / 1000.0 / mDuration);
                Draw.rect(g, SEGMENT, x + w * from, y - h / 2, Math.max(3, w * (to - from)), h, 0);
            }
            List<ChapterItem> chapters = mMetadata != null ? mMetadata.getChapters() : null;
            for (ChapterItem c : chapters != null ? chapters : Collections.<ChapterItem>emptyList()) {
                if (c.getStartTimeMs() > 0) {
                    Draw.rect(g, Color.BLACK, x + w * c.getStartTimeMs() / 1000.0 / mDuration - 1.5, y - h / 2, 3, h, 0);
                }
            }
            double r = mFocus == Focus.BAR ? 14 : 8;
            Draw.rect(g, Color.WHITE, x + w * Math.min(1, position / mDuration) - r, y - r, r * 2, r * 2, r);
        }
    }

    private static double barLeft() {
        return 220;
    }

    private static double barWidth(double width) {
        return width - 440;
    }

    private void drawButtons(Graphics2D g, double width, double y) {
        double x = 80;
        for (Button b : Button.values()) {
            boolean isSelected = mFocus == Focus.BUTTONS && b == mButton;
            boolean isActive = b == Button.LIKE && mLike == MediaItemMetadata.LIKE_STATUS_LIKE || b == Button.DISLIKE && mLike == MediaItemMetadata.LIKE_STATUS_DISLIKE
                    || b == Button.SUBSCRIBE && mIsSubscribed || b == Button.SPEED && mSpeed != 1 || b == Button.SUBTITLES && mSubtitle != null
                    || b == Button.SPONSOR && Settings.sponsorBlock();
            if (isSelected) {
                Draw.rect(g, Color.WHITE, x, y, 76, 76, 38);
                Draw.centered(g, b.title, Math.max(x + 38, 80 + Draw.width(g, b.title, 24, false) / 2), y + 108, 24, false, Color.WHITE);
            }
            Icon icon = b == Button.PLAY && !mIsPaused ? Icon.PAUSE : b.icon;
            icon.draw(g, x + 18, y + 18, 40, isSelected ? Color.BLACK : isActive ? new Color(0x4DD0E1) : Color.WHITE);
            x += b == Button.NEXT || b == Button.PLAYLIST ? 130 : 96;
        }
    }

    private Button buttonAt(double x, double y) {
        double left = 80;
        for (Button b : Button.values()) {
            if (x >= left && x < left + 76 && y >= 940 && y < 1016) {
                return b;
            }
            left += b == Button.NEXT || b == Button.PLAYLIST ? 130 : 96;
        }
        return null;
    }

    @Override
    void hover(double x, double y) {
        show();
        if (mFocus == Focus.SUGGESTIONS) {
            if (y < 560) mFocus = Focus.BAR; else mSuggestions.hover(x, y);
            return;
        }
        Button b = buttonAt(x, y);
        if (b != null) {
            mFocus = Focus.BUTTONS;
            mButton = b;
        } else if (y > 860 && y < 920) {
            mFocus = Focus.BAR;
        } else if (y > 1045 && mSuggestions != null && !mSuggestions.isEmpty()) {
            mFocus = Focus.SUGGESTIONS;
        }
    }

    @Override
    void click(double x, double y) {
        if (mFocus == Focus.SUGGESTIONS && y >= 560) {
            if (mSuggestions.hover(x, y)) {
                mSuggestions.key(Key.OK);
            }
            return;
        }
        Button b = isControlsShown() ? buttonAt(x, y) : null;
        double width = app.width();
        if (b != null) {
            press(b);
        } else if (isControlsShown() && y > 860 && y < 920 && mDuration > 0 && x > barLeft() - 20 && x < barLeft() + barWidth(width) + 20) {
            seekTo((x - barLeft()) / barWidth(width) * mDuration);
        } else {
            togglePause();
        }
    }
}
