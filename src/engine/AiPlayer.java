package engine;

import java.util.function.BooleanSupplier;

/**
 * Perfect-play AI for one board size. Owns one Solver (and its transposition table), which
 * stays valid across moves and games. decide() blocks: call it off the Swing thread, and never
 * from two threads at once.
 */
public final class AiPlayer {
    public static final long DEFAULT_HARD_CAP_MS = 15_000;

    public final Board board;
    final Solver solver;
    private final OpeningBook book;
    private final long hardCapMs;
    private final boolean useBook;

    public AiPlayer(Board board) { this(board, DEFAULT_HARD_CAP_MS, true); }

    public AiPlayer(Board board, long hardCapMs, boolean useBook) {
        this.board = board;
        this.solver = new Solver(board);
        this.book = OpeningBook.forBoard(board);
        this.hardCapMs = hardCapMs;
        this.useBook = useBook;
    }

    public Decision decide(long S, BooleanSupplier cancelled) {
        long t0 = System.nanoTime();
        if (S == board.ALL) throw new IllegalStateException("game is over");
        int[] moves = new int[board.E];
        int n = solver.generate(S, moves);

        // 1. Only one candidate: no thinking needed.
        if (n == 1) return new Decision(moves[0], null, true, Decision.Source.FORCED, ms(t0), 0);

        // 2. Opening table.
        if (useBook && book != null && Long.bitCount(S) <= OpeningBook.MAX_EDGES) {
            OpeningBook.Entry hit = book.lookup(S);
            if (hit != null)
                return new Decision(hit.edge(), hit.value(), true, Decision.Source.BOOK, ms(t0), 0);
        }

        // 3. Exact solve under a hard cap (there is no soft cutoff: that would be imperfect play).
        long nodes0 = solver.nodes;
        solver.setDeadline(t0 + hardCapMs * 1_000_000L);
        solver.setCancel(cancelled);
        try {
            int v = solver.solve(S);
            int m = solver.bestMove(S, v);
            return new Decision(m, v, true, Decision.Source.SOLVED, ms(t0), solver.nodes - nodes0);
        } catch (Solver.SearchAborted aborted) {
            // 4. Fallback: a legal move from the generator (take > central safe > first sacrifice).
            if (cancelled == null || !cancelled.getAsBoolean())
                System.err.println("AI: search aborted after " + hardCapMs + " ms on " + board.R + "x" + board.C
                        + " position 0x" + Long.toHexString(S) + "; playing an unproven move");
            return new Decision(moves[0], null, false, Decision.Source.FALLBACK, ms(t0), solver.nodes - nodes0);
        } finally {
            solver.setDeadline(Long.MAX_VALUE);
            solver.setCancel(null);
        }
    }

    private static long ms(long t0) { return (System.nanoTime() - t0) / 1_000_000L; }
}
