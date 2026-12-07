package engine;

import java.util.HashMap;

/**
 * Opening table for 3x4 and 4x3 boxes: every canonical AI-to-move position with at most
 * 3 edges drawn, reachable when the AI follows the table. Data lives in the generated
 * OpeningData class. A miss simply means "solve it".
 */
public final class OpeningBook {
    public static final int MAX_EDGES = 3;

    public record Entry(int edge, int value) {}

    private final Board board;
    private final Symmetry symmetry;
    private final HashMap<Long, int[]> table = new HashMap<>(); // canonical key -> {canonical move, value}

    private OpeningBook(Board board, String[] data) {
        this.board = board;
        this.symmetry = new Symmetry(board);
        for (String line : data) {
            String[] p = line.split(":");
            table.put(Long.parseUnsignedLong(p[0], 16), new int[] { Integer.parseInt(p[1]), Integer.parseInt(p[2]) });
        }
    }

    /** The table for this board size, or null if it has none. */
    public static OpeningBook forBoard(Board b) {
        String[] data = data(b.R, b.C);
        return data == null || data.length == 0 ? null : new OpeningBook(b, data);
    }

    static String[] data(int R, int C) {
        if (R == 3 && C == 4) return OpeningData.B3x4;
        if (R == 4 && C == 3) return OpeningData.B4x3;
        return null;
    }

    public int size() { return table.size(); }

    /** The book move (in the real frame) and value for S, or null on a miss. */
    public Entry lookup(long S) {
        if (Long.bitCount(S) > MAX_EDGES) return null;
        long key = symmetry.canon(S);
        int s = symmetry.lastSym;
        int[] hit = table.get(key);
        if (hit == null) return null;
        int real = symmetry.toReal(s, hit[0]);
        if (real < 0 || real >= board.E || (S >> real & 1) != 0) {
            System.err.println("OpeningBook: corrupt entry for 0x" + Long.toHexString(key) + "; ignoring");
            return null;
        }
        return new Entry(real, hit[1]);
    }
}
