package engine;

import static engine.TestMain.eq;

/** Empty-board values for the first player (spec §2 / §11.6). */
final class RootValueTest {
    private static void root(int R, int C, int expected) {
        eq(expected, new Solver(new Board(R, C)).solve(0), "solve(0) on " + R + "x" + C + " boxes");
    }

    static void testSmallBoards() {
        root(1, 1, -1);
        root(1, 2, 0);
        root(2, 1, 0);
        root(1, 3, -1);
        root(1, 4, 0);
        root(1, 5, -1);
        root(2, 2, 2);
        root(2, 3, -2);
        root(3, 2, -2);
        root(2, 4, 2);
        root(4, 2, 2);
        root(3, 3, -3);
    }

    @TestMain.Slow
    static void test3x4And4x3() {
        root(3, 4, 0);
        root(4, 3, 0);
    }
}
