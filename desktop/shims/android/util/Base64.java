package android.util;


public class Base64 {
    public static final int DEFAULT = 0, NO_PADDING = 1, NO_WRAP = 2, CRLF = 4, URL_SAFE = 8, NO_CLOSE = 16;
    public static byte[] encode(byte[] in, int flags) {
        java.util.Base64.Encoder e = (flags & URL_SAFE) != 0 ? java.util.Base64.getUrlEncoder() : java.util.Base64.getEncoder();
        if ((flags & NO_PADDING) != 0) e = e.withoutPadding();
        String s = new String(e.encode(in), java.nio.charset.StandardCharsets.US_ASCII);
        if ((flags & NO_WRAP) == 0) {
            String eol = (flags & CRLF) != 0 ? "\r\n" : "\n";
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < s.length(); i += 76) b.append(s, i, Math.min(s.length(), i + 76)).append(eol);
            s = b.toString();
        }
        return s.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    }
    public static String encodeToString(byte[] in, int flags) { return new String(encode(in, flags), java.nio.charset.StandardCharsets.US_ASCII); }
    public static byte[] decode(String s, int flags) {
        s = s.replaceAll("\\s", "").replaceAll("=+$", "");
        return ((flags & URL_SAFE) != 0 ? java.util.Base64.getUrlDecoder() : java.util.Base64.getDecoder()).decode(s);
    }
    public static byte[] decode(byte[] in, int flags) { return decode(new String(in, java.nio.charset.StandardCharsets.US_ASCII), flags); }
}
