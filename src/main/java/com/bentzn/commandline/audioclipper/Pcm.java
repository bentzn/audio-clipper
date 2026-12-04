package com.bentzn.commandline.audioclipper;

import java.util.Locale;

/**
 * Decoded audio as ffmpeg writes it: 16 bit signed little-endian PCM,
 * interleaved stereo, {@link #RATE} frames per second. One frame is one
 * sample of each channel.
 *
 * @author Claude/bentzn
 */
final class Pcm {

    static final int RATE = 44100;
    static final int CHANNELS = 2;
    static final int BYTES_PER_FRAME = 4;

    private final byte[] arrData;


    /**
     * @param arrData the PCM bytes; kept, not copied
     */
    Pcm(byte[] arrData) {
        this.arrData = arrData;
    }


    /**
     * @return the PCM bytes themselves, not a copy; the player reads them
     */
    byte[] data() {
        return arrData;
    }


    /**
     * @return the number of frames
     */
    long frames() {
        return arrData.length / BYTES_PER_FRAME;
    }


    /**
     * @param frame a frame index, 0 to {@link #frames()} - 1
     * @return the two channels of the frame combined, (left + right) / 2
     */
    int mono(long frame) {
        int idx = (int) (frame * BYTES_PER_FRAME);
        int left = (short) ((arrData[idx] & 0xff) | (arrData[idx + 1] << 8));
        int right = (short) ((arrData[idx + 2] & 0xff) | (arrData[idx + 3] << 8));
        return (left + right) / 2;
    }


    /**
     * @param frame a frame index
     * @return the time of the frame in seconds
     */
    static double seconds(long frame) {
        return (double) frame / RATE;
    }


    /**
     * @param frame a frame index
     * @return the time of the frame as h:mm:ss.mmm
     */
    static String time(long frame) {
        long ms = Math.round(seconds(frame) * 1000);
        return String.format(Locale.ROOT, "%d:%02d:%02d.%03d", ms / 3_600_000, ms / 60_000 % 60,
                ms / 1000 % 60, ms % 1000);
    }


    /**
     * @param text a time as [[h:]m:]s[.fraction], for instance 1:02:03.5,
     *             2:03.250 or 123.25
     * @return the frame at that time, or -1 when the text is not a time
     */
    static long parseTime(String text) {
        String[] arrPart = text.trim().split(":", -1);
        if (arrPart.length > 3)
            return -1;

        double sec = 0;
        for (int idx = 0; idx < arrPart.length; idx++) {
            String part = arrPart[idx].trim();
            boolean isLast = idx == arrPart.length - 1;
            if (!part.matches(isLast ? "\\d+(\\.\\d*)?" : "\\d+"))
                return -1;
            sec = sec * 60 + Double.parseDouble(part);
        }

        return Math.round(sec * RATE);
    }
}
