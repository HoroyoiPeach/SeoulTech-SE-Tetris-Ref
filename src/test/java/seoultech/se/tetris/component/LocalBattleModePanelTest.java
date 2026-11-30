package seoultech.se.tetris.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.KeyStroke;
import org.junit.jupiter.api.Test;
import seoultech.se.tetris.GameMode;

class LocalBattleModePanelTest {
    @Test
    void stylingTheSameButtonTwiceInstallsOneConfirmationAction() {
        JButton button = new JButton("PLAY");

        MenuButtons.styleActionButton(button);
        MenuButtons.styleActionButton(button);

        assertEquals(1, button.getActionListeners().length);
    }

    @Test
    void mouseAndKeyboardSelectTheSameModesAndEscapeReturns() throws Exception {
        ExistingFeatureFixture.onEdt(() -> {
            List<GameMode> selected = new ArrayList<>();
            List<String> exits = new ArrayList<>();
            var panel = new LocalBattleModePanel(selected::add, () -> exits.add("back"));
            List<JButton> choices = Arrays.stream(panel.getComponents())
                .filter(JButton.class::isInstance).map(JButton.class::cast).toList();
            assertEquals(List.of("CLASSIC", "ITEM", "ITEM RUSH", "TIME LIMIT", "BACK"),
                choices.stream().map(JButton::getText).toList());
            choices.get(0).doClick(0);
            chooseWithKey(choices.get(1), JComponent.WHEN_FOCUSED, KeyEvent.VK_ENTER);
            choices.get(2).doClick(0);
            choices.get(3).doClick(0);
            assertEquals(List.of(GameMode.CLASSIC, GameMode.ITEM, GameMode.ITEM_RUSH,
                GameMode.TIME_LIMIT), selected);
            choices.get(4).doClick(0);
            chooseWithKey(panel, JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, KeyEvent.VK_ESCAPE);
            assertEquals(List.of("back", "back"), exits);
            return null;
        });
    }

    @Test
    void cpuModePickerExplainsRushRulesAndUsesItsOwnTitle() throws Exception {
        ExistingFeatureFixture.onEdt(() -> {
            var panel = new LocalBattleModePanel(mode -> {}, () -> {}, true);
            JLabel title = Arrays.stream(panel.getComponents())
                .filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .filter(label -> "CPU BATTLE".equals(label.getText())).findFirst().orElseThrow();
            JLabel hint = Arrays.stream(panel.getComponents())
                .filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .filter(label -> "battleModeHint".equals(label.getName())).findFirst().orElseThrow();
            assertEquals("CPU BATTLE", title.getText());
            List<JButton> choices = Arrays.stream(panel.getComponents())
                .filter(JButton.class::isInstance).map(JButton.class::cast).toList();
            choices.get(2).requestFocus();
            for (var listener : choices.get(2).getFocusListeners()) {
                listener.focusGained(new java.awt.event.FocusEvent(choices.get(2),
                    java.awt.event.FocusEvent.FOCUS_GAINED));
            }
            assertEquals("ITEM RUSH · 3 LINES PER ITEM", hint.getText());
            return null;
        });
    }

    @Test
    void localAndCpuButtonsKeepTheSameSizeWhenHintsChange() throws Exception {
        ExistingFeatureFixture.onEdt(() -> {
            Dimension expected = new Dimension(250, 45);
            for (boolean cpu : List.of(false, true)) {
                var panel = new LocalBattleModePanel(mode -> {}, () -> {}, cpu);
                List<JButton> choices = Arrays.stream(panel.getComponents())
                    .filter(JButton.class::isInstance).map(JButton.class::cast).toList();
                for (JButton choice : choices) assertEquals(expected, choice.getPreferredSize());
                for (JButton choice : choices) {
                    for (var listener : choice.getFocusListeners()) {
                        listener.focusGained(new java.awt.event.FocusEvent(choice,
                            java.awt.event.FocusEvent.FOCUS_GAINED));
                    }
                    for (JButton candidate : choices) {
                        assertEquals(expected, candidate.getPreferredSize());
                    }
                }
            }
            return null;
        });
    }

    @Test
    void cpuLevelPickerDefaultsToNormalAndSupportsMouseKeyboardAndBack() throws Exception {
        ExistingFeatureFixture.onEdt(() -> {
            List<CpuLevel> selected = new ArrayList<>();
            List<String> exits = new ArrayList<>();
            var panel = new CpuLevelPanel(selected::add, () -> exits.add("back"));
            List<JButton> choices = Arrays.stream(panel.getComponents())
                .filter(JButton.class::isInstance).map(JButton.class::cast).toList();

            assertEquals(List.of("EASY", "NORMAL", "HARD", "BACK"),
                choices.stream().map(JButton::getText).toList());
            assertEquals(List.of("cpuLevel.EASY", "cpuLevel.NORMAL", "cpuLevel.HARD", "cpuLevel.BACK"),
                choices.stream().map(JButton::getName).toList());
            JLabel hint = Arrays.stream(panel.getComponents())
                .filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .filter(label -> "cpuLevelHint".equals(label.getName())).findFirst().orElseThrow();
            assertEquals("NORMAL · BALANCED CPU", hint.getText());

            panel.focusDefault();
            for (var listener : choices.get(1).getFocusListeners()) {
                listener.focusGained(new java.awt.event.FocusEvent(choices.get(1),
                    java.awt.event.FocusEvent.FOCUS_GAINED));
            }
            chooseWithKey(choices.get(1), JComponent.WHEN_FOCUSED, KeyEvent.VK_ENTER);
            choices.get(0).doClick(0);
            choices.get(2).doClick(0);
            assertEquals(List.of(CpuLevel.NORMAL, CpuLevel.EASY, CpuLevel.HARD), selected);

            choices.get(3).doClick(0);
            chooseWithKey(panel, JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, KeyEvent.VK_ESCAPE);
            assertEquals(List.of("back", "back"), exits);
            assertTrue(choices.stream().allMatch(button ->
                button.getPreferredSize().equals(new Dimension(250, 45))));
            return null;
        });
    }

    private static void chooseWithKey(JComponent component, int scope, int key) {
        var binding = component.getInputMap(scope).get(KeyStroke.getKeyStroke(key, 0));
        component.getActionMap().get(binding).actionPerformed(
            new ActionEvent(component, ActionEvent.ACTION_PERFORMED, ""));
    }
}
