package seoultech.se.tetris.component;

/** CPU opponent strength, independent from the board's falling-speed difficulty. */
enum CpuLevel {
    EASY(1_000),
    NORMAL(CpuOpponent.DEFAULT_DELAY_MILLIS),
    HARD(500);

    private final int delayMillis;

    CpuLevel(int delayMillis) {
        this.delayMillis = delayMillis;
    }

    int delayMillis() {
        return delayMillis;
    }
}
