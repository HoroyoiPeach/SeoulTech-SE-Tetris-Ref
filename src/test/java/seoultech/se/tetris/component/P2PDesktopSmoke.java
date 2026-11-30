package seoultech.se.tetris.component;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JTextField;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import seoultech.se.tetris.GameMode;

import static seoultech.se.tetris.component.LocalBattleDesktopSmoke.capture;
import static seoultech.se.tetris.component.LocalBattleDesktopSmoke.onEdt;

/** Connected production windows on loopback, with keyboard events routed through Swing. */
final class P2PDesktopSmoke {
    private P2PDesktopSmoke() { }

    static void run(Path evidence) throws Exception {
        System.setProperty("tetris.dataDir", Files.createTempDirectory("p2p-desktop-").toString());
        int port;
        try (ServerSocket available = new ServerSocket(0)) { port = available.getLocalPort(); }
        verifySetupExitControls(port);
        Maincontainer host = open(port);
        Maincontainer guest = open(port);
        try {
            int menuWidth = onEdt(host::getWidth);
            onEdt(() -> { button(host, "HOST GAME").doClick(0); return null; });
            await("host listening", () -> button(host, "CANCEL") != null);
            onEdt(() -> {
                ((JTextField) named(guest, "peerAddress")).setText("127.0.0.1");
                button(guest, "JOIN GAME").doClick(0);
                return null;
            });
            await("both connected menus", () -> menu(host) != null && menu(guest) != null);
            onEdt(() -> {
                check(host.getWidth() == menuWidth, "connected menu must keep the original window width");
                capture(host, evidence.resolve("p2p-connected-menu.png"));
                click(named(host, "p2pMenu.MENU"));
                return null;
            });
            await("connected settings", () -> find(host, c -> c instanceof Settingpanel) != null);
            onEdt(() -> {
                Component settings = find(host, c -> c instanceof Settingpanel);
                activateSetting(settings, "Time Limit (sec): ");
                activateSetting(settings, "Save and Exit");
                return null;
            });
            await("menu after saving settings", () -> menu(host) != null);
            onEdt(() -> { click(named(guest, "p2pMenu.SCORE")); return null; });
            await("connected scoreboard", () -> find(guest, c -> c instanceof Scoreboardpanel) != null);
            onEdt(() -> { click(named(host, "p2pMenu.ITEM_RUSH")); return null; });
            await("host readiness while guest views scores", () -> button(host, "START") != null);
            onEdt(() -> {
                Component scores = find(guest, c -> c instanceof Scoreboardpanel);
                check(scores != null, "host mode selection must not close the guest's scoreboard");
                press(scores, KeyEvent.VK_ENTER);
                return null;
            });
            await("both readiness screens", () -> button(host, "START") != null && button(guest, "START") != null);
            onEdt(() -> {
                press(button(guest, "START"), KeyEvent.VK_ENTER);
                press(button(host, "START"), KeyEvent.VK_ENTER);
                return null;
            });
            await("both boards", () -> board(host, "opponentBoard") != null && board(guest, "ownBoard") != null);
            int x = onEdt(() -> board(guest, "ownBoard").snapshot().x());
            onEdt(() -> {
                check(board(host, "ownBoard").snapshot().mode() == GameMode.ITEM_RUSH
                        && board(guest, "ownBoard").snapshot().mode() == GameMode.ITEM_RUSH,
                    "both connected windows must run the selected Item Rush rules");
                LocalBattleDesktopSmoke.verifyBattleWindow(host, board(host, "ownBoard"), board(host, "opponentBoard"));
                press(named(guest, "p2pMatch"), KeyEvent.VK_LEFT);
                return null;
            });
            await("one key moves one column on both boards", () ->
                board(host, "opponentBoard").snapshot().x() == x - 1 && board(guest, "ownBoard").snapshot().x() == x - 1);
            var guestPiece = onEdt(() -> board(guest, "ownBoard").snapshot().current());
            onEdt(() -> { press(named(guest, "p2pMatch"), Maincontainer.HOLD); return null; });
            await("guest HOLD on both windows", () ->
                guestPiece.equals(board(host, "opponentBoard").snapshot().held())
                && guestPiece.equals(board(guest, "ownBoard").snapshot().held())
                && board(host, "ownBoard").snapshot().held() == null);
            ResultLayout playingLayout = onEdt(() -> {
                Dimension minimum = host.getMinimumSize();
                host.setSize(Math.max(minimum.width, host.getWidth() - 80),
                    Math.max(minimum.height, host.getHeight() - 50));
                host.validate();
                return new ResultLayout(host.getSize(), boardLayout(host), boardLayout(guest));
            });
            onEdt(() -> { capture(host, evidence.resolve("p2p-match.png")); return null; });
            for (int i = 0; i < 40 && onEdt(() -> named(guest, "p2pMatch") != null); i++) {
                onEdt(() -> {
                    Component match = named(guest, "p2pMatch");
                    if (match != null) press(match, KeyEvent.VK_SPACE);
                    return null;
                });
                Thread.sleep(35);
            }
            await("both result screens", () -> button(host, "CONTINUE") != null && button(guest, "CONTINUE") != null);
            onEdt(() -> {
                check(host.getSize().equals(playingLayout.hostWindow()),
                    "results must preserve a manually resized battle window");
                check(boardLayout(host).equals(playingLayout.hostBoards()),
                    "host result overlays must not move or resize either board");
                check(boardLayout(guest).equals(playingLayout.guestBoards()),
                    "guest result overlays must not move or resize either board");
                check(board(host, "ownBoard") != null && board(host, "opponentBoard") != null,
                    "results must preserve both final boards and scores");
                check("WIN".equals(((JLabel) named(host, "ownResult")).getText())
                        && "LOSE".equals(((JLabel) named(host, "opponentResult")).getText()),
                    "result words must appear over the winning and losing boards");
                capture(host, evidence.resolve("p2p-match-result.png"));
                press(button(host, "CONTINUE"), KeyEvent.VK_ENTER);
                return null;
            });
            await("host acknowledged", () -> !button(host, "CONTINUE").isEnabled());
            onEdt(() -> { press(button(guest, "CONTINUE"), KeyEvent.VK_ENTER); return null; });
            await("connected menu after rematch confirmation", () -> menu(host) != null && menu(guest) != null);
        } finally {
            onEdt(() -> { host.dispose(); guest.dispose(); return null; });
        }
        System.out.println("PASS two connected P2P windows, menu and board sizing, movement, results and rematch");
    }

