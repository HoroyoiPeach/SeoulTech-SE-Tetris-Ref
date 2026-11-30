package seoultech.se.tetris.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import seoultech.se.tetris.attack.AttackRow;

class BattlePlayerViewLayoutTest {
    @Test
    void boardKeepsNormalGameProportionsInWideBattleColumn() throws Exception {
        BattlePlayerView view = new BattlePlayerView("YOU", "own");

        SwingUtilities.invokeAndWait(() -> {
            view.setSize(480, 520);
            layoutTree(view);
        });

        Board board = find(view, Board.class);
        assertEquals(33.0 / 58.0, (double) board.getWidth() / board.getHeight(), 0.01);
        assertTrue(board.getWidth() < 300, "wide P2P columns must not stretch the board horizontally");
        assertTrue(board.getHeight() <= 520);
        Nextblockpanel preview = find(view, Nextblockpanel.class);
        assertEquals(preview.getWidth(), preview.getHeight());
        JLabel score = named(view, "ownScore", JLabel.class);
        assertEquals("0", score.getText());
        assertEquals(18, score.getFont().getSize());
        assertEquals(Font.MONOSPACED, score.getFont().getFamily());
        assertEquals(SwingConstants.RIGHT, score.getHorizontalAlignment());
        IncomingAttackPanel incoming = find(view, IncomingAttackPanel.class);
        assertEquals(incoming.getPreferredSize().height, incoming.getHeight(),
            "incoming outline must stop after its ten-row preview");
        assertTrue(incoming.getY() + incoming.getHeight() < incoming.getParent().getHeight(),
            "unused sidebar space must remain outside the incoming outline");
    }

    @Test
    void boardShrinksWithoutChangingProportionsOnSmallDisplays() throws Exception {
        BattlePlayerView view = new BattlePlayerView("YOU", "own");

        SwingUtilities.invokeAndWait(() -> {
            view.setSize(160, 360);
            layoutTree(view);
        });

        Board board = find(view, Board.class);
        assertTrue(board.getWidth() <= 160);
        assertTrue(board.getHeight() <= 360);
        assertEquals(33.0 / 58.0, (double) board.getWidth() / board.getHeight(), 0.01);
        IncomingAttackPanel incoming = find(view, IncomingAttackPanel.class);
        assertEquals(incoming.getPreferredSize().height, incoming.getHeight(),
            "the attack indicator has priority when the sidebar is short");
    }

    @Test
    void refreshThemeReappliesPaletteWithoutRebuildingTheView() throws Exception {
        String previous = Maincontainer.colorPalette;
        try {
            Maincontainer.colorPalette = "Normal";
            BattlePlayerView view = new BattlePlayerView("YOU", "own");
            JLabel score = named(view, "ownScore", JLabel.class);
            Color normal = score.getForeground();

            Maincontainer.colorPalette = "Tritanopia";
            SwingUtilities.invokeAndWait(view::refreshTheme);

            assertEquals(Maincontainer.changeColor(Color.RED), score.getForeground());
            assertTrue(!normal.equals(score.getForeground()));
        } finally {
            Maincontainer.colorPalette = previous;
        }
    }

    @Test
    void localBattleKeepsItsOriginalBoardAndBottomInformationLayout() throws Exception {
        BattlePlayerView view = BattlePlayerView.local("PLAYER 1", "player1");

        SwingUtilities.invokeAndWait(() -> {
            view.setSize(240, 520);
            layoutTree(view);
        });

        Board board = find(view, Board.class);
        Nextblockpanel preview = find(view, Nextblockpanel.class);
        IncomingAttackPanel incoming = find(view, IncomingAttackPanel.class);
        assertSame(view, board.getParent(), "local board must remain the direct center component");
        assertEquals(180, board.getPreferredSize().width);
        assertEquals(330, board.getPreferredSize().height);
        Container information = incoming.getParent();
        assertSame(view, information.getParent());
        assertTrue(information.getY() >= board.getY() + board.getHeight(),
            "local NEXT preview must remain below the board");
        assertEquals(preview.getParent().getParent(), information);
    }

    @Test
    void incomingAttackPanelDrawsBlackBackgroundAndStacksBlocksFromBottom() throws Exception {
        String previous = Maincontainer.colorPalette;
        try {
            Maincontainer.colorPalette = "Normal";
            IncomingAttackPanel incoming = new IncomingAttackPanel("player1");
            SwingUtilities.invokeAndWait(() -> {
                incoming.setSize(120, 140);
                layoutTree(incoming);
                incoming.showRows(List.of(new AttackRow(new boolean[] {
                    true, true, true, true, false, true, true, true, true, true
                })));
            });

            assertEquals(Color.BLACK, incoming.getBackground());
            assertEquals(Color.BLACK, incoming.rows().getBackground());

            var rows = incoming.rows();
            BufferedImage image = new BufferedImage(rows.getWidth(), rows.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            try {
                rows.paint(g);
            } finally {
                g.dispose();
            }

            int black = Color.BLACK.getRGB();
            int topHalfNonBlack = 0;
            for (int y = 0; y < image.getHeight() / 2; y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if (image.getRGB(x, y) != black) topHalfNonBlack++;
                }
            }
            int bottomRowNonBlack = 0;
            for (int y = (image.getHeight() * 8) / 10; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if (image.getRGB(x, y) != black) bottomRowNonBlack++;
                }
            }
            assertEquals(0, topHalfNonBlack, "upper empty slots must remain black");
            assertTrue(bottomRowNonBlack > 0, "pending attack rows must render from the bottom");
        } finally {
            Maincontainer.colorPalette = previous;
        }
    }

    private static void layoutTree(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container nested) layoutTree(nested);
        }
    }

    private static <T> T find(Container root, Class<T> type) {
        T found = findOrNull(root, type);
        if (found != null) return found;
        throw new AssertionError(type.getSimpleName() + " not found");
    }

    private static <T extends Component> T named(Container root, String name, Class<T> type) {
        T found = findNamedOrNull(root, name, type);
        if (found != null) return found;
        throw new AssertionError(name + " not found");
    }

    private static <T extends Component> T findNamedOrNull(
            Container root, String name, Class<T> type) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && name.equals(child.getName())) return type.cast(child);
            if (child instanceof Container nested) {
                T found = findNamedOrNull(nested, name, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static <T> T findOrNull(Container root, Class<T> type) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container nested) {
                T found = findOrNull(nested, type);
                if (found != null) return found;
            }
        }
        return null;
    }
}
