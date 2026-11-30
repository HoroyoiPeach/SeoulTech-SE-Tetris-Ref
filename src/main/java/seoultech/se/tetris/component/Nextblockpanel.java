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
                drawTile(g, changeColor(new Color(cell.argb(), true)), x, y, tileSize, cell.text());
            }
        }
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
            g.setColor(new Color(255, 255, 255, 210));
            g.setStroke(new java.awt.BasicStroke(Math.max(1.2f, size / 16f), java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            int cx = x + size / 2, cy = y + size / 2;
            if ("B".equals(marker)) { g.drawOval(cx - size / 5, cy - size / 5, size * 2 / 5, size * 2 / 5); g.drawLine(cx + size / 6, cy - size / 4, cx + size / 3, cy - size / 3); }
            else if ("C".equals(marker)) { g.drawOval(cx - size / 5, cy - size / 5, size * 2 / 5, size * 2 / 5); g.drawLine(cx, cy - size / 3, cx, cy + size / 3); }
            else if ("L".equals(marker)) { g.drawLine(cx - size / 4, cy - size / 4, cx - size / 4, cy + size / 4); g.drawLine(cx - size / 4, cy + size / 4, cx + size / 4, cy + size / 4); }
            else if ("P".equals(marker)) { g.drawLine(cx - size / 4, cy, cx + size / 4, cy); g.drawLine(cx, cy - size / 4, cx, cy + size / 4); }
        }
    }
}
