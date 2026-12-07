package engine;

/**
 * ASCII positions. rows.length = 2R+1; width = 2C+1 (taken from the longest row; shorter rows
 * are padded with spaces). Dot row 2r: '-' at 2c+1 means H(r,c) drawn. Box row 2r+1: '|' at 2c
 * means V(r,c) drawn. Anything else is ignored.
 */
final class Pos {
    record Parsed(Board board, long S) {}

    static Parsed parse(String... rows) {
        if (rows.length < 3 || rows.length % 2 == 0) throw new IllegalArgumentException("need 2R+1 rows");
        int width = 0;
        for (String r : rows) width = Math.max(width, r.length());
        if (width < 3 || width % 2 == 0) throw new IllegalArgumentException("width must be 2C+1, got " + width);
        int R = (rows.length - 1) / 2, C = (width - 1) / 2;
        Board b = new Board(R, C);
        long S = 0;
        for (int i = 0; i < rows.length; i++) {
            String row = rows[i];
            if (i % 2 == 0) {
                int r = i / 2;
                for (int c = 0; c < C; c++)
                    if (at(row, 2 * c + 1) == '-') S |= 1L << b.H(r, c);
            } else {
                int r = i / 2;
                for (int c = 0; c <= C; c++)
                    if (at(row, 2 * c) == '|') S |= 1L << b.V(r, c);
            }
        }
        return new Parsed(b, S);
    }

    private static char at(String s, int i) { return i < s.length() ? s.charAt(i) : ' '; }

    static String render(Board b, long S) {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r <= b.R; r++) {
            for (int c = 0; c < b.C; c++) sb.append('+').append((S >> b.H(r, c) & 1) != 0 ? '-' : ' ');
            sb.append("+\n");
            if (r == b.R) break;
            for (int c = 0; c <= b.C; c++) {
                sb.append((S >> b.V(r, c) & 1) != 0 ? '|' : ' ');
                if (c < b.C) sb.append(' ');
            }
            sb.append('\n');
        }
        return sb.toString();
    }
}
