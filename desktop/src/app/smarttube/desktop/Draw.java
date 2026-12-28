package app.smarttube.desktop;

import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

/** SmartTube's colors, text and icons */
final class Draw {
    static final Color BACKGROUND = new Color(0x131313);
    static final Color BRAND = new Color(0x004B53);
    static final Color ACCENT = new Color(0x0096A6);
    static final Color CARD = new Color(0x004B53);
    static final Color SELECTED = Color.WHITE;
    static final Color TEXT = new Color(0xEEEEEE);
    static final Color TEXT_DIM = new Color(0xB3EEEEEE, true);
    static final Color PANEL = new Color(0xF01E1E1E, true);
    static final Color RED = new Color(0xE53935);
    private static final Map<String, Font> FONTS = new HashMap<>();
    private static final Map<String, List<String>> LINES = new LinkedHashMap<String, List<String>>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<String>> eldest) {
            return size() > 2000;
        }
    };

    private Draw() {
    }

    static Font font(int size, boolean bold) {
        return FONTS.computeIfAbsent(size + "" + bold, k -> new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size));
    }

    static void rect(Graphics2D g, Color color, double x, double y, double w, double h, double radius) {
        g.setColor(color);
        g.fill(radius > 0 ? new RoundRectangle2D.Double(x, y, w, h, radius * 2, radius * 2) : new Rectangle2D.Double(x, y, w, h));
    }

    /** @param y of the baseline */
    static void text(Graphics2D g, String text, double x, double y, int size, boolean bold, Color color) {
        if (text != null) {
            g.setFont(font(size, bold));
            g.setColor(color);
            g.drawString(text, (float) x, (float) y);
        }
    }

    static double width(Graphics2D g, String text, int size, boolean bold) {
        return text != null ? g.getFontMetrics(font(size, bold)).getStringBounds(text, g).getWidth() : 0;
    }

    static void centered(Graphics2D g, String text, double x, double y, int size, boolean bold, Color color) {
        text(g, text, x - width(g, text, size, bold) / 2, y, size, bold, color);
    }

    static String cut(Graphics2D g, String text, double width, int size, boolean bold) {
        List<String> lines = lines(g, text, width, size, bold, 1);
        return lines.isEmpty() ? "" : lines.get(0);
    }

    static List<String> lines(Graphics2D g, String text, double width, int size, boolean bold, int max) {
        if (text == null || text.isEmpty()) {
            return Collections.emptyList();
        }
        String key = size + "|" + bold + "|" + (int) width + "|" + max + "|" + text;
        List<String> cached = LINES.get(key);
        if (cached == null) {
            cached = split(g.getFontMetrics(font(size, bold)), text, width, max);
            LINES.put(key, cached);
        }
        return cached;
    }

    private static List<String> split(FontMetrics m, String text, double width, int max) {
        List<String> result = new ArrayList<>();
        for (String paragraph : text.split("\\R")) {
            String rest = paragraph.trim();
            do {
                if (result.size() == max) {
                    String last = result.get(max - 1);
                    if (!last.endsWith("…")) {
                        result.set(max - 1, last + "…");
                    }
                    return result;
                }
                int fit = fit(m, rest, width);
                if (fit < rest.length() && result.size() == max - 1) {
                    fit = fit(m, rest, width - m.charWidth('…'));
                    result.add(rest.substring(0, fit).trim() + "…");
                    return result;
                }
                if (fit < rest.length()) {
                    int space = rest.lastIndexOf(' ', fit);
                    if (space > 0) {
                        fit = space;
                    }
                }
                result.add(rest.substring(0, fit).trim());
                rest = rest.substring(fit).trim();
            } while (!rest.isEmpty());
        }
        return result;
    }

    private static int fit(FontMetrics m, String text, double width) {
        if (m.stringWidth(text) <= width) {
            return text.length();
        }
        int low = 1, high = text.length();
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (m.stringWidth(text.substring(0, middle)) <= width) low = middle; else high = middle - 1;
        }
        return low > 1 && Character.isHighSurrogate(text.charAt(low - 1)) ? low - 1 : low;
    }

    static void spinner(Graphics2D g, double x, double y, double radius) {
        Stroke old = g.getStroke();
        g.setStroke(new BasicStroke((float) radius / 5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(ACCENT);
        double angle = System.nanoTime() / 1e9 * 360 % 360;
        g.draw(new Arc2D.Double(x - radius, y - radius, radius * 2, radius * 2, -angle, 270, Arc2D.OPEN));
        g.setStroke(old);
    }

    enum Icon {
        HOME("M10 20V14H14V20H19V12H22L12 3 2 12H5V20Z"),
        SEARCH("M15.5 14H14.7L14.4 13.7A6.5 6.5 0 1 0 13.7 14.4L14 14.7V15.5L19 20.5 20.5 19ZM9.5 14A4.5 4.5 0 1 1 9.5 5 4.5 4.5 0 0 1 9.5 14Z"),
        SUBSCRIPTIONS("M20 8H4V6H20ZM18 2H6V4H18ZM22 12V20A2 2 0 0 1 20 22H4A2 2 0 0 1 2 20V12A2 2 0 0 1 4 10H20A2 2 0 0 1 22 12ZM16 16 10 12.7V19.3Z"),
        HISTORY("M13 3A9 9 0 0 0 4 12H1L4.9 15.9 9 12H6A7 7 0 1 1 8 16.9L6.6 18.4A9 9 0 1 0 13 3ZM12 8V13L16.3 15.5 17 14.3 13.5 12.2V8Z"),
        PLAYLISTS("M15 6H3V8H15ZM15 10H3V12H15ZM3 16H11V14H3ZM17 6V14.2A3 3 0 1 0 19 17V8H22V6Z"),
        CHANNELS("M12 12A4 4 0 1 0 12 4 4 4 0 0 0 12 12ZM12 14C9.3 14 4 15.3 4 18V20H20V18C20 15.3 14.7 14 12 14Z"),
        TRENDING("M16 6 18.3 8.3 13.4 13.2 9.4 9.2 2 16.6 3.4 18 9.4 12 13.4 16 19.7 9.7 22 12V6Z"),
        MUSIC("M12 3V13.6A4 4 0 1 0 14 17V7H18V3Z"),
        GAMING("M7 6H17A5 5 0 0 1 22 11V15A3 3 0 0 1 16.5 16.5L15 14H9L7.500 16.500A3 3 0 0 1 2 15V11A5 5 0 0 1 7 6ZM7 8.500V10H5.500V11.500H7V13H8.500V11.500H10V10H8.500V8.500ZM15.500 9V10.500H17V9ZM17 11.500V13H18.500V11.500Z"),
        NEWS("M4 4H20V20H4ZM6 6V11H12V6ZM14 6V8H18V6ZM14 9V11H18V9ZM6 13V15H18V13ZM6 16V18H18V16Z"),
        LIVE("M12 9A3 3 0 1 0 12 15 3 3 0 0 0 12 9ZM7.800 7.800 6.300 6.300A8 8 0 0 0 6.300 17.700L7.800 16.200A6 6 0 0 1 7.800 7.800ZM16.200 7.800 17.700 6.300A8 8 0 0 1 17.700 17.700L16.200 16.200A6 6 0 0 0 16.200 7.800Z"),
        SHORTS("M10 2 17 6V11L14 12.500 17 14V18L10 22 7 18V14L10 12.500 7 11V6ZM10.500 9.500V14.500L14.500 12Z"),
        SPORTS("M12 2A10 10 0 1 0 12 22 10 10 0 0 0 12 2ZM12 7 16 10 14.500 14.500H9.500L8 10Z"),
        SETTINGS("M10.500 2H13.500L14 5 16 6 18.700 4.800 20.700 7.800 18.500 9.800V12.200L20.700 14.200 18.700 17.200 16 16.200 14 17.500 13.500 20.500H10.500L10 17.500 8 16.200 5.300 17.200 3.300 14.200 5.500 12.200V9.800L3.300 7.800 5.300 4.800 8 6 10 5ZM12 8A3 3 0 1 0 12 14 3 3 0 0 0 12 8Z"),
        PLAY("M8 5V19L19 12Z"),
        PAUSE("M6 5H10V19H6ZM14 5H18V19H14Z"),
        NEXT("M6 18 14.500 12 6 6ZM16 6V18H18V6Z"),
        PREVIOUS("M18 6 9.500 12 18 18ZM6 6V18H8V6Z"),
        LIKE("M2 21H6V9H2ZM23 10A2 2 0 0 0 21 8H14.700L15.700 3.400 14.200 2 7.600 8.600A2 2 0 0 0 7 10V19A2 2 0 0 0 9 21H18A2 2 0 0 0 19.800 19.800L22.900 12.700Z"),
        DISLIKE("M22 3H18V15H22ZM1 14A2 2 0 0 0 3 16H9.300L8.300 20.600 9.800 22 16.400 15.400A2 2 0 0 0 17 14V5A2 2 0 0 0 15 3H6A2 2 0 0 0 4.200 4.200L1.100 11.300Z"),
        SUBSCRIBE("M12 22A2 2 0 0 0 14 20H10A2 2 0 0 0 12 22ZM18 16V11C18 7.900 16.400 5.400 13.500 4.700V4A1.500 1.500 0 0 0 10.500 4V4.700C7.600 5.400 6 7.900 6 11V16L4 18V19H20V18Z"),
        QUALITY("M4 5H20V19H4ZM6 9V15H7.500V12.700H9.500V15H11V9H9.500V11.200H7.500V9ZM13 9V15H16A2 2 0 0 0 18 13V11A2 2 0 0 0 16 9ZM14.500 10.500H16.500V13.500H14.500Z"),
        SPEED("M12 4A10 10 0 0 0 4 20H20A10 10 0 0 0 12 4ZM10.600 15.400A2 2 0 0 1 10.600 12.600L17 9 13.400 15.400A2 2 0 0 1 10.600 15.400Z"),
        SUBTITLES("M4 4H20A2 2 0 0 1 22 6V18A2 2 0 0 1 20 20H4A2 2 0 0 1 2 18V6A2 2 0 0 1 4 4ZM4 12V14H8V12ZM10 12V14H20V12ZM4 16V18H14V16ZM16 16V18H20V16Z"),
        AUDIO("M3 9V15H7L12 20V4L7 9ZM14 7.900V16.100A4.500 4.500 0 0 0 14 7.900Z"),
        SHIELD("M12 1 3 5V11C3 16.500 6.800 21.700 12 23 17.200 21.700 21 16.500 21 11V5ZM10 17 6 13 7.400 11.600 10 14.200 16.600 7.600 18 9Z"),
        BACKSPACE("M22 3H7L0 12 7 21H22ZM19 15.600 17.600 17 14 13.400 10.400 17 9 15.600 12.600 12 9 8.400 10.400 7 14 10.600 17.600 7 19 8.400 15.400 12Z");

        private final Path2D path;

        Icon(String data) {
            path = parse(data);
        }

        void draw(Graphics2D g, double x, double y, double size, Color color) {
            AffineTransform t = AffineTransform.getTranslateInstance(x, y);
            t.scale(size / 24, size / 24);
            g.setColor(color);
            g.fill(path.createTransformedShape(t));
        }
    }

    /** SVG path with absolute M L H V C A Z. The arcs are small ones, so three points on the circle are enough. */
    static Path2D parse(String data) {
        Path2D.Double p = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[MLHVCAZ]|-?\\d*\\.?\\d+").matcher(data);
        List<String> tokens = new ArrayList<>();
        while (m.find()) {
            tokens.add(m.group());
        }
        char command = 'M';
        double x = 0, y = 0, sx = 0, sy = 0;
        for (int i = 0; i < tokens.size(); ) {
            String token = tokens.get(i);
            if (Character.isLetter(token.charAt(0))) {
                command = token.charAt(0);
                i++;
                if (command == 'Z') {
                    p.closePath();
                    x = sx;
                    y = sy;
                    continue;
                }
            }
            double[] v = new double[7];
            int count = command == 'H' || command == 'V' ? 1 : command == 'C' ? 6 : command == 'A' ? 7 : 2;
            for (int k = 0; k < count; k++) {
                v[k] = Double.parseDouble(tokens.get(i++));
            }
            switch (command) {
                case 'M': p.moveTo(x = sx = v[0], y = sy = v[1]); command = 'L'; break;
                case 'L': p.lineTo(x = v[0], y = v[1]); break;
                case 'H': p.lineTo(x = v[0], y); break;
                case 'V': p.lineTo(x, y = v[0]); break;
                case 'C': p.curveTo(v[0], v[1], v[2], v[3], x = v[4], y = v[5]); break;
                case 'A': arc(p, x, y, v[0], v[3] != 0, v[4] != 0, x = v[5], y = v[6]); break;
            }
        }
        return p;
    }

    private static void arc(Path2D p, double x0, double y0, double r, boolean isLarge, boolean isClockwise, double x, double y) {
        double dx = (x - x0) / 2, dy = (y - y0) / 2, half = Math.hypot(dx, dy);
        if (half == 0) {
            return;
        }
        r = Math.max(r, half);
        double d = Math.sqrt(r * r - half * half) / half * (isLarge == isClockwise ? -1 : 1);
        double cx = (x0 + x) / 2 - dy * d, cy = (y0 + y) / 2 + dx * d;
        double start = Math.atan2(y0 - cy, x0 - cx), sweep = Math.atan2(y - cy, x - cx) - start;
        if (isClockwise && sweep < 0) sweep += 2 * Math.PI;
        if (!isClockwise && sweep > 0) sweep -= 2 * Math.PI;
        int steps = 24;
        for (int i = 1; i <= steps; i++) {
            double a = start + sweep * i / steps;
            p.lineTo(cx + r * Math.cos(a), cy + r * Math.sin(a));
        }
    }
}
