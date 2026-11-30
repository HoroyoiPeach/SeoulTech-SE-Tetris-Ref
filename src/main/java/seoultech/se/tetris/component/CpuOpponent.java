package seoultech.se.tetris.component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.Timer;
import seoultech.se.tetris.game.GameCommand;
import seoultech.se.tetris.game.GamePhase;
import seoultech.se.tetris.game.GameSnapshot;

/** Human-paced board reader that controls the second engine through normal commands. */
final class CpuOpponent {
    static final int DEFAULT_DELAY_MILLIS = 700;
    private static final int HOLD_ADVANTAGE = 180;

    private final Supplier<GameSnapshot> snapshot;
    private final Consumer<GameCommand> command;
    private final CpuLevel level;
    private final Timer timer;
    private boolean enabled;

    CpuOpponent(Supplier<GameSnapshot> snapshot, Consumer<GameCommand> command) {
        this(snapshot, command, CpuLevel.NORMAL);
    }

    CpuOpponent(Supplier<GameSnapshot> snapshot, Consumer<GameCommand> command, CpuLevel level) {
        this(snapshot, command, Objects.requireNonNull(level, "level").delayMillis(), level);
    }

    CpuOpponent(Supplier<GameSnapshot> snapshot, Consumer<GameCommand> command, int delayMillis) {
        this(snapshot, command, delayMillis, CpuLevel.NORMAL);
    }

    private CpuOpponent(Supplier<GameSnapshot> snapshot, Consumer<GameCommand> command,
            int delayMillis, CpuLevel level) {
        this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
        this.command = Objects.requireNonNull(command, "command");
        this.level = Objects.requireNonNull(level, "level");
        if (delayMillis <= 0) throw new IllegalArgumentException("delayMillis must be positive");
        timer = new Timer(delayMillis, event -> tick());
        timer.setCoalesce(true);
    }

    void start() {
        enabled = true;
        timer.start();
    }

    void stop() {
        enabled = false;
        timer.stop();
    }

    boolean isRunning() {
        return enabled && timer.isRunning();
    }

    int delayMillis() {
        return timer.getDelay();
    }

    void tick() {
        if (!enabled) return;
        GameSnapshot current = snapshot.get();
        if (current.phase() == GamePhase.GAME_OVER || current.phase() == GamePhase.STOPPED) {
            stop();
            return;
        }
        if (current.phase() != GamePhase.ACTIVE || current.paused() || current.current() == null) {
            return;
        }
        List<GameCommand> latest = plan(current, level);
        if (!latest.isEmpty()) {
            command.accept(latest.getFirst());
            GamePhase phaseAfterCommand = snapshot.get().phase();
            if (phaseAfterCommand == GamePhase.GAME_OVER || phaseAfterCommand == GamePhase.STOPPED) {
                stop();
            }
        }
    }

    static List<GameCommand> plan(GameSnapshot snapshot) {
        return plan(snapshot, CpuLevel.NORMAL);
    }

    static List<GameCommand> plan(GameSnapshot snapshot, CpuLevel level) {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(level, "level");
        if (snapshot.current() == null || snapshot.x() == null || snapshot.y() == null) return List.of();
        Placement current = level == CpuLevel.HARD
            ? bestPlacementWithNext(snapshot, snapshot.current()) : bestPlacement(snapshot, snapshot.current());
        if (level != CpuLevel.EASY && snapshot.holdAvailable()) {
            GameSnapshot.Piece alternative = snapshot.held() == null ? snapshot.next() : snapshot.held();
            boolean unknownNextAfterHold = level == CpuLevel.HARD && snapshot.held() == null;
            Placement held = level == CpuLevel.HARD && !unknownNextAfterHold
                ? bestPlacement(snapshot, alternative, 3, 0, snapshot.next())
                : bestPlacement(snapshot, alternative, 3, 0);
            Placement currentForComparison = unknownNextAfterHold
                ? bestPlacement(snapshot, snapshot.current()) : current;
            if (held != null && (currentForComparison == null
                    || held.score() > currentForComparison.score() + HOLD_ADVANTAGE)) {
                return List.of(GameCommand.HOLD);
            }
        }
        if (current == null) return List.of(GameCommand.HARD_DROP);
        ArrayList<GameCommand> result = new ArrayList<>();
        for (int i = 0; i < current.rotations(); i++) result.add(GameCommand.ROTATE);
        int horizontal = current.x() - snapshot.x();
        GameCommand move = horizontal < 0 ? GameCommand.LEFT : GameCommand.RIGHT;
        for (int i = 0; i < Math.abs(horizontal); i++) result.add(move);
        result.add(GameCommand.HARD_DROP);
        return List.copyOf(result);
    }

