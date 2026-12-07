package engine;

import java.util.Arrays;
import java.util.HashMap;

/**
 * Exact values of simple endgames: every unfinished box has exactly 2 undrawn sides, so the
 * position is a set of independent chains and loops (Allcock 2021, eq. (3)-(4), sign flipped).
 *
 *   V(empty) = 0
 *   V(M) = max over components c of -w(c), R = M - c
 *     chain 1:    w = 1 + V(R)
 *     chain 2:    w = 2 + V(R)                          (hard-hearted handout)
 *     chain n>=3: w = max(n + V(R), n - 4 - V(R))       take all | all but 2
 *     loop  n>=4: w = max(n + V(R), n - 8 - V(R))       take all | all but 4
 *
 * V is the value for the player who must open something.
 */
public final class EndgameSolver {
    public static final int NOT_SIMPLE = Integer.MIN_VALUE;

    private final Board board;
    private final HashMap<String, Integer> memo = new HashMap<>();
    private final int[] stack = new int[64];
    private final int[] mark;
    private int stamp;
    /** Number of positions recognised as simple (for tests). */
    long hits;

    public EndgameSolver(Board b) {
        board = b;
        mark = new int[b.NB];
    }

    /** Exact value of S for the player to move, or NOT_SIMPLE. */
    public int recognise(long S) {
        final long[] boxMask = board.boxMask;
        final int[] eb0 = board.eb0, eb1 = board.eb1;
        stamp++;
        int[] chains = new int[board.NB], loops = new int[board.NB];
        int nc = 0, nl = 0;
        for (int b = 0; b < board.NB; b++) {
            int d = board.deg(S, b);
            if (d == 0 || mark[b] == stamp) continue;
            if (d != 2) return NOT_SIMPLE;
            int sp = 0, size = 0, ground = 0;
            stack[sp++] = b;
            mark[b] = stamp;
            while (sp > 0) {
                int x = stack[--sp];
                size++;
                if (board.deg(S, x) != 2) return NOT_SIMPLE;
                long m = boxMask[x] & ~S;
                while (m != 0) {
                    int e = Long.numberOfTrailingZeros(m);
                    m &= m - 1;
                    if (eb1[e] < 0) {
                        ground++;
                        continue;
                    }
                    int y = eb0[e] == x ? eb1[e] : eb0[e];
                    if (mark[y] != stamp) {
                        mark[y] = stamp;
                        stack[sp++] = y;
                    }
                }
            }
            if (ground == 2) chains[nc++] = size;
            else if (ground == 0) loops[nl++] = size;
            else return NOT_SIMPLE;
        }
        hits++;
        return endgame(Arrays.copyOf(chains, nc), Arrays.copyOf(loops, nl));
    }

    /** Value for the player who must open something, given independent chains and loops. */
    public int endgame(int[] chains, int[] loops) {
        if (chains.length == 0 && loops.length == 0) return 0;
        chains = chains.clone();
        loops = loops.clone();
        Arrays.sort(chains);
        Arrays.sort(loops);
        String key = Arrays.toString(chains) + Arrays.toString(loops); // chains and loops kept separate
        Integer cached = memo.get(key);
        if (cached != null) return cached;
        int best = Integer.MIN_VALUE;
        for (int i = 0; i < chains.length; i++) {
            if (i > 0 && chains[i] == chains[i - 1]) continue;
            int n = chains[i];
            int r = endgame(without(chains, i), loops);
            int opp = n <= 2 ? n + r : Math.max(n + r, n - 4 - r); // take all, or all but 2
            best = Math.max(best, -opp);
        }
        for (int i = 0; i < loops.length; i++) {
            if (i > 0 && loops[i] == loops[i - 1]) continue;
            int n = loops[i];
            int r = endgame(chains, without(loops, i));
            int opp = Math.max(n + r, n - 8 - r); // take all, or all but 4
            best = Math.max(best, -opp);
        }
        memo.put(key, best);
        return best;
    }

    private static int[] without(int[] a, int i) {
        int[] r = new int[a.length - 1];
        for (int j = 0, k = 0; j < a.length; j++)
            if (j != i) r[k++] = a[j];
        return r;
    }
}
