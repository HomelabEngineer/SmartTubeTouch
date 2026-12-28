package android.media;

/** mpv plays everything, up to 8K */
public final class MediaCodecList {
    public static final int REGULAR_CODECS = 0, ALL_CODECS = 1;
    public MediaCodecList(int kind) {}
    public MediaCodecInfo[] getCodecInfos() { return new MediaCodecInfo[] {new MediaCodecInfo("desktop.avc", "video/avc"), new MediaCodecInfo("desktop.vp9", "video/x-vnd.on2.vp9"), new MediaCodecInfo("desktop.av1", "video/av01")}; }
}
