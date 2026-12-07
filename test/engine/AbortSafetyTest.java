package engine;

import static engine.TestMain.check;
import static engine.TestMain.eq;

import java.util.Random;

/** Aborted searches must leave the transposition table correct (spec §11.8, B9). */
final class AbortSafetyTest {
    static void testAbortedSearchesLeaveTableExact() {
        Board b = new Board(3, 3);
        Solver s = new Solver(b);
        BruteForce bf = new BruteForce(b);
        Random rnd = new Random(7);
        int aborted = 0;
        for (int i = 0; i < 300; i++) {
            long S = randomPos(rnd, b, 1 + rnd.nextInt(8));
            s.setDeadline(System.nanoTime() + 200_000); // 0.2 ms
            try {
                s.solve(S);
            } catch (Solver.SearchAborted expected) {
                aborted++;
            }
        }
        s.setDeadline(Long.MAX_VALUE);
        System.out.println("      " + aborted + " of 300 searches aborted");
        check(aborted >= 100, "at least 100 searches should abort, got " + aborted);
        for (int i = 0; i < 3000; i++) {
            long S = randomPos(rnd, b, rnd.nextInt(b.E));
            if (S == b.ALL) continue;
            int want = bf.value(S), got = s.solve(S);
            if (want != got) throw new AssertionError("mismatch after aborts: " + want + " vs " + got + "\n" + Pos.render(b, S));
        }
    }

    static void testHardCapGivesFallback() {
        AiPlayer ai = new AiPlayer(new Board(3, 4), 1, false); // 1 ms cap, no opening table
        Decision d = ai.decide(0, () -> false);
        eq(Decision.Source.FALLBACK, d.source(), "source");
        check(!d.proven(), "fallback is unproven");
        check(d.edge() >= 0 && d.edge() < ai.board.E, "legal edge");
        check(d.value() == null, "no value for fallback");
    }

    static void testCancelGivesFallback() {
        AiPlayer ai = new AiPlayer(new Board(3, 4), AiPlayer.DEFAULT_HARD_CAP_MS, false);
        Decision d = ai.decide(0, () -> true);
        eq(Decision.Source.FALLBACK, d.source(), "cancelled search falls back");
    }

    static long randomPos(Random rnd, Board b, int edges) {
        long S = 0;
        for (int j = 0; j < edges; j++) S |= 1L << rnd.nextInt(b.E);
        return S;
    }
}
