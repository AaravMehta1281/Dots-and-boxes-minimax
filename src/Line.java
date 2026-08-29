import java.awt.Color;
import java.awt.Graphics;
import java.util.Objects;

class Line {
    int player;
    Dot d1, d2;
    Color c;
    public boolean selected = false;

    
    public Line(Dot d1, Dot d2, int player) {
    	this.d1=d1;
    	this.d2=d2;
    	this.player = player;
    	selected=true;
    }
    
    public boolean equals(Object o) {
        if (!(o instanceof Line)) return false;
        Line l = (Line) o;
        return (d1 == l.d1 && d2 == l.d2) || (d1 == l.d2 && d2 == l.d1);
    }

    public int hashCode() {
        return d1.hashCode() + d2.hashCode();
    }
    
    public void draw(Graphics g) {
    	// Colour by owner. A committed line always has a player (1 = human, 2 = AI),
    	// so drive the colour off that and only fall back to an explicit `c`.
    	// Previously this was just `g.setColor(c)`, and a line whose `c` was never
    	// set passed null to setColor - which is a silent no-op, so the line
    	// inherited whatever colour was last used (black, from the dots). That's
    	// the bug where the AI's first line rendered black.
    	if (player == 1) {
    		g.setColor(Color.BLUE);
    	} else if (player == 2) {
    		g.setColor(Color.RED);
    	} else {
    		g.setColor(c != null ? c : Color.GRAY);
    	}
    	g.drawLine(d1.x, d1.y, d2.x, d2.y);
    }
    
    /*

    public Line(int x1, int y1, int x2, int y2, int player) {
        if (x1 < x2 || (x1 == x2 && y1 < y2)) {
            this.x1 = x1; this.y1 = y1;
            this.x2 = x2; this.y2 = y2;
        } else {
            this.x1 = x2; this.y1 = y2;
            this.x2 = x1; this.y2 = y1;
        }
        this.player = player;
    }

    public boolean equals(Object o) {
        if (!(o instanceof Line)) return false;
        Line other = (Line) o;
        return x1 == other.x1 && y1 == other.y1 && x2 == other.x2 && y2 == other.y2;
    }

    public int hashCode() {
        return Objects.hash(x1, y1, x2, y2);
    }
    */
    
}