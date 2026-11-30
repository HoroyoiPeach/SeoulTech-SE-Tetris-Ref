package seoultech.se.tetris.component;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import seoultech.se.tetris.storage.DataPaths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import seoultech.se.tetris.Difficulty;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.network.P2PBattleSession;
import seoultech.se.tetris.audio.GameAudio;
import seoultech.se.tetris.audio.GameAudio.Effect;

// 창을 구성하는 클래스입니다.
public class Maincontainer extends JFrame{

    private static int HEIGHT = 600;
    private static int WIDTH = 500;
    protected static int ROTATE = 38;
    protected static int DOWN = 40;
    protected static int LEFT = 37;
    protected static int RIGHT = 39;
    protected static int PAUSE = 80;
    protected static int HARD_DROP = 32;
    protected static int HOLD = KeyEvent.VK_C;
    protected static String colorPalette = "Normal"; // Normal, Protanopia, Deuteranopia, Tritanopia 중 선택한 색상 모드
    private Difficulty difficulty = Difficulty.NORMAL;
    private int timeLimitSeconds = 180;
    protected Setting setting;
    private JPanel mainPanel; // 시작·게임·설정·점수판 화면을 담는 루트 패널
    private CardLayout cardLayout; // mainPanel에 등록한 화면 사이의 전환을 담당한다.
    private Startpanel startPanel; // 시작 시 보여질 화면 panel입니다.
    private Gamepanel gamePanel; // 게임 화면 panel입니다.
    private LocalBattlePanel localBattlePanel;
    private P2PPanel p2pPanel;
    private boolean p2pSubpageVisible;
    private Settingpanel settingPanel;
    private Scoreboardpanel scoreboardPanel;

