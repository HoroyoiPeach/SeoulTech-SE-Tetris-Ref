package seoultech.se.tetris.component;

import javax.swing.*;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;


import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.List;
import seoultech.se.tetris.Difficulty;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.score.ScoreStore;

public class Scoreboardpanel extends JPanel{
    private static final List<GameMode> RANKED_MODES = List.of(GameMode.CLASSIC, GameMode.ITEM, GameMode.ITEM_RUSH);

    private Maincontainer maincontainer;
    private final Runnable onExit;
    private JTextPane scorepanel;
    private PlayerKeyListener playerKeyListener;
    private int HEIGHT;
    private int WIDTH;
    private GameMode selectedMode;
    private final JToggleButton[] modeButtons = new JToggleButton[RANKED_MODES.size() + 1];
    private List<ScoreStore.Score> visibleScores = List.of();
    private ScoreStore.Score highlightedScore;

    public Scoreboardpanel(Maincontainer maincontainer) {
        this(maincontainer, null, maincontainer::exitScoreboardEnterStart);
    }

    public Scoreboardpanel(Maincontainer maincontainer, GameMode mode) {
        this(maincontainer, mode, maincontainer::exitScoreboardEnterStart);
    }

    Scoreboardpanel(Maincontainer maincontainer, GameMode mode, Runnable onExit) {
        setLayout(null);
        setBackground(ArcadeTheme.background());
        setBorder(BorderFactory.createEmptyBorder(20,20,20,20));
        this.maincontainer = maincontainer;
        this.onExit = onExit;
        selectedMode = mode != null && RANKED_MODES.contains(mode) ? mode : null;

        HEIGHT = maincontainer.getConfiguredHeight();
        WIDTH = maincontainer.getConfiguredWidth();

        scorepanel = new JTextPane();
        scorepanel.setEditable(false);
        scorepanel.setFocusable(false);
        scorepanel.setBorder(BorderFactory.createEmptyBorder(10, 15, 12, 12));
        scorepanel.setBackground(ArcadeTheme.surface());
        scorepanel.setMargin(new Insets(10, 10, 10, 10));
        JLabel title = new JLabel("SCORE");
        title.setFont(new Font(Font.MONOSPACED, Font.BOLD, 32));
        title.setForeground(ArcadeTheme.text());
        title.setBounds(22, 14, WIDTH - 44, 42);
        add(title);
        JPanel filters = new JPanel(new GridLayout(1, modeButtons.length, 6, 0));
        filters.setOpaque(false);
        filters.setBounds(22, 68, WIDTH - 44, 36);
        ButtonGroup filterGroup = new ButtonGroup();
        for (int index = 0; index < modeButtons.length; index++) {
            GameMode filterMode = index == 0 ? null : RANKED_MODES.get(index - 1);
            JToggleButton button = new JToggleButton(index == 0 ? "All" : filterMode.displayName());
            MenuButtons.styleActionButton(button);
            button.setFont(button.getFont().deriveFont(14f));
            button.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
            button.setOpaque(false);
            button.addItemListener(event -> {
                button.setOpaque(button.isSelected());
                button.setBorder(button.isSelected()
                    ? BorderFactory.createLineBorder(ArcadeTheme.accent(), 2)
                    : BorderFactory.createEmptyBorder(2, 2, 2, 2));
                button.repaint();
            });
            button.addActionListener(event -> showMode(filterMode));
            modeButtons[index] = button;
            filterGroup.add(button);
            filters.add(button);
        }
        drawScore();
        JScrollPane rankings = new JScrollPane(scorepanel);
        rankings.getVerticalScrollBar().setFocusable(false);
        rankings.getHorizontalScrollBar().setFocusable(false);
        rankings.setBounds(22, 118, WIDTH - 44, HEIGHT - 210);
        rankings.setBorder(BorderFactory.createLineBorder(ArcadeTheme.line()));
        rankings.getViewport().setBackground(ArcadeTheme.surface());
        rankings.setOpaque(false);
        rankings.getViewport().setOpaque(true);

        JPanel buttonpanel = new JPanel();
        buttonpanel.setLayout(new GridLayout());
        buttonpanel.setOpaque(false); // 투명 배경

        JButton exitButton = new JButton("Return to Main");
        MenuButtons.styleActionButton(exitButton);
        exitButton.addActionListener(event -> onExit.run());
        buttonpanel.setBounds((WIDTH - 200) / 2, HEIGHT - 65, 200, 38);
        buttonpanel.add(exitButton);

        add(filters);
        add(rankings);
        add(buttonpanel);

        playerKeyListener = new PlayerKeyListener();
		addKeyListener(playerKeyListener);
		setFocusable(true);
		requestFocus();
    }

