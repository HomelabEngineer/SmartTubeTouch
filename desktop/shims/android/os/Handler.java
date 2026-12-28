package android.os;


import java.util.*;
import java.util.concurrent.*;
public class Handler {
    public interface Callback { boolean handleMessage(Message msg); }
    private static class Task { Message msg; Object token; Future<?> future; }
    private final List<Task> tasks = Collections.synchronizedList(new ArrayList<>());
    private final Callback callback;
    public Handler() { this(Looper.getMainLooper(), null); }
    public Handler(Looper l) { this(l, null); }
    public Handler(Callback c) { this(Looper.getMainLooper(), c); }
    public Handler(Looper l, Callback c) { callback = c; }
    public static Handler createAsync(Looper l) { return new Handler(l); }
    public void handleMessage(Message msg) {}
    public Looper getLooper() { return Looper.getMainLooper(); }
    public boolean sendMessageDelayed(Message m, long delay) {
        m.target = this;
        Task t = new Task(); t.msg = m; t.token = m.obj;
        tasks.add(t);
        t.future = Looper.getMainLooper().executor.schedule(() -> {
            tasks.remove(t);
            try {
                if (m.callback != null) m.callback.run();
                else if (callback == null || !callback.handleMessage(m)) handleMessage(m);
            } catch (Throwable e) { android.util.Log.e("Handler", "Uncaught", e); }
        }, Math.max(0, delay), TimeUnit.MILLISECONDS);
        return true;
    }
    public boolean sendMessage(Message m) { return sendMessageDelayed(m, 0); }
    public boolean sendEmptyMessage(int what) { return sendMessage(Message.obtain(this, what)); }
    public boolean sendEmptyMessageDelayed(int what, long d) { return sendMessageDelayed(Message.obtain(this, what), d); }
    public Message obtainMessage() { return Message.obtain(this); }
    public Message obtainMessage(int what) { return Message.obtain(this, what); }
    public Message obtainMessage(int what, Object o) { Message m = Message.obtain(this, what); m.obj = o; return m; }
    public boolean post(Runnable r) { return sendMessageDelayed(Message.obtain(this, r), 0); }
    public boolean postDelayed(Runnable r, long d) { return sendMessageDelayed(Message.obtain(this, r), d); }
    private void remove(java.util.function.Predicate<Task> p) {
        synchronized (tasks) { for (Iterator<Task> i = tasks.iterator(); i.hasNext(); ) { Task t = i.next(); if (p.test(t)) { if (t.future != null) t.future.cancel(false); i.remove(); } } }
    }
    public void removeCallbacks(Runnable r) { remove(t -> t.msg.callback == r); }
    public void removeCallbacks(Runnable r, Object token) { remove(t -> t.msg.callback == r && t.token == token); }
    public void removeMessages(int what) { remove(t -> t.msg.callback == null && t.msg.what == what); }
    public void removeCallbacksAndMessages(Object token) { remove(t -> token == null || t.token == token); }
}
