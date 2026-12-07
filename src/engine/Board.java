package engine;

import java.util.Arrays;

/**
 * Board geometry for an R x C box grid (R box rows, C box columns).
 *
 * Edge numbering is fixed (the opening-table data depends on it):
 *   H(r,c) = r*C + c                     for 0 <= r <= R, 0 <= c < C   joins dot (r,c) to (r,c+1)
 *   V(r,c) = (R+1)*C + r*(C+1) + c       for 0 <= r < R,  0 <= c <= C  joins dot (r,c) to (r+1,c)
 * A position S is a long bitmask of drawn edges.
 */
public final class Board {
    public final int R, C, E, NB;
    public final long ALL;
    final long[] boxMask;          // boxMask[b]: the 4 edges of box b
    final int[] eb0, eb1;          // boxes on each side of edge e (eb1 = -1: border edge)
    final long[] groundEdgesOfBox; // border edges of each box
    final int[] order;             // centre-out move order

    public Board(int R, int C) {
        if (R < 1 || C < 1) throw new IllegalArgumentException("board needs at least 1x1 boxes");
        this.R = R;
        this.C = C;
        NB = R * C;
        E = (R + 1) * C + R * (C + 1);
        if (E > 62) throw new IllegalArgumentException("board too large: " + E + " edges");
        ALL = (1L << E) - 1;
        boxMask = new long[NB];
        eb0 = new int[E];
        eb1 = new int[E];
        Arrays.fill(eb0, -1);
        Arrays.fill(eb1, -1);
        for (int r = 0; r < R; r++)
            for (int c = 0; c < C; c++) {
                int b = r * C + c;
                for (int e : new int[] { H(r, c), H(r + 1, c), V(r, c), V(r, c + 1) }) {
                    boxMask[b] |= 1L << e;
                    if (eb0[e] < 0) eb0[e] = b;
                    else eb1[e] = b;
                }
            }
        groundEdgesOfBox = new long[NB];
        for (int e = 0; e < E; e++)
            if (eb1[e] < 0) groundEdgesOfBox[eb0[e]] |= 1L << e;

        Integer[] idx = new Integer[E];
        for (int e = 0; e < E; e++) idx[e] = e;
        Arrays.sort(idx, (x, y) -> {
            int d = Double.compare(dist(x), dist(y));
            return d != 0 ? d : Integer.compare(x, y);
        });
        order = new int[E];
        for (int i = 0; i < E; i++) order[i] = idx[i];
    }

    private double dist(int e) {
        double y, x;
        if (e < (R + 1) * C) {
            y = e / C;
            x = e % C + 0.5;
        } else {
            int k = e - (R + 1) * C;
            y = k / (C + 1) + 0.5;
            x = k % (C + 1);
        }
        return (y - R / 2.0) * (y - R / 2.0) + (x - C / 2.0) * (x - C / 2.0);
    }

    public int H(int r, int c) { return r * C + c; }

    public int V(int r, int c) { return (R + 1) * C + r * (C + 1) + c; }

    public boolean isHorizontal(int e) { return e < (R + 1) * C; }

    /** Undrawn sides of box b. deg == 1 means capturable. */
    public int deg(long S, int b) { return 4 - Long.bitCount(boxMask[b] & S); }

    /** Number of boxes (0, 1 or 2) completed by drawing undrawn edge e in S. */
    public int completes(long S, int e) {
        int k = Long.bitCount(boxMask[eb0[e]] & S) == 3 ? 1 : 0;
        if (eb1[e] >= 0 && Long.bitCount(boxMask[eb1[e]] & S) == 3) k++;
        return k;
    }

    public boolean isBorder(int e) { return eb1[e] < 0; }

    /** The boxes on each side of e; the second is -1 for a border edge. */
    public int[] boxesOf(int e) { return new int[] { eb0[e], eb1[e] }; }

    /** Edge joining two dots (dot rows 0..R, dot cols 0..C), or -1 if not adjacent. */
    public int edgeBetweenDots(int r1, int c1, int r2, int c2) {
        if (r1 < 0 || r2 < 0 || r1 > R || r2 > R || c1 < 0 || c2 < 0 || c1 > C || c2 > C) return -1;
        if (r1 == r2 && Math.abs(c1 - c2) == 1) return H(r1, Math.min(c1, c2));
        if (c1 == c2 && Math.abs(r1 - r2) == 1) return V(Math.min(r1, r2), c1);
        return -1;
    }

    /** Dot coordinates {r1, c1, r2, c2} of edge e. */
    public int[] dotsOf(int e) {
        if (isHorizontal(e)) {
            int r = e / C, c = e % C;
            return new int[] { r, c, r, c + 1 };
        }
        int k = e - (R + 1) * C, r = k / (C + 1), c = k % (C + 1);
        return new int[] { r, c, r + 1, c };
    }

    public String name(int e) {
        int[] d = dotsOf(e);
        return (isHorizontal(e) ? "H(" : "V(") + d[0] + "," + d[1] + ")";
    }
}
