package engine;

import static engine.TestMain.check;
import static engine.TestMain.eq;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Full games: AI vs AI, AI vs random, AI vs greedy (spec §11.9). */
final class SelfPlayTest {
    /** {R, C, value for first player} for the 8 supported boards. */
    static final int[][] SUPPORTED = { { 2, 2, 2 }, { 2, 3, -2 }, { 3, 2, -2 }, { 2, 4, 2 }, { 4, 2, 2 }, { 3, 3, -3 },
            { 3, 4, 0 }, { 4, 3, 0 } };

    // One AiPlayer per board size, as in the GUI (its table survives across games).
    private static final Map<String, AiPlayer> AIS = new HashMap<>();

    static AiPlayer ai(int R, int C) { return AIS.computeIfAbsent(R + "x" + C, k -> new AiPlayer(new Board(R, C))); }

    static void testAiVsAi() {
        for (int[] s : SUPPORTED) {
            for (int first : new int[] { GameState.AI, GameState.HUMAN }) {
                AiPlayer ai = ai(s[0], s[1]);
                GameState g = new GameState(ai.board, first);
                Match.play(g, new Match.Ai(ai), new Match.Ai(ai));
                eq(s[2], g.margin(first), "first player's margin on " + s[0] + "x" + s[1]);
            }
        }
    }

    static void testAiVsRandomAndGreedy() { vsWeak(TestMain.slow ? 20 : 4); }

    private static void vsWeak(int bigSeeds) {
        for (int[] s : SUPPORTED) {
            boolean big = s[0] * s[1] == 12;
            int seeds = big ? bigSeeds : 20;
            long maxMs = 0;
            for (int kind = 0; kind < 2; kind++)
                for (int first : new int[] { GameState.AI, GameState.HUMAN })
                    for (long seed = 1; seed <= seeds; seed++) {
                        AiPlayer ai = ai(s[0], s[1]);
                        GameState g = new GameState(ai.board, first);
                        Match.Player opp = kind == 0 ? new Match.RandomPlayer(seed) : new Match.GreedyPlayer(seed);
                        List<Match.Step> steps = Match.play(g, new Match.Ai(ai), opp);
                        Integer firstG = null;
                        int prevG = Integer.MIN_VALUE;
                        for (Match.Step st : steps) {
                            Decision d = st.decision();
                            if (d == null) continue;
                            check(d.source() != Decision.Source.FALLBACK, "no FALLBACK");
                            maxMs = Math.max(maxMs, d.millis());
                            if (d.value() == null) continue;
                            int gNow = st.aiMarginBefore() + d.value();
                            check(gNow >= prevG, "guarantee dropped from " + prevG + " to " + gNow + " on " + s[0] + "x"
                                    + s[1] + " seed " + seed);
                            prevG = gNow;
                            if (firstG == null) firstG = gNow;
                        }
                        if (firstG != null)
                            check(g.margin(GameState.AI) >= firstG, "final margin below first guarantee");
                    }
            System.out.printf("      %dx%d boxes: max AI decision %d ms%n", s[0], s[1], maxMs);
        }
    }

    static void testForcedShortcut() {
        // 1x3: a capturable box at the end of a 3-run -> TAKE -> FORCED
        Pos.Parsed p = Pos.parse("+-+-+-+", "|      ", "+-+-+-+");
        AiPlayer ai = new AiPlayer(p.board());
        Decision d = ai.decide(p.S(), () -> false);
        eq(Decision.Source.FORCED, d.source(), "source");
        check(d.millis() < 50, "FORCED must be immediate, took " + d.millis() + " ms");
        eq("V(0,1)", p.board().name(d.edge()), "forced capture");
    }
}
