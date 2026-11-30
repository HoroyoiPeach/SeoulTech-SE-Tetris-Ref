package seoultech.se.tetris.component;

import java.util.Locale;
import java.util.function.Consumer;
import seoultech.se.tetris.GameMode;

final class LocalBattleModePanel extends BattleChoicePanel {
    LocalBattleModePanel(Consumer<GameMode> start, Runnable back) {
        this(start, back, false);
    }

    LocalBattleModePanel(Consumer<GameMode> start, Runnable back, boolean computerOpponent) {
        super(computerOpponent ? "CPU BATTLE" : "LOCAL BATTLE", "battleModeHint", 0, back);
        for (GameMode mode : GameMode.values()) {
            addChoice(mode.displayName().toUpperCase(Locale.ROOT), () -> start.accept(mode),
                () -> showRule(mode));
        }
        addChoice("BACK", back, () -> hint.setText("RETURN TO MAIN MENU"));
        showRule(GameMode.CLASSIC);
    }

    private void showRule(GameMode mode) {
        hint.setText(switch (mode) {
            case ITEM -> "ITEM · 10 LINES PER ITEM";
            case ITEM_RUSH -> "ITEM RUSH · 3 LINES PER ITEM";
            case TIME_LIMIT -> "HIGH SCORE WINS AT TIMEOUT";
            case CLASSIC -> "CLASSIC · STANDARD BATTLE RULES";
        });
    }
}
