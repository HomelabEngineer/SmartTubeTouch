package android.widget;

/** SmartTube's messages go to the log */
public class Toast {
    public static final int LENGTH_SHORT = 0, LENGTH_LONG = 1;
    private CharSequence text;
    public static Toast makeText(android.content.Context c, CharSequence t, int d) { Toast r = new Toast(); r.text = t; return r; }
    public void show() { android.util.Log.d("Toast", String.valueOf(text)); }
    public void cancel() {}
    public android.view.View getView() { return null; }
}
