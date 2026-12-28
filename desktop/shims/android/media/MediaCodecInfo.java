package android.media;

import android.util.Range;
public final class MediaCodecInfo {
    private final String name, type;
    MediaCodecInfo(String name, String type) { this.name = name; this.type = type; }
    public boolean isEncoder() { return false; }
    public boolean isHardwareAccelerated() { return true; }
    public String getName() { return name; }
    public String[] getSupportedTypes() { return new String[] {type}; }
    public CodecCapabilities getCapabilitiesForType(String t) { return new CodecCapabilities(); }
    public static final class CodecCapabilities { public VideoCapabilities getVideoCapabilities() { return new VideoCapabilities(); } }
    public static final class VideoCapabilities {
        public Range<Integer> getSupportedHeights() { return new Range<>(144, 4320); }
        public Range<Integer> getSupportedWidths() { return new Range<>(144, 7680); }
    }
}
