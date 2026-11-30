package seoultech.se.tetris.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import javax.swing.JLabel;
import org.junit.jupiter.api.Test;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.game.GameCommand;

class HoldPreviewUiTest {
    @Test
    void singlePlayerPublishesHeldPieceAndAvailabilityInItsDedicatedPreview() throws Exception {
        ExistingFeatureFixture.onEdt(() -> {
            try (ControllerFixture fixture = new ControllerFixture(GameMode.CLASSIC)) {
                fixture.game.startGame();
                fixture.controller.refreshSnapshot();
                Nextblockpanel hold = named(fixture.game, "holdPreview", Nextblockpanel.class);
                Nextblockpanel next = named(fixture.game, "nextPreview", Nextblockpanel.class);
                JLabel title = label(fixture.game, "HOLD · "
                    + KeyEvent.getKeyText(Maincontainer.HOLD).toUpperCase(java.util.Locale.ROOT));
                assertNull(hold.piece());
                assertTrue(title.isShowing() || title.getParent() == fixture.game);
                assertEquals(next.getWidth(), next.getHeight());
                assertEquals(hold.getWidth(), hold.getHeight());
                assertTrue(next.getY() + next.getHeight() <= hold.getY());
                assertTrue(hold.getY() + hold.getHeight() <= fixture.owner.getConfiguredHeight());

                fixture.engine.handle(GameCommand.HOLD);
                fixture.controller.refreshSnapshot();

                assertEquals(fixture.controller.snapshot().held(), hold.piece());
                assertEquals("HOLD · USED", label(fixture.game, "HOLD · USED").getText());
            }
            return null;
        });
    }

    @Test
    void battleViewsPublishIndependentHeldPieces() throws Exception {
        ExistingFeatureFixture.onEdt(() -> {
            try (ControllerFixture first = new ControllerFixture(GameMode.CLASSIC);
                    ControllerFixture second = new ControllerFixture(GameMode.CLASSIC)) {
                first.game.startGame();
                second.game.startGame();
                first.engine.handle(GameCommand.HOLD);

                BattlePlayerView firstView = BattlePlayerView.local("PLAYER 1", "player1");
                BattlePlayerView secondView = new BattlePlayerView("OPPONENT", "opponent");
                firstView.show(first.engine.snapshot(), java.util.List.of());
                secondView.show(second.engine.snapshot(), java.util.List.of());

                assertEquals(first.engine.snapshot().held(),
                    named(firstView, "player1Hold", Nextblockpanel.class).piece());
                assertNull(named(secondView, "opponentHold", Nextblockpanel.class).piece());
                assertEquals("HOLD · USED", label(firstView, "HOLD · USED").getText());
                assertEquals("HOLD", label(secondView, "HOLD").getText());
            }
            return null;
        });
    }

    private static JLabel label(Container root, String text) {
        return find(root, JLabel.class, candidate -> text.equals(candidate.getText()));
    }

    private static <T extends Component> T named(Container root, String name, Class<T> type) {
        return find(root, type, candidate -> name.equals(candidate.getName()));
    }

    private static <T extends Component> T find(Container root, Class<T> type,
            java.util.function.Predicate<T> predicate) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && predicate.test(type.cast(child))) return type.cast(child);
            if (child instanceof Container nested) {
                T found = findOrNull(nested, type, predicate);
                if (found != null) return found;
            }
        }
        throw new AssertionError(type.getSimpleName() + " not found");
    }

    private static <T extends Component> T findOrNull(Container root, Class<T> type,
            java.util.function.Predicate<T> predicate) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && predicate.test(type.cast(child))) return type.cast(child);
            if (child instanceof Container nested) {
                T found = findOrNull(nested, type, predicate);
                if (found != null) return found;
            }
        }
        return null;
    }
}
