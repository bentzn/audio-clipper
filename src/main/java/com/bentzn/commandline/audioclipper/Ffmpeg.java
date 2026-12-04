package com.bentzn.commandline.audioclipper;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Runs the system's ffmpeg. Decoding writes PCM to ffmpeg's standard output;
 * clipping writes the MP3 file itself. Every run allows ffmpeg only the file
 * and pipe protocols, so an input file cannot make it open anything else.
 *
 * @author Claude/bentzn
 */
final class Ffmpeg {

    static final String PROGRAM = "ffmpeg";

    /** LAME VBR quality for a converted MP4, 0 best to 9 smallest; 2 is about 190 kbit/s. */
    static final String QUALITY_MP3 = "2";

    /** The protocols ffmpeg may use for the input: local files and pipes, no network. */
    static final String PROTOCOLS = "file,pipe";


    private Ffmpeg() {
    }


    /**
     * Decodes the first audio stream of a file to {@link Pcm}. A mono file
     * comes back as two equal channels.
     *
     * @param file an MP3 or MP4 file
     * @return the decoded audio
     * @throws IOException when ffmpeg cannot be started or fails
     */
    static Pcm decode(File file) throws IOException {
        List<String> lstArg = argsBase();
        lstArg.add("-i");
        lstArg.add(file.getAbsolutePath());
        lstArg.add("-map");
        lstArg.add("0:a:0");
        lstArg.add("-vn");
        lstArg.add("-f");
        lstArg.add("s16le");
        lstArg.add("-acodec");
        lstArg.add("pcm_s16le");
        lstArg.add("-ac");
        lstArg.add(String.valueOf(Pcm.CHANNELS));
        lstArg.add("-ar");
        lstArg.add(String.valueOf(Pcm.RATE));
        lstArg.add("pipe:1");

        Process process = start(new ProcessBuilder(lstArg));
        ErrDrain drain = new ErrDrain(process.getErrorStream());
        drain.start();

        ByteArrayOutputStream outPcm = new ByteArrayOutputStream();
        try (InputStream in = process.getInputStream()) {
            in.transferTo(outPcm);
        }

        int exit = waitFor(process);
        String textErr = drain.text();
        if (exit != 0)
            throw new IOException("ffmpeg exited with " + exit + ": " + textErr.trim());

        return new Pcm(outPcm.toByteArray());
    }


    /**
     * Writes the part of a file between two times as MP3. An MP3 is copied
     * without re-encoding, so it is cut at the nearest MP3 frame (about
     * 26 ms) and loses no quality; anything else is encoded with LAME.
     *
     * @param fileIn     the source file
     * @param fileOut    the MP3 to write; overwritten if it exists
     * @param secStart   where the clip starts, in seconds
     * @param secLength  how long the clip is, in seconds
     * @param isCopy     true to copy the audio stream as it is (MP3 source)
     * @throws IOException when ffmpeg cannot be started or fails
     */
    static void clip(File fileIn, File fileOut, double secStart, double secLength, boolean isCopy)
            throws IOException {
        List<String> lstArg = argsBase();
        lstArg.add("-y");
        lstArg.add("-ss");
        lstArg.add(seconds(secStart));
        lstArg.add("-i");
        lstArg.add(fileIn.getAbsolutePath());
        lstArg.add("-t");
        lstArg.add(seconds(secLength));
        lstArg.add("-map");
        lstArg.add("0:a:0");
        lstArg.add("-vn");
        lstArg.add("-c:a");
        if (isCopy)
            lstArg.add("copy");
        else {
            lstArg.add("libmp3lame");
            lstArg.add("-q:a");
            lstArg.add(QUALITY_MP3);
        }
        lstArg.add(fileOut.getAbsolutePath());

        ProcessBuilder builder = new ProcessBuilder(lstArg);
        builder.redirectErrorStream(true);
        Process process = start(builder);
        String textOut;
        try (InputStream in = process.getInputStream()) {
            textOut = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        int exit = waitFor(process);
        if (exit != 0)
            throw new IOException("ffmpeg exited with " + exit + ": " + textOut.trim());
    }


    private static List<String> argsBase() {
        List<String> lstArg = new ArrayList<>();
        lstArg.add(PROGRAM);
        lstArg.add("-nostdin");
        lstArg.add("-hide_banner");
        lstArg.add("-loglevel");
        lstArg.add("error");
        lstArg.add("-protocol_whitelist");
        lstArg.add(PROTOCOLS);
        return lstArg;
    }


    private static String seconds(double sec) {
        return String.format(Locale.ROOT, "%.3f", sec);
    }


    private static Process start(ProcessBuilder builder) throws IOException {
        try {
            return builder.start();
        }
        catch (IOException ex) {
            throw new IOException("Cannot start " + PROGRAM + " (" + ex.getMessage()
                    + "). Install it with: sudo apt install ffmpeg", ex);
        }
    }


    private static int waitFor(Process process) throws IOException {
        try {
            return process.waitFor();
        }
        catch (InterruptedException ex) {
            process.destroy();
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for " + PROGRAM, ex);
        }
    }


    /**
     * Reads ffmpeg's standard error on a thread of its own, so that ffmpeg
     * cannot block on a full error pipe while standard output is read.
     */
    private static final class ErrDrain extends Thread {

        private final InputStream in;
        private final ByteArrayOutputStream outErr = new ByteArrayOutputStream();


        ErrDrain(InputStream in) {
            super("ffmpeg-stderr");
            this.in = in;
            setDaemon(true);
        }


        @Override
        public void run() {
            try (InputStream inErr = in) {
                inErr.transferTo(outErr);
            }
            catch (IOException ex) {
                System.out.println("Cannot read ffmpeg's error output: " + ex.getMessage()
                        + "; the error text will be incomplete");
            }
        }


        String text() throws IOException {
            try {
                join();
            }
            catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while reading ffmpeg's error output", ex);
            }

            return outErr.toString(StandardCharsets.UTF_8);
        }
    }
}
