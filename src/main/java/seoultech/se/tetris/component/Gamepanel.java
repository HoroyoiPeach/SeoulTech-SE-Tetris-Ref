package seoultech.se.tetris.component;

import static seoultech.se.tetris.component.Maincontainer.changeColor;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.time.Duration;
import java.util.Objects;
import java.util.function.LongSupplier;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextPane;
import javax.swing.SwingConstants;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import seoultech.se.tetris.Difficulty;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.game.GameConfig;
import seoultech.se.tetris.game.BattleEventSink;
import seoultech.se.tetris.game.GameEngine;
import seoultech.se.tetris.game.GameSnapshot;
import seoultech.se.tetris.game.GeneratorBlockSource;
import seoultech.se.tetris.game.MatchClock;
import seoultech.se.tetris.score.ScoreStore;
import seoultech.se.tetris.audio.GameAudio;

public class Gamepanel extends JPanel{
    private Board board;
    private final Difficulty difficulty;
    private final GameMode gameMode;
    private Nextblockpanel nextblockpanel;
    private Nextblockpanel heldblockpanel;
    private JLabel holdLabel;
    private JTextPane scorepanel;
    private StyledDocument docScore;
    private SimpleAttributeSet styleSetScore1;
    private SimpleAttributeSet styleSetScore2;
    private Maincontainer maincontainer;
    private int score;
    private String userName = "PLAYER";
    private StringBuffer userNameBuffer;
    private JLabel setUserNameText;
    private JPanel pausepanel;
    private JPanel gameOverPanel;
    private int HEIGHT;
    private int WIDTH;
    private KeyListener playerKeyListener;
    private final transient GameController controller;
    private JLabel timeLabel;
    private final JLabel progressLabel = new JLabel();
    private boolean resultFinalized;

    public Gamepanel(Maincontainer maincontainer) {
        this(maincontainer, "Classic");
    }

    public Gamepanel(Maincontainer maincontainer, String gameMode) {
        this(maincontainer, GameMode.parse(gameMode)
            .orElseThrow(() -> new IllegalArgumentException("Unknown game mode: " + gameMode)));
    }

    public Gamepanel(Maincontainer maincontainer, GameMode gameMode) {
        this(maincontainer, gameMode, BattleEventSink.NONE);
    }

    public Gamepanel(Maincontainer maincontainer, GameMode gameMode, BattleEventSink battleEvents) {
        this(maincontainer, gameMode, new GameEngine(
            new GameConfig(gameMode, maincontainer.getDifficulty()), new GeneratorBlockSource()),
            System::nanoTime, battleEvents, Duration.ofSeconds(maincontainer.getTimeLimitSeconds()));
    }

    Gamepanel(Maincontainer maincontainer, GameMode gameMode, GameEngine engine,
            LongSupplier clock) {
        this(maincontainer, gameMode, engine, clock, BattleEventSink.NONE,
            Duration.ofSeconds(maincontainer.getTimeLimitSeconds()));
    }

