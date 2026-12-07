import javax.swing.JFrame;

/** Top-level window. Hosts one GamePanel and can start a new game in place. */
public class DotsAndBoxes extends JFrame {
    private GamePanel panel;

    public DotsAndBoxes(Driver.Setup setup) {
        setTitle("Dots and Boxes");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        startGame(setup);
        setLocationRelativeTo(null);
    }

    private void startGame(Driver.Setup setup) {
        panel = new GamePanel(this, setup.boxRows(), setup.boxCols(), setup.aiStarts());
        add(panel);
        pack();
        panel.start();
    }

    /** Ends the current game, asks for a new setup, and starts it in this window (or closes it). */
    void restart() {
        panel.dispose();
        remove(panel);
        Driver.Setup setup = Driver.askSetup(this);
        if (setup == null) {
            dispose();
            return;
        }
        startGame(setup);
        revalidate();
        repaint();
    }
}
