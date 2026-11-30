package seoultech.se.tetris.component;

import static seoultech.se.tetris.component.Maincontainer.changeColor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/** Small drawing vocabulary shared by the battle HUD without changing game state. */
final class BattleChrome {
    private BattleChrome() {}

    static Color background() { return ArcadeTheme.background(); }
    static Color backgroundBottom() { return changeColor(new Color(14, 27, 52)); }
    static Color panel() { return ArcadeTheme.surface(); }
    static Color panelBright() { return ArcadeTheme.line(); }
    static Color cyan() { return ArcadeTheme.accent(); }
    static Color gold() { return ArcadeTheme.gold(); }
    static Color alert() { return changeColor(new Color(255, 87, 116)); }
    static Color text() { return ArcadeTheme.text(); }
    static Color muted() { return ArcadeTheme.muted(); }

    static void quality(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
            RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    static void paintScreen(Graphics2D graphics, int width, int height) {
        quality(graphics);
        graphics.setPaint(new GradientPaint(0, 0, background(), 0, height, backgroundBottom()));
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(new Color(cyan().getRed(), cyan().getGreen(), cyan().getBlue(), 18));
        int step = Math.max(28, width / 24);
        for (int x = -height; x < width; x += step) graphics.drawLine(x, 0, x + height, height);
    }

    static void paintCard(Graphics2D graphics, int width, int height, Color accent, boolean alert) {
        quality(graphics);
        int arc = 18;
        graphics.setPaint(new GradientPaint(0, 0, panelBright(), 0, height, panel()));
        graphics.fill(new RoundRectangle2D.Double(1, 1, width - 3, height - 3, arc, arc));
        graphics.setStroke(new BasicStroke(alert ? 2.4f : 1.4f));
        graphics.setColor(alert ? BattleChrome.alert() : accent);
        graphics.draw(new RoundRectangle2D.Double(1.5, 1.5, width - 4, height - 4, arc, arc));
        graphics.fillRoundRect(12, 0, Math.max(24, width / 5), 3, 3, 3);
    }
}
