import java.awt.Color;
import java.awt.Graphics;

public class Dot {
    int x, y, radius, size=10;
    Color c = Color.black;

    public Dot(int x, int y, int r) {
        this.x = x;
        this.y = y;
        this.radius = r;
    }
    
    public boolean isClicked(int mouseX, int mouseY) {
        int dx = mouseX - x;
        int dy = mouseY - y;
        return dx * dx + dy * dy <= radius * radius; //just checks if its touching
    }
    
    public boolean canMakeLine(Dot d2) {
    	return ((Math.abs(x-d2.x)==100&&y==d2.y)  || (x==d2.x&&Math.abs(y-d2.y)==100));
    }
    
    public boolean equals(Dot other) {
    	return this.x==other.x && this.y==other.y;
    }
    
    public void draw(Graphics g) {
    	g.setColor(c);
    	g.fillOval(x-size/2, y-size/2, radius, radius);
    }
}
