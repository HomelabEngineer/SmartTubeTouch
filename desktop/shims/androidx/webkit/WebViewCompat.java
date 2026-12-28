package androidx.webkit;

/** There is no WebView on desktop */
public class WebViewCompat {
    public static android.content.pm.PackageInfo getCurrentWebViewPackage(android.content.Context context) { return null; }
}
