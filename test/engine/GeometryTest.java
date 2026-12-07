package engine;

import static engine.TestMain.check;
import static engine.TestMain.eq;

final class GeometryTest {
    static final int[][] SIZES = { { 1, 1 }, { 1, 2 }, { 2, 1 }, { 2, 2 }, { 2, 3 }, { 3, 2 }, { 3, 3 }, { 2, 4 },
            { 4, 2 }, { 3, 4 }, { 4, 3 }, { 1, 5 } };

    static void testEdgeNumbering() {
        Board b = new Board(3, 4);
        eq(31, b.E, "3x4 edges");
        eq(0, b.H(0, 0), "H(0,0)");
        eq(16, b.V(0, 0), "V(0,0)");
        eq(b.H(1, 2), b.edgeBetweenDots(1, 3, 1, 2), "dots -> H");
        eq(b.V(2, 4), b.edgeBetweenDots(2, 4, 3, 4), "dots -> V");
        eq(-1, b.edgeBetweenDots(0, 0, 1, 1), "diagonal");
        for (int e = 0; e < b.E; e++) {
            int[] d = b.dotsOf(e);
            eq(e, b.edgeBetweenDots(d[0], d[1], d[2], d[3]), "dotsOf round trip " + b.name(e));
        }
        for (int[] s : SIZES) {
            Board x = new Board(s[0], s[1]);
            long all = 0;
            for (long m : x.boxMask) {
                eq(4, Long.bitCount(m), "box has 4 edges");
                all |= m;
            }
            eq(x.ALL, all, "every edge borders a box");
            boolean[] seen = new boolean[x.E];
            for (int e : x.order) seen[e] = true;
            for (boolean z : seen) check(z, "order is a permutation");
        }
        try {
            new Board(6, 6);
            check(false, "6x6 boxes (84 edges) must be rejected");
        } catch (IllegalArgumentException expected) {
        }
    }

    static void testSymmetryPermutations() {
        for (int[] s : SIZES) {
            Board b = new Board(s[0], s[1]);
            Symmetry sym = new Symmetry(b);
            eq(s[0] == s[1] ? 8 : 4, sym.count(), "symmetry count " + s[0] + "x" + s[1]);
            for (int k = 0; k < sym.count(); k++) {
                boolean[] hit = new boolean[b.E];
                for (int e = 0; e < b.E; e++) {
                    int img = sym.sym[k][e];
                    check(!hit[img], "bijection");
                    hit[img] = true;
                    eq(b.isBorder(e), b.isBorder(img), "border flag preserved");
                    eq(e, sym.toReal(k, sym.toCanonical(k, e)), "inverse");
                }
                for (int box = 0; box < b.NB; box++) {
                    long img = sym.image(k, b.boxMask[box]);
                    boolean found = false;
                    for (long m : b.boxMask) found |= m == img;
                    check(found, "box mask maps to a box mask");
                }
            }
        }
    }
}
