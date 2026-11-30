package seoultech.se.tetris.component;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.time.Duration;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.LongSupplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import seoultech.se.tetris.Difficulty;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.game.BattleMatch;
import seoultech.se.tetris.game.BattleMatchSnapshot;
import seoultech.se.tetris.game.BattleMatchUpdate;
import seoultech.se.tetris.game.GameCommand;
import seoultech.se.tetris.game.GameConfig;
import seoultech.se.tetris.game.MatchDecision;
import seoultech.se.tetris.game.PlayerSide;
import seoultech.se.tetris.audio.GameAudio;
import seoultech.se.tetris.audio.GameAudio.Effect;

/** One-window local battle screen backed by the transport-neutral match model. */
public final class LocalBattlePanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final long ONE_SECOND_NANOS = 1_000_000_000L;

    private final GameConfig matchConfig;
    private final Duration timeLimit;
    private final LongSupplier nanoTime;
    private final Runnable onMenu;
    private final LocalBattleKeyBindings keys;
    private final BattlePlayerView firstView = BattlePlayerView.local("PLAYER 1", "player1");
    private final BattlePlayerView secondView;
    private final JLabel time = new JLabel("", SwingConstants.CENTER);
    private final JButton newMatch = new JButton("NEW MATCH");
    private final JButton menu = new JButton("MENU");
    private final Timer timer;

    private BattleMatch match;
    private long lastAdvanceNanos;
    private long timerGeneration;
    private boolean running;
    private final GameAudio audio;
    private boolean resultSoundPlayed;
    private int publishedFirstLines;
    private int publishedSecondLines;
    private final boolean computerOpponent;
    private final CpuLevel cpuLevel;
    private final CpuOpponent cpu;

    public LocalBattlePanel(Maincontainer owner, GameMode mode, Runnable onMenu) {
        this(owner, mode, onMenu, false);
    }

    public LocalBattlePanel(Maincontainer owner, GameMode mode, Runnable onMenu,
            boolean computerOpponent) {
        this(Objects.requireNonNull(owner, "owner").getDifficulty(), owner.getTimeLimitSeconds(),
            mode, onMenu, System::nanoTime, owner.audio(), computerOpponent ? CpuLevel.NORMAL : null);
    }

    public LocalBattlePanel(Maincontainer owner, GameMode mode, Runnable onMenu,
            CpuLevel cpuLevel) {
        this(Objects.requireNonNull(owner, "owner").getDifficulty(), owner.getTimeLimitSeconds(),
            mode, onMenu, System::nanoTime, owner.audio(), Objects.requireNonNull(cpuLevel, "cpuLevel"));
    }

    LocalBattlePanel(Difficulty difficulty, int timeLimitSeconds, GameMode mode, Runnable onMenu,
            LongSupplier nanoTime) {
        this(difficulty, timeLimitSeconds, mode, onMenu, nanoTime, GameAudio.shared(), null);
    }

    LocalBattlePanel(Difficulty difficulty, int timeLimitSeconds, GameMode mode, Runnable onMenu,
            LongSupplier nanoTime, boolean computerOpponent) {
        this(difficulty, timeLimitSeconds, mode, onMenu, nanoTime, GameAudio.shared(),
            computerOpponent ? CpuLevel.NORMAL : null);
    }

    LocalBattlePanel(Difficulty difficulty, int timeLimitSeconds, GameMode mode, Runnable onMenu,
            LongSupplier nanoTime, CpuLevel cpuLevel) {
        this(difficulty, timeLimitSeconds, mode, onMenu, nanoTime, GameAudio.shared(),
            Objects.requireNonNull(cpuLevel, "cpuLevel"));
    }

    private LocalBattlePanel(Difficulty difficulty, int timeLimitSeconds, GameMode mode, Runnable onMenu,
            LongSupplier nanoTime, GameAudio audio, CpuLevel cpuLevel) {
        super(new BorderLayout(6, 6));
        setName("localBattlePanel");
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        this.onMenu = Objects.requireNonNull(onMenu, "onMenu");
        this.audio = Objects.requireNonNull(audio, "audio");
        this.cpuLevel = cpuLevel;
        this.computerOpponent = cpuLevel != null;
        secondView = BattlePlayerView.local(computerOpponent ? "CPU" : "PLAYER 2", "player2");
        GameMode safeMode = Objects.requireNonNull(mode, "mode");
        Difficulty safeDifficulty = Objects.requireNonNull(difficulty, "difficulty");
        if (timeLimitSeconds <= 0) throw new IllegalArgumentException("timeLimitSeconds must be positive");
        matchConfig = new GameConfig(safeMode, safeDifficulty);
        timeLimit = Duration.ofSeconds(timeLimitSeconds);
        keys = LocalBattleKeyBindings.configured();
        timer = new Timer(1, event -> timerFired(event.getActionCommand()));
        timer.setRepeats(false);
        cpu = computerOpponent
            ? new CpuOpponent(() -> match.snapshot().second(), this::handleCpuCommand, cpuLevel) : null;

        add(header(safeMode), BorderLayout.NORTH);
        JPanel players = new JPanel(new GridLayout(1, 2, 6, 0));
        players.setOpaque(false);
        players.add(firstView);
        players.add(secondView);
        add(players, BorderLayout.CENTER);
        add(footer(), BorderLayout.SOUTH);
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent event) { dispatchKey(event.getKeyCode()); }
        });
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);
        resetMatch();
    }

    private JPanel header(GameMode mode) {
        JPanel header = new JPanel(new BorderLayout(8, 2));
        header.setOpaque(false);
        JLabel title = new JLabel((computerOpponent ? "CPU BATTLE · " : "LOCAL BATTLE · ")
            + mode.displayName().toUpperCase(),
            SwingConstants.CENTER);
        title.setFont(new Font(Font.MONOSPACED, Font.BOLD, 18));
        title.setForeground(BattleChrome.text());
        time.setName("matchTime");
        time.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
        time.setForeground(BattleChrome.gold());
        header.add(title, BorderLayout.CENTER);
        header.add(time, BorderLayout.EAST);
        return header;
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new BorderLayout(4, 2));
        footer.setOpaque(false);
        JPanel controls = new JPanel(new GridLayout(2, 1));
        controls.setOpaque(false);
        controls.add(controlLabel("P1  " + keys.firstSummary()));
        JLabel opponentControls = controlLabel(computerOpponent
            ? "CPU  " + cpuLevel + " · " + String.format("%.1f", cpuLevel.delayMillis() / 1_000.0)
                + " SEC / ACTION  ·  PAUSE " + KeyEvent.getKeyText(keys.pauseKey())
            : "P2  " + keys.secondSummary() + "  ·  PAUSE " + KeyEvent.getKeyText(keys.pauseKey()));
        opponentControls.setName("opponentControls");
        controls.add(opponentControls);
        footer.add(controls, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(1, 2, 4, 0));
        actions.setOpaque(false);
        newMatch.setName("newMatchButton");
        menu.setName("menuButton");
        MenuButtons.styleActionButton(newMatch);
        MenuButtons.styleActionButton(menu);
        newMatch.setFocusable(false);
        menu.setFocusable(false);
        newMatch.addActionListener(event -> restartMatch());
        menu.addActionListener(event -> returnToMenu());
        actions.add(newMatch);
        actions.add(menu);
        footer.add(actions, BorderLayout.SOUTH);
        return footer;
    }

    private static JLabel controlLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
        label.setForeground(BattleChrome.muted());
        return label;
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D copy = (Graphics2D) graphics.create();
        BattleChrome.paintScreen(copy, getWidth(), getHeight());
        copy.dispose();
        super.paintComponent(graphics);
    }

    public void startMatch() {
        if (running || match.snapshot().stopped()) return;
        audio.startEffects();
        audio.play(Effect.START);
        running = true;
        lastAdvanceNanos = nanoTime.getAsLong();
        consume(match.start());
        if (cpu != null && running) cpu.start();
        requestFocusInWindow();
    }

    public void stopMatch() {
        if (!running && match.snapshot().stopped()) return;
        running = false;
        if (cpu != null) cpu.stop();
        cancelTimer();
        audio.stopEffects();
        publish(match.stop().snapshot());
    }

    void dispatchKey(int keyCode) {
        BattleMatchSnapshot current = match.snapshot();
        if (current.decision().isPresent()) {
            if (keyCode == KeyEvent.VK_ENTER) restartMatch();
            else if (keyCode == KeyEvent.VK_ESCAPE) returnToMenu();
            return;
        }
        if (!running) return;
        advanceToNow();
        if (!running) return;
        if (current.first().paused() && keyCode == KeyEvent.VK_ENTER) {
            returnToMenu();
            return;
        }
        if (keys.isPause(keyCode)) {
            consume(match.handle(PlayerSide.FIRST, GameCommand.TOGGLE_PAUSE));
            if (cpu != null) {
                if (match.snapshot().first().paused()) cpu.stop();
                else cpu.start();
            }
            return;
        }
        var firstCommand = keys.firstCommand(keyCode);
        if (firstCommand.isPresent()) {
            GameCommand command = firstCommand.orElseThrow();
            BattleMatchUpdate update = match.handle(PlayerSide.FIRST, command);
            boolean majorEffectPlayed = consume(update);
            playCommandResult(command, majorEffectPlayed);
            return;
        }
        var secondCommand = computerOpponent ? java.util.Optional.<GameCommand>empty()
            : keys.secondCommand(keyCode);
        if (secondCommand.isPresent()) {
            GameCommand command = secondCommand.orElseThrow();
            BattleMatchUpdate update = match.handle(PlayerSide.SECOND, command);
            boolean majorEffectPlayed = consume(update);
            playCommandResult(command, majorEffectPlayed);
            return;
        }
        if (keyCode == KeyEvent.VK_ESCAPE) returnToMenu();
    }

    BattleMatchSnapshot snapshot() {
        return match.snapshot();
    }

    boolean isRunning() {
        return running;
    }

    boolean isCpuRunning() {
        return cpu != null && cpu.isRunning();
    }

    CpuLevel cpuLevel() {
        return cpuLevel;
    }

    private void handleCpuCommand(GameCommand command) {
        if (!running || match.snapshot().decision().isPresent()
                || match.snapshot().first().paused()) return;
        advanceToNow();
        if (!running) return;
        BattleMatchUpdate update = match.handle(PlayerSide.SECOND, command);
        boolean majorEffectPlayed = consume(update);
        if (running) playCommandResult(command, majorEffectPlayed);
    }

    private void restartMatch() {
        if (running) stopMatch();
        resetMatch();
        startMatch();
    }

    private void resetMatch() {
        match = new BattleMatch(matchConfig, timeLimit, nanoTime);
        firstView.showOutcome(null, true);
        secondView.showOutcome(null, false);
        newMatch.setEnabled(false);
        resultSoundPlayed = false;
        publishedFirstLines = 0;
        publishedSecondLines = 0;
        publish(match.snapshot());
    }

    private void returnToMenu() {
        stopMatch();
        onMenu.run();
    }

    private void timerFired(String command) {
        long generation;
        try {
            generation = Long.parseLong(command);
        } catch (NumberFormatException ignored) {
            return;
        }
        if (!running || generation != timerGeneration) return;
        advanceToNow();
    }

    private void advanceToNow() {
        long now = nanoTime.getAsLong();
        long elapsed = Math.max(0, now - lastAdvanceNanos);
        lastAdvanceNanos = now;
        consume(match.advance(elapsed));
    }

    private boolean consume(BattleMatchUpdate update) {
        boolean clearedLines = update.snapshot().first().clearedLines() > publishedFirstLines
            || update.snapshot().second().clearedLines() > publishedSecondLines;
        if (update.snapshot().decision().isPresent() || update.snapshot().stopped()) {
            running = false;
            if (cpu != null) cpu.stop();
            cancelTimer();
            publish(update.snapshot());
            if (!resultSoundPlayed && update.snapshot().decision().isPresent()) {
                resultSoundPlayed = true;
                audio.stopEffects();
            }
            return update.snapshot().decision().isPresent();
        }
        publish(update.snapshot());
        if (clearedLines) audio.play(Effect.CLEAR);
        schedule(update.nextWakeupNanos());
        return clearedLines;
    }

    private void playCommandResult(GameCommand command, boolean majorEffectPlayed) {
        if (running && match.snapshot().decision().isEmpty() && !match.snapshot().stopped()
                && !majorEffectPlayed) {
            audio.play(command == GameCommand.HARD_DROP ? Effect.DROP : Effect.MOVE);
        }
    }

    private void publish(BattleMatchSnapshot snapshot) {
        publishedFirstLines = snapshot.first().clearedLines();
        publishedSecondLines = snapshot.second().clearedLines();
        firstView.show(snapshot.first(), snapshot.firstPendingAttackRows());
        secondView.show(snapshot.second(), snapshot.secondPendingAttackRows());
        String pauseHint = !snapshot.stopped() && snapshot.first().paused() ? "PAUSED · ENTER FOR MENU" : "";
        if (snapshot.first().mode() == GameMode.TIME_LIMIT) {
            time.setText(String.format("TIME %02d:%02d%s",
                snapshot.remainingSeconds() / 60, snapshot.remainingSeconds() % 60,
                pauseHint.isEmpty() ? "" : " · " + pauseHint));
        } else {
            time.setText(pauseHint);
        }
        snapshot.decision().ifPresent(this::showDecision);
        revalidate();
        repaint();
    }

    private void showDecision(MatchDecision decision) {
        firstView.showOutcome(decision.outcome(), true);
        secondView.showOutcome(decision.outcome(), false);
        newMatch.setEnabled(true);
    }

    private void schedule(OptionalLong wakeupNanos) {
        timer.stop();
        long generation = ++timerGeneration;
        if (!running || wakeupNanos.isEmpty()) return;
        long nanos = Math.min(wakeupNanos.getAsLong(), ONE_SECOND_NANOS);
        long millis = Math.max(1, (nanos + 999_999L) / 1_000_000L);
        timer.setInitialDelay(millis > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) millis);
        timer.setActionCommand(Long.toString(generation));
        timer.restart();
    }

    private void cancelTimer() {
        timer.stop();
        timerGeneration++;
        timer.setActionCommand(Long.toString(timerGeneration));
    }

    @Override
    public void removeNotify() {
        stopMatch();
        super.removeNotify();
    }
}
