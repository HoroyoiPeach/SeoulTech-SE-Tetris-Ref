package seoultech.se.tetris.component;

import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JPanel;
import javax.swing.plaf.basic.BasicButtonUI;

final class MenuButtons<T extends JPanel> {
    private final List<T> buttons = new ArrayList<>();
    private final Insets insets;
    private int currentSelected;

    MenuButtons() {
        this(new Insets(0, 0, 0, 0));
    }

    MenuButtons(Insets insets) {
        this.insets = insets;
    }

    static void styleActionButton(AbstractButton button) {
        button.setUI(new BasicButtonUI());
        button.setFont(ArcadeTheme.menuFont());
        button.setForeground(ArcadeTheme.text());
        button.setBackground(ArcadeTheme.surface());
        button.setBorder(ArcadeTheme.restingBorder());
        button.setContentAreaFilled(true);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setFocusable(false);
    }

    void add(JPanel parent, T button) {
        if (buttons.size() > 10) return; // 기존 등록 상한: 최대 11개.
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = buttons.size();
        gbc.fill = GridBagConstraints.NONE;
        gbc.insets = insets;
        button.setOpaque(buttons.isEmpty());
        parent.add(button, gbc);
        buttons.add(button);
    }

    void move(int direction) {
        select(Math.floorMod(currentSelected + direction, buttons.size()));
    }

    void select(int index) {
        selected().setOpaque(false);
        currentSelected = Math.floorMod(index, buttons.size());
        selected().setOpaque(true);
        for (T button : buttons) button.repaint();
    }

    T selected() {
        return buttons.get(currentSelected);
    }

    int selectedIndex() {
        return currentSelected;
    }

    int size() {
        return buttons.size();
    }
}
