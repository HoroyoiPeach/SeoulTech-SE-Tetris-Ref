package seoultech.se.tetris.component;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.KeyStroke;
import seoultech.se.tetris.game.MatchDecision;
import seoultech.se.tetris.network.P2PBattleSession.Phase;
import seoultech.se.tetris.network.P2PBattleSession.View;

/** Persistent end-of-round summary shown until both peers acknowledge the result. */
final class P2PResultView extends JPanel {
    private static final long serialVersionUID = 1L;

    private final JLabel score = label(" ", 18);
    private final JLabel readiness = label(" ", 14);
    private final JButton continueButton = new JButton("CONTINUE");
    private final JButton disconnectButton = new JButton("DISCONNECT");

    P2PResultView(Runnable acknowledge, Runnable disconnect) {
        super(new BorderLayout(12, 4));
        setName("p2pResultView");
        setOpaque(false);
        setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 8, 4, 8));
        score.setName("matchResultScore");
        readiness.setName("matchResultReadiness");
        continueButton.setName("resultContinueButton");
        disconnectButton.setName("resultDisconnectButton");
        MenuButtons.styleActionButton(continueButton);
        MenuButtons.styleActionButton(disconnectButton);
        continueButton.setFocusable(true);
        disconnectButton.setFocusable(true);
        continueButton.setFocusPainted(true);
        disconnectButton.setFocusPainted(true);
        continueButton.addActionListener(event -> acknowledge.run());
        disconnectButton.addActionListener(event -> disconnect.run());
        bind(continueButton, KeyEvent.VK_ENTER, continueButton::doClick);
        bind(disconnectButton, KeyEvent.VK_ENTER, disconnectButton::doClick);
        bind(continueButton, KeyEvent.VK_DOWN, disconnectButton::requestFocusInWindow);
        bind(continueButton, KeyEvent.VK_RIGHT, disconnectButton::requestFocusInWindow);
        bind(disconnectButton, KeyEvent.VK_UP, continueButton::requestFocusInWindow);
        bind(disconnectButton, KeyEvent.VK_LEFT, continueButton::requestFocusInWindow);
        JPanel summary = new JPanel(new GridLayout(2, 1));
        summary.setOpaque(false);
        summary.add(score);
        summary.add(readiness);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        actions.setOpaque(false);
        actions.add(continueButton);
        actions.add(disconnectButton);
        add(summary, BorderLayout.CENTER);
        add(actions, BorderLayout.EAST);
    }

    void render(View view) {
        if (view.phase() != Phase.RESULT || view.match() == null) {
            throw new IllegalArgumentException("A final match is required");
        }
        MatchDecision decision = view.match().decision().orElseThrow();
        int ownScore = view.host() ? decision.localScore() : decision.remoteScore();
        int opponentScore = view.host() ? decision.remoteScore() : decision.localScore();
        score.setText("YOU " + ownScore + "   ·   OPPONENT " + opponentScore);
        boolean localReady = view.host() ? view.hostReady() : view.guestReady();
        boolean peerReady = view.host() ? view.guestReady() : view.hostReady();
        readiness.setText(view.delayed()
            ? localReady ? "Connection interrupted · result saved" : "Connection interrupted · continue or disconnect"
            : localReady ? "Waiting for opponent…"
            : peerReady ? "Opponent is ready" : "Review the result, then continue");
        continueButton.setEnabled(!localReady);
    }

    void requestContinueFocus() {
        continueButton.requestFocusInWindow();
    }

    void refreshTheme() {
        score.setForeground(BattleChrome.text());
        readiness.setForeground(BattleChrome.muted());
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D copy = (Graphics2D) graphics.create();
        BattleChrome.paintCard(copy, getWidth(), getHeight(), BattleChrome.cyan(), false);
        copy.dispose();
        super.paintComponent(graphics);
    }

    private static void bind(JComponent component, int key, Runnable action) {
        KeyStroke stroke = KeyStroke.getKeyStroke(key, 0);
        component.getInputMap(JComponent.WHEN_FOCUSED).put(stroke, stroke);
        component.getActionMap().put(stroke, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { action.run(); }
        });
    }

    private static JLabel label(String text, int size) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font(Font.MONOSPACED, Font.BOLD, size));
        label.setForeground(BattleChrome.text());
        return label;
    }
}
