package com.bentzn.commandline.audioclipper;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.lang.reflect.Field;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;

import javax.sound.sampled.LineUnavailableException;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.JTextComponent;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.UIScale;

/**
 * Clips an MP3 or MP4 file to length on both ends. File &gt; Open loads the
 * file, the track and the Start and Stop fields set Start and Stop, the
 * transport buttons and the Current time field play, pause, stop and move
 * the current time between them, and File &gt; Save clip as
 * writes the part between Start and Stop as MP3. An optional command line
 * argument names the file to open.
 *
 * @author Claude/bentzn
 */
public final class AudioClipperGUI extends JFrame {

    private static final long serialVersionUID = 1L;

    private static final String APP_NAME = "AudioClipper";

    /** How often the play position is redrawn, in ms. */
    private static final int MS_PLAYHEAD = 30;

    /** How far Back and Forward step, in frames: 1 s. */
    private static final long FRAMES_STEP = Pcm.RATE;

    /** Back and Forward held down: first repeat after this many ms, then one every MS_REPEAT. */
    private static final int MS_REPEAT_FIRST = 400;
    private static final int MS_REPEAT = 150;

    private enum State { STOPPED, PLAYING, PAUSED }

    private final TrackPanel track = new TrackPanel(this::onSelectionChanged);
    private final JButton btnPlay = transportButton(TransportIcon.Kind.PLAY, "Play (Space)");
    private final JButton btnPause = transportButton(TransportIcon.Kind.PAUSE, "Pause (Space)");
    private final JButton btnStop = transportButton(TransportIcon.Kind.STOP, "Stop");
    private final JButton btnBack = transportButton(TransportIcon.Kind.BACK, "Back 1 s (Left), hold to repeat");
    private final JButton btnForward = transportButton(TransportIcon.Kind.FORWARD,
            "Forward 1 s (Right), hold to repeat");
    private final TimeField fldStart = new TimeField(this::onStartTyped);
    private final TimeField fldStop = new TimeField(this::onStopTyped);
    private final TimeField fldCurrent = new TimeField(this::onCurrentTyped);
    private final JLabel lblLength = new JLabel();
    private final JLabel lblStatus = new JLabel("Stopped.");
    private final JMenuItem itemSave = new JMenuItem("Save clip as...");
    private final Timer timerPlayhead = new Timer(MS_PLAYHEAD, evt -> updatePlayhead());

    private File fileCurrent;
    private transient Pcm pcmCurrent;
    private transient Player player;
    private State state = State.STOPPED;
    private long framePaused;
    private long frameStopLast;


    public static void main(String[] args) {
        FlatLightLaf.setup();
        SwingUtilities.invokeLater(() -> {
            AudioClipperGUI gui = new AudioClipperGUI();
            gui.setVisible(true);
            if (args.length > 0)
                gui.open(new File(args[0]).getAbsoluteFile());
        });
    }


