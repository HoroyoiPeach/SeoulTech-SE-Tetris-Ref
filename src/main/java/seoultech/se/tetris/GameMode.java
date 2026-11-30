package seoultech.se.tetris;

import java.util.Locale;
import java.util.Optional;

public enum GameMode {
    CLASSIC("Classic", 0),
    ITEM("Item", 10),
    ITEM_RUSH("Item Rush", 3),
    TIME_LIMIT("Time Limit", 0);

    private final String displayName;
    private final int itemInterval;

    GameMode(String displayName, int itemInterval) {
        this.displayName = displayName;
        this.itemInterval = itemInterval;
    }

    public String displayName() {
        return displayName;
    }

    public boolean hasItems() {
        return itemInterval > 0;
    }

    /** Number of cleared lines required for one item. Zero means that items are disabled. */
    public int itemInterval() {
        return itemInterval;
    }

    public static Optional<GameMode> parse(String value) {
        if (value == null) return Optional.empty();
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        for (GameMode mode : values()) {
            if (mode.displayName.toLowerCase(Locale.ROOT).equals(normalized)) {
                return Optional.of(mode);
            }
        }
        return Optional.empty();
    }
}
