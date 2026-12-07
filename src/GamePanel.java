import engine.AiPlayer;
import engine.Board;
import engine.Decision;
import engine.GameState;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * View, input and AI threading. All game logic lives in engine.GameState and all AI logic in
 * engine.AiPlayer. Every field here is read and written on the Swing thread only; the AI
 * search runs on AI_EXECUTOR and hands its decision back with invokeLater.
 */
class GamePanel extends JPanel {
    static final int SPACING = 100, MARGIN = 50, HEADER = 70, MIN_WIDTH = 480;
    static final int MIN_AI_DELAY_MS = 350, CAPTURE_DELAY_MS = 250;

    static final Color HUMAN_LINE = Color.BLUE, AI_LINE = Color.RED;
    static final Color HUMAN_BOX = new Color(173, 216, 230), AI_BOX = new Color(255, 182, 193);

    /** One app-wide AI thread, so two searches never share a transposition table at once. */
    private static final ExecutorService AI_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "dab-ai");
        t.setDaemon(true);
        return t;
    });

    /**
     * AiPlayer for the current board size; its table survives replays. Touched only on the AI
     * thread. Replaced (and the old table freed) when the board size changes.
     */
    private static AiPlayer cachedAi;

    private final DotsAndBoxes frame;
    private final Board board;
    private final GameState state;
    private final Dot[][] dots;
    private final boolean aiStarts;

    private boolean aiThinking;
    private volatile int gameId;
    private Dot selected;
    private String status = "Draw a line by clicking two adjacent dots.";

    GamePanel(DotsAndBoxes frame, int boxRows, int boxCols, boolean aiStarts) {
        this.frame = frame;
        this.board = new Board(boxRows, boxCols);
        this.aiStarts = aiStarts;
        this.state = new GameState(board, aiStarts ? GameState.AI : GameState.HUMAN);
        setBackground(Color.WHITE);

        int width = Math.max(MIN_WIDTH, 2 * MARGIN + boxCols * SPACING);
        int height = HEADER + 2 * MARGIN + boxRows * SPACING;
        setPreferredSize(new Dimension(width, height));
        int originX = (width - boxCols * SPACING) / 2, originY = HEADER + MARGIN;
        dots = new Dot[boxRows + 1][boxCols + 1];
        for (int r = 0; r <= boxRows; r++)
            for (int c = 0; c <= boxCols; c++)
                dots[r][c] = new Dot(r, c, originX + c * SPACING, originY + r * SPACING);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) { handleClick(e.getX(), e.getY()); }
        });
    }

    /** Called once the panel is in the frame. */
    void start() {
        if (aiStarts) startAiTurn();
    }

    /** Ends this game: any AI work or pending timer for it is ignored from now on. */
    void dispose() { gameId++; }

    // ------------------------------------------------------------------ input

    private void handleClick(int mx, int my) {
        if (state.current() != GameState.HUMAN || aiThinking || state.isOver()) return;
        Dot hit = null;
        for (Dot[] row : dots)
            for (Dot d : row)
                if (d.isClicked(mx, my)) hit = d;
        if (hit == null) return;

        if (selected == null) { // first dot
            selected = hit;
            hit.color = Color.RED;
        } else if (hit == selected) { // same dot again: cancel
            clearSelection();
        } else {
            int edge = board.edgeBetweenDots(selected.row, selected.col, hit.row, hit.col);
            clearSelection();
            if (edge >= 0 && !state.isDrawn(edge)) humanMove(edge);
        }
        repaint();
    }

    private void clearSelection() {
        if (selected != null) selected.color = Color.BLACK;
        selected = null;
    }

    private void humanMove(int edge) {
        state.play(edge, GameState.HUMAN);
        repaint();
        if (state.isOver()) showGameOver();
        else if (state.current() == GameState.AI) startAiTurn();
    }

    // ------------------------------------------------------------------ AI turn

    private void startAiTurn() {
        if (state.current() != GameState.AI || state.isOver()) return;
        aiThinking = true;
        repaint();
        final long snapshot = state.edges();
        final int id = gameId;
        final int R = board.R, C = board.C;
        AI_EXECUTOR.submit(() -> {
            try {
                if (cachedAi == null || cachedAi.board.R != R || cachedAi.board.C != C) {
                    cachedAi = null; // free the old table before allocating the new one
                    cachedAi = new AiPlayer(new Board(R, C));
                }
                Decision d = cachedAi.decide(snapshot, () -> id != gameId);
                SwingUtilities.invokeLater(() -> applyAi(id, snapshot, d));
            } catch (Throwable t) {
                t.printStackTrace();
                SwingUtilities.invokeLater(() -> aiFailed(id, t));
            }
        });
    }

    private void applyAi(int id, long snapshot, Decision d) {
        if (id != gameId || state.edges() != snapshot) return;
        if (d.millis() < MIN_AI_DELAY_MS) {
            later((int) (MIN_AI_DELAY_MS - d.millis()), id, () -> commitAi(snapshot, d));
        } else {
            commitAi(snapshot, d);
        }
    }

    private void commitAi(long snapshot, Decision d) {
        if (state.edges() != snapshot) return;
        updateStatus(d); // uses the margin from before the move
        boolean again = state.play(d.edge(), GameState.AI);
        aiThinking = false;
        repaint();
        if (state.isOver()) showGameOver();
        else if (again) later(CAPTURE_DELAY_MS, gameId, this::startAiTurn);
    }

    private void updateStatus(Decision d) {
        if (d.source() == Decision.Source.FALLBACK) {
            status = "AI: unproven move (time cap hit)";
            return;
        }
        if (d.value() == null) return; // FORCED: keep the previous message
        int g = state.margin(GameState.AI) + d.value();
        if (g > 0) status = "With best play from here, AI wins by " + g;
        else if (g == 0) status = "With best play from here, it's a draw";
        else status = "With best play from here, you win by " + (-g);
        if (d.source() == Decision.Source.BOOK) status += " (opening table)";
    }

    private void aiFailed(int id, Throwable t) {
        if (id != gameId) return;
        aiThinking = false;
        status = "AI error: " + t;
        repaint();
        JOptionPane.showMessageDialog(this, "The AI hit an error:\n" + t, "AI error", JOptionPane.ERROR_MESSAGE);
    }

    /** Runs action on the Swing thread after delayMs, unless this game has ended by then. */
    private void later(int delayMs, int id, Runnable action) {
        Timer t = new Timer(Math.max(1, delayMs), e -> {
            if (id == gameId) action.run();
        });
        t.setRepeats(false);
        t.start();
    }

    // ------------------------------------------------------------------ game over

    private String resultText() {
        int you = state.score(GameState.HUMAN), ai = state.score(GameState.AI);
        if (you > ai) return "You win " + you + "–" + ai;
        if (ai > you) return "AI wins " + ai + "–" + you;
        return "Draw " + you + "–" + ai;
    }

    private void showGameOver() {
        repaint();
        final int id = gameId;
        SwingUtilities.invokeLater(() -> { // let the final board paint first
            if (id != gameId) return;
            int choice = JOptionPane.showConfirmDialog(this, resultText() + "\n\nPlay again?", "Game over",
                    JOptionPane.YES_NO_OPTION);
            if (choice == JOptionPane.YES_OPTION) frame.restart();
            else frame.dispose();
        });
    }

    // ------------------------------------------------------------------ rendering

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // completed boxes
        for (int r = 0; r < board.R; r++)
            for (int c = 0; c < board.C; c++) {
                int owner = state.boxOwner(r * board.C + c);
                if (owner == 0) continue;
                g.setColor(owner == GameState.HUMAN ? HUMAN_BOX : AI_BOX);
                Dot tl = dots[r][c];
                g.fillRect(tl.x, tl.y, SPACING, SPACING);
            }

        // drawn edges
        g.setStroke(new BasicStroke(3));
        for (int e = 0; e < board.E; e++) {
            if (!state.isDrawn(e)) continue;
            int[] p = board.dotsOf(e);
            Dot a = dots[p[0]][p[1]], b = dots[p[2]][p[3]];
            g.setColor(state.edgeOwner(e) == GameState.AI ? AI_LINE : HUMAN_LINE);
            g.drawLine(a.x, a.y, b.x, b.y);
        }

        for (Dot[] row : dots)
            for (Dot d : row) d.draw(g);

        // header: scores left/right, turn or result centred, status line below
        int w = getWidth();
        g.setFont(new Font("Arial", Font.BOLD, 18));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Color.BLACK);
        g.drawString("You (Blue): " + state.score(GameState.HUMAN), 20, 30);
        String aiScore = "AI (Red): " + state.score(GameState.AI);
        g.drawString(aiScore, w - 20 - fm.stringWidth(aiScore), 30);

        String turn;
        if (state.isOver()) {
            turn = resultText();
            g.setColor(Color.BLACK);
        } else if (aiThinking || state.current() == GameState.AI) {
            turn = "AI is thinking…";
            g.setColor(AI_LINE);
        } else {
            turn = "Your turn";
            g.setColor(HUMAN_LINE);
        }
        g.drawString(turn, (w - fm.stringWidth(turn)) / 2, 30);

        g.setFont(new Font("Arial", Font.PLAIN, 14));
        fm = g.getFontMetrics();
        g.setColor(Color.DARK_GRAY);
        g.drawString(status, (w - fm.stringWidth(status)) / 2, 56);
    }
}
