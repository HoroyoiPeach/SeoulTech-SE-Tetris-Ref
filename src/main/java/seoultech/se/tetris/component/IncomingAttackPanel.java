package seoultech.se.tetris.component;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import seoultech.se.tetris.attack.AttackQueue;
import seoultech.se.tetris.attack.AttackRow;

/** Displays the exact pending attack shape using text as well as color. */
final class IncomingAttackPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final JLabel title = new JLabel("INCOMING 0/10", SwingConstants.CENTER);
    private final JTextArea rows = new JTextArea(AttackQueue.MAX_ROWS, 0);

    IncomingAttackPanel(String componentPrefix) {
        super(new BorderLayout(0, 3));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(6, 5, 5, 5));
        title.setName(componentPrefix + "Incoming");
        title.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        title.setForeground(BattleChrome.alert());
        rows.setName(componentPrefix + "IncomingRows");
        rows.setEditable(false);
        rows.setFocusable(false);
        rows.setOpaque(false);
        rows.setFont(new Font(Font.MONOSPACED, Font.BOLD, 8));
        rows.setForeground(BattleChrome.muted());
        add(title, BorderLayout.NORTH);
        add(rows, BorderLayout.CENTER);
        showRows(List.of());
    }

    void refreshTheme() {
        title.setForeground(BattleChrome.alert());
        rows.setForeground(BattleChrome.muted());
        repaint();
    }

    void setHudScale(float scale) {
        float titleSize = Math.max(8f, Math.round(11f * scale));
        float rowSize = Math.max(7f, Math.round(8f * scale));
        if (title.getFont().getSize2D() != titleSize) title.setFont(title.getFont().deriveFont(titleSize));
        if (rows.getFont().getSize2D() != rowSize) rows.setFont(rows.getFont().deriveFont(rowSize));
    }

    void showRows(List<AttackRow> attacks) {
        List<AttackRow> safeRows = List.copyOf(attacks);
        title.setText("INCOMING " + safeRows.size() + "/" + AttackQueue.MAX_ROWS);
        StringBuilder shapes = new StringBuilder();
        for (AttackRow attack : safeRows) {
            if (!shapes.isEmpty()) shapes.append('\n');
            for (int column = 0; column < attack.width(); column++) {
                shapes.append(attack.occupiedAt(column) ? 'G' : '.');
            }
        }
        rows.setText(shapes.toString());
        setToolTipText(safeRows.isEmpty() ? "No incoming lines" : safeRows.size() + " incoming lines");
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D copy = (Graphics2D) graphics.create();
        BattleChrome.paintCard(copy, getWidth(), getHeight(), BattleChrome.alert(), !rows.getText().isEmpty());
        copy.dispose();
        super.paintComponent(graphics);
    }

    JLabel title() {
        return title;
    }

    JTextArea rows() {
        return rows;
    }
}
