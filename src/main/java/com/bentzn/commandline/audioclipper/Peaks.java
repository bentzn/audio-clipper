package com.bentzn.commandline.audioclipper;

/**
 * The lowest and the highest combined sample of each block of
 * {@link #FRAMES_PER_BLOCK} frames, so that the waveform can be painted at
 * any width without walking every frame on each repaint.
 *
 * @author Claude/bentzn
 */
final class Peaks {

    static final int FRAMES_PER_BLOCK = 256;

    private final short[] arrMin;
    private final short[] arrMax;
    private final long frames;


    /**
     * Walks every frame once; slow for a long file, so build it off the
     * event dispatch thread.
     *
     * @param pcm the decoded audio
     */
    Peaks(Pcm pcm) {
        frames = pcm.frames();
        int cntBlock = (int) ((frames + FRAMES_PER_BLOCK - 1) / FRAMES_PER_BLOCK);
        arrMin = new short[cntBlock];
        arrMax = new short[cntBlock];
        for (int block = 0; block < cntBlock; block++) {
            long frameFirst = (long) block * FRAMES_PER_BLOCK;
            long frameEnd = Math.min(frames, frameFirst + FRAMES_PER_BLOCK);
            int min = Short.MAX_VALUE;
            int max = Short.MIN_VALUE;
            for (long frame = frameFirst; frame < frameEnd; frame++) {
                int sample = pcm.mono(frame);
                if (sample < min)
                    min = sample;
                if (sample > max)
                    max = sample;
            }
            arrMin[block] = (short) min;
            arrMax[block] = (short) max;
        }
    }


    /**
     * @return the number of frames the peaks were taken from
     */
    long frames() {
        return frames;
    }


    /**
     * @return the number of blocks
     */
    int blocks() {
        return arrMin.length;
    }


    /**
     * @param blockFirst the first block
     * @param blockEnd   the block after the last
     * @return the lowest sample in the blocks
     */
    int min(int blockFirst, int blockEnd) {
        int min = Short.MAX_VALUE;
        for (int block = blockFirst; block < blockEnd; block++) {
            if (arrMin[block] < min)
                min = arrMin[block];
        }

        return min;
    }


    /**
     * @param blockFirst the first block
     * @param blockEnd   the block after the last
     * @return the highest sample in the blocks
     */
    int max(int blockFirst, int blockEnd) {
        int max = Short.MIN_VALUE;
        for (int block = blockFirst; block < blockEnd; block++) {
            if (arrMax[block] > max)
                max = arrMax[block];
        }

        return max;
    }
}
