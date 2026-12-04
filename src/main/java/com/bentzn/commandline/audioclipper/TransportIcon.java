package com.bentzn.commandline.audioclipper;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;

import javax.swing.Icon;

import com.formdev.flatlaf.util.UIScale;

/**
 * The transport buttons' icons, painted rather than loaded, as multi-console
 * does with its file icons: the application stays one jar and the icons stay
 * sharp at any UI scale. A disabled button gets the icon in grey.
 *
 * @author Claude/bentzn
 */
final class TransportIcon implements Icon {

    enum Kind { PLAY, PAUSE, STOP, BACK, FORWARD }

    private static final Color COLOR_PLAY = new Color(0x1E, 0x96, 0x1E);
    private static final Color COLOR_OTHER = new Color(0x3C, 0x3C, 0x3C);
    private static final Color COLOR_DISABLED = new Color(0xA8, 0xA8, 0xA8);

    /** Icon size at 100 % UI scale, in pixels. */
    private static final int SIZE_BASE = 18;

    private final Kind kind;


    TransportIcon(Kind kind) {
        this.kind = kind;
    }


    @Override
    public int getIconWidth() {
        return UIScale.scale(SIZE_BASE);
    }


    @Override
    public int getIconHeight() {
        return UIScale.scale(SIZE_BASE);
    }


    @Override
    public void paintIcon(Component comp, Graphics graphics, int x, int y) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            if (comp != null && !comp.isEnabled())
                g2.setColor(COLOR_DISABLED);
            else
                g2.setColor(kind == Kind.PLAY ? COLOR_PLAY : COLOR_OTHER);

            int size = getIconWidth();
            int pad = Math.max(1, size / 8);
            int inner = size - 2 * pad;
            switch (kind) {
                case PLAY -> g2.fillPolygon(triangleRight(pad, pad, inner, inner));
                case PAUSE -> {
                    int widthBar = inner * 3 / 10;
                    g2.fillRect(pad + inner / 10, pad, widthBar, inner);
                    g2.fillRect(pad + inner - inner / 10 - widthBar, pad, widthBar, inner);
                }
                case STOP -> g2.fillRect(pad + inner / 10, pad + inner / 10, inner * 8 / 10, inner * 8 / 10);
                case BACK -> {
                    g2.fillPolygon(triangleLeft(pad, pad + inner / 6, inner / 2, inner * 2 / 3));
                    g2.fillPolygon(triangleLeft(pad + inner / 2, pad + inner / 6, inner / 2, inner * 2 / 3));
                }
                case FORWARD -> {
                    g2.fillPolygon(triangleRight(pad, pad + inner / 6, inner / 2, inner * 2 / 3));
                    g2.fillPolygon(triangleRight(pad + inner / 2, pad + inner / 6, inner / 2, inner * 2 / 3));
                }
            }
        }
        finally {
            g2.dispose();
        }
    }


    private static Polygon triangleRight(int x, int y, int width, int height) {
        return new Polygon(new int[] {x, x + width, x}, new int[] {y, y + height / 2, y + height}, 3);
    }


    private static Polygon triangleLeft(int x, int y, int width, int height) {
        return new Polygon(new int[] {x + width, x, x + width}, new int[] {y, y + height / 2, y + height}, 3);
    }
}
