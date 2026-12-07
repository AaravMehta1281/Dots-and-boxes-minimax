package engine;

import java.util.function.BooleanSupplier;

/**
 * Exact Dots-and-Boxes solver: fail-soft negamax alpha-beta with a two-bound transposition
 * table, symmetry, canonical capture handling, and the simple-endgame formula as an exact
 * shortcut. Split out of the validated reference core (spec Appendix C) without changing
 * behaviour: move order, run classification, TT update rule, MTD(f) and the endgame formula
 * are exactly as validated.
 *
 * value(S) = (boxes the player to move will still take) - (boxes the opponent will still take),
 * both playing perfectly from edge set S. It depends only on S.
 *
 * Not thread-safe; use one Solver per thread.
 */
public final class Solver {
    public static final int INF = TranspositionTable.INF;

    /** Thrown (preallocated, stackless) when a deadline or cancel flag interrupts a search. */
    public static final class SearchAborted extends RuntimeException {
        private SearchAborted() { super(null, null, false, false); }
    }

    static final SearchAborted ABORTED = new SearchAborted();

    public final Board board;
    final Symmetry symmetry;
    final TranspositionTable tt;
    final EndgameSolver endgame;
    private final int[][] moveBuf;
    private final long[] boxMask;
    private final int[] eb0, eb1;
    private final int NB, E;
    private final long ALL;

    public long nodes;
    long deadlineNanos = Long.MAX_VALUE;
    BooleanSupplier cancelled;
    boolean useEndgame = true;

    public Solver(Board b) {
        board = b;
        symmetry = new Symmetry(b);
        tt = new TranspositionTable(b.E);
        endgame = new EndgameSolver(b);
        moveBuf = new int[b.E + 1][b.E];
        boxMask = b.boxMask;
        eb0 = b.eb0;
        eb1 = b.eb1;
        NB = b.NB;
        E = b.E;
        ALL = b.ALL;
    }

    /** Abort searches at this System.nanoTime() value (Long.MAX_VALUE = never). */
    public void setDeadline(long nanos) { deadlineNanos = nanos; }

    public void setCancel(BooleanSupplier c) { cancelled = c; }

    public void setUseEndgame(boolean on) { useEndgame = on; }

    // ---------------- capture runs ----------------
    static final int TAKE = 1, DECIDE = 2;
    int runTake, runDecline;

    private int deg(long S, int b) { return 4 - Long.bitCount(boxMask[b] & S); }

    /** X must have exactly one undrawn side. Classifies the run that starts at X. */
    int classifyRun(long S, int X) {
        int cur = Long.numberOfTrailingZeros(boxMask[X] & ~S); // X's missing edge
        runTake = cur;
        runDecline = -1;
        int len = 1, prev = X, second = -1, third = -1;
        while (true) {
            if (eb1[cur] < 0) { // reached the ground: half-open run
                if (len == 2) {
                    runDecline = cur;
                    return DECIDE;
                }
                return TAKE;
            }
            int Y = eb0[cur] == prev ? eb1[cur] : eb0[cur];
            int d = deg(S, Y);
            if (d == 1) { // another capturable box: closed run
                len++;
                if (len == 4) {
                    runDecline = Long.numberOfTrailingZeros(boxMask[second] & boxMask[third]);
                    return DECIDE;
                }
                return TAKE;
            }
            if (d >= 3) { // reached a joint: half-open run
                if (len == 2) {
                    runDecline = cur;
                    return DECIDE;
                }
                return TAKE;
            }
            len++; // d == 2: the run continues through Y
            if (len == 2) second = Y;
            else if (len == 3) third = Y;
            if (len >= 5) return TAKE; // half-open >= 5 or closed >= 6: always TAKE
            cur = Long.numberOfTrailingZeros(boxMask[Y] & ~S & ~(1L << cur));
            prev = Y;
        }
    }

