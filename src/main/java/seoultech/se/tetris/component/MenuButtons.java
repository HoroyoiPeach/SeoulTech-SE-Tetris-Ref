package seoultech.se.tetris.component;

import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JPanel;
import javax.swing.plaf.basic.BasicButtonUI;
import seoultech.se.tetris.audio.GameAudio;

final class MenuButtons<T extends JPanel> {
    private static final String CONFIRM_SOUND_INSTALLED = "tetris.confirmSoundInstalled";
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
        if (!Boolean.TRUE.equals(button.getClientProperty(CONFIRM_SOUND_INSTALLED))) {
            button.putClientProperty(CONFIRM_SOUND_INSTALLED, Boolean.TRUE);
            button.addActionListener(event -> playConfirm());
        }
    }

    static void playConfirm() {
        GameAudio.shared().play(GameAudio.Effect.MENU_CONFIRM);
    }

    static void playSelect() {
        GameAudio.shared().play(GameAudio.Effect.MENU_SELECT);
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
        int next = Math.floorMod(index, buttons.size());
        if (next == currentSelected) return;
        playSelect();
        selected().setOpaque(false);
        currentSelected = next;
        selected().setOpaque(true);
        for (T button : buttons) button.repaint();
    }

    void selectItem(T button) {
        int index = buttons.indexOf(button);
        if (index >= 0) select(index);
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
