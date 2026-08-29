import javax.swing.*;

public class Driver {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            int rows = askDimension("rows");
            int cols = askDimension("columns");
            boolean isAIStarting = askWhoStarts();

            new DotsAndBoxes(rows, cols, isAIStarting).setVisible(true);//and were off
        });
    }

    private static int askDimension(String name) {
        Integer[] options = {3, 4, 5, 6, 7, 8};
        Integer choice = (Integer) JOptionPane.showInputDialog(
            null,
            "Select number of " + name + " (3–8):",
            "Board Size - " + name,
            JOptionPane.QUESTION_MESSAGE,
            null,
            options,
            options[0]
        );
        return choice != null ? choice : 3; //sets up the board
    }

    private static boolean askWhoStarts() {
        String[] options = {"Player", "AI"}; //gets the first player
        int choice = JOptionPane.showOptionDialog(
            null,
            "Who should start?",
            "Choose Starter",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            options,
            options[0]
        );
        return choice == 1;
    }
}
