package seoultech.se.tetris.component;

import java.awt.Graphics;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import seoultech.se.tetris.GameMode;

final class LocalBattleModePanel extends JPanel {
    private static final Dimension CHOICE_SIZE = new Dimension(250, 45);
    private final List<JButton> choices = new ArrayList<>();
    private final JLabel rule = new JLabel(" ", JLabel.CENTER);

    LocalBattleModePanel(Consumer<GameMode> start, Runnable back) {
        this(start, back, false);
    }

    LocalBattleModePanel(Consumer<GameMode> start, Runnable back, boolean computerOpponent) {
        super(new GridBagLayout());
        setBackground(ArcadeTheme.background());
        GridBagConstraints position = new GridBagConstraints();
        position.gridx = 0;
        position.gridy = 0;
        position.fill = GridBagConstraints.HORIZONTAL;
        position.insets = new Insets(4, 4, 4, 4);

        JLabel title = new JLabel(computerOpponent ? "CPU BATTLE" : "LOCAL BATTLE", JLabel.CENTER);
        title.setFont(new Font("Courier", Font.BOLD, 28));
        title.setForeground(ArcadeTheme.text());
        add(title, position);
        rule.setName("battleModeHint");
        rule.setFont(ArcadeTheme.statusFont());
        rule.setForeground(ArcadeTheme.muted());
        position.gridy++;
        add(rule, position);
        for (GameMode mode : GameMode.values()) {
            addChoice(mode.displayName().toUpperCase(Locale.ROOT), () -> start.accept(mode),
                () -> showRule(mode), position);
        }
        addChoice("BACK", back, () -> rule.setText("RETURN TO MAIN MENU"), position);
        bind(this, WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, KeyEvent.VK_ESCAPE, back);
        showRule(GameMode.CLASSIC);
    }

    private void addChoice(String label, Runnable action, Runnable selected, GridBagConstraints position) {
        JButton button = new JButton(label);
        MenuButtons.styleActionButton(button);
        button.setPreferredSize(CHOICE_SIZE);
        button.setMinimumSize(CHOICE_SIZE);
        button.setFocusable(true);
        button.setOpaque(true);
        button.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent event) {
                button.setBorder(ArcadeTheme.selectedBorder());
                selected.run();
            }
            @Override public void focusLost(java.awt.event.FocusEvent event) {
                button.setBorder(ArcadeTheme.restingBorder());
            }
        });
        int index = choices.size();
        choices.add(button);
        button.addActionListener(event -> action.run());
        bind(button, WHEN_FOCUSED, KeyEvent.VK_ENTER, () -> button.doClick(0));
        bind(button, WHEN_FOCUSED, KeyEvent.VK_UP, () -> focusChoice(index - 1));
        bind(button, WHEN_FOCUSED, KeyEvent.VK_DOWN, () -> focusChoice(index + 1));
        position.gridy++;
        position.fill = GridBagConstraints.NONE;
        add(button, position);
    }

    private void showRule(GameMode mode) {
        rule.setText(switch (mode) {
            case ITEM -> "ITEM · 10 LINES PER ITEM";
            case ITEM_RUSH -> "ITEM RUSH · 3 LINES PER ITEM";
            case TIME_LIMIT -> "HIGH SCORE WINS AT TIMEOUT";
            case CLASSIC -> "CLASSIC · STANDARD BATTLE RULES";
        });
    }

    private static void bind(JComponent component, int scope, int key, Runnable action) {
        KeyStroke stroke = KeyStroke.getKeyStroke(key, 0);
        component.getInputMap(scope).put(stroke, stroke);
        component.getActionMap().put(stroke, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { action.run(); }
        });
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        ArcadeTheme.paintBackdrop(this, graphics);
    }

    void focusChoice(int index) {
        choices.get(Math.floorMod(index, choices.size())).requestFocusInWindow();
    }
}
