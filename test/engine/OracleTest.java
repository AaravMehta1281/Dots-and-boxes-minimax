package engine;

import static engine.TestMain.check;
import static engine.TestMain.eq;

import java.util.Random;

/** Solver vs brute force on every board up to 3x3 boxes, endgame shortcut off and on. */
final class OracleTest {
    static final int[][] BOARDS = { { 1, 1 }, { 1, 2 }, { 2, 1 }, { 1, 3 }, { 2, 2 }, { 1, 4 }, { 2, 3 }, { 3, 2 },
            { 1, 5 }, { 2, 4 }, { 3, 3 } };
    static final int POSITIONS = 4000;

    static void testOracleShortcutOff() { run(false); }

    static void testOracleShortcutOn() { run(true); }

    private static void run(boolean shortcut) {
        long hits = 0;
        int checked = 0;
        for (int[] bs : BOARDS) {
            Board b = new Board(bs[0], bs[1]);
            BruteForce bf = new BruteForce(b);
            Solver s = new Solver(b);
            s.setUseEndgame(shortcut);
            eq(bf.value(0), s.solve(0), "empty board " + bs[0] + "x" + bs[1]);
            Random rnd = new Random(1);
            for (int i = 0; i < POSITIONS; i++) {
                long S = 0;
                int m = rnd.nextInt(b.E);
                for (int j = 0; j < m; j++) S |= 1L << rnd.nextInt(b.E);
                if (S == b.ALL) continue;
                int want = bf.value(S), got = s.solve(S);
                if (want != got)
                    throw new AssertionError(bs[0] + "x" + bs[1] + " value mismatch, brute " + want + " solver " + got
                            + "\n" + Pos.render(b, S));
                int mv = s.bestMove(S, got);
                check((S >> mv & 1) == 0, "best move must be undrawn");
                int mvVal = bf.moveValue(S, mv);
                if (mvVal != want)
                    throw new AssertionError(bs[0] + "x" + bs[1] + " non-optimal move " + b.name(mv) + " (" + mvVal
                            + " vs " + want + ")\n" + Pos.render(b, S));
                checked++;
            }
            hits += s.endgame.hits;
        }
        System.out.println("      " + checked + " positions checked, endgame shortcut fired " + hits + " times");
        if (shortcut) check(hits >= 100, "endgame shortcut should fire at least 100 times, fired " + hits);
        else eq(0L, hits, "shortcut off");
    }
}
