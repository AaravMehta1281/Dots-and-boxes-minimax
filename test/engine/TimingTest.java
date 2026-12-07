package engine;

import static engine.TestMain.check;

/** Informational decision timings (spec §11.12). Fails only above the hard cap. */
final class TimingTest {
    @TestMain.Slow
    static void testOpeningDecisionTimes() {
        System.out.println("      board   empty(ms)  worst 1-edge(ms)  sources");
        for (int[] s : SelfPlayTest.SUPPORTED) {
            AiPlayer ai = new AiPlayer(new Board(s[0], s[1]));
            Decision d0 = ai.decide(0, () -> false);
            check(d0.source() != Decision.Source.FALLBACK, "no fallback");
            long worst = 0;
            java.util.EnumSet<Decision.Source> src = java.util.EnumSet.of(d0.source());
            for (int e = 0; e < ai.board.E; e++) {
                Decision d = ai.decide(1L << e, () -> false);
                check(d.source() != Decision.Source.FALLBACK, "no fallback");
                worst = Math.max(worst, d.millis());
                src.add(d.source());
            }
            System.out.printf("      %dx%d  %9d  %16d  %s%n", s[0], s[1], d0.millis(), worst, src);
            check(Math.max(worst, d0.millis()) < AiPlayer.DEFAULT_HARD_CAP_MS, "above hard cap");
        }
    }
}
