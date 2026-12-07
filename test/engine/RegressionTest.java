package engine;

import static engine.TestMain.check;
import static engine.TestMain.eq;

import java.util.ArrayList;
import java.util.List;

/** The reported bugs, positions R1-R9 (spec §11.7). */
final class RegressionTest {
    /** Result of one complete AI turn. */
    record Turn(List<Integer> edges, int captured, GameState state, Board board) {
        String names() {
            List<String> n = new ArrayList<>();
            for (int e : edges) n.add(board.name(e));
            return n.toString();
        }

        int last() { return edges.get(edges.size() - 1); }
    }

    /** Parses rows, checks solve(S) == value, then plays the AI's whole turn. */
    static Turn aiTurn(int value, String... rows) {
        Pos.Parsed p = Pos.parse(rows);
        Board b = p.board();
        AiPlayer ai = new AiPlayer(b);
        eq(value, ai.solver.solve(p.S()), "solve(S)\n" + Pos.render(b, p.S()));
        GameState g = GameState.fromPosition(b, p.S(), GameState.AI, GameState.HUMAN);
        int before = g.score(GameState.AI);
        List<Integer> edges = new ArrayList<>();
        while (!g.isOver() && g.current() == GameState.AI) {
            Decision d = ai.decide(g.edges(), () -> false);
            check(d.source() != Decision.Source.FALLBACK, "no fallback");
            edges.add(d.edge());
            g.play(d.edge(), GameState.AI);
        }
        return new Turn(edges, g.score(GameState.AI) - before, g, b);
    }

    /** Asserts that `only` is the unique optimal move among all undrawn edges of S. */
    static void onlyOptimal(String only, int value, String... rows) {
        Pos.Parsed p = Pos.parse(rows);
        Board b = p.board();
        Solver s = new Solver(b);
        for (int e = 0; e < b.E; e++) {
            if ((p.S() >> e & 1) != 0) continue;
            int v = s.moveValue(p.S(), e);
            if (b.name(e).equals(only)) eq(value, v, "value of " + only);
            else check(v < value, b.name(e) + " is also optimal (" + v + ")");
        }
    }

    static final String[] R1 = { "+-+-+-+-+-+", "    |      ", "+-+-+-+-+-+" };
    static final String[] R2 = { "+-+-+-+-+", "    |    ", "+-+-+-+-+" };
    static final String[] R3 = { "+-+-+-+-+ +", "|     | | |", "+-+-+ +-+ +" };
    static final String[] R4 = { "+-+-+ +", "| | | |", "+ + + +", "|   | |", "+-+-+ +", "| | | |", "+-+-+ +" };
    static final String[] R5 = { "+-+ + + +", "| | | | |", "+ + + + +", "| | | | |", "+ + + + +", "| | | | |",
            "+ + + + +" };
    static final String[] R6 = { "+-+-+ + +", "| | | | |", "+-+ + + +", "| | | | |", "+ + + + +", "| | | | |",
            "+-+ + + +" };
    static final String[] R7 = { "+-+-+-+-+-+", "           ", "+-+-+-+-+-+", "|     | | |", "+-+-+ +-+-+" };
    static final String[] R8 = { "+-+-+-+ +", "| |   | |", "+ +-+ + +", "|     | |", "+-+-+-+ +", "        |",
            "+-+-+-+-+" };
    static final String[] R9 = { "+-+-+-+-+-+", "           ", "+-+-+-+-+-+", "    | | | |", "+-+ +-+-+-+" };

    static void testR1_FiveChainOpenedInMiddle() {
        Turn t = aiTurn(5, R1);
        eq(5, t.captured(), "AI takes all 5, turn " + t.names());
        check(t.state().isOver(), "game over");
    }

    static void testR2_FourChainOpenedInMiddle() {
        Turn t = aiTurn(4, R2);
        eq(4, t.captured(), "AI takes all 4, turn " + t.names());
        check(t.state().isOver(), "game over");
    }

    static void testR3_GivesUpControlForLoneBox() {
        Turn t = aiTurn(2, R3);
        eq(3, t.captured(), "AI takes all 3, turn " + t.names());
        Board b = t.board();
        int last = t.last();
        check(last == b.H(0, 4) || last == b.H(1, 4), "turn ends on the lone box, got " + b.name(last));
    }

    static void testR4_LoopThenOpensChain() {
        Turn t = aiTurn(1, R4);
        eq(4, t.captured(), "AI takes all 4 loop boxes, turn " + t.names());
        Board b = t.board();
        GameState before = GameState.fromPosition(b, Pos.parse(R4).S(), GameState.AI, GameState.HUMAN);
        long S = before.edges();
        for (int e : t.edges()) {
            if (e == b.V(1, 1)) check(b.completes(S, e) > 0, "V(1,1) must not be played as a decline");
            S |= 1L << e;
        }
        int last = t.last();
        int[] boxes = b.boxesOf(last);
        boolean col2 = false;
        for (int box : boxes)
            if (box >= 0 && box % b.C == 2) col2 = true;
        check(col2, "turn ends by opening the 3-chain in column 2, got " + b.name(last));
    }

    static void testR5_FourThreeChains() {
        Turn t = aiTurn(2, R5);
        eq(3, t.captured(), "AI takes all 3, turn " + t.names());
        onlyOptimal("H(1,0)", 2, R5);
    }

    static void testR6_IgnoredDomino() {
        Turn t = aiTurn(3, R6);
        check(t.edges().contains(t.board().H(2, 0)), "turn must take the domino H(2,0): " + t.names());
        Pos.Parsed p = Pos.parse(R6);
        AiPlayer ai = new AiPlayer(p.board());
        for (long seed = 1; seed <= 20; seed++) {
            GameState g = GameState.fromPosition(p.board(), p.S(), GameState.AI, GameState.HUMAN);
            int start = g.margin(GameState.AI);
            Match.play(g, new Match.Ai(ai), new Match.RandomPlayer(seed));
            check(g.margin(GameState.AI) - start >= 3, "AI gains at least +3 from R6 (seed " + seed + ")");
        }
    }

    static void testR7_TakeOneThenDecline() {
        Turn t = aiTurn(4, R7);
        eq("[V(1,1), H(2,2)]", t.names(), "turn");
        eq(1, t.captured(), "captured");
    }

    static void testR8_SixLoopKeepsControl() {
        Turn t = aiTurn(4, R8);
        eq(2, t.captured(), "AI takes exactly 2, turn " + t.names());
        Board b = t.board();
        long S = t.state().edges();
        int dominoes = 0, capturable = 0;
        for (int e = 0; e < b.E; e++)
            if ((S >> e & 1) == 0 && b.completes(S, e) == 2) dominoes++;
        for (int box = 0; box < b.NB; box++)
            if (b.deg(S, box) == 1) capturable++;
        eq(2, dominoes, "two dominoes left");
        eq(4, capturable, "four loop boxes left as dominoes");
    }

    static void testR9_HardHeartedHandout() {
        Turn t = aiTurn(3, R9);
        eq("V(1,1)", t.board().name(t.edges().get(0)), "AI opens the 2-chain with its middle edge");
        Pos.Parsed p = Pos.parse(R9);
        Solver s = new Solver(p.board());
        for (int e = 0; e < p.board().E; e++) {
            if ((p.S() >> e & 1) != 0 || e == p.board().V(1, 1)) continue;
            eq(-3, s.moveValue(p.S(), e), "value of " + p.board().name(e));
        }
    }
}
