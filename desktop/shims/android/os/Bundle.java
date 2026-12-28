package android.os;


public class Bundle { private final java.util.Map<String, Object> m = new java.util.HashMap<>(); public String getString(String k) { return (String) m.get(k); } public void putString(String k, String v) { m.put(k, v); } }
