import java.awt.Color;
import java.awt.Graphics;
import java.util.ArrayList;

class Box {
    int owner = 0;
    Dot[] boxDots = new Dot[4];
    ArrayList<Line> boxLines = new ArrayList<>();
    boolean isComplete = false;
    Color c;

    
    public Box(Dot d1, Dot d2, Dot d3, Dot d4) {
		super();
		boxDots[0] = d1; boxDots[1] = d2; boxDots[2] = d3; boxDots[3]=d4;
	}
    
    public boolean addLine(Line l) {

    	for(Dot d1: boxDots) {
    		if(l.d1.equals(d1)) {
    			for(Dot d2: boxDots) {
    				if(l.d2.equals(d2)) {
    					if (!boxLines.contains(l)) {
    						boxLines.add(l);
    					}
    					return true;
    				}
    			}
    		}
    	}
    	return false;
    }

    // Geometric check ONLY: is this line one of my 4 border edges? Doesn't care
    // whether it's actually been drawn yet - that's what containsLine is for.
    public boolean isBorderOf(Line line) {
    	boolean hasD1 = false, hasD2 = false;
    	for (Dot d : boxDots) {
    		if (line.d1.equals(d)) hasD1 = true;
    		if (line.d2.equals(d)) hasD2 = true;
    	}
    	return hasD1 && hasD2;
    }

    // The 4 possible border lines for this box, built from its own corners so
    // callers never have to reconstruct them by hand from coordinates.
    public Line[] borderLines() {
    	return new Line[] {
    		new Line(boxDots[0], boxDots[1], 0), // top
    		new Line(boxDots[1], boxDots[2], 0), // right
    		new Line(boxDots[2], boxDots[3], 0), // bottom
    		new Line(boxDots[3], boxDots[0], 0)  // left
    	};
    }

    // "Have I already recorded this line as drawn?" - different question from isBorderOf.
    public boolean containsLine(Line line) {
        return boxLines.contains(line);
    }

    public void addLine(Line line, int player) {
        if (!boxLines.contains(line)) {
        	boxLines.add(line);
            if (boxLines.size() == 4) {
                this.owner = player;
            }
        }
    }

    public void removeLine(Line line) {
    	boxLines.remove(line);
        if (boxLines.size() < 4) {
            this.owner = 0;
        }
    }
    

}