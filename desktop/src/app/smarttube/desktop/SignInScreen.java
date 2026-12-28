package app.smarttube.desktop;

import java.awt.*;

import io.reactivex.disposables.Disposable;

/** The code is typed on the YouTube's site, on any device. The password isn't seen by the app. */
final class SignInScreen extends Screen {
    private String mCode;
    private String mError;
    private Disposable mAction;

    SignInScreen(App app) {
        super(app);
        start();
    }

    private void start() {
        mCode = null;
        mError = null;
        app.background(() -> mAction = Yt.signIn().signInObserve().subscribe(
                code -> app.post(() -> {
                    mCode = code;
                    app.redraw();
                }),
                e -> app.post(() -> {
                    mError = Log.describe(e);
                    app.redraw();
                }),
                () -> app.post(() -> {
                    app.close(this);
                    app.toast("Signed in");
                    app.background(Yt::invalidate);
                    BrowseScreen browse = app.find(BrowseScreen.class);
                    if (browse != null) {
                        browse.reload();
                    }
                })));
    }

    @Override
    void onClosed() {
        if (mAction != null) {
            mAction.dispose();
        }
    }

    @Override
    boolean isMoving() {
        return mCode == null && mError == null;
    }

    @Override
    void draw(Graphics2D g, double width) {
        Draw.rect(g, Draw.BACKGROUND, 0, 0, width, 1080, 0);
        double x = width / 2;
        Draw.centered(g, "Sign in to YouTube", x, 260, 56, true, Color.WHITE);
        if (mError != null) {
            Draw.centered(g, Draw.cut(g, mError, width - 200, 34, false), x, 500, 34, false, Draw.TEXT);
            Draw.centered(g, "Press OK to try again", x, 570, 28, false, Draw.TEXT_DIM);
        } else if (mCode == null) {
            Draw.spinner(g, x, 520, 40);
        } else {
            Draw.centered(g, "On your phone or computer, open", x, 390, 34, false, Draw.TEXT_DIM);
            Draw.centered(g, "yt.be/activate", x, 460, 54, true, new Color(0x4DD0E1));
            Draw.centered(g, "and enter this code", x, 550, 34, false, Draw.TEXT_DIM);
            Draw.centered(g, mCode, x, 680, 100, true, Color.WHITE);
            Draw.centered(g, "This page closes by itself after that", x, 790, 28, false, Draw.TEXT_DIM);
        }
    }

    @Override
    boolean key(Key key, String text) {
        if (key == Key.OK && mError != null) {
            start();
            return true;
        }
        return false;
    }
}
