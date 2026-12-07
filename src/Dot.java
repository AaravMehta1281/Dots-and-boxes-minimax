import java.awt.Color;
import java.awt.Graphics;

/** A grid point: its grid position and pixel centre. Adjacency comes from Board, never from pixels. */
public class Dot {
    static final int CLICK_RADIUS = 10;
    static final int SIZE = 10;

    final int row, col; // grid
    final int x, y;     // pixel centre
    Color color = Color.BLACK;

    public Dot(int row, int col, int x, int y) {
        this.row = row;
        this.col = col;
        this.x = x;
        this.y = y;
    }

    public boolean isClicked(int mouseX, int mouseY) {
        int dx = mouseX - x, dy = mouseY - y;
        return dx * dx + dy * dy <= CLICK_RADIUS * CLICK_RADIUS;
    }

    public void draw(Graphics g) {
        g.setColor(color);
        g.fillOval(x - SIZE / 2, y - SIZE / 2, SIZE, SIZE);
    }
}
