package android.net;


import java.net.*;
import java.util.*;
/** The parts that SmartTube's YouTube code uses */
public class Uri {
    public static final Uri EMPTY = new Uri("");
    private final String s;
    private Uri(String s) { this.s = s; }
    public static Uri parse(String s) { return new Uri(s); }
    public static Uri fromFile(java.io.File f) { return new Uri(f.toURI().toString()); }
    private int schemeEnd() { return s.indexOf(':'); }
    private int fragmentStart() { int i = s.indexOf('#'); return i < 0 ? s.length() : i; }
    private int queryStart() { int i = s.indexOf('?'); return i < 0 || i > fragmentStart() ? fragmentStart() : i; }
    public String getScheme() { int i = schemeEnd(); return i > 0 && i < queryStart() ? s.substring(0, i) : null; }
    public String getEncodedAuthority() {
        int i = s.indexOf("//"); if (i < 0 || i > queryStart()) return null;
        int e = s.indexOf('/', i + 2); if (e < 0 || e > queryStart()) e = queryStart();
        return s.substring(i + 2, e);
    }
    public String getAuthority() { return decode(getEncodedAuthority()); }
    public String getHost() { String a = getAuthority(); if (a == null) return null; a = a.substring(a.lastIndexOf('@') + 1); int i = a.lastIndexOf(':'); return i > 0 ? a.substring(0, i) : a; }
    public int getPort() { String a = getAuthority(); int i = a == null ? -1 : a.lastIndexOf(':'); try { return i < 0 ? -1 : Integer.parseInt(a.substring(i + 1)); } catch (NumberFormatException e) { return -1; } }
    public String getEncodedPath() {
        String a = getEncodedAuthority();
        int i = a != null ? s.indexOf("//") + 2 + a.length() : getScheme() != null ? schemeEnd() + 1 : 0;
        return s.substring(i, queryStart());
    }
    public String getPath() { return decode(getEncodedPath()); }
    public String getEncodedQuery() { int q = queryStart(), f = fragmentStart(); return q == f ? null : s.substring(q + 1, f); }
    public String getQuery() { return decode(getEncodedQuery()); }
    public String getFragment() { int f = fragmentStart(); return f == s.length() ? null : decode(s.substring(f + 1)); }
    public List<String> getPathSegments() { List<String> r = new ArrayList<>(); String p = getEncodedPath(); if (p != null) for (String i : p.split("/")) if (!i.isEmpty()) r.add(decode(i)); return r; }
    public String getLastPathSegment() { List<String> l = getPathSegments(); return l.isEmpty() ? null : l.get(l.size() - 1); }
    private List<String[]> pairs() {
        List<String[]> r = new ArrayList<>(); String q = getEncodedQuery();
        if (q != null) for (String p : q.split("&")) { if (p.isEmpty()) continue; int i = p.indexOf('='); r.add(new String[] {decodeQuery(i < 0 ? p : p.substring(0, i)), i < 0 ? "" : decodeQuery(p.substring(i + 1))}); }
        return r;
    }
    public String getQueryParameter(String k) { for (String[] p : pairs()) if (p[0].equals(k)) return p[1]; return null; }
    public List<String> getQueryParameters(String k) { List<String> r = new ArrayList<>(); for (String[] p : pairs()) if (p[0].equals(k)) r.add(p[1]); return r; }
    public Set<String> getQueryParameterNames() { Set<String> r = new LinkedHashSet<>(); for (String[] p : pairs()) r.add(p[0]); return r; }
    public boolean isHierarchical() { return true; }
    public boolean isOpaque() { return false; }
    public boolean isAbsolute() { return getScheme() != null; }
    public Builder buildUpon() { Builder b = new Builder(); b.scheme = getScheme(); b.authority = getEncodedAuthority(); b.path = getEncodedPath(); b.query = getEncodedQuery(); return b; }
    private static String decodeQuery(String v) { return decode(v.replace("+", "%20")); }
    public static String decode(String v) { if (v == null || v.indexOf('%') < 0) return v; try { return URLDecoder.decode(v.replace("+", "%2B"), "UTF-8"); } catch (Exception e) { return v; } }
    public static String encode(String v) { return encode(v, null); }
    public static String encode(String v, String allow) {
        if (v == null) return null;
        StringBuilder b = new StringBuilder();
        for (byte c : v.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
            char ch = (char) (c & 0xFF);
            if (ch < 128 && (Character.isLetterOrDigit(ch) || "_-!.~'()*".indexOf(ch) >= 0 || allow != null && allow.indexOf(ch) >= 0)) b.append(ch); else b.append(String.format("%%%02X", c & 0xFF));
        }
        return b.toString();
    }
    @Override public String toString() { return s; }
    @Override public boolean equals(Object o) { return o instanceof Uri && ((Uri) o).s.equals(s); }
    @Override public int hashCode() { return s.hashCode(); }
    public static final class Builder {
        private String scheme, authority, path = "", query, fragment;
        public Builder scheme(String v) { scheme = v; return this; }
        public Builder authority(String v) { authority = v; return this; }
        public Builder encodedAuthority(String v) { authority = v; return this; }
        public Builder path(String v) { path = encode(v, "/"); return this; }
        public Builder encodedPath(String v) { path = v; return this; }
        public Builder appendPath(String v) { path = (path == null ? "" : path.endsWith("/") ? path : path + "/") + encode(v); if (!path.startsWith("/")) path = "/" + path; return this; }
        public Builder appendEncodedPath(String v) { path = (path == null ? "/" : path.endsWith("/") ? path : path + "/") + v; return this; }
        public Builder appendQueryParameter(String k, String v) { query = (query == null || query.isEmpty() ? "" : query + "&") + encode(k) + "=" + encode(v); return this; }
        public Builder clearQuery() { query = null; return this; }
        public Builder encodedQuery(String v) { query = v; return this; }
        public Builder query(String v) { query = encode(v, "=&"); return this; }
        public Builder fragment(String v) { fragment = encode(v); return this; }
        public Uri build() { return new Uri((scheme != null ? scheme + ":" : "") + (authority != null ? "//" + authority : "") + (path != null ? path : "") + (query != null ? "?" + query : "") + (fragment != null ? "#" + fragment : "")); }
        @Override public String toString() { return build().toString(); }
    }
}
