package app.smarttube.desktop;

import android.content.Context;

import com.liskovsoft.mediaserviceinterfaces.*;
import com.liskovsoft.mediaserviceinterfaces.data.*;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.youtubeapi.common.helpers.AppClient;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.liskovsoft.youtubeapi.service.data.YouTubeMediaItemFormatInfo;
import com.liskovsoft.youtubeapi.videoinfo.V2.VideoInfoService;
import com.liskovsoft.youtubeapi.videoinfo.models.VideoInfo;

import io.reactivex.Observable;

import java.util.*;
import java.util.function.Consumer;

/** SmartTube's own YouTube code */
final class Yt {
    private static ServiceManager sService;

    private Yt() {
    }

    static void init() {
        GlobalPreferences.instance(new Context());
        sService = YouTubeServiceManager.instance();
        // What isn't delivered to a page, e.g. because it's closed
        io.reactivex.plugins.RxJavaPlugins.setErrorHandler(e -> {
            if (e instanceof Error || e.getCause() instanceof Error) {
                e.printStackTrace();
            } else {
                Log.debug("Undelivered", e);
            }
        });
    }

    static ContentService content() {
        return sService.getContentService();
    }

    static MediaItemService items() {
        return sService.getMediaItemService();
    }

    static SignInService signIn() {
        return sService.getSignInService();
    }

    static boolean isSigned() {
        return signIn().isSigned();
    }

    static Account account() {
        return isSigned() ? signIn().getSelectedAccount() : null;
    }

    static void invalidate() {
        sService.invalidateCache();
    }

    /** Runs to the end on the calling thread. The rows come one by one. */
    static void rows(Observable<List<MediaGroup>> source, Consumer<List<MediaGroup>> onRows) {
        for (List<MediaGroup> rows : source.timeout(60, java.util.concurrent.TimeUnit.SECONDS).blockingIterable()) {
            onRows.accept(rows);
        }
    }

    /**
     * The clients of YouTube that give plain links without a browser check.
     * @return null if there is nothing that mpv can play
     */
    static MediaItemFormatInfo formats(String videoId) {
        for (AppClient client : new AppClient[] {AppClient.TV_DOWNGRADED, AppClient.VISIONOS}) {
            try {
                VideoInfo info = VideoInfoService.instance().getVideoInfo(client, videoId, null);
                MediaItemFormatInfo result = info != null ? YouTubeMediaItemFormatInfo.from(info) : null;
                if (result != null && !result.isUnplayable() && (result.isLive() && result.containsHlsUrl() || hasLinks(result))) {
                    return result;
                }
            } catch (RuntimeException e) {
                Log.debug("No formats from " + client, e);
            }
        }
        return null;
    }

    private static boolean hasLinks(MediaItemFormatInfo info) {
        return Streams.pickVideo(info.getAdaptiveFormats(), 4320, true) != null && Streams.pickAudio(info.getAdaptiveFormats()) != null;
    }

    static List<SponsorSegment> sponsorSegments(String videoId) {
        Set<String> categories = new HashSet<>();
        for (String category : Settings.SPONSOR_CATEGORIES) {
            if (Settings.skips(category)) {
                categories.add(category);
            }
        }
        List<SponsorSegment> result = Settings.sponsorBlock() && !categories.isEmpty() ? items().getSponsorSegments(videoId, categories) : null;
        return result != null ? result : Collections.emptyList();
    }
}
