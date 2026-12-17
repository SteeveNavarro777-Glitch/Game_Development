/* FILE PURPOSE: APPLICATION | Launch the fullscreen splash, loading screen and title menu.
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

    // [BLOCK: FUNCTION] Reveal the logo before loading, then open the title menu.
    private static void openWindow() {
        StartupScreen startup = new StartupScreen(new Dimension(GamePanel.W, GamePanel.H));
        JFrame frame = new JFrame("Agyu: The Epic Hero of Bukidnon");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setResizable(true);
        frame.setContentPane(startup);
        GraphicsDevice display = frame.getGraphicsConfiguration().getDevice();
        frame.setUndecorated(true);
        frame.setBounds(display.getDefaultConfiguration().getBounds());

        SwingWorker<GamePanel, Void> worker = new SwingWorker<>() {
            @Override protected GamePanel doInBackground() throws Exception {
                var save = JourneySave.defaultPath();
                AudioSettings audio = AudioSettings.load(save.resolveSibling("audio.properties"));
                if (isCancelled()) return null;
                audio.applyEffects();
                GameSfx.start();
                LogoSplash logo = StartupScreen.loadLogo();
                SwingUtilities.invokeLater(() -> {
                    if (frame.isDisplayable()) {
                        startup.prepareLogo(logo, logo == null ? null : GameSfx.startupLogo(System.nanoTime()));
                    }
                });
                if (isCancelled()) return null;
                TitleAnimation intro = TitleAnimation.load(TitleAnimation.INTRO_ARCHIVE);
                SwingUtilities.invokeLater(() -> {
                    if (frame.isDisplayable()) startup.prepareIntro(intro);
                });
                if (isCancelled()) return null;
                TitleAnimation menu = TitleAnimation.load(TitleAnimation.MENU_ARCHIVE);
                if (isCancelled()) return null;
                // Prepare the game panel before attaching it to the visible window.
                return new GamePanel(menu, save, audio);
            }
        };

        Timer timer = new Timer(16, null);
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
            long now = System.nanoTime();
            startup.advance(now);
            startup.repaint();
            if (!worker.isDone()) return;
            try {
                GamePanel panel = worker.get();
                if (!startup.hasFinishedIntro(now)) return;
                timer.stop();
                frame.removeWindowListener(startupListener);
                frame.addWindowListener(new WindowAdapter() {
                    @Override public void windowClosing(WindowEvent event) {
                        panel.stop();
                    }
                });
                frame.setContentPane(panel);
                installDisplayToggle(frame, panel);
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
        display.setFullScreenWindow(frame);
        timer.start();
        worker.execute();
    }

    private static void installDisplayToggle(JFrame frame, GamePanel panel) {
        panel.displayRefreshRate(frame.getGraphicsConfiguration().getDevice().getDisplayMode().getRefreshRate());
        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("released F11"), "fullscreen");
        panel.getActionMap().put("fullscreen", new AbstractAction() {
            private Rectangle windowedBounds;

            @Override public void actionPerformed(ActionEvent event) {
                GraphicsDevice display = frame.getGraphicsConfiguration().getDevice();
                panel.displayRefreshRate(display.getDisplayMode().getRefreshRate());
                panel.changingDisplay();
                if (frame.isUndecorated()) {
                    if (display.getFullScreenWindow() == frame) display.setFullScreenWindow(null);
                    frame.dispose();
                    frame.setUndecorated(false);
                    frame.setExtendedState(JFrame.NORMAL);
                    if (windowedBounds == null) {
                        frame.pack();
                        Rectangle screen = display.getDefaultConfiguration().getBounds();
                        int width = Math.min(frame.getWidth(), screen.width);
                        int height = Math.min(frame.getHeight(), screen.height);
                        frame.setBounds(screen.x + (screen.width - width) / 2,
                                screen.y + (screen.height - height) / 2, width, height);
                    } else {
                        frame.setBounds(windowedBounds);
                    }
                    frame.setVisible(true);
                } else {
                    windowedBounds = frame.getBounds();
                    frame.dispose();
                    frame.setUndecorated(true);
                    frame.setExtendedState(JFrame.NORMAL);
                    frame.setBounds(display.getDefaultConfiguration().getBounds());
                    frame.setVisible(true);
                    display.setFullScreenWindow(frame);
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
