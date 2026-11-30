package seoultech.se.tetris.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import seoultech.se.tetris.Difficulty;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.game.GameCommand;
import seoultech.se.tetris.game.GamePhase;
import seoultech.se.tetris.game.GameSnapshot;

class CpuOpponentTest {
    @Test
    void plannerCompletesAnAvailableLineThroughNormalCommands() {
        boolean[][] fixed = new boolean[20][10];
        for (int x = 4; x < 10; x++) fixed[19][x] = true;
        GameSnapshot snapshot = snapshot(fixed, piece("I", "####"), null, 3, 0, false);

        List<GameCommand> plan = CpuOpponent.plan(snapshot);

        assertEquals(List.of(GameCommand.LEFT, GameCommand.LEFT, GameCommand.LEFT,
            GameCommand.HARD_DROP), plan);
        assertEquals(1, CpuOpponent.bestPlacement(snapshot, snapshot.current()).clearedLines());
    }

    @Test
    void normalPiecesWithEmptyCellsCanRotateAndBeEvaluated() {
        GameSnapshot snapshot = snapshot(new boolean[20][10], piece("T", ".#.", "###"),
            null, 3, 0, false);

        CpuOpponent.Placement placement = CpuOpponent.bestPlacement(snapshot, snapshot.current());

        assertTrue(placement.rotations() >= 0 && placement.rotations() < 4);
        assertTrue(placement.x() >= 0);
        assertFalse(CpuOpponent.plan(snapshot).isEmpty());
    }

    @Test
    void fixedItemShapesNeverRequestAnImpossibleRotation() {
        for (GameSnapshot.Piece piece : List.of(
                piece("Anchor", ".##.", "####"),
                piece("Bomb", ".#.", "###", "###", "###"),
                piece("Cross", "##", "##"))) {
            GameSnapshot snapshot = snapshot(new boolean[20][10], piece, null, 3, 0, false);

            assertEquals(0, CpuOpponent.bestPlacement(snapshot, piece).rotations(), piece.kind());
            assertFalse(CpuOpponent.plan(snapshot).contains(GameCommand.ROTATE), piece.kind());
        }
    }

    @Test
    void rowAndColumnItemHostsKeepTheirNormalRotationCapability() {
        boolean[][] fixed = new boolean[20][10];
        for (int row = 16; row < 20; row++) {
            for (int column = 1; column < 10; column++) fixed[row][column] = true;
        }
        for (String kind : List.of("Row", "Column")) {
            GameSnapshot snapshot = snapshot(fixed, piece(kind, "####"), null, 3, 0, false);

            assertEquals(1, CpuOpponent.bestPlacement(snapshot, snapshot.current()).rotations(), kind);
            assertEquals(GameCommand.ROTATE, CpuOpponent.plan(snapshot).getFirst(), kind);
        }
    }

    @Test
    void plannerUsesHoldOnlyWhenTheAlternativeHasAMateriallyBetterBoard() {
        boolean[][] fixed = new boolean[20][10];
        for (int x = 1; x < 10; x++) fixed[19][x] = true;
        GameSnapshot snapshot = snapshot(fixed, piece("O", "##", "##"),
            piece("I", "#", "#", "#", "#"), 3, 0, true);

        assertEquals(List.of(GameCommand.HOLD), CpuOpponent.plan(snapshot));
        assertFalse(CpuOpponent.plan(snapshot, CpuLevel.EASY).contains(GameCommand.HOLD),
            "easy CPU must play its current piece without using hold");
    }

    @Test
    void cpuLevelsStayWithinTheRequiredHumanPacingRange() {
        GameSnapshot snapshot = snapshot(new boolean[20][10], piece("O", "##", "##"),
            null, 3, 0, false);

        CpuOpponent easy = new CpuOpponent(() -> snapshot, ignored -> {}, CpuLevel.EASY);
        CpuOpponent normal = new CpuOpponent(() -> snapshot, ignored -> {}, CpuLevel.NORMAL);
        CpuOpponent hard = new CpuOpponent(() -> snapshot, ignored -> {}, CpuLevel.HARD);

        assertEquals(1_000, easy.delayMillis());
        assertEquals(700, normal.delayMillis());
        assertEquals(500, hard.delayMillis());
        assertTrue(hard.delayMillis() >= 500 && easy.delayMillis() <= 1_000);
    }

