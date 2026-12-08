/* FILE PURPOSE: APPLICATION | Launch the Swing window and game lifecycle.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.ExecutionException;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

public final class Main {
    // [BLOCK: FUNCTION] Main.Main - Prevent instances of this static helper class.
    private Main(){}
    // [BLOCK: FUNCTION] Main.main - Entry point for this application.
    public static void main(String[] args){
        SwingUtilities.invokeLater(Main::openWindow);
    }

    // [BLOCK: FUNCTION] Show the intro while the game loads, then open the title menu.
    private static void openWindow() {
        StartupScreen startup = new StartupScreen(new Dimension(GamePanel.W, GamePanel.H));
        JFrame frame = new JFrame("Agyu: The Epic Hero of Bukidnon");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setResizable(false);
        frame.setContentPane(startup);
        frame.pack();
        frame.setLocationRelativeTo(null);

        SwingWorker<GamePanel, Void> worker = new SwingWorker<>() {
            @Override protected GamePanel doInBackground() throws Exception {
                TitleAnimation intro = TitleAnimation.load(TitleAnimation.INTRO_ARCHIVE);
                SwingUtilities.invokeLater(() -> {
                    if (frame.isDisplayable()) startup.play(intro);
                });
                if (isCancelled()) return null;
                    TitleAnimation menu = TitleAnimation.load(TitleAnimation.MENU_ARCHIVE);
                if (isCancelled()) return null;
                // Prepare the game panel before attaching it to the visible window.
                return new GamePanel(menu);
            }
        };

        Timer timer = new Timer(33, null);
        WindowAdapter startupListener = new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                timer.stop();
                worker.cancel(true);
            }
        };
        frame.addWindowListener(startupListener);
        timer.addActionListener(event -> {
            if (!frame.isDisplayable()) {
                timer.stop();
                return;
            }
            startup.repaint();
            if (!worker.isDone()) return;
            try {
                GamePanel panel = worker.get();
                if (!startup.hasFinishedIntro()) return;
                timer.stop();
                frame.removeWindowListener(startupListener);
                frame.addWindowListener(new WindowAdapter() {
                    @Override public void windowClosed(WindowEvent event) {
                        panel.stop();
                    }
                });
                frame.setContentPane(panel);
                frame.validate();
                panel.requestFocusInWindow();
                panel.start();
            } catch (InterruptedException exception) {
                timer.stop();
                Thread.currentThread().interrupt();
                showStartupError(frame, exception);
            } catch (ExecutionException exception) {
                timer.stop();
                showStartupError(frame, exception.getCause());
            }
        });

        frame.setVisible(true);
        timer.start();
        worker.execute();
    }

    private static void showStartupError(JFrame frame, Throwable error) {
        error.printStackTrace();
        JOptionPane.showMessageDialog(frame, error.getMessage(), "Could not start Agyu", JOptionPane.ERROR_MESSAGE);
        frame.dispose();
    }
}
