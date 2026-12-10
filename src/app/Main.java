/* FILE PURPOSE: APPLICATION | Launch the Swing window and game lifecycle.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.Dimension;
import java.awt.GraphicsDevice;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.ExecutionException;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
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
        frame.setResizable(true);
        frame.setContentPane(startup);
        frame.pack();
        frame.setLocationRelativeTo(null);

        SwingWorker<GamePanel, Void> worker = new SwingWorker<>() {
            @Override protected GamePanel doInBackground() throws Exception {
                var save = JourneySave.defaultPath();
                AudioSettings audio = AudioSettings.load(save.resolveSibling("audio.properties"));
                audio.applyEffects();
                GameSfx.start();
                TitleAnimation intro = TitleAnimation.load(TitleAnimation.INTRO_ARCHIVE);
                SwingUtilities.invokeLater(() -> {
                    if (frame.isDisplayable()) {
                        startup.play(intro);
                        if(intro!=null)GameSfx.play("startup_intro");
                    }
                });
                if (isCancelled()) return null;
                    TitleAnimation menu = TitleAnimation.load(TitleAnimation.MENU_ARCHIVE);
                if (isCancelled()) return null;
                // Prepare the game panel before attaching it to the visible window.
                return new GamePanel(menu, save, audio);
            }
        };

        Timer timer = new Timer(33, null);
        WindowAdapter startupListener = new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                timer.stop();
                worker.cancel(true);
                GameSfx.stop();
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
                    @Override public void windowClosing(WindowEvent event) {
                        panel.stop();
                    }
                });
                frame.setContentPane(panel);
                installFullscreen(frame,panel);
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

    private static void installFullscreen(JFrame frame, GamePanel panel) {
        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("F11"), "fullscreen");
        panel.getActionMap().put("fullscreen", new AbstractAction() {
            private Rectangle previousBounds;
            private int previousState;
            private GraphicsDevice fullscreenDevice;

            @Override public void actionPerformed(ActionEvent event) {
                if (fullscreenDevice == null) {
                    fullscreenDevice = frame.getGraphicsConfiguration().getDevice();
                    previousBounds = frame.getBounds();
                    previousState = frame.getExtendedState();
                    frame.dispose();
                    frame.setUndecorated(true);
                    frame.setExtendedState(JFrame.NORMAL);
                    frame.setBounds(fullscreenDevice.getDefaultConfiguration().getBounds());
                    frame.setVisible(true);
                    fullscreenDevice.setFullScreenWindow(frame);
                } else {
                    if (fullscreenDevice.getFullScreenWindow() == frame) fullscreenDevice.setFullScreenWindow(null);
                    fullscreenDevice = null;
                    frame.dispose();
                    frame.setUndecorated(false);
                    frame.setBounds(previousBounds);
                    frame.setExtendedState(previousState);
                    frame.setVisible(true);
                }
                panel.requestFocusInWindow();
            }
        });
    }

    private static void showStartupError(JFrame frame, Throwable error) {
        error.printStackTrace();
        JOptionPane.showMessageDialog(frame, error.getMessage(), "Could not start Agyu", JOptionPane.ERROR_MESSAGE);
        frame.dispose();
    }
}