    // ---------------- move generation ----------------
    /** Fills buf with the canonical candidate moves of S and returns their count. */
    public int generate(long S, int[] buf) {
        int n = 0;
        boolean capturable = false;
        for (int b = 0; b < NB; b++) {
            if (deg(S, b) != 1) continue;
            capturable = true;
            if (classifyRun(S, b) == TAKE) {
                buf[0] = runTake;
                return 1;
            }
            assert board.completes(S, runDecline) == 0 : "decline edge completes a box";
            n = addUnique(buf, n, runTake);
            n = addUnique(buf, n, runDecline);
        }
        if (capturable) return n;
        final long[] ground = board.groundEdgesOfBox;
        final int[] order = board.order;
        for (int pass = 0; pass < 2; pass++) { // pass 0: safe moves, pass 1: sacrifices
            for (int i = 0; i < E; i++) {
                int e = order[i];
                if ((S >> e & 1) != 0) continue;
                // ground-edge equivalence: only the lowest undrawn border edge of a box
                if (eb1[e] < 0 && Long.numberOfTrailingZeros(ground[eb0[e]] & ~S) != e) continue;
                boolean sacrifice = deg(S, eb0[e]) == 2 || (eb1[e] >= 0 && deg(S, eb1[e]) == 2);
                if (sacrifice == (pass == 0)) continue;
                buf[n++] = e;
            }
        }
        return n;
    }

    private static int addUnique(int[] buf, int n, int e) {
        if (e < 0) return n;
        for (int i = 0; i < n; i++)
            if (buf[i] == e) return n;
        buf[n] = e;
        return n + 1;
    }

    // ---------------- alpha-beta search ----------------
    int search(long S, int alpha, int beta, int ply) {
        if ((++nodes & 1023) == 0
                && (System.nanoTime() >= deadlineNanos || (cancelled != null && cancelled.getAsBoolean())))
            throw ABORTED;
        if (S == ALL) return 0;
        long key = symmetry.canon(S);
        final TranspositionTable t = tt;
        int slot = t.slot(key);
        boolean hit = t.key[slot] == key;
        int lo = hit ? t.lo[slot] : -INF, hi = hit ? t.hi[slot] : INF;
        if (lo >= beta) return lo;
        if (hi <= alpha) return hi;
        if (lo == hi) return lo;
        if (lo > alpha) alpha = lo;
        if (hi < beta) beta = hi;
        int alpha0 = alpha;

        int best;
        int ev = useEndgame ? endgame.recognise(S) : EndgameSolver.NOT_SIMPLE;
        if (ev != EndgameSolver.NOT_SIMPLE) { // exact: store as lo == hi
            best = ev;
            alpha0 = -INF - 1;
            beta = INF + 1;
        } else {
            int[] moves = moveBuf[ply];
            int n = generate(S, moves);
            best = -INF;
            for (int i = 0; i < n; i++) {
                int e = moves[i], k = board.completes(S, e);
                long S2 = S | 1L << e;
                int v = k > 0 ? k + search(S2, alpha - k, beta - k, ply + 1) // completed a box: move again
                        : -search(S2, -beta, -alpha, ply + 1);
                if (v > best) {
                    best = v;
                    if (v > alpha) {
                        alpha = v;
                        if (alpha >= beta) break;
                    }
                }
            }
        }
        if (best <= alpha0) hi = Math.min(hi, best);
        else if (best >= beta) lo = Math.max(lo, best);
        else {
            lo = best;
            hi = best;
        }
        t.key[slot] = key;
        t.lo[slot] = (byte) lo;
        t.hi[slot] = (byte) hi;
        return best;
    }

    /** Exact value of S via MTD(f) null-window searches. May throw SearchAborted. */
    public int solve(long S) {
        int g = 0, lo = -INF, hi = INF;
        while (lo < hi) {
            int b = (g == lo) ? g + 1 : g;
            g = search(S, b - 1, b, 0);
            if (g < b) hi = g;
            else lo = g;
        }
        return g;
    }

    /** First move in generator order that reaches value v (v must be solve(S)). */
    public int bestMove(long S, int v) {
        int[] moves = new int[E];
        int n = generate(S, moves);
        for (int i = 0; i < n; i++) {
            int e = moves[i], k = board.completes(S, e);
            long S2 = S | 1L << e;
            boolean atLeastV = k > 0 ? k + search(S2, v - 1 - k, v - k, 0) >= v
                    : -search(S2, -v, -v + 1, 0) >= v;
            if (atLeastV) return e;
        }
        throw new IllegalStateException("no move reaches the solved value " + v + " in 0x" + Long.toHexString(S));
    }

    /** Exact value after playing edge e in S, from the point of view of the player who drew it. */
    public int moveValue(long S, int e) {
        int k = board.completes(S, e);
        long S2 = S | 1L << e;
        return k > 0 ? k + solve(S2) : -solve(S2);
    }
}
