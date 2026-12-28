package android.os;


public class LocaleList { private final java.util.Locale[] l; public LocaleList(java.util.Locale... l) { this.l = l; } public java.util.Locale get(int i) { return l[i]; } public int size() { return l.length; } public static LocaleList getDefault() { return new LocaleList(java.util.Locale.getDefault()); } public static void setDefault(LocaleList v) { java.util.Locale.setDefault(v.get(0)); } }
