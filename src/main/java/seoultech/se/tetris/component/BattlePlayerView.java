package seoultech.se.tetris.component;

import static seoultech.se.tetris.component.Maincontainer.changeColor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import seoultech.se.tetris.attack.AttackRow;
import seoultech.se.tetris.game.GameSnapshot;
import seoultech.se.tetris.game.MatchOutcome;

/** One player's board, points, next/held pieces and incoming rows on either battle screen. */
final class BattlePlayerView extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final double NORMAL_BOARD_RATIO = 330.0 / 580.0;
    private static final Dimension BOARD_SIZE = new Dimension(180, 316);
    private final boolean classicSidebar;
    private final Board board = new Board();
    private final JLabel result = new JLabel("", SwingConstants.CENTER);
    private final Nextblockpanel next = new Nextblockpanel();
    private final Nextblockpanel held = new Nextblockpanel();
    private final JLabel score = new JLabel("SCORE 0", SwingConstants.CENTER);
    private final JLabel playerTitle = new JLabel("", SwingConstants.CENTER);
    private final JLabel nextTitle = new JLabel("NEXT", SwingConstants.CENTER);
    private final JLabel holdTitle = new JLabel("HOLD", SwingConstants.CENTER);
    private final JLabel scoreTitle = new JLabel("Scores", SwingConstants.CENTER);
    private final IncomingAttackPanel incoming;
    private JPanel scoreArea;
    private final Color accent;
    private float hudScale = -1f;

    BattlePlayerView(String titleText, String componentPrefix) {
        this(titleText, componentPrefix, true);
    }

    static BattlePlayerView local(String titleText, String componentPrefix) {
        return new BattlePlayerView(titleText, componentPrefix, false);
    }

    private BattlePlayerView(String titleText, String componentPrefix, boolean classicSidebar) {
        super(new BorderLayout(3, 3));
        this.classicSidebar = classicSidebar;
        accent = titleText.contains("2") || "OPPONENT".equals(titleText)
            ? BattleChrome.gold() : BattleChrome.cyan();
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(7, 7, 7, 7));
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        playerTitle.setText(titleText);
        playerTitle.setFont(new Font(Font.MONOSPACED, Font.BOLD, 15));
        playerTitle.setForeground(accent);
        heading.add(playerTitle, BorderLayout.CENTER);
        score.setName(componentPrefix + "Score");
        score.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        score.setForeground(changeColor(Color.RED));
        if (!classicSidebar) heading.add(score, BorderLayout.EAST);
        add(heading, BorderLayout.NORTH);
        board.setName(componentPrefix + "Board");
        board.setLayout(new GridBagLayout());
        result.setName(componentPrefix + "Result");
        result.setVisible(false);
        result.setOpaque(true);
        result.setFont(new Font(Font.MONOSPACED, Font.BOLD, 32));
        board.add(result);
        board.setPreferredSize(classicSidebar ? BOARD_SIZE : new Dimension(180, 330));

        if (!classicSidebar) {
            JPanel information = localInformation(componentPrefix);
            incoming = findIncoming(information);
            add(new LocalBattleContentPanel(new AspectPanel(board, NORMAL_BOARD_RATIO), information),
                BorderLayout.CENTER);
            return;
        }

        JPanel nextArea = pieceArea(next, nextTitle, componentPrefix + "Next");
        JPanel holdArea = pieceArea(held, holdTitle, componentPrefix + "Hold");
        JPanel scoreArea = p2pScoreArea();
        score.setText("0");
        incoming = new IncomingAttackPanel(componentPrefix);
        JPanel information = new P2PSidebarPanel(nextArea, holdArea, scoreArea, incoming);
        add(new BattleContentPanel(new AspectPanel(board, NORMAL_BOARD_RATIO), information),
            BorderLayout.CENTER);
    }

    private JPanel p2pScoreArea() {
        scoreArea = new JPanel(new GridLayout(2, 1));
        scoreArea.setOpaque(false);
        scoreArea.setBackground(BattleChrome.panel());
        scoreArea.setOpaque(true);
        scoreArea.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(accent), BorderFactory.createEmptyBorder(2, 8, 2, 8)));
        scoreTitle.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 18));
        scoreTitle.setForeground(BattleChrome.muted());
        score.setHorizontalAlignment(SwingConstants.RIGHT);
        score.setFont(new Font(Font.MONOSPACED, Font.BOLD, 18));
        score.setForeground(accent);
        scoreArea.add(scoreTitle);
        scoreArea.add(score);
        return scoreArea;
    }

    private JPanel localInformation(String componentPrefix) {
        JPanel information = new JPanel(new GridLayout(1, 3, 3, 0));
        information.setOpaque(false);
        JPanel nextArea = pieceArea(next, nextTitle, componentPrefix + "Next");
        JPanel holdArea = pieceArea(held, holdTitle, componentPrefix + "Hold");
        IncomingAttackPanel originalIncoming = new IncomingAttackPanel(componentPrefix);
        information.add(nextArea);
        information.add(holdArea);
        information.add(originalIncoming);
        return information;
    }

    private static JPanel pieceArea(Nextblockpanel preview, JLabel title, String name) {
        preview.setPreferredSize(new Dimension(140, 140));
        preview.setName(name);
        JPanel area = new JPanel(new BorderLayout());
        area.setOpaque(false);
        title.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        title.setForeground(BattleChrome.muted());
        area.add(title, BorderLayout.NORTH);
        area.add(new AspectPanel(preview, 1.0), BorderLayout.CENTER);
        return area;
    }

    private static IncomingAttackPanel findIncoming(JPanel information) {
        for (java.awt.Component child : information.getComponents()) {
            if (child instanceof IncomingAttackPanel panel) return panel;
        }
        throw new IllegalStateException("Local battle HUD requires an incoming attack panel");
    }

    void show(GameSnapshot snapshot,
            List<AttackRow> attacks) {
        board.showSnapshot(snapshot);
        next.drawNextBoard(snapshot.next());
        held.drawPiece(snapshot.held());
        holdTitle.setText(snapshot.holdAvailable() ? "HOLD" : "HOLD · USED");
        holdTitle.setForeground(snapshot.holdAvailable() ? BattleChrome.muted() : BattleChrome.alert());
        score.setText(classicSidebar ? Integer.toString(snapshot.score()) : "SCORE " + snapshot.score());
        incoming.showRows(attacks);
    }

    void showOutcome(MatchOutcome outcome, boolean firstPlayer) {
        if (outcome == null) {
            result.setVisible(false);
            return;
        }
        String text = switch (outcome) {
            case DRAW -> "DRAW";
            case LOCAL_WIN -> firstPlayer ? "WIN" : "LOSE";
            case REMOTE_WIN -> firstPlayer ? "LOSE" : "WIN";
        };
        if (result.isVisible() && text.equals(result.getText())) return;
        result.setText(text);
        styleResult();
        result.setVisible(true);
    }

    private void styleResult() {
        Color color = switch (result.getText()) {
            case "WIN" -> BattleChrome.gold();
            case "LOSE" -> BattleChrome.alert();
            default -> BattleChrome.text();
        };
        result.setForeground(color);
        result.setBackground(BattleChrome.background());
        result.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(color, 2),
            BorderFactory.createEmptyBorder(3, 7, 3, 7)));
    }

    void refreshTheme() {
        if (result.isVisible()) styleResult();
        playerTitle.setForeground(accent());
        nextTitle.setForeground(BattleChrome.muted());
        holdTitle.setForeground(BattleChrome.muted());
        scoreTitle.setForeground(BattleChrome.muted());
        score.setForeground(classicSidebar ? accent() : changeColor(Color.RED));
        if (scoreArea != null) {
            scoreArea.setBackground(BattleChrome.panel());
            scoreArea.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accent()), BorderFactory.createEmptyBorder(2, 8, 2, 8)));
        }
        board.refreshTheme();
        next.refreshTheme();
        held.refreshTheme();
        incoming.refreshTheme();
        repaint();
    }

    private Color accent() {
        return "OPPONENT".equals(playerTitle.getText()) || playerTitle.getText().contains("2")
            ? BattleChrome.gold() : BattleChrome.cyan();
    }

    @Override public void doLayout() {
        float scale = Math.max(0.75f, Math.min(1.5f,
            Math.min(getWidth() / 300f, getHeight() / 520f)));
        if (Math.abs(scale - hudScale) >= 0.01f) {
            hudScale = scale;
            applyFontSize(result, 32f * scale);
            applyFontSize(playerTitle, 15f * scale);
            applyFontSize(nextTitle, 11f * scale);
            applyFontSize(holdTitle, 11f * scale);
            applyFontSize(scoreTitle, 18f * scale);
            applyFontSize(score, (classicSidebar ? 18f : 11f) * scale);
            incoming.setHudScale(scale);
        }
        super.doLayout();
    }

    private static void applyFontSize(JLabel label, float size) {
        float rounded = Math.max(8f, Math.round(size));
        if (label.getFont().getSize2D() != rounded) label.setFont(label.getFont().deriveFont(rounded));
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D copy = (Graphics2D) graphics.create();
        BattleChrome.paintCard(copy, getWidth(), getHeight(), accent(), false);
        copy.dispose();
        super.paintComponent(graphics);
    }

    /** Keeps the battle board at the same proportions as the normal game board. */
    private static final class AspectPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private final JComponent content;
        private final double ratio;

        private AspectPanel(JComponent content, double ratio) {
            this.content = content;
            this.ratio = ratio;
            setOpaque(false);
            setLayout(null);
            add(content);
        }

        @Override public Dimension getPreferredSize() {
            Insets insets = getInsets();
            Dimension preferred = content.getPreferredSize();
            return new Dimension(preferred.width + insets.left + insets.right,
                preferred.height + insets.top + insets.bottom);
        }

        @Override public void doLayout() {
            Insets insets = getInsets();
            int availableWidth = Math.max(0, getWidth() - insets.left - insets.right);
            int availableHeight = Math.max(0, getHeight() - insets.top - insets.bottom);
            int width = availableWidth;
            int height = (int) Math.round(width / ratio);
            if (height > availableHeight) {
                height = availableHeight;
                width = (int) Math.round(height * ratio);
            }
            content.setBounds(insets.left + (availableWidth - width) / 2,
                insets.top + (availableHeight - height) / 2, width, height);
        }
    }

    /** Mirrors the normal game's board-left and information-right composition. */
    private static final class BattleContentPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int GAP = 4;
        private final JComponent board;
        private final JComponent information;

        private BattleContentPanel(JComponent board, JComponent information) {
            this.board = board;
            this.information = information;
            setOpaque(false);
            setLayout(null);
            add(board);
            add(information);
        }

        @Override public Dimension getPreferredSize() {
            Dimension boardSize = board.getPreferredSize();
            return new Dimension(boardSize.width + GAP + 90, boardSize.height);
        }

        @Override public void doLayout() {
            int width = getWidth();
            int height = getHeight();
            double informationShare = width < 360 ? 0.45 : 0.30;
            int informationWidth = Math.min(140, (int) Math.round(width * informationShare));
            int gap = width > informationWidth ? GAP : 0;
            int boardWidth = Math.max(0, width - informationWidth - gap);
            board.setBounds(0, 0, boardWidth, height);
            information.setBounds(boardWidth + gap, 0, informationWidth, height);
        }
    }

    /** Uses a bottom HUD when narrow and moves it beside the board when the player column widens. */
    private static final class LocalBattleContentPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int GAP = 5;
        private static final int SIDE_HUD_THRESHOLD = 380;
        private final JComponent board;
        private final JComponent information;
        private boolean sideHud;

        private LocalBattleContentPanel(JComponent board, JComponent information) {
            this.board = board;
            this.information = information;
            setOpaque(false);
            setLayout(null);
            add(board);
            add(information);
        }

        @Override public Dimension getPreferredSize() {
            Dimension boardSize = board.getPreferredSize();
            return new Dimension(boardSize.width, boardSize.height + GAP + 110);
        }

        @Override public void doLayout() {
            int width = getWidth();
            int height = getHeight();
            if (width >= SIDE_HUD_THRESHOLD) {
                setSideHud(true);
                int informationWidth = Math.min(180, Math.max(120, width * 30 / 100));
                int boardWidth = Math.max(0, width - informationWidth - GAP);
                board.setBounds(0, 0, boardWidth, height);
                information.setBounds(boardWidth + GAP, 0, informationWidth, height);
                return;
            }
            setSideHud(false);
            int informationHeight = Math.min(height,
                Math.max(information.getPreferredSize().height, Math.max(88, height / 4)));
            int boardHeight = Math.max(0, height - informationHeight - GAP);
            board.setBounds(0, 0, width, boardHeight);
            information.setBounds(0, boardHeight + GAP, width, informationHeight);
        }

        private void setSideHud(boolean value) {
            if (sideHud == value) return;
            sideHud = value;
            information.setLayout(value ? new GridLayout(3, 1, 0, GAP)
                : new GridLayout(1, 3, GAP, 0));
        }
    }

    /** Keeps every status readable while shrinking the expendable NEXT preview first. */
    private static final class P2PSidebarPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int GAP = 4;
        private final JComponent next;
        private final JComponent held;
        private final JComponent score;
        private final JComponent incoming;

        private P2PSidebarPanel(JComponent next, JComponent held, JComponent score, JComponent incoming) {
            this.next = next;
            this.held = held;
            this.score = score;
            this.incoming = incoming;
            setOpaque(false);
            setLayout(null);
            add(next);
            add(held);
            add(score);
            add(incoming);
        }

        @Override public Dimension getPreferredSize() {
            return new Dimension(140, next.getPreferredSize().height + held.getPreferredSize().height
                + score.getPreferredSize().height + incoming.getPreferredSize().height + 3 * GAP);
        }

        @Override public void doLayout() {
            int width = getWidth();
            int height = getHeight();
            int incomingHeight = Math.min(incoming.getPreferredSize().height, height);
            int remaining = Math.max(0, height - incomingHeight);
            int incomingGap = remaining > 0 ? GAP : 0;
            remaining = Math.max(0, remaining - incomingGap);
            int scoreHeight = Math.min(score.getPreferredSize().height, remaining);
            remaining -= scoreHeight;
            int scoreGap = remaining > 0 ? GAP : 0;
            int previewsHeight = Math.max(0, remaining - scoreGap);
            int previewGap = previewsHeight > 1 ? GAP : 0;
            int nextHeight = Math.min(next.getPreferredSize().height,
                Math.max(0, (previewsHeight - previewGap) / 2));
            int heldHeight = Math.min(held.getPreferredSize().height,
                Math.max(0, previewsHeight - previewGap - nextHeight));
            next.setBounds(0, 0, width, nextHeight);
            held.setBounds(0, nextHeight + previewGap, width, heldHeight);
            int scoreY = nextHeight + previewGap + heldHeight + scoreGap;
            score.setBounds(0, scoreY, width, scoreHeight);
            incoming.setBounds(0, scoreY + scoreHeight + incomingGap,
                width, incomingHeight);
        }
    }
}
