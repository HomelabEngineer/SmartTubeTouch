package app.smarttube.desktop;

import com.liskovsoft.mediaserviceinterfaces.data.*;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Chooses what mpv plays */
final class Streams {
    private Streams() {
    }

    static boolean isHdr(MediaFormat f) {
        String mime = f.getMimeType() != null ? f.getMimeType() : "";
        return f.getQualityLabel() != null && f.getQualityLabel().contains("HDR") || mime.contains("vp9.2") || mime.contains("vp09.02")
                || mime.matches(".*av01\\.\\d+\\.\\d+[MH]\\.10.*"); // 10 bit is used for HDR only
    }

    private static boolean isPlain(MediaFormat f, String type) {
        return f.getUrl() != null && f.getUrl().startsWith("http") && f.getMimeType() != null && f.getMimeType().startsWith(type) && !f.isOtf()
                && f.getFormatType() == MediaFormat.FORMAT_TYPE_DASH;
    }

    static int number(String value) {
        try {
            return value != null ? (int) Double.parseDouble(value) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Vertical videos are measured by the shorter side, as YouTube names them */
    static int height(MediaFormat f) {
        int label = number(f.getQualityLabel() != null ? f.getQualityLabel().replaceAll("[^0-9].*", "") : null);
        return label > 0 ? label : f.getWidth() > 0 ? Math.min(f.getWidth(), f.getHeight()) : f.getHeight();
    }

    static MediaFormat pickVideo(List<MediaFormat> formats, int maxHeight, boolean hdr) {
        MediaFormat best = null;
        for (MediaFormat f : formats != null ? formats : Collections.<MediaFormat>emptyList()) {
            if (isPlain(f, "video") && (hdr || !isHdr(f)) && (best == null || compare(f, best, maxHeight) > 0)) {
                best = f;
            }
        }
        return best;
    }

    private static int compare(MediaFormat a, MediaFormat b, int maxHeight) {
        int ha = height(a), hb = height(b);
        boolean fa = ha <= maxHeight, fb = hb <= maxHeight;
        if (fa != fb) return fa ? 1 : -1;
        if (ha != hb) return fa ? Integer.compare(ha, hb) : Integer.compare(hb, ha);
        if (isHdr(a) != isHdr(b)) return isHdr(a) ? 1 : -1;
        int fpsA = number(a.getFps()), fpsB = number(b.getFps());
        if (Math.abs(fpsA - fpsB) > 5) return Integer.compare(fpsA, fpsB);
        if (codec(a) != codec(b)) return Integer.compare(codec(a), codec(b));
        return Integer.compare(number(a.getBitrate()), number(b.getBitrate()));
    }

    /** VP9 is decoded by almost every graphics card, AV1 by the newer ones only */
    private static int codec(MediaFormat f) {
        String mime = f.getMimeType();
        return mime.contains("vp9") || mime.contains("vp09") ? 3 : mime.contains("av01") ? 2 : 1;
    }

    static MediaFormat pickAudio(List<MediaFormat> formats) {
        MediaFormat best = null;
        for (MediaFormat f : formats != null ? formats : Collections.<MediaFormat>emptyList()) {
            if (isPlain(f, "audio") && (best == null || audioScore(f) > audioScore(best))) {
                best = f;
            }
        }
        return best;
    }

    private static long audioScore(MediaFormat f) {
        String tags = f.getXtags() != null ? f.getXtags() : "";
        long score = number(f.getBitrate());
        if (tags.contains("dubbed")) score -= 1_000_000_000L; // the original voice
        if (f.isDrc() || f.isVb()) score -= 100_000_000L;
        return score;
    }

    static List<Integer> heights(List<MediaFormat> formats) {
        TreeSet<Integer> result = new TreeSet<>(Comparator.reverseOrder());
        for (MediaFormat f : formats != null ? formats : Collections.<MediaFormat>emptyList()) {
            if (isPlain(f, "video")) {
                result.add(height(f));
            }
        }
        return new ArrayList<>(result);
    }

    /** mpv's way to join separate links */
    static String join(String video, String audio) {
        return "edl://!new_stream;!no_clip;!no_chapters;" + quote(video) + ";!new_stream;!no_clip;!no_chapters;" + quote(audio);
    }

    private static String quote(String url) {
        return "%" + url.getBytes(StandardCharsets.UTF_8).length + "%" + url;
    }

    /** For yt-dlp */
    static String ytdlFormat(int maxHeight, boolean hdr) {
        String range = hdr ? "" : "[dynamic_range=SDR]";
        return "bv*" + range + "[height<=?" + maxHeight + "]+ba/bv*[height<=?" + maxHeight + "]+ba/b[height<=?" + maxHeight + "]/b";
    }
}
