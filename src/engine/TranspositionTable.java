package engine;

import java.util.Arrays;

/**
 * Two-bound transposition table keyed by canonical position. Values depend only on the
 * position, so entries stay valid across moves and games on the same board size.
 * Always-replace; slot = Fibonacci hash of the key.
 */
public final class TranspositionTable {
    public static final int INF = 100;
    final int bits;
    final long[] key;
    final byte[] lo, hi;

    public TranspositionTable(int edges) {
        int b = edges >= 28 ? 24 : edges >= 22 ? 22 : 20;
        long[] k;
        byte[] l, h;
        try {
            k = new long[1 << b];
            l = new byte[1 << b];
            h = new byte[1 << b];
        } catch (OutOfMemoryError oom) { // smaller table: slower, still exact
            b = Math.min(b, 22);
            k = new long[1 << b];
            l = new byte[1 << b];
            h = new byte[1 << b];
        }
        bits = b;
        key = k;
        lo = l;
        hi = h;
        Arrays.fill(key, -1L);
    }

    int slot(long k) { return (int) ((k * 0x9E3779B97F4A7C15L) >>> (64 - bits)); }

    public void clear() { Arrays.fill(key, -1L); }
}
