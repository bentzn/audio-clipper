package com.bentzn.commandline.audioclipper;

import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.function.LongConsumer;

import javax.swing.JTextField;

/**
 * A time as h:mm:ss.mmm that can be typed. Enter or leaving the field
 * commits it; text that is not a time puts the last value back.
 *
 * @author Claude/bentzn
 */
final class TimeField extends JTextField {

    private static final long serialVersionUID = 1L;

    private long frame;
    private final transient LongConsumer onCommit;


    /**
     * @param onCommit receives the typed time as a frame index
     */
    TimeField(LongConsumer onCommit) {
        super(10);
        this.onCommit = onCommit;
        setHorizontalAlignment(JTextField.RIGHT);
        addActionListener(evt -> commit());
        addFocusListener(new FocusAdapter() {

            @Override
            public void focusLost(FocusEvent evt) {
                commit();
            }
        });
    }


    /**
     * @param frameNew the frame to show
     */
    void setFrame(long frameNew) {
        frame = frameNew;
        setText(Pcm.time(frameNew));
    }


    private void commit() {
        long frameParsed = Pcm.parseTime(getText());
        if (frameParsed < 0) {
            setText(Pcm.time(frame));
            return;
        }

        if (frameParsed == frame) {
            setText(Pcm.time(frame));
            return;
        }

        onCommit.accept(frameParsed);
    }
}
