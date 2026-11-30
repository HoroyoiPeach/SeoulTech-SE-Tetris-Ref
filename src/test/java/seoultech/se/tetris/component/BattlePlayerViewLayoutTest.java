package seoultech.se.tetris.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.Rectangle;
import java.util.stream.Stream;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import seoultech.se.tetris.game.MatchOutcome;

class BattlePlayerViewLayoutTest {
    @Test
    void outcomeStaysCenteredInsideEachBoardWhenResizedAndClearsForRematch() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (BattlePlayerView view : new BattlePlayerView[] {
                    BattlePlayerView.local("PLAYER 1", "test"), new BattlePlayerView("YOU", "test")}) {
                Board board = named(view, "testBoard", Board.class);
                JLabel result = named(view, "testResult", JLabel.class);
                assertFalse(result.isVisible());
                view.showOutcome(MatchOutcome.REMOTE_WIN, true);
                for (int width : new int[]{160, 320, 560}) {
                    view.setSize(width, 520);
                    layoutTree(view);
                    assertTrue(result.isVisible());
                    assertEquals("LOSE", result.getText());
                    assertTrue(result.getWidth() >= result.getPreferredSize().width);
                    Rectangle area = SwingUtilities.convertRectangle(result.getParent(), result.getBounds(), board);
                    assertTrue(new Rectangle(board.getSize()).contains(area));
                    assertEquals(board.getWidth() / 2.0, area.getCenterX(), 1);
                    assertEquals(board.getHeight() / 2.0, area.getCenterY(), 1);
                }
                view.showOutcome(MatchOutcome.REMOTE_WIN, false);
                assertEquals("WIN", result.getText());
                view.showOutcome(MatchOutcome.DRAW, false);
                assertEquals("DRAW", result.getText());
                view.showOutcome(null, false);
                assertFalse(result.isVisible());
            }
        });
    }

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
        Nextblockpanel hold = named(view, "ownHold", Nextblockpanel.class);
        assertEquals(hold.getWidth(), hold.getHeight());
        JLabel score = named(view, "ownScore", JLabel.class);
        assertEquals("0", score.getText());
        assertEquals(18, score.getFont().getSize());
        assertEquals(Font.MONOSPACED, score.getFont().getFamily());
        assertEquals(SwingConstants.RIGHT, score.getHorizontalAlignment());
        IncomingAttackPanel incoming = find(view, IncomingAttackPanel.class);
        assertEquals(incoming.getPreferredSize().height, incoming.getHeight(),
            "incoming outline must stop after its ten-row preview");
        assertTrue(incoming.getY() + incoming.getHeight() <= incoming.getParent().getHeight(),
            "next, hold, score and incoming areas must all remain inside the sidebar");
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

            assertEquals(BattleChrome.cyan(), score.getForeground());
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
        Nextblockpanel hold = named(view, "player1Hold", Nextblockpanel.class);
        IncomingAttackPanel incoming = find(view, IncomingAttackPanel.class);
        assertEquals(180, board.getPreferredSize().width);
        assertEquals(330, board.getPreferredSize().height);
        assertEquals(33.0 / 58.0, (double) board.getWidth() / board.getHeight(), 0.01);
        assertEquals(preview.getWidth(), preview.getHeight(),
            "local NEXT preview must remain square instead of stretching with the HUD");
        assertEquals(hold.getWidth(), hold.getHeight(),
            "local HOLD preview must remain square instead of stretching with the HUD");
        Container information = incoming.getParent();
        assertTrue(information.getY() >= board.getParent().getY() + board.getHeight(),
            "narrow local NEXT preview must remain below the board");
        assertEquals(preview.getParent().getParent().getParent(), information);
    }

    @Test
    void wideLocalBattleMovesHudBesideBoardAndUsesTheAvailableHeight() throws Exception {
        BattlePlayerView view = BattlePlayerView.local("PLAYER 1", "player1");

        SwingUtilities.invokeAndWait(() -> {
            view.setSize(560, 820);
            layoutTree(view);
        });

        Board board = find(view, Board.class);
        IncomingAttackPanel incoming = find(view, IncomingAttackPanel.class);
        assertTrue(incoming.getParent().getX() >= board.getParent().getX() + board.getWidth(),
            "wide local HUD should sit beside the board");
        assertTrue(board.getHeight() > 650, "wide local board should use the taller battle viewport");
        assertEquals(33.0 / 58.0, (double) board.getWidth() / board.getHeight(), 0.01);
    }

    @Test
    void firstLayoutAlreadyUsesScaledHudGeometry() throws Exception {
        BattlePlayerView view = BattlePlayerView.local("CPU", "player2");
        Rectangle[] layouts = new Rectangle[2];

        SwingUtilities.invokeAndWait(() -> {
            view.setSize(560, 820);
            layoutTree(view);
            Board board = find(view, Board.class);
            layouts[0] = SwingUtilities.convertRectangle(
                board.getParent(), board.getBounds(), view);
            layoutTree(view);
            layouts[1] = SwingUtilities.convertRectangle(
                board.getParent(), board.getBounds(), view);
        });

        assertEquals(layouts[0], layouts[1],
            "the board must not jump after scaled HUD fonts trigger a second layout");
    }

    @ParameterizedTest
    @MethodSource("boundarySizes")
    void everyBattleBoardAndPreviewKeepTheirRatiosAtResizeBoundaries(
            boolean local, int width, int height) throws Exception {
        BattlePlayerView view = local
            ? BattlePlayerView.local("PLAYER 1", "player1")
            : new BattlePlayerView("YOU", "own");

        SwingUtilities.invokeAndWait(() -> {
            view.setSize(width, height);
            layoutTree(view);
        });

        Board board = find(view, Board.class);
        Nextblockpanel preview = find(view, Nextblockpanel.class);
        Nextblockpanel hold = named(view, local ? "player1Hold" : "ownHold", Nextblockpanel.class);
        assertTrue(board.getWidth() > 0 && board.getHeight() > 0);
        assertTrue(preview.getWidth() > 0 && preview.getHeight() > 0);
        assertTrue(hold.getWidth() > 0 && hold.getHeight() > 0);
        assertEquals(33.0 / 58.0, (double) board.getWidth() / board.getHeight(), 0.015);
        assertEquals(1.0, (double) preview.getWidth() / preview.getHeight(), 0.015);
        assertEquals(1.0, (double) hold.getWidth() / hold.getHeight(), 0.015);
        assertContained(view, board);
        assertContained(view, preview);
        assertContained(view, hold);
    }

    private static Stream<Arguments> boundarySizes() {
        return Stream.of(
            Arguments.of(false, 160, 360),
            Arguments.of(false, 480, 520),
            Arguments.of(false, 720, 820),
            Arguments.of(true, 180, 420),
            Arguments.of(true, 320, 620),
            Arguments.of(true, 560, 820));
    }

    private static void assertContained(Container root, Component child) {
        int right = 0;
        int bottom = 0;
        Component current = child;
        while (current != root) {
            right += current.getX();
            bottom += current.getY();
            current = current.getParent();
        }
        assertTrue(right >= 0 && bottom >= 0);
        assertTrue(right + child.getWidth() <= root.getWidth());
        assertTrue(bottom + child.getHeight() <= root.getHeight());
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