    public Maincontainer() {
        setting = new Setting();
        setTitle("SeoulTech SE Tetris");
        java.net.URL icon = Maincontainer.class.getResource("/icons/tetris.png");
        if (icon != null) setIconImage(new ImageIcon(icon).getImage());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);
        applySetting();
    }

    public void enterStart() { // 시작 메뉴를 표시한다.
        startPanel = new Startpanel(this); // Startpanel 객체 생성 및 container 객체 넘겨주기
        mainPanel.add(startPanel, "StartScreen"); // mainPanel에 startPanel 추가
        mainPanel.revalidate(); // 변경사항을 재계산
        mainPanel.repaint(); // 변경사항 화면에 다시 그리기
        cardLayout.show(mainPanel, "StartScreen");
        startPanel.requestFocusInWindow();
    }
    // Start 버튼 상호작용 함수
    protected void exitStartEnterGame() {
        exitStartEnterGame("Classic");
    }

    protected void exitStartEnterGame(String gameMode) { // 시작화면에서 시작 버튼을 눌러 게임화면으로 들어감을 알리는 메소드
        gamePanel = new Gamepanel(this, gameMode); // Gamepanel 객체 생성 및 container 객체 넘겨주기
        mainPanel.add(gamePanel, "GameScreen"); // mainPanel에 gamePanel 추가
        mainPanel.remove(startPanel); // 게임 화면으로 전환하면서 시작 화면을 루트 패널에서 제거한다.
        mainPanel.revalidate(); // 변경사항을 재계산
        mainPanel.repaint(); // 변경사항 화면에 다시 그리기
        cardLayout.show(mainPanel, "GameScreen");
        gamePanel.startGame();
        gamePanel.requestFocusInWindow();
    }
    protected void exitGameEnterStart() {
        if (gamePanel != null) gamePanel.stopGame();
        if (gamePanel != null && gamePanel.getParent() != null) mainPanel.remove(gamePanel);
        enterStart();
    }

    void enterP2PBattle() {
        enterP2PBattle(P2PPanel.PORT);
    }

    void enterP2PBattle(int port) {
        sizeWindowForGame(false);
        p2pPanel = new P2PPanel(getDifficulty(), getTimeLimitSeconds(), port, () -> {
            p2pPanel = null;
            p2pSubpageVisible = false;
            mainPanel.removeAll();
            sizeWindowForGame(false);
            enterStart();
        });
        installP2PViewport();
        p2pPanel.setLobbyPageOpener(this::openP2PPage);
        p2pPanel.setPhaseListener(this::handleP2PPhase);
        showBattleCard(p2pPanel, "P2P");
        sizeWindowForGame(false);
        p2pPanel.focusSetup();
    }

    private void installP2PViewport() {
        if (getContentPane() instanceof JScrollPane scroll
                && scroll.getViewport().getView() == mainPanel) return;
        JScrollPane scroll = new JScrollPane(mainPanel);
        scroll.setBorder(null);
        scroll.setViewportBorder(null);
        setContentPane(scroll);
    }

    private void openP2PPage(String page, Runnable returnToConnection) {
        if ("MENU".equals(page)) {
            p2pSubpageVisible = true;
            settingPanel = new Settingpanel(this, () -> returnFromP2PSettings(returnToConnection));
            mainPanel.add(settingPanel, "P2PSettings");
            cardLayout.show(mainPanel, "P2PSettings");
            settingPanel.requestFocusInWindow();
        } else if ("SCORE".equals(page)) {
            p2pSubpageVisible = true;
            scoreboardPanel = new Scoreboardpanel(this, null, () -> returnFromP2PScoreboard(returnToConnection));
            mainPanel.add(scoreboardPanel, "P2PScoreboard");
            cardLayout.show(mainPanel, "P2PScoreboard");
            scoreboardPanel.requestFocusInWindow();
        } else {
            throw new IllegalArgumentException("Unknown P2P page: " + page);
        }
        sizeWindowForGame(false);
        mainPanel.revalidate();
        mainPanel.repaint();
    }

    private void returnFromP2PSettings(Runnable returnToConnection) {
        p2pSubpageVisible = false;
        mainPanel.remove(settingPanel);
        settingPanel = null;
        applySetting();
        if (p2pPanel != null) p2pPanel.applySettings(getDifficulty(), getTimeLimitSeconds());
        showP2PConnection(returnToConnection);
    }

    private void returnFromP2PScoreboard(Runnable returnToConnection) {
        p2pSubpageVisible = false;
        mainPanel.remove(scoreboardPanel);
        scoreboardPanel = null;
        showP2PConnection(returnToConnection);
    }

    private void showP2PConnection(Runnable returnToConnection) {
        cardLayout.show(mainPanel, "P2P");
        sizeWindowForGame(false);
        mainPanel.revalidate();
        mainPanel.repaint();
        returnToConnection.run();
    }

    private void handleP2PPhase(P2PBattleSession.Phase phase) {
        if (phase == P2PBattleSession.Phase.PLAYING) {
            audio().startEffects();
            audio().play(Effect.START);
        } else if (phase == P2PBattleSession.Phase.RESULT) {
            audio().finishEffects();
        } else if (phase == P2PBattleSession.Phase.SETUP) {
            audio().stopEffects();
        }
        if (phase == P2PBattleSession.Phase.PLAYING) {
            sizeWindowForGame(true);
        } else if (phase != P2PBattleSession.Phase.RESULT) {
            sizeWindowForGame(false);
        }
        if (phase != P2PBattleSession.Phase.SETUP || !p2pSubpageVisible) return;
        p2pSubpageVisible = false;
        if (settingPanel != null) mainPanel.remove(settingPanel);
        if (scoreboardPanel != null) mainPanel.remove(scoreboardPanel);
        settingPanel = null;
        scoreboardPanel = null;
        cardLayout.show(mainPanel, "P2P");
        mainPanel.revalidate();
        mainPanel.repaint();
        if (p2pPanel != null) p2pPanel.focusSetup();
    }

    void enterLocalBattleModes() {
        enterBattleModes(false);
    }

    void enterCpuBattleModes() {
        enterBattleModes(true);
    }

    private void enterBattleModes(boolean computerOpponent) {
        LocalBattleModePanel modes = new LocalBattleModePanel(mode -> {
            if (computerOpponent) enterCpuLevel(mode);
            else enterBattle(mode, false, CpuLevel.NORMAL);
        }, this::returnFromLocalBattle, computerOpponent);
        showBattleCard(modes, "LocalBattleModes");
        modes.focusChoice(0);
    }

    private void enterCpuLevel(GameMode mode) {
        CpuLevelPanel levels = new CpuLevelPanel(
            level -> enterBattle(mode, true, level), () -> enterBattleModes(true));
        showBattleCard(levels, "CpuLevel");
        levels.focusDefault();
    }

    private void enterBattle(GameMode mode, boolean computerOpponent, CpuLevel cpuLevel) {
        sizeWindowForGame(true);
        localBattlePanel = computerOpponent
            ? new LocalBattlePanel(this, mode, this::returnFromLocalBattle, cpuLevel)
            : new LocalBattlePanel(this, mode, this::returnFromLocalBattle, false);
        showBattleCard(localBattlePanel, "LocalBattle");
        localBattlePanel.startMatch();
        localBattlePanel.requestFocusInWindow();
    }

    private void showBattleCard(JPanel screen, String name) {
        mainPanel.removeAll();
        mainPanel.add(screen, name);
        cardLayout.show(mainPanel, name);
        mainPanel.revalidate();
        mainPanel.repaint();
    }

    private void returnFromLocalBattle() {
        if (localBattlePanel != null) {
            localBattlePanel.stopMatch();
            localBattlePanel = null;
        }
        mainPanel.removeAll();
        sizeWindowForGame(false);
        enterStart();
    }

    protected void exitGameEnterScoreboard(String name, int score, seoultech.se.tetris.Difficulty difficulty) {
        exitGameEnterScoreboard(name, score, difficulty, null);
    }

    protected void exitGameEnterScoreboard(String name, int score, Difficulty difficulty, GameMode mode) {
        if (gamePanel != null) {
            gamePanel.stopGame();
            mainPanel.remove(gamePanel);
        }
        scoreboardPanel = new Scoreboardpanel(this, mode);
        if (name != null) scoreboardPanel.highlightScore(name, score, difficulty, mode);
        mainPanel.add(scoreboardPanel, "ScoreboardScreen");
        cardLayout.show(mainPanel, "ScoreboardScreen");
        mainPanel.revalidate();
        mainPanel.repaint();
        scoreboardPanel.requestFocusInWindow();
    }

    // Setting 버튼 상호작용 함수
    protected void exitStartEnterSetting() {
        settingPanel = new Settingpanel(this);
        mainPanel.add(settingPanel, "MenuScreen");
        mainPanel.remove(startPanel);
        mainPanel.revalidate();
        mainPanel.repaint();
        cardLayout.show(mainPanel, "MenuScreen");
        settingPanel.requestFocusInWindow();
    }
    protected void exitSettingEnterStart() {
        mainPanel.remove(settingPanel);
        applySetting();
        enterStart();
    }
    // Scoreboard 버튼 상호작용 함수
    protected void exitStartEnterScoreboard() {
        scoreboardPanel = new Scoreboardpanel(this);
        mainPanel.add(scoreboardPanel, "ScoreboardScreen");
        mainPanel.remove(startPanel);
        mainPanel.revalidate();
        mainPanel.repaint();
        cardLayout.show(mainPanel, "ScoreboardScreen");
        scoreboardPanel.requestFocusInWindow();
    }
    protected void exitScoreboardEnterStart() {
        mainPanel.remove(scoreboardPanel);
        enterStart();
    }

    private void applySetting() {
        // windowSize
        String[] h_w = setting.getWindowSize().split("X");
        HEIGHT = Integer.parseInt(h_w[0]); WIDTH = Integer.parseInt(h_w[1]);
        // key
        Integer[] keys = setting.getKeyCodes();
        ROTATE = keys[0]; DOWN = keys[1]; LEFT = keys[2]; RIGHT = keys[3]; PAUSE = keys[4]; HARD_DROP = keys[5];
        HOLD = keys[6];
        // colorBlind
        colorPalette = setting.getColorPalette();
        // difficulty
        difficulty = Difficulty.parse(setting.getDifficulty()).orElse(Difficulty.NORMAL);
        timeLimitSeconds = Integer.parseInt(setting.getTimeLimitSeconds());
        audio().setEnabled("On".equals(setting.getSound()));

        mainPanel.setBackground(Color.BLACK);
        mainPanel.setOpaque(true);
        sizeWindowForGame(false);
        setVisible(true);
    }

    private void sizeWindowForGame(boolean battle) {
        if (!battle && isResizable() && (getExtendedState() & Frame.MAXIMIZED_BOTH) != 0) {
            setExtendedState(Frame.NORMAL);
        }
        setMinimumSize(null);
        setResizable(battle);
        if (!isDisplayable()) addNotify(); // Obtain native frame decorations before sizing.
        GraphicsConfiguration monitor = getGraphicsConfiguration();
        Rectangle workArea = new Rectangle(monitor.getBounds());
        Insets reserved = getToolkit().getScreenInsets(monitor);
        workArea.setBounds(workArea.x + reserved.left, workArea.y + reserved.top,
            workArea.width - reserved.left - reserved.right, workArea.height - reserved.top - reserved.bottom);
        Insets frame = getInsets();
        int availableWidth = Math.max(1, workArea.width - frame.left - frame.right);
        int availableHeight = Math.max(1, workArea.height - frame.top - frame.bottom);
        if (battle) {
            // Open at the equivalent of two regular canvases, scaled together to this monitor.
            double scale = Math.min(1.0, Math.min(availableWidth / (2.0 * WIDTH),
                availableHeight / (double) HEIGHT));
            int width = Math.max(1, (int) Math.floor(WIDTH * 2 * scale));
            int height = Math.max(1, (int) Math.floor(HEIGHT * scale));
            Dimension floor = new Dimension(Math.min(width, 640), Math.min(height, 420));
            // The P2P viewport keeps the live connection attached and follows the resized frame.
            mainPanel.setPreferredSize(floor);
            setMinimumSize(new Dimension(floor.width + frame.left + frame.right,
                floor.height + frame.top + frame.bottom));
            setSize(width + frame.left + frame.right, height + frame.top + frame.bottom);
            validate();
            keepWindowOnScreen(workArea);
            return;
        }
        int width = WIDTH;
        int height = HEIGHT;
        mainPanel.setPreferredSize(new Dimension(width, height));
        boolean keepConnectedContent = p2pPanel != null;
        boolean contentInstalled = SwingUtilities.isDescendingFrom(mainPanel, this);
        if ((!keepConnectedContent || !contentInstalled) && width <= availableWidth && height <= availableHeight) {
            setContentPane(mainPanel);
        } else if (!keepConnectedContent || !contentInstalled) {
            JScrollPane scroll = new JScrollPane(mainPanel);
            scroll.setBorder(null);
            scroll.setViewportBorder(null);
            // Leave room for the scrollbar so it does not hide a column on a short display.
            int barWidth = height > availableHeight ? scroll.getVerticalScrollBar().getPreferredSize().width : 0;
            int barHeight = width > availableWidth ? scroll.getHorizontalScrollBar().getPreferredSize().height : 0;
            scroll.setPreferredSize(new Dimension(Math.min(availableWidth, width + barWidth),
                Math.min(availableHeight, height + barHeight)));
            setContentPane(scroll);
        } else if (getContentPane() instanceof JScrollPane scroll
                && scroll.getViewport().getView() == mainPanel) {
            int barWidth = height > availableHeight ? scroll.getVerticalScrollBar().getPreferredSize().width : 0;
            int barHeight = width > availableWidth ? scroll.getHorizontalScrollBar().getPreferredSize().height : 0;
            scroll.setPreferredSize(new Dimension(Math.min(availableWidth, width + barWidth),
                Math.min(availableHeight, height + barHeight)));
        }
        pack();
        keepWindowOnScreen(workArea);
    }

    private void keepWindowOnScreen(Rectangle workArea) {
        setLocation(Math.clamp(getX(), workArea.x, Math.max(workArea.x, workArea.x + workArea.width - getWidth())),
            Math.clamp(getY(), workArea.y, Math.max(workArea.y, workArea.y + workArea.height - getHeight())));
    }

    // 게임 설정 크기는 제목 표시줄·테두리를 포함한 JFrame의 실제 크기와 구분한다.
    public int getConfiguredWidth() {return WIDTH;}
    public int getConfiguredHeight() {return HEIGHT;}
    public Difficulty getDifficulty() {
        return difficulty == null ? Difficulty.NORMAL : difficulty;
    }
    public int getTimeLimitSeconds() { return timeLimitSeconds; }
    GameAudio audio() { return GameAudio.shared(); }

    protected void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty == null ? Difficulty.NORMAL : difficulty;
    }
    public static Color changeColor(Color exColor) {
        Color newColor = exColor;
        int r = exColor.getRed(); int g = exColor.getGreen();
        int b = exColor.getBlue(); int a = exColor.getAlpha();
        int newR; int newG; int newB; int newA;
        switch (colorPalette) {
            case "Normal":
                return newColor;
            case "Protanopia":
                newR = r;
                newG = (int) (0.5089 * r + 0.4911 * g);
                newB = (int) (0.6174 * r - 0.6173 * g + b);
                newA = a;
                newR = Math.max(0, Math.min(255, newR));
                newG = Math.max(0, Math.min(255, newG));
                newB = Math.max(0, Math.min(255, newB));
                newColor = new Color(newR, newG, newB, newA);
                return newColor;  
            case "Deuteranopia":
                newR = r;
                newG = (int) (0.2023 * r + 0.7977 * g);
                newB = (int) (0.5174 * r - 0.5175 * g + b);
                newA = a;
                newR = Math.max(0, Math.min(255, newR));
                newG = Math.max(0, Math.min(255, newG));
                newB = Math.max(0, Math.min(255, newB));
                newColor = new Color(newR, newG, newB, newA);
                return newColor;
            case "Tritanopia":
                newR = (int) (0.957 * r + 0.043 * g);
                newG = (int) (0.733 * g + 0.267 * b);
                newB = (int) (0.475 * g + 0.525 * b);
                newA = a;
                newR = Math.max(0, Math.min(255, newR));
                newG = Math.max(0, Math.min(255, newG));
                newB = Math.max(0, Math.min(255, newB));
                newColor = new Color(newR, newG, newB, newA);
                return newColor;
            default:
                return newColor;
        }
    }

    public class Setting {
        /*
        세팅 추가 시 지침
        1. validSettingMap에 설정 값으로 들어올 수 있는 값을 전부 넣기
        - 설정의 이름이 될 값을 String으로 지정해야 합니다.
        - 설정의 초기값이 될 값을 ArrayList<String> 목록의 가장 처음으로 할당해야 합니다.
        - 설정 변경은 항상 ArrayList<>에 담긴 순서대로 변경됩니다.
        2. key와 관련된 값은 기존에 쓰던 별도의 메소드를 그대로 사용
        - 만약 추가나 변경이 필요할 경우, isValidKeySetting()을 고쳐주시길 바랍니다.
        3. 설정 값이 추가 되었다면, 이를 반영해야하는 내용을 maincontainer의 applySetting()에 처리 방법을 기재해 주시길 바람
        */
        private static final String[] KEY_NAMES = {"ROTATE", "DOWN", "LEFT", "RIGHT", "PAUSE", "HARD_DROP", "HOLD"};
        private LinkedHashMap<String, SettingComponent> currentSettingMap;
        private static final LinkedHashMap<String, ArrayList<String>> validSettingMap = new LinkedHashMap<>(Map.of(
            "windowSize", new ArrayList<>(List.of("600X500","750X625","900X750")),
            "keySetting", new ArrayList<>(List.of("ROTATE=38,DOWN=40,LEFT=37,RIGHT=39,PAUSE=80,HARD_DROP=32")),
            // 기존 설정 파일의 저장 항목을 유지한다. 점수 초기화는 ScoreStore.clear()가 수행한다.
            "resetScore", new ArrayList<>(List.of("false")),
            "colorBlind", new ArrayList<>(List.of("Normal","Protanopia","Deuteranopia","Tritanopia")),
            "difficulty", new ArrayList<>(List.of("Easy","Normal","Hard")),
            "timeLimitSeconds", new ArrayList<>(List.of("60","180","300")),
            "sound", new ArrayList<>(List.of("On","Off"))
        ));

        public Setting() {
            currentSettingMap = new LinkedHashMap<>();
            clearSetting();
            decodeSetting();
        }

        protected String getWindowSize() {
            return currentSettingMap.get("windowSize").getCurrentSetting();
        }

        protected String nextWindowSize() {
            currentSettingMap.get("windowSize").changeSetting();
            return getWindowSize();
        }

        protected String getColorPalette() {
            return currentSettingMap.get("colorBlind").getCurrentSetting();
        }

        protected String nextColorPalette() {
            currentSettingMap.get("colorBlind").changeSetting();
            return getColorPalette();
        }

        protected String getDifficulty() {
            return currentSettingMap.get("difficulty").getCurrentSetting();
        }

        protected String nextDifficulty() {
            currentSettingMap.get("difficulty").changeSetting();
            return getDifficulty();
        }

        protected String getTimeLimitSeconds() {
            return currentSettingMap.get("timeLimitSeconds").getCurrentSetting();
        }

        protected String nextTimeLimitSeconds() {
            currentSettingMap.get("timeLimitSeconds").changeSetting();
            return getTimeLimitSeconds();
        }

        protected String getSound() {
            return currentSettingMap.get("sound").getCurrentSetting();
        }

        protected String nextSound() {
            currentSettingMap.get("sound").changeSetting();
            return getSound();
        }

        // 문자열에서 새 배열을 만들므로 화면의 편집이 저장된 값에 전파되지 않는다.
        protected Integer[] getKeyCodes() {
            return parseKeyCodes(currentSettingMap.get("keySetting").getCurrentSetting());
        }

        protected void updateKeyCodes(Integer[] keys) {
            int count = keys.length;
            if (count != 6 && count != KEY_NAMES.length) {
                throw new IllegalArgumentException("Expected six or seven key bindings");
            }
            StringBuilder value = new StringBuilder();
            // Legacy settings represent the implicit, collision-free Hold key with six entries.
            if (count == KEY_NAMES.length && keys[6] == defaultHoldKey(keys)) count--;
            for (int i = 0; i < count; i++) {
                if (i > 0) value.append(',');
                value.append(KEY_NAMES[i]).append('=').append(keys[i]);
            }
            currentSettingMap.get("keySetting").modifySetting(value.toString());
        }

        private Integer[] parseKeyCodes(String value) {
            String[] parts = value.split(",", -1);
            if (parts.length != 6 && parts.length != KEY_NAMES.length) {
                throw new IllegalArgumentException("Expected six or seven key bindings");
            }
            Integer[] keys = new Integer[KEY_NAMES.length];
            for (int i = 0; i < parts.length; i++) {
                String[] keyValue = parts[i].split("=", -1);
                if (keyValue.length != 2 || !keyValue[0].equals(KEY_NAMES[i])) {
                    throw new IllegalArgumentException("Unexpected key binding: " + parts[i]);
                }
                keys[i] = Integer.parseInt(keyValue[1]);
            }
            if (parts.length == 6) keys[6] = defaultHoldKey(keys);
            return keys;
        }

        private static int defaultHoldKey(Integer[] keys) {
            var existing = Arrays.asList(keys).subList(0, 6);
            int key = KeyEvent.VK_C;
            while (existing.contains(key)) key++;
            return key;
        }

        private void decodeSetting() {
            Path path = DataPaths.resolve("setting.txt");
            if (Files.exists(path)) {
                try {
                    List<String> lines = Files.readAllLines(path);
                    for (String line : lines) {
                        if (line.trim().isEmpty()) continue;
                        String[] tokens = line.split(":", 2);
                        if (tokens.length == 2) {
                            String key = tokens[0].trim();
                            String value = tokens[1].trim();
                            if (!currentSettingMap.containsKey(key)) continue;
                            if (key.equals("keySetting")) {
                                if (isValidKeySetting(value)) currentSettingMap.get(key).modifySetting(value);
                            } else {
                                currentSettingMap.get(key).findApplySetting(value);
                            }
                        }
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }

        private boolean isValidKeySetting(String value) {
            try {
                Integer[] keyCodes = parseKeyCodes(value);
                for (int i = 0; i < keyCodes.length; i++) {
                    if (keyCodes[i] <= 0) return false;
                    if (i == 4 && keyCodes[i] == KeyEvent.VK_ENTER) return false;
                    for (int j = 0; j < i; j++) {
                        if (keyCodes[i].equals(keyCodes[j])) return false;
                    }
                }
            } catch (IllegalArgumentException e) {
                return false;
            }
            return true;
        }

        protected void clearSetting() {
            for (Map.Entry<String, ArrayList<String>> entry : validSettingMap.entrySet()) {
                String name = entry.getKey();
                SettingComponent settingComponent = new SettingComponent(entry.getValue());
                currentSettingMap.put(name, settingComponent);
            }
        }

        protected static String[] getSettingList() {
            return validSettingMap.keySet().toArray(new String[0]);
        }

        protected void exportSetting() {
            Path path = DataPaths.resolve("setting.txt");
            StringBuffer sb = new StringBuffer();
            for (String line : getSettingList()) {
                String str = line + ":" + currentSettingMap.get(line).getCurrentSetting() + "\n";
                sb.append(str);
            }    
            try {
                Files.write(path, Arrays.asList(sb.toString()), 
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            } catch (IOException e) {
                e.printStackTrace();
            }        
        }

        protected class SettingComponent {
            
            private int numberOfList;
            private int currentIndex = 0;
            private ArrayList<String> list;

            protected SettingComponent(ArrayList<String> list) {
                this.list = new ArrayList<>(list);
                numberOfList = list.size();
            }

            protected String getCurrentSetting() {
                return list.get(currentIndex);
            }

            protected void modifySetting(String str) {
                list.set(currentIndex, str);
            }

            protected void findApplySetting(String str) {
                if (numberOfList == 1) return; // 단일 항목의 경우, 찾는 것이 아닌 modifySetting()을 사용
                for (int i = 0; i < numberOfList; i++) { // valid한 값이 아니면 변경될 수 없음
                    if (list.get(i).equals(str)) currentIndex = i;
                }
            }

            protected void changeSetting() {
                if (currentIndex >= numberOfList - 1) currentIndex = 0;
                else currentIndex++;
            }
        }
    }
}
