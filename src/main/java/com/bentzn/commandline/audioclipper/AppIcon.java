package com.bentzn.commandline.audioclipper;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * The application icon, painted from the geometry of resources/icon.svg so
 * that the jar needs no image files and no SVG library. The coordinates are
 * the SVG's, in its 135.46667 unit view box, with the path's group transform
 * already applied. A change to icon.svg needs the same change here.
 *
 * @author Claude/bentzn
 */
final class AppIcon {

    private static final double SIZE_VIEW = 135.46667;

    /** The rounded square: 0.834 opaque, #00aeff at the bottom to #00eeff above the top. */
    private static final Color COLOR_BOTTOM = new Color(0x00, 0xAE, 0xFF, 213);
    private static final Color COLOR_TOP = new Color(0x00, 0xEE, 0xFF, 213);
    private static final double Y_GRADIENT_BOTTOM = 135.47;
    private static final double Y_GRADIENT_TOP = -11.29;
    private static final double RADIUS_CORNER = 28.534472;

    /** The play triangle: #ff00cc, 0.835 opaque. */
    private static final Color COLOR_TRIANGLE = new Color(0xFF, 0x00, 0xCC, 213);

    private static final int[] ARR_SIZE = {16, 24, 32, 48, 64, 128, 256};


    private AppIcon() {
    }


    /**
     * @return the icon at the sizes a window manager picks from
     */
    static List<Image> images() {
        List<Image> lstImage = new ArrayList<>();
        for (int size : ARR_SIZE) {
            lstImage.add(paint(size));
        }

        return lstImage;
    }


    private static BufferedImage paint(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = image.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.scale(size / SIZE_VIEW, size / SIZE_VIEW);

            g2.setPaint(new GradientPaint(0f, (float) Y_GRADIENT_BOTTOM, COLOR_BOTTOM, 0f, (float) Y_GRADIENT_TOP,
                    COLOR_TOP));
            g2.fill(new RoundRectangle2D.Double(0, 0, SIZE_VIEW, SIZE_VIEW, 2 * RADIUS_CORNER, 2 * RADIUS_CORNER));

            g2.setPaint(COLOR_TRIANGLE);
            g2.fill(triangle());
        }
        finally {
            g2.dispose();
        }

        return image;
    }


    private static Path2D triangle() {
        Path2D path = new Path2D.Double();
        path.moveTo(53.305, 101.32);
        path.curveTo(52.97, 101.32, 52.632, 101.24, 52.325, 101.076);
        path.curveTo(51.637, 100.713, 51.206, 99.999, 51.206, 99.22);
        path.lineTo(51.206, 36.246);
        path.curveTo(51.206, 35.467, 51.637, 34.753, 52.325, 34.39);
        path.curveTo(53.014, 34.025, 53.845, 34.075, 54.489, 34.512);
        path.lineTo(100.671, 65.999);
        path.curveTo(101.242, 66.39, 101.586, 67.038, 101.586, 67.733);
        path.curveTo(101.586, 68.428, 101.242, 69.077, 100.669, 69.467);
        path.lineTo(54.487, 100.954);
        path.curveTo(54.133, 101.196, 53.719, 101.32, 53.305, 101.32);
        path.closePath();
        return path;
    }
}
