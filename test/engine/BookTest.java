package engine;

import static engine.TestMain.check;
import static engine.TestMain.eq;

import java.util.Random;

/** Opening table checks (spec §11.10). */
final class BookTest {
    static void testEntriesWellFormed() {
        for (int[] rc : new int[][] { { 3, 4 }, { 4, 3 } }) {
            Board b = new Board(rc[0], rc[1]);
            Symmetry sym = new Symmetry(b);
            String[] data = OpeningBook.data(rc[0], rc[1]);
            check(data.length > 0, "table for " + rc[0] + "x" + rc[1] + " is empty");
            long prev = -1;
            for (String line : data) {
                String[] p = line.split(":");
                long key = Long.parseUnsignedLong(p[0], 16);
                int move = Integer.parseInt(p[1]);
                check(key > prev, "sorted, unique keys");
                prev = key;
                eq(key, sym.canon(key), "key is canonical");
                check(move >= 0 && move < b.E && (key >> move & 1) == 0, "move undrawn in key");
                check(Long.bitCount(key) <= OpeningBook.MAX_EDGES, "at most 3 edges");
            }
            System.out.println("      " + rc[0] + "x" + rc[1] + ": " + data.length + " entries");
        }
    }

    static void testEveryReachablePositionHits() {
        for (int[] rc : new int[][] { { 3, 4 }, { 4, 3 } }) {
            Board b = new Board(rc[0], rc[1]);
            OpeningBook book = OpeningBook.forBoard(b);
            int hits = 0;
            // AI starts: empty board, then every human reply.
            OpeningBook.Entry e0 = book.lookup(0);
            check(e0 != null, "empty board hit");
            hits++;
            long S1 = 1L << e0.edge();
            for (int h = 0; h < b.E; h++) {
                if ((S1 >> h & 1) != 0) continue;
                check(book.lookup(S1 | 1L << h) != null, "2-edge position hit");
                hits++;
            }
            // Human starts: every first move, AI reply, every human reply.
            for (int h1 = 0; h1 < b.E; h1++) {
                long P = 1L << h1;
                OpeningBook.Entry e1 = book.lookup(P);
                check(e1 != null, "1-edge position hit");
                hits++;
                long P2 = P | 1L << e1.edge();
                for (int h2 = 0; h2 < b.E; h2++) {
                    if ((P2 >> h2 & 1) != 0) continue;
                    check(book.lookup(P2 | 1L << h2) != null, "3-edge position hit");
                    hits++;
                }
            }
            System.out.println("      " + rc[0] + "x" + rc[1] + ": " + hits + " reachable lookups, all hit");
        }
    }

    @TestMain.Slow
    static void testResolveRandomEntries() {
        Random rnd = new Random(5);
        for (int[] rc : new int[][] { { 3, 4 }, { 4, 3 } }) {
            Board b = new Board(rc[0], rc[1]);
            Solver s = new Solver(b);
            String[] data = OpeningBook.data(rc[0], rc[1]);
            for (int i = 0; i < 10; i++) {
                String[] p = data[rnd.nextInt(data.length)].split(":");
                long key = Long.parseUnsignedLong(p[0], 16);
                int move = Integer.parseInt(p[1]), value = Integer.parseInt(p[2]);
                eq(value, s.solve(key), "value of entry " + p[0]);
                eq(value, s.moveValue(key, move), "book move is optimal in " + p[0]);
            }
        }
    }

    @TestMain.Slow
    static void testRebuildMatchesCommittedData() {
        for (int[] rc : new int[][] { { 3, 4 }, { 4, 3 } }) {
            StringBuilder committed = new StringBuilder();
            for (String line : OpeningBook.data(rc[0], rc[1])) committed.append("        \"").append(line).append("\",\n");
            eq(committed.toString(), BookBuilder.entries(rc[0], rc[1]), "rebuilt " + rc[0] + "x" + rc[1] + " table");
        }
    }
}
