package android.os;


public final class Message {
    public int what, arg1, arg2; public Object obj; Handler target; Runnable callback;
    public static Message obtain() { return new Message(); }
    public static Message obtain(Handler h) { Message m = new Message(); m.target = h; return m; }
    public static Message obtain(Handler h, Runnable r) { Message m = obtain(h); m.callback = r; return m; }
    public static Message obtain(Handler h, int what) { Message m = obtain(h); m.what = what; return m; }
    public void setAsynchronous(boolean async) {}
    public void sendToTarget() { target.sendMessage(this); }
    public Handler getTarget() { return target; }
    public Runnable getCallback() { return callback; }
}
