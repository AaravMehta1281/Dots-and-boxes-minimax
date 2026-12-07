import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Component;

public class Driver {
    /** What the pickers chose: board size in boxes, and who moves first. */
    record Setup(int boxRows, int boxCols, boolean aiStarts) {}

    // The 8 supported boards (dot rows x dot cols); every one is solved exactly.
    private static final int[][] BOARDS = { { 3, 3 }, { 3, 4 }, { 4, 3 }, { 3, 5 }, { 5, 3 }, { 4, 4 }, { 4, 5 }, { 5, 4 } };
    private static final int DEFAULT_BOARD = 5; // 4 x 4 dots

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Setup setup = askSetup(null);
            if (setup != null) new DotsAndBoxes(setup).setVisible(true);
        });
    }

    /** Shows the board and first-player pickers. Returns null if the user cancels the board picker. */
    static Setup askSetup(Component parent) {
        String[] labels = new String[BOARDS.length];
        for (int i = 0; i < BOARDS.length; i++) {
            int r = BOARDS[i][0], c = BOARDS[i][1];
            labels[i] = r + " × " + c + " dots (" + (r - 1) + " × " + (c - 1) + " boxes)";
        }
        Object choice = JOptionPane.showInputDialog(parent, "Choose a board:", "Dots and Boxes",
                JOptionPane.QUESTION_MESSAGE, null, labels, labels[DEFAULT_BOARD]);
        if (choice == null) return null;
        int idx = java.util.Arrays.asList(labels).indexOf(choice);

        String[] options = { "Player", "AI" };
        int who = JOptionPane.showOptionDialog(parent, "Who should start?", "Choose Starter",
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
        return new Setup(BOARDS[idx][0] - 1, BOARDS[idx][1] - 1, who == 1);
    }
}
