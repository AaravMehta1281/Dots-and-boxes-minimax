package engine;

import static engine.TestMain.eq;

/** Simple-endgame formula values (sign = player to move), spec §11.5. */
final class EndgameTest {
    private static int[] rep(int n, int times) {
        int[] a = new int[times];
        java.util.Arrays.fill(a, n);
        return a;
    }

    private static int[] a(int... x) { return x; }

    private static void v(int expected, int[] chains, int[] loops) {
        EndgameSolver eg = new EndgameSolver(new Board(1, 1));
        eq(expected, eg.endgame(chains, loops),
                "V(chains " + java.util.Arrays.toString(chains) + ", loops " + java.util.Arrays.toString(loops) + ")");
    }

    static void testFormulaTable() {
        v(-3, a(3), a());
        v(-2, a(3, 3), a());
        v(-1, a(3, 3, 3), a());
        v(-2, a(3, 3, 3, 3), a());
        v(-1, rep(3, 5), a());
        v(-2, rep(3, 6), a());
        v(-1, rep(3, 7), a());
        v(-4, a(), a(4));
        v(0, a(), a(4, 4));
        v(-4, a(), a(4, 4, 4));
        v(-5, a(5), a());
        v(-6, a(), a(6));
        v(2, a(1, 3), a());
        v(-3, a(1, 2, 4), a());
        v(-1, a(3), a(4));
        v(-3, a(3), a(4, 4));
        v(-2, a(3, 3), a(4));
        v(-1, a(3, 3, 3), a(4));
        v(-14, a(12), a(10));
        v(-3, a(3), a(6, 6));
        v(-1, rep(3, 5), a(4, 8));
        v(-1, a(3), a(4, 8, 8));
        v(-1, a(1), a());
        v(-2, a(2), a());
        v(0, a(1, 1), a());
        v(0, a(2, 2), a());
        v(3, a(2, 5), a());
    }

    static void testRecognise() {
        // 1x5: 3-chain (boxes 0-2, ends V(0,0) and H(1,2)) + completed box 3 + lone box 4
        Pos.Parsed p = Pos.parse("+-+-+-+-+ +", "      | | |", "+-+-+ +-+ +");
        EndgameSolver eg = new EndgameSolver(p.board());
        eq(new EndgameSolver(p.board()).endgame(a(1, 3), a()), eg.recognise(p.S()), "chain 3 + chain 1");
        // a capturable box is not simple
        Pos.Parsed q = Pos.parse("+-+-+", "|    ", "+-+-+");
        eq(EndgameSolver.NOT_SIMPLE, new EndgameSolver(q.board()).recognise(q.S()), "capturable -> NOT_SIMPLE");
        // 2x2 ring (outer edges drawn) is a 4-loop
        Pos.Parsed r = Pos.parse("+-+-+", "|   |", "+ + +", "|   |", "+-+-+");
        eq(-4, new EndgameSolver(r.board()).recognise(r.S()), "4-loop");
    }
}
