package app.smarttube.desktop;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

import javax.imageio.ImageIO;

/** Thumbnails, already in the size and shape they are shown with */
final class Images {
    private static final int MAX_BYTES = 256 * 1024 * 1024;
    private static final long RETRY_MS = 30_000;
    private final LinkedHashMap<String, BufferedImage> mImages = new LinkedHashMap<>(64, 0.75f, true);
    private final Map<String, Long> mFailed = new HashMap<>();
    private final Set<String> mLoading = new HashSet<>();
    // The last asked goes first: it's on the screen now
    private final ThreadPoolExecutor mExecutor = new ThreadPoolExecutor(6, 6, 30, TimeUnit.SECONDS, new LinkedBlockingDeque<Runnable>() {
        @Override
        public boolean offer(Runnable r) {
            return offerFirst(r);
        }
    }, r -> {
        Thread t = new Thread(r, "images");
        t.setDaemon(true);
        return t;
    });
    private final Runnable mOnLoaded;
    private long mBytes;

    Images(Runnable onLoaded) {
        mOnLoaded = onLoaded;
        ImageIO.setUseCache(false);
    }

    /** @return null if it isn't loaded yet */
    synchronized BufferedImage get(String url, int width, int height, int radius) {
        if (url == null || width <= 0) {
            return null;
        }

        String key = url + "|" + width + "x" + height + "|" + radius;
        BufferedImage image = mImages.get(key);
        Long failed = mFailed.get(key);

        if (image == null && !mLoading.contains(key) && (failed == null || System.currentTimeMillis() - failed > RETRY_MS)) {
            mLoading.add(key);
            mExecutor.execute(() -> load(key, url, width, height, radius));
        }

        return image;
    }

    private void load(String key, String url, int width, int height, int radius) {
        BufferedImage image = null;
        try {
            BufferedImage source = read(url);
            image = source != null ? shape(source, width, height, radius) : null;
        } catch (Exception | OutOfMemoryError e) {
            Log.debug("No image " + url, e);
        }

        synchronized (this) {
            mLoading.remove(key);
            if (image == null) {
                mFailed.put(key, System.currentTimeMillis());
                return;
            }
            mImages.put(key, image);
            mBytes += size(image);
            for (Iterator<BufferedImage> i = mImages.values().iterator(); mBytes > MAX_BYTES && mImages.size() > 1; ) {
                mBytes -= size(i.next());
                i.remove();
            }
        }
        mOnLoaded.run();
    }

    private static int size(BufferedImage image) {
        return image.getWidth() * image.getHeight() * 4;
    }

    private static BufferedImage read(String url) throws Exception {
        if (url.startsWith("//")) {
            url = "https:" + url;
        }
        URLConnection connection = new URL(url).openConnection();
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(15_000);
        connection.setRequestProperty("Accept", "image/jpeg,image/png"); // Java has no WebP
        try (InputStream in = connection.getInputStream()) {
            return ImageIO.read(in);
        }
    }

    /** Fills the frame. The black bars of 4:3 thumbnails are cut. */
    static BufferedImage shape(BufferedImage source, int width, int height, int radius) {
        double scale = Math.max((double) width / source.getWidth(), (double) height / source.getHeight());
        BufferedImage current = source;
        int w = source.getWidth(), h = source.getHeight();

        while (w * scale < w / 2.0 && w > 2 * width) { // by halves, otherwise it's grainy
            w /= 2;
            h /= 2;
            current = draw(current, w, h);
            scale = Math.max((double) width / w, (double) height / h);
        }

        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (radius > 0) {
            g.fill(new RoundRectangle2D.Double(0, 0, width, height, radius * 2, radius * 2));
            g.setComposite(AlphaComposite.SrcIn);
        }
        double dw = w * scale, dh = h * scale;
        AffineTransform t = AffineTransform.getTranslateInstance((width - dw) / 2, (height - dh) / 2);
        t.scale(dw / w, dh / h);
        g.drawImage(current, t, null);
        g.dispose();
        return result;
    }

    private static BufferedImage draw(BufferedImage source, int w, int h) {
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, w, h, null);
        g.dispose();
        return result;
    }
}
