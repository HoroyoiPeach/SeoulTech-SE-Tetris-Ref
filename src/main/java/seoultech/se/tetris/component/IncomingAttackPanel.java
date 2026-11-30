package seoultech.se.tetris.component;

import static seoultech.se.tetris.component.Maincontainer.changeColor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import seoultech.se.tetris.attack.AttackQueue;
import seoultech.se.tetris.attack.AttackRow;

/** Displays the exact pending attack shape on a black Board-style canvas stacked from the bottom. */
final class IncomingAttackPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int DEFAULT_COLUMNS = 10;

    private final JLabel title = new JLabel("INCOMING 0/10", SwingConstants.CENTER);
    private final IncomingRowsArea rows = new IncomingRowsArea();

    IncomingAttackPanel(String componentPrefix) {
        super(new BorderLayout(0, 3));
        setOpaque(true);
        setBackground(changeColor(Color.BLACK));
        setBorder(BorderFactory.createLineBorder(changeColor(Color.GRAY)));
        title.setName(componentPrefix + "Incoming");
        title.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        title.setForeground(changeColor(Color.RED));
        rows.setName(componentPrefix + "IncomingRows");
        rows.setEditable(false);
        rows.setFocusable(false);
        rows.setOpaque(true);
        rows.setBackground(changeColor(Color.BLACK));
        rows.setFont(new Font(Font.MONOSPACED, Font.BOLD, 8));
        rows.setForeground(changeColor(Color.GRAY));
        add(title, BorderLayout.NORTH);
        add(rows, BorderLayout.CENTER);
        showRows(List.of());
    }

    void refreshTheme() {
        setBackground(changeColor(Color.BLACK));
        setBorder(BorderFactory.createLineBorder(changeColor(Color.GRAY)));
        title.setForeground(changeColor(Color.RED));
        rows.setBackground(changeColor(Color.BLACK));
        rows.setForeground(changeColor(Color.GRAY));
        repaint();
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
        rows.setAttackRows(safeRows, shapes.toString());
    }

    JLabel title() {
        return title;
    }

    JTextArea rows() {
        return rows;
    }

    /**
     * Renders pending attack rows from the bottom up on a black Board-style canvas
     * while preserving the plain-text representation on {@link JTextArea#getText()}.
     */
    private static final class IncomingRowsArea extends JTextArea {
        private static final long serialVersionUID = 1L;
        private transient List<AttackRow> pendingRows = List.of();

        private IncomingRowsArea() {
            super(AttackQueue.MAX_ROWS, 0);
        }

        private void setAttackRows(List<AttackRow> attackRows, String textRepresentation) {
            this.pendingRows = attackRows;
            setText(textRepresentation);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(changeColor(Color.BLACK));
                g.fillRect(0, 0, getWidth(), getHeight());

                if (pendingRows.isEmpty()) return;

                Insets insets = getInsets();
                int availableWidth = getWidth() - insets.left - insets.right;
                int availableHeight = getHeight() - insets.top - insets.bottom;
                if (availableWidth <= 0 || availableHeight <= 0) return;

                int columns = pendingRows.getFirst().width() > 0
                        ? pendingRows.getFirst().width()
                        : DEFAULT_COLUMNS;
                int visibleCount = Math.min(pendingRows.size(), AttackQueue.MAX_ROWS);
                int startSlot = AttackQueue.MAX_ROWS - visibleCount;

                Font glyphFont = new Font(Font.MONOSPACED, Font.BOLD, 100);
                FontMetrics metrics = g.getFontMetrics(glyphFont);
                int lineHeight = (int) (metrics.getHeight() * 0.8);
                int cellWidth = metrics.stringWidth(" ");
                if (cellWidth <= 0 || lineHeight <= 0) return;

                double scaleX = (double) availableWidth / (cellWidth * columns);
                double scaleY = (double) availableHeight / (lineHeight * AttackQueue.MAX_ROWS);
                AffineTransform original = g.getTransform();
                g.setFont(glyphFont);
                g.setColor(changeColor(Color.GRAY));
                g.translate(insets.left, insets.top);
                g.scale(scaleX, scaleY);

                for (int i = 0; i < visibleCount; i++) {
                    AttackRow attack = pendingRows.get(i);
                    int slot = startSlot + i;
                    int baselineY = slot * lineHeight + metrics.getAscent();
                    for (int col = 0; col < attack.width(); col++) {
                        if (attack.occupiedAt(col)) {
                            g.drawString("O", col * cellWidth, baselineY);
                        }
                    }
                }
                g.setTransform(original);
            } finally {
                g.dispose();
            }
        }
    }
}
