package com.bentzn.commandline.audioclipper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link Peaks}: the number of blocks and the lowest and highest
 * combined sample over a range of blocks.
 *
 * @author Claude/bentzn
 */
class PeaksTest {

    /**
     * @param arrMono the combined sample of each frame; left and right are
     *                both set to it
     * @return the audio
     */
    private static Pcm pcmOf(int... arrMono) {
        int[] arrSample = new int[arrMono.length * 2];
        for (int idx = 0; idx < arrMono.length; idx++) {
            arrSample[idx * 2] = arrMono[idx];
            arrSample[idx * 2 + 1] = arrMono[idx];
        }

        return new Pcm(PcmTest.bytesOf(arrSample));
    }


    @Test
    void blocksRoundUp() {
        assertEquals(0, new Peaks(pcmOf()).blocks());
        assertEquals(1, new Peaks(pcmOf(new int[1])).blocks());
        assertEquals(1, new Peaks(pcmOf(new int[Peaks.FRAMES_PER_BLOCK])).blocks());
        assertEquals(2, new Peaks(pcmOf(new int[Peaks.FRAMES_PER_BLOCK + 1])).blocks());
    }


    @Test
    void framesIsThePcmFrameCount() {
        assertEquals(300, new Peaks(pcmOf(new int[300])).frames());
    }


    @Test
    void minAndMaxPerBlockRange() {
        int[] arrMono = new int[Peaks.FRAMES_PER_BLOCK * 3];
        arrMono[10] = -500;
        arrMono[200] = 700;
        arrMono[Peaks.FRAMES_PER_BLOCK + 5] = -20;
        arrMono[Peaks.FRAMES_PER_BLOCK + 9] = 30;
        arrMono[Peaks.FRAMES_PER_BLOCK * 2 + 100] = 9000;
        Peaks peaks = new Peaks(pcmOf(arrMono));

        assertEquals(-500, peaks.min(0, 1));
        assertEquals(700, peaks.max(0, 1));
        assertEquals(-20, peaks.min(1, 2));
        assertEquals(30, peaks.max(1, 2));
        assertEquals(0, peaks.min(2, 3));
        assertEquals(9000, peaks.max(2, 3));
        assertEquals(-500, peaks.min(0, 3));
        assertEquals(9000, peaks.max(0, 3));
        assertEquals(-20, peaks.min(1, 3));
    }


    @Test
    void partialLastBlockHoldsOnlyItsFrames() {
        int[] arrMono = new int[Peaks.FRAMES_PER_BLOCK + 3];
        for (int idx = 0; idx < arrMono.length; idx++) {
            arrMono[idx] = 1000 + idx;
        }
        Peaks peaks = new Peaks(pcmOf(arrMono));

        assertEquals(1000 + Peaks.FRAMES_PER_BLOCK, peaks.min(1, 2));
        assertEquals(1000 + Peaks.FRAMES_PER_BLOCK + 2, peaks.max(1, 2));
    }


    @Test
    void fullScaleSurvives() {
        Peaks peaks = new Peaks(pcmOf(Short.MIN_VALUE, Short.MAX_VALUE));
        assertEquals(Short.MIN_VALUE, peaks.min(0, 1));
        assertEquals(Short.MAX_VALUE, peaks.max(0, 1));
    }
}
