package com.bentzn.commandline.audioclipper;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Locale;

import javax.swing.JComponent;

import com.formdev.flatlaf.util.UIScale;

/**
 * One track: a time ruler above the waveform of both channels combined, a
 * green Start marker, a red Stop marker and, while playing, the play
 * position.
 *
 * Dragging across the waveform selects Start to Stop. Dragging a marker
 * moves it. A click without dragging moves the nearer marker to the click.
 * While the current time is shown (playing or paused), Start cannot pass it
 * to the right and Stop cannot pass it to the left.
 *
 * @author Claude/bentzn
 */
final class TrackPanel extends JComponent {

    private static final long serialVersionUID = 1L;

    private static final Color COLOR_RULER = new Color(0xE8, 0xE8, 0xE8);
    private static final Color COLOR_OUTSIDE = new Color(0xC0, 0xC0, 0xC0);
    private static final Color COLOR_INSIDE = Color.WHITE;
    private static final Color COLOR_WAVE = new Color(0x32, 0x32, 0xC8);
    private static final Color COLOR_CENTRE = new Color(0x80, 0x80, 0x80);
    private static final Color COLOR_START = new Color(0x1E, 0x96, 0x1E);
    private static final Color COLOR_STOP = new Color(0xC8, 0x28, 0x28);
    private static final Color COLOR_PLAYHEAD = Color.BLACK;

    /** Ruler steps in seconds; the smallest one whose labels do not crowd is used. */
    private static final int[] ARR_STEP_SEC = {1, 2, 5, 10, 15, 30, 60, 120, 300, 600, 900, 1800, 3600};

    private enum Drag { NONE, START, STOP, SELECT }

    private transient Peaks peaks;
    private long frameStart;
    private long frameStop;
    private long framePlayhead = -1;
    private final transient Runnable onChange;

    private Drag drag = Drag.NONE;
    private long frameAnchor;
    private int xPress;
    private boolean isDragged;


