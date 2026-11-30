package seoultech.se.tetris.component;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import seoultech.se.tetris.audio.GameAudio;

/** Shared keyboard, mouse and sound behavior for the two-step battle selection screens. */
abstract class BattleChoicePanel extends JPanel {
    private static final Dimension CHOICE_SIZE = new Dimension(250, 45);
    private final List<JButton> choices = new ArrayList<>();
    protected final JLabel hint = new JLabel(" ", JLabel.CENTER);
    private final GridBagConstraints position = new GridBagConstraints();
    private int selectedIndex;

    BattleChoicePanel(String titleText, String hintName, int initialSelection, Runnable back) {
        super(new GridBagLayout());
        selectedIndex = initialSelection;
        setBackground(ArcadeTheme.background());
        position.gridx = 0;
        position.gridy = 0;
        position.fill = GridBagConstraints.HORIZONTAL;
        position.insets = new Insets(4, 4, 4, 4);

        JLabel title = new JLabel(titleText, JLabel.CENTER);
        title.setFont(new Font("Courier", Font.BOLD, 28));
        title.setForeground(ArcadeTheme.text());
        add(title, position);

        hint.setName(hintName);
        hint.setFont(ArcadeTheme.statusFont());
        hint.setForeground(ArcadeTheme.muted());
        position.gridy++;
        add(hint, position);
        bind(this, WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, KeyEvent.VK_ESCAPE, back);
    }

    final JButton addChoice(String label, Runnable action, Runnable selected) {
        JButton button = new JButton(label);
        MenuButtons.styleActionButton(button);
        button.setPreferredSize(CHOICE_SIZE);
        button.setMinimumSize(CHOICE_SIZE);
        button.setFocusable(true);
        button.setOpaque(true);
        int index = choices.size();
        button.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent event) {
                button.setBorder(ArcadeTheme.selectedBorder());
                selectChoice(index, selected);
            }

            @Override public void focusLost(java.awt.event.FocusEvent event) {
                button.setBorder(ArcadeTheme.restingBorder());
            }
        });
        button.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseEntered(java.awt.event.MouseEvent event) {
                button.requestFocusInWindow();
            }
        });
        choices.add(button);
        button.addActionListener(event -> action.run());
        bind(button, WHEN_FOCUSED, KeyEvent.VK_ENTER, () -> button.doClick(0));
        bind(button, WHEN_FOCUSED, KeyEvent.VK_UP, () -> focusChoice(index - 1));
        bind(button, WHEN_FOCUSED, KeyEvent.VK_DOWN, () -> focusChoice(index + 1));
        position.gridy++;
        position.fill = GridBagConstraints.NONE;
        add(button, position);
        return button;
    }

    private void selectChoice(int index, Runnable selected) {
        if (selectedIndex != index) {
            selectedIndex = index;
            GameAudio.shared().play(GameAudio.Effect.MENU_SELECT);
        }
        selected.run();
    }

    final void focusChoice(int index) {
        choices.get(Math.floorMod(index, choices.size())).requestFocusInWindow();
    }

    private static void bind(JComponent component, int scope, int key, Runnable action) {
        KeyStroke stroke = KeyStroke.getKeyStroke(key, 0);
        component.getInputMap(scope).put(stroke, stroke);
        component.getActionMap().put(stroke, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) {
                action.run();
            }
        });
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        ArcadeTheme.paintBackdrop(this, graphics);
    }
}
