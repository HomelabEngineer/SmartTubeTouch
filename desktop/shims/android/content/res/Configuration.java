package android.content.res;


public class Configuration { public static final int UI_MODE_TYPE_TELEVISION = 4, UI_MODE_TYPE_MASK = 15; public java.util.Locale locale = java.util.Locale.getDefault(); public int uiMode = 4, orientation = 2; public Configuration() {} public Configuration(Configuration c) { locale = c.locale; } public void setLocale(java.util.Locale l) { locale = l; } public void setLocales(android.os.LocaleList l) { locale = l.get(0); } public android.os.LocaleList getLocales() { return new android.os.LocaleList(locale); } }