    Gamepanel(Maincontainer maincontainer, GameMode gameMode, GameEngine engine,
            LongSupplier clock, BattleEventSink battleEvents, Duration timeLimit) {
        setLayout(null);
        setBackground(ArcadeTheme.background());
        this.maincontainer = maincontainer;
        GameSnapshot initial = java.util.Objects.requireNonNull(engine, "engine").snapshot();
        if (initial.mode() != java.util.Objects.requireNonNull(gameMode, "gameMode")) {
            throw new IllegalArgumentException("gameMode does not match engine config");
        }
        this.gameMode = initial.mode();
        this.difficulty = initial.difficulty();
        HEIGHT = maincontainer.getConfiguredHeight(); WIDTH = maincontainer.getConfiguredWidth();

        board = new Board();
        board.setBounds(10, 10, WIDTH*330/500, HEIGHT*580/600);
        add(board);

        int railX = WIDTH * 330 / 500 + 20;
        int railWidth = WIDTH - railX - 10;
        int previewSize = Math.min(railWidth, Math.max(84, HEIGHT * 105 / 600));
        int previewTop = 64;
        JLabel modeLabel = sidebarLabel(gameMode.displayName().toUpperCase(java.util.Locale.ROOT),
                20, ArcadeTheme.text());
        modeLabel.setBounds(railX, 11, railWidth, 26);
        add(modeLabel);
        JLabel nextLabel = sidebarLabel("NEXT", 12, ArcadeTheme.accent());
        nextLabel.setBounds(railX, 41, railWidth, 20);
        add(nextLabel);
        nextblockpanel = new Nextblockpanel();
        nextblockpanel.setName("nextPreview");
        nextblockpanel.setBounds(railX, previewTop, previewSize, previewSize);
        add(nextblockpanel);

        int holdLabelTop = previewTop + previewSize + 7;
        holdLabel = sidebarLabel(holdText(true), 12, ArcadeTheme.accent());
        holdLabel.setBounds(railX, holdLabelTop, railWidth, 20);
        add(holdLabel);
        heldblockpanel = new Nextblockpanel();
        heldblockpanel.setName("holdPreview");
        heldblockpanel.setBounds(railX, holdLabelTop + 23, previewSize, previewSize);
        add(heldblockpanel);

        int scoreTop = holdLabelTop + 23 + previewSize + 14;
        scorepanel = new JTextPane();
        scorepanel.setEditable(false);
        scorepanel.setFocusable(false);
        scorepanel.setBounds(railX, scoreTop, railWidth, 68);
        scorepanel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        scorepanel.setBackground(ArcadeTheme.surface());
        styleSetScore1 = new SimpleAttributeSet();
        StyleConstants.setFontSize(styleSetScore1, 13);
        StyleConstants.setFontFamily(styleSetScore1, Font.MONOSPACED);
        StyleConstants.setForeground(styleSetScore1, ArcadeTheme.muted());
        styleSetScore2 = new SimpleAttributeSet();
        StyleConstants.setFontSize(styleSetScore2, 23);
        StyleConstants.setBold(styleSetScore2, true);
        StyleConstants.setFontFamily(styleSetScore2, Font.MONOSPACED);
        StyleConstants.setForeground(styleSetScore2, ArcadeTheme.gold());
        drawScore(0);
        add(scorepanel);

        progressLabel.setFont(new Font(Font.MONOSPACED, Font.BOLD, 12));
        progressLabel.setForeground(ArcadeTheme.text());
        progressLabel.setBounds(railX, scoreTop + 74, railWidth, 25);
        add(progressLabel);
        MatchClock matchClock = null;
        if (gameMode == GameMode.TIME_LIMIT) {
            matchClock = new MatchClock(Objects.requireNonNull(timeLimit, "timeLimit"), clock);
            timeLabel = sidebarLabel("Time 00:00", 14, ArcadeTheme.gold());
            timeLabel.setBounds(railX, scoreTop + 103, railWidth, 24);
            add(timeLabel);
        }

        controller = new GameController(this, board, engine, clock, matchClock,
            Objects.requireNonNull(battleEvents, "battleEvents"));
        JButton menuButton = new JButton("MENU");
        MenuButtons.styleActionButton(menuButton);
        menuButton.setOpaque(true);
        menuButton.setBounds(railX, HEIGHT - 49, railWidth, 38);
        menuButton.addActionListener(event -> controller.exitToMenu());
        add(menuButton);

        playerKeyListener = new PlayerKeyListener();
		addKeyListener(playerKeyListener);
		setFocusable(true);
		requestFocus();
        setFocusTraversalKeysEnabled(false);
    }
    
    private static JLabel sidebarLabel(String text, int size, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(new Font(Font.MONOSPACED, Font.BOLD, size));
        label.setForeground(color);
        return label;
    }

    Difficulty getDifficulty() { return difficulty; }
    GameMode getGameMode() { return gameMode; }
    GameController controller() { return controller; }
    GameAudio audio() {
        GameAudio configured = maincontainer.audio();
        return configured == null ? GameAudio.shared() : configured;
    }

    void startGame() { controller.start(); }

    void stopGame() { controller.stop(); }

    protected void drawNextBoard(GameSnapshot.Piece next) {
		nextblockpanel.drawNextBoard(next);
	}