    @Test
    void hardCpuChoosesASetupThatAccountsForTheNextPiece() {
        boolean[][] fixed = board(
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "###.#....#",
            "..###...##",
            "#.#.####.#",
            "#####..##.",
            ".##..#..##",
            "..#.##.#..",
            "##..#.###.",
            "#.........");
        GameSnapshot.Piece current = piece("I", "####");
        GameSnapshot snapshot = snapshot(fixed, current, piece("I", "####"), 3, 0, false);

        CpuOpponent.Placement normal = CpuOpponent.bestPlacement(snapshot, current);
        CpuOpponent.Placement hard = CpuOpponent.bestPlacementWithNext(snapshot, current);

        assertEquals(5, normal.x(), "normal CPU should retain the established one-piece planner");
        assertEquals(3, hard.x(), "hard CPU should prepare a better landing for the following I piece");
    }

    @Test
    void hardCpuDoesNotInventAKnownPieceAfterAnEmptyHold() {
        boolean[][] fixed = board(
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "..........",
            "####..#...",
            ".#.##....#",
            ".....#..##",
            "#...###...",
            "#..#..#.#.",
            "#...##..#.",
            "..###.#...");
        GameSnapshot snapshot = snapshot(fixed, piece("L", "#.", "#.", "##"),
            piece("T", ".#.", "###"), 3, 0, true);

        assertFalse(CpuOpponent.plan(snapshot, CpuLevel.HARD).contains(GameCommand.HOLD),
            "after an empty hold the newly generated NEXT is unknown and must not be simulated");
    }

    @Test
    void oneTickSendsExactlyOneCommandAndPauseSendsNone() {
        GameSnapshot active = snapshot(new boolean[20][10], piece("O", "##", "##"),
            null, 3, 0, false);
        GameSnapshot paused = new GameSnapshot(active.width(), active.height(), active.mode(),
            active.difficulty(), active.phase(), true, active.fixedCells(), active.current(), active.next(),
            active.held(), active.holdAvailable(), active.x(), active.y(), active.ghostY(), active.score(),
            active.clearedLines(), active.level(), active.dropIntervalNanos(), active.highlightedRows(), null);
        AtomicInteger sent = new AtomicInteger();
        java.util.concurrent.atomic.AtomicReference<GameSnapshot> state =
            new java.util.concurrent.atomic.AtomicReference<>(active);
        CpuOpponent cpu = new CpuOpponent(state::get, ignored -> sent.incrementAndGet(),
            CpuOpponent.DEFAULT_DELAY_MILLIS);

        cpu.start();
        cpu.tick();
        assertEquals(1, sent.get(), "a delayed wakeup must emit one human-sized action");
        state.set(paused);
        cpu.tick();
        assertEquals(1, sent.get());
        cpu.stop();
        assertFalse(cpu.isRunning());
        assertEquals(700, CpuOpponent.DEFAULT_DELAY_MILLIS);
    }

    @Test
    void everyTickReplansFromTheLatestBoardInsteadOfFinishingAStaleQueue() {
        GameSnapshot start = snapshot(new boolean[20][10], piece("I", "####"), null, 3, 0, false);
        boolean[][] changedBoard = new boolean[20][10];
        for (int x = 4; x < 10; x++) changedBoard[19][x] = true;
        GameSnapshot changed = snapshot(changedBoard, piece("I", "####"), null, 3, 0, false);
        java.util.concurrent.atomic.AtomicReference<GameSnapshot> state =
            new java.util.concurrent.atomic.AtomicReference<>(start);
        ArrayList<GameCommand> sent = new ArrayList<>();
        CpuOpponent cpu = new CpuOpponent(state::get, sent::add, CpuOpponent.DEFAULT_DELAY_MILLIS);

        cpu.start();
        cpu.tick();
        state.set(changed);
        cpu.tick();
        cpu.stop();

        assertEquals(GameCommand.LEFT, sent.get(1),
            "the second action must respond to the board that arrived after the first tick");
    }

    @Test
    void terminalSnapshotStopsTheCpuTimer() {
        GameSnapshot active = snapshot(new boolean[20][10], piece("O", "##", "##"),
            null, 3, 0, false);
        GameSnapshot ended = new GameSnapshot(active.width(), active.height(), active.mode(),
            active.difficulty(), GamePhase.GAME_OVER, false, active.fixedCells(), null, active.next(),
            active.held(), false, null, null, null, active.score(), active.clearedLines(),
            active.level(), active.dropIntervalNanos(), active.highlightedRows(), active.effect());
        CpuOpponent cpu = new CpuOpponent(() -> ended, ignored -> {}, CpuOpponent.DEFAULT_DELAY_MILLIS);

        cpu.start();
        cpu.tick();

        assertFalse(cpu.isRunning());
    }

