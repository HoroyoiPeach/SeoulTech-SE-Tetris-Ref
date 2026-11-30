package seoultech.se.tetris.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import seoultech.se.tetris.Difficulty;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.game.GamePhase;
import seoultech.se.tetris.game.GameSnapshot;

class BoardRenderingTest {
    private static final int IMAGE_WIDTH = 360;
    private static final int IMAGE_HEIGHT = 640;

    @Test
    void overlappingGhostNeverChangesActiveCellsButNonOverlappingGhostRemainsVisible()
            throws Exception {
        ExistingFeatureFixture.onEdt(() -> {
            Board board = new Board();
            board.setSize(IMAGE_WIDTH, IMAGE_HEIGHT);
            GameSnapshot withGhost = crossAtBottom(18);
            GameSnapshot withoutGhost = crossAtBottom(null);

            board.showSnapshot(withGhost);
            BufferedImage ghostImage = render(board);
            board.showSnapshot(withoutGhost);
            BufferedImage activeOnlyImage = render(board);

            for (int y = 17; y <= 18; y++) {
                for (int x = 3; x <= 4; x++) {
                    assertEquals(0, differentPixelsInCell(board, ghostImage, activeOnlyImage, x, y),
                        "active P cell must not retain pixels from the overlapping ghost");
                }
            }
            assertTrue(differentPixelsInCell(board, ghostImage, activeOnlyImage, 3, 19) > 4,
                "the non-overlapping bottom ghost cell must remain visible");
            assertTrue(differentPixelsInCell(board, ghostImage, activeOnlyImage, 4, 19) > 4,
                "the non-overlapping bottom ghost cell must remain visible");
            return null;
        });
    }

    @Test
    void columnAndCrossItemEffectsRenderIdenticallyToLineClearHighlights() throws Exception {
        ExistingFeatureFixture.onEdt(() -> {
            Board board = new Board();
            board.setSize(IMAGE_WIDTH, IMAGE_HEIGHT);

            // Reference: normal line-clear highlight on row 10
            GameSnapshot rowHighlight = new GameSnapshot(10, 20, GameMode.ITEM, Difficulty.NORMAL,
                GamePhase.ACTIVE, false, emptyBoard(), null, null, null, null, null,
                0, 0, 1, 1_000_000_000L, List.of(10), null);
            board.showSnapshot(rowHighlight);
            BufferedImage highlightRef = render(board);

            // Reference: plain empty board (no highlight)
            GameSnapshot plain = new GameSnapshot(10, 20, GameMode.ITEM, Difficulty.NORMAL,
                GamePhase.ACTIVE, false, emptyBoard(), null, null, null, null, null,
                0, 0, 1, 1_000_000_000L, List.of(), null);
            board.showSnapshot(plain);
            BufferedImage plainRef = render(board);

            // 0) RowBlock effect on row 10
            List<GameSnapshot.OverlayCell> rowCells = new ArrayList<>();
            for (int x = 0; x < 10; x++) {
                rowCells.add(new GameSnapshot.OverlayCell(x, 10, x == 5 ? " " : "O", 0xffffffff));
            }
            GameSnapshot rowEffect = new GameSnapshot(10, 20, GameMode.ITEM, Difficulty.NORMAL,
                GamePhase.RESOLVING, false, emptyBoard(), null, null, null, null, null,
                0, 0, 1, 1_000_000_000L, List.of(), new GameSnapshot.Effect("ROW", 1, rowCells));
            board.showSnapshot(rowEffect);
            BufferedImage rowImage = render(board);

            for (int x = 0; x < 10; x++) {
                assertEquals(0, differentInteriorPixelsInCell(board, rowImage, highlightRef, x, 10),
                    "ROW effect cell (" + x + ", 10) must match drawHighlights white highlight");
            }
            assertEquals(0, differentInteriorPixelsInCell(board, rowImage, plainRef, 0, 0),
                "cells outside ROW effect must remain unchanged");

            // 1) ColumnBlock effect on column 4
            List<GameSnapshot.OverlayCell> columnCells = new ArrayList<>();
            for (int y = 0; y < 20; y++) {
                columnCells.add(new GameSnapshot.OverlayCell(4, y, y == 10 ? " " : "O", 0xffffffff));
            }
            GameSnapshot columnEffect = new GameSnapshot(10, 20, GameMode.ITEM, Difficulty.NORMAL,
                GamePhase.RESOLVING, false, emptyBoard(), null, null, null, null, null,
                0, 0, 1, 1_000_000_000L, List.of(), new GameSnapshot.Effect("COLUMN", 1, columnCells));
            board.showSnapshot(columnEffect);
            BufferedImage columnImage = render(board);

            assertEquals(0, differentInteriorPixelsInCell(board, columnImage, highlightRef, 4, 10),
                "COLUMN effect cell must match drawHighlights white highlight");
            assertEquals(0, differentInteriorPixelsInCell(board, columnImage, plainRef, 0, 10),
                "cells outside COLUMN effect must remain unchanged");

            // 2) CrossBlock effect on rows 10..11 and columns 4..5
            List<GameSnapshot.OverlayCell> crossCells = new ArrayList<>();
            for (int y = 0; y < 20; y++) {
                for (int x = 0; x < 10; x++) {
                    if ((y == 10 || y == 11) || (x == 4 || x == 5)) {
                        crossCells.add(new GameSnapshot.OverlayCell(x, y, "O", 0xffffffff));
                    }
                }
            }
            GameSnapshot crossEffect = new GameSnapshot(10, 20, GameMode.ITEM, Difficulty.NORMAL,
                GamePhase.RESOLVING, false, emptyBoard(), null, null, null, null, null,
                0, 0, 1, 1_000_000_000L, List.of(), new GameSnapshot.Effect("CROSS", 1, crossCells));
            board.showSnapshot(crossEffect);
            BufferedImage crossImage = render(board);

            for (int x = 0; x < 10; x++) {
                assertEquals(0, differentInteriorPixelsInCell(board, crossImage, highlightRef, x, 10),
                    "CROSS row cell (" + x + ", 10) must match drawHighlights white highlight");
            }
            assertEquals(0, differentInteriorPixelsInCell(board, crossImage, columnImage, 4, 3),
                "CROSS column cell (4, 3) must match COLUMN white highlight");
            assertEquals(0, differentInteriorPixelsInCell(board, crossImage, plainRef, 0, 0),
                "cells outside CROSS effect must remain unchanged");
            return null;
        });
    }

