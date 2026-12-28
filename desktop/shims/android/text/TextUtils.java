package android.text;


public class TextUtils {
    public static boolean isEmpty(CharSequence s) { return s == null || s.length() == 0; }
    public static boolean equals(CharSequence a, CharSequence b) { return a == b || a != null && b != null && a.toString().contentEquals(b); }
    public static String join(CharSequence d, Object[] t) { return join(d, java.util.Arrays.asList(t)); }
    public static String join(CharSequence d, Iterable t) { StringBuilder b = new StringBuilder(); for (Object o : t) { if (b.length() > 0) b.append(d); b.append(o); } return b.toString(); }
    public static CharSequence concat(CharSequence... t) { StringBuilder b = new StringBuilder(); for (CharSequence c : t) b.append(c); return b; }
    public static boolean isDigitsOnly(CharSequence s) { return s.chars().allMatch(Character::isDigit); }
    public static int getLayoutDirectionFromLocale(java.util.Locale l) { return java.awt.ComponentOrientation.getOrientation(l).isLeftToRight() ? 0 : 1; }
    public static CharSequence ellipsize(CharSequence s) { return s; }
}