    public void drawScore() {
        List<ScoreStore.Score> loadedScores = ScoreStore.readRanked(selectedMode).stream()
            .filter(score -> !score.hasMode() || RANKED_MODES.contains(score.mode()))
            .toList();
        int totalusernum = loadedScores.size();
        visibleScores = loadedScores.subList(0, Math.min(totalusernum, 10));
        StringBuffer sb = new StringBuffer();
        int counter = 1;
        for (int j = 0; j < Math.min(totalusernum, 10); j++) {
            ScoreStore.Score loaded = loadedScores.get(j);
            sb.append(counter + ".\t" + scoreLabel(loaded) + "\n");
            counter++;
        }
        for (int k = 0; k < 10 - Math.min(totalusernum, 10); k++) {
            sb.append(counter + ".\t" + "###: 0\n");
            counter++;
        }
        scorepanel.setText(sb.toString());
        StyledDocument doc = scorepanel.getStyledDocument();
        SimpleAttributeSet styleSet = new SimpleAttributeSet();
		StyleConstants.setFontSize(styleSet, 18);
		StyleConstants.setFontFamily(styleSet, "Courier");
        StyleConstants.setBold(styleSet, true);
		StyleConstants.setForeground(styleSet, ArcadeTheme.text());
		StyleConstants.setSpaceBelow(styleSet, 5f);
        doc.setParagraphAttributes(0, doc.getLength(), styleSet, false);
        doc.setCharacterAttributes(0, doc.getLength(), styleSet, false);
        scorepanel.setStyledDocument(doc);
        int selectedIndex = selectedMode == null ? 0 : RANKED_MODES.indexOf(selectedMode) + 1;
        modeButtons[selectedIndex].setSelected(true);
        applyHighlight();
    }

    private static String scoreLabel(ScoreStore.Score score) {
        String difficulty = score.hasDifficulty() ? " [" + score.difficulty().displayName() + "]" : "";
        String mode = score.hasMode() ? " [" + score.mode().displayName() + "]" : "";
        return score.username() + ": " + score.score() + difficulty + mode;
    }

    private void showMode(GameMode mode) {
        selectedMode = mode;
        drawScore();
        scorepanel.setCaretPosition(0);
        requestFocusInWindow();
    }

    private void cycleMode(int delta) {
        int index = selectedMode == null ? 0 : RANKED_MODES.indexOf(selectedMode) + 1;
        int next = Math.floorMod(index + delta, modeButtons.length);
        MenuButtons.playSelect();
        showMode(next == 0 ? null : RANKED_MODES.get(next - 1));
    }

    void highlightScore(String name, int score, Difficulty difficulty) {
        highlightScore(name, score, difficulty, null);
    }

    void highlightScore(String name, int score, Difficulty difficulty, GameMode mode) {
        highlightedScore = new ScoreStore.Score(name, score, difficulty, mode);
        drawScore();
    }

    private void applyHighlight() {
        if (highlightedScore == null) return;
        int index = visibleScores.lastIndexOf(highlightedScore);
        if (index >= 0) {
            int start = 0;
            for (int row = 0; row < index; row++) {
                start += (row + 1 + ".\t" + scoreLabel(visibleScores.get(row)) + "\n").length();
            }
            start += (index + 1 + ".\t").length();
            String label = scoreLabel(visibleScores.get(index));
            SimpleAttributeSet highlight = new SimpleAttributeSet();
            StyleConstants.setBackground(highlight, new Color(255, 225, 100));
            StyleConstants.setForeground(highlight, Color.BLACK);
            StyleConstants.setBold(highlight, true);
            scorepanel.getStyledDocument().setCharacterAttributes(start, label.length(), highlight, false);
        }
    }

    public class PlayerKeyListener implements KeyListener {
		@Override
		public void keyTyped(KeyEvent e) {
		}

		@Override
		public void keyPressed(KeyEvent e) {
			switch(e.getKeyCode()) {
                case KeyEvent.VK_ENTER:
                    selectEnter();
                    break;
                case KeyEvent.VK_LEFT:
                    cycleMode(-1);
                    break;
                case KeyEvent.VK_RIGHT:
                    cycleMode(1);
                    break;
			}
		}

		@Override
		public void keyReleased(KeyEvent e) {
		}
	}
    protected void selectEnter() {
        MenuButtons.playConfirm();
        onExit.run();
    }
}
