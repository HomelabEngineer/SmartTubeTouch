package app.smarttube.desktop;

import com.liskovsoft.mediaserviceinterfaces.data.*;

import java.util.List;

/** What can be done with a card */
final class ItemMenu {
    private ItemMenu() {
    }

    static void open(App app, MediaItem item, Runnable onHidden) {
        if (item == null) {
            return;
        }

        MenuScreen menu = new MenuScreen(app, item.getTitle());
        menu.add("Open", () -> app.openItem(item));

        if (item.getChannelId() != null) {
            menu.add("Open the channel", () -> app.open(ContentScreen.channel(app, item)));
        }

        if (Yt.isSigned()) {
            if (item.getVideoId() != null) {
                menu.add("Save to a playlist", () -> openPlaylists(app, item.getVideoId()));
            }
            if (item.getChannelId() != null) {
                menu.add("Subscribe", () -> app.run(() -> Yt.items().subscribe(item.getChannelId()), "Subscribed"));
                menu.add("Unsubscribe", () -> app.run(() -> Yt.items().unsubscribe(item.getChannelId()), "Unsubscribed"));
            }
            if (item.getFeedbackToken() != null) {
                menu.add("Not interested", () -> {
                    app.run(() -> Yt.items().markAsNotInterested(item.getFeedbackToken()), "You'll see fewer videos like this");
                    onHidden.run();
                });
            }
        }

        app.open(menu);
    }

    static void openPlaylists(App app, String videoId) {
        app.load(() -> Yt.items().getPlaylistsInfo(videoId), playlists -> {
            if (playlists == null || playlists.isEmpty()) {
                app.toast("You have no playlists");
                return;
            }
            showPlaylists(app, videoId, playlists);
        }, e -> app.toast(Log.describe(e)));
    }

    private static void showPlaylists(App app, String videoId, List<PlaylistInfo> playlists) {
        MenuScreen menu = new MenuScreen(app, "Save to a playlist");
        for (PlaylistInfo playlist : playlists) {
            boolean isIn = playlist.isSelected();
            menu.addChecked(playlist.getTitle(), isIn, () -> app.run(() -> {
                if (isIn) {
                    Yt.items().removeFromPlaylist(playlist.getPlaylistId(), videoId);
                } else {
                    Yt.items().addToPlaylistObserve(playlist.getPlaylistId(), videoId).blockingSubscribe();
                }
            }, isIn ? "Removed from " + playlist.getTitle() : "Saved to " + playlist.getTitle()));
        }
        app.open(menu);
    }
}
