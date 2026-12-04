package com.bentzn.commandline.audioclipper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link Pcm}: frame count, the combined channels, and time to text
 * and back.
 *
 * @author Claude/bentzn
 */
class PcmTest {

    /**
     * @param arrSample left and right of each frame in turn
     * @return 16 bit little-endian interleaved PCM of the samples
     */
    static byte[] bytesOf(int... arrSample) {
        byte[] arrData = new byte[arrSample.length * 2];
        for (int idx = 0; idx < arrSample.length; idx++) {
            arrData[idx * 2] = (byte) arrSample[idx];
            arrData[idx * 2 + 1] = (byte) (arrSample[idx] >> 8);
        }

        return arrData;
    }


    @Test
    void framesCountsFourBytesPerFrame() {
        assertEquals(0, new Pcm(new byte[0]).frames());
        assertEquals(3, new Pcm(new byte[12]).frames());
        assertEquals(2, new Pcm(new byte[11]).frames());
    }


    @Test
    void dataIsTheArrayItself() {
        byte[] arrData = new byte[8];
        assertSame(arrData, new Pcm(arrData).data());
    }


    @Test
    void monoAveragesLeftAndRight() {
        Pcm pcm = new Pcm(bytesOf(1000, -2000, 0, 0, 300, 100));
        assertEquals(-500, pcm.mono(0));
        assertEquals(0, pcm.mono(1));
        assertEquals(200, pcm.mono(2));
    }


    @Test
    void monoKeepsFullScale() {
        Pcm pcm = new Pcm(bytesOf(Short.MAX_VALUE, Short.MAX_VALUE, Short.MIN_VALUE, Short.MIN_VALUE));
        assertEquals(Short.MAX_VALUE, pcm.mono(0));
        assertEquals(Short.MIN_VALUE, pcm.mono(1));
    }


    @Test
    void monoReadsLittleEndianSigned() {
        Pcm pcm = new Pcm(new byte[] { (byte) 0xff, (byte) 0xff, 0x00, 0x01 });
        assertEquals((-1 + 256) / 2, pcm.mono(0));
    }


    @Test
    void secondsDividesByRate() {
        assertEquals(0.0, Pcm.seconds(0));
        assertEquals(1.0, Pcm.seconds(Pcm.RATE));
        assertEquals(0.5, Pcm.seconds(Pcm.RATE / 2));
    }


    @Test
    void timeFormatsHoursMinutesSecondsMillis() {
        assertEquals("0:00:00.000", Pcm.time(0));
        assertEquals("0:00:01.000", Pcm.time(Pcm.RATE));
        assertEquals("1:02:03.500", Pcm.time(3723L * Pcm.RATE + Pcm.RATE / 2));
        assertEquals("12:00:00.000", Pcm.time(12L * 3600 * Pcm.RATE));
    }


    @Test
    void timeRoundsToTheNearestMillisecond() {
        assertEquals("0:00:00.000", Pcm.time(22));
        assertEquals("0:00:00.001", Pcm.time(23));
    }


    @Test
    void parseTimeAcceptsSecondsMinutesAndHours() {
        assertEquals(5_435_325, Pcm.parseTime("123.25"));
        assertEquals(5_435_325, Pcm.parseTime("2:03.250"));
        assertEquals(5_435_325, Pcm.parseTime("0:02:03.25"));
        assertEquals(164_206_350, Pcm.parseTime("1:02:03.5"));
        assertEquals(0, Pcm.parseTime("0"));
        assertEquals(5L * Pcm.RATE, Pcm.parseTime("5."));
    }


    @Test
    void parseTimeIgnoresSurroundingSpace() {
        assertEquals(60L * Pcm.RATE, Pcm.parseTime("  1:00  "));
    }


    @Test
    void parseTimeRejectsWhatIsNoTime() {
        String[] arrText = { "", "abc", "-1", ".5", "1:", ":5", "1.5:00", "1:2:3:4", "1,5", "1e3" };
        for (String text : arrText) {
            assertEquals(-1, Pcm.parseTime(text), text);
        }
    }


    @Test
    void parseTimeReadsWhatTimeWrites() {
        long frame = 3723L * Pcm.RATE + Pcm.RATE / 2;
        assertEquals(frame, Pcm.parseTime(Pcm.time(frame)));

        long frameOdd = 12_345;
        long frameBack = Pcm.parseTime(Pcm.time(frameOdd));
        assertTrue(Math.abs(frameBack - frameOdd) <= Pcm.RATE / 1000 + 1,
                "within 1 ms: " + frameBack);
    }
}