    /**
     * @param onChange runs on the event dispatch thread whenever Start or
     *                 Stop changes
     */
    TrackPanel(Runnable onChange) {
        this.onChange = onChange;
        setOpaque(true);
        setPreferredSize(new Dimension(UIScale.scale(1200), UIScale.scale(320)));

        MouseAdapter adapter = new MouseAdapter() {

            @Override
            public void mousePressed(MouseEvent evt) {
                onPress(evt.getX());
            }


            @Override
            public void mouseDragged(MouseEvent evt) {
                onDrag(evt.getX());
            }


            @Override
            public void mouseReleased(MouseEvent evt) {
                onRelease(evt.getX());
            }


            @Override
            public void mouseMoved(MouseEvent evt) {
                boolean isOnMarker = markerAt(evt.getX()) != Drag.NONE;
                setCursor(Cursor.getPredefinedCursor(isOnMarker ? Cursor.E_RESIZE_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        };
        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }


    /**
     * Shows new audio with Start at the beginning and Stop at the end.
     *
     * @param peaksNew the peaks of the audio, or null for none
     */
    void setPeaks(Peaks peaksNew) {
        peaks = peaksNew;
        frameStart = 0;
        frameStop = peaksNew == null ? 0 : peaksNew.frames();
        framePlayhead = -1;
        repaint();
        onChange.run();
    }


    /**
     * Sets Start and Stop, kept within the audio and with Start not after
     * Stop.
     *
     * @param frameStartNew the new Start
     * @param frameStopNew  the new Stop
     */
    void setSelection(long frameStartNew, long frameStopNew) {
        if (peaks == null)
            return;

        long frames = peaks.frames();
        long start = Math.max(0, Math.min(frames, frameStartNew));
        long stop = Math.max(start, Math.min(frames, frameStopNew));
        if (framePlayhead >= 0) {
            start = Math.min(start, framePlayhead);
            stop = Math.max(stop, framePlayhead);
        }
        frameStart = start;
        frameStop = stop;
        repaint();
        onChange.run();
    }


    long frameStart() {
        return frameStart;
    }


    long frameStop() {
        return frameStop;
    }


    /**
     * @param frame the current time, or -1 to hide it; while shown, Start
     *              and Stop cannot pass it
     */
    void setPlayhead(long frame) {
        if (frame == framePlayhead)
            return;

        framePlayhead = frame;
        repaint();
    }


    private void onPress(int x) {
        if (peaks == null)
            return;

        xPress = x;
        isDragged = false;
        drag = markerAt(x);
        if (drag == Drag.NONE) {
            drag = Drag.SELECT;
            frameAnchor = frameOf(x);
        }
    }


    private void onDrag(int x) {
        if (drag == Drag.NONE)
            return;

        if (!isDragged && Math.abs(x - xPress) < UIScale.scale(3))
            return;

        isDragged = true;
        long frame = frameOf(x);
        if (drag == Drag.START)
            frameStart = limitStart(frame);
        else if (drag == Drag.STOP)
            frameStop = limitStop(frame);
        else {
            frameStart = Math.min(frameAnchor, frame);
            frameStop = Math.max(frameAnchor, frame);
            if (framePlayhead >= 0) {
                frameStart = Math.min(frameStart, framePlayhead);
                frameStop = Math.max(frameStop, framePlayhead);
            }
        }
        repaint();
        onChange.run();
    }


    private void onRelease(int x) {
        if (drag == Drag.NONE)
            return;

        if (!isDragged) {
            long frame = frameOf(x);
            if (Math.abs(frame - frameStart) <= Math.abs(frame - frameStop))
                frameStart = limitStart(frame);
            else
                frameStop = limitStop(frame);
            repaint();
            onChange.run();
        }
        drag = Drag.NONE;
    }


    /**
     * @return frame as a new Start: not after Stop, nor after the current
     *         time while it is shown
     */
    private long limitStart(long frame) {
        long max = framePlayhead >= 0 ? Math.min(frameStop, framePlayhead) : frameStop;
        return Math.min(frame, max);
    }


    /**
     * @return frame as a new Stop: not before Start, nor before the current
     *         time while it is shown
     */
    private long limitStop(long frame) {
        long min = framePlayhead >= 0 ? Math.max(frameStart, framePlayhead) : frameStart;
        return Math.max(frame, min);
    }


    /**
     * @return the marker within grabbing distance of x; Stop wins when both
     *         are, so that markers on top of each other can be pulled apart
     *         to the right
     */
    private Drag markerAt(int x) {
        if (peaks == null)
            return Drag.NONE;

        int grab = UIScale.scale(6);
        if (Math.abs(x - xOf(frameStop)) <= grab)
            return Drag.STOP;
        if (Math.abs(x - xOf(frameStart)) <= grab)
            return Drag.START;

        return Drag.NONE;
    }


    private int xOf(long frame) {
        long frames = Math.max(1, peaks.frames());
        return (int) Math.round((double) frame * getWidth() / frames);
    }


    private long frameOf(int x) {
        int width = Math.max(1, getWidth());
        int xClamped = Math.max(0, Math.min(width, x));
        return Math.round((double) xClamped * peaks.frames() / width);
    }


    private int heightRuler() {
        return getFontMetrics(getFont()).getHeight() + UIScale.scale(10);
    }


    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();
            int yWave = heightRuler();

            g2.setColor(COLOR_RULER);
            g2.fillRect(0, 0, width, yWave);
            g2.setColor(COLOR_OUTSIDE);
            g2.fillRect(0, yWave, width, height - yWave);

            if (peaks == null || peaks.frames() == 0) {
                paintHint(g2, yWave);
                return;
            }

            paintRuler(g2, yWave);

            int xStart = xOf(frameStart);
            int xStop = xOf(frameStop);
            g2.setColor(COLOR_INSIDE);
            g2.fillRect(xStart, yWave, Math.max(1, xStop - xStart), height - yWave);

            paintWave(g2, yWave, height);
            paintMarker(g2, xStart, yWave, height, COLOR_START);
            paintMarker(g2, xStop, yWave, height, COLOR_STOP);

            if (framePlayhead >= 0) {
                int xPlay = xOf(framePlayhead);
                g2.setColor(COLOR_PLAYHEAD);
                g2.setStroke(new BasicStroke(UIScale.scale(1f)));
                g2.drawLine(xPlay, yWave, xPlay, height);
            }
        }
        finally {
            g2.dispose();
        }
    }


    private void paintHint(Graphics2D g2, int yWave) {
        String text = "File > Open (Ctrl+O) to load an MP3 or MP4 file";
        FontMetrics metrics = g2.getFontMetrics();
        int x = (getWidth() - metrics.stringWidth(text)) / 2;
        int y = yWave + (getHeight() - yWave) / 2;
        g2.setColor(Color.DARK_GRAY);
        g2.drawString(text, x, y);
    }


    private void paintRuler(Graphics2D g2, int yWave) {
        FontMetrics metrics = g2.getFontMetrics();
        double secTotal = Pcm.seconds(peaks.frames());
        double pxPerSec = getWidth() / secTotal;
        int pxMin = metrics.stringWidth("00:00:00") + UIScale.scale(20);

        int stepSec = ARR_STEP_SEC[ARR_STEP_SEC.length - 1];
        for (int step : ARR_STEP_SEC) {
            if (step * pxPerSec >= pxMin) {
                stepSec = step;
                break;
            }
        }

        g2.setColor(Color.DARK_GRAY);
        int lenTick = UIScale.scale(6);
        int yBaseline = yWave - lenTick - UIScale.scale(2);
        for (long sec = 0; sec <= secTotal; sec += stepSec) {
            int x = (int) Math.round(sec * pxPerSec);
            g2.drawLine(x, yWave - lenTick, x, yWave);
            g2.drawString(rulerLabel(sec, secTotal >= 3600), x + UIScale.scale(3), yBaseline);
        }
        g2.drawLine(0, yWave - 1, getWidth(), yWave - 1);
    }


    private static String rulerLabel(long sec, boolean withHours) {
        if (withHours)
            return String.format(Locale.ROOT, "%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60);

        return String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60);
    }


    /**
     * One vertical line per pixel column, from the lowest to the highest
     * combined sample in the frames the column covers.
     */
    private void paintWave(Graphics2D g2, int yWave, int height) {
        int width = getWidth();
        int halfHeight = (height - yWave) / 2;
        int yCentre = yWave + halfHeight;
        long frames = peaks.frames();
        int blocks = peaks.blocks();

        g2.setColor(COLOR_CENTRE);
        g2.drawLine(0, yCentre, width, yCentre);

        g2.setColor(COLOR_WAVE);
        for (int x = 0; x < width; x++) {
            long frameFirst = x * frames / width;
            long frameEnd = (x + 1) * frames / width;
            int blockFirst = (int) Math.min(blocks - 1, frameFirst / Peaks.FRAMES_PER_BLOCK);
            int blockEnd = (int) Math.min(blocks, Math.max(blockFirst + 1,
                    (frameEnd + Peaks.FRAMES_PER_BLOCK - 1) / Peaks.FRAMES_PER_BLOCK));
            int yTop = yCentre - peaks.max(blockFirst, blockEnd) * halfHeight / 32768;
            int yBottom = yCentre - peaks.min(blockFirst, blockEnd) * halfHeight / 32768;
            g2.drawLine(x, yTop, x, yBottom);
        }
    }


    private static void paintMarker(Graphics2D g2, int x, int yWave, int height, Color color) {
        g2.setColor(color);
        g2.setStroke(new BasicStroke(UIScale.scale(2f)));
        g2.drawLine(x, yWave, x, height);
        int size = UIScale.scale(7);
        Polygon handle = new Polygon(new int[] {x - size, x + size, x}, new int[] {yWave, yWave, yWave + size}, 3);
        g2.fillPolygon(handle);
    }
}
