package seoultech.se.tetris.component;

import static seoultech.se.tetris.component.Maincontainer.changeColor;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.BasicStroke;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import seoultech.se.tetris.game.GameSnapshot;

/** Renders immutable engine snapshots and contains no game rules or timers. */
public final class Board extends JComponent {
    private static final long serialVersionUID = 2434035659171694595L;
    private static final int BORDER_COLUMNS = 12;
    private static final int BORDER_ROWS = 22;
    private static final Color GHOST_COLOR = new Color(143, 164, 204);

    private transient GameSnapshot snapshot;

    public Board() {
        refreshTheme();
    }

    void refreshTheme() {
        setBackground(ArcadeTheme.background());
        setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(ArcadeTheme.line()),
            BorderFactory.createMatteBorder(5, 5, 5, 5, ArcadeTheme.surface())));
        repaint();
    }

    void showSnapshot(GameSnapshot snapshot) {
        this.snapshot = java.util.Objects.requireNonNull(snapshot, "snapshot");
        repaint();
    }

    GameSnapshot snapshot() {
        return snapshot;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            if (snapshot == null) return;

            Insets insets = getInsets();
            int availableWidth = getWidth() - insets.left - insets.right;
            int availableHeight = getHeight() - insets.top - insets.bottom;
            if (availableWidth <= 0 || availableHeight <= 0) return;

            int cell = Math.min(availableWidth / (snapshot.width() + 2),
                availableHeight / (snapshot.height() + 2));
            int boardWidth = (snapshot.width() + 2) * cell;
            int boardHeight = (snapshot.height() + 2) * cell;
            int left = insets.left + Math.max(0, (availableWidth - boardWidth) / 2);
            int top = insets.top + Math.max(0, (availableHeight - boardHeight) / 2);
            drawBoardBackground(g, left, top, boardWidth, boardHeight, cell);
            drawBorder(g, left, top, cell);
            drawFixedCells(g, left, top, cell);
            drawGhost(g, left, top, cell);
            drawCurrent(g, left, top, cell);
            drawEffect(g, left, top, cell);
            drawHighlights(g, left, top, cell);
        } finally {
            g.dispose();
        }
    }

    private void drawBoardBackground(Graphics2D g, int left, int top, int width, int height, int cell) {
        g.setColor(new Color(8, 14, 32));
        g.fillRoundRect(left, top, width, height, cell / 2, cell / 2);
        g.setColor(new Color(39, 58, 98, 150));
        g.setStroke(new BasicStroke(Math.max(1f, cell * .035f)));
        for (int x = 1; x <= snapshot.width(); x++) g.drawLine(left + x * cell, top + cell, left + x * cell, top + (snapshot.height() + 1) * cell);
        for (int y = 1; y <= snapshot.height(); y++) g.drawLine(left + cell, top + y * cell, left + (snapshot.width() + 1) * cell, top + y * cell);
    }

    private void drawBorder(Graphics2D g, int left, int top, int cell) {
        for (int x = 0; x < snapshot.width() + 2; x++) { drawTile(g, ArcadeTheme.line(), left + x * cell, top, cell, ""); drawTile(g, ArcadeTheme.line(), left + x * cell, top + (snapshot.height() + 1) * cell, cell, ""); }
        for (int y = 1; y <= snapshot.height(); y++) { drawTile(g, ArcadeTheme.line(), left, top + y * cell, cell, ""); drawTile(g, ArcadeTheme.line(), left + (snapshot.width() + 1) * cell, top + y * cell, cell, ""); }
    }

    private void drawFixedCells(Graphics2D g, int left, int top, int cell) {
        List<List<GameSnapshot.Cell>> rows = snapshot.fixedCells();
        for (int row = 0; row < rows.size(); row++) {
            for (int column = 0; column < rows.get(row).size(); column++) {
                drawCell(g, rows.get(row).get(column), column, row, left, top, cell);
            }
        }
    }

    private void drawGhost(Graphics2D g, int left, int top, int cell) {
        if (snapshot.current() == null || snapshot.x() == null || snapshot.ghostY() == null) return;
        List<List<GameSnapshot.Cell>> cells = snapshot.current().cells();
        for (int row = 0; row < cells.size(); row++) {
            for (int column = 0; column < cells.get(row).size(); column++) {
                if (cells.get(row).get(column) == null) continue;
                int boardX = snapshot.x() + column;
                int boardY = snapshot.ghostY() + row;
                if (cellOccupied(boardX, boardY) || activeCellOccupied(boardX, boardY)) continue;
                drawOutline(g, changeColor(GHOST_COLOR), left + (boardX + 1) * cell,
                    top + (boardY + 1) * cell + Math.max(2, cell / 8), cell);
            }
        }
    }

    private void drawCurrent(Graphics2D g, int left, int top, int cell) {
        if (snapshot.current() == null || snapshot.x() == null || snapshot.y() == null) return;
        List<List<GameSnapshot.Cell>> cells = snapshot.current().cells();
        for (int row = 0; row < cells.size(); row++) {
            for (int column = 0; column < cells.get(row).size(); column++) {
                drawCell(g, cells.get(row).get(column), snapshot.x() + column,
                    snapshot.y() + row, left, top, cell);
            }
        }
    }

    private void drawEffect(Graphics2D g, int left, int top, int size) {
        if (snapshot.effect() == null) return;
        for (GameSnapshot.OverlayCell cell : snapshot.effect().overlayCells()) {
            int x = left + (cell.x() + 1) * size;
            int y = top + (cell.y() + 1) * size;
            // A blank marker means that this cell has reached the expanding
            // deletion wave. Show that wave as a bright tile so the short
            // item animation remains visible before the engine commits the
            // actual deletion. Non-blank cells remain untouched.
            if (cell.text().isBlank()) {
                drawTile(g, new Color(255, 255, 255, 225), x, y, size, "");
            }
        }
    }

    private void drawHighlights(Graphics2D g, int left, int top, int cell) {
        if (snapshot.highlightedRows().isEmpty()) return;
        g.setColor(new Color(255, 255, 255, 160));
        for (int row : snapshot.highlightedRows()) {
            g.fillRoundRect(left + cell, top + (row + 1) * cell, snapshot.width() * cell, cell, cell / 4, cell / 4);
        }
    }

    private void drawCell(Graphics2D g, GameSnapshot.Cell cell, int boardX, int boardY,
            int left, int top, int size) {
        if (cell == null || boardX < 0 || boardX >= snapshot.width()
                || boardY < 0 || boardY >= snapshot.height()) return;
        drawTile(g, itemColor(cell), left + (boardX + 1) * size,
            top + (boardY + 1) * size, size, cell.text());
    }

    /** Item markers used to be stored with a white glyph color for the old text renderer. */
    private static Color itemColor(GameSnapshot.Cell cell) {
        Color base = switch (cell.text()) {
            case "B" -> new Color(0x964B00); // bomb
            case "C" -> new Color(0x38C9D8); // column clear
            case "L" -> new Color(0xFFB84D); // row clear
            default -> new Color(cell.argb(), true);
        };
        return changeColor(base);
    }

    private static void drawTile(Graphics2D g, Color color, int x, int y, int size, String marker) {
        int gap = Math.max(2, size / 12);
        int inset = Math.max(1, size / 18);
        g.setColor(new Color(0, 0, 0, 85)); g.fillRoundRect(x + inset, y + inset + gap, size - inset * 2, size - inset * 2, size / 4, size / 4);
        g.setColor(color); g.fillRoundRect(x + inset, y + inset, size - inset * 2, size - inset * 2, size / 4, size / 4);
        g.setColor(new Color(255, 255, 255, 85)); g.fillRoundRect(x + size / 5, y + size / 8, size * 3 / 5, Math.max(2, size / 10), size / 12, size / 12);
        if (!marker.isEmpty() && !"O".equals(marker)) {
            g.setColor(new Color(255, 255, 255, 225));
            g.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.BOLD, Math.max(10, size / 2)));
            java.awt.FontMetrics metrics = g.getFontMetrics();
            g.drawString(marker, x + (size - metrics.stringWidth(marker)) / 2,
                y + (size - metrics.getHeight()) / 2 + metrics.getAscent());
        }
    }

    private static void drawOutline(Graphics2D g, Color color, int x, int y, int size) {
        // Keep the ghost comfortably inside its cell so it never bleeds into a
        // neighbouring active tile at the scaled board edges.
        int inset = Math.max(3, size / 5);
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 150));
        g.setStroke(new BasicStroke(Math.max(1.5f, size / 16f)));
        g.drawRect(x + inset, y + inset, size - inset * 2, size - inset * 2);
    }

    private boolean cellOccupied(int x, int y) {
        return y >= 0 && y < snapshot.height() && x >= 0 && x < snapshot.width()
            && snapshot.fixedCells().get(y).get(x) != null;
    }

    private boolean activeCellOccupied(int x, int y) {
        if (snapshot.current() == null || snapshot.x() == null || snapshot.y() == null) return false;
        int localX = x - snapshot.x();
        int localY = y - snapshot.y();
        List<List<GameSnapshot.Cell>> cells = snapshot.current().cells();
        return localY >= 0 && localY < cells.size()
            && localX >= 0 && localX < cells.get(localY).size()
            && cells.get(localY).get(localX) != null;
    }

}
