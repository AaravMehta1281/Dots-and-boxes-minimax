package engine;

/**
 * Board symmetries as edge permutations: identity, flip top/bottom, flip left/right, both;
 * plus the transpose composed with each of those on square boards (8 total).
 *
 * Not thread-safe: canon() records the symmetry it used in lastSym.
 */
public final class Symmetry {
    final Board board;
    final int[][] sym;      // sym[s][e] = image of edge e under symmetry s (s = 0 is identity)
    final int[][] inv;      // inverse permutations
    final long[][][] tab;   // tab[s][j][v] = image of byte j having value v
    int lastSym;            // symmetry used by the last canon() call

    public Symmetry(Board b) {
        board = b;
        int R = b.R, C = b.C, E = b.E;
        int[] id = new int[E], fv = new int[E], fh = new int[E];
        for (int r = 0; r <= R; r++)
            for (int c = 0; c < C; c++) {
                int e = b.H(r, c);
                id[e] = e;
                fv[e] = b.H(R - r, c);
                fh[e] = b.H(r, C - 1 - c);
            }
        for (int r = 0; r < R; r++)
            for (int c = 0; c <= C; c++) {
                int e = b.V(r, c);
                id[e] = e;
                fv[e] = b.V(R - 1 - r, c);
                fh[e] = b.V(r, C - c);
            }
        int[][] base = { id, fv, fh, compose(fv, fh, E) };
        if (R == C) {
            int[] t = new int[E];
            for (int r = 0; r <= R; r++)
                for (int c = 0; c < C; c++) t[b.H(r, c)] = b.V(c, r);
            for (int r = 0; r < R; r++)
                for (int c = 0; c <= C; c++) t[b.V(r, c)] = b.H(c, r);
            sym = new int[8][];
            for (int i = 0; i < 4; i++) {
                sym[i] = base[i];
                sym[4 + i] = compose(t, base[i], E);
            }
        } else {
            sym = base;
        }
        inv = new int[sym.length][E];
        for (int s = 0; s < sym.length; s++)
            for (int e = 0; e < E; e++) inv[s][sym[s][e]] = e;
        int nbytes = (E + 7) / 8;
        tab = new long[sym.length][nbytes][256];
        for (int s = 0; s < sym.length; s++)
            for (int j = 0; j < nbytes; j++)
                for (int v = 0; v < 256; v++) {
                    long img = 0;
                    for (int bit = 0; bit < 8; bit++) {
                        int e = 8 * j + bit;
                        if (e < E && (v >> bit & 1) != 0) img |= 1L << sym[s][e];
                    }
                    tab[s][j][v] = img;
                }
    }

    /** (a o b)[e] = a[b[e]]: apply b first, then a. */
    private static int[] compose(int[] a, int[] b, int E) {
        int[] p = new int[E];
        for (int e = 0; e < E; e++) p[e] = a[b[e]];
        return p;
    }

    public int count() { return sym.length; }

    public long image(int s, long S) {
        long img = 0;
        long[][] T = tab[s];
        for (int j = 0; j < T.length; j++) img |= T[j][(int) (S >>> (8 * j)) & 0xFF];
        return img;
    }

    /** Smallest image of S over all symmetries; the symmetry used is left in lastSym. */
    public long canon(long S) {
        long best = S;
        lastSym = 0;
        for (int s = 1; s < sym.length; s++) {
            long img = 0;
            long[][] T = tab[s];
            for (int j = 0; j < T.length; j++) img |= T[j][(int) (S >>> (8 * j)) & 0xFF];
            if (img < best) {
                best = img;
                lastSym = s;
            }
        }
        return best;
    }

    /** Real-board edge for an edge given in the canonical frame of symmetry s. */
    public int toReal(int s, int canonicalEdge) { return inv[s][canonicalEdge]; }

    /** Canonical-frame edge for a real-board edge under symmetry s. */
    public int toCanonical(int s, int realEdge) { return sym[s][realEdge]; }
}