    @Test
    void commandThatEndsTheGameStopsTheCpuBeforeAnotherTimerTick() {
        GameSnapshot active = snapshot(new boolean[20][10], piece("O", "##", "##"),
            null, 3, 0, false);
        GameSnapshot ended = new GameSnapshot(active.width(), active.height(), active.mode(),
            active.difficulty(), GamePhase.STOPPED, false, active.fixedCells(), null, active.next(),
            active.held(), false, null, null, null, active.score(), active.clearedLines(),
            active.level(), active.dropIntervalNanos(), active.highlightedRows(), active.effect());
        java.util.concurrent.atomic.AtomicReference<GameSnapshot> state =
            new java.util.concurrent.atomic.AtomicReference<>(active);
        AtomicInteger commands = new AtomicInteger();
        CpuOpponent cpu = new CpuOpponent(state::get, ignored -> {
            commands.incrementAndGet();
            state.set(ended);
        }, CpuOpponent.DEFAULT_DELAY_MILLIS);

        cpu.start();
        cpu.tick();
        cpu.tick();

        assertEquals(1, commands.get());
        assertFalse(cpu.isRunning());
    }

    @Test
    void panelGatesSecondPlayerKeysAndCpuLifecycle() throws Exception {
        ExistingFeatureFixture.onEdt(() -> {
            LocalBattlePanel panel = new LocalBattlePanel(Difficulty.NORMAL, 180,
                GameMode.CLASSIC, () -> {}, System::nanoTime, true);
            panel.startMatch();
            assertTrue(panel.isCpuRunning());
            int cpuX = panel.snapshot().second().x();
            int secondLeft = LocalBattleKeyBindings.configured().second().entrySet().stream()
                .filter(entry -> entry.getValue() == GameCommand.LEFT)
                .map(java.util.Map.Entry::getKey).findFirst().orElseThrow();
            panel.dispatchKey(secondLeft);
            assertEquals(cpuX, panel.snapshot().second().x(), "a player cannot steer the CPU board");

            panel.dispatchKey(Maincontainer.PAUSE);
            assertFalse(panel.isCpuRunning());
            panel.dispatchKey(Maincontainer.PAUSE);
            assertTrue(panel.isCpuRunning());
            panel.stopMatch();
            assertFalse(panel.isCpuRunning());
            panel.removeNotify();
            assertFalse(panel.isCpuRunning());
            return null;
        });
    }

    @Test
    void timeLimitResultStopsCpuBeforePublishingGameOver() throws Exception {
        AtomicLong clock = new AtomicLong();
        ExistingFeatureFixture.onEdt(() -> {
            LocalBattlePanel panel = new LocalBattlePanel(Difficulty.NORMAL, 1,
                GameMode.TIME_LIMIT, () -> {}, clock::get, true);
            panel.startMatch();
            assertTrue(panel.isCpuRunning());

            clock.set(1_000_000_000L);
            panel.dispatchKey(KeyEvent.VK_F12);

            assertTrue(panel.snapshot().decision().isPresent());
            assertFalse(panel.isRunning());
            assertFalse(panel.isCpuRunning());
            return null;
        });
    }

    private static GameSnapshot snapshot(boolean[][] fixed, GameSnapshot.Piece current,
            GameSnapshot.Piece alternative, int x, int y, boolean holdAvailable) {
        ArrayList<List<GameSnapshot.Cell>> rows = new ArrayList<>();
        GameSnapshot.Cell fixedCell = new GameSnapshot.Cell(1, "X", Color.GRAY.getRGB());
        for (boolean[] source : fixed) {
            ArrayList<GameSnapshot.Cell> row = new ArrayList<>();
            for (boolean value : source) row.add(value ? fixedCell : null);
            rows.add(row);
        }
        return new GameSnapshot(10, 20, GameMode.CLASSIC, Difficulty.NORMAL, GamePhase.ACTIVE,
            false, rows, current, alternative == null ? current : alternative, null, holdAvailable,
            x, y, 18, 0, 0, 1, 1_000_000_000L, List.of(), null);
    }

    private static GameSnapshot.Piece piece(String kind, String... rows) {
        GameSnapshot.Cell cell = new GameSnapshot.Cell(1, "O", Color.CYAN.getRGB());
        return new GameSnapshot.Piece(kind, java.util.Arrays.stream(rows)
            .map(row -> row.chars().mapToObj(value -> value == '#' ? cell : null).toList()).toList());
    }

    private static boolean[][] board(String... rows) {
        return java.util.Arrays.stream(rows)
            .map(row -> {
                boolean[] result = new boolean[row.length()];
                for (int column = 0; column < row.length(); column++) {
                    result[column] = row.charAt(column) == '#';
                }
                return result;
            })
            .toArray(boolean[][]::new);
    }
}
