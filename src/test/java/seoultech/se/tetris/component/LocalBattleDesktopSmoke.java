package seoultech.se.tetris.component;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.Callable;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import seoultech.se.tetris.Difficulty;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.game.BattleMatchSnapshot;
import seoultech.se.tetris.game.MatchDecision;
import seoultech.se.tetris.game.MatchOutcome;
import seoultech.se.tetris.score.ScoreStore;

/**
 * Real-window acceptance path for local battle using only synthetic Swing input.
 * It never takes control of the user's mouse or keyboard.
 */
public final class LocalBattleDesktopSmoke {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void key(Component component, int code) {
        KeyEvent event = new KeyEvent(component, KeyEvent.KEY_PRESSED,
            System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED);
        Arrays.stream(component.getKeyListeners()).forEach(listener -> listener.keyPressed(event));
    }

    private static <T extends Component> T find(Component root, Class<T> type,
            Predicate<T> predicate) {
        if (type.isInstance(root)) {
            T candidate = type.cast(root);
            if (predicate.test(candidate)) return candidate;
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                T found = find(child, type, predicate);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static Component named(Component root, String name) {
        return find(root, Component.class, component -> name.equals(component.getName()));
    }

    static JButton button(Component root, String text) {
        return find(root, JButton.class, candidate -> text.equals(candidate.getText()));
    }

    static <T> T onEdt(Callable<T> task) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) return task.call();
        AtomicReference<T> value = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                value.set(task.call());
            } catch (Throwable caught) {
                failure.set(caught);
            }
        });
        if (failure.get() instanceof Exception exception) throw exception;
        if (failure.get() instanceof Error error) throw error;
        if (failure.get() != null) throw new RuntimeException(failure.get());
        return value.get();
    }

    static void capture(Maincontainer frame, Path file) throws Exception {
        frame.validate();
        BufferedImage image = new BufferedImage(frame.getWidth(), frame.getHeight(),
            BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            frame.paint(graphics);
        } finally {
            graphics.dispose();
        }
        ImageIO.write(image, "png", file.toFile());
    }

    private static LocalBattlePanel enter(Maincontainer frame, GameMode mode) throws Exception {
        return enter(frame, mode, false);
    }

    static void chooseStart(Startpanel start, String label) {
        JLabel caption = find(start, JLabel.class, candidate -> label.equals(candidate.getText()));
        check(caption != null, "the start menu must contain " + label);
        for (int i = 0; i < 12; i++) {
            if (caption.getParent().isOpaque()) {
                key(start, KeyEvent.VK_ENTER);
                return;
            }
            key(start, KeyEvent.VK_DOWN);
        }
        throw new AssertionError("unreachable start option: " + label);
    }

    private static LocalBattlePanel enter(Maincontainer frame, GameMode mode, boolean cpu) throws Exception {
        return cpu ? enterCpu(frame, mode, CpuLevel.NORMAL, null) : enterLocal(frame, mode);
    }

    private static LocalBattlePanel enterLocal(Maincontainer frame, GameMode mode) throws Exception {
        return onEdt(() -> {
            Startpanel start = find(frame.getContentPane(), Startpanel.class,
                candidate -> candidate.isShowing());
            check(start != null, "the actual application must show its start menu");
            chooseStart(start, "LOCAL BATTLE");

            check(button(frame.getContentPane(), "CLASSIC") != null,
                "local battle mode selection must offer Classic");
            check(button(frame.getContentPane(), "ITEM") != null,
                "local battle mode selection must offer Item");
            check(button(frame.getContentPane(), "TIME LIMIT") != null,
                "local battle mode selection must offer Time Limit");
            check(button(frame.getContentPane(), "BACK") != null,
                "local battle mode selection must offer a return path");

            button(frame.getContentPane(), mode.displayName().toUpperCase()).doClick();
            Component selected = named(frame.getContentPane(), "localBattlePanel");
            check(selected instanceof LocalBattlePanel && selected.isShowing(),
                mode + " selection must show the local battle screen");
            LocalBattlePanel battle = (LocalBattlePanel) selected;
            check(battle.isRunning(),
                mode + " local battle must start through the normal menu entry point");
            check(battle.snapshot().first().mode() == mode
                    && battle.snapshot().second().mode() == mode,
                mode + " selection must configure both engines with the selected mode");
            return battle;
        });
    }

    private static LocalBattlePanel enterCpu(Maincontainer frame, GameMode mode, CpuLevel level,
            Path levelEvidence) throws Exception {
        return onEdt(() -> {
            Startpanel start = find(frame.getContentPane(), Startpanel.class,
                candidate -> candidate.isShowing());
            check(start != null, "the actual application must show its start menu");
            chooseStart(start, "CPU BATTLE");
            check(button(frame.getContentPane(), mode.displayName().toUpperCase()) != null,
                "CPU battle must first offer a game mode");
            button(frame.getContentPane(), mode.displayName().toUpperCase()).doClick();

            for (CpuLevel choice : CpuLevel.values()) {
                check(button(frame.getContentPane(), choice.name()) != null,
                    "CPU battle must offer level " + choice);
            }
            check(button(frame.getContentPane(), "BACK") != null,
                "CPU level selection must return to the mode choices");
            if (levelEvidence != null) capture(frame, levelEvidence);
            button(frame.getContentPane(), level.name()).doClick();

            Component selected = named(frame.getContentPane(), "localBattlePanel");
            check(selected instanceof LocalBattlePanel && selected.isShowing(),
                level + " CPU selection must show the battle screen");
            LocalBattlePanel battle = (LocalBattlePanel) selected;
            check(battle.isRunning() && battle.cpuLevel() == level,
                "the selected CPU level must control the running opponent");
            JLabel controls = find(battle, JLabel.class,
                candidate -> "opponentControls".equals(candidate.getName()));
            check(controls != null && controls.getText().contains("CPU  " + level),
                "the battle HUD must show the active CPU level");
            return battle;
        });
    }

    static void verifyDisplay(Maincontainer frame, String size, String palette) throws Exception {
        var menuSize = frame.getSize();
        LocalBattlePanel battle = enter(frame, GameMode.CLASSIC);
        frame.validate();
        Board first = (Board) named(battle, "player1Board");
        Board second = (Board) named(battle, "player2Board");
        String label = size + "/" + palette;
        check(first != null && second != null && first.isShowing() && second.isShowing()
                && first.getWidth() > 0 && first.getHeight() > 0
                && first.getSize().equals(second.getSize()),
            label + " must show two equally sized usable boards");
        java.awt.Rectangle firstBounds = SwingUtilities.convertRectangle(
            first.getParent(), first.getBounds(), battle);
        java.awt.Rectangle secondBounds = SwingUtilities.convertRectangle(
            second.getParent(), second.getBounds(), battle);
        check(!firstBounds.intersects(secondBounds)
                && new java.awt.Rectangle(battle.getSize()).contains(firstBounds)
                && new java.awt.Rectangle(battle.getSize()).contains(secondBounds),
            label + " boards must not overlap or leave the configured canvas");
        check(usesCurrentPieceColor(first) && usesCurrentPieceColor(second),
            label + " must paint both active pieces with the selected palette");
        verifyBattleWindow(frame, first, second);

        button(battle, "MENU").doClick();
        check(!battle.isRunning(), label + " display check must stop the match on exit");
        check(!frame.isResizable() && frame.getSize().equals(menuSize),
            label + " leaving a resized match must restore the configured menu window");
    }

    static void verifyBattleWindow(Maincontainer window, Board first, Board second) {
        var initial = window.getSize();
        var monitor = window.getGraphicsConfiguration();
        var screen = monitor.getBounds();
        var reserved = window.getToolkit().getScreenInsets(monitor);
        var trim = window.getInsets();
        int availableWidth = screen.width - reserved.left - reserved.right - trim.left - trim.right;
        int availableHeight = screen.height - reserved.top - reserved.bottom - trim.top - trim.bottom;
        double scale = Math.min(1, Math.min(availableWidth / (2.0 * window.getConfiguredWidth()),
            availableHeight / (double) window.getConfiguredHeight()));
        check(window.isResizable() && Math.abs(initial.width - trim.left - trim.right
                - 2 * window.getConfiguredWidth() * scale) <= 1
                && Math.abs(initial.height - trim.top - trim.bottom - window.getConfiguredHeight() * scale) <= 1,
            "battle window must open wide with both dimensions fitted to the monitor");
        var minimum = window.getMinimumSize();
        for (var size : List.of(minimum, new java.awt.Dimension(initial.width, minimum.height), initial)) {
            window.setSize(size);
            window.validate();
            for (Board board : List.of(first, second)) {
                check(board.getWidth() > 0 && Math.abs(board.getWidth() - board.getHeight() * 330.0 / 580) <= 2,
                    "resizing must preserve the regular board proportions: " + board.getSize());
                check(board.getVisibleRect().equals(new java.awt.Rectangle(board.getSize())),
                    "both boards must stay fully visible without scrolling");
            }
        }
    }

    private static boolean usesCurrentPieceColor(Board board) {
        var sample = board.snapshot().current().cells().stream()
            .flatMap(java.util.List::stream)
            .filter(java.util.Objects::nonNull)
            .findFirst()
            .orElseThrow();
        int expected = Maincontainer.changeColor(new java.awt.Color(sample.argb(), true)).getRGB();
        BufferedImage image = new BufferedImage(board.getWidth(), board.getHeight(),
            BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            board.paint(graphics);
        } finally {
            graphics.dispose();
        }
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) == expected) return true;
            }
        }
        return false;
    }

    private static void verifyStructureAndIndependentInput(LocalBattlePanel battle,
            GameMode mode) throws Exception {
        onEdt(() -> {
            Board player1 = (Board) named(battle, "player1Board");
            Board player2 = (Board) named(battle, "player2Board");
            check(player1 != null && player2 != null,
                mode + " battle must render both player boards");
            check(player1.snapshot() != null && player2.snapshot() != null,
                mode + " battle must publish both immutable snapshots");
            check(named(battle, "player1Score") != null
                    && named(battle, "player2Score") != null,
                mode + " battle must show both scores");
            check(named(battle, "player1Incoming") != null
                    && named(battle, "player2Incoming") != null,
                mode + " battle must show both incoming-attack previews");

            var firstPiece = player1.snapshot().current();
            var secondPiece = player2.snapshot().current();
            key(battle, Maincontainer.HOLD);
            check(firstPiece.equals(player1.snapshot().held()) && player2.snapshot().held() == null,
                mode + " first player must have an independent hold slot");
            key(battle, KeyEvent.VK_Q);
            check(secondPiece.equals(player2.snapshot().held()) && firstPiece.equals(player1.snapshot().held()),
                mode + " second player must use their own hold key");

            int player1X = player1.snapshot().x();
            int player2X = player2.snapshot().x();
            key(battle, Maincontainer.LEFT);
            check(player1.snapshot().x() == player1X - 1,
                mode + " configured Player 1 key must move only Player 1");
            check(player2.snapshot().x() == player2X,
                mode + " configured Player 1 key must leave Player 2 unchanged");

            key(battle, KeyEvent.VK_A);
            check(player2.snapshot().x() == player2X - 1,
                mode + " displayed Player 2 key must move only Player 2");
            check(player1.snapshot().x() == player1X - 1,
                mode + " displayed Player 2 key must leave Player 1 unchanged");
            return null;
        });
    }

    private static void finishWithSyntheticHardDrops(LocalBattlePanel battle, GameMode mode)
            throws Exception {
        for (int attempt = 0; attempt < 2_000; attempt++) {
            boolean finished = onEdt(() -> battle.snapshot().decision().isPresent());
            if (finished) return;
            onEdt(() -> {
                key(battle, Maincontainer.HARD_DROP);
                return null;
            });
            Thread.sleep(5);
        }
        throw new AssertionError(mode + " must reach a normal battle result from repeated hard drops");
    }

    private record BoardLayout(java.awt.Rectangle first, java.awt.Rectangle second) { }

    private static BoardLayout boardLayout(Maincontainer frame, LocalBattlePanel battle) {
        frame.validate();
        Board first = (Board) named(battle, "player1Board");
        Board second = (Board) named(battle, "player2Board");
        return new BoardLayout(
            SwingUtilities.convertRectangle(first.getParent(), first.getBounds(), battle),
            SwingUtilities.convertRectangle(second.getParent(), second.getBounds(), battle));
    }

    private static void verifyResultRematchAndExit(Maincontainer frame, LocalBattlePanel battle,
            GameMode mode, Path evidence, List<ScoreStore.Score> baselineScores,
            BoardLayout playingLayout) throws Exception {
        onEdt(() -> {
            BattleMatchSnapshot result = battle.snapshot();
            check(result.decision().isPresent() && result.stopped() && !battle.isRunning(),
                mode + " must finalize exactly one shared match result");
            MatchDecision decision = result.decision().orElseThrow();
            JLabel firstResult = (JLabel) named(battle, "player1Result");
            JLabel secondResult = (JLabel) named(battle, "player2Result");
            check(firstResult != null && secondResult != null,
                mode + " must keep one result overlay inside each player board");
            String expectedFirst = decision.outcome() == MatchOutcome.DRAW
                ? "DRAW" : decision.outcome() == MatchOutcome.LOCAL_WIN ? "WIN" : "LOSE";
            String expectedSecond = decision.outcome() == MatchOutcome.DRAW
                ? "DRAW" : decision.outcome() == MatchOutcome.REMOTE_WIN ? "WIN" : "LOSE";
            check(firstResult.isVisible() && secondResult.isVisible()
                    && expectedFirst.equals(firstResult.getText()) && expectedSecond.equals(secondResult.getText()),
                mode + " must label the winner and loser on their respective boards");
            JButton newMatch = (JButton) named(battle, "newMatchButton");
            check(newMatch != null && newMatch.isEnabled(),
                mode + " result must enable a rematch");
            check(boardLayout(frame, battle).equals(playingLayout),
                mode + " result text must not move or resize either game board");
            check(ScoreStore.readRanked().equals(baselineScores),
                mode + " local battle result must preserve the existing single-player scoreboard");
            capture(frame, evidence.resolve(mode.name().toLowerCase() + ".png"));

            newMatch.doClick();
            BattleMatchSnapshot restarted = battle.snapshot();
            check(battle.isRunning() && restarted.decision().isEmpty(),
                mode + " rematch must start a fresh running match");
            check(restarted.first().score() == 0 && restarted.second().score() == 0,
                mode + " rematch must reset both scores");
            check(restarted.firstPendingAttackRows().isEmpty()
                    && restarted.secondPendingAttackRows().isEmpty(),
                mode + " rematch must reset both attack queues");
            check(!firstResult.isVisible() && !secondResult.isVisible(),
                mode + " rematch must clear both board result overlays");
            check(boardLayout(frame, battle).equals(playingLayout),
                mode + " rematch must restore the same game-board bounds");

            JButton menu = (JButton) named(battle, "menuButton");
            check(menu != null, mode + " local battle must have an in-game menu exit");
            menu.doClick();
            check(find(frame.getContentPane(), Startpanel.class,
                    candidate -> candidate.isShowing()) != null,
                mode + " menu exit must restore the start menu");
            check(!battle.isRunning(), mode + " menu exit must stop both game loops");
            check(ScoreStore.readRanked().equals(baselineScores),
                mode + " rematch and exit must leave the existing single-player scoreboard untouched");
            return null;
        });
    }

    public static void main(String[] args) throws Exception {
        Path data = Files.createTempDirectory("tetris-local-battle-data-");
        Path evidence = Path.of("build/reports/desktop/local-battle");
        Files.createDirectories(evidence);
        Files.createDirectories(evidence.resolveSibling("cpu-battle"));
        System.setProperty("tetris.dataDir", data.toString());
        ScoreStore.clear();
        ScoreStore.append("BASELINE", 777, Difficulty.HARD, GameMode.ITEM);
        List<ScoreStore.Score> baselineScores = List.copyOf(ScoreStore.readRanked());
        check(baselineScores.size() == 1,
            "the smoke fixture must start with one existing single-player score");
        Maincontainer frame = onEdt(() -> {
            Maincontainer created = new Maincontainer();
            created.enterStart();
            return created;
        });
        try {
            for (GameMode mode : GameMode.values()) {
                LocalBattlePanel battle = enter(frame, mode);
                verifyStructureAndIndependentInput(battle, mode);
                BoardLayout playingLayout = onEdt(() -> boardLayout(frame, battle));
                finishWithSyntheticHardDrops(battle, mode);
                verifyResultRematchAndExit(frame, battle, mode, evidence, baselineScores, playingLayout);
            }
            for (CpuLevel level : CpuLevel.values()) {
                Path levelEvidence = evidence.resolveSibling("cpu-level.png");
                LocalBattlePanel cpu = enterCpu(frame, GameMode.ITEM_RUSH, level,
                    level == CpuLevel.NORMAL ? levelEvidence : null);
                BoardLayout cpuPlayingLayout = onEdt(() -> boardLayout(frame, cpu));
                var initial = onEdt(() -> cpu.snapshot().second().fixedCells());
                long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(16);
                while (onEdt(() -> cpu.snapshot().second().fixedCells().equals(initial))) {
                    check(System.nanoTime() < deadline,
                        level + " CPU must place a piece without player input");
                    Thread.sleep(50);
                }
                onEdt(() -> {
                    check(boardLayout(frame, cpu).equals(cpuPlayingLayout),
                        "CPU actions must not move or resize either game board");
                    if (level == CpuLevel.NORMAL) capture(frame, evidence.resolve("cpu-item-rush.png"));
                    return null;
                });
                finishWithSyntheticHardDrops(cpu, GameMode.ITEM_RUSH);
                Path resultEvidence = evidence.resolveSibling("cpu-battle").resolve(level.name().toLowerCase());
                Files.createDirectories(resultEvidence);
                verifyResultRematchAndExit(frame, cpu, GameMode.ITEM_RUSH, resultEvidence,
                    baselineScores, cpuPlayingLayout);
            }

        } finally {
            onEdt(() -> {
                frame.dispose();
                return null;
            });
        }
        System.out.println("PASS all local battle modes, dual boards, independent controls, "
            + "normal results, rematches, score isolation and clean exits");
    }
}
