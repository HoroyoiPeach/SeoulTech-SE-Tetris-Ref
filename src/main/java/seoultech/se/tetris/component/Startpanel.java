package seoultech.se.tetris.component;

import javax.swing.*;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class Startpanel extends JPanel{

    private KeyListener playerKeyListener;
    private Maincontainer maincontainer;
    private int width;
    private int height;
    private final MenuButtons<Button> menu = new MenuButtons<>(new Insets(2, 2, 2, 2));
    private final JLabel hint = new JLabel(" ", SwingConstants.CENTER);

    public Startpanel(Maincontainer maincontainer) {
        width = maincontainer.getConfiguredWidth(); height = maincontainer.getConfiguredHeight();
        this.maincontainer = maincontainer;
        setPreferredSize(new Dimension(width, height));
		setLayout(new GridBagLayout()); // 컴포넌트 간의 배치를 자유롭게 하기 위해서 GridBagLayout을 사용
		setBackground(ArcadeTheme.background());
		setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20)); // padding 값 조절, 필요 시 제거 가능

		// Title 컴포넌트 만들기
        JLabel titlelabel = new JLabel("TETRIS", SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                ArcadeTheme.paintTitleAccent(this, graphics);
            }
        };
        titlelabel.setFont(ArcadeTheme.titleFont());
        titlelabel.setForeground(ArcadeTheme.text());
        titlelabel.setPreferredSize(new Dimension(300, 72));

        // Title 컴포넌트 위치를 위한 제약사항
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0; gbc.gridy = 0; // grid[0][0]에 위치
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0.0; gbc.weighty = 0.2;

        add(titlelabel, gbc);  // 타이틀은 위쪽에

        // Button 컴포넌트 만들기
        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new GridBagLayout());
        buttonPanel.setOpaque(false); // 투명 배경
        buttonPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        Button startButton = new Button("CLASSIC", "SOLO PLAY") {
            @Override
            protected void isPressed() {
                Startpanel.this.maincontainer.exitStartEnterGame("Classic");
            }
        };
        menu.add(buttonPanel, startButton);
        Button itemButton = new Button("ITEM") {
            @Override
            protected void isPressed() {
                Startpanel.this.maincontainer.exitStartEnterGame("Item");
            }
        };
        menu.add(buttonPanel, itemButton);
        Button itemRushButton = new Button("ITEM RUSH") {
            @Override
            protected void isPressed() {
                Startpanel.this.maincontainer.exitStartEnterGame("Item Rush");
            }
        };
        menu.add(buttonPanel, itemRushButton);
        Button cpuBattleButton = new Button("CPU BATTLE", "BATTLE") {
            @Override
            protected void isPressed() {
                Startpanel.this.maincontainer.enterCpuBattleModes();
            }
        };
        menu.add(buttonPanel, cpuBattleButton);
        Button localBattleButton = new Button("LOCAL BATTLE") {
            @Override
            protected void isPressed() {
                Startpanel.this.maincontainer.enterLocalBattleModes();
            }
        };
        menu.add(buttonPanel, localBattleButton);
        Button p2pButton = new Button("P2P BATTLE") {
            @Override
            protected void isPressed() {
                Startpanel.this.maincontainer.enterP2PBattle();
            }
        };
        menu.add(buttonPanel, p2pButton);
        Button menuButton = new Button("MENU") {
            @Override
            protected void isPressed() {
                Startpanel.this.maincontainer.exitStartEnterSetting();
            }
        };
        menu.add(buttonPanel, menuButton);
        Button scoreboardButton = new Button("SCORE") {
            @Override
            protected void isPressed() {
                Startpanel.this.maincontainer.exitStartEnterScoreboard();
            }
        };
        menu.add(buttonPanel, scoreboardButton);
        Button exitButton = new Button("EXIT") {
            @Override 
            protected void isPressed() {
                if (!maincontainer.audio().isEnabled()) {
                    System.exit(0);
                    return;
                }
                Timer exit = new Timer(220, event -> System.exit(0));
                exit.setRepeats(false);
                exit.start();
            }
        };
        menu.add(buttonPanel, exitButton);

        // Button 컴포넌트 위치를 위한 제약사항
        gbc.gridy = 1; // grid[0][1]에 위치
        gbc.weighty = 0.7;
        gbc.insets = new Insets(4, 10, 2, 10);

        add(buttonPanel, gbc); // 버튼들은 중앙에

        hint.setName("startMenuHint");
        hint.setFont(ArcadeTheme.statusFont());
        hint.setForeground(ArcadeTheme.muted());
        hint.setPreferredSize(new Dimension(360, 24));
        gbc.gridy = 2;
        gbc.weighty = 0.1;
        gbc.insets = new Insets(0, 10, 0, 10);
        add(hint, gbc);
        updateHint();

        playerKeyListener = new PlayerKeyListener();
		addKeyListener(playerKeyListener);
		setFocusable(true);
		requestFocus();
    }
    
    private class PlayerKeyListener implements KeyListener {
		@Override
		public void keyTyped(KeyEvent e) {}

		@Override
		public void keyPressed(KeyEvent e) {
			switch(e.getKeyCode()) {
			case KeyEvent.VK_DOWN:
                selectDown();
                break;
			case KeyEvent.VK_UP:
                selectUp();
				break;
            case KeyEvent.VK_ENTER:
                selectEnter();
                break;
			}
		}

		@Override
		public void keyReleased(KeyEvent e) {}
	}

    private void selectUp() {
        menu.move(-1);
        updateHint();
        this.revalidate();
        this.repaint();
    }

    private void selectDown() {
        menu.move(1);
        updateHint();
        this.revalidate();
        this.repaint();
    }

    private void selectEnter() {
        menu.selected().activate();
    }

    private void updateHint() {
        String selected = menu.selected().text.getText();
        hint.setText(switch (selected) {
            case "ITEM" -> "ITEM · 10 LINES PER ITEM";
            case "ITEM RUSH" -> "ITEM RUSH · 3 LINES PER ITEM";
            case "CPU BATTLE" -> "PLAY AGAINST THE COMPUTER";
            case "LOCAL BATTLE" -> "TWO PLAYERS · ONE KEYBOARD";
            case "P2P BATTLE" -> "TWO COMPUTERS · SAME NETWORK";
            default -> " ";
        });
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        ArcadeTheme.paintBackdrop(this, graphics);
    }

    private class Button extends JPanel {

        protected JLabel text;

        public Button(String buttonName) {
            this(buttonName, null);
        }

        public Button(String buttonName, String group) {
            int index = menu.size();
            setLayout(new GridBagLayout());
            setBackground(ArcadeTheme.surface());
            setOpaque(false);

            text = new JLabel(buttonName, SwingConstants.CENTER);
            text.setFont(ArcadeTheme.menuFont());
            text.setForeground(ArcadeTheme.text());
            text.setHorizontalAlignment(JLabel.CENTER);
            GridBagConstraints content = new GridBagConstraints();
            content.gridx = 0;
            content.gridy = 0;
            if (group != null) {
                JLabel groupLabel = new JLabel(group, SwingConstants.CENTER);
                groupLabel.setFont(ArcadeTheme.statusFont().deriveFont(10f));
                groupLabel.setForeground(ArcadeTheme.accent());
                add(groupLabel, content);
                content.gridy++;
            }
            add(text, content);

            Dimension labelSize = text.getPreferredSize();
            int panelWidth = Math.max(210, labelSize.width + 44);
            int panelHeight = labelSize.height + 10 + (group == null ? 0 : 14);
            setPreferredSize(new Dimension(panelWidth, panelHeight));
            refreshVisual();

            MouseAdapter mouse = new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent event) {
                    menu.select(index);
                    updateHint();
                    Startpanel.this.repaint();
                }

                @Override public void mouseClicked(MouseEvent event) {
                    if (!SwingUtilities.isLeftMouseButton(event)) return;
                    menu.select(index);
                    activate();
                }
            };
            addMouseListener(mouse);
            text.addMouseListener(mouse);
        }

        private void activate() {
            MenuButtons.playConfirm();
            isPressed();
        }

        @Override public void setOpaque(boolean selected) {
            super.setOpaque(selected);
            if (text != null) refreshVisual();
        }

        private void refreshVisual() {
            setBorder(isOpaque() ? ArcadeTheme.selectedBorder() : ArcadeTheme.restingBorder());
            text.setForeground(isOpaque() ? ArcadeTheme.gold() : ArcadeTheme.text());
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (isOpaque()) paintSelectionMarker(graphics);
        }

        private void paintSelectionMarker(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setColor(ArcadeTheme.accent());
            int marker = 6;
            int y = (getHeight() - marker) / 2;
            g.fillRect(9, y, marker, marker);
            g.fillRect(getWidth() - 15, y, marker, marker);
            g.dispose();
        }

        protected void isPressed() {}

    }
}