    private record BoardLayout(Rectangle own, Rectangle opponent) { }
    private record ResultLayout(Dimension hostWindow, BoardLayout hostBoards, BoardLayout guestBoards) { }

    private static BoardLayout boardLayout(Maincontainer frame) {
        Board own = board(frame, "ownBoard");
        Board opponent = board(frame, "opponentBoard");
        return new BoardLayout(
            SwingUtilities.convertRectangle(own.getParent(), own.getBounds(), frame.getContentPane()),
            SwingUtilities.convertRectangle(opponent.getParent(), opponent.getBounds(), frame.getContentPane()));
    }

    private static void verifySetupExitControls(int port) throws Exception {
        Maincontainer keyboard = open(port);
        try {
            onEdt(() -> {
                JTextField address = (JTextField) named(keyboard, "peerAddress");
                address.requestFocusInWindow();
                press(address, KeyEvent.VK_ESCAPE);
                return null;
            });
            await("Escape from the IP field returns to Start",
                () -> find(keyboard, component -> component instanceof Startpanel) != null);
        } finally {
            onEdt(() -> { keyboard.dispose(); return null; });
        }

        Maincontainer mouse = open(port);
        try {
            onEdt(() -> {
                JButton mainMenu = button(mouse, "MAIN MENU");
                check(mainMenu != null, "P2P setup must expose a mouse MAIN MENU button");
                int x = mainMenu.getWidth() / 2;
                int y = mainMenu.getHeight() / 2;
                var root = mouse.getRootPane();
                var point = javax.swing.SwingUtilities.convertPoint(mainMenu, x, y, root);
                Component target = javax.swing.SwingUtilities.getDeepestComponentAt(root, point.x, point.y);
                check(target == mainMenu, "the visible MAIN MENU button must receive the mouse click");
                for (int id : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
                    target.dispatchEvent(new MouseEvent(target, id, System.currentTimeMillis(), 0,
                        x, y, 1, false, MouseEvent.BUTTON1));
                }
                return null;
            });
            await("MAIN MENU click returns to Start",
                () -> find(mouse, component -> component instanceof Startpanel) != null);
        } finally {
            onEdt(() -> { mouse.dispose(); return null; });
        }
    }

    private static Maincontainer open(int port) throws Exception {
        return onEdt(() -> {
            Maincontainer frame = new Maincontainer();
            frame.enterStart();
            frame.enterP2PBattle(port);
            return frame;
        });
    }

    private static void click(Component target) {
        target.dispatchEvent(new MouseEvent(target, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0,
            target.getWidth() / 2, target.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
    }

    private static void press(Component target, int code) {
        var manager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        for (int id : new int[]{KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED}) {
            manager.redispatchEvent(target, new KeyEvent(target, id, System.currentTimeMillis(), 0,
                code, KeyEvent.CHAR_UNDEFINED));
        }
    }

    private static Component menu(Container root) { return named(root, "p2pConnectedMenu"); }
    private static Board board(Container root, String name) { return (Board) named(root, name); }
    private static Component named(Container root, String name) { return find(root, c -> name.equals(c.getName())); }
    private static JButton button(Container root, String label) {
        return (JButton) find(root, c -> c instanceof JButton b && label.equals(b.getText()));
    }

    private static Component find(Component root, Predicate<Component> predicate) {
        if (!root.isShowing()) return null;
        if (predicate.test(root)) return root;
        if (root instanceof Container parent) {
            for (Component child : parent.getComponents()) {
                Component found = find(child, predicate);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void activateSetting(Component settings, String text) {
        Component label = find(settings, c -> c instanceof JLabel option && text.equals(option.getText()));
        check(label != null, "missing setting: " + text);
        // The selected row is opaque. Navigate through the actual settings key listener.
        for (int step = 0; step < 12; step++) {
            if (label.getParent().isOpaque()) {
                press(settings, KeyEvent.VK_ENTER);
                return;
            }
            press(settings, KeyEvent.VK_DOWN);
        }
        throw new AssertionError("unreachable setting: " + text);
    }

    private static void await(String label, Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (!onEdt(condition)) {
            check(System.nanoTime() < deadline, label);
            Thread.sleep(15);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
