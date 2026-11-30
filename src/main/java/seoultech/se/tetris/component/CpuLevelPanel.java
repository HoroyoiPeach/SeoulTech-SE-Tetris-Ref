package seoultech.se.tetris.component;

import java.util.function.Consumer;

/** Chooses only the computer opponent's strength after a CPU battle mode is selected. */
final class CpuLevelPanel extends BattleChoicePanel {
    CpuLevelPanel(Consumer<CpuLevel> start, Runnable back) {
        super("CPU LEVEL", "cpuLevelHint", CpuLevel.NORMAL.ordinal(), back);
        for (CpuLevel level : CpuLevel.values()) {
            addChoice(level.name(), () -> start.accept(level), () -> showHint(level))
                .setName("cpuLevel." + level.name());
        }
        addChoice("BACK", back, () -> hint.setText("RETURN TO GAME MODE")).setName("cpuLevel.BACK");
        showHint(CpuLevel.NORMAL);
    }

    private void showHint(CpuLevel level) {
        hint.setText(switch (level) {
            case EASY -> "EASY · SLOWER · NO HOLD";
            case NORMAL -> "NORMAL · BALANCED CPU";
            case HARD -> "HARD · FASTER · NEXT PIECE LOOKAHEAD";
        });
    }

    void focusDefault() {
        focusChoice(CpuLevel.NORMAL.ordinal());
    }
}