    public AudioClipperGUI() {
        super(APP_NAME);

        setIcon();
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JMenuItem itemOpen = new JMenuItem("Open...");
        itemOpen.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O,
                Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        itemOpen.addActionListener(evt -> chooseFile());

        itemSave.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S,
                Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        itemSave.addActionListener(evt -> saveClip());

        JMenuItem itemExit = new JMenuItem("Exit");
        itemExit.addActionListener(evt -> dispose());

        JMenu menuFile = new JMenu("File");
        menuFile.setMnemonic(KeyEvent.VK_F);
        menuFile.add(itemOpen);
        menuFile.add(itemSave);
        menuFile.addSeparator();
        menuFile.add(itemExit);

        JMenuBar barMenu = new JMenuBar();
        barMenu.add(menuFile);
        setJMenuBar(barMenu);

        btnPlay.addActionListener(evt -> play());
        btnPause.addActionListener(evt -> pause());
        btnStop.addActionListener(evt -> stopPlaying());
        repeatWhileHeld(btnBack, () -> step(-1));
        repeatWhileHeld(btnForward, () -> step(1));

        JPanel pnlTransport = new JPanel(new FlowLayout(FlowLayout.LEFT, UIScale.scale(6), UIScale.scale(6)));
        pnlTransport.add(btnPlay);
        pnlTransport.add(btnPause);
        pnlTransport.add(btnStop);
        pnlTransport.add(btnBack);
        pnlTransport.add(btnForward);

        JPanel pnlTrack = new JPanel(new BorderLayout());
        pnlTrack.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(6), 0, UIScale.scale(6)));
        pnlTrack.add(track, BorderLayout.CENTER);

        fldStart.setToolTipText("Start as h:mm:ss.mmm; Enter to apply");
        fldStop.setToolTipText("Stop as h:mm:ss.mmm; Enter to apply");
        fldCurrent.setToolTipText("Current time as h:mm:ss.mmm, between Start and Stop; Enter to apply");

        JPanel pnlTimes = new JPanel(new FlowLayout(FlowLayout.LEFT, UIScale.scale(8), UIScale.scale(4)));
        pnlTimes.add(new JLabel("Start"));
        pnlTimes.add(fldStart);
        pnlTimes.add(new JLabel("Current time"));
        pnlTimes.add(fldCurrent);
        pnlTimes.add(new JLabel("Stop"));
        pnlTimes.add(fldStop);
        pnlTimes.add(new JLabel("Length"));
        pnlTimes.add(lblLength);

        JPanel pnlSouth = new JPanel(new BorderLayout());
        pnlSouth.add(pnlTimes, BorderLayout.NORTH);
        lblStatus.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(2), UIScale.scale(6),
                UIScale.scale(4), UIScale.scale(6)));
        pnlSouth.add(lblStatus, BorderLayout.SOUTH);

        add(pnlTransport, BorderLayout.NORTH);
        add(pnlTrack, BorderLayout.CENTER);
        add(pnlSouth, BorderLayout.SOUTH);

        bindKey(KeyEvent.VK_SPACE, "playOrPause", () -> {
            if (state == State.PLAYING)
                pause();
            else
                play();
        });
        bindKey(KeyEvent.VK_LEFT, "back", () -> step(-1));
        bindKey(KeyEvent.VK_RIGHT, "forward", () -> step(1));

        updateControls();
        onSelectionChanged();

        pack();
        setLocationRelativeTo(null);
    }


    /**
     * Sets the window icon, and the WM_CLASS the desktop entry's
     * StartupWMClass matches, so that the desktop shows the window under the
     * installed entry. Setting WM_CLASS needs the jar manifest's Add-Opens
     * of java.desktop/sun.awt.X11; without it the window still works.
     */
    private void setIcon() {
        setIconImages(AppIcon.images());

        try {
            Toolkit toolkit = Toolkit.getDefaultToolkit();
            Field fldClass = toolkit.getClass().getDeclaredField("awtAppClassName");
            fldClass.setAccessible(true);
            fldClass.set(toolkit, APP_NAME);
        }
        catch (Exception ex) {
            System.out.println("Cannot set WM_CLASS: " + ex.getMessage() + "; the window keeps the default class");
        }
    }


    /**
     * @return an icon button that never takes the focus, so that the keys
     *         bound to the window keep working after a click
     */
    private static JButton transportButton(TransportIcon.Kind kind, String tip) {
        JButton btn = new JButton(new TransportIcon(kind));
        btn.setToolTipText(tip);
        btn.setFocusable(false);
        return btn;
    }


    /**
     * Runs the action when the button is pressed, and again every
     * {@link #MS_REPEAT} ms while it is held down.
     */
    private static void repeatWhileHeld(JButton btn, Runnable act) {
        Timer timerRepeat = new Timer(MS_REPEAT, evt -> act.run());
        timerRepeat.setInitialDelay(MS_REPEAT_FIRST);
        btn.getModel().addChangeListener(evt -> {
            ButtonModel model = btn.getModel();
            boolean isHeld = model.isPressed() && model.isArmed() && model.isEnabled();
            if (isHeld && !timerRepeat.isRunning()) {
                act.run();
                timerRepeat.start();
            }
            else if (!isHeld && timerRepeat.isRunning())
                timerRepeat.stop();
        });
    }


    /**
     * Binds a key to the window. The key is left alone while a text field
     * has the focus, so that Space and the arrows edit the Start and Stop
     * fields there.
     */
    private void bindKey(int keyCode, String name, Runnable act) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(keyCode, 0), name);
        getRootPane().getActionMap().put(name, new AbstractAction() {

            private static final long serialVersionUID = 1L;


            @Override
            public void actionPerformed(ActionEvent evt) {
                Component compFocus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                if (!(compFocus instanceof JTextComponent))
                    act.run();
            }
        });
    }


    private void chooseFile() {
        JFileChooser chooser = new JFileChooser(fileCurrent == null ? null : fileCurrent.getParentFile());
        chooser.setFileFilter(new FileNameExtensionFilter("MP3 and MP4", "mp3", "mp4"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
            open(chooser.getSelectedFile());
    }


    /**
     * Decodes the file with ffmpeg on a thread of its own and shows it when
     * done. The file shown so far stays until the new one is decoded.
     */
    private void open(File file) {
        stopPlaying();
        setBusy(true, "Loading " + file.getName() + " ...");
        Thread thrLoad = new Thread(() -> {
            Pcm pcm = null;
            Peaks peaks = null;
            String error = null;
            try {
                pcm = Ffmpeg.decode(file);
                if (pcm.frames() == 0)
                    error = "No audio decoded from " + file;
                else
                    peaks = new Peaks(pcm);
            }
            catch (IOException | RuntimeException | OutOfMemoryError ex) {
                error = String.valueOf(ex.getMessage());
            }

            Pcm pcmLoaded = pcm;
            Peaks peaksLoaded = peaks;
            String message = error;
            SwingUtilities.invokeLater(() -> {
                setBusy(false, "Stopped.");
                if (message != null) {
                    System.out.println("Cannot open " + file + ": " + message + "; the previous file stays");
                    JOptionPane.showMessageDialog(this, "Cannot open " + file + "\n" + message, APP_NAME,
                            JOptionPane.ERROR_MESSAGE);
                    return;
                }

                fileCurrent = file;
                pcmCurrent = pcmLoaded;
                player = new Player(pcmLoaded);
                track.setPeaks(peaksLoaded);
                setTitle(file.getName() + " - " + APP_NAME);
                updateControls();
            });
        }, "load");
        thrLoad.setDaemon(true);
        thrLoad.start();
    }


    /**
     * Plays from the current time when paused before Stop, otherwise from
     * Start. Does nothing while playing.
     */
    private void play() {
        if (player == null || state == State.PLAYING)
            return;

        boolean isResume = state == State.PAUSED && framePaused < track.frameStop();
        playFrom(isResume ? framePaused : track.frameStart());
    }


    /**
     * Plays from a frame up to Stop. From Stop itself there is nothing to
     * play, so playback pauses there.
     */
    private void playFrom(long frameFirst) {
        long frameEnd = track.frameStop();
        if (frameFirst >= frameEnd) {
            if (player != null)
                player.stop();
            pauseAt(frameEnd);
            return;
        }

        try {
            player.play(frameFirst, frameEnd, () -> SwingUtilities.invokeLater(this::onPlayEnded));
        }
        catch (LineUnavailableException | IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, "Cannot open the audio output\n" + ex.getMessage(), APP_NAME,
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        state = State.PLAYING;
        frameStopLast = frameEnd;
        track.setPlayhead(frameFirst);
        fldCurrent.setFrame(frameFirst);
        timerPlayhead.start();
        lblStatus.setText("Playing.");
    }


    /**
     * Stops playing and keeps the position, so that Play goes on from
     * there.
     */
    private void pause() {
        if (state != State.PLAYING)
            return;

        long frame = player.positionFrame();
        player.stop();
        pauseAt(frame >= 0 ? frame : track.frameStart());
    }


    private void pauseAt(long frame) {
        state = State.PAUSED;
        framePaused = frame;
        timerPlayhead.stop();
        track.setPlayhead(frame);
        fldCurrent.setFrame(frame);
        lblStatus.setText("Paused at " + Pcm.time(frame) + ".");
    }


    /**
     * Stops playing and forgets the position; Play starts at Start again.
     */
    private void stopPlaying() {
        if (player != null)
            player.stop();
        onPlayEnded();
    }


    private void onPlayEnded() {
        state = State.STOPPED;
        timerPlayhead.stop();
        track.setPlayhead(-1);
        fldCurrent.setFrame(track.frameStart());
        lblStatus.setText("Stopped.");
    }


    /**
     * Moves the current time one step back or forward, within Start and
     * Stop: while playing, playback goes on from there; otherwise playback
     * is paused there.
     *
     * @param direction -1 for back, 1 for forward
     */
    private void step(int direction) {
        if (pcmCurrent == null)
            return;

        long frameBase = track.frameStart();
        if (state == State.PLAYING) {
            long frame = player.positionFrame();
            if (frame >= 0)
                frameBase = frame;
        }
        else if (state == State.PAUSED)
            frameBase = framePaused;

        moveCurrent(frameBase + direction * FRAMES_STEP);
    }


    /**
     * Puts the current time at a frame, kept within Start and Stop: while
     * playing, playback goes on from there; otherwise playback is paused
     * there.
     */
    private void moveCurrent(long frame) {
        long frameNew = Math.max(track.frameStart(), Math.min(track.frameStop(), frame));
        if (state == State.PLAYING)
            playFrom(frameNew);
        else
            pauseAt(frameNew);
    }


    private void updatePlayhead() {
        if (player == null || state != State.PLAYING)
            return;

        long frame = player.positionFrame();
        if (frame < 0)
            return;

        track.setPlayhead(frame);
        // a field being typed in is not overwritten
        if (!fldCurrent.hasFocus())
            fldCurrent.setFrame(frame);
    }


    private void onCurrentTyped(long frame) {
        if (pcmCurrent == null)
            return;

        moveCurrent(frame);
    }


    private void onStartTyped(long frame) {
        track.setSelection(Math.min(frame, track.frameStop()), track.frameStop());
    }


    private void onStopTyped(long frame) {
        track.setSelection(track.frameStart(), Math.max(frame, track.frameStart()));
    }


    /**
     * Asks where to write the clip, then writes it with ffmpeg on a thread
     * of its own. An MP3 is copied as it is; an MP4 is converted to MP3.
     */
    private void saveClip() {
        if (fileCurrent == null)
            return;

        long frameFirst = track.frameStart();
        long frameEnd = track.frameStop();
        if (frameEnd <= frameFirst) {
            JOptionPane.showMessageDialog(this, "Start and Stop are at the same place: nothing to save",
                    APP_NAME, JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser chooser = new JFileChooser(fileCurrent.getParentFile());
        chooser.setFileFilter(new FileNameExtensionFilter("MP3", "mp3"));
        chooser.setSelectedFile(new File(fileCurrent.getParentFile(), baseName(fileCurrent) + "_clip.mp3"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION)
            return;

        File fileChosen = chooser.getSelectedFile();
        if (!fileChosen.getName().toLowerCase(Locale.ROOT).endsWith(".mp3"))
            fileChosen = new File(fileChosen.getPath() + ".mp3");

        if (isSameFile(fileChosen, fileCurrent)) {
            JOptionPane.showMessageDialog(this, "The clip cannot overwrite the file it is cut from.\n"
                    + "Choose another name.", APP_NAME, JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        if (fileChosen.exists()) {
            int answer = JOptionPane.showConfirmDialog(this,
                    fileChosen.getName() + " already exists.\nOverwrite it?", APP_NAME,
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION)
                return;
        }

        File fileIn = fileCurrent;
        File fileOut = fileChosen;
        boolean isCopy = fileIn.getName().toLowerCase(Locale.ROOT).endsWith(".mp3");
        double secStart = Pcm.seconds(frameFirst);
        double secLength = Pcm.seconds(frameEnd - frameFirst);
        String statusBefore = lblStatus.getText();

        setBusy(true, (isCopy ? "Saving " : "Converting and saving ") + fileOut.getName() + " ...");
        Thread thrSave = new Thread(() -> {
            String error = null;
            try {
                Ffmpeg.clip(fileIn, fileOut, secStart, secLength, isCopy);
            }
            catch (IOException | RuntimeException ex) {
                error = String.valueOf(ex.getMessage());
            }

            String message = error;
            SwingUtilities.invokeLater(() -> {
                setBusy(false, state == State.PLAYING ? "Playing." : statusBefore);
                if (message == null)
                    JOptionPane.showMessageDialog(this, "Wrote " + fileOut, APP_NAME,
                            JOptionPane.INFORMATION_MESSAGE);
                else {
                    System.out.println("Cannot write " + fileOut + ": " + message + "; nothing was saved");
                    JOptionPane.showMessageDialog(this, "Cannot write " + fileOut + "\n" + message, APP_NAME,
                            JOptionPane.ERROR_MESSAGE);
                }
            });
        }, "save");
        thrSave.setDaemon(true);
        thrSave.start();
    }


    private static String baseName(File file) {
        String name = file.getName();
        int idxDot = name.lastIndexOf('.');
        return idxDot > 0 ? name.substring(0, idxDot) : name;
    }


    /**
     * @return true when both names lead to the same file: asked of the file
     *         system when the target exists, so that '..', symbolic links
     *         and hard links are seen through; otherwise by the canonical
     *         paths
     */
    private static boolean isSameFile(File fileTarget, File fileSource) {
        try {
            if (fileTarget.exists())
                return Files.isSameFile(fileTarget.toPath(), fileSource.toPath());

            return fileTarget.getCanonicalFile().equals(fileSource.getCanonicalFile());
        }
        catch (IOException ex) {
            System.out.println("Cannot compare " + fileTarget + " with " + fileSource + ": " + ex.getMessage()
                    + "; the absolute paths are compared instead");
            return fileTarget.getAbsoluteFile().equals(fileSource.getAbsoluteFile());
        }
    }


    private void setBusy(boolean isBusy, String status) {
        setCursor(isBusy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
        lblStatus.setText(status);
    }


    private void updateControls() {
        boolean isLoaded = pcmCurrent != null;
        btnPlay.setEnabled(isLoaded);
        btnPause.setEnabled(isLoaded);
        btnStop.setEnabled(isLoaded);
        btnBack.setEnabled(isLoaded);
        btnForward.setEnabled(isLoaded);
        fldStart.setEnabled(isLoaded);
        fldStop.setEnabled(isLoaded);
        fldCurrent.setEnabled(isLoaded);
        itemSave.setEnabled(isLoaded);
    }


    private void onSelectionChanged() {
        long frameStart = track.frameStart();
        long frameStop = track.frameStop();
        fldStart.setFrame(frameStart);
        fldStop.setFrame(frameStop);
        lblLength.setText(Pcm.time(frameStop - frameStart));
        if (state == State.STOPPED)
            fldCurrent.setFrame(frameStart);

        // playback was started up to the old Stop; carry on to the new one
        if (state == State.PLAYING && frameStop != frameStopLast) {
            long frame = player.positionFrame();
            if (frame >= 0)
                playFrom(frame);
        }
    }
}