    static Placement bestPlacement(GameSnapshot snapshot, GameSnapshot.Piece piece) {
        return bestPlacement(snapshot, piece, snapshot.x(), snapshot.y());
    }

    static Placement bestPlacementWithNext(GameSnapshot snapshot, GameSnapshot.Piece piece) {
        return bestPlacement(snapshot, piece, snapshot.x(), snapshot.y(), snapshot.next());
    }

    private static Placement bestPlacement(GameSnapshot snapshot, GameSnapshot.Piece piece,
            Integer fromX, Integer fromY) {
        return bestPlacement(snapshot, piece, fromX, fromY, null);
    }

    private static Placement bestPlacement(GameSnapshot snapshot, GameSnapshot.Piece piece,
            Integer fromX, Integer fromY, GameSnapshot.Piece nextPiece) {
        if (piece == null) return null;
        if (fromX == null || fromY == null) return null;
        boolean[][] fixed = fixed(snapshot);
        ArrayList<Placement> placements = new ArrayList<>();
        List<List<GameSnapshot.Cell>> cells = piece.cells();
        int rotationVariants = switch (piece.kind()) {
            case "Anchor", "Bomb", "Cross" -> 1;
            default -> 4;
        };
        for (int rotations = 0; rotations < rotationVariants; rotations++) {
            int width = cells.getFirst().size();
            for (int x = 0; x <= snapshot.width() - width; x++) {
                if (!reachableAtCurrentHeight(fixed, cells, fromX, fromY, x)) continue;
                int y = fromY;
                while (!collides(fixed, cells, x, y + 1)) y++;
                if (collides(fixed, cells, x, y)) continue;
                boolean[][] landed = copy(fixed);
                place(landed, cells, x, y);
                int cleared = completeRows(landed);
                int score = boardScore(landed, cleared);
                if (nextPiece != null) {
                    boolean[][] afterClear = clearCompleteRows(landed);
                    score += bestFollowupScore(afterClear, nextPiece, snapshot.width()) / 2;
                }
                placements.add(new Placement(rotations, x, y, score, cleared));
            }
            cells = rotate(cells);
        }
        return placements.stream().max(Comparator.comparingInt(Placement::score)
            .thenComparingInt(Placement::clearedLines)
            .thenComparingInt(placement -> -placement.rotations())
            .thenComparingInt(placement -> -Math.abs(placement.x() - fromX))
            .thenComparingInt(placement -> -Math.abs(placement.x() - snapshot.width() / 2)))
            .orElse(null);
    }

    private static boolean reachableAtCurrentHeight(boolean[][] fixed,
            List<List<GameSnapshot.Cell>> cells, int from, int y, int target) {
        if (collides(fixed, cells, from, y)) return false;
        int direction = Integer.compare(target, from);
        for (int x = from; x != target; x += direction) {
            if (collides(fixed, cells, x + direction, y)) return false;
        }
        return true;
    }

    private static boolean[][] fixed(GameSnapshot snapshot) {
        boolean[][] result = new boolean[snapshot.height()][snapshot.width()];
        for (int y = 0; y < snapshot.height(); y++) {
            for (int x = 0; x < snapshot.width(); x++) {
                GameSnapshot.Cell cell = snapshot.fixedCells().get(y).get(x);
                result[y][x] = cell != null && cell.value() > 0;
            }
        }
        return result;
    }

    private static boolean collides(boolean[][] fixed, List<List<GameSnapshot.Cell>> cells, int x, int y) {
        for (int row = 0; row < cells.size(); row++) {
            for (int column = 0; column < cells.get(row).size(); column++) {
                GameSnapshot.Cell cell = cells.get(row).get(column);
                if (cell == null || cell.value() <= 0) continue;
                int boardX = x + column;
                int boardY = y + row;
                if (boardX < 0 || boardX >= fixed[0].length || boardY >= fixed.length
                        || boardY >= 0 && fixed[boardY][boardX]) return true;
            }
        }
        return false;
    }