    private void drawHeldBoard(GameSnapshot.Piece held, boolean available) {
        heldblockpanel.drawPiece(held);
        holdLabel.setText(holdText(available));
        holdLabel.setForeground(available ? ArcadeTheme.accent() : ArcadeTheme.muted());
    }

    private static String holdText(boolean available) {
        String key = KeyEvent.getKeyText(Maincontainer.HOLD).toUpperCase(java.util.Locale.ROOT);
        return available ? "HOLD · " + key : "HOLD · USED";
    }

    protected void drawScore(int score) {
        this.score = score;
        this.scorepanel.setText("SCORE\n" + this.score);
        docScore = scorepanel.getStyledDocument();
		docScore.setCharacterAttributes(0, 5, styleSetScore1, false);
        docScore.setCharacterAttributes(6, docScore.getLength() - 6, styleSetScore2, false);
    }

    void showSnapshot(GameSnapshot snapshot) {
        progressLabel.setText("LV " + snapshot.level() + "  ·  LINES " + snapshot.clearedLines());
        drawScore(snapshot.score());
        drawNextBoard(snapshot.next());
        drawHeldBoard(snapshot.held(), snapshot.holdAvailable());
        if (snapshot.paused() && pausepanel == null) gamePause();
        if (!snapshot.paused() && pausepanel != null) gameRestart();
    }

    void showRemainingTime(long seconds) {
        if (timeLabel != null) {
            timeLabel.setText(String.format("Time %02d:%02d", seconds / 60, seconds % 60));
        }
    }

    protected void gameOver() {
        gameOver("Game Over");
    }

    void gameOver(String title) {
        if (resultFinalized) return;
        resultFinalized = true;
        controller.stop();
        var rankings = ScoreStore.readRanked(gameMode);
        if (rankings.size() >= 10 && score <= rankings.get(9).score()) {
            maincontainer.exitGameEnterScoreboard(null, score, difficulty, gameMode);
            return;
        }
        gameOverPanel = new JPanel() {
		    @Override 
		    protected void paintComponent(Graphics g) {
			    super.paintComponent(g);
			    Graphics2D g2d = (Graphics2D) g.create();
			    g2d.setColor(changeColor(new Color(0, 0, 0, 200)));
			    g2d.fillRect(0, 0, getWidth(), getHeight());
                g2d.dispose();
		    }
        };
        gameOverPanel.setOpaque(false);
        gameOverPanel.setBounds(0, 0, WIDTH, HEIGHT);
        gameOverPanel.setLayout(new GridBagLayout());
        
        JPanel gridPanel = new JPanel(new GridLayout(0, 1));
        gridPanel.setOpaque(false);

            JLabel gotext = new JLabel(title, SwingConstants.CENTER);
            gotext.setFont(new Font("Courier", Font.BOLD, 30));
            gotext.setForeground(ArcadeTheme.gold());

            JLabel sctext = new JLabel("Your score is " + score, SwingConstants.CENTER);
            sctext.setFont(new Font("Courier", Font.BOLD, 16));
            sctext.setForeground(changeColor(Color.WHITE));

            JLabel entext = new JLabel("Enter your name", SwingConstants.CENTER);
            entext.setFont(sctext.getFont());
            entext.setForeground(changeColor(Color.WHITE));

            setUserNameText = new JLabel("PLAYER", SwingConstants.CENTER);
            setUserNameText.setFont(gotext.getFont());
            setUserNameText.setForeground(changeColor(new Color(255, 255, 255, 90)));

        int gridPanelHeight = gotext.getPreferredSize().height + sctext.getPreferredSize().height + entext.getPreferredSize().height + setUserNameText.getPreferredSize().height + 50;
        gridPanel.setPreferredSize(new Dimension(WIDTH, gridPanelHeight));

        gridPanel.add(gotext);
        gridPanel.add(sctext);
        gridPanel.add(entext);
        gridPanel.add(setUserNameText);
        gameOverPanel.add(gridPanel);

        add(gameOverPanel);
        setComponentZOrder(gameOverPanel, 0);
        revalidate();
        repaint();

        userNameBuffer = new StringBuffer();
        removeKeyListener(playerKeyListener);
        UserNameListener userNameListener = new UserNameListener();
        addKeyListener(userNameListener);
        requestFocusInWindow();
    }

