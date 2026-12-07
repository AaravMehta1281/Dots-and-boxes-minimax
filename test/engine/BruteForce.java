package engine;

/** Oracle: plain negamax over every legal move, no pruning, no symmetry. E <= 24 only. */
final class BruteForce {
    final Board b;
    private final byte[] memo; // value + 64; 0 = unknown

    BruteForce(Board b) {
        if (b.E > 24) throw new IllegalArgumentException("brute force only for E <= 24");
        this.b = b;
        memo = new byte[1 << b.E];
    }

    int value(long S) {
        if (S == b.ALL) return 0;
        int m = memo[(int) S];
        if (m != 0) return m - 64;
        int best = Integer.MIN_VALUE;
        for (int e = 0; e < b.E; e++) {
            if ((S >> e & 1) != 0) continue;
            best = Math.max(best, moveValue(S, e));
        }
        memo[(int) S] = (byte) (best + 64);
        return best;
    }

    /** Value of drawing e in S, for the player who draws it. */
    int moveValue(long S, int e) {
        int k = b.completes(S, e);
        long S2 = S | 1L << e;
        return k > 0 ? k + value(S2) : -value(S2);
    }
}
