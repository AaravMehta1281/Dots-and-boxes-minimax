package engine;

import static engine.TestMain.check;
import static engine.TestMain.eq;

/** Every row of the spec's §8.4 capture-run table. */
final class CaptureRuleTest {
    private static void run(String label, int kind, String take, String decline, int X, String... rows) {
        Pos.Parsed p = Pos.parse(rows);
        Board b = p.board();
        Solver s = new Solver(b);
        eq(1, b.deg(p.S(), X), label + ": X must be capturable");
        int k = s.classifyRun(p.S(), X);
        eq(kind == Solver.TAKE ? "TAKE" : "DECIDE", k == Solver.TAKE ? "TAKE" : "DECIDE", label + " kind");
        eq(take, b.name(s.runTake), label + " take edge");
        eq(decline, s.runDecline < 0 ? null : b.name(s.runDecline), label + " decline edge");
        if (s.runDecline >= 0) eq(0, b.completes(p.S(), s.runDecline), label + ": decline completes nothing");
        int[] buf = new int[b.E];
        int n = s.generate(p.S(), buf);
        if (kind == Solver.TAKE) {
            eq(1, n, label + ": TAKE generates exactly one move");
            eq(take, b.name(buf[0]), label + ": TAKE move");
        } else {
            check(n >= 2, label + ": DECIDE generates take and decline");
        }
    }

    static void testHalfOpen1() {
        run("half-open 1", Solver.TAKE, "V(0,0)", null, 0, "+-+-+", "  | |", "+-+-+");
    }

    static void testHalfOpen2ToGround() {
        run("half-open 2 (ground)", Solver.DECIDE, "V(0,1)", "V(0,2)", 0, "+-+-+", "|    ", "+-+-+");
    }

    static void testHalfOpen2ToJoint() {
        // box 2 has no sides drawn (deg 4): a joint
        run("half-open 2 (joint)", Solver.DECIDE, "V(0,1)", "V(0,2)", 0, "+-+-+ +", "|      ", "+-+-+ +");
    }

    static void testHalfOpen3() {
        run("half-open 3", Solver.TAKE, "V(0,1)", null, 0, "+-+-+-+", "|      ", "+-+-+-+");
    }

    static void testHalfOpen5() {
        run("half-open 5", Solver.TAKE, "V(0,1)", null, 0, "+-+-+-+-+-+", "|          ", "+-+-+-+-+-+");
    }

    static void testClosedDomino() {
        run("closed 2", Solver.TAKE, "V(0,1)", null, 0, "+-+-+", "|   |", "+-+-+");
        Pos.Parsed p = Pos.parse("+-+-+", "|   |", "+-+-+");
        eq(2, p.board().completes(p.S(), p.board().V(0, 1)), "domino edge scores 2");
    }

    static void testClosed3() {
        run("closed 3", Solver.TAKE, "V(0,1)", null, 0, "+-+-+-+", "|     |", "+-+-+-+");
    }

    static void testClosed4() {
        run("closed 4", Solver.DECIDE, "V(0,1)", "V(0,2)", 0, "+-+-+-+-+", "|       |", "+-+-+-+-+");
    }

    static void testClosed5And6() {
        run("closed 5", Solver.TAKE, "V(0,1)", null, 0, "+-+-+-+-+-+", "|         |", "+-+-+-+-+-+");
        run("closed 6", Solver.TAKE, "V(0,1)", null, 0, "+-+-+-+-+-+-+", "|           |", "+-+-+-+-+-+-+");
    }

    static void testHalfOpen1AtJoint() {
        // box 0 capturable, its missing edge leads into a joint (box 1 with nothing drawn)
        run("half-open 1 (joint)", Solver.TAKE, "V(0,1)", null, 0, "+-+ +", "|    ", "+-+ +");
    }
}
