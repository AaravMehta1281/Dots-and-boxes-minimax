package engine;

/** Authoritative game model: drawn edges, who drew them, box owners, scores and turn. */
public final class GameState {
    public static final int HUMAN = 1, AI = 2;

    public final Board board;
    long edges;
    final int[] edgeOwner;
    final int[] boxOwner;
    final int[] score = new int[3];
    int current;

    public GameState(Board b, int firstPlayer) {
        if (firstPlayer != HUMAN && firstPlayer != AI) throw new IllegalArgumentException("bad player " + firstPlayer);
        board = b;
        edgeOwner = new int[b.E];
        boxOwner = new int[b.NB];
        current = firstPlayer;
    }

    /**
     * A game starting from an arbitrary position (tests). Pre-drawn edges count as drawn by
     * nobody; boxes already complete are credited to preOwner.
     */
    public static GameState fromPosition(Board b, long S, int toMove, int preOwner) {
        GameState g = new GameState(b, toMove);
        g.edges = S;
        for (int box = 0; box < b.NB; box++)
            if (b.deg(S, box) == 0) {
                g.boxOwner[box] = preOwner;
                g.score[preOwner]++;
            }
        return g;
    }

    /** Draws edge for player. Returns true if it completed a box (same player moves again). */
    public boolean play(int edge, int player) {
        if (isOver()) throw new IllegalStateException("game is over");
        if (player != current) throw new IllegalStateException("not player " + player + "'s turn");
        if (edge < 0 || edge >= board.E) throw new IllegalArgumentException("no such edge " + edge);
        if ((edges >> edge & 1) != 0) throw new IllegalStateException("edge " + board.name(edge) + " already drawn");
        edges |= 1L << edge;
        edgeOwner[edge] = player;
        int completed = 0;
        for (int b : board.boxesOf(edge)) {
            if (b >= 0 && board.deg(edges, b) == 0) {
                boxOwner[b] = player;
                score[player]++;
                completed++;
            }
        }
        if (completed == 0 && !isOver()) current = other(player);
        return completed > 0;
    }

    public static int other(int player) { return player == HUMAN ? AI : HUMAN; }

    public boolean isOver() { return edges == board.ALL; }

    public int margin(int player) { return score[player] - score[other(player)]; }

    public long edges() { return edges; }

    public int current() { return current; }

    public int score(int player) { return score[player]; }

    public int edgeOwner(int e) { return edgeOwner[e]; }

    public int boxOwner(int b) { return boxOwner[b]; }

    public boolean isDrawn(int e) { return (edges >> e & 1) != 0; }
}
