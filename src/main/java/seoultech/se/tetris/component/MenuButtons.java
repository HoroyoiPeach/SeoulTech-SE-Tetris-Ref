package seoultech.se.tetris.component;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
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
        button.setFont(new Font("Courier", Font.BOLD, 16));
        button.setForeground(Maincontainer.changeColor(Color.BLACK));
        button.setBackground(Maincontainer.changeColor(Color.GRAY));
        button.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(false);
        button.setFocusable(false);
    }

    static void styleMenuButton(AbstractButton button) {
        button.setUI(new BasicButtonUI());
        button.setFont(new Font("Courier", Font.BOLD, 16));
        button.setForeground(Maincontainer.changeColor(Color.BLACK));
        button.setBackground(Maincontainer.changeColor(Color.GRAY));
        button.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        button.setContentAreaFilled(false);
        button.setFocusPainted(true);
        button.setRolloverEnabled(false);
        button.setFocusable(true);
        button.setOpaque(button.isFocusOwner());
        button.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent event) {
                button.setOpaque(true);
                button.repaint();
            }

            @Override public void focusLost(FocusEvent event) {
                button.setOpaque(false);
                button.repaint();
            }
        });
        button.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent event) {
                if (button.isEnabled()) {
                    button.setOpaque(true);
                    button.repaint();
                }
            }

            @Override public void mouseExited(MouseEvent event) {
                if (!button.isFocusOwner()) {
                    button.setOpaque(false);
                    button.repaint();
                }
            }
        });
    }

    static void refreshButtonTheme(AbstractButton button) {
        button.setForeground(Maincontainer.changeColor(Color.BLACK));
        button.setBackground(Maincontainer.changeColor(Color.GRAY));
        button.repaint();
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
        selected().setOpaque(false);
        currentSelected = Math.floorMod(currentSelected + direction, buttons.size());
        selected().setOpaque(true);
    }

    T selected() {
        return buttons.get(currentSelected);
    }

    int selectedIndex() {
        return currentSelected;
    }

    static Button button(String buttonName, Runnable action) {
        return new Button(buttonName, action);
    }

    static class Button extends JPanel {
        private static final long serialVersionUID = 1L;

        protected final JLabel text;
        private final transient Runnable action;

        Button(String buttonName) {
            this(buttonName, () -> {});
        }

        Button(String buttonName, Runnable action) {
            this.action = action == null ? () -> {} : action;
            setLayout(new GridBagLayout());
            setBackground(Maincontainer.changeColor(Color.GRAY));
            setOpaque(false);

            text = new JLabel(buttonName, SwingConstants.CENTER);
            text.setFont(new Font("Courier", Font.BOLD, 16));
            text.setForeground(Maincontainer.changeColor(Color.BLACK));
            text.setHorizontalAlignment(JLabel.CENTER);
            add(text);

            Dimension labelSize = text.getPreferredSize();
            setPreferredSize(new Dimension(labelSize.width + 20, labelSize.height + 20));
        }

        protected void isPressed() {
            action.run();
        }
    }
}