    private void saveScore() {
        ScoreStore.append(this.userName, this.score, difficulty, gameMode);
    }

    protected void gamePause() {
        pausepanel = new JPanel() {
		    @Override 
		    protected void paintComponent(Graphics g) {
			    super.paintComponent(g);
			    Graphics2D g2d = (Graphics2D) g.create();
			    g2d.setColor(new Color(6, 12, 30, 205));
			    g2d.fillRect(0, 0, board.getWidth(), board.getHeight());
                g2d.dispose();
		    }
	    };
        pausepanel.setOpaque(false);
        pausepanel.setBounds(10, 10, board.getWidth(), board.getHeight());
        pausepanel.setLayout(new GridBagLayout());
        JPanel textpanel = new JPanel(new GridLayout(3, 1, 0, 10));
        textpanel.setOpaque(false);

            JLabel pause = new JLabel("- PAUSED -", SwingConstants.CENTER);
            pause.setFont(new Font("Courier", Font.BOLD, 20));
            pause.setForeground(ArcadeTheme.accent());

            JLabel explane = new JLabel("press pause to resume", SwingConstants.CENTER);
            explane.setFont(new Font("Courier", Font.BOLD, 13));
            explane.setForeground(changeColor(Color.WHITE));

            JLabel exit = new JLabel("press enter to exit", SwingConstants.CENTER);
            exit.setFont(new Font("Courier", Font.BOLD, 13));
            exit.setForeground(changeColor(Color.WHITE));

        int h = pause.getPreferredSize().height + explane.getPreferredSize().height + exit.getPreferredSize().height;
        textpanel.setPreferredSize(new Dimension(board.getWidth(), h+20));

        textpanel.add(pause);
        textpanel.add(explane);
        textpanel.add(exit);
        pausepanel.add(textpanel);

        add(pausepanel);
        setComponentZOrder(pausepanel, 0);
        revalidate();
        repaint();
    }

    protected void gameExit() {
        controller.exitToMenu();
    }

    void returnToStartScreen() {
        maincontainer.exitGameEnterStart();
    }

    protected void gameRestart() {
        if (pausepanel != null) remove(pausepanel);
        pausepanel = null;
        revalidate();
        repaint();
    }

    public class PlayerKeyListener implements KeyListener {
		@Override
		public void keyTyped(KeyEvent e) {}

		@Override
		public void keyPressed(KeyEvent e) {
			controller.handleKey(e.getKeyCode());
		}

		@Override
		public void keyReleased(KeyEvent e) {}
	}

    public class UserNameListener implements KeyListener {

        @Override
		public void keyTyped(KeyEvent e) {}

        @Override 
        public void keyPressed(KeyEvent e) {
            char c = e.getKeyChar();
            int i = e.getKeyCode();
            if (((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) && userNameBuffer.length() < 10) { // 영문 대소문자와 숫자 0~9를 최대 10자까지 입력한다.
                userNameBuffer.append(c);
                setUserNameText.setText(userNameBuffer.toString());
                setUserNameText.setForeground(changeColor(Color.WHITE));
            } else if (i == KeyEvent.VK_BACK_SPACE && !userNameBuffer.isEmpty()) {
                userNameBuffer.deleteCharAt(userNameBuffer.length()-1);
                setUserNameText.setText(userNameBuffer.toString());
                if (userNameBuffer.isEmpty()) {
                    setUserNameText.setForeground(changeColor(new Color(255, 255, 255, 90)));
                    setUserNameText.setText("PLAYER");
                }
            } else if (i == KeyEvent.VK_ENTER) {
                userName = setUserNameText.getText();
                removeKeyListener(this);
                saveScore();
                maincontainer.exitGameEnterScoreboard(userName, score, difficulty, gameMode);
            } else e.consume();
        }

        @Override 
        public void keyReleased(KeyEvent e) {}
    }
}
