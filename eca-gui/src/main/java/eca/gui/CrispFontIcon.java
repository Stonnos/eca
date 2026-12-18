package eca.gui;

import jiconfont.IconCode;
import jiconfont.swing.IconFontSwing;

import javax.swing.*;
import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;

/**
 * Crisp vector icon rendered directly via Graphics2D without HiDPI raster scaling blur.
 */
public class CrispFontIcon implements Icon {

    private final IconCode iconCode;
    private final int size;
    private final Color color;

    public CrispFontIcon(IconCode iconCode, int size, Color color) {
        this.iconCode = iconCode;
        this.size = size;
        this.color = color;
    }

    public static Icon buildIcon(IconCode iconCode, int size, Color color) {
        return new CrispFontIcon(iconCode, size, color);
    }

    public static Icon buildIcon(IconCode iconCode, int size) {
        return new CrispFontIcon(iconCode, size, UIManager.getColor("Label.foreground"));
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            // Enable subpixel / grayscale antialiasing and fractional metrics
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);

            // Extract font registered in IconFontSwing
            Font font = IconFontSwing.buildFont(iconCode.getFontFamily()).deriveFont((float) size);
            g2.setFont(font);
            g2.setColor(color != null ? color : c.getForeground());

            String text = String.valueOf(iconCode.getUnicode());
            FontRenderContext frc = g2.getFontRenderContext();
            Rectangle2D bounds = font.getStringBounds(text, frc);

            // Center glyph precisely inside the icon bounding box
            float drawX = (float) (x + (size - bounds.getWidth()) / 2.0 - bounds.getX());
            float drawY = (float) (y + (size - bounds.getHeight()) / 2.0 - bounds.getY());

            g2.drawString(text, drawX, drawY);
        } finally {
            g2.dispose();
        }
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }
}
