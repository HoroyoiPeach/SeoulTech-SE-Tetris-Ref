package seoultech.se.tetris.component;

import static seoultech.se.tetris.component.Maincontainer.changeColor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.border.Border;

/** Shared visual language for the challenge branch's arcade screens. */
final class ArcadeTheme {
    private static final Color NIGHT = new Color(7, 11, 27);
    private static final Color DEEP_BLUE = new Color(17, 25, 54);
    private static final Color CARD = new Color(23, 37, 72);
    private static final Color CYAN = new Color(61, 231, 216);
    private static final Color GOLD = new Color(255, 206, 92);
    private static final Color TEXT = new Color(236, 243, 255);
    private static final Color MUTED = new Color(113, 131, 168);

    private ArcadeTheme() {}

    static Color background() { return changeColor(NIGHT); }
    static Color surface() { return changeColor(CARD); }
    static Color line() { return changeColor(DEEP_BLUE.brighter()); }
    static Color text() { return changeColor(TEXT); }
    static Color muted() { return changeColor(MUTED); }
    static Color accent() { return changeColor(CYAN); }
    static Color gold() { return changeColor(GOLD); }

    static Font titleFont() { return new Font(Font.MONOSPACED, Font.BOLD, 58); }
    static Font menuFont() { return new Font(Font.MONOSPACED, Font.BOLD, 17); }
    static Font statusFont() { return new Font(Font.MONOSPACED, Font.BOLD, 12); }

    static Border selectedBorder() {
        return BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(accent(), 2),
            BorderFactory.createEmptyBorder(7, 18, 7, 18));
    }

    static Border restingBorder() {
        return BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(0, 0, 0, 0), 2),
            BorderFactory.createEmptyBorder(7, 18, 7, 18));
    }

    static void paintBackdrop(JComponent component, Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        int width = component.getWidth();
        int height = component.getHeight();
        g.setPaint(new GradientPaint(0, 0, changeColor(DEEP_BLUE), 0, height, background()));
        g.fillRect(0, 0, width, height);

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(1f));
        g.setColor(withAlpha(accent(), 23));
        int horizon = Math.max(150, height * 3 / 5);
        for (int y = horizon; y < height; y += 28) g.drawLine(0, y, width, y);
        int center = width / 2;
        for (int x = -width; x <= width * 2; x += 48) {
            Path2D path = new Path2D.Float();
            path.moveTo(center, horizon);
            path.lineTo(x, height);
            g.draw(path);
        }
        paintPixelSky(g, width, height, horizon);
        g.dispose();
    }

    private static void paintPixelSky(Graphics2D g, int width, int height, int horizon) {
        int pixel = Math.max(2, Math.min(width, height) / 180);
        int[][] stars = {
            {8, 18}, {17, 31}, {28, 14}, {72, 20}, {84, 34}, {92, 13},
            {12, 47}, {89, 50}, {23, 42}, {78, 44}
        };
        g.setColor(withAlpha(text(), 150));
        for (int[] star : stars) {
            int x = width * star[0] / 100;
            int y = Math.min(horizon - pixel * 4, height * star[1] / 100);
            g.fillRect(x, y, pixel, pixel);
            if ((star[0] + star[1]) % 3 == 0) {
                g.fillRect(x - pixel, y, pixel * 3, pixel);
                g.fillRect(x, y - pixel, pixel, pixel * 3);
            }
        }

        int sunSize = Math.max(34, Math.min(72, width / 8));
        int sunX = width - sunSize - Math.max(20, width / 16);
        int sunY = Math.max(90, horizon - sunSize - 28);
        g.setColor(withAlpha(gold(), 62));
        for (int row = 0; row < 7; row++) {
            int inset = Math.abs(3 - row) * sunSize / 12;
            int bandHeight = Math.max(2, sunSize / 11);
            g.fillRect(sunX + inset, sunY + row * sunSize / 8,
                sunSize - inset * 2, bandHeight);
        }

        g.setColor(withAlpha(line(), 90));
        int ground = Math.max(horizon + 22, height - Math.max(70, height / 6));
        int[][] left = {{0, 28}, {4, 43}, {9, 22}, {14, 35}, {19, 18}, {24, 39}};
        int[][] right = {{76, 31}, {81, 17}, {86, 38}, {91, 23}, {96, 42}};
        paintSkyline(g, left, width, height, ground);
        paintSkyline(g, right, width, height, ground);
    }

    private static void paintSkyline(Graphics2D g, int[][] buildings,
            int width, int height, int ground) {
        int buildingWidth = Math.max(12, width / 22);
        for (int[] building : buildings) {
            int x = width * building[0] / 100;
            int buildingHeight = Math.max(16, height * building[1] / 1000);
            g.fillRect(x, ground - buildingHeight, buildingWidth, buildingHeight);
        }
    }

    static void paintTitleAccent(JComponent component, Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int width = component.getWidth();
        int y = component.getHeight() - 3;
        g.setColor(withAlpha(accent(), 95));
        g.fillRoundRect(width / 6, y - 1, width * 2 / 3, 3, 3, 3);
        g.setColor(gold());
        g.fillRoundRect(width * 2 / 5, y - 1, width / 5, 3, 3, 3);
        g.dispose();
    }

    private static Color withAlpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }
}
