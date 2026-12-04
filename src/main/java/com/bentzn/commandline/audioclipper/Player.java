package com.bentzn.commandline.audioclipper;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/**
 * Plays a range of a {@link Pcm} on the default audio output, on a thread of
 * its own. One playback at a time: starting a new one stops the old one.
 *
 * @author Claude/bentzn
 */
final class Player {

    /** Bytes written to the line per call: 50 ms, so that a stop takes effect quickly. */
    private static final int BYTES_CHUNK = Pcm.BYTES_PER_FRAME * Pcm.RATE / 20;

    private final Pcm pcm;
    private Playback playbackCurrent;


    Player(Pcm pcm) {
        this.pcm = pcm;
    }


    /**
     * Stops what is playing and starts playing frames from frameFirst up to
     * frameEnd.
     *
     * @param frameFirst the first frame to play
     * @param frameEnd   the frame after the last one to play
     * @param onEnd      runs on the playback thread when this playback ends
     *                   by itself; not when it is stopped or replaced
     * @throws LineUnavailableException when the audio output cannot be opened
     */
    synchronized void play(long frameFirst, long frameEnd, Runnable onEnd) throws LineUnavailableException {
        stop();

        AudioFormat format = new AudioFormat(Pcm.RATE, 16, Pcm.CHANNELS, true, false);
        SourceDataLine line = AudioSystem.getSourceDataLine(format);
        line.open(format);
        line.start();

        Playback playback = new Playback(line, frameFirst, frameEnd, onEnd);
        playbackCurrent = playback;
        Thread thr = new Thread(playback, "player");
        thr.setDaemon(true);
        thr.start();
    }


    /**
     * Stops what is playing, if anything.
     */
    synchronized void stop() {
        Playback playback = playbackCurrent;
        playbackCurrent = null;
        if (playback != null)
            playback.halt();
    }


    /**
     * @return the frame being heard now, or -1 when nothing plays
     */
    synchronized long positionFrame() {
        if (playbackCurrent == null)
            return -1;

        return playbackCurrent.position();
    }


    /**
     * Ends a playback that ran to its end; it is no longer current.
     *
     * @return true when the playback was still current
     */
    private synchronized boolean release(Playback playback) {
        if (playbackCurrent != playback)
            return false;

        playbackCurrent = null;
        return true;
    }


    /**
     * One run from a first frame to an end frame on its own line.
     */
    private final class Playback implements Runnable {

        private final SourceDataLine line;
        private final long frameFirst;
        private final long frameEnd;
        private final Runnable onEnd;
        private volatile boolean isHalted;


        Playback(SourceDataLine line, long frameFirst, long frameEnd, Runnable onEnd) {
            this.line = line;
            this.frameFirst = frameFirst;
            this.frameEnd = frameEnd;
            this.onEnd = onEnd;
        }


        @Override
        public void run() {
            byte[] arrData = pcm.data();
            int offset = (int) (frameFirst * Pcm.BYTES_PER_FRAME);
            int offsetEnd = (int) (frameEnd * Pcm.BYTES_PER_FRAME);
            while (offset < offsetEnd && !isHalted) {
                int len = Math.min(BYTES_CHUNK, offsetEnd - offset);
                offset += line.write(arrData, offset, len);
            }

            if (!isHalted)
                line.drain();
            line.stop();
            line.close();

            if (release(this))
                onEnd.run();
        }


        /**
         * Stopping and flushing the line makes a blocked write return.
         */
        void halt() {
            isHalted = true;
            line.stop();
            line.flush();
        }


        long position() {
            return Math.min(frameEnd, frameFirst + line.getLongFramePosition());
        }
    }
}
