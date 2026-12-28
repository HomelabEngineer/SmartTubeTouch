package android.util;

public final class Range<T extends Comparable<? super T>> { private final T a, b; public Range(T a, T b) { this.a = a; this.b = b; } public T getLower() { return a; } public T getUpper() { return b; } public boolean contains(T v) { return a.compareTo(v) <= 0 && b.compareTo(v) >= 0; } }