    private static GameSnapshot crossAtBottom(Integer ghostY) {
        GameSnapshot.Cell purpleP = new GameSnapshot.Cell(1, "P", 0xffb04cff);
        List<List<GameSnapshot.Cell>> pieceCells = List.of(
            List.of(purpleP, purpleP), List.of(purpleP, purpleP));
        return new GameSnapshot(10, 20, GameMode.ITEM, Difficulty.NORMAL, GamePhase.ACTIVE,
            false, emptyBoard(), new GameSnapshot.Piece("Cross", pieceCells), null,
            3, 17, ghostY, 0, 0, 1, 1_000_000_000L, List.of(), null);
    }

    private static List<List<GameSnapshot.Cell>> emptyBoard() {
        ArrayList<List<GameSnapshot.Cell>> rows = new ArrayList<>(20);
        for (int row = 0; row < 20; row++) {
            rows.add(new ArrayList<>(Collections.nCopies(10, null)));
        }
        return rows;
    }

    private static BufferedImage render(Board board) {
        BufferedImage image = new BufferedImage(IMAGE_WIDTH, IMAGE_HEIGHT,
            BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            board.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static int differentInteriorPixelsInCell(Board board, BufferedImage first,
            BufferedImage second, int boardX, int boardY) {
        FontMetrics metrics = board.getFontMetrics(new Font("Monospaced", Font.BOLD, 100));
        Insets insets = board.getInsets();
        int lineHeight = (int) (metrics.getHeight() * 0.8);
        double scaleX = (double) (board.getWidth() - insets.left - insets.right)
            / metrics.stringWidth(" ".repeat(12));
        double scaleY = (double) (board.getHeight() - insets.top - insets.bottom)
            / (lineHeight * 22);
        int textColumn = boardX + 1;
        int textRow = boardY + 1;
        int left = insets.left
            + (int) Math.ceil(textColumn * metrics.stringWidth(" ") * scaleX) + 1;
        int right = insets.left
            + (int) Math.floor((textColumn + 1) * metrics.stringWidth(" ") * scaleX) - 1;
        int top = insets.top + (int) Math.ceil(textRow * lineHeight * scaleY) + 1;
        int bottom = insets.top + (int) Math.floor((textRow + 1) * lineHeight * scaleY) - 1;
        assertTrue(right > left && bottom > top, "cell interior must be non-empty");
        int different = 0;
        for (int y = Math.max(0, top); y < Math.min(first.getHeight(), bottom); y++) {
            for (int x = Math.max(0, left); x < Math.min(first.getWidth(), right); x++) {
                if (first.getRGB(x, y) != second.getRGB(x, y)) different++;
            }
        }
        return different;
    }

    private static int differentPixelsInCell(Board board, BufferedImage first,
            BufferedImage second, int boardX, int boardY) {
        FontMetrics metrics = board.getFontMetrics(new Font("Monospaced", Font.BOLD, 100));
        Insets insets = board.getInsets();
        int lineHeight = (int) (metrics.getHeight() * 0.8);
        double scaleX = (double) (board.getWidth() - insets.left - insets.right)
            / metrics.stringWidth(" ".repeat(12));
        double scaleY = (double) (board.getHeight() - insets.top - insets.bottom)
            / (lineHeight * 22);
        int textColumn = boardX + 1;
        int textRow = boardY + 1;
        int left = insets.left
            + (int) Math.floor(textColumn * metrics.stringWidth(" ") * scaleX);
        int right = insets.left
            + (int) Math.ceil((textColumn + 1) * metrics.stringWidth(" ") * scaleX);
        int top = insets.top + (int) Math.floor(textRow * lineHeight * scaleY);
        int bottom = insets.top + (int) Math.ceil((textRow + 1) * lineHeight * scaleY);
        int different = 0;
        for (int y = Math.max(0, top); y < Math.min(first.getHeight(), bottom); y++) {
            for (int x = Math.max(0, left); x < Math.min(first.getWidth(), right); x++) {
                if (first.getRGB(x, y) != second.getRGB(x, y)) different++;
            }
        }
        return different;
    }
}
