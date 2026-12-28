package app.smarttube.desktop;

import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;

/** The picture of the interface. mpv puts it over the video. */
final class Surface {
    private static final int MAX_HEIGHT = 1440; // a larger window gets a stretched one
    private final Mpv mMpv;
    private final File[] mFiles = new File[2];
    private final RandomAccessFile[] mHandles = new RandomAccessFile[2];
    private final MappedByteBuffer[] mBuffers = new MappedByteBuffer[2];
    private BufferedImage mImage;
    private int mNext;
    private int mWindowWidth;
    private int mWindowHeight;
    private boolean mIsShown;
    private int mSerial;

    Surface(Mpv mpv) {
        mMpv = mpv;
    }

    void resize(int width, int height) throws IOException {
        if (width == mWindowWidth && height == mWindowHeight || width < 16 || height < 16) {
            return;
        }

        mWindowWidth = width;
        mWindowHeight = height;
        double scale = mMpv.canScaleOverlay && height > MAX_HEIGHT ? (double) MAX_HEIGHT / height : 1;
        int w = (int) Math.round(width * scale);
        int h = (int) Math.round(height * scale);
        mImage = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE); // the same bytes as mpv's bgra
        close();
        File shared = new File("/dev/shm");
        File dir = !Dirs.WINDOWS && shared.canWrite() ? shared : new File(System.getProperty("java.io.tmpdir"));
        mSerial++;

        for (int i = 0; i < 2; i++) {
            mFiles[i] = new File(dir, "smarttube-" + ProcessHandle.current().pid() + "-" + mSerial + "-" + i + ".bgra");
            mFiles[i].deleteOnExit();
            mHandles[i] = new RandomAccessFile(mFiles[i], "rw");
            mHandles[i].setLength(w * h * 4L);
            mBuffers[i] = mHandles[i].getChannel().map(FileChannel.MapMode.READ_WRITE, 0, w * h * 4L);
            mBuffers[i].order(ByteOrder.LITTLE_ENDIAN);
        }
    }

    boolean isReady() {
        return mImage != null;
    }

    int width() {
        return mImage.getWidth();
    }

    int height() {
        return mImage.getHeight();
    }

    /** Units of the interface: the height is always 1080 */
    double scale() {
        return mImage.getHeight() / 1080.0;
    }

    Graphics2D begin() {
        Graphics2D g = mImage.createGraphics();
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(0, 0, mImage.getWidth(), mImage.getHeight());
        g.setComposite(AlphaComposite.SrcOver);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(scale(), scale());
        return g;
    }

    void show() {
        int w = mImage.getWidth();
        int h = mImage.getHeight();
        int[] pixels = ((DataBufferInt) mImage.getRaster().getDataBuffer()).getData();
        IntBuffer target = mBuffers[mNext].asIntBuffer();
        target.put(pixels, 0, w * h);
        String path = mFiles[mNext].getPath();
        mNext = 1 - mNext;

        if (w == mWindowWidth && h == mWindowHeight) {
            mMpv.send("overlay-add", 0, 0, 0, path, 0, "bgra", w, h, w * 4);
        } else {
            mMpv.send("overlay-add", 0, 0, 0, path, 0, "bgra", w, h, w * 4, mWindowWidth, mWindowHeight);
        }
        mIsShown = true;
    }

    void hide() {
        if (mIsShown) {
            mMpv.send("overlay-remove", 0);
            mIsShown = false;
        }
    }

    void close() {
        for (int i = 0; i < 2; i++) {
            if (mHandles[i] != null) {
                try {
                    mHandles[i].close();
                } catch (IOException e) {
                    // nothing to do
                }
                mBuffers[i] = null;
                mFiles[i].delete(); // on Windows it goes with the exit
            }
        }
    }
}