    private static void place(boolean[][] board, List<List<GameSnapshot.Cell>> cells, int x, int y) {
        for (int row = 0; row < cells.size(); row++) {
            for (int column = 0; column < cells.get(row).size(); column++) {
                GameSnapshot.Cell cell = cells.get(row).get(column);
                int boardY = y + row;
                if (cell != null && cell.value() > 0 && boardY >= 0) board[boardY][x + column] = true;
            }
        }
    }

    private static List<List<GameSnapshot.Cell>> rotate(List<List<GameSnapshot.Cell>> cells) {
        int height = cells.size();
        int width = cells.getFirst().size();
        ArrayList<List<GameSnapshot.Cell>> result = new ArrayList<>(width);
        for (int row = 0; row < width; row++) {
            ArrayList<GameSnapshot.Cell> rotated = new ArrayList<>(height);
            for (int column = 0; column < height; column++) {
                rotated.add(cells.get(height - column - 1).get(row));
            }
            result.add(java.util.Collections.unmodifiableList(rotated));
        }
        return List.copyOf(result);
    }

    private static int completeRows(boolean[][] board) {
        int count = 0;
        for (boolean[] row : board) {
            boolean full = true;
            for (boolean occupied : row) full &= occupied;
            if (full) count++;
        }
        return count;
    }

    private static int bestFollowupScore(boolean[][] fixed, GameSnapshot.Piece piece, int boardWidth) {
        int best = Integer.MIN_VALUE;
        List<List<GameSnapshot.Cell>> cells = piece.cells();
        int rotationVariants = switch (piece.kind()) {
            case "Anchor", "Bomb", "Cross" -> 1;
            default -> 4;
        };
        for (int rotations = 0; rotations < rotationVariants; rotations++) {
            int width = cells.getFirst().size();
            for (int x = 0; x <= boardWidth - width; x++) {
                int y = 0;
                if (collides(fixed, cells, x, y)) continue;
                while (!collides(fixed, cells, x, y + 1)) y++;
                boolean[][] landed = copy(fixed);
                place(landed, cells, x, y);
                best = Math.max(best, boardScore(landed, completeRows(landed)));
            }
            cells = rotate(cells);
        }
        return best == Integer.MIN_VALUE ? -10_000 : best;
    }

    private static int boardScore(boolean[][] landed, int cleared) {
        int[] heights = heights(landed);
        int aggregateHeight = java.util.Arrays.stream(heights).sum();
        int maximumHeight = java.util.Arrays.stream(heights).max().orElse(0);
        int bumpiness = 0;
        for (int column = 1; column < heights.length; column++) {
            bumpiness += Math.abs(heights[column] - heights[column - 1]);
        }
        return cleared * 1_200 - holes(landed) * 105 - aggregateHeight * 7
            - maximumHeight * 11 - bumpiness * 4;
    }

    private static boolean[][] clearCompleteRows(boolean[][] board) {
        boolean[][] result = new boolean[board.length][board[0].length];
        int target = board.length - 1;
        for (int source = board.length - 1; source >= 0; source--) {
            boolean full = true;
            for (boolean occupied : board[source]) full &= occupied;
            if (!full) result[target--] = board[source].clone();
        }
        return result;
    }

    private static int[] heights(boolean[][] board) {
        int[] result = new int[board[0].length];
        for (int x = 0; x < result.length; x++) {
            for (int y = 0; y < board.length; y++) {
                if (board[y][x]) {
                    result[x] = board.length - y;
                    break;
                }
            }
        }
        return result;
    }

    private static int holes(boolean[][] board) {
        int count = 0;
        for (int x = 0; x < board[0].length; x++) {
            boolean covered = false;
            for (boolean[] row : board) {
                if (row[x]) covered = true;
                else if (covered) count++;
            }
        }
        return count;
    }

    private static boolean[][] copy(boolean[][] source) {
        boolean[][] copy = new boolean[source.length][];
        for (int row = 0; row < source.length; row++) copy[row] = source[row].clone();
        return copy;
    }

    record Placement(int rotations, int x, int y, int score, int clearedLines) {}
}
