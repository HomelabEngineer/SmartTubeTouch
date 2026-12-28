package android.text;


public class SpannableStringBuilder implements CharSequence {
    private final StringBuilder b;
    public SpannableStringBuilder() { b = new StringBuilder(); }
    public SpannableStringBuilder(CharSequence s) { b = new StringBuilder(s); }
    public SpannableStringBuilder append(CharSequence s) { b.append(s); return this; }
    public SpannableStringBuilder append(CharSequence s, Object what, int flags) { b.append(s); return this; }
    public SpannableStringBuilder append(char c) { b.append(c); return this; }
    public SpannableStringBuilder replace(int s, int e, CharSequence t) { b.replace(s, e, t.toString()); return this; }
    public SpannableStringBuilder insert(int i, CharSequence t) { b.insert(i, t); return this; }
    public SpannableStringBuilder delete(int s, int e) { b.delete(s, e); return this; }
    public void setSpan(Object what, int s, int e, int f) {}
    public int length() { return b.length(); }
    public char charAt(int i) { return b.charAt(i); }
    public CharSequence subSequence(int s, int e) { return b.subSequence(s, e); }
    public String toString() { return b.toString(); }
}
