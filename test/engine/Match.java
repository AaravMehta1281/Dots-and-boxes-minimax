package engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Plays games between players, checking GameState invariants after every move. */
final class Match {
    interface Player {
        /** Edge to draw for the side to move in g. */
        int move(GameState g);

        /** The decision behind the last move, if this is an AI player. */
        default Decision lastDecision() { return null; }
    }

    static final class Ai implements Player {
        final AiPlayer ai;
        Decision last;

        Ai(AiPlayer ai) { this.ai = ai; }

        public int move(GameState g) {
            last = ai.decide(g.edges(), () -> false);
            return last.edge();
        }

        public Decision lastDecision() { return last; }
    }

    static final class RandomPlayer implements Player {
        final Random rnd;

        RandomPlayer(long seed) { rnd = new Random(seed); }

        public int move(GameState g) {
            List<Integer> free = new ArrayList<>();
            for (int e = 0; e < g.board.E; e++)
                if (!g.isDrawn(e)) free.add(e);
            return free.get(rnd.nextInt(free.size()));
        }
    }

    /** Takes any capture; else a random safe move; else a random move. */
    static final class GreedyPlayer implements Player {
        final Random rnd;

        GreedyPlayer(long seed) { rnd = new Random(seed); }

        public int move(GameState g) {
            Board b = g.board;
            long S = g.edges();
            List<Integer> free = new ArrayList<>(), safe = new ArrayList<>();
            for (int e = 0; e < b.E; e++) {
                if (g.isDrawn(e)) continue;
                if (b.completes(S, e) > 0) return e;
                free.add(e);
                boolean sac = false;
                for (int box : b.boxesOf(e))
                    if (box >= 0 && b.deg(S, box) == 2) sac = true;
                if (!sac) safe.add(e);
            }
            List<Integer> pool = safe.isEmpty() ? free : safe;
            return pool.get(rnd.nextInt(pool.size()));
        }
    }

    /** One played move, with the AI decision if any and the AI margin before the move. */
    record Step(int player, int edge, Decision decision, int aiMarginBefore) {}

    /** Plays g to the end. aiSide is GameState.AI's player object, humanSide the other. */
    static List<Step> play(GameState g, Player aiSide, Player humanSide) {
        List<Step> steps = new ArrayList<>();
        while (!g.isOver()) {
            int p = g.current();
            Player pl = p == GameState.AI ? aiSide : humanSide;
            int marginBefore = g.margin(GameState.AI);
            int e = pl.move(g);
            boolean again = g.play(e, p);
            checkInvariants(g);
            if (!g.isOver())
                TestMain.check(again == (g.current() == p), "turn must pass exactly when no box was completed");
            steps.add(new Step(p, e, pl.lastDecision(), marginBefore));
        }
        return steps;
    }

    static void checkInvariants(GameState g) {
        Board b = g.board;
        int owned = 0;
        for (int box = 0; box < b.NB; box++) {
            boolean complete = b.deg(g.edges(), box) == 0;
            TestMain.check(complete == (g.boxOwner(box) != 0), "box owner / completion mismatch at box " + box);
            if (g.boxOwner(box) != 0) owned++;
        }
        TestMain.eq(owned, g.score(1) + g.score(2), "score total vs owned boxes");
    }
}
