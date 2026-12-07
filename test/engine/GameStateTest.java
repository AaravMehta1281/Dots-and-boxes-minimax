package engine;

import static engine.TestMain.check;
import static engine.TestMain.eq;

final class GameStateTest {
    private static void throwsISE(Runnable r, String msg) {
        try {
            r.run();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("expected IllegalStateException: " + msg);
    }

    static void testIllegalMoves() {
        Board b = new Board(2, 2);
        GameState g = new GameState(b, GameState.HUMAN);
        throwsISE(() -> g.play(0, GameState.AI), "wrong player");
        g.play(0, GameState.HUMAN);
        throwsISE(() -> g.play(0, GameState.AI), "edge already drawn");
    }

    static void testTurnPassesAndDoubleCapture() {
        // 1x2 with everything but the shared middle edge drawn: that edge completes both boxes
        Pos.Parsed p = Pos.parse("+-+-+", "|   |", "+-+-+");
        Board b = p.board();
        GameState g = new GameState(b, GameState.HUMAN);
        int[] order = { b.H(0, 0), b.H(0, 1), b.H(1, 0), b.H(1, 1), b.V(0, 0), b.V(0, 2) };
        int player = GameState.HUMAN;
        for (int e : order) {
            boolean again = g.play(e, player);
            check(!again, "no completion yet");
            player = GameState.other(player);
            eq(player, g.current(), "turn passes after a non-completing move");
        }
        int mover = g.current();
        boolean again = g.play(b.V(0, 1), mover);
        check(again, "completing move keeps the turn");
        eq(2, g.score(mover), "double capture scores 2");
        check(g.isOver(), "game over");
        eq(2, g.margin(mover), "margin");
        throwsISE(() -> g.play(0, mover), "play after game over");
    }

    static void testNoDoubleCounting() {
        Board b = new Board(2, 2);
        GameState g = new GameState(b, GameState.HUMAN);
        java.util.Random rnd = new java.util.Random(3);
        while (!g.isOver()) {
            int e;
            do e = rnd.nextInt(b.E); while (g.isDrawn(e));
            g.play(e, g.current());
            Match.checkInvariants(g);
        }
        eq(b.NB, g.score(1) + g.score(2), "every box scored exactly once");
    }
}
