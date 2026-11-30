package seoultech.se.tetris.component;

import static seoultech.se.tetris.component.Maincontainer.changeColor;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import seoultech.se.tetris.game.GameSnapshot;

/** Renders an immutable next- or held-piece copy published by the engine. */
public final class Nextblockpanel extends JComponent {
    private static final long serialVersionUID = 1L;
    private static final int GRID_SIZE = 6;

    private transient GameSnapshot.Piece piece;

    public Nextblockpanel() {
        refreshTheme();
    }

    void refreshTheme() {
        setBackground(ArcadeTheme.background());
        setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(ArcadeTheme.line()),
            BorderFactory.createMatteBorder(5, 5, 5, 5, ArcadeTheme.surface())));
        repaint();
    }

    void drawNextBoard(GameSnapshot.Piece piece) {
        drawPiece(piece);
    }

    void drawPiece(GameSnapshot.Piece piece) {
        this.piece = piece;
        repaint();
    }

    GameSnapshot.Piece piece() {
        return piece;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            if (piece == null) return;

            Insets insets = getInsets();
            int availableWidth = getWidth() - insets.left - insets.right;
            int availableHeight = getHeight() - insets.top - insets.bottom;
            if (availableWidth <= 0 || availableHeight <= 0) return;

            int cell = Math.min(availableWidth / GRID_SIZE, availableHeight / GRID_SIZE);
            int left = insets.left + Math.max(0, (availableWidth - cell * GRID_SIZE) / 2);
            int top = insets.top + Math.max(0, (availableHeight - cell * GRID_SIZE) / 2);
            g.setColor(new Color(8, 14, 32));
            g.fillRoundRect(left, top, cell * GRID_SIZE, cell * GRID_SIZE, cell / 2, cell / 2);
            g.setColor(new Color(39, 58, 98, 120));
            for (int x = 1; x < GRID_SIZE; x++) g.drawLine(left + x * cell, top, left + x * cell, top + GRID_SIZE * cell);
            for (int y = 1; y < GRID_SIZE; y++) g.drawLine(left, top + y * cell, left + GRID_SIZE * cell, top + y * cell);
            drawPiece(g, left, top, cell);
        } finally {
            g.dispose();
        }
    }

    private void drawPiece(Graphics2D g, int left, int top, int tileSize) {
        List<List<GameSnapshot.Cell>> cells = piece.cells();
        for (int row = 0; row < cells.size(); row++) {
            for (int column = 0; column < cells.get(row).size(); column++) {
                GameSnapshot.Cell cell = cells.get(row).get(column);
                if (cell == null) continue;
                int x = left + (column + (GRID_SIZE - cells.get(row).size()) / 2) * tileSize;
                int y = top + (row + (GRID_SIZE - cells.size()) / 2) * tileSize;
                drawTile(g, itemColor(cell), x, y, tileSize, cell.text());
            }
        }
    }

    private static Color itemColor(GameSnapshot.Cell cell) {
        Color base = switch (cell.text()) {
            case "B" -> new Color(0x964B00);
            case "C" -> new Color(0x38C9D8);
            case "L" -> new Color(0xFFB84D);
            default -> new Color(cell.argb(), true);
        };
        return changeColor(base);
    }

    private static void drawTile(Graphics2D g, Color color, int x, int y, int size, String marker) {
        int inset = Math.max(1, size / 14);
        g.setColor(new Color(0, 0, 0, 90));
        g.fillRoundRect(x + inset, y + inset + Math.max(1, size / 12), size - inset * 2, size - inset * 2, size / 4, size / 4);
        g.setColor(color);
        g.fillRoundRect(x + inset, y + inset, size - inset * 2, size - inset * 2, size / 4, size / 4);
        g.setColor(new Color(255, 255, 255, 85));
        g.fillRoundRect(x + size / 5, y + size / 8, size * 3 / 5, Math.max(2, size / 10), size / 12, size / 12);
        if (!marker.isEmpty() && !"O".equals(marker)) {
            g.setColor(new Color(255, 255, 255, 225));
            g.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.BOLD, Math.max(10, size / 2)));
            java.awt.FontMetrics metrics = g.getFontMetrics();
            g.drawString(marker, x + (size - metrics.stringWidth(marker)) / 2,
                y + (size - metrics.getHeight()) / 2 + metrics.getAscent());
        }
    }
}
