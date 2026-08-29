import javax.swing.*;

public class DotsAndBoxes extends JFrame {
    public DotsAndBoxes(int r, int c, boolean isAIStarting) { //Just the frame that holds everything
        setTitle("Dots and Boxes");
        setSize(900, 950);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        add(new GamePanel(r, c, isAIStarting));
    }
}
